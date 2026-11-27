package com.mindry.library;

import java.util.List;

/**
 * Раздел, загруженный с сайта, со всеми вложенными разделами — ещё не сохранён.
 *
 * @param heading  вид, название, адрес
 * @param notes    описание и требования
 * @param content  текст unit или {@code null} у learning path и модуля
 * @param children вложенные разделы в порядке сайта
 */
public record ImportedSection(SectionHeading heading, SectionNotes notes, UnitContent content,
                              List<ImportedSection> children) {
}
