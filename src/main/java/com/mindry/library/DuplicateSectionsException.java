package com.mindry.library;

import java.util.List;

/** Разделы с такими названиями в источнике уже есть (§208): ничего не сохранено, нужно согласие
 * пользователя заменить их. */
public class DuplicateSectionsException extends RuntimeException {

    private final transient List<DuplicateSection> duplicates;

    public DuplicateSectionsException(List<DuplicateSection> duplicates) {
        super("В источнике уже есть разделов с такими названиями: " + duplicates.size());
        this.duplicates = duplicates;
    }

    /** @return совпавшие разделы в порядке загружаемого текста */
    public List<DuplicateSection> duplicates() {
        return duplicates;
    }
}
