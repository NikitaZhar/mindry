package com.mindry.library;

/**
 * Роль раздела в источнике — от неё зависит его страница. Одинакова для книг и материалов с сайта; выводится из вида
 * раздела и роли родителя ({@link Outline#roles}), в базе не хранится.
 */
public enum SectionRole {
    /** Подтема (часть книги или документации, learning path): вводный текст и список её глав и подтем. */
    SUBTOPIC,
    /** Глава (модуль, верхний заголовок текста): свой текст и оглавление — ссылки на страницы её разделов. */
    CHAPTER,
    /** Раздел (unit, второй заголовок текста): своя страница, на ней — его текст и все подразделы подряд. */
    SECTION,
    /** Подраздел: своей страницы нет — показывается на странице раздела. */
    SUBSECTION;

    /** @return у раздела есть своя страница — он стоит в порядке листания */
    public boolean hasPage() {
        return this != SUBSECTION;
    }

    /**
     * @param kind   вид раздела
     * @param parent роль родителя; {@code null} — раздел верхнего уровня источника
     * @return роль раздела: подтема и learning path — подтема (в теме или в другой подтеме), модуль — глава; unit
     *         и раздел текста — глава в теме или подтеме, раздел в главе, подраздел глубже
     */
    static SectionRole of(SectionKind kind, SectionRole parent) {
        return switch (kind) {
            case LEARNING_PATH, PART -> SUBTOPIC;
            case MODULE -> CHAPTER;
            case UNIT, TEXT -> parent == null || parent == SUBTOPIC ? CHAPTER
                    : parent == CHAPTER ? SECTION : SUBSECTION;
        };
    }
}
