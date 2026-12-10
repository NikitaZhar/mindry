package com.mindry.pdf;

import com.mindry.pdfparse.Area;
import com.mindry.pdfparse.Bookmark;
import com.mindry.pdfparse.Glyph;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.mindry.text.Footnotes;

/**
 * Сборка Markdown из прочитанных страниц PDF — по шрифтам и положению строк, без догадок по смыслу текста.
 * Правила — {@code docs/правила разбора PDF.md}; проверяются регрессией по девяти книгам ({@code scripts/pdf-regression.sh},
 * {@code scripts/pdf-check.py}). Без PDF и без базы — проверяется тестом.
 * <ul>
 *   <li><b>Код.</b> Строка почти целиком моноширинным шрифтом — строка кода; строки подряд — блок {@code ```};
 *   отступы — от левого края текста своей страницы (у чётных и нечётных страниц он разный, листинг переходит со
 *   страницы на страницу; {@link #margins}), пробелы — по просветам в ширинах моноширинной буквы; пустых строк
 *   в блоке нет (решение владельца 03.12). Язык блока не ставится (решение владельца 03.12): подпись по технологии источника была неверной
 *   (YAML как {@code java}). Пояснения сбоку от кода ({@link CodeNotes}) — списком под блоком: «- `строка` — пояснение»,
 *   строка — только если ясна по выноске. Моноширинный кусок внутри обычной строки — {@code `код`}.</li>
 *   <li><b>Заголовки.</b> Строка шрифтом заголовка: жирный другого семейства не меньше основного, жирный крупнее
 *   основного, или любой шрифт в 1.3 раза крупнее; уровни — три крупнейших размера. Отдельно стоящая короткая
 *   строка жирным шрифтом основного текста — заголовок уровнем ниже.</li>
 *   <li><b>Абзацы.</b> Новый абзац — по любому признаку: расстояние между линиями строк заметно больше обычного
 *   межстрочного интервала (самого частого); отступ первой строки (метка «1.4», «a)» в начале строки не считается);
 *   предыдущая строка короткая и кончается «.», «!», «?» или «:». Перенос «-» склеивается; перенос по слогам
 *   («en‐ forces») — без дефиса.</li>
 *   <li><b>Врезок нет</b> (решение владельца 02.12): «NOTE», «TIP» и текст заметок — обычные абзацы, значки не
 *   выводятся; выделить заметку пользователь может сам.</li>
 *   <li><b>Сноски.</b> Мелкая цифра, поднятая над строкой, — ссылка {@code [^N]}; строка, начинающаяся мелкой цифрой, —
 *   текст сноски {@code [^N]: …}; тексты сносок ставятся перед заголовком, следующим за ссылкой, метки без повторов между главами ({@link Footnotes}).</li>
 *   <li><b>Мусор.</b> Сначала колонтитулы элементом ({@link #outsideBlock}): всё выше и ниже блока основного текста
 *   фрагмента, если такие строки есть хотя бы на половине страниц (фрагмент от 4 страниц). Затем — колонтитулы,
 *   которые остались: строки в верхней и нижней 15% страницы, повторённые хотя бы на двух страницах
 *   (цифры не сравниваются), и строки поля с номером этой страницы в начале или в конце: номер книги = номер страницы
 *   фрагмента + сдвиг, сдвиг — по повторённым колонтитулам («Chapter summary CHAPTER 1 61» встречается раз в главе),
 *   кроме строк основного шрифта («…the value is 61» внизу страницы 61 — текст); номер страницы в поле; строки по шаблонам из настроек (водяные знаки и т. п.).</li>
 *   <li><b>Рисунки и таблицы</b> — картинками на своём месте: {@code ![текст таблицы](figure:N)}.</li>
 * </ul>
 */
public final class PdfMarkdown {

    /** Ссылка на картинку в собранном тексте до сохранения: {@code figure:N}, N — номер в {@link Result#figures()} с 1. */
    public static final String FIGURE_LINK = "figure:";
    /** Вид куска строки обычным шрифтом ({@link #kind}). */
    static final String TEXT_KIND = "text";

    /**
     * Метка моноширинности перед именем шрифта строки кода, узнанной по фону ({@code PdfReader.onStripes}): шрифт таких
     * строк не моноширинный, а {@link #isMono} по метке считает их кодом.
     */
    static final String CODE_FONT = "Mono:";
    /** Моноширинный шрифт (код); «Typewriter» — LucidaSansTypewriterStd, запросы REST у Pluta. */
    private static final Pattern MONO = Pattern.compile("(?i)mono|courier|code|menlo|consol|typewriter");
    /** Метка варианта ответа в начале строки («A. _», «1.») — такая строка не заголовок. */
    private static final Pattern OPTION = Pattern.compile("^([A-Za-z]|\\d{1,3})[.)]\\s");
    private static final Pattern BOLD = Pattern.compile("(?i)bold|black|heavy|semibold");
    private static final Pattern ITALIC = Pattern.compile("(?i)italic|oblique|-it$");
    private static final Pattern CAPTION = Pattern.compile("^(FIGURE|TABLE|Figure|Table|Listing|Example)[\\s\\u00A0]*\\d");
    /**
     * Маркеры списка из знаков препинания (Р4): точка, кружок, квадратик, тире. Остальные маркеры — по классу Unicode:
     * символ (■, ✓) или знак частной области U+E000–U+F8FF (символьные шрифты: Wingdings2 — U+F0A1).
     */
    private static final String MARKER_PUNCTUATION = "•◦▪●·–";
    /** Буквы слова: для словаря склейки переносов (Р3). */
    private static final Pattern WORD = Pattern.compile("\\p{L}+");
    /** Слово, перенесённое в конце абзаца: буквы перед «-». */
    private static final Pattern WORD_BEFORE_HYPHEN = Pattern.compile("(\\p{L}+)-$");
    /** Начало следующей строки: буквы перенесённого слова. */
    private static final Pattern WORD_START = Pattern.compile("^\\p{L}+");
    private static final Pattern MARKDOWN_SPECIAL = Pattern.compile("([\\\\`*_<\\[\\]])");
    /** Конец абзаца — адрес, перенесённый на следующую строку после «/» или «-»: строка продолжает адрес без пробела. */
    private static final Pattern BROKEN_URL = Pattern.compile("https?://\\S*[/-]$");
    /** Знак или цифра в слове — оно часть адреса, а не обычное слово текста. */
    private static final Pattern URL_TAIL = Pattern.compile("[\\d/.\\-_?=#&%~]");
    private static final Pattern PAGE_NUMBER = Pattern.compile("^(\\d{1,4}|[ivxlcdm]{1,8})$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    /** Номер в начале или в конце строки поля: «61» в «Chapter summary CHAPTER 1 61», «60» в «60 CHAPTER 1 …». */
    private static final Pattern EDGE_NUMBER = Pattern.compile("^(\\d{1,4})\\s|\\s(\\d{1,4})$");
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?:]\\W*$");
    /** Номер пункта или варианта ответа перед кодом: «3.», «12.», «B.», «a)» (§129). */
    private static final Pattern ITEM_LABEL = Pattern.compile("\\d{1,3}[.)]|[A-Za-z][.)]");
    /** Знак препинания в конце строки, после которого строка — текст, а не код, если он набран обычным шрифтом (§127). */
    private static final Pattern TRAILING_PUNCTUATION = Pattern.compile("[.,:;!?]");
    /** Метка в начале строки с висячим отступом: «1.4», «12.», «a)». */
    private static final Pattern LABEL = Pattern.compile("\\d{1,3}(\\.\\d{1,3})*[.)]?|[A-Za-z][.)]");
    /** Перенос по слогам на конце строки (дефис U+2010 или мягкий перенос) перед продолжением слова. */
    private static final Pattern SYLLABLE_BREAK = Pattern.compile("[\\u2010\\u00AD](\\* \\*)? (?=\\p{Ll})");

