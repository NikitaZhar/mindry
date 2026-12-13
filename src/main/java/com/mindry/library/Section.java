package com.mindry.library;

/**
 * Раздел оглавления, как он сохранён (без текста unit — он читается отдельно, только для страницы фрагмента).
 *
 * @param id       номер в базе
 * @param position место в оглавлении
 * @param heading  вид, название, адрес
 * @param notes    описание
 * @param flags    отдельная страница, флажок «Вопросы»
 */
public record Section(long id, SectionPosition position, SectionHeading heading, SectionNotes notes, Flags flags) {

    /**
     * Признаки узла.
     *
     * @param page отдельный узел — своя страница и строка в списке на странице родителя; {@code false} — заголовок
     *             внутри текста узла над ним (технический проект §0б)
     * @param quiz флажок «Вопросы»: у узла блок вопросов — он покрывает текст узла и всё под ним (технический проект
     *             §0б, п. 11)
     */
    public record Flags(boolean page, boolean quiz) {
    }

    /** Отдельный узел ({@code page = true}) без флажка «Вопросы». */
    public Section(long id, SectionPosition position, SectionHeading heading, SectionNotes notes) {
        this(id, position, heading, notes, new Flags(true, false));
    }

    /** @return отдельный узел со своей страницей ({@link Flags#page}) */
    public boolean page() {
        return flags.page();
    }

    /** @return у узла флажок «Вопросы» ({@link Flags#quiz}) */
    public boolean quiz() {
        return flags.quiz();
    }
}
