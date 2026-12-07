package com.mindry.pdfparse;

import java.util.Locale;

/**
 * Колонтитулы и номера страниц: строка у верхнего или нижнего края страницы. Повторяется ли она по книге, решает
 * профиль ({@link ProfileBuilder}): для этого строка сводится к ключу — край и текст без цифр.
 */
final class Edges {

    /** Край страницы — эта доля её высоты сверху и снизу. */
    private static final float EDGE_SHARE = 0.1f;

    private Edges() {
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