    private static final double CODE_SHARE = 0.9;
    private static final float SAME_LINE = 2.5f;
    private static final float SPACE_GAP = 0.2f;
    /** Поднятые над строкой буквы мельче этой доли основного размера — номер сноски. */
    private static final float SUPERSCRIPT_SHARE = 0.8f;
    private static final float PARAGRAPH_SPACING = 1.25f;
    /**
     * Межстрочный интервал строки — не меньше её размера шрифта во столько раз: порог нового абзаца, когда интервал
     * фрагмента меньше (или не измерен).
     */
    private static final float MIN_LINE_SPACING = 1.25f;
    /** Продолжение текста сноски — не дальше стольких размеров основного шрифта от предыдущей строки. */
    private static final float FOOTNOTE_SPACING = 1.6f;
    /** Точность левого края текста страниц ({@link #margins}), пункты. */
    private static final float MARGIN_STEP = 0.5f;
    /** Пояснение к блоку кода — не дальше стольких высот строки кода выше первой или ниже последней строки блока. */
    private static final float NOTE_REACH = 3;
    /** Символ пробела в коде — пробел, если просвет между буквами вокруг него не уже этого (пункты). */
    private static final float MIN_SPACE_WIDTH = 1;
    static final float HEADING_JOIN_SPACING = 1.6f;
    private static final float DEFAULT_LEADING = 1.2f;
    private static final float INDENT_SHARE = 0.8f;
    private static final float SHORT_LINE_SHARE = 3;
    /** Тот же шрифт крупнее основного во столько раз — заголовок. */
    private static final float HEADING_SIZE_RATIO = 1.3f;
    static final int HEADING_LEVELS = 3;
    static final int MAX_LEVEL = 6;
    /** Строка заголовка — не короче (букв): одиночный знак другим шрифтом — не заголовок. */
    static final int MIN_HEADING_GLYPHS = 3;
    private static final float MARGIN_SHARE = 0.15f;
    private static final int RUNNING_PAGES = 2;
    /** Колонтитул есть у книги, если строки вне блока текста — хотя бы на такой доле страниц фрагмента. */
    private static final float RUNNING_SHARE = 0.5f;
    /**
     * Блок текста определяется по фрагменту не короче стольких страниц: на одной-двух страницах верх блока — первая строка
     * текста, и заголовок над ней казался бы колонтитулом. Короче — колонтитулы по повтору и номеру страницы.
     */
    private static final int BLOCK_PAGES = 4;
    /** Строка основного текста для границ блока — не короче стольких букв (не номер, не одно слово). */
    private static final int BLOCK_LINE_GLYPHS = 20;
    /** Продолжение сноски — в нижней части страницы, ниже этой доли высоты. */
    private static final float FOOTNOTE_AREA = 0.6f;
    private static final int LABEL_LOOKAHEAD = 7;
    private static final float SIZE_STEP = 10;

    private PdfMarkdown() {
    }

    /**
     * @param markdown собранный текст; картинки — ссылками {@code figure:N}
     * @param figures  картинки по порядку
     */
    public record Result(String markdown, List<Figure> figures) {
    }

    /**
     * @param pages прочитанные страницы по порядку
     * @param junk  шаблоны строк-мусора (водяные знаки, служебные надписи) — такие строки удаляются
     * @return текст и картинки
     */
    public static Result build(List<PdfPage> pages, List<Pattern> junk) {
        Body body = Body.of(pages);
        List<List<Line>> lines = withoutJunk(pages, pages.stream().map(page -> lines(page.glyphs(), body.size())).toList(), junk, body);
        List<List<Bookmark>> bookmarks = pages.stream().map(PdfPage::bookmarks).toList();
        Style style = new Style(body, headingLevels(lines, body), leading(lines, body), BookmarkOutline.of(lines, bookmarks, body));
        Writer writer = new Writer(style, words(lines), margins(lines, body));
        for (int index = 0; index < pages.size(); index++) {
            writer.page(lines.get(index), pages.get(index));
        }
        return writer.finish();
    }

    /**
     * Левый край текста чётных и нечётных страниц фрагмента — от него отступы кода (§87): самый частый левый край строк
     * основного шрифта на всех страницах той же чётности (с точностью {@link #MARGIN_STEP} пункта). Край одной страницы
     * ненадёжен: на ней бывает только врезка с отступом (Lauret, стр. 204), а код — у поля. Страниц одной чётности без
     * основного текста нет — край другой; нет нигде — 0.
     *
     * @return край для страниц с чётным индексом во фрагменте и с нечётным
     */
    private static float[] margins(List<List<Line>> pages, Body body) {
        float[] margins = new float[2];
        for (int parity = 0; parity < 2; parity++) {
            Map<Float, Integer> counts = new HashMap<>();
            for (int index = parity; index < pages.size(); index += 2) {
                pages.get(index).stream().filter(body::isBodyLine).map(PdfMarkdown::firstVisible).filter(Objects::nonNull)
                        .forEach(glyph -> counts.merge(Math.round(glyph.area().x0() / MARGIN_STEP) * MARGIN_STEP, 1, Integer::sum));
            }
            margins[parity] = counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(Float.NaN);
        }
        for (int parity = 0; parity < 2; parity++) {
            if (Float.isNaN(margins[parity])) {
                margins[parity] = Float.isNaN(margins[1 - parity]) ? 0 : margins[1 - parity];
            }
        }
        return margins;
    }

    /**
     * Слова фрагмента строчными — словарь склейки переносов (Р3): перенос «con-» + «suming» склеивается без дефиса,
     * только если слово «consuming» встречается в этом же фрагменте. Текст всей книги не читается (решение владельца 02.12).
     */
    private static Set<String> words(List<List<Line>> pages) {
        Set<String> words = new HashSet<>();
        pages.forEach(lines -> lines.forEach(line -> WORD.matcher(spaced(line).toLowerCase(Locale.ROOT)).results()
                .forEach(word -> words.add(word.group()))));
        return words;
    }

    /**
     * @return стиль строки (П-4 правил разбора PDF): шрифт и размер большинства её не моноширинных букв; если все буквы
     *         моноширинные — первой буквы
     */
    static String styleOf(List<Glyph> visible) {
        Map<String, Integer> counts = new HashMap<>();
        visible.stream().filter(glyph -> !isMono(glyph.font()))
                .forEach(glyph -> counts.merge(glyph.font() + "|" + rounded(glyph.size()), 1, Integer::sum));
        return counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
                .orElse(visible.isEmpty() ? "" : visible.getFirst().font() + "|" + rounded(visible.getFirst().size()));
    }

    /** @return знак — маркер списка (Р4): символ, знак частной области Unicode или точка/тире из {@link #MARKER_PUNCTUATION} */
    static boolean isMarker(String text) {
        if (text.length() != 1) {
            return false;
        }
        int type = Character.getType(text.charAt(0));
        return type == Character.OTHER_SYMBOL || type == Character.PRIVATE_USE || MARKER_PUNCTUATION.indexOf(text.charAt(0)) >= 0;
    }

    /**
     * @return строка — пункт списка (Р4): первый знак — маркер, за ним пробел или табуляция (Mughal: маркер «•» шириной
     *         до самого текста, просвета нет) или просвет больше пробела между буквами
     */
    static boolean isBulletLine(Line line) {
        // Неразрывный пробел после маркера (Building REST APIs with Spring Boot 4.0: «●» и несколько U+00A0) — тоже пробел.
        List<Glyph> visible = line.glyphs().stream().filter(glyph -> !glyph.text().replace('\u00A0', ' ').isBlank()).toList();
        if (visible.size() < 2 || !isMarker(visible.getFirst().text())) {
            return false;
        }
        int marker = line.glyphs().indexOf(visible.getFirst());
        boolean spaced = marker + 1 < line.glyphs().size() && line.glyphs().get(marker + 1).text().replace('\u00A0', ' ').isBlank();
        return spaced || visible.get(1).area().x0() - visible.getFirst().area().x1() > SPACE_GAP * visible.get(1).size();
    }

    /** @return шрифт моноширинный (код) */
    static boolean isMono(String font) {
        return MONO.matcher(font).find();
    }

    /** @return вид куска строки по шрифту: {@code code}, {@code bold}, {@code italic} или {@link #TEXT_KIND} */
    static String kind(String font) {
        if (isMono(font)) {
            return "code";
        }
        if (BOLD.matcher(font).find()) {
            return "bold";
        }
        return ITALIC.matcher(font).find() ? "italic" : TEXT_KIND;
    }

    /** Строка страницы: буквы слева направо и её линия. */
    record Line(List<Glyph> glyphs, float bottom) {
    }

    /**
     * Основной шрифт текста.
     *
     * @param family семейство и размер — больше всего букв
     * @param size   размер основного текста
     * @param style  стиль основного текста ({@link #styleOf}): шрифт этого семейства и размера, которым набрано больше всего букв
     */
    record Body(String family, float size, String style) {

        static Body of(List<PdfPage> pages) {
            Map<String, Integer> counts = new HashMap<>();
            for (PdfPage page : pages) {
                for (Glyph glyph : page.glyphs()) {
                    if (!glyph.text().isBlank()) {
                        counts.merge(familyOf(glyph.font()) + "|" + rounded(glyph.size()), 1, Integer::sum);
                    }
                }
            }
            String body = counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("|0");
            String family = body.substring(0, body.lastIndexOf('|'));
            float size = Float.parseFloat(body.substring(body.lastIndexOf('|') + 1));
            Map<String, Integer> styles = new HashMap<>();
            pages.forEach(page -> page.glyphs().stream().filter(glyph -> !glyph.text().isBlank()
                    && familyOf(glyph.font()).equals(family) && rounded(glyph.size()) == size)
                    .forEach(glyph -> styles.merge(glyph.font() + "|" + size, 1, Integer::sum)));
            String style = styles.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
            return new Body(family, size, style);
        }

        /**
         * Шрифт заголовка: жирный другого семейства не меньше основного, жирный того же семейства крупнее основного,
         * или любой (не моноширинный) в 1.3 раза крупнее основного. Не жирный другой шрифт размера основного — обычный абзац (Р8).
         */
        boolean isHeadingFont(String font, float size) {
            if (isMono(font) || size < this.size) {
                return false;
            }
            if (size >= HEADING_SIZE_RATIO * this.size) {
                return true;
            }
            return BOLD.matcher(font).find() && (!familyOf(font).equals(family) || size > this.size);
        }

