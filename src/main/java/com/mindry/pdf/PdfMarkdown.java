package com.mindry.pdf;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

import com.mindry.text.Footnotes;

/**
 * Сборка Markdown из прочитанных страниц PDF — по шрифтам и положению строк, без догадок по смыслу текста.
 * Правила проверены прототипом на трёх книгах (Boyarsky 830 гл. 2, Pro Spring 6 стр. 23–39, OCP Java SE 21/17
 * стр. 244–270; 26.11.2026). Без PDF и без базы — проверяется тестом.
 * <ul>
 *   <li><b>Код.</b> Строка почти целиком моноширинным шрифтом — строка кода; строки подряд — блок {@code ```};
 *   отступы и пробелы — по просветам в ширинах моноширинной буквы; большое расстояние между строками — пустая
 *   строка. Моноширинный кусок внутри обычной строки — {@code `код`}.</li>
 *   <li><b>Заголовки.</b> Строка шрифтом заголовка: жирный другого семейства не меньше основного, жирный крупнее
 *   основного, или любой шрифт в 1.3 раза крупнее; уровни — три крупнейших размера. Отдельно стоящая короткая
 *   строка жирным шрифтом основного текста — заголовок уровнем ниже.</li>
 *   <li><b>Абзацы.</b> Новый абзац — по любому признаку: расстояние между линиями строк заметно больше обычного
 *   межстрочного интервала (самого частого); отступ первой строки (метка «1.4», «a)» в начале строки не считается);
 *   предыдущая строка короткая и кончается «.», «!», «?» или «:». Перенос «-» склеивается; перенос по слогам
 *   («en‐ forces») — без дефиса.</li>
 *   <li><b>Врезки</b> («Note») — строки другим шрифтом размера основного текста, не код и не заголовок — врезка
 *   Obsidian {@code > [!NOTE]} (вид по значку не определяется — всегда NOTE).</li>
 *   <li><b>Сноски.</b> Мелкая цифра, поднятая над строкой, — ссылка {@code [^N]}; строка, начинающаяся мелкой цифрой, —
 *   текст сноски {@code [^N]: …}; тексты сносок ставятся перед заголовком, следующим за ссылкой, метки без повторов между главами ({@link Footnotes}).</li>
 *   <li><b>Мусор.</b> Колонтитулы — строки в верхней и нижней 15% страницы, повторённые хотя бы на двух страницах
 *   (цифры не сравниваются), и строки поля с номером этой страницы в начале или в конце: номер книги = номер страницы
 *   фрагмента + сдвиг, сдвиг — по повторённым колонтитулам («Chapter summary CHAPTER 1 61» встречается раз в главе);
 *   номер страницы в поле; строки по шаблонам из настроек (водяные знаки и т. п.).</li>
 *   <li><b>Рисунки и таблицы</b> — картинками на своём месте: {@code ![текст таблицы](figure:N)}.</li>
 * </ul>
 */
public final class PdfMarkdown {

    /** Ссылка на картинку в собранном тексте до сохранения: {@code figure:N}, N — номер в {@link Result#figures()} с 1. */
    public static final String FIGURE_LINK = "figure:";
    /** Первая строка врезки Obsidian. */
    private static final String NOTE_MARK = "> [!NOTE]";
    /** Вид куска строки обычным шрифтом ({@link #kind}). */
    static final String TEXT_KIND = "text";

