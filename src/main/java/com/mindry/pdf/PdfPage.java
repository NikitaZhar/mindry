package com.mindry.pdf;

import java.util.List;

/**
 * Прочитанная страница PDF.
 *
 * @param glyphs  буквы страницы, кроме букв внутри таблиц (таблица — картинка)
 * @param figures рисунки и таблицы картинками
 * @param height  высота страницы в пунктах — по ней видны поля, где стоят колонтитулы
 */
public record PdfPage(List<Glyph> glyphs, List<Figure> figures, float height) {
}
