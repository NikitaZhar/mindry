package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Пояснения сбоку листинга (правила разбора PDF Р5а; §87 — прежний разбор, §185 — новый): текст мельче или другим
 * шрифтом, чем основной текст, не моноширинный, справа от строк кода через просвет шире {@link #SIDE_GAP} размеров
 * шрифта (Lauret, Manning — HumanistMann 9 справа от YAML). Без этого он садится в строку кода
 * («`/products:` Operation's») или становится строкой текста между строками кода — листинг рвётся на куски.
 * <p>Пояснения вынимаются из строк страницы: строка «код … пояснение» — строкой кода и куском пояснения; строка из одного
 * пояснения справа от кода (продолжение, «resource path») или под куском пояснения на шаге его строк — куском
 * пояснения. Куски одного пояснения — линии не дальше
 * {@link #NOTE_LEADING} размера друг от друга, левый край тот же (±{@link #NOTE_ALIGN} размера): лесенка разных пояснений
 * не склеивается. Строка кода у пояснения — только если оно в одну строку и стоит на линии строки кода (решение
 * владельца 03.12: строка — только когда понятно, к какой); выноски (стрелки, скобки) не разбираются — решение
 * владельца 11.12, §185.
 */
final class CodeNotes {

    /** Просвет между кодом и пояснением — шире стольких размеров шрифта (между словами строки кода — один-два). */
    static final float SIDE_GAP = 3;
    /** Строка из одного пояснения — не дальше стольких размеров шрифта по высоте от строки кода левее неё. */
    private static final float REACH = 3;
    /** Куски одного пояснения: линии не дальше стольких размеров шрифта друг от друга… */
    private static final float NOTE_LEADING = 1.3f;
    /** …левые края — не дальше такой доли размера. */
    private static final float NOTE_ALIGN = 0.5f;
    /** Пояснение — моноширинных букв в нём меньше этой доли (имена из кода в пояснении бывают). */
    private static final double NOTE_MONO_SHARE = 0.5;
    /** В пояснении — не меньше стольких букв (номер страницы, «*» — не пояснение). */
    private static final int MIN_NOTE_LETTERS = 2;

    private CodeNotes() {
    }

    /**
     * Пояснение.
     *
     * @param anchor строка кода, после блока которой пояснение выводится: строка, от которой оно отрезано, иначе
     *               ближайшая по высоте строка кода
     * @param target текст строки кода, к которой оно относится; неясно — {@code null}
     * @param text   текст пояснения в Markdown — куски через пробел
     */
    record Note(TextLine anchor, String target, String text) {
    }

    /**
     * Строки страницы без пояснений и пояснения по строкам кода.
     *
     * @param lines строки сверху вниз: строка «код … пояснение» — без пояснения
     * @param notes пояснения по строке кода {@link Note#anchor} — по самой строке (не по равенству)
     */
    record Split(List<TextLine> lines, Map<TextLine, List<Note>> notes) {
    }

    /** Кусок пояснения: строка из его букв и строка кода, от которой он отрезан ({@code null} — строка целиком). */
    private record Piece(TextLine text, TextLine code) {
    }

    /**
     * @param lines     строки страницы сверху вниз
     * @param bodyStyle основной стиль страницы ({@link BookProfile.Text#bodyStyle}) — основной текст не пояснение
     * @param wordSpace ширина пробела страницы
     * @return строки без пояснений и пояснения; пояснений нет — те же строки
     */
    static Split split(List<TextLine> lines, String bodyStyle, float wordSpace) {
        List<TextLine> kept = new ArrayList<>();
        List<Piece> pieces = new ArrayList<>();
        for (TextLine line : lines) {
            List<List<Glyph>> parts = parts(line);
            int first = noteStart(parts, bodyStyle);
            if (first < 0) {
                kept.add(line);
                continue;
            }
            TextLine code = of(line, parts.subList(0, first));
            kept.add(code);
            pieces.add(new Piece(of(line, parts.subList(first, parts.size())), code));
        }
        List<TextLine> code = kept.stream().filter(TextLine::isCode).toList();
        List<TextLine> result = new ArrayList<>();
        for (TextLine line : kept) {
            if (!line.isCode() && isNote(line.glyphs(), bodyStyle)
                    && (rightOfCode(line, code) || pieces.stream().anyMatch(piece -> continues(line, piece.text())))) {
                pieces.add(new Piece(line, null));
            } else {
                result.add(line);
            }
        }
        return new Split(pieces.isEmpty() ? lines : result, notes(pieces, code, wordSpace));
    }

    /** @return буквы строки кусками — через просвет шире {@link #SIDE_GAP} размеров шрифта */
    private static List<List<Glyph>> parts(TextLine line) {
        List<List<Glyph>> parts = new ArrayList<>();
        Glyph previous = null;
        for (Glyph glyph : line.glyphs()) {
            if (previous == null
                    || glyph.area().x0() - previous.area().x1() > SIDE_GAP * Math.max(glyph.size(), previous.size())) {
                parts.add(new ArrayList<>());
            }
            parts.getLast().add(glyph);
            previous = glyph;
        }
        return parts;
    }

    /**
     * @return первый кусок пояснения: он и все правее — пояснение, все куски левее вместе — код; нет — -1. Код
     *         проверяется по всем кускам левее (они станут строкой кода): иначе строка не кода попала бы в код, и
     *         продолжению пояснения не нашлось бы строки кода ({@link #nearest})
     */
    private static int noteStart(List<List<Glyph>> parts, String bodyStyle) {
        int first = parts.size();
        while (first > 1 && isNote(parts.get(first - 1), bodyStyle)) {
            first--;
        }
        List<Glyph> codePart = parts.subList(0, first).stream().flatMap(List::stream).toList();
        if (first == parts.size() || !new TextLine(codePart, List.of(), 0).isCode()) {
            return -1;
        }
        return first;
    }

    /** @return буквы — пояснение: моноширинных меньше {@link #NOTE_MONO_SHARE}, не основной стиль, букв не меньше двух */
    private static boolean isNote(List<Glyph> glyphs, String bodyStyle) {
        TextLine part = new TextLine(glyphs, List.of(), 0);
        long mono = glyphs.stream().filter(glyph -> Fonts.isMono(glyph.font())).count();
        int letters = glyphs.stream().mapToInt(glyph -> glyph.text().strip().length()).sum();
        return mono < NOTE_MONO_SHARE * glyphs.size() && !part.style().equals(bodyStyle) && letters >= MIN_NOTE_LETTERS;
    }

    /** @return строка правее строки кода через просвет шире {@link #SIDE_GAP} размеров и не дальше {@link #REACH} по высоте */
    private static boolean rightOfCode(TextLine line, List<TextLine> code) {
        float size = line.glyphs().getFirst().size();
        return code.stream().anyMatch(other -> Math.abs(other.bottom() - line.bottom()) <= REACH * size
                && other.right() < line.left() - SIDE_GAP * size);
    }

    /**
     * @return строка продолжает кусок пояснения: ниже него на шаге его строк (не дальше {@link #NOTE_LEADING} размера),
     *         левый край тот же (±{@link #NOTE_ALIGN} размера) — и дальше {@link #REACH} от кода (Lauret 6.3,
     *         «definition valid» под последней строкой листинга, §185)
     */
    private static boolean continues(TextLine line, TextLine piece) {
        float size = piece.glyphs().getFirst().size();
        float below = line.bottom() - piece.bottom();
        return below > 0 && below <= NOTE_LEADING * size && Math.abs(line.left() - piece.left()) <= NOTE_ALIGN * size;
    }

    /** @return строка из кусков букв строки {@code line} с её символами пробела между ними */
    private static TextLine of(TextLine line, List<List<Glyph>> parts) {
        List<Glyph> glyphs = parts.stream().flatMap(List::stream).toList();
        float left = glyphs.getFirst().area().x0();
        float right = glyphs.getLast().area().x1();
        List<Area> spaces = line.spaces().stream().filter(space -> space.x0() >= left && space.x1() <= right).toList();
        return new TextLine(glyphs, spaces, line.bottom());
    }

    /** @return куски, собранные в пояснения сверху вниз, по строкам кода, после которых они выводятся */
    private static Map<TextLine, List<Note>> notes(List<Piece> pieces, List<TextLine> code, float wordSpace) {
        List<List<Piece>> groups = new ArrayList<>();
        for (Piece piece : pieces.stream().sorted(Comparator.comparingDouble(piece -> piece.text().bottom())).toList()) {
            float size = piece.text().glyphs().getFirst().size();
            List<Piece> open = groups.stream().filter(group -> {
                TextLine head = group.getFirst().text();
                TextLine tail = group.getLast().text();
                return Math.abs(head.left() - piece.text().left()) <= NOTE_ALIGN * size
                        && piece.text().bottom() - tail.bottom() <= NOTE_LEADING * size;
            }).findFirst().orElse(null);
            if (open == null) {
                groups.add(new ArrayList<>(List.of(piece)));
            } else {
                open.add(piece);
            }
        }
        Map<TextLine, List<Note>> notes = new IdentityHashMap<>();
        for (List<Piece> group : groups) {
            Piece head = group.getFirst();
            TextLine anchor = head.code() != null ? head.code() : nearest(head.text(), code);
            String target = group.size() == 1 && head.code() != null ? head.code().text(wordSpace).strip() : null;
            List<String> texts = group.stream().map(Piece::text)
                    .map(text -> text.markdown(wordSpace, text.style(), text.textSize())).toList();
            notes.computeIfAbsent(anchor, line -> new ArrayList<>()).add(new Note(anchor, target, String.join(" ", texts)));
        }
        return notes;
    }

    /** @return строка кода, ближайшая по высоте */
    private static TextLine nearest(TextLine line, List<TextLine> code) {
        return code.stream().min(Comparator.comparingDouble(other -> Math.abs(other.bottom() - line.bottom()))).orElseThrow();
    }
}
