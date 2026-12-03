package com.mindry.library;

import org.springframework.stereotype.Component;

/**
 * Хранилища библиотеки, которые нужны {@link SectionService} вместе: так у конструктора сервиса не больше пяти
 * параметров (рабочий контракт §3.10).
 *
 * @param sections разделы
 * @param assets   рисунки
 * @param sources  источники
 */
@Component
public record LibraryRepositories(SectionRepository sections, AssetRepository assets, SourceRepository sources) {
}
