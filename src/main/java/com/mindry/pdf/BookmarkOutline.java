package com.mindry.pdf;

import com.mindry.pdfparse.Bookmark;
import com.mindry.pdfparse.Glyph;

import static com.mindry.pdf.PdfMarkdown.HEADING_JOIN_SPACING;
import static com.mindry.pdf.PdfMarkdown.MAX_LEVEL;
import static com.mindry.pdf.PdfMarkdown.MIN_HEADING_GLYPHS;
import static com.mindry.pdf.PdfMarkdown.headingSize;
import static com.mindry.pdf.PdfMarkdown.isHeadingLine;
import static com.mindry.pdf.PdfMarkdown.isMono;
import static com.mindry.pdf.PdfMarkdown.plain;
import static com.mindry.pdf.PdfMarkdown.styleOf;
import static com.mindry.pdf.PdfMarkdown.visible;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.mindry.pdf.PdfMarkdown.Body;
import com.mindry.pdf.PdfMarkdown.Line;

/**
 * Уровни заголовков по закладкам PDF. Насыщенность и семейство шрифта на уровень не влияют.
 * <ul>
 * <li>Сравниваются буквы и цифры строчными, без пробелов и знаков: {@link #key}.</li>
 * <li>Строки шрифта заголовка, идущие подряд на странице, — один заголовок в несколько строк: сначала с закладкой
 * сравнивается он целиком (и каждая его строка должна быть куском названия), не совпал — каждая строка отдельно.</li>
 * <li>Совпадение — когда текст покрывает не меньше {@link #MIN_COVER} названия закладки: его буквы идут в названии по
 * порядку («Chapter Operators» — «Chapter 2 Operators»), или название целиком внутри текста. Начало чужого названия
 * («Storage firewall» — «Configure Azure Storage firewalls and virtual networks») не совпадение.</li>
 * <li>Строка, которая покрывает меньше, но соседняя (предыдущая или следующая строка страницы) с совпавшей строкой
 * той же закладки, а её буквы идут в названии по порядку («CHAPTER 3» над
 * «Introducing IoC and DI in Spring»), входит в тот же заголовок; на размеры уровней она не влияет.</li>
 * <li>Уровень — глубина закладки от глав ({@code Bookmarks}): глава — {@code #}, раздел — {@code ##} и т. д.
 * (решение владельца 01.12) — у одной книги одинаково при любом диапазоне страниц.</li>
 * <li>Номер в начале или в конце не мешает: строка «Pattern Matching for Java Objects 1» — закладка «1. Pattern Matching
 * for Java Objects» (Mughal), сравниваются и названия без цифр.</li>
 * </ul>
 *
 * @param matched     строка → её закладка (по тождеству строки)
 * @param attached    строки, вошедшие в заголовок соседней строки
 * @param depthLevels глубина закладки → уровень; пусто — закладок нет или ни одна не совпала, уровни по размеру
 * @param sizes       уровни заголовков по размеру ({@link Sizes})
 * @param styleLevels стиль заголовка ({@link PdfMarkdown#styleOf}) → уровень (Р1 правил разбора PDF): стиль, которым
 *                    набраны не меньше {@link #MIN_STYLE_MATCHES} строк, совпавших с закладками, и не меньше половины всех
 *                    строк этого стиля; уровень — глубины большинства его закладок. Строка такого стиля — заголовок этого
 *                    уровня и без своей закладки
 */
