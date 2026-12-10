package com.mindry.pdfparse;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Колонтитулы и номера страниц: строка у верхнего или нижнего края страницы. Повторяется ли она по книге, решает
 * профиль ({@link ProfileBuilder}): для этого строка сводится к ключу — край и текст без цифр ({@link #key}), а самая
 * верхняя и самая нижняя строка страницы — ещё и к ключу стиля ({@link #styleKey}, §174): колонтитул, чей текст меняется
 * с главой или разделом (Lauret — название раздела, Pro Spring 6 — «Chapter 1 ■ Introducing Spring», JLS, Boyarsky 829),
 * по тексту на 20 % страниц не повторяется, а по месту и стилю — повторяется.
 */
final class Edges {

    /** Край страницы — эта доля её высоты сверху и снизу. */
    private static final float EDGE_SHARE = 0.1f;

    private Edges() {
    }

    /**
     * @param line   строка страницы
     * @param lines  все строки страницы
     * @param height высота страницы
     * @return ключ стиля крайней строки: «верх-стиль:» или «низ-стиль:» и стиль ({@link TextLine#style}) — если строка
     *         самая верхняя на странице и у верхнего края (или самая нижняя и у нижнего), не код и набрана не основным
     *         стилем своей страницы ({@link #pageStyle}: первая строка текста главы, свёрстанной другим размером, —
     *         основной стиль страницы, не колонтитул, Boyarsky 830, §147); иначе {@code null}
     */
    static String styleKey(TextLine line, List<TextLine> lines, float height) {
        String zone = line.bottom() <= EDGE_SHARE * height && lines.stream().allMatch(other -> other.top() >= line.top())
                ? "верх-стиль:"
                : line.top() >= (1 - EDGE_SHARE) * height && lines.stream().allMatch(other -> other.bottom() <= line.bottom())
                ? "низ-стиль:" : null;
        String style = line.style();
        return zone == null || line.isCode() || style.isEmpty() || style.equals(pageStyle(lines)) ? null : zone + style;
    }

    /** @return стиль, которым набрано больше всего букв страницы (не моноширинных) */
    static String pageStyle(List<TextLine> lines) {
        return lines.stream().flatMap(line -> line.glyphs().stream()).filter(glyph -> !Fonts.isMono(glyph.font()))
                .collect(Collectors.groupingBy(TextLine::styleOf, TreeMap::new, Collectors.counting())).entrySet().stream()
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
    }

    /**
     * @param line   строка страницы
     * @param height высота страницы
     * @return ключ строки у края: «верх:» или «низ:» и текст строчными (пробелы — по символам пробела), цифры — «#»
     *         («низ:#» — номер страницы);
     *         строка не у края — {@code null}
     */
    static String key(TextLine line, float height) {
        String zone = line.bottom() <= EDGE_SHARE * height ? "верх:" : line.top() >= (1 - EDGE_SHARE) * height ? "низ:" : null;
        return zone == null ? null : zone + line.text(Float.POSITIVE_INFINITY).replaceAll("\\d+", "#").strip().toLowerCase(Locale.ROOT);
    }
}
