package com.mindry.library;

/**
 * Вид раздела оглавления. У MS Learn: learning path — набор модулей, модуль — набор units, unit — страница с текстом;
 * текст — раздел из текста Markdown, вставленного пользователем.
 * Набор совпадает с ограничением {@code check} столбца {@code lib_section.kind}.
 */
public enum SectionKind {
    LEARNING_PATH("Learning path"),
    MODULE("Модуль"),
    UNIT("Unit"),
    /** Раздел из вставленного текста Markdown: заголовки текста стали разделами, у каждого свой текст. */
    TEXT("Текст"),
    /** Подтема любого источника — часть книги или документации: группа глав и других подтем, вводный текст. */
    PART("Подтема");

    private final String label;

    SectionKind(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