record BookmarkOutline(Map<Line, Bookmark> matched, Set<Line> attached, Map<Integer, Integer> depthLevels, Sizes sizes,
                       Map<String, Integer> styleLevels) {

    /**
     * Уровни заголовков по размеру шрифта.
     *
     * @param levels   размер совпавшего заголовка → уровень первого совпадения этого размера
     * @param smallest наименьший размер совпавшего заголовка
     * @param extras   размеры заголовков мельче {@code smallest} (их нет в закладках), от крупного. Близкие размеры
     *                 (не мельче {@link #SAME_LEVEL_SHARE} самого крупного в уровне) — один уровень ({@link #extraLevel}):
     *                 подразделы Boyarsky 830 — 23 пт в главе 1 и 22 пт в главе 2. Уровней — до {@code ####}
     *                 ({@link #DEEPEST_HEADING}, требование владельца 01.12), но хотя бы один (закладки только у глав)
     */
    record Sizes(Map<Float, Integer> levels, float smallest, List<Float> extras) {
    }

    /** Размер заголовка не мельче этой доли самого крупного размера уровня — тот же уровень. */
    private static final float SAME_LEVEL_SHARE = 0.95f;
    /** Самый глубокий уровень заголовка — {@code ####}. */
    private static final int DEEPEST_HEADING = 4;

    /** Номер раздела в начале названия закладки: «4.2.5. The boolean Type…» → «4.2.5». */
    private static final java.util.regex.Pattern LEADING_NUMBER = java.util.regex.Pattern.compile("^(\\d+(\\.\\d+)*)");

    /** Закладка, которая короче строки, совпадает с ней, если в ней не меньше стольких букв и цифр. */
    private static final int MIN_TITLE_KEY = 4;
    /** Заголовок совпадает с закладкой, если покрывает не меньше этой доли её названия (или она — его). */
    private static final float MIN_COVER = 0.6f;

    /** Стиль — стиль заголовка уровня, если с закладками совпало хотя бы столько его строк. */
    private static final int MIN_STYLE_MATCHES = 2;

    static final BookmarkOutline NONE = new BookmarkOutline(Map.of(), Set.of(), Map.of(), new Sizes(Map.of(), 0, List.of()), Map.of());

    static BookmarkOutline of(List<List<Line>> pages, List<List<Bookmark>> bookmarks, Body body) {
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
        Map<Integer, Integer> depthLevels = new HashMap<>();
        matched.values().forEach(bookmark -> depthLevels.put(bookmark.depth(), Math.min(MAX_LEVEL, bookmark.depth())));
        int deepest = depthLevels.values().stream().max(Integer::compare).orElse(0);
        Map<Float, Integer> sizeLevels = new HashMap<>();
        List<Float> unmatched = new ArrayList<>();
        for (List<Line> lines : pages) {
            for (Line line : lines) {
                List<Glyph> visible = visible(line);
                if (!isHeadingLine(visible, body)) {
                    continue;
                }
                float size = headingSize(visible);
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
        // Только крупнее основного шрифта: строка размера основного (жирная другого семейства — варианты ответов и
        // названия врезок Boyarsky 829) заголовком становится лишь по закладке или отдельно стоящей жирной строкой.
        List<Float> extras = new ArrayList<>();
        int levels = 0;
        Float head = null;
        for (Float size : unmatched.stream().filter(size -> size < smallest && size > body.size()).distinct()
                .sorted(Comparator.reverseOrder()).toList()) {
            if (head == null || size < SAME_LEVEL_SHARE * head) {
                levels++;
                head = size;
            }
            if (levels > Math.max(1, DEEPEST_HEADING - deepest)) {
                break;
            }
            extras.add(size);
        }
        return new BookmarkOutline(matched, attached, depthLevels, new Sizes(sizeLevels, smallest, List.copyOf(extras)),
                styleLevels(pages, matched, attached, depthLevels, body));
    }

    /** Уровни стилей заголовков ({@code styleLevels} в описании записи); стиль основного текста — никогда не заголовок. */
    private static Map<String, Integer> styleLevels(List<List<Line>> pages, Map<Line, Bookmark> matched, Set<Line> attached,
                                                    Map<Integer, Integer> depthLevels, Body body) {
        Map<String, Integer> lines = new HashMap<>();
        Map<String, Map<Integer, Integer>> depths = new HashMap<>();
        for (List<Line> page : pages) {
            for (Line line : page) {
                List<Glyph> visible = visible(line);
                if (visible.size() < MIN_HEADING_GLYPHS) {
                    continue;
                }
                String style = styleOf(visible);
                lines.merge(style, 1, Integer::sum);
                Bookmark bookmark = matched.get(line);
                if (bookmark != null && !attached.contains(line)) {
                    depths.computeIfAbsent(style, key -> new HashMap<>()).merge(bookmark.depth(), 1, Integer::sum);
                }
            }
        }
        Map<String, Integer> levels = new HashMap<>();
        depths.forEach((style, byDepth) -> {
            int count = byDepth.values().stream().mapToInt(Integer::intValue).sum();
            if (!style.equals(body.style()) && count >= MIN_STYLE_MATCHES && count * 2 >= lines.get(style)) {
                int depth = byDepth.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
                levels.put(style, depthLevels.get(depth));
            }
        });
        return levels;
    }

    /**
     * @return строка — кандидат в заголовок для сравнения с закладками: шрифт заголовка, выделенная строка размера
     *         основного текста или строка другого стиля, чем основной текст, не мельче него и не код (Р1: заголовок
     *         узнаётся по закладке, а не по имени шрифта — «FranklinGothic-DemiItal», «HelveticaNeueLTStd-MdCn»)
     */
    private static boolean isCandidate(Line line, Body body) {
        List<Glyph> visible = visible(line);
        if (isHeadingLine(visible, body) || PdfMarkdown.isBoldLine(visible, body)) {
            return true;
        }
        long mono = visible.stream().filter(glyph -> isMono(glyph.font())).count();
        return visible.size() >= MIN_HEADING_GLYPHS && mono * 2 < visible.size() && !styleOf(visible).equals(body.style())
                && headingSize(visible) >= body.size();
    }

    /** @return уровень размера среди {@link Sizes#extras} от 0 (близкие размеры — один уровень); -1 — размера там нет */
    int extraLevel(float size) {
        int level = -1;
        Float head = null;
        for (Float extra : sizes.extras()) {
            if (head == null || extra < SAME_LEVEL_SHARE * head) {
                level++;
                head = extra;
            }
            if (extra == size) {
                return level;
            }
        }
        return -1;
    }

    /** @return сколько уровней дают {@link Sizes#extras} */
    int extraLevels() {
        return sizes.extras().isEmpty() ? 0 : extraLevel(sizes.extras().getLast()) + 1;
    }

    /** Сопоставление строк шрифта заголовка одной страницы с её закладками (см. описание записи). */
    private static void match(List<Line> page, List<Bookmark> bookmarks, Body body, Map<Line, Bookmark> matched,
                              Set<Line> attached) {
        List<Line> lines = page.stream().sorted(Comparator.comparingDouble(Line::bottom)).toList();
        // Кандидаты — строки шрифта заголовка и жирные строки размера основного текста (JLS 21, {@link PdfMarkdown#isBoldLine}).
        List<Boolean> heading = lines.stream().map(line -> isCandidate(line, body)).toList();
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
            Bookmark candidate = block.size() > 1
                    ? best(block.stream().map(line -> key(plain(line))).reduce("", String::concat), bookmarks) : null;
            // Каждая строка блока — кусок названия: иначе к названию главы прилип бы раздел сразу под ним.
            Bookmark whole = candidate != null
                    && block.stream().allMatch(line -> key(candidate.title()).contains(key(plain(line)))) ? candidate : null;
            for (Line line : block) {
                Bookmark own = whole != null ? whole : best(key(plain(line)), bookmarks);
                // Выделенная строка размера основного текста (не шрифт заголовка) — заголовок, только если начинается
                // с номера закладки: курсивные термины грамматики JLS («UnicodeEscape:») похожи на «3.3. Unicode Escapes».
                if (own != null && !isHeadingLine(visible(line), body) && !sameNumber(plain(line), own.title())) {
                    own = null;
                }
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

    /** @return у закладки нет номера в начале или строка начинается с того же номера («5.1.6.1») */
    private static boolean sameNumber(String text, String title) {
        java.util.regex.Matcher number = LEADING_NUMBER.matcher(title);
        return !number.find() || text.strip().startsWith(number.group(1));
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

    /** @return доля названия закладки, которую покрывает текст строки, — с цифрами или без (0 — не совпадает) */
    static float cover(String key, String title) {
        float exact = keyCover(key, title);
        return exact > 0 ? exact : keyCover(key.replaceAll("\\d+", ""), title.replaceAll("\\d+", ""));
    }

    private static float keyCover(String key, String title) {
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
        return headingSize(visible(line));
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
