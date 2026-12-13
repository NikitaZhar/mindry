package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Строка страницы — видимые буквы на одной линии, слева направо, и места символов пробела между ними.
 *
 * @param glyphs буквы строки без пробелов, по возрастанию левого края
 * @param spaces места символов пробела строки (PDF ставит пробел между словами символом; на границе с кодом в
 *               строке — часто нет: просвет там — поле фона кода)
 * @param bottom линия строки (низ букв), от верха страницы
 */
public record TextLine(List<Glyph> glyphs, List<Area> spaces, float bottom) {

    /**
     * Буквы, чьи линии ближе стольких размеров шрифта, — одна строка: код в строке стоит на той же линии, степень и индекс
     * подняты или опущены примерно на треть размера («2⁸», «–2⁷»). Размер — видимый ({@link GlyphReader}, §147); 0,4
     * видимого — прежние 0,3 размера шрифта в состоянии текста (Mughal 12 и 16, Boyarsky 15 и 20).
     */
    private static final float BASELINE_SHARE = 0.4f;
    /** Просвет без символа пробела шире стольких пробелов книги — тоже пробел (поле фона кода плюс пробел). */
    private static final float WIDE_GAP_SPACES = 1.5f;
    /**
     * Между двумя разными шрифтами (не моноширинными) просвет шире стольких пробелов — пробел: конвертор теряет символ
     * пробела на смене начертания (Mughal: «Example 3.11» жирным и «Passing…» курсивом), а кернинга через смену шрифта
     * нет. Граница с кодом сюда не входит: там просвет — поле фона кода («non-`void`»).
     */
    private static final float STYLE_GAP_SPACES = 0.5f;
    /** Размер шрифта сравнивается с точностью до десятой пункта. */
    private static final float SIZE_STEP = 10;
    /** Строка, где моноширинных букв не меньше этой доли, — код (правила разбора Р5). */
    private static final double CODE_SHARE = 0.9;
    /**
     * Символ пробела стоит между буквами, если его середина — в просвете между ними (с допуском столько пунктов).
     * Середина, а не весь символ (§173): в строке, выровненной по ширине, пробел заходит под следующую букву (JLS: на
     * 0,82 pt); пробел без просвета, целиком под следующей буквой («-t rue», Boyarsky 829), — по-прежнему не пробел.
     */
    private static final float SPACE_OVERLAP = 0.5f;
    /** Кавычка кода в строке Markdown. */
    private static final char CODE_QUOTE = '`';
    /** Метка выделения Markdown (§144): курсив и жирный не различаются — решение владельца 07.12. */
    private static final char EMPHASIS_MARK = '*';
    /** Строка набрана одним стилем, если им набрано не меньше этой доли букв не моноширинным шрифтом. */
    private static final double WHOLE_STYLE_SHARE = 0.95;
    /** Цифра мельче этой доли основного размера — может быть ссылкой на сноску ({@link #isReference}). */
    private static final float REFERENCE_SHARE = 0.85f;
    /** Слово перед ссылкой — не меньше стольких букв (или букв и цифр перед знаком препинания): «d», «0.» — не слово. */
    private static final int MIN_WORD_LETTERS = 2;
    /** Знаки конца слова перед ссылкой на сноску. */
    private static final String SENTENCE_MARKS = ".,;:!?)\u201d\u2019\"";
    /** Ниже предыдущей буквы больше чем на эту долю её размера — нижний индекс, не ссылка. */
    private static final float LOWERED_SHARE = 0.1f;
    /** Знак экранирования Markdown. */
    private static final char ESCAPE = '\\';

