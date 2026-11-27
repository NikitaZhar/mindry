package com.mindry.library;

/**
 * Вид источника. В базе хранится имя константы ({@code BOOK}…), на страницах — {@link #getLabel()}.
 * Набор совпадает с ограничением {@code check} столбца {@code lib_source.kind}.
 */
public enum SourceKind {
    BOOK("Книга"),
    COURSE("Курс"),
    DOCUMENTATION("Документация"),
    ARTICLE("Статья"),
    WEBSITE("Сайт");

    private final String label;

    SourceKind(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