    private static final Pattern MONO = Pattern.compile("(?i)mono|courier|code|menlo|consol");
    private static final Pattern BOLD = Pattern.compile("(?i)bold|black|heavy|semibold");
    private static final Pattern ITALIC = Pattern.compile("(?i)italic|oblique|-it$");
    private static final Pattern CAPTION = Pattern.compile("^(FIGURE|TABLE|Figure|Table|Listing|Example)\\s*\\d");
    private static final Pattern BULLET = Pattern.compile("^[■•●▪◦]\\s*");
    private static final Pattern MARKDOWN_SPECIAL = Pattern.compile("([\\\\`*_<\\[\\]])");
    /** Конец абзаца — адрес, перенесённый на следующую строку после «/» или «-»: строка продолжает адрес без пробела. */
    private static final Pattern BROKEN_URL = Pattern.compile("https?://\\S*[/-]$");
    private static final Pattern PAGE_NUMBER = Pattern.compile("^(\\d{1,4}|[ivxlcdm]{1,8})$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    /** Номер в начале или в конце строки поля: «61» в «Chapter summary CHAPTER 1 61», «60» в «60 CHAPTER 1 …». */
    private static final Pattern EDGE_NUMBER = Pattern.compile("^(\\d{1,4})\\s|\\s(\\d{1,4})$");
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?:]\\W*$");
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
    /** Межстрочный интервал строки не меньше её размера шрифта во столько раз (для врезок другим шрифтом). */
    private static final float MIN_LINE_SPACING = 1.25f;
    private static final float CODE_BLANK_SPACING = 1.6f;
    private static final float HEADING_JOIN_SPACING = 1.6f;
    private static final float DEFAULT_LEADING = 1.2f;
    private static final float INDENT_SHARE = 0.8f;
    private static final float SHORT_LINE_SHARE = 3;
    /** Тот же шрифт крупнее основного во столько раз — заголовок. */
    private static final float HEADING_SIZE_RATIO = 1.3f;
    /** Врезка — шрифт не крупнее основного во столько раз. */
    private static final float NOTE_SIZE_RATIO = 1.3f;
    private static final int HEADING_LEVELS = 3;
    private static final int MAX_LEVEL = 6;
    /** Строка заголовка — не короче (букв): одиночный знак другим шрифтом — не заголовок. */
    private static final int MIN_HEADING_GLYPHS = 3;
    /** Закладка, которая короче строки, совпадает с ней, если в ней не меньше стольких букв и цифр. */
    private static final int MIN_TITLE_KEY = 4;
    /** Заголовок совпадает с закладкой, если покрывает не меньше этой доли её названия (или она — его). */
    private static final float MIN_COVER = 0.6f;
    private static final float MARGIN_SHARE = 0.15f;
    private static final int RUNNING_PAGES = 2;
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
     * @param pages    прочитанные страницы по порядку
     * @param language язык блоков кода ({@code java}) или пустая строка
     * @param junk     шаблоны строк-мусора (водяные знаки, служебные надписи) — такие строки удаляются
     * @return текст и картинки
     */
    public static Result build(List<PdfPage> pages, String language, List<Pattern> junk) {
        Body body = Body.of(pages);
        List<List<Line>> lines = withoutJunk(pages, pages.stream().map(page -> lines(page.glyphs(), body.size())).toList(), junk);
        List<List<Bookmark>> bookmarks = pages.stream().map(PdfPage::bookmarks).toList();
        Style style = new Style(body, headingLevels(lines, body), leading(lines, body), Outline.of(lines, bookmarks, body));
        Writer writer = new Writer(style, language);
        for (int index = 0; index < pages.size(); index++) {
            writer.page(lines.get(index), pages.get(index).figures(), pages.get(index).height());
        }
        return writer.finish();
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

    /** Основной шрифт текста: семейство и размер. */
    private record Body(String family, float size) {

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
            return new Body(body.substring(0, body.lastIndexOf('|')), Float.parseFloat(body.substring(body.lastIndexOf('|') + 1)));
        }

        /**
         * Шрифт заголовка: жирный другого семейства не меньше основного, жирный того же семейства крупнее основного,
         * или любой (не моноширинный) в 1.3 раза крупнее основного. Не жирный другой шрифт размера основного — врезка.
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
    private record Style(Body body, Map<Float, Integer> levels, float leading, Outline outline) {
    }

    /** @return строка целиком набрана шрифтом заголовка одного размера */
    private static boolean isHeadingLine(List<Glyph> visible, Body body) {
        if (visible.isEmpty()) {
            return false;
        }
        float size = rounded(visible.getFirst().size());
        return visible.stream().allMatch(glyph -> rounded(glyph.size()) == size && body.isHeadingFont(glyph.font(), size));
    }

    /**
     * Уровни заголовков по закладкам PDF. Насыщенность и семейство шрифта на уровень не влияют.
     * <ul>
     * <li>Сравниваются буквы и цифры строчными, без пробелов и знаков: {@link #key}.</li>
     * <li>Строки шрифта заголовка, идущие подряд на странице, — один заголовок в несколько строк: сначала с закладкой
     * сравнивается он целиком, не совпал — каждая строка отдельно.</li>
     * <li>Совпадение — когда текст покрывает не меньше {@link #MIN_COVER} названия закладки: его буквы идут в названии по
     * порядку («Chapter Operators» — «Chapter 2 Operators»), или название целиком внутри текста. Начало чужого названия
     * («Storage firewall» — «Configure Azure Storage firewalls and virtual networks») не совпадение.</li>
     * <li>Строка, которая покрывает меньше, но стоит вплотную к совпавшей строке той же закладки («CHAPTER 3» над
     * «Introducing IoC and DI in Spring»), входит в тот же заголовок; на размеры уровней она не влияет.</li>
     * <li>Уровень — место глубины закладки среди глубин совпавших закладок фрагмента: самая верхняя — {@code #}.</li>
     * </ul>
     *
     * @param matched     строка → её закладка (по тождеству строки)
     * @param attached    строки, вошедшие в заголовок соседней строки
     * @param depthLevels глубина закладки → уровень; пусто — закладок нет или ни одна не совпала, уровни по размеру
     * @param sizeLevels  размер совпавшего заголовка → уровень первого совпадения этого размера
     * @param smallest    наименьший размер совпавшего заголовка
     * @param extra       крупнейший размер заголовков мельче {@code smallest} (их нет в закладках) или 0
     */
    private record Outline(Map<Line, Bookmark> matched, Set<Line> attached, Map<Integer, Integer> depthLevels,
                           Map<Float, Integer> sizeLevels, float smallest, float extra) {

        static final Outline NONE = new Outline(Map.of(), Set.of(), Map.of(), Map.of(), 0, 0);

        static Outline of(List<List<Line>> pages, List<List<Bookmark>> bookmarks, Body body) {
            Map<Line, Bookmark> matched = new IdentityHashMap<>();
            Set<Line> attached = Collections.newSetFromMap(new IdentityHashMap<>());
            for (int index = 0; index < pages.size(); index++) {
                if (!bookmarks.get(index).isEmpty()) {
                    match(pages.get(index), bookmarks.get(index), body, matched, attached);
                }
            }
            if (matched.isEmpty()) {
                return NONE;
            }
            List<Integer> ordered = matched.values().stream().map(Bookmark::depth).distinct().sorted().toList();
            Map<Integer, Integer> depthLevels = new HashMap<>();
            for (int index = 0; index < ordered.size(); index++) {
                depthLevels.put(ordered.get(index), Math.min(MAX_LEVEL, index + 1));
            }
            Map<Float, Integer> sizeLevels = new HashMap<>();
            List<Float> unmatched = new ArrayList<>();
            for (List<Line> lines : pages) {
                for (Line line : lines) {
                    List<Glyph> visible = visible(line);
                    if (!isHeadingLine(visible, body)) {
                        continue;
                    }
                    float size = rounded(visible.getFirst().size());
                    Bookmark bookmark = matched.get(line);
                    if (bookmark == null) {
                        if (visible.size() >= MIN_HEADING_GLYPHS) {
                            unmatched.add(size);
                        }
                    } else if (!attached.contains(line)) {
                        sizeLevels.putIfAbsent(size, depthLevels.get(bookmark.depth()));
                    }
                }
            }
            float smallest = sizeLevels.keySet().stream().min(Float::compare).orElse(0f);
            float extra = unmatched.stream().filter(size -> size < smallest).max(Float::compare).orElse(0f);
            return new Outline(matched, attached, depthLevels, sizeLevels, smallest, extra);
        }

        /** Сопоставление строк шрифта заголовка одной страницы с её закладками (см. описание записи). */
        private static void match(List<Line> page, List<Bookmark> bookmarks, Body body, Map<Line, Bookmark> matched,
                                  Set<Line> attached) {
            List<Line> lines = page.stream().sorted(Comparator.comparingDouble(Line::bottom)).toList();
            List<Boolean> heading = lines.stream().map(line -> isHeadingLine(visible(line), body)).toList();
            for (int start = 0; start < lines.size(); start++) {
                if (!heading.get(start)) {
                    continue;
                }
                int end = start;
                while (end + 1 < lines.size() && heading.get(end + 1) && lines.get(end + 1).bottom() - lines.get(end).bottom()
                        < HEADING_JOIN_SPACING * Math.max(size(lines.get(end)), size(lines.get(end + 1)))) {
                    end++;
                }
                List<Line> block = lines.subList(start, end + 1);
                Bookmark whole = block.size() > 1
                        ? best(block.stream().map(line -> key(plain(line))).reduce("", String::concat), bookmarks) : null;
                for (Line line : block) {
                    Bookmark own = whole != null ? whole : best(key(plain(line)), bookmarks);
                    if (own != null) {
                        matched.put(line, own);
                    }
                }
                start = end;
            }
            for (int index = 0; index < lines.size(); index++) {
                Line line = lines.get(index);
                if (!heading.get(index) || matched.containsKey(line)) {
                    continue;
                }
                for (int near : new int[] {index - 1, index + 1}) {
                    Bookmark neighbour = near >= 0 && near < lines.size() ? matched.get(lines.get(near)) : null;
                    if (neighbour != null && !attached.contains(lines.get(near))
                            && isSubsequence(key(plain(line)), key(neighbour.title()))) {
                        matched.put(line, neighbour);
                        attached.add(line);
                        break;
                    }
                }
            }
        }

        /** @return закладка, которую текст покрывает полнее всех, если не меньше {@link #MIN_COVER}, иначе {@code null} */
        private static Bookmark best(String key, List<Bookmark> bookmarks) {
            Bookmark best = null;
            float bestCover = MIN_COVER;
            for (Bookmark bookmark : bookmarks) {
                float cover = cover(key, key(bookmark.title()));
                if (cover >= bestCover) {
                    best = bookmark;
                    bestCover = cover;
                }
            }
            return best;
        }

        /** @return доля названия закладки, которую покрывает текст строки (0 — не совпадает) */
        static float cover(String key, String title) {
            if (key.isEmpty() || title.isEmpty()) {
                return 0;
            }
            if (isSubsequence(key, title)) {
                return (float) key.length() / title.length();
            }
            return title.length() >= MIN_TITLE_KEY && key.contains(title) ? (float) title.length() / key.length() : 0;
        }

        /** @return буквы {@code part} идут в {@code whole} в том же порядке (возможно, с пропусками) */
        private static boolean isSubsequence(String part, String whole) {
            int found = 0;
            for (int index = 0; index < whole.length() && found < part.length(); index++) {
                if (whole.charAt(index) == part.charAt(found)) {
                    found++;
                }
            }
            return !part.isEmpty() && found == part.length();
        }

        private static float size(Line line) {
            List<Glyph> visible = visible(line);
            return visible.isEmpty() ? 0 : visible.getFirst().size();
        }

        boolean present() {
            return !depthLevels.isEmpty();
        }

        int deepest() {
            return depthLevels.values().stream().max(Integer::compare).orElse(0);
        }

        /** @return только буквы и цифры строчными, лигатуры разобраны: «Chapter 2: Operators» → «chapter2operators» */
        static String key(String text) {
            return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "");
        }
    }