    /**
     * Строки страницы сверху вниз.
     *
     * @param glyphs прямые буквы страницы ({@link GlyphReader}), с символами пробела
     * @return строки по возрастанию линии
     */
    public static List<TextLine> of(List<Glyph> glyphs) {
        List<Glyph> sorted = glyphs.stream().sorted(Comparator.comparingDouble(glyph -> glyph.area().bottom())).toList();
        List<List<Glyph>> groups = new ArrayList<>();
        for (Glyph glyph : sorted) {
            List<Glyph> last = groups.isEmpty() ? null : groups.getLast();
            if (last != null && Math.abs(last.getFirst().area().bottom() - glyph.area().bottom())
                    <= BASELINE_SHARE * Math.max(glyph.size(), last.getFirst().size())) {
                last.add(glyph);
            } else {
                groups.add(new ArrayList<>(List.of(glyph)));
            }
        }
        List<TextLine> lines = new ArrayList<>();
        for (List<Glyph> group : groups) {
            List<Glyph> visible = group.stream().filter(glyph -> !glyph.text().isBlank())
                    .sorted(Comparator.comparingDouble(glyph -> glyph.area().x0())).toList();
            if (!visible.isEmpty()) {
                List<Area> spaces = group.stream().filter(glyph -> glyph.text().isBlank()).map(Glyph::area).toList();
                lines.add(new TextLine(visible, spaces,
                        (float) visible.stream().mapToDouble(glyph -> glyph.area().bottom()).max().orElse(0)));
            }
        }
        return lines;
    }

    /** @return левый край строки */
    public float left() {
        return glyphs.getFirst().area().x0();
    }

    /** @return правый край строки */
    public float right() {
        return (float) glyphs.stream().mapToDouble(glyph -> glyph.area().x1()).max().orElse(0);
    }

    /** @return верх строки */
    public float top() {
        return (float) glyphs.stream().mapToDouble(glyph -> glyph.area().top()).min().orElse(bottom);
    }

    /**
     * @param wordSpace ширина пробела книги ({@link BookProfile.Text#wordSpace}); {@link Float#POSITIVE_INFINITY} — пробел
     *                  только по символу пробела (профиля ещё нет)
     * @return текст строки: пробел — где между буквами символ пробела, просвет шире {@link #WIDE_GAP_SPACES} пробелов
     *         или смена не моноширинного шрифта через просвет шире {@link #STYLE_GAP_SPACES} пробела
     */
    public String text(float wordSpace) {
        StringBuilder text = new StringBuilder(glyphs.getFirst().text());
        for (int index = 1; index < glyphs.size(); index++) {
            if (spaced(index, wordSpace)) {
                text.append(' ');
            }
            text.append(glyphs.get(index).text());
        }
        return text.toString();
    }

    /**
     * Текст строки Markdown: как {@link #text}; моноширинные куски — кодом в строке {@code `…`} (§142), выделенные —
     * {@code *…*} (§144). Выделена буква не моноширинным шрифтом базового размера, но не базового стиля (курсив, жирный —
     * имя шрифта не разбирается, правила разбора П-4); меньший или больший размер (индекс, сноска) — не выделение.
     * Знак без букв и цифр (дефис, скобка, точка) своего вида не имеет: он в выделении, только если выделены буквы по обе
     * его стороны (дефис переноса Mughal набран другим шрифтом — Hiragino). Пробел у границы куска — снаружи меток;
     * звёздочка и обратная косая черта текста (не кода) экранируются: иначе звёздочка — метка выделения («3 * 4»), а
     * черта перед меткой отменяет её («\\Line terminator» курсивом, Mughal).
     *
     * @param wordSpace ширина пробела книги ({@link BookProfile.Text#wordSpace})
     * @param baseStyle стиль, который не выделение: основной стиль книги для абзаца, стиль строки для подписи
     *                  ({@link #style}); заголовок — без выделения ({@link #headingMarkdown})
     * @param baseSize  размер этого стиля ({@link #textSize})
     * @return текст строки Markdown
     */
    public String markdown(float wordSpace, String baseStyle, float baseSize) {
        return rendered(wordSpace, kinds(baseStyle, baseSize));
    }

    /**
     * Текст заголовка Markdown (§154, решение владельца 08.12): как {@link #markdown} со стилем и размером строки, но без
     * выделения — начертание внутри заголовка — его оформление; основной стиль строки — по большинству букв
     * ({@link #style}), и где слово кода длиннее текста, выделение легло бы на текст («*Avoiding a*
     * NullPointerException», Boyarsky). Код в строке и ссылки на сноски — остаются.
     *
     * @param wordSpace ширина пробела книги ({@link BookProfile.Text#wordSpace})
     * @return текст заголовка Markdown
     */
    public String headingMarkdown(float wordSpace) {
        return rendered(wordSpace, kinds(style(), textSize()).stream()
                .map(kind -> kind == Kind.EMPHASIS ? Kind.TEXT : kind).toList());
    }

