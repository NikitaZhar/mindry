package com.mindry.pdfparse;

import java.util.Map;
import java.util.Set;

/**
 * Профиль книги — величины, измеренные по всем страницам файла ({@link ProfileBuilder}); по ним собираются абзацы,
 * заголовки и код ({@link ParagraphAssembler}). Пороги не подбираются под книгу: их даёт сама книга (правила разбора PDF
 * §0). Величины вёрстки (текст, код) — при основном размере книги {@code text.bodySize}, то есть доли этого размера:
 * страница, свёрстанная другим размером, получает те же доли от своего ({@link #at}, §147). Поля колонки, края кода и
 * колонтитулы — абсолютные: они одни на книгу.
 *
 * @param text      основной текст
 * @param code      код
 * @param columns   колонки текста нечётных и чётных страниц
 * @param edgeLines ключи колонтитулов и номеров страниц — по тексту ({@link Edges#key}) и по месту и стилю
 *                  ({@link Edges#styleKey}, §174) — такие строки убираются
 * @param headings  стили заголовков
 */
public record BookProfile(Text text, Code code, Columns columns, Set<String> edgeLines, HeadingStyles headings) {

    /** Разделитель шрифта и размера в стиле ({@link TextLine#styleOf}). */
    private static final char STYLE_SIZE = '|';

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
     * Код (§142).
     *
     * @param linePitch шаг строк кода — самое частое расстояние между линиями соседних строк кода; промежуток в два шага —
     *                  пустая строка листинга
     * @param charWidth ширина моноширинной буквы — самая частая; отступ строки кода — в таких буквах
     */
    public record Code(float linePitch, float charWidth) {
    }

    /**
     * Колонка текста страниц одной чётности.
     *
     * @param left     левый край строк основного текста
     * @param right    правый край колонки: левее него кончаются почти все строки основного текста
     * @param codeLeft левый край кода — самое частое начало строки кода: от него считаются отступы листинга
     */
    public record Column(float left, float right, float codeLeft) {
    }

    /**
     * Колонки страниц.
     *
     * @param odd  нечётных
     * @param even чётных
     */
    public record Columns(Column odd, Column even) {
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

    /**
     * @param bodySize основной размер страницы ({@link PageBody})
     * @return профиль страницы: основной стиль — шрифт книги этого размера, величины текста и кода — те же доли от её
     *         основного размера; поля, колонтитулы и стили заголовков — книги
     */
    public BookProfile at(float bodySize) {
        if (bodySize == text.bodySize()) {
            return this;
        }
        float share = bodySize / text.bodySize();
        String font = text.bodyStyle().substring(0, text.bodyStyle().lastIndexOf(STYLE_SIZE));
        Text local = new Text(bodySize, font + STYLE_SIZE + TextLine.rounded(bodySize), text.linePitch() * share,
                text.paragraphBreak() * share, text.wordSpace() * share);
        return new BookProfile(local, new Code(code.linePitch() * share, code.charWidth() * share), columns, edgeLines,
                headings);
    }

    /** @return колонка страницы с этим номером */
    public Column column(int page) {
        return page % 2 == 0 ? columns.even() : columns.odd();
    }
}
