package com.mindry.pdf;

import java.util.List;

/**
 * Прочитанная страница PDF.
 *
 * @param glyphs    буквы страницы, кроме букв внутри таблиц (таблица — картинка)
 * @param figures   рисунки и таблицы картинками
 * @param height    высота страницы в пунктах — по ней видны поля, где стоят колонтитулы
 * @param bookmarks закладки PDF, ведущие на эту страницу ({@link Bookmark}); пусто — закладок нет
 */
public record PdfPage(List<Glyph> glyphs, List<Figure> figures, float height, List<Bookmark> bookmarks) {

    /** Страница без закладок — заголовки по шрифтам. */
    public PdfPage(List<Glyph> glyphs, List<Figure> figures, float height) {
        this(glyphs, figures, height, List.of());
    }
}