    /** @return текст строки Markdown по видам букв ({@link #kinds}) */
    private String rendered(float wordSpace, List<Kind> kinds) {
        StringBuilder text = new StringBuilder();
        Kind open = Kind.TEXT;
        for (int index = 0; index < glyphs.size(); index++) {
            Kind kind = kinds.get(index);
            if (kind != open) {
                text.append(open.close);
            }
            if (index > 0 && spaced(index, wordSpace)) {
                text.append(' ');
            }
            if (kind != open) {
                text.append(kind.open);
            }
            open = kind;
            String letters = glyphs.get(index).text();
            text.append(kind == Kind.CODE ? letters : escaped(letters));
        }
        return text.append(open.close).toString();
    }

    /** @return текст с экранированными звёздочкой и обратной косой чертой ({@link #markdown}) */
    private static String escaped(String letters) {
        StringBuilder text = new StringBuilder();
        letters.chars().forEach(letter -> {
            if (letter == EMPHASIS_MARK || letter == ESCAPE) {
                text.append(ESCAPE);
            }
            text.append((char) letter);
        });
        return text.toString();
    }

    /** Вид буквы в строке Markdown и его метки до и после куска. */
    private enum Kind {
        TEXT("", ""), CODE(String.valueOf(CODE_QUOTE), String.valueOf(CODE_QUOTE)),
        EMPHASIS(String.valueOf(EMPHASIS_MARK), String.valueOf(EMPHASIS_MARK)), REFERENCE("[^", "]");

        private final String open;
        private final String close;

        Kind(String open, String close) {
            this.open = open;
            this.close = close;
        }
    }

    /** @return вид каждой буквы ({@link #markdown}): знаки без букв и цифр — по соседям */
    private List<Kind> kinds(String baseStyle, float baseSize) {
        List<Kind> own = glyphs.stream().map(glyph -> Fonts.isMono(glyph.font()) ? Kind.CODE
                : glyph.text().codePoints().noneMatch(Character::isLetterOrDigit) ? null
                : rounded(glyph.size()) == baseSize && !styleOf(glyph).equals(baseStyle) ? Kind.EMPHASIS : Kind.TEXT)
                .toList();
        List<Kind> kinds = new ArrayList<>();
        for (int index = 0; index < own.size(); index++) {
            Kind kind = own.get(index);
            boolean inside = neighbour(own, index, -1) == Kind.EMPHASIS && neighbour(own, index, 1) == Kind.EMPHASIS;
            boolean reference = isReference(index, baseSize, index > 0 && kinds.get(index - 1) == Kind.REFERENCE);
            kinds.add(reference ? Kind.REFERENCE : kind != null ? kind : inside ? Kind.EMPHASIS : Kind.TEXT);
        }
        return kinds;
    }

    /**
     * @param index     номер буквы
     * @param baseSize  основной размер ({@link #markdown})
     * @param continued предыдущая буква — уже ссылка (номер из нескольких цифр)
     * @return буква — цифра ссылки на сноску (§150): цифра не моноширинным шрифтом мельче {@link #REFERENCE_SHARE}
     *         основного размера, прилеплена без пробела к слову (с кодом в строке) не меньше чем из
     *         {@link #MIN_WORD_LETTERS} букв («architecture.³», «`yes`.⁶», «HTTP/1.1.³⁰») или кончающемуся знаком
     *         препинания и не меньше чем из {@link #MIN_WORD_LETTERS} букв и цифр («1993.⁸», «2009,³⁹»); степень после
     *         переменной или короткого числа («d²», «0.⁵», «10⁻²») и «(¹²» — не ссылки; не ниже предыдущей буквы (нижний
     *         индекс «N₂», «EC₁» — не ссылка); или следующая цифра той же ссылки
     */
    private boolean isReference(int index, float baseSize, boolean continued) {
        Glyph glyph = glyphs.get(index);
        boolean digits = !glyph.text().isEmpty() && glyph.text().chars().allMatch(Character::isDigit);
        if (!digits || Fonts.isMono(glyph.font()) || index == 0 || rounded(glyph.size()) >= REFERENCE_SHARE * baseSize
                || spaced(index, Float.POSITIVE_INFINITY)) {
            return false;
        }
        Glyph before = glyphs.get(index - 1);
        StringBuilder word = new StringBuilder();
        for (int at = index - 1; at >= 0; at--) {
            word.insert(0, glyphs.get(at).text());
            if (at == 0 || spaced(at, Float.POSITIVE_INFINITY)) {
                break;
            }
        }
        int end = word.isEmpty() ? ' ' : word.codePointAt(word.length() - 1);
        boolean punctuated = SENTENCE_MARKS.indexOf(end) >= 0
                && word.codePoints().filter(Character::isLetterOrDigit).count() >= MIN_WORD_LETTERS;
        boolean wordEnd = word.codePoints().filter(Character::isLetter).count() >= MIN_WORD_LETTERS || punctuated;
        boolean notLowered = glyph.area().bottom() <= before.area().bottom() + LOWERED_SHARE * before.size();
        return continued || wordEnd && notLowered;
    }