        boolean isBodyLine(Line line) {
            Glyph first = firstVisible(line);
            return first != null && familyOf(first.font()).equals(family) && rounded(first.size()) == size;
        }

        /** @return буква мельче основного шрифта, поднятая над линией строки, не моноширинная — номер сноски */
        boolean isRaised(Glyph glyph, float lineBottom) {
            return glyph.size() < SUPERSCRIPT_SHARE * size && !isMono(glyph.font()) && glyph.area().bottom() < lineBottom - 1;
        }
    }

    /**
     * Всё, что измерено на фрагменте: основной шрифт, размеры заголовков по уровням (когда у PDF нет закладок),
     * межстрочный интервал, уровни по закладкам.
     */
    private record Style(Body body, Map<Float, Integer> levels, float leading, BookmarkOutline outline) {
    }

    /**
     * Строка заголовка: все не моноширинные буквы — шрифтом заголовка ({@link Body#isHeadingFont}) размера
     * {@link #headingSize}; другого размера — только цифры (номер главы крупнее названия: Mughal «Pattern Matching for
     * Java Objects 1»). Моноширинные слова внутри заголовка не мешают («… with the {@code instanceof} Pattern Match
     * Operator», Mughal; «Use of {@code FactoryBeans}», Pro Spring 6 — кода больше половины букв): строка, где кода
     * не меньше {@link #CODE_SHARE}, — строка кода ещё до заголовков ({@link Writer#line}).
     */
    static boolean isHeadingLine(List<Glyph> visible, Body body) {
        List<Glyph> letters = visible.stream().filter(glyph -> !isMono(glyph.font())).toList();
        if (letters.isEmpty()) {
            return false;
        }
        float size = headingSize(visible);
        return letters.stream().allMatch(glyph -> body.isHeadingFont(glyph.font(), rounded(glyph.size()))
                && (rounded(glyph.size()) == size || Character.isDigit(glyph.text().charAt(0))));
    }

    /**
     * Выделенная строка не мельче основного шрифта — все не моноширинные буквы жирные или курсивные (номер раздела
     * может быть обычным) — заголовок, только если совпала с закладкой: у JLS 21 подразделы набраны размера основного
     * текста — жирным («4.2.5 The {@code boolean} Type and boolean Values») или курсивом («5.1.6.1 Allowed Narrowing
     * Reference Conversion»), а по одному шрифту это не заголовок ({@link Body#isHeadingFont}).
     */
    static boolean isBoldLine(List<Glyph> visible, Body body) {
        List<Glyph> letters = visible.stream().filter(glyph -> !isMono(glyph.font()) && Character.isLetter(glyph.text().charAt(0)))
                .toList();
        return !letters.isEmpty() && letters.stream().allMatch(glyph -> (BOLD.matcher(glyph.font()).find()
                || ITALIC.matcher(glyph.font()).find()) && rounded(glyph.size()) >= body.size());
    }

    /** @return размер большинства не моноширинных букв строки (все моноширинные — первой буквы) */
    static float headingSize(List<Glyph> visible) {
        Map<Float, Integer> counts = new HashMap<>();
        visible.stream().filter(glyph -> !isMono(glyph.font()))
                .forEach(glyph -> counts.merge(rounded(glyph.size()), 1, Integer::sum));
        return counts.entrySet().stream().max(Map.Entry.<Float, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).orElse(visible.isEmpty() ? 0 : rounded(visible.getFirst().size()));
    }


    /**
     * Строки страницы. Мелкие не моноширинные буквы (номера сносок, метка подписи «FIGURE 1-2» мельче её текста) не
     * образуют своей строки, а приклеиваются к строке, в высоту которой попадают, — кусками ({@link #smallRuns}):
     * кусок приклеивается целиком или остаётся своей строкой целиком.
     */
    static List<Line> lines(List<Glyph> glyphs, float bodySize) {
        List<Glyph> regular = new ArrayList<>();
        Set<Glyph> small = new HashSet<>();
        for (Glyph glyph : glyphs) {
            (glyph.size() < SUPERSCRIPT_SHARE * bodySize && !isMono(glyph.font()) ? small : regular).add(glyph);
        }
        List<List<Glyph>> rows = new ArrayList<>(group(regular));
        List<Glyph> alone = new ArrayList<>();
        for (List<Glyph> run : smallRuns(small, bodySize)) {
            List<Glyph> host = hostRow(rows, run, bodySize);
            if (host == null) {
                alone.addAll(run);
            } else {
                host.addAll(run);
            }
        }
        rows.addAll(group(alone));
        List<Line> lines = new ArrayList<>();
        for (List<Glyph> row : rows) {
            float bottom = (float) row.stream().filter(glyph -> !small.contains(glyph) || row.size() == 1)
                    .mapToDouble(glyph -> glyph.area().bottom()).max().orElse(row.getFirst().area().bottom());
            List<Glyph> sorted = new ArrayList<>(row);
            sorted.sort(Comparator.comparingDouble(glyph -> glyph.area().x0()));
            lines.add(new Line(sorted, bottom));
        }
        lines.sort(Comparator.comparingDouble(Line::bottom));
        return lines;
    }

    /** @return строки страницы без учёта сносок (поднятые цифры не отделяются) — для {@code PdfReader} */
    static List<Line> lines(List<Glyph> glyphs) {
        return lines(glyphs, 0);
    }

    private static List<List<Glyph>> group(List<Glyph> glyphs) {
        List<Glyph> sorted = new ArrayList<>(glyphs);
        sorted.sort(Comparator.comparingDouble((Glyph glyph) -> glyph.area().bottom()).thenComparingDouble(glyph -> glyph.area().x0()));
        List<List<Glyph>> rows = new ArrayList<>();
        float last = Float.NaN;
        for (Glyph glyph : sorted) {
            if (!rows.isEmpty() && Math.abs(last - glyph.area().bottom()) <= SAME_LINE) {
                rows.getLast().add(glyph);
            } else {
                rows.add(new ArrayList<>(List.of(glyph)));
                last = glyph.area().bottom();
            }
        }
        return rows;
    }

    /**
     * Мелкие буквы — кусками: буквы на одной линии подряд, без промежутка больше основного размера. Раньше буквы
     * приклеивались по одной, в порядке {@code HashSet}, а край строки рос с каждой приклеенной: дальние от текста буквы
     * метки подписи (Pluta: «F» в «FIGURE 1-2», «A» в «TABLE 1-5») оставались своей строкой и вставали после подписи.
     *
     * @return куски по порядку: сверху вниз, слева направо
     */
    private static List<List<Glyph>> smallRuns(Set<Glyph> small, float bodySize) {
        List<List<Glyph>> runs = new ArrayList<>();
        for (List<Glyph> row : group(new ArrayList<>(small))) {
            row.sort(Comparator.comparingDouble(glyph -> glyph.area().x0()));
            Glyph previous = null;
            for (Glyph glyph : row) {
                if (previous == null || glyph.area().x0() - previous.area().x1() > bodySize) {
                    runs.add(new ArrayList<>());
                }
                runs.getLast().add(glyph);
                previous = glyph;
            }
        }
        return runs;
    }

    /**
     * @return строка, в высоту которой попадает середина куска мелких букв, с которой кусок пересекается по высоте и до
     *         которой достаёт по ширине (не дальше трёх основных размеров от её края); {@code null} — такой нет.
     *         Пересечение по высоте (§167): поднятый номер сноски и метка подписи на линии строки заходят в её высоту;
     *         строка, целиком набранная мелким шрифтом над другой (шаблон синтаксиса Mughal, стр. 364: курсив 8,6 при
     *         тексте 12, просвет 3 пункта), — нет: она остаётся своей строкой, а не перемешивается с нижней по x.
     */
    private static List<Glyph> hostRow(List<List<Glyph>> rows, List<Glyph> run, float bodySize) {
        double top = run.stream().mapToDouble(glyph -> glyph.area().top()).min().orElse(0);
        double low = run.stream().mapToDouble(glyph -> glyph.area().bottom()).max().orElse(0);
        double middle = (top + low) / 2;
        double start = run.getFirst().area().x0();
        double end = run.getLast().area().x1();
        for (List<Glyph> row : rows) {
            float bottom = row.getFirst().area().bottom();
            double rowTop = row.stream().mapToDouble(each -> each.area().top()).min().orElse(bottom);
            double rowLow = row.stream().mapToDouble(each -> each.area().bottom()).max().orElse(bottom);
            double left = row.stream().mapToDouble(each -> each.area().x0()).min().orElse(0);
            double right = row.stream().mapToDouble(each -> each.area().x1()).max().orElse(0);
            if (middle >= bottom - 1.2 * bodySize && middle <= bottom + 1 && low > rowTop && top < rowLow
                    && end >= left - 3 * bodySize && start <= right + 3 * bodySize) {
                return row;
            }
        }
        return null;
    }

