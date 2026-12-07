package com.mindry.pdf;

import com.mindry.pdfparse.Area;
import com.mindry.pdfparse.Bookmark;
import com.mindry.pdfparse.Glyph;

import java.util.List;

/**
 * Прочитанная страница PDF.
 *
 * @param glyphs    буквы страницы, кроме букв внутри таблиц (таблица — картинка) и пояснений сбоку от кода
 * @param figures   рисунки и таблицы картинками
 * @param height    высота страницы в пунктах — по ней видны поля, где стоят колонтитулы
 * @param bookmarks закладки PDF, ведущие на эту страницу ({@link Bookmark}); пусто — закладок нет
 * @param marks     рамки из двойных линеек, пояснения к коду и сомнения разбора ({@link PageMarks})
 */
public record PdfPage(List<Glyph> glyphs, List<Figure> figures, float height, List<Bookmark> bookmarks, PageMarks marks) {

    /** Страница без закладок и разметки — заголовки по шрифтам. */
    public PdfPage(List<Glyph> glyphs, List<Figure> figures, float height) {
        this(glyphs, figures, height, List.of(), PageMarks.NONE);
    }

    /** Страница без разметки. */
    public PdfPage(List<Glyph> glyphs, List<Figure> figures, float height, List<Bookmark> bookmarks) {
        this(glyphs, figures, height, bookmarks, PageMarks.NONE);
    }

    /** Страница с рамками из двойных линеек, без пояснений к коду. */
    public PdfPage(List<Glyph> glyphs, List<Figure> figures, float height, List<Bookmark> bookmarks, List<Area> frames) {
        this(glyphs, figures, height, bookmarks, new PageMarks(frames, List.of(), List.of()));
    }

    /** @return рамки из двойных линеек ({@link PageMarks#frames}) */
    public List<Area> frames() {
        return marks.frames();
    }

    /** @return пояснения сбоку от кода ({@link PageMarks#notes}) */
    public List<CodeNote> notes() {
        return marks.notes();
    }
}
