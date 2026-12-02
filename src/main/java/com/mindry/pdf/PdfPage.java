package com.mindry.pdf;

import java.util.List;

/**
 * Прочитанная страница PDF.
 *
 * @param glyphs    буквы страницы, кроме букв внутри таблиц (таблица — картинка)
 * @param figures   рисунки и таблицы картинками
 * @param height    высота страницы в пунктах — по ней видны поля, где стоят колонтитулы
 * @param bookmarks закладки PDF, ведущие на эту страницу ({@link Bookmark}); пусто — закладок нет
 * @param frames    рамки из двойных линеек (Boyarsky 830: «Where Did the JRE Go?», заметки): строка внутри — не заголовок,
 *                  если её нет в закладках; врезкой текст не оформляется (Р8)
 */
public record PdfPage(List<Glyph> glyphs, List<Figure> figures, float height, List<Bookmark> bookmarks, List<Area> frames) {

    /** Страница без закладок и рамок — заголовки по шрифтам. */
    public PdfPage(List<Glyph> glyphs, List<Figure> figures, float height) {
        this(glyphs, figures, height, List.of(), List.of());
    }

    /** Страница без рамок из двойных линеек. */
    public PdfPage(List<Glyph> glyphs, List<Figure> figures, float height, List<Bookmark> bookmarks) {
        this(glyphs, figures, height, bookmarks, List.of());
    }
}