    /** @return вид ближайшей буквы со своим видом в сторону {@code step} от {@code index}; её нет — {@code null} */
    private static Kind neighbour(List<Kind> own, int index, int step) {
        for (int at = index + step; at >= 0 && at < own.size(); at += step) {
            if (own.get(at) != null) {
                return own.get(at);
            }
        }
        return null;
    }

    /**
     * Строка листинга (§142): каждая буква — в своём столбце от левого края кода (столбец — ширина моноширинной буквы),
     * отступ и выравнивание сохраняются; между словами — не меньше одного пробела ({@link #text}).
     *
     * @param codeLeft  левый край кода страницы ({@link BookProfile.Column#codeLeft})
     * @param charWidth ширина моноширинной буквы книги ({@link BookProfile.Code#charWidth}) — если в строке нет
     *                  моноширинных букв; есть — ширина её букв ({@link #monoWidth}, §173)
     * @param wordSpace ширина пробела книги
     * @return текст строки с пробелами отступа
     */
    public String codeText(float codeLeft, float charWidth, float wordSpace) {
        float width = monoWidth().orElse(charWidth);
        StringBuilder text = new StringBuilder();
        for (int index = 0; index < glyphs.size(); index++) {
            int column = Math.max(0, Math.round((glyphs.get(index).area().x0() - codeLeft) / width));
            int least = index > 0 && spaced(index, wordSpace) ? text.length() + 1 : text.length();
            text.append(" ".repeat(Math.max(column, least) - text.length()));
            text.append(glyphs.get(index).text());
        }
        return text.toString();
    }

    /**
     * @return самая частая ширина моноширинной буквы строки (с точностью до десятой); моноширинных нет — пусто. Код в
     *         книге бывает разного размера (§173, JLS: в тексте — Courier 8, ширина 4,8; листинги — Courier 9, 5,4):
     *         по ширине книги буквы листинга легли бы в узкие столбцы с пробелами внутри слов («args.le ngth»).
     *         Буквы нулевой ширины (шрифт без ширин) не считаются: отступ в буквах делился бы на 0
     */
    Optional<Float> monoWidth() {
        Map<Float, Long> widths = glyphs.stream()
                .filter(glyph -> Fonts.isMono(glyph.font()) && !glyph.text().isBlank() && glyph.area().width() > 0)
                .collect(Collectors.groupingBy(glyph -> Math.round(glyph.area().width() / glyph.text().length() * SIZE_STEP)
                        / SIZE_STEP, Collectors.counting()));
        return widths.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
    }

    /** @return ширина первого слова строки — от первой буквы до первого пробела ({@link #text}) */
    public float firstWordWidth(float wordSpace) {
        return glyphs.get(wordEnd(wordSpace) - 1).area().x1() - left();
    }

    /** @return первое слово строки — буквы до первого пробела ({@link #text}) */
    public String firstWord(float wordSpace) {
        return glyphs.subList(0, wordEnd(wordSpace)).stream().map(Glyph::text).collect(Collectors.joining());
    }

    /** @return строка без первого слова (маркер пункта снят, §145); слово одно — пусто */
    public Optional<TextLine> withoutFirstWord(float wordSpace) {
        int end = wordEnd(wordSpace);
        return end == glyphs.size() ? Optional.empty()
                : Optional.of(new TextLine(List.copyOf(glyphs.subList(end, glyphs.size())), spaces, bottom));
    }

    /** @return номер буквы после первого слова */
    private int wordEnd(float wordSpace) {
        int end = 1;
        while (end < glyphs.size() && !spaced(end, wordSpace)) {
            end++;
        }
        return end;
    }

