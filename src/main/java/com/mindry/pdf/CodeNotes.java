package com.mindry.pdf;

import com.mindry.pdfparse.Area;
import com.mindry.pdfparse.Glyph;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Пояснения к коду листинга (§87) — текст не моноширинным шрифтом рядом с листингом (книги Manning, Lauret: «OpenAPI
 * version used in the document» справа от {@code openapi: 3.1.0}): справа от строк кода на высоте листинга через просвет
 * шире {@link #SIDE_GAP} размеров шрифта, или в любом месте рядом с листингом, если от него к строке кода ведёт выноска
 * (Lauret, листинг 6.6: пояснение под кодом со стрелкой вверх). Такие буквы — не код и не абзац: они вынимаются из
 * текста страницы, листинг остаётся одним блоком кода, а пояснения выводятся списком под ним ({@link PdfMarkdown}).
 * Пояснение набрано не основным шрифтом страницы (у издателей — свой шрифт пояснений) и в нём есть буквы: строка
 * абзаца под листингом, текст таблицы рядом с кодом и номер страницы — не пояснения. Комментарий моноширинным шрифтом в
 * строке кода ({@code // DOES NOT COMPILE}) — часть кода и пояснением не бывает.
 * <p>Строка кода, к которой относится пояснение, — по выноске: нарисованные части (линия, скобка, стрелка), касающиеся
 * друг друга, ближняя из которых — у пояснения; острие — часть, дальняя от пояснения, и её высота попадает ровно в одну
 * строку кода. Пояснение без выноски на линии строки кода — к этой строке. Иначе строка не указывается (решение
 * владельца 03.12: строка — только когда понятно, к какой). Выноски не участвуют в поиске рисунков без подписи:
 * листинг со стрелками — не схема.
 */
final class CodeNotes {

    /** Просвет между кодом и пояснением — шире стольких размеров шрифта (между словами строки кода — один-два). */
    static final float SIDE_GAP = 3;
    /** Строки кода не дальше стольких размеров шрифта друг от друга (с пустой строкой между ними) — один листинг. */
    private static final float BLOCK_GAP = 2.5f;
    /** Пояснение — не дальше стольких размеров шрифта кода выше первой или ниже последней строки листинга. */
    private static final float REACH = 3;
    /** Соседние строки кода — не дальше стольких размеров шрифта по высоте от куска текста сбоку. */
    private static final float NOTE_LINE_GAP = 1.5f;
    /** Строки одного пояснения: линии не дальше стольких размеров шрифта друг от друга… */
    private static final float NOTE_LEADING = 1.3f;
    /** …левые края — не дальше такой доли размера (лесенка разных пояснений — со сдвигом больше). */
    private static final float NOTE_ALIGN = 0.5f;
    /** Строка кода — моноширинных букв в ней не меньше этой доли (как {@code PdfMarkdown.CODE_SHARE}). */
    private static final double CODE_SHARE = 0.9;
    /** Пояснение — моноширинных букв и букв основного шрифта в нём меньше этой доли (имена из кода в пояснении бывают). */
    private static final double NOTE_MONO_SHARE = 0.5;
    /** В пояснении — не меньше стольких букв (номер страницы, «*» в таблице — не пояснение). */
    private static final int MIN_NOTE_LETTERS = 2;
    /** Части выноски касаются друг друга с таким допуском, пункты. */
    private static final float TOUCH = 1;
    /** Часть выноски — тоньше этого (пункты) или не больше {@link #PART_SIZE} размеров шрифта в обе стороны (стрелка). */
    private static final float THIN = 2;
    private static final float PART_SIZE = 3;
    /** Выноска — не дальше стольких размеров шрифта от пояснения (стрелка под кодом не доходит до текста под ней). */
    private static final float CALLOUT_REACH = 1.5f;
    /** Острие выше стольких размеров шрифта — скобка на несколько строк: строка не одна. */
    private static final float TIP_HEIGHT = 2;
    /** Пояснение на линии строки кода — линии не дальше этого (пункты), как строки у {@code PdfMarkdown.lines}. */
    private static final float SAME_LINE = 2.5f;
    /** Просвет между буквами пояснения шире этой доли размера — пробел. */
    private static final float SPACE_GAP = 0.2f;

    private CodeNotes() {
    }

    /**
     * Буквы страницы, разделённые на текст и пояснения к коду.
     *
     * @param text     буквы без пояснений — для строк, абзацев и кода
     * @param notes    пояснения сверху вниз
     * @param callouts части выносок — не рисунки
     */
    record Split(List<Glyph> text, List<CodeNote> notes, List<Area> callouts) {
    }

    /** Кусок строки до просвета шире {@link #SIDE_GAP} и его рамка по видимым буквам. */
    private record Run(List<Glyph> glyphs, Area area, float size) {
    }

    /** Строка кода: рамка её кода и размер шрифта. */
    private record Row(Area area, float size) {
    }

    /**
     * @param glyphs   буквы страницы
     * @param drawings нарисованные пути страницы (рамки)
     * @param body     буква основного шрифта страницы (семейство и размер)
     * @return текст, пояснения и выноски; без листингов с пояснениями — все буквы текстом
     */
    static Split split(List<Glyph> glyphs, List<Area> drawings, Predicate<Glyph> body) {
        List<Row> rows = new ArrayList<>();
        List<Run> others = new ArrayList<>();
        for (PdfMarkdown.Line line : PdfMarkdown.lines(glyphs)) {
            List<Run> runs = runs(line.glyphs());
            if (runs.isEmpty()) {
                continue;
            }
            Run first = runs.getFirst();
            boolean code = monoShare(first.glyphs()) >= CODE_SHARE && !PdfMarkdown.isMarker(visible(first.glyphs()).getFirst().text());
            if (code) {
                rows.add(new Row(first.area(), first.size()));
            }
            others.addAll(code ? runs.subList(1, runs.size()) : runs);
        }
        if (rows.isEmpty()) {
            return new Split(glyphs, List.of(), List.of());
        }
        List<List<Row>> blocks = blocks(rows);
        List<List<Area>> components = components(drawings, rows.getFirst().size());
        List<Run> textRuns = others.stream().filter(run -> share(run.glyphs(), glyph -> PdfMarkdown.isMono(glyph.font()) || body.test(glyph))
                < NOTE_MONO_SHARE).toList();
        Set<Run> seeds = new HashSet<>(textRuns.stream().filter(run -> blocks.stream().anyMatch(block -> near(run, block)
                && (beside(run, block) || !Float.isNaN(target(callout(components, run.area(), run.size()), run, block))))).toList());
        if (seeds.isEmpty()) {
            return new Split(glyphs, List.of(), List.of());
        }
        // Пояснение — строки подряд с одним левым краем, где хоть одна строка — пояснение: продолжение пояснения под
        // кодом бывает дальше от листинга и от выноски, чем его первая строка.
        List<List<Run>> noteGroups = groups(textRuns).stream().filter(group -> group.stream().anyMatch(seeds::contains)
                && group.stream().flatMap(run -> run.glyphs().stream()).filter(glyph -> Character.isLetter(glyph.text().charAt(0))).count()
                >= MIN_NOTE_LETTERS).toList();
        if (noteGroups.isEmpty()) {
            return new Split(glyphs, List.of(), List.of());
        }
        List<CodeNote> notes = new ArrayList<>();
        List<Area> callouts = new ArrayList<>();
        Set<Glyph> taken = new HashSet<>();
        for (List<Run> group : noteGroups) {
            group.forEach(run -> taken.addAll(run.glyphs()));
            Area area = group.stream().map(Run::area).reduce(Area::union).orElseThrow();
            List<Area> callout = callout(components, area, group.getFirst().size());
            callouts.addAll(callout);
            notes.add(new CodeNote(text(group), area, target(callout, new Run(List.of(), area, group.getFirst().size()), rows)));
        }
        List<Glyph> text = glyphs.stream().filter(glyph -> !taken.contains(glyph)).toList();
        return new Split(text, notes, callouts);
    }

    /** Куски строки слева направо: новый кусок — после просвета шире {@link #SIDE_GAP} размеров шрифта. */
    private static List<Run> runs(List<Glyph> line) {
        List<List<Glyph>> parts = new ArrayList<>();
        Glyph previous = null;
        for (Glyph glyph : line) {
            boolean blank = glyph.text().isBlank();
            if (!blank && (previous == null || glyph.area().x0() - previous.area().x1() > SIDE_GAP * glyph.size())) {
                parts.add(new ArrayList<>());
            }
            if (!parts.isEmpty()) {
                parts.getLast().add(glyph);
            }
            if (!blank) {
                previous = glyph;
            }
        }
        return parts.stream().map(part -> {
            List<Glyph> letters = visible(part);
            Area area = letters.stream().map(Glyph::area).reduce(Area::union).orElseThrow();
            return new Run(part, area, letters.getFirst().size());
        }).toList();
    }

    /** Строки кода подряд, не дальше {@link #BLOCK_GAP} размеров шрифта друг от друга, — листинг. */
    private static List<List<Row>> blocks(List<Row> rows) {
        List<Row> sorted = new ArrayList<>(rows);
        sorted.sort(Comparator.comparingDouble(row -> row.area().top()));
        List<List<Row>> blocks = new ArrayList<>();
        for (Row row : sorted) {
            if (!blocks.isEmpty() && row.area().top() - blocks.getLast().getLast().area().bottom() <= BLOCK_GAP * row.size()) {
                blocks.getLast().add(row);
            } else {
                blocks.add(new ArrayList<>(List.of(row)));
            }
        }
        return blocks;
    }

    /** @return кусок по высоте не дальше {@link #REACH} размеров шрифта кода от листинга */
    private static boolean near(Run run, List<Row> block) {
        float size = block.getFirst().size();
        float top = (float) block.stream().mapToDouble(row -> row.area().top()).min().orElse(0);
        float bottom = (float) block.stream().mapToDouble(row -> row.area().bottom()).max().orElse(0);
        return run.area().bottom() >= top - REACH * size && run.area().top() <= bottom + REACH * size;
    }

    /**
     * @return кусок на высоте листинга (колонтитул над листингом в начале страницы — не пояснение, Pro Spring 6) и правее
     *         кода соседних строк (не дальше {@link #NOTE_LINE_GAP} размеров по высоте; нет таких — всего листинга)
     *         больше чем на {@link #SIDE_GAP} размеров
     */
    private static boolean beside(Run run, List<Row> block) {
        float size = block.getFirst().size();
        float top = (float) block.stream().mapToDouble(row -> row.area().top()).min().orElse(0);
        float bottom = (float) block.stream().mapToDouble(row -> row.area().bottom()).max().orElse(0);
        if (run.area().bottom() < top || run.area().top() > bottom) {
            return false;
        }
        float middle = middle(run.area());
        double right = block.stream().filter(row -> Math.abs(middle(row.area()) - middle) <= NOTE_LINE_GAP * size)
                .mapToDouble(row -> row.area().x1()).max()
                .orElse(block.stream().mapToDouble(row -> row.area().x1()).max().orElse(0));
        return run.area().x0() > right + SIDE_GAP * size;
    }

    /** Куски пояснений — в пояснения: линия следующей строки не дальше {@link #NOTE_LEADING} размеров ниже, левый край тот же. */
    private static List<List<Run>> groups(List<Run> runs) {
        List<Run> sorted = new ArrayList<>(runs);
        sorted.sort(Comparator.comparingDouble(run -> run.area().top()));
        List<List<Run>> groups = new ArrayList<>();
        for (Run run : sorted) {
            List<Run> owner = null;
            for (List<Run> group : groups) {
                Run last = group.getLast();
                float below = run.area().bottom() - last.area().bottom();
                if (below > 0 && below <= NOTE_LEADING * run.size()
                        && Math.abs(run.area().x0() - last.area().x0()) <= NOTE_ALIGN * run.size()) {
                    owner = group;
                }
            }
            if (owner == null) {
                groups.add(new ArrayList<>(List.of(run)));
            } else {
                owner.add(run);
            }
        }
        return groups;
    }

    /** Части выносок — касающиеся друг друга тонкие или мелкие нарисованные пути. */
    private static List<List<Area>> components(List<Area> drawings, float size) {
        List<List<Area>> components = new ArrayList<>();
        drawings.stream().filter(part -> Math.min(part.width(), part.height()) <= THIN
                || Math.max(part.width(), part.height()) <= PART_SIZE * size).forEach(part -> {
            List<List<Area>> touching = components.stream()
                    .filter(component -> component.stream().anyMatch(other -> other.touches(part, TOUCH))).toList();
            List<Area> merged = new ArrayList<>(List.of(part));
            touching.forEach(merged::addAll);
            components.removeAll(touching);
            components.add(merged);
        });
        return components;
    }

    /**
     * @return выноска пояснения: связка частей с частью не дальше {@link #CALLOUT_REACH} размеров шрифта от пояснения.
     *         Сначала — часть слева от пояснения на его высоте (скобка у левого края; скобка соседнего пояснения лесенкой
     *         стоит выше или ниже, хоть и ближе), ближайшая; нет такой — ближайшая часть с любой стороны (стрелка от
     *         пояснения под кодом вверх); нет — пусто
     */
    private static List<Area> callout(List<List<Area>> components, Area note, float size) {
        List<Area> best = List.of();
        double nearest = Double.MAX_VALUE;
        boolean bestLeft = false;
        for (List<Area> component : components) {
            for (Area part : component) {
                double distance = gap(part, note);
                boolean left = part.x1() <= note.x0() + 1 && part.bottom() >= note.top() && part.top() <= note.bottom();
                boolean better = left && !bestLeft || left == bestLeft && distance < nearest;
                if (distance <= CALLOUT_REACH * size && better) {
                    nearest = distance;
                    best = component;
                    bestLeft = left;
                }
            }
        }
        return best;
    }

    /** @return расстояние между прямоугольниками: 0 — касаются или пересекаются */
    private static double gap(Area first, Area second) {
        double across = Math.max(0, Math.max(first.x0(), second.x0()) - Math.min(first.x1(), second.x1()));
        double down = Math.max(0, Math.max(first.top(), second.top()) - Math.min(first.bottom(), second.bottom()));
        return Math.hypot(across, down);
    }

    /**
     * @return середина строки кода, к которой относится пояснение: острие выноски (часть, дальняя от пояснения, не выше
     *         {@link #TIP_HEIGHT} размеров) попадает ровно в одну строку; без выноски — строка на линии первой строки
     *         пояснения; иначе {@link Float#NaN}
     */
    private static float target(List<Area> callout, Run first, List<Row> rows) {
        List<Row> hit;
        if (!callout.isEmpty()) {
            Area tip = callout.stream().max(Comparator.comparingDouble(part -> gap(part, first.area()))).orElseThrow();
            if (tip.height() > TIP_HEIGHT * first.size()) {
                return Float.NaN;
            }
            float y = middle(tip);
            hit = rows.stream().filter(row -> y >= row.area().top() - 1 && y <= row.area().bottom() + 1).toList();
        } else {
            hit = rows.stream().filter(row -> Math.abs(row.area().bottom() - first.area().bottom()) <= SAME_LINE).toList();
        }
        return hit.size() == 1 ? middle(hit.getFirst().area()) : Float.NaN;
    }

    /** Текст пояснения одной строкой: пробел по просвету шире {@link #SPACE_GAP} размера или по символу пробела. */
    private static String text(List<Run> group) {
        StringBuilder text = new StringBuilder();
        for (Run run : group) {
            if (!text.isEmpty() && !text.toString().endsWith("-")) {
                text.append(' ');
            }
            Glyph previous = null;
            for (Glyph glyph : run.glyphs()) {
                if (glyph.text().isBlank()) {
                    text.append(' ');
                } else {
                    if (previous != null && glyph.area().x0() - previous.area().x1() > SPACE_GAP * glyph.size()) {
                        text.append(' ');
                    }
                    text.append(glyph.text());
                    previous = glyph;
                }
            }
        }
        return text.toString().replaceAll("\\s+", " ").strip();
    }

    private static List<Glyph> visible(List<Glyph> glyphs) {
        return glyphs.stream().filter(glyph -> !glyph.text().isBlank()).toList();
    }

    private static double monoShare(List<Glyph> glyphs) {
        return share(glyphs, glyph -> PdfMarkdown.isMono(glyph.font()));
    }

    /** @return доля видимых букв, для которых верно {@code test} */
    private static double share(List<Glyph> glyphs, Predicate<Glyph> test) {
        List<Glyph> letters = visible(glyphs);
        return letters.isEmpty() ? 0 : letters.stream().filter(test).count() / (double) letters.size();
    }

    private static float middle(Area area) {
        return (area.top() + area.bottom()) / 2;
    }
}
