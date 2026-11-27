package com.mindry.library;

import java.time.LocalDate;

/**
 * Источник библиотеки, как он сохранён.
 *
 * @param id      номер в базе
 * @param card    карточка источника
 * @param addedOn дата добавления; задаётся при создании и потом не меняется
 */
public record Source(long id, SourceCard card, LocalDate addedOn) {
}
