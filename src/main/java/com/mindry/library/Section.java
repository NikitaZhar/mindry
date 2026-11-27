package com.mindry.library;

/**
 * Раздел оглавления, как он сохранён (без текста unit — он читается отдельно, только для страницы фрагмента).
 *
 * @param id       номер в базе
 * @param position место в оглавлении
 * @param heading  вид, название, адрес
 * @param notes        описание и требования
 * @param prerequisite раздел — пререквизит источника: в оглавлении первым и с пометкой
 */
public record Section(long id, SectionPosition position, SectionHeading heading, SectionNotes notes,
                      boolean prerequisite) {
}