    /** Строки без колонтитулов, номеров страниц и строк-мусора по шаблонам. */
    private static List<List<Line>> withoutJunk(List<PdfPage> pages, List<List<Line>> read, List<Pattern> junk, Body body) {
        List<List<Line>> lines = outsideBlock(read.stream().map(page -> page.stream().map(line -> stripJunk(line, junk))
                .filter(Objects::nonNull).toList()).toList(), body);
        Map<String, Integer> repeats = new HashMap<>();
        for (int index = 0; index < pages.size(); index++) {
            float height = pages.get(index).height();
            lines.get(index).stream().filter(line -> inMargin(line, height) && !isCodeLine(line)).map(PdfMarkdown::runningKey).distinct()
                    .forEach(key -> repeats.merge(key, 1, Integer::sum));
        }
        Integer offset = pageOffset(pages, lines, repeats);
        List<List<Line>> kept = new ArrayList<>();
        for (int index = 0; index < pages.size(); index++) {
            float height = pages.get(index).height();
            Integer expected = offset == null ? null : index + offset;
            List<Bookmark> marks = pages.get(index).bookmarks();
            kept.add(lines.get(index).stream().filter(line -> {
                String text = plain(line);
                // Строка в поле с номером этой страницы на краю — колонтитул, даже если совпала с закладкой раздела,
                // начатого на этой странице (Lauret стр. 53: «1.6 Designing APIs step by step 15»): у заголовка номера
                // страницы нет.
                // Строка основного текста — того же стиля, что основной текст (шрифт с начертанием): колонтитул Lauret
                // набран тем же семейством и размером, но полужирным курсивом.
                boolean bodyText = styleOf(visible(line)).equals(body.style());
                boolean numbered = expected != null && !bodyText && expected.equals(edgeNumber(spaced(line)));
                return !inMargin(line, height) || isCodeLine(line) || isBookmarkTitle(line, marks) && !numbered
                        || (repeats.getOrDefault(runningKey(line), 0) < RUNNING_PAGES && !PAGE_NUMBER.matcher(text).matches()
                        && (expected == null || bodyText || !expected.equals(edgeNumber(spaced(line)))));
            }).toList());
        }
        return kept;
    }

