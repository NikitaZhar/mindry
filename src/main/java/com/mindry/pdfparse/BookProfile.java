package com.mindry.pdfparse;

import java.util.Map;
import java.util.Set;

/**
 * Профиль книги — величины, измеренные по всем страницам файла ({@link ProfileBuilder}); по ним собираются абзацы и
 * заголовки ({@link ParagraphAssembler}). Пороги не подбираются под книгу: их даёт сама книга (правила разбора PDF §0).
 *
 * @param text      основной текст
 * @param odd       колонка текста нечётных страниц
 * @param even      колонка текста чётных страниц
 * @param edgeLines ключи колонтитулов и номеров страниц ({@link Edges#key}) — такие строки убираются
 * @param headings  стили заголовков
 */
public record BookProfile(Text text, Column odd, Column even, Set<String> edgeLines, HeadingStyles headings) {

    /**
     * Основной текст.
     *
     * @param bodySize       размер основного шрифта, пункты (самый частый размер букв не моноширинным шрифтом)
     * @param bodyStyle      основной стиль — шрифт и размер, которыми набрано больше всего букв ({@link TextLine#style})
     * @param linePitch      шаг строк внутри абзаца — расстояние между линиями соседних строк основного текста
     * @param paragraphBreak промежуток между линиями строк больше этого — новый абзац (середина между шагом строк и
     *                       промежутком абзацев)
     * @param wordSpace      ширина пробела основного текста — самая частая ширина символа пробела в его строках
     */
    public record Text(float bodySize, String bodyStyle, float linePitch, float paragraphBreak, float wordSpace) {
    }

    /**
     * Колонка текста страниц одной чётности.
     *
     * @param left  левый край строк основного текста
     * @param right правый край колонки: левее него кончаются почти все строки основного текста
     */
    public record Column(float left, float right) {
    }

    /**
     * Стили заголовков (§141): уровень заголовка без закладки — по его стилю.
     *
     * @param levels  стиль строк, совпавших с закладками ({@link TextLine#style}), → самая частая глубина этих закладок
     * @param deepest самая глубокая закладка книги (0 — закладок нет): стиль, которого у закладок нет, — уровень ниже
     */
    public record HeadingStyles(Map<String, Integer> levels, int deepest) {

        /** @return уровень заголовка, набранного этим стилем: как у закладок того же стиля, иначе ниже самой глубокой */
        public int levelOf(String style) {
            return levels.getOrDefault(style, deepest + 1);
        }
    }

    /** @return колонка страницы с этим номером */
    public Column column(int page) {
        return page % 2 == 0 ? even : odd;
    }
}
