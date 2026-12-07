package com.mindry.pdfparse;

import java.util.Set;

/**
 * Профиль книги — величины, измеренные по всем страницам файла ({@link ProfileBuilder}); по ним собираются абзацы
 * ({@link ParagraphAssembler}). Пороги не подбираются под книгу: их даёт сама книга (правила разбора PDF §0).
 *
 * @param bodySize       размер основного шрифта, пункты (самый частый размер букв не моноширинным шрифтом)
 * @param linePitch      шаг строк внутри абзаца — расстояние между линиями соседних строк основного текста
 * @param paragraphBreak промежуток между линиями строк больше этого — новый абзац (середина между шагом строк и
 *                       промежутком абзацев)
 * @param wordSpace      ширина пробела основного текста — самая частая ширина символа пробела в его строках
 * @param odd            колонка текста нечётных страниц
 * @param even           колонка текста чётных страниц
 * @param edgeLines      ключи колонтитулов и номеров страниц ({@link Edges#key}) — такие строки убираются
 */
public record BookProfile(float bodySize, float linePitch, float paragraphBreak, float wordSpace, Column odd,
                          Column even, Set<String> edgeLines) {

    /**
     * Колонка текста страниц одной чётности.
     *
     * @param left  левый край строк основного текста
     * @param right правый край колонки: левее него кончаются почти все строки основного текста
     */
    public record Column(float left, float right) {
    }

    /** @return колонка страницы с этим номером */
    public Column column(int page) {
        return page % 2 == 0 ? even : odd;
    }
}
