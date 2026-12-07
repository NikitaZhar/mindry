package com.mindry.pdfparse;

import java.util.List;

/**
 * Строки одной страницы PDF.
 *
 * @param number номер страницы в файле, с 1
 * @param height высота видимой страницы в пунктах — по ней видны поля, где стоят колонтитулы
 * @param lines  строки сверху вниз ({@link TextLine#of})
 */
public record PageText(int number, float height, List<TextLine> lines) {
}