    /** @return перед буквой {@code index} — пробел */
    private boolean spaced(int index, float wordSpace) {
        Glyph before = glyphs.get(index - 1);
        Glyph after = glyphs.get(index);
        float from = before.area().x1();
        float to = after.area().x0();
        boolean styleChange = !before.font().equals(after.font()) && !Fonts.isMono(before.font()) && !Fonts.isMono(after.font());
        return to - from > WIDE_GAP_SPACES * wordSpace || styleChange && to - from > STYLE_GAP_SPACES * wordSpace
                || spaces.stream().anyMatch(space -> (space.x0() + space.x1()) / 2 >= from - SPACE_OVERLAP
                        && (space.x0() + space.x1()) / 2 <= to + SPACE_OVERLAP);
    }

    /** @return строка — код: моноширинных букв не меньше {@link #CODE_SHARE} (шрифт — по имени, {@link Fonts}) */
    public boolean isCode() {
        return glyphs.stream().filter(glyph -> Fonts.isMono(glyph.font())).count() >= CODE_SHARE * glyphs.size();
    }

    /**
     * @param bodySize размер основного шрифта книги ({@link BookProfile.Text#bodySize})
     * @return строка основного текста: не код и набрана основным размером ({@link #textSize})
     */
    public boolean isBody(float bodySize) {
        return !isCode() && textSize() == bodySize;
    }

    /**
     * @return самый частый размер шрифта букв не моноширинным шрифтом (с точностью до десятой); их нет — 0. Начертание
     *         не учитывается (правила разбора П-3): курсив и жирный основного размера — тот же основной текст.
     */
    public float textSize() {
        Map<Float, Long> sizes = glyphs.stream().filter(glyph -> !Fonts.isMono(glyph.font()))
                .collect(Collectors.groupingBy(glyph -> rounded(glyph.size()), TreeMap::new, Collectors.counting()));
        return sizes.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(0f);
    }

    /**
     * @return стиль строки — шрифт и размер, которыми набрано больше всего букв не моноширинным шрифтом
     *         («PT-Serif-Bold|16.0»); имя шрифта не разбирается (правила разбора П-4); их нет — пустая строка
     */
    public String style() {
        return glyphs.stream().filter(glyph -> !Fonts.isMono(glyph.font())).collect(Collectors.groupingBy(TextLine::styleOf,
                TreeMap::new, Collectors.counting())).entrySet().stream().max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse("");
    }

    /** @return строка набрана одним стилем ({@link #style}): им набрано не меньше {@link #WHOLE_STYLE_SHARE} букв */
    public boolean isWholeStyle() {
        String style = style();
        List<Glyph> text = glyphs.stream().filter(glyph -> !Fonts.isMono(glyph.font())).toList();
        return !text.isEmpty() && text.stream().filter(glyph -> styleOf(glyph).equals(style)).count()
                >= WHOLE_STYLE_SHARE * text.size();
    }

    /**
     * @return семейство шрифта ({@link Fonts#family}), если все буквы не моноширинным шрифтом набраны им; иначе пусто
     */
    public Optional<String> family() {
        List<String> families = glyphs.stream().filter(glyph -> !Fonts.isMono(glyph.font()))
                .map(glyph -> Fonts.family(glyph.font())).distinct().toList();
        return families.size() == 1 ? Optional.of(families.get(0)) : Optional.empty();
    }

    /** @return буквы не моноширинным шрифтом есть, и все — одного размера (с точностью до десятой) */
    public boolean isOneSize() {
        return glyphs.stream().filter(glyph -> !Fonts.isMono(glyph.font())).map(glyph -> rounded(glyph.size()))
                .distinct().count() == 1;
    }

    /** @return хоть одна буква не моноширинным шрифтом набрана этим стилем ({@link #styleOf}) */
    public boolean hasStyle(String style) {
        return glyphs.stream().filter(glyph -> !Fonts.isMono(glyph.font())).anyMatch(glyph -> styleOf(glyph).equals(style));
    }

    /** @return стиль буквы — шрифт и размер с точностью до десятой */
    static String styleOf(Glyph glyph) {
        return glyph.font() + "|" + rounded(glyph.size());
    }

    /** @return размер шрифта с точностью до десятой пункта */
    static float rounded(float size) {
        return Math.round(size * SIZE_STEP) / SIZE_STEP;
    }
}