    /**
     * Строки страницы. Мелкие не моноширинные буквы (номера сносок) не образуют своей строки, а приклеиваются к строке,
     * в высоту которой попадают.
     */
    static List<Line> lines(List<Glyph> glyphs, float bodySize) {
        List<Glyph> regular = new ArrayList<>();
        Set<Glyph> small = new HashSet<>();
        for (Glyph glyph : glyphs) {
            (glyph.size() < SUPERSCRIPT_SHARE * bodySize && !isMono(glyph.font()) ? small : regular).add(glyph);
        }
        List<List<Glyph>> rows = new ArrayList<>(group(regular));
        List<Glyph> alone = new ArrayList<>();
        for (Glyph glyph : small) {
            List<Glyph> host = hostRow(rows, glyph, bodySize);
            if (host == null) {
                alone.add(glyph);
            } else {
                host.add(glyph);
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

    /** Строки без учёта сносок — для поиска подписей таблиц. */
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

    private static List<Glyph> hostRow(List<List<Glyph>> rows, Glyph glyph, float bodySize) {
        float middle = (glyph.area().top() + glyph.area().bottom()) / 2;
        for (List<Glyph> row : rows) {
            float bottom = row.getFirst().area().bottom();
            double left = row.stream().mapToDouble(each -> each.area().x0()).min().orElse(0);
            double right = row.stream().mapToDouble(each -> each.area().x1()).max().orElse(0);
            if (middle >= bottom - 1.2 * bodySize && middle <= bottom + 1
                    && glyph.area().x0() >= left - 3 * bodySize && glyph.area().x0() <= right + 3 * bodySize) {
                return row;
            }
        }
        return null;
    }

    /** Строки без колонтитулов, номеров страниц и строк-мусора по шаблонам. */
    private static List<List<Line>> withoutJunk(List<PdfPage> pages, List<List<Line>> lines, List<Pattern> junk) {
        Map<String, Integer> repeats = new HashMap<>();
        for (int index = 0; index < pages.size(); index++) {
            float height = pages.get(index).height();
            lines.get(index).stream().filter(line -> inMargin(line, height)).map(PdfMarkdown::runningKey).distinct()
                    .forEach(key -> repeats.merge(key, 1, Integer::sum));
        }
        Integer offset = pageOffset(pages, lines, repeats);
        List<List<Line>> kept = new ArrayList<>();
        for (int index = 0; index < pages.size(); index++) {
            float height = pages.get(index).height();
            Integer expected = offset == null ? null : index + offset;
            kept.add(lines.get(index).stream().filter(line -> {
                String text = plain(line);
                if (junk.stream().anyMatch(pattern -> pattern.matcher(text).find())) {
                    return false;
                }
                return !inMargin(line, height)
                        || (repeats.getOrDefault(runningKey(line), 0) < RUNNING_PAGES && !PAGE_NUMBER.matcher(text).matches()
                        && (expected == null || !expected.equals(edgeNumber(spaced(line)))));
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
                    .map(line -> edgeNumber(spaced(line))).filter(java.util.Objects::nonNull).distinct()
                    .forEach(number -> votes.merge(number - page, 1, Integer::sum));
        }
        return votes.entrySet().stream().filter(vote -> vote.getValue() >= RUNNING_PAGES)
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    /**
     * @return текст строки с пробелами там, где между буквами промежуток больше {@link #SPACE_GAP} их размера (как в
     *         тексте абзаца): у {@link #plain} пробелов нет, если PDF не кладёт их буквами
     */
    private static String spaced(Line line) {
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

    /** @return номер в начале или в конце строки ({@link #EDGE_NUMBER}) или {@code null} */
    private static Integer edgeNumber(String text) {
        java.util.regex.Matcher number = EDGE_NUMBER.matcher(text);
        if (!number.find()) {
            return null;
        }
        return Integer.valueOf(number.group(1) != null ? number.group(1) : number.group(2));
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
                if (visible.size() >= MIN_HEADING_GLYPHS) {
                    float size = rounded(visible.getFirst().size());
                    if (visible.stream().allMatch(glyph -> rounded(glyph.size()) == size && body.isHeadingFont(glyph.font(), size))) {
                        sizes.add(size);
                    }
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
        private final String language;
        private final List<String> out = new ArrayList<>();
        private final List<Figure> figures = new ArrayList<>();
        private final StringBuilder paragraph = new StringBuilder();
        private final List<CodeLine> code = new ArrayList<>();
        private final List<String> footnotes = new ArrayList<>();
        private boolean quote;
        private boolean inFootnote;
        private Float previousBottom;
        private Line previousText;
        private int lastHeadingLevel;
        /** Уровень последнего заголовка из закладок; до первого — самый глубокий уровень закладок. */
        private int lastOutlineLevel;
        /** Размер заголовка → уровень последнего совпавшего с закладкой заголовка этого размера. */
        private final TreeMap<Float, Integer> outlineSizes = new TreeMap<>();
        /** Закладка последнего заголовка; строки одной закладки подряд — один заголовок. */
        private Bookmark lastBookmark;
        private float textRight;
        private float pageHeight;
        private float codeCharWidth = 1;

        Writer(Style style, String language) {
            this.style = style;
            this.body = style.body();
            this.language = language;
            this.lastOutlineLevel = style.outline().deepest();
            this.outlineSizes.putAll(style.outline().sizeLevels());
        }

        void page(List<Line> lines, List<Figure> pageFigures, float height) {
            List<Object> items = new ArrayList<>(lines);
            items.addAll(pageFigures);
            items.sort(Comparator.comparingDouble(item -> item instanceof Figure figure ? figure.area().top() : top((Line) item)));
            previousBottom = null;
            previousText = null;
            inFootnote = false;
            pageHeight = height;
            textRight = (float) lines.stream().filter(body::isBodyLine)
                    .mapToDouble(line -> line.glyphs().getLast().area().x1()).max().orElse(0);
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
            long mono = visible.stream().filter(glyph -> isMono(glyph.font())).count();
            if (mono >= CODE_SHARE * visible.size()) {
                flushParagraph();
                codeLine(line, visible, spacing);
            } else {
                flushCode();
                int level = headingLevel(line, visible, spacing, next);
                if (level > 0) {
                    heading(level, text(line.glyphs(), false).strip(), spacing, visible.getFirst().size(), style.outline().matched().get(line));
                } else {
                    textLine(line, visible, spacing);
                }
            }
            previousBottom = line.bottom();
        }

        /** Текст сноски: строка с мелкой цифрой в начале или её продолжение внизу страницы. */
        private boolean footnote(Line line, List<Glyph> visible, float spacing) {
            Glyph first = visible.getFirst();
            boolean starts = first.size() < SUPERSCRIPT_SHARE * body.size() && !isMono(first.font())
                    && Character.isDigit(first.text().charAt(0));
            if (starts) {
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
                footnotes.add("[^" + number + "]: " + inline(rest, line.bottom()).strip());
                inFootnote = true;
                return true;
            }
            boolean continues = inFootnote && !footnotes.isEmpty() && top(line) > FOOTNOTE_AREA * pageHeight
                    && spacing < CODE_BLANK_SPACING * body.size();
            if (continues) {
                footnotes.set(footnotes.size() - 1, footnotes.getLast() + " " + inline(line.glyphs(), line.bottom()).strip());
                return true;
            }
            inFootnote = false;
            return false;
        }

        /** Уровень заголовка по шрифту или по отдельно стоящей короткой жирной строке; 0 — не заголовок. */
        private int headingLevel(Line line, List<Glyph> visible, float spacing, Line next) {
            float size = rounded(visible.getFirst().size());
            boolean headingFont = isHeadingLine(visible, body);
            Outline outline = style.outline();
            if (outline.present()) {
                if (headingFont) {
                    int level = outlineLevel(line, visible, size);
                    if (level > 0) {
                        return level;
                    }
                }
            } else if (headingFont && style.levels().containsKey(size)) {
                return style.levels().get(size);
            }
            boolean boldLine = visible.stream().allMatch(glyph -> BOLD.matcher(glyph.font()).find())
                    && familyOf(visible.getFirst().font()).equals(body.family()) && size == body.size()
                    && !CAPTION.matcher(plain(line)).find() && visible.getLast().area().x1() < textRight - SHORT_LINE_SHARE * body.size();
            float paragraphSpacing = PARAGRAPH_SPACING * Math.max(style.leading(), MIN_LINE_SPACING * body.size());
            boolean standsAlone = (previousBottom == null || spacing > paragraphSpacing)
                    && (next == null || next.bottom() - line.bottom() > paragraphSpacing);
            int above = outline.present() ? lastOutlineLevel + (outline.extra() > 0 ? 1 : 0) : style.levels().size();
            return boldLine && standsAlone ? Math.min(MAX_LEVEL, above + 1) : 0;
        }

        /**
         * Уровень строки шрифта заголовка при закладках: совпала с закладкой — уровень закладки; размера {@code extra} —
         * на один ниже последнего заголовка из закладок; не совпала, но не мельче совпавших — уровень последнего
         * совпавшего заголовка ближайшего размера не меньше её (крупнее всех — 1); иначе 0.
         */
        private int outlineLevel(Line line, List<Glyph> visible, float size) {
            Outline outline = style.outline();
            Bookmark bookmark = outline.matched().get(line);
            if (bookmark != null) {
                int level = outline.depthLevels().get(bookmark.depth());
                if (!outline.attached().contains(line)) {
                    lastOutlineLevel = level;
                    outlineSizes.put(size, level);
                }
                return level;
            }
            if (size == outline.extra()) {
                return Math.min(MAX_LEVEL, lastOutlineLevel + 1);
            }
            if (size >= outline.smallest() && visible.size() >= MIN_HEADING_GLYPHS) {
                Map.Entry<Float, Integer> nearest = outlineSizes.ceilingEntry(size);
                return nearest == null ? 1 : nearest.getValue();
            }
            return 0;
        }

        private void codeLine(Line line, List<Glyph> visible, float spacing) {
            if (!code.isEmpty() && spacing > CODE_BLANK_SPACING * visible.getFirst().size()) {
                code.add(new CodeLine(Float.NaN, ""));
            }
            code.add(new CodeLine(visible.getFirst().area().x0(), text(line.glyphs(), true).stripTrailing()));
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

        private void textLine(Line line, List<Glyph> visible, float spacing) {
            String markdown = inline(line.glyphs(), line.bottom());
            String plain = text(line.glyphs(), false).strip();
            boolean bullet = BULLET.matcher(plain).find();
            boolean note = isNote(visible);
            float paragraphSpacing = PARAGRAPH_SPACING * Math.max(style.leading(), MIN_LINE_SPACING * visible.getFirst().size());
            if (spacing > paragraphSpacing || CAPTION.matcher(plain).find() || bullet || startsParagraph(line) || note != quote) {
                flushParagraph();
            }
            quote = note;
            previousText = line;
            lastHeadingLevel = 0;
            String next = markdown.strip();
            if (bullet) {
                paragraph.append("- ").append(BULLET.matcher(next).replaceFirst(""));
                return;
            }
            // Жирное или курсив через несколько строк — один кусок: маркеры на стыке строк («…**» + «**…») убираются,
            // иначе в абзаце остаётся «** **» (врезки Pluta набраны полужирным целиком).
            for (String marker : List.of("**", "*")) {
                if (endsWithMarker(paragraph, marker) && next.startsWith(marker) && !next.startsWith(marker + "*")) {
                    paragraph.setLength(paragraph.length() - marker.length());
                    next = next.substring(marker.length());
                    break;
                }
            }
            boolean hyphenated = !paragraph.isEmpty() && paragraph.charAt(paragraph.length() - 1) == '-'
                    && !next.isEmpty() && Character.isLowerCase(next.charAt(0));
            boolean urlGoesOn = BROKEN_URL.matcher(paragraph).find() && !next.isEmpty()
                    && !Character.isWhitespace(next.charAt(0));
            if (!paragraph.isEmpty() && !hyphenated && !urlGoesOn) {
                paragraph.append(' ');
            }
            paragraph.append(next);
        }

        /** @return абзац кончается маркером ровно этой длины («**», но не «***»; «*», но не «**») */
        private static boolean endsWithMarker(StringBuilder text, String marker) {
            int length = text.length();
            return length > marker.length() && text.substring(length - marker.length()).equals(marker)
                    && text.charAt(length - marker.length() - 1) != '*';
        }

        /** Врезка: строка другим семейством шрифта размера основного текста, не код. */
        private boolean isNote(List<Glyph> visible) {
            Glyph first = visible.getFirst();
            Glyph middle = visible.get(visible.size() / 2);
            return !familyOf(first.font()).equals(body.family()) && !isMono(first.font())
                    && rounded(first.size()) <= NOTE_SIZE_RATIO * body.size() && familyOf(first.font()).equals(familyOf(middle.font()));
        }

        /** Отступ первой строки или конец предыдущего абзаца короткой строкой. */
        private boolean startsParagraph(Line line) {
            if (previousText == null) {
                return false;
            }
            float size = body.size();
            boolean indented = textStart(line) > textStart(previousText) + INDENT_SHARE * size;
            boolean previousShort = previousText.glyphs().getLast().area().x1() < textRight - SHORT_LINE_SHARE * size
                    && SENTENCE_END.matcher(plain(previousText)).find();
            return indented || previousShort;
        }

        /** Левый край текста строки без маркера списка и без метки висячего отступа («1.4», «a)»). */
        private static float textStart(Line line) {
            List<Glyph> glyphs = line.glyphs().stream()
                    .filter(glyph -> !glyph.text().isBlank() && !BULLET.matcher(glyph.text()).find()).toList();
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
                String text = SYLLABLE_BREAK.matcher(paragraph).replaceAll("");
                out.add(quote ? NOTE_MARK + "\n> " + text : text);
                out.add("");
                paragraph.setLength(0);
            }
        }

        private void flushCode() {
            if (code.isEmpty()) {
                return;
            }
            float base = (float) code.stream().filter(line -> !Float.isNaN(line.x0()))
                    .mapToDouble(CodeLine::x0).min().orElse(0);
            out.add("```" + language);
            for (CodeLine line : code) {
                int indent = Float.isNaN(line.x0()) ? 0 : Math.round((line.x0() - base) / codeCharWidth);
                out.add(" ".repeat(Math.max(0, indent)) + line.text());
            }
            out.add("```");
            out.add("");
            code.clear();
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
                glyphs = line.stream().filter(glyph -> !glyph.text().isBlank()).toList();
                codeCharWidth = (float) glyphs.stream().mapToDouble(glyph -> glyph.area().width()).average().orElse(1);
            }
            StringBuilder text = new StringBuilder();
            Glyph previous = null;
            for (Glyph glyph : glyphs) {
                if (previous != null) {
                    float gap = glyph.area().x0() - previous.area().x1();
                    if (codeLine && gap > SPACE_GAP * glyph.size()) {
                        text.append(" ".repeat(Math.max(1, Math.round(gap / codeCharWidth))));
                    } else if (!codeLine && gap > SPACE_GAP * glyph.size() && !previous.text().isBlank() && !glyph.text().isBlank()) {
                        text.append(' ');
                    }
                }
                text.append(glyph.text());
                previous = glyph;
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
                case "footnote" -> "[^" + content + "]";
                default -> escape(content);
            };
            return lead + marked + trail;
        }
    }

    /** Строка блока кода: левый край ({@code NaN} — пустая строка) и текст. */
    private record CodeLine(float x0, String text) {
    }

    static String plain(Line line) {
        StringBuilder text = new StringBuilder();
        line.glyphs().forEach(glyph -> text.append(glyph.text()));
        return text.toString().strip();
    }

    private static List<Glyph> visible(Line line) {
        return line.glyphs().stream().filter(glyph -> !glyph.text().isBlank()).toList();
    }

    private static Glyph firstVisible(Line line) {
        return line.glyphs().stream().filter(glyph -> !glyph.text().isBlank()).findFirst().orElse(null);
    }

    static float top(Line line) {
        return (float) line.glyphs().stream().mapToDouble(glyph -> glyph.area().top()).min().orElse(line.bottom());
    }

    /** Семейство шрифта — имя до первого «-» или «,»: {@code LiberationSerif-Bold} → {@code LiberationSerif}. */
    private static String familyOf(String font) {
        int end = font.length();
        for (char separator : new char[] {'-', ','}) {
            int index = font.indexOf(separator);
            if (index >= 0) {
                end = Math.min(end, index);
            }
        }
        return font.substring(0, end);
    }

    private static float rounded(float size) {
        return Math.round(size * SIZE_STEP) / SIZE_STEP;
    }

    private static String escape(String text) {
        return MARKDOWN_SPECIAL.matcher(text).replaceAll("\\\\$1");
    }
}
