package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Профиль книги ({@link BookProfile}) по всем её страницам: страницы добавляются по одной ({@link #add}) — в памяти
 * остаются только места строк, — затем {@link #build}. Каждая величина — самое частое значение по книге. Основной текст
 * строки — по основному размеру её страницы ({@link PageBody#sizes}: после всех страниц — с соседними); расстояния и ширины
 * страницы, свёрстанной другим размером, приводятся к основному размеру книги (умножаются на основной размер книги и
 * делятся на размер страницы): профиль хранит величины в долях основного размера (§147).
 * <ul>
 *   <li><b>Основной размер</b> — размер, которым набрано больше всего букв не моноширинным шрифтом.</li>
 *   <li><b>Колонтитулы и номера страниц</b> — строки у края страницы ({@link Edges}), которые без цифр повторяются
 *   не меньше чем на {@link #EDGE_REPEAT_SHARE} страниц: есть на части страниц — есть на всех (решение владельца
 *   07.12.2026); и стиль самой верхней (нижней) строки у края, не основной стиль страницы, повторённый так же (§174).</li>
 *   <li><b>Шаг строк</b> — самое частое расстояние между линиями соседних строк основного текста страницы.</li>
 *   <li><b>Граница абзаца</b> — середина между шагом строк и промежутком абзацев (самое частое расстояние больше шага,
 *   до {@link #MAX_GAP_PITCHES} шагов); промежутка нет (абзацы только отступом) — {@link #NO_GAP_BREAK} шага.</li>
 *   <li><b>Пробел</b> — самая частая ширина символа пробела в строках основного размера; символов пробела нет —
 *   {@link #NO_SPACE_SHARE} основного размера.</li>
 *   <li><b>Колонка</b> чётных и нечётных страниц: левый край — самое частое начало строки основного текста; правый —
 *   правее него кончается не больше {@link #RIGHT_OUTLIERS} строк основного текста.</li>
 *   <li><b>Основной стиль</b> — шрифт и размер, которыми набрано больше всего букв не моноширинным шрифтом.</li>
 *   <li><b>Стили заголовков</b> (§141) — стиль строк, совпавших с закладками ({@link HeadingFinder#bookmarked}), →
 *   самая частая глубина этих закладок; самая глубокая закладка книги.</li>
 *   <li><b>Код</b> (§142) — шаг строк кода (самое частое расстояние между линиями соседних строк кода), ширина
 *   моноширинной буквы (самая частая), левый край кода страниц каждой чётности (самое частое начало строки кода).</li>
 * </ul>
 */
public final class ProfileBuilder {

    private static final float EDGE_REPEAT_SHARE = 0.2f;
    /** Расстояния и края сравниваются с точностью до полупункта, ширина пробела — до десятой. */
    private static final float HALF_POINT = 2;
    private static final float TENTH = 10;
    /** Ширина моноширинной буквы сравнивается с точностью до сотой пункта. */
    private static final float HUNDRED = 100;
    /** Расстояние больше шага строк на эту долю — уже не шаг строк. */
    private static final float PITCH_TOLERANCE = 1.15f;
    private static final float MAX_GAP_PITCHES = 3;
    private static final float NO_GAP_BREAK = 1.5f;
    private static final float NO_SPACE_SHARE = 0.25f;
    private static final double RIGHT_OUTLIERS = 0.01;

    private final List<LineStat> lines = new ArrayList<>();
    private final Map<String, Set<Integer>> edgePages = new HashMap<>();
    private final Map<Float, Long> sizes = new HashMap<>();
    private final Map<String, Long> styles = new HashMap<>();
    /** Стиль строки, совпавшей с закладкой, → глубина закладки → сколько раз. */
    private final Map<String, Map<Integer, Long>> headingDepths = new HashMap<>();
    /** Ширины моноширинных букв по номеру страницы. */
    private final Map<Integer, Map<Float, Long>> monoWidths = new HashMap<>();
    /** Свой основной размер каждой страницы по порядку ({@link PageBody#of(PageText)}); нет — {@code null}. */
    private final Map<Integer, Float> ownBody = new LinkedHashMap<>();
    private int deepest;
    private int pageCount;

    /**
     * Место строки — всё, что профилю нужно от страницы.
     *
     * @param page   номер страницы
     * @param edge   ключ строки у края ({@link Edges#key}) или {@code null}
     * @param box    место строки: левый ({@code x0}) и правый ({@code x1}) края, линия строки ({@code bottom})
     * @param size   размер её текста ({@link TextLine#textSize}); у кода — 0
     * @param spaces ширины её символов пробела
     */
    private record LineStat(int page, String edge, Area box, float size, List<Float> spaces) {

        private boolean code() {
            return size == 0;
        }
    }

    /** @param page очередная страница книги, по порядку */
    public void add(PageText page) {
        pageCount++;
        ownBody.put(page.number(), PageBody.of(page).orElse(null));
        Map<Float, Long> mono = monoWidths.computeIfAbsent(page.number(), key -> new HashMap<>());
        for (TextLine line : page.lines()) {
            String edge = Edges.key(line, page.height());
            if (edge != null) {
                edgePages.computeIfAbsent(edge, key -> new HashSet<>()).add(page.number());
            }
            String styleEdge = Edges.styleKey(line, page.lines(), page.height());
            if (styleEdge != null) {
                edgePages.computeIfAbsent(styleEdge, key -> new HashSet<>()).add(page.number());
            }
            line.glyphs().stream().filter(glyph -> !Fonts.isMono(glyph.font())).forEach(glyph -> {
                sizes.merge(TextLine.rounded(glyph.size()), 1L, Long::sum);
                styles.merge(TextLine.styleOf(glyph), 1L, Long::sum);
            });
            // Буквы нулевой ширины (шрифт без ширин) — не ширина кода: отступ в буквах делился бы на 0.
            line.glyphs().stream().filter(glyph -> Fonts.isMono(glyph.font()) && glyph.area().width() > 0)
                    .forEach(glyph -> mono.merge(glyph.area().width(), 1L, Long::sum));
            float size = line.isCode() ? 0 : line.textSize();
            lines.add(new LineStat(page.number(), edge,
                    new Area(line.left(), line.top(), line.right(), line.bottom()), size,
                    line.spaces().stream().map(Area::width).toList()));
        }
        page.bookmarks().forEach(bookmark -> deepest = Math.max(deepest, bookmark.depth()));
        for (HeadingFinder.Heading heading : HeadingFinder.bookmarked(page.lines(), page.bookmarks())) {
            headingDepths.computeIfAbsent(page.lines().get(heading.first()).style(), style -> new HashMap<>())
                    .merge(heading.level(), 1L, Long::sum);
        }
    }

    /**
     * @return профиль книги по добавленным страницам
     * @throws IllegalStateException если в книге нет текста или нет абзацев в несколько строк
     */
    public BookProfile build() {
        Set<String> edgeLines = new HashSet<>();
        edgePages.forEach((key, pages) -> {
            if (pages.size() >= EDGE_REPEAT_SHARE * pageCount) {
                edgeLines.add(key);
            }
        });
        float bodySize = mostCommon(sizes).orElseThrow(() -> new IllegalStateException("В файле нет текста"));
        List<Float> pageSizes = PageBody.sizes(new ArrayList<>(ownBody.values()), bodySize);
        Map<Integer, Float> bodyOf = new HashMap<>();
        List<Integer> numbers = new ArrayList<>(ownBody.keySet());
        for (int index = 0; index < numbers.size(); index++) {
            bodyOf.put(numbers.get(index), pageSizes.get(index));
        }
        Predicate<LineStat> isBody = line -> line.size() == bodyOf.get(line.page())
                && (line.edge() == null || !edgeLines.contains(line.edge()));
        Map<Float, Long> gaps = new HashMap<>();
        Map<Float, Long> spaces = new HashMap<>();
        for (int index = 0; index < lines.size(); index++) {
            LineStat lower = lines.get(index);
            float share = bodySize / bodyOf.get(lower.page());
            if (isBody.test(lower)) {
                lower.spaces().forEach(width -> spaces.merge(Math.round(width * share * TENTH) / TENTH, 1L, Long::sum));
            }
            LineStat upper = index > 0 ? lines.get(index - 1) : null;
            if (upper != null && upper.page() == lower.page() && isBody.test(upper) && isBody.test(lower)) {
                gaps.merge(halfPoint((lower.box().bottom() - upper.box().bottom()) * share), 1L, Long::sum);
            }
        }
        float pitch = mostCommon(gaps).orElseThrow(() -> new IllegalStateException("В файле нет абзацев в несколько строк"));
        Map<Float, Long> wider = new HashMap<>(gaps);
        wider.keySet().removeIf(gap -> gap <= PITCH_TOLERANCE * pitch || gap > MAX_GAP_PITCHES * pitch);
        float paragraphBreak = mostCommon(wider).map(gap -> (pitch + gap) / 2).orElse(NO_GAP_BREAK * pitch);
        float wordSpace = mostCommon(spaces).orElse(NO_SPACE_SHARE * bodySize);
        Map<Float, Long> codeGaps = new HashMap<>();
        for (int index = 1; index < lines.size(); index++) {
            LineStat upper = lines.get(index - 1);
            LineStat lower = lines.get(index);
            if (upper.page() == lower.page() && upper.code() && lower.code()) {
                float lineGap = lower.box().bottom() - upper.box().bottom();
                codeGaps.merge(halfPoint(lineGap * bodySize / bodyOf.get(upper.page())), 1L, Long::sum);
            }
        }
        Map<Float, Long> mono = new HashMap<>();
        monoWidths.forEach((page, widths) -> widths.forEach((width, count) -> mono.merge(
                Math.round(width * bodySize / bodyOf.get(page) * HUNDRED) / HUNDRED, count, Long::sum)));
        BookProfile.Code code = new BookProfile.Code(mostCommon(codeGaps).orElse(pitch),
                mostCommon(mono).orElse(NO_SPACE_SHARE * bodySize));
        BookProfile.Column odd = column(isBody, page -> page % 2 == 1);
        BookProfile.Column even = column(isBody, page -> page % 2 == 0);
        String bodyStyle = mostCommon(styles).orElseThrow();
        Map<String, Integer> levels = new HashMap<>();
        headingDepths.forEach((style, depths) -> {
            if (!style.equals(bodyStyle)) {
                levels.put(style, mostCommon(depths).orElseThrow());
            }
        });
        BookProfile.Text text = new BookProfile.Text(bodySize, bodyStyle, pitch, paragraphBreak, wordSpace);
        return new BookProfile(text, code, new BookProfile.Columns(odd == null ? even : odd, even == null ? odd : even),
                Set.copyOf(edgeLines), new BookProfile.HeadingStyles(Map.copyOf(levels), deepest));
    }

    /** @return колонка страниц, отобранных {@code pages}; на них нет основного текста — {@code null} */
    private BookProfile.Column column(Predicate<LineStat> isBody, Predicate<Integer> pages) {
        List<LineStat> body = lines.stream().filter(line -> isBody.test(line) && pages.test(line.page())).toList();
        if (body.isEmpty()) {
            return null;
        }
        Map<Float, Long> lefts = new HashMap<>();
        body.forEach(line -> lefts.merge(halfPoint(line.box().x0()), 1L, Long::sum));
        List<Float> rights = new ArrayList<>(body.stream().map(line -> line.box().x1()).toList());
        rights.sort(null);
        Map<Float, Long> codeLefts = new HashMap<>();
        lines.stream().filter(line -> line.code() && pages.test(line.page()))
                .forEach(line -> codeLefts.merge(halfPoint(line.box().x0()), 1L, Long::sum));
        float left = mostCommon(lefts).orElseThrow();
        return new BookProfile.Column(left, rights.get((int) Math.ceil((1 - RIGHT_OUTLIERS) * (rights.size() - 1))),
                mostCommon(codeLefts).orElse(left));
    }

    private static float halfPoint(float value) {
        return Math.round(value * HALF_POINT) / HALF_POINT;
    }

    /** @return самый частый ключ (при равенстве — больший); счёт пуст — нет */
    private static <K extends Comparable<K>> Optional<K> mostCommon(Map<K, Long> counts) {
        return counts.entrySet().stream()
                .max(Map.Entry.<K, Long>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey);
    }
}