    /**
     * Сдвиг нумерации книги относительно страниц фрагмента — по колонтитулам, повторённым хотя бы на двух страницах:
     * номер на краю такого колонтитула минус номер страницы во фрагменте. Сдвиг — самый частый, если он встретился
     * хотя бы на двух страницах; иначе {@code null} (колонтитулов с номером нет — правило не применяется).
     */
    private static Integer pageOffset(List<PdfPage> pages, List<List<Line>> lines, Map<String, Integer> repeats) {
        Map<Integer, Integer> votes = new HashMap<>();
        for (int index = 0; index < pages.size(); index++) {
            float height = pages.get(index).height();
            int page = index;
            lines.get(index).stream()
                    .filter(line -> inMargin(line, height) && repeats.getOrDefault(runningKey(line), 0) >= RUNNING_PAGES)
                    .map(line -> edgeNumber(spaced(line))).filter(Objects::nonNull).distinct()
                    .forEach(number -> votes.merge(number - page, 1, Integer::sum));
        }
        return votes.entrySet().stream().filter(vote -> vote.getValue() >= RUNNING_PAGES)
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    /**
     * @return текст строки с пробелами там, где между буквами промежуток больше {@link #SPACE_GAP} их размера (как в
     *         тексте абзаца): у {@link #plain} пробелов нет, если PDF не кладёт их буквами
     */
    static String spaced(Line line) {
        StringBuilder text = new StringBuilder();
        Glyph previous = null;
        for (Glyph glyph : line.glyphs()) {
            if (previous != null && glyph.area().x0() - previous.area().x1() > SPACE_GAP * glyph.size()) {
                text.append(' ');
            }
            text.append(glyph.text());
            previous = glyph;
        }
        return text.toString().replaceAll("\\s+", " ").strip();
    }

    /**
     * Колонтитулы — элементом, по месту (Р9, решение владельца 02.12): блок текста фрагмента — от верха самой высокой до
     * низа самой низкой строки основного текста (стиль основного текста, не короче {@link #BLOCK_LINE_GLYPHS} букв) на
     * всех страницах. Если строки выше блока есть хотя бы на {@link #RUNNING_SHARE} страниц — у книги верхний колонтитул,
     * и все строки выше блока убираются; так же строки ниже блока. Книга без колонтитулов (Dynowski — выше блока
     * подписи рисунков на четверти страниц) не трогается. Название раздела, номер страницы и закладки не важны. Фрагмент
     * короче {@link #BLOCK_PAGES} страниц не трогается.
     *
     * @param pages строки страниц
     * @return строки страниц без колонтитулов
     */
    private static List<List<Line>> outsideBlock(List<List<Line>> pages, Body body) {
        List<Line> text = pages.stream().flatMap(List::stream)
                .filter(line -> visible(line).size() >= BLOCK_LINE_GLYPHS && styleOf(visible(line)).equals(body.style())).toList();
        if (text.isEmpty() || pages.size() < BLOCK_PAGES) {
            return pages;
        }
        float blockTop = (float) text.stream().mapToDouble(PdfMarkdown::top).min().orElse(0);
        float blockBottom = (float) text.stream().mapToDouble(Line::bottom).max().orElse(0);
        java.util.function.Predicate<Line> above = line -> line.bottom() < blockTop - 1;
        java.util.function.Predicate<Line> below = line -> top(line) > blockBottom + 1;
        boolean heads = pages.stream().filter(page -> page.stream().anyMatch(above)).count() >= RUNNING_SHARE * pages.size();
        boolean feet = pages.stream().filter(page -> page.stream().anyMatch(below)).count() >= RUNNING_SHARE * pages.size();
        return pages.stream().map(page -> page.stream()
                .filter(line -> !(heads && above.test(line)) && !(feet && below.test(line))).toList()).toList();
    }

    /** @return номер в начале или в конце строки ({@link #EDGE_NUMBER}) или {@code null} */
    private static Integer edgeNumber(String text) {
        Matcher number = EDGE_NUMBER.matcher(text);
        if (!number.find()) {
            return null;
        }
        return Integer.valueOf(number.group(1) != null ? number.group(1) : number.group(2));
    }

    /**
     * Мусор по шаблонам из настроек убирается из строки — только совпавший кусок (решение владельца 01.12: «a. Click
     * here to view code image» у Mughal — буква варианта ответа остаётся, надпись уходит). Шаблоны сравниваются с
     * буквами строки подряд (с пробелами, как они стоят в строке); строку целиком убирает шаблон, совпавший с ней
     * целиком ({@code ^©.*}).
     *
     * @return строка без мусора; {@code null} — видимых букв не осталось
     */
    private static Line stripJunk(Line line, List<Pattern> junk) {
        StringBuilder text = new StringBuilder();
        List<Integer> owners = new ArrayList<>();
        for (int index = 0; index < line.glyphs().size(); index++) {
            String letters = line.glyphs().get(index).text();
            text.append(letters);
            for (int count = 0; count < letters.length(); count++) {
                owners.add(index);
            }
        }
        Set<Integer> removed = new HashSet<>();
        for (Pattern pattern : junk) {
            Matcher match = pattern.matcher(text);
            while (match.find() && match.end() > match.start()) {
                for (int position = match.start(); position < match.end(); position++) {
                    removed.add(owners.get(position));
                }
            }
        }
        if (removed.isEmpty()) {
            return line;
        }
        List<Glyph> kept = new ArrayList<>();
        for (int index = 0; index < line.glyphs().size(); index++) {
            if (!removed.contains(index)) {
                kept.add(line.glyphs().get(index));
            }
        }
        return kept.stream().anyMatch(glyph -> !glyph.text().isBlank()) ? new Line(kept, line.bottom()) : null;
    }

    /**
     * Название закладки своей страницы — заголовок, а не колонтитул, даже если стоит в поле и повторяется: «Review
     * Questions» вверху страницы в каждой главе (Boyarsky 829, Mughal).
     */
    private static boolean isBookmarkTitle(Line line, List<Bookmark> marks) {
        String key = BookmarkOutline.key(plain(line));
        // Только точное совпадение: колонтитул «Understanding Data Types 31» на странице этой закладки — колонтитул.
        return key.length() >= MIN_HEADING_GLYPHS && marks.stream().anyMatch(mark -> BookmarkOutline.key(mark.title()).equals(key));
    }

    /**
     * Строка кода (моноширинная, как в {@link Writer#line}) колонтитулом и номером страницы не бывает: одинаковые
     * строки кода («Circle c = new Circle();» вверху двух страниц Mughal, «7: }» внизу у Boyarsky) — код, а не колонтитул
     * (требование владельца 01.12: код сохраняется). Строка, которая кончается знаком препинания обычным шрифтом, — не
     * код, а конец предложения со словом кода: «Bear.class.», «/mammal/joey.», «countSheep()?» (Boyarsky 830, §127):
     * в листинге все знаки моноширинные. Строка с номером пункта обычным шрифтом, за которым код («3. var evening = 2;»,
     * варианты ответа Boyarsky 830, §129), — пункт списка с кодом, как короткие варианты рядом («1. `var spring = null;`»).
     *
     * @return моноширинных букв не меньше {@link #CODE_SHARE}, последняя видимая буква — не знак препинания обычным
     *         шрифтом, в начале — не номер пункта обычным шрифтом
     */
    private static boolean isCodeLine(Line line) {
        List<Glyph> visible = visible(line);
        if (visible.isEmpty() || startsWithPlainLabel(visible)) {
            return false;
        }
        Glyph last = visible.getLast();
        boolean endsSentence = !isMono(last.font()) && TRAILING_PUNCTUATION.matcher(last.text()).matches();
        return !endsSentence && visible.stream().filter(glyph -> isMono(glyph.font())).count() >= CODE_SHARE * visible.size();
    }

    /**
     * @return видимые буквы начинаются номером пункта обычным шрифтом («3.», «12.», «B.», «a)»), а за ним — код (§129);
     *         номер строки листинга («7:») — не номер пункта
     */
    private static boolean startsWithPlainLabel(List<Glyph> visible) {
        StringBuilder label = new StringBuilder();
        for (Glyph glyph : visible) {
            if (isMono(glyph.font())) {
                return ITEM_LABEL.matcher(label).matches();
            }
            label.append(glyph.text());
        }
        return false;
    }

    private static boolean inMargin(Line line, float height) {
        return line.bottom() < MARGIN_SHARE * height || top(line) > (1 - MARGIN_SHARE) * height;
    }

    private static String runningKey(Line line) {
        return DIGITS.matcher(plain(line)).replaceAll("#").replaceAll("\\s+", "");
    }

    /** Размеры заголовков — у строк, целиком набранных шрифтом заголовка одного размера; три крупнейших. */
    private static Map<Float, Integer> headingLevels(List<List<Line>> pages, Body body) {
        Set<Float> sizes = new HashSet<>();
        for (List<Line> lines : pages) {
            for (Line line : lines) {
                List<Glyph> visible = visible(line);
                if (visible.size() >= MIN_HEADING_GLYPHS && isHeadingLine(visible, body)) {
                    sizes.add(headingSize(visible));
                }
            }
        }
        List<Float> ordered = sizes.stream().sorted(Comparator.reverseOrder()).limit(HEADING_LEVELS).toList();
        Map<Float, Integer> levels = new HashMap<>();
        for (int index = 0; index < ordered.size(); index++) {
            levels.put(ordered.get(index), index + 1);
        }
        return levels;
    }

    /** Самое частое расстояние между линиями соседних строк основного шрифта (с точностью 0.5 пункта). */
    private static float leading(List<List<Line>> pages, Body body) {
        Map<Float, Integer> counts = new HashMap<>();
        for (List<Line> lines : pages) {
            for (int index = 1; index < lines.size(); index++) {
                float spacing = lines.get(index).bottom() - lines.get(index - 1).bottom();
                if (body.isBodyLine(lines.get(index)) && body.isBodyLine(lines.get(index - 1))
                        && spacing > body.size() / 2 && spacing < 3 * body.size()) {
                    counts.merge(Math.round(spacing * 2) / 2f, 1, Integer::sum);
                }
            }
        }
        return counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
                .orElse(DEFAULT_LEADING * body.size());
    }

    /** Обход строк и картинок страниц по порядку с накоплением абзаца, блока кода и сносок. */
    private static final class Writer {

        private final Style style;
        private final Body body;
        private final List<String> out = new ArrayList<>();
        private final List<Figure> figures = new ArrayList<>();
        private final StringBuilder paragraph = new StringBuilder();
        private final List<CodeLine> code = new ArrayList<>();
        /** Пояснения к коду прочитанных страниц, ещё не выведенные под блоком ({@link #flushCode}). */
        private final List<PageNote> notes = new ArrayList<>();
        /** Номер страницы фрагмента с 0: строки кода и пояснения одной страницы сравниваются по высоте. */
        private int pageIndex = -1;
        /** Левый край текста чётных и нечётных страниц фрагмента ({@link PdfMarkdown#margins}). */
        private final float[] margins;
        /** Левый край текста страницы — от него отступы кода (у чётных и нечётных страниц он разный). */
        private float textLeft;
        private final List<String> footnotes = new ArrayList<>();
        private boolean inFootnote;
        /**
         * Номера ссылок {@code [^N]}, у которых ещё нет текста сноски: строка с этим мелким номером в начале — текст
         * сноски на любой высоте страницы (примечания в конце главы, Dynowski стр. 95; §120).
         */
        private final Set<String> unanswered = new HashSet<>();
        /** Текущая сноска — примечание выше нижней части страницы: её продолжение тоже на любой высоте. */
        private boolean inEndnote;
        private Float previousBottom;
        private Line previousText;
        /** Последняя строка текста прошлой страницы — для пункта с висячим отступом в начале страницы (§125). */
        private Line previousPageText;
        /** Первая строка текущего абзаца: у неё бывает отступ вправо (красная строка) — §125. */
        private Line paragraphFirst;
        private int lastHeadingLevel;
        /** Уровень последнего заголовка из закладок; до первого — самый глубокий уровень закладок. */
        private int lastOutlineLevel;
        /** Размер заголовка → уровень последнего совпавшего с закладкой заголовка этого размера. */
        private final TreeMap<Float, Integer> outlineSizes = new TreeMap<>();
        /** Закладка последнего заголовка; строки одной закладки подряд — один заголовок. */
        private Bookmark lastBookmark;
        private float textRight;
        /**
         * Рамки страницы ({@link PdfPage#frames}) без рамок листингов кода: строка в рамке — не заголовок без своей
         * закладки (название сайдбара «Where Did the JRE Go?»). Врезок нет (решение владельца 02.12): текст в рамке —
         * обычные абзацы.
         */
        private List<Area> frames = List.of();
        /** Слова фрагмента — словарь склейки переносов ({@link PdfMarkdown#words}). */
        private final Set<String> words;
        private float pageHeight;
        private float codeCharWidth = 1;

        Writer(Style style, Set<String> words, float[] margins) {
            this.style = style;
            this.words = words;
            this.margins = margins;
            this.body = style.body();
            this.lastOutlineLevel = style.outline().deepest();
            this.outlineSizes.putAll(style.outline().sizes().levels());
        }

        void page(List<Line> lines, PdfPage page) {
            List<Figure> pageFigures = page.figures();
            float height = page.height();
            // Рамка, где строк кода не меньше половины, — оформление листинга.
            frames = page.frames().stream().filter(frame -> {
                List<Line> inside = lines.stream().filter(line -> inFrame(line, frame)).toList();
                return !inside.isEmpty() && inside.stream().filter(PdfMarkdown::isCodeLine).count() * 2 < inside.size();
            }).toList();
            List<Object> items = new ArrayList<>(lines);
            items.addAll(pageFigures);
            items.sort(Comparator.comparingDouble(item -> item instanceof Figure figure ? figure.area().top() : top((Line) item)));
            previousBottom = null;
            previousPageText = previousText;
            previousText = null;
            inFootnote = false;
            pageHeight = height;
            textRight = (float) lines.stream().filter(body::isBodyLine)
                    .mapToDouble(line -> line.glyphs().getLast().area().x1()).max().orElse(0);
            pageIndex++;
            textLeft = margins[pageIndex % 2];
            page.notes().forEach(note -> notes.add(new PageNote(pageIndex, note)));
            for (int index = 0; index < items.size(); index++) {
                if (items.get(index) instanceof Figure figure) {
                    figure(figure);
                } else {
                    line((Line) items.get(index), nextLine(items, index));
                }
            }
        }

        Result finish() {
            flushParagraph();
            flushCode();
            flushFootnotes();
            return new Result(Footnotes.arrange(String.join("\n", out)), List.copyOf(figures));
        }

        private static Line nextLine(List<Object> items, int index) {
            for (int next = index + 1; next < items.size(); next++) {
                if (items.get(next) instanceof Line line) {
                    return line;
                }
            }
            return null;
        }

        private void figure(Figure figure) {
            flushParagraph();
            flushCode();
            figures.add(figure);
            String text = figure.text().replaceAll("[\\[\\]\\s]+", " ").strip();
            out.add("![" + text + "](" + FIGURE_LINK + figures.size() + ")");
            out.add("");
            lastHeadingLevel = 0;
            inFootnote = false;
        }

        private void line(Line line, Line next) {
            List<Glyph> visible = visible(line);
            if (visible.isEmpty()) {
                return;
            }
            float spacing = previousBottom == null ? 0 : line.bottom() - previousBottom;
            if (footnote(line, visible, spacing)) {
                previousBottom = line.bottom();
                return;
            }
            // Пункт списка — пункт, даже если его текст целиком код («• MAX_VALUE» у JLS): все списки — «- » (Р4).
            boolean bullet = isBulletLine(line);
            if (isCodeLine(line) && !bullet) {
                flushParagraph();
                codeLine(line, visible);
            } else if (bullet && continuesCode(visible)) {
                // Значок переноса длинной строки кода («➥» у Manning, §87) внутри листинга — не пункт списка: строка
                // продолжает код, значок не выводится.
                Line rest = new Line(line.glyphs().stream().filter(glyph -> glyph != visible.getFirst()).toList(), line.bottom());
                codeLine(rest, visible(rest));
            } else {
                flushCode();
                int level = headingLevel(line, visible, spacing, next);
                if (level > 0) {
                    heading(level, text(line.glyphs(), false).strip(), spacing, headingSize(visible), style.outline().matched().get(line));
                } else {
                    textLine(line, visible, spacing, next);
                }
            }
            previousBottom = line.bottom();
        }

        /** @return блок кода открыт, а за значком в начале строки — код ({@link #CODE_SHARE} моноширинных букв) */
        private boolean continuesCode(List<Glyph> visible) {
            List<Glyph> after = visible.subList(1, visible.size());
            return !code.isEmpty() && !after.isEmpty()
                    && after.stream().filter(glyph -> isMono(glyph.font())).count() >= CODE_SHARE * after.size();
        }

        /**
         * Текст сноски: строка с мелкой цифрой в начале внизу страницы (ниже {@link #FOOTNOTE_AREA} её высоты) или на
         * любой высоте, если выше во фрагменте была ссылка с этим номером без текста ({@link #unanswered}: примечания в
         * конце главы, Dynowski стр. 95; §120) или сразу после такой сноски, или её продолжение (Р9). Мелкий номер выше
         * без такой ссылки и не среди примечаний — пункт
         * нумерованного списка (Lauret, упражнения: номера пунктов мелкие и цветные), а не сноска.
         */
        private boolean footnote(Line line, List<Glyph> visible, float spacing) {
            Glyph first = visible.getFirst();
            boolean small = first.size() < SUPERSCRIPT_SHARE * body.size() && !isMono(first.font())
                    && Character.isDigit(first.text().charAt(0));
            boolean bottom = top(line) > FOOTNOTE_AREA * pageHeight;
            if (small) {
                StringBuilder number = new StringBuilder();
                List<Glyph> rest = new ArrayList<>();
                for (Glyph glyph : line.glyphs()) {
                    boolean digit = glyph.size() < SUPERSCRIPT_SHARE * body.size() && !glyph.text().isBlank()
                            && Character.isDigit(glyph.text().charAt(0)) && rest.isEmpty();
                    if (digit) {
                        number.append(glyph.text());
                    } else if (!number.isEmpty()) {
                        rest.add(glyph);
                    }
                }
                // Среди примечаний конца главы мелкий номер в начале строки — следующее примечание, даже без ссылки в
                // тексте: ссылка бывает в подписи рисунка, ушедшего в картинку (Dynowski, примечания 4 и 8 главы 1).
                boolean endnote = !bottom && (unanswered.contains(number.toString()) || inFootnote && inEndnote);
                if (bottom || endnote) {
                    footnotes.add("[^" + number + "]: " + inline(rest, line.bottom()).strip());
                    unanswered.remove(number.toString());
                    inFootnote = true;
                    inEndnote = endnote;
                    return true;
                }
            }
            boolean continues = inFootnote && !footnotes.isEmpty() && (bottom || inEndnote)
                    && spacing < FOOTNOTE_SPACING * body.size();
            if (continues) {
                footnotes.set(footnotes.size() - 1, footnotes.getLast() + " " + inline(line.glyphs(), line.bottom()).strip());
                return true;
            }
            inFootnote = false;
            return false;
        }

        /** Уровень заголовка по шрифту или по отдельно стоящей короткой жирной строке; 0 — не заголовок. */
        private int headingLevel(Line line, List<Glyph> visible, float spacing, Line next) {
            float size = headingSize(visible);
            BookmarkOutline outline = style.outline();
            if (inFrame(line) && !outline.matched().containsKey(line)) {
                return 0; // название сайдбара в рамке («Where Did the JRE Go?») — не заголовок
            }
            boolean headingFont = isHeadingLine(visible, body);
            if (outline.present()) {
                if (headingFont || outline.matched().containsKey(line) || outline.styleLevels().containsKey(styleOf(visible))) {
                    int level = outlineLevel(line, visible, size);
                    if (level > 0) {
                        return level;
                    }
                }
            } else if (headingFont && style.levels().containsKey(size)) {
                return style.levels().get(size);
            }
            // Жирная короткая строка размера основного шрифта, стоящая отдельно, — заголовок. Другим семейством
            // (Boyarsky 830, «Adding Parentheses» — LiberationSans-Bold) — только если за ней основной текст: название
            // сайдбара 829 («Where Did the JRE Go?») стоит над его текстом; и не вариант ответа («A. _»).
            boolean sameFamily = familyOf(visible.getFirst().font()).equals(body.family());
            boolean boldLine = visible.stream().allMatch(glyph -> BOLD.matcher(glyph.font()).find()) && size == body.size()
                    && (sameFamily || next != null && body.isBodyLine(next) && !OPTION.matcher(plain(line)).find())
                    && !CAPTION.matcher(plain(line)).find() && visible.getLast().area().x1() < textRight - SHORT_LINE_SHARE * body.size();
            float paragraphSpacing = PARAGRAPH_SPACING * Math.max(style.leading(), MIN_LINE_SPACING * body.size());
            // Под заголовком — промежуток больше межстрочного: размер шрифта у PDFBox бывает крупнее места, которое
            // строка занимает (Boyarsky 830: шрифт 20 при расстоянии между строками 17,3), поэтому снизу — по интервалу.
            float belowSpacing = style.leading() > 0 ? PARAGRAPH_SPACING * style.leading() : paragraphSpacing;
            boolean standsAlone = (previousBottom == null || spacing > paragraphSpacing)
                    && (next == null || next.bottom() - line.bottom() > belowSpacing);
            int above = outline.present() ? lastOutlineLevel + outline.extraLevels() : style.levels().size();
            return boldLine && standsAlone ? Math.min(MAX_LEVEL, above + 1) : 0;
        }

        /**
         * Уровень строки шрифта заголовка при закладках: совпала с закладкой — уровень закладки; размер из {@code extras}
         * — на один (второй размер — на два) ниже последнего заголовка из закладок; не совпала, но не мельче совпавших — уровень последнего
         * совпавшего заголовка ближайшего размера не меньше её (крупнее всех — 1); иначе 0.
         */
        private int outlineLevel(Line line, List<Glyph> visible, float size) {
            BookmarkOutline outline = style.outline();
            Bookmark bookmark = outline.matched().get(line);
            if (bookmark != null) {
                int level = outline.depthLevels().get(bookmark.depth());
                if (!outline.attached().contains(line)) {
                    lastOutlineLevel = level;
                    outlineSizes.put(size, level);
                }
                return level;
            }
            // Стиль заголовка уровня по закладкам (Р1): подраздел без своей закладки — того же уровня.
            Integer styled = outline.styleLevels().get(styleOf(visible));
            if (styled != null) {
                lastOutlineLevel = styled;
                return styled;
            }
            int extra = outline.extraLevel(size);
            if (extra >= 0) {
                return Math.min(MAX_LEVEL, lastOutlineLevel + 1 + extra);
            }
            if (size >= outline.sizes().smallest() && visible.size() >= MIN_HEADING_GLYPHS) {
                Map.Entry<Float, Integer> nearest = outlineSizes.ceilingEntry(size);
                return nearest == null ? 1 : nearest.getValue();
            }
            return 0;
        }

        /** Строка кода в блок. Пустых строк в коде нет (решение владельца 03.12): блок без них читается лучше. */
        private void codeLine(Line line, List<Glyph> visible) {
            code.add(new CodeLine(visible.getFirst().area().x0() - textLeft, text(line.glyphs(), true).stripTrailing(),
                    new Area(visible.getFirst().area().x0(), top(line), visible.getLast().area().x1(), line.bottom()), pageIndex));
            lastHeadingLevel = 0;
        }

        private void heading(int level, String title, float spacing, float size, Bookmark bookmark) {
            flushParagraph();
            flushFootnotes();
            boolean continues = level == lastHeadingLevel && (bookmark != null && lastBookmark != null
                    ? bookmark == lastBookmark : spacing > 0 && spacing < HEADING_JOIN_SPACING * size);
            lastBookmark = bookmark;
            if (continues) {
                out.set(out.size() - 2, out.get(out.size() - 2) + " " + title);
                return;
            }
            out.add("#".repeat(level) + " " + title);
            out.add("");
            lastHeadingLevel = level;
        }

        private void textLine(Line line, List<Glyph> visible, float spacing, Line following) {
            String plain = text(line.glyphs(), false).strip();
            boolean bullet = isBulletLine(line);
            // Маркер пункта в текст не идёт: вместо него «- » (у символьных шрифтов знак без своего вида — «≣»).
            List<Glyph> shown = bullet ? line.glyphs().stream().filter(glyph -> glyph != visible.getFirst()).toList() : line.glyphs();
            String markdown = inline(shown, line.bottom());
            boolean caption = CAPTION.matcher(plain).find();
            float paragraphSpacing = PARAGRAPH_SPACING * Math.max(style.leading(), MIN_LINE_SPACING * visible.getFirst().size());
            boolean breaks = spacing > paragraphSpacing || caption || bullet || startsParagraph(line, following);
            if (breaks) {
                flushParagraph();
            }
            if (paragraph.isEmpty()) {
                paragraphFirst = line;
            }
            previousText = line;
            lastHeadingLevel = 0;
            String next = markdown.strip();
            if (bullet) {
                paragraph.append("- ").append(next.replaceFirst("^[\\s\u00A0]+", ""));
                return;
            }
            // Жирное или курсив через несколько строк — один кусок: маркеры на стыке строк («…**» + «**…») убираются,
            // иначе в абзаце остаётся «** **» (заметки Pluta набраны полужирным целиком).
            for (String marker : List.of("**", "*")) {
                if (endsWithMarker(paragraph, marker) && next.startsWith(marker) && !next.startsWith(marker + "*")) {
                    paragraph.setLength(paragraph.length() - marker.length());
                    next = next.substring(marker.length());
                    break;
                }
            }
            boolean hyphenated = !paragraph.isEmpty() && paragraph.charAt(paragraph.length() - 1) == '-'
                    && !next.isEmpty() && Character.isLowerCase(next.charAt(0));
            if (hyphenated && isSyllableBreak(next)) {
                paragraph.setLength(paragraph.length() - 1);
            }
            boolean urlGoesOn = BROKEN_URL.matcher(paragraph).find() && isUrlTail(next);
            if (!paragraph.isEmpty() && !hyphenated && !urlGoesOn) {
                paragraph.append(' ');
            }
            paragraph.append(next);
        }

        /**
         * @return строка — продолжение адреса, перенесённого после «/» или «-»: её первое слово (без знаков
         *         препинания в конце) с цифрой или знаком адреса ({@code az-104.}, {@code en-us/guides}) или оно одно в
         *         строке. Простое слово, за которым идёт
         *         текст («to learn more»), — уже не адрес: законченный адрес на «/» со следующим словом не склеивается.
         */
        private static boolean isUrlTail(String next) {
            if (next.isEmpty() || Character.isWhitespace(next.charAt(0))) {
                return false;
            }
            int space = next.indexOf(' ');
            if (space < 0) {
                return true;
            }
            String word = next.substring(0, space).replaceAll("[.,;:!?)\\]*]+$", "");
            return URL_TAIL.matcher(word).find();
        }

        /** @return абзац кончается маркером ровно этой длины («**», но не «***»; «*», но не «**») */
        private static boolean endsWithMarker(StringBuilder text, String marker) {
            int length = text.length();
            return length > marker.length() && text.substring(length - marker.length()).equals(marker)
                    && text.charAt(length - marker.length() - 1) != '*';
        }

        /**
         * Перенос по слогам (Р3): слово, склеенное из конца абзаца перед «-» и начала следующей строки, встречается во
         * фрагменте ({@link #words}). Иначе дефис остаётся — лучше лишний дефис, чем склеенное слово с дефисом.
         */
        private boolean isSyllableBreak(String next) {
            Matcher before = WORD_BEFORE_HYPHEN.matcher(paragraph);
            Matcher after = WORD_START.matcher(next);
            return before.find() && after.find() && words.contains((before.group(1) + after.group()).toLowerCase(Locale.ROOT));
        }

        private boolean inFrame(Line line) {
            return frames.stream().anyMatch(frame -> inFrame(line, frame));
        }

        private static boolean inFrame(Line line, Area frame) {
            float middle = (top(line) + line.bottom()) / 2;
            float left = line.glyphs().getFirst().area().x0();
            return middle >= frame.top() && middle <= frame.bottom() && left >= frame.x0() - 1 && left <= frame.x1();
        }

        /**
         * Отступ первой строки или конец предыдущего абзаца короткой строкой. Номер в начале строки («1.4», «a)») —
         * метка висячего отступа, только если это подтверждает следующая строка: начинается под текстом после номера
         * или сама с номера у того же края. Иначе это число внутри абзаца, перенесённое в начало строки («…in figure /
         * 1.5 has an interface…», Lauret стр. 44), и отступа нет. Первая строка страницы продолжает абзац прошлой
         * страницы (Р2), если она не пункт, выступающий влево от последней строки прошлой страницы ({@link #hangsOut}).
         *
         * @param next следующая строка страницы или {@code null}
         */
        private boolean startsParagraph(Line line, Line next) {
            if (previousText == null) {
                return previousPageText != null && hangsOut(line, previousPageText);
            }
            float size = body.size();
            if (isHangingLabel(line, next) || hangsOut(line, previousText)) {
                // Пункт с номером — новый абзац, даже если предыдущий пункт длинный (Lauret, упражнения 4.2, 4.3).
                return true;
            }
            float start = firstVisible(line).area().x0();
            boolean indented = start > textStart(previousText) + INDENT_SHARE * size;
            boolean previousShort = previousText.glyphs().getLast().area().x1() < textRight - SHORT_LINE_SHARE * size
                    && SENTENCE_END.matcher(plain(previousText)).find();
            return indented || previousShort;
        }

        /**
         * @return строка начинается номером висячего отступа, и это подтверждает соседняя строка
         *         ({@link #startsParagraph}): следующая начинается под текстом после номера или сама с номера у того же
         *         края, или предыдущая начата номером у того же края (последний пункт списка). Число в начале строки
         *         абзаца («1.5 has an interface…») так не подтверждается
         */
        private boolean isHangingLabel(Line line, Line next) {
            float raw = firstVisible(line).area().x0();
            float text = textStart(line);
            if (text <= raw) {
                return false;
            }
            float tolerance = INDENT_SHARE * body.size();
            if (previousText != null && firstVisible(previousText) != null) {
                float previousRaw = firstVisible(previousText).area().x0();
                if (textStart(previousText) > previousRaw && Math.abs(previousRaw - raw) <= tolerance) {
                    return true;
                }
            }
            if (next == null || firstVisible(next) == null) {
                return false;
            }
            float nextRaw = firstVisible(next).area().x0();
            // Под текстом после номера — ближе к нему, чем к самому номеру: у короткой «метки» (код «1 + 2» в начале строки,
            // Boyarsky 830) следующая строка у левого края попадает в допуск, но стоит под номером.
            boolean underText = Math.abs(nextRaw - text) <= tolerance && Math.abs(nextRaw - text) < Math.abs(nextRaw - raw);
            return underText || textStart(next) > nextRaw && Math.abs(nextRaw - raw) <= tolerance;
        }

        /**
         * Пункт с висячим отступом, где после номера — обычный пробел (ответы Boyarsky 830: «4. B. The code…», §125):
         * просвет после номера уже порога метки ({@link #SPACE_GAP}), поэтому {@link #isHangingLabel} его не видит. Номер
         * выступает влево от прошлой строки, а текст после номера — у её левого края. Прошлая строка — продолжение
         * абзаца, а не его первая строка: у первой бывает отступ вправо (красная строка), и под ним оказался бы текст после
         * числа в начале второй строки того же абзаца. Или прошлая строка сама начинается номером, а номер этой строки левее неё — пункт внешнего
         * уровня (§129).
         *
         * @param line     строка-кандидат в начало пункта
         * @param previous прошлая строка текста — этой страницы или последняя прошлой
         * @return строка начинает новый абзац
         */
        private boolean hangsOut(Line line, Line previous) {
            Glyph previousFirst = firstVisible(previous);
            Glyph first = firstVisible(line);
            if (previousFirst == null || first == null) {
                return false;
            }
            float near = SPACE_GAP * body.size();
            float previousStart = previousFirst.area().x0();
            float after = afterLabel(line);
            if (Float.isNaN(after) || first.area().x0() >= previousStart - near) {
                return false;
            }
            if (!Float.isNaN(afterLabel(previous))) {
                // Пункт внешнего уровня после пункта: следующий вопрос после последнего варианта ответа в одну строку
                // («8. `var morning = "";…`» / «9. Which of the following…», Boyarsky 830, §129).
                return true;
            }
            return previous != paragraphFirst && Math.abs(after - previousStart) <= near;
        }

        /**
         * @return левый край текста после номера в начале строки («4.», «12.», «a)»), отделённого от текста любым
         *         пробелом — просветом не уже {@link #MIN_SPACE_WIDTH}; {@code NaN} — строка не начинается номером
         */
        private static float afterLabel(Line line) {
            List<Glyph> glyphs = line.glyphs().stream()
                    .filter(glyph -> !glyph.text().isBlank() && !isMarker(glyph.text())).toList();
            StringBuilder label = new StringBuilder();
            for (int index = 1; index < Math.min(glyphs.size(), LABEL_LOOKAHEAD); index++) {
                label.append(glyphs.get(index - 1).text());
                if (glyphs.get(index).area().x0() - glyphs.get(index - 1).area().x1() >= MIN_SPACE_WIDTH) {
                    return LABEL.matcher(label).matches() ? glyphs.get(index).area().x0() : Float.NaN;
                }
            }
            return Float.NaN;
        }

        /** Левый край текста строки без маркера списка и без метки висячего отступа («1.4», «a)»). */
        private static float textStart(Line line) {
            List<Glyph> glyphs = line.glyphs().stream()
                    .filter(glyph -> !glyph.text().isBlank() && !isMarker(glyph.text())).toList();
            if (glyphs.isEmpty()) {
                return line.glyphs().getFirst().area().x0();
            }
            for (int index = 1; index < Math.min(glyphs.size(), LABEL_LOOKAHEAD); index++) {
                if (glyphs.get(index).area().x0() - glyphs.get(index - 1).area().x1() > SPACE_GAP * glyphs.get(index).size()) {
                    StringBuilder label = new StringBuilder();
                    glyphs.subList(0, index).forEach(glyph -> label.append(glyph.text()));
                    return LABEL.matcher(label).matches() ? glyphs.get(index).area().x0() : glyphs.getFirst().area().x0();
                }
            }
            return glyphs.getFirst().area().x0();
        }

        private void flushParagraph() {
            if (!paragraph.isEmpty()) {
                out.add(SYLLABLE_BREAK.matcher(paragraph).replaceAll(""));
                out.add("");
                paragraph.setLength(0);
            }
        }

        private void flushCode() {
            if (code.isEmpty()) {
                return;
            }
            float base = (float) code.stream().mapToDouble(CodeLine::x0).min().orElse(0);
            out.add("```");
            for (CodeLine line : code) {
                int indent = Math.round((line.x0() - base) / codeCharWidth);
                out.add(" ".repeat(Math.max(0, indent)) + line.text());
            }
            out.add("```");
            out.add("");
            List<PageNote> own = blockNotes();
            if (!own.isEmpty()) {
                own.forEach(note -> out.add("- " + noteText(note)));
                out.add("");
            }
            code.clear();
        }

        /**
         * Пояснения блока кода: на страницах блока — по высоте не дальше {@link #NOTE_REACH} строк кода выше первой или
         * ниже последней его строки на этой странице; и все ещё не выведенные пояснения прежних страниц (не теряются).
         * Выведенные убираются из очереди.
         */
        private List<PageNote> blockNotes() {
            List<PageNote> own = new ArrayList<>();
            for (PageNote note : notes) {
                List<Area> rows = code.stream().filter(line -> line.page() == note.page())
                        .map(CodeLine::area).toList();
                float reach = NOTE_REACH * (rows.isEmpty() ? 0 : rows.getFirst().height());
                boolean beside = !rows.isEmpty()
                        && note.note().area().bottom() >= rows.getFirst().top() - reach
                        && note.note().area().top() <= rows.getLast().bottom() + reach;
                if (beside || note.page() < pageIndex) {
                    own.add(note);
                }
            }
            notes.removeAll(own);
            return own;
        }

        /** Пункт пояснения: «`строка кода` — текст», если строка ясна ({@link CodeNote#target}), иначе текст. */
        private String noteText(PageNote note) {
            float target = note.note().target();
            List<CodeLine> hit = code.stream().filter(line -> line.page() == note.page()
                    && target >= line.area().top() - 1 && target <= line.area().bottom() + 1).toList();
            String text = escape(note.note().text());
            if (Float.isNaN(target) || hit.size() != 1) {
                return text;
            }
            String line = hit.getFirst().text().strip();
            return (line.contains("`") ? "`` " + line + " ``" : "`" + line + "`") + " — " + text;
        }

        private void flushFootnotes() {
            for (String footnote : footnotes) {
                out.add(footnote);
                out.add("");
            }
            footnotes.clear();
            inFootnote = false;
        }

        /** Текст строки: пробелы по просветам; в коде — столько пробелов, сколько букв помещается в просвет. */
        private String text(List<Glyph> line, boolean codeLine) {
            List<Glyph> glyphs = line;
            if (codeLine) {
                codeCharWidth = (float) line.stream().filter(glyph -> !glyph.text().isBlank())
                        .mapToDouble(glyph -> glyph.area().width()).average().orElse(1);
            }
            StringBuilder text = new StringBuilder();
            Glyph previous = null;
            // В коде символ пробела — всегда пробел, даже если просвет уже порога (код пропорциональным шрифтом —
            // Building REST APIs with Spring Boot 4.0: «package com…»); остальные пробелы — по ширине просвета.
            boolean spaced = false;
            for (Glyph glyph : glyphs) {
                if (codeLine && glyph.text().isBlank()) {
                    spaced = previous != null;
                    continue;
                }
                if (previous != null) {
                    float gap = glyph.area().x0() - previous.area().x1();
                    // Символ пробела без просвета между буквами (Boyarsky 829: «javac -version», мягкий перенос) — не пробел.
                    if (codeLine && (gap > SPACE_GAP * glyph.size() || spaced && gap >= MIN_SPACE_WIDTH)) {
                        text.append(" ".repeat(Math.max(1, Math.round(gap / codeCharWidth))));
                    } else if (!codeLine && gap > SPACE_GAP * glyph.size() && !previous.text().isBlank() && !glyph.text().isBlank()) {
                        text.append(' ');
                    }
                }
                text.append(glyph.text());
                previous = glyph;
                spaced = false;
            }
            return text.toString();
        }

        /** Строка текста в Markdown: код, жирный, курсив и ссылки на сноски размечены, особые знаки экранированы. */
        private String inline(List<Glyph> glyphs, float lineBottom) {
            StringBuilder result = new StringBuilder();
            List<Glyph> run = new ArrayList<>();
            String kind = null;
            Glyph previous = null;
            for (Glyph glyph : glyphs) {
                String glyphKind = glyph.text().isBlank() && kind != null ? kind
                        : body.isRaised(glyph, lineBottom) && Character.isDigit(glyph.text().charAt(0)) ? "footnote" : kind(glyph.font());
                if (kind != null && !glyphKind.equals(kind)) {
                    result.append(mark(kind, run));
                    run.clear();
                    if (!glyphKind.equals("footnote") && glyph.area().x0() - previous.area().x1() > SPACE_GAP * glyph.size()) {
                        result.append(' ');
                    }
                }
                kind = glyphKind;
                run.add(glyph);
                previous = glyph;
            }
            if (kind != null) {
                result.append(mark(kind, run));
            }
            return result.toString().replaceAll(" {2,}", " ");
        }

        private String mark(String kind, List<Glyph> run) {
            String raw = text(run, false);
            String content = raw.strip();
            if (content.isEmpty()) {
                return raw;
            }
            String lead = raw.startsWith(" ") ? " " : "";
            String trail = raw.endsWith(" ") ? " " : "";
            String marked = switch (kind) {
                case "code" -> content.contains("`") ? "`` " + content + " ``" : "`" + content + "`";
                case "bold" -> "**" + escape(content) + "**";
                case "italic" -> "*" + escape(content) + "*";
                case "footnote" -> {
                    unanswered.add(content);
                    yield "[^" + content + "]";
                }
                default -> escape(content);
            };
            return lead + marked + trail;
        }
    }

    /**
     * Строка блока кода.
     *
     * @param x0   левый край от левого края текста её страницы
     * @param text текст
     * @param area место на странице
     * @param page номер страницы фрагмента с 0
     */
    private record CodeLine(float x0, String text, Area area, int page) {
    }

    /**
     * Пояснение к коду и страница фрагмента, где оно стоит.
     *
     * @param page номер страницы фрагмента с 0
     * @param note пояснение
     */
    private record PageNote(int page, CodeNote note) {
    }

    static String plain(Line line) {
        StringBuilder text = new StringBuilder();
        line.glyphs().forEach(glyph -> text.append(glyph.text()));
        return text.toString().strip();
    }

    static List<Glyph> visible(Line line) {
        return line.glyphs().stream().filter(glyph -> !glyph.text().isBlank()).toList();
    }

    private static Glyph firstVisible(Line line) {
        return line.glyphs().stream().filter(glyph -> !glyph.text().isBlank()).findFirst().orElse(null);
    }

    static float top(Line line) {
        return (float) line.glyphs().stream().mapToDouble(glyph -> glyph.area().top()).min().orElse(line.bottom());
    }

    /** Семейство шрифта — имя до первого «-» или «,»: {@code LiberationSerif-Bold} → {@code LiberationSerif}. */
    static String familyOf(String font) {
        int end = font.length();
        for (char separator : new char[] {'-', ','}) {
            int index = font.indexOf(separator);
            if (index >= 0) {
                end = Math.min(end, index);
            }
        }
        return font.substring(0, end);
    }

    static float rounded(float size) {
        return Math.round(size * SIZE_STEP) / SIZE_STEP;
    }

    private static String escape(String text) {
        return MARKDOWN_SPECIAL.matcher(text).replaceAll("\\\\$1");
    }
}
