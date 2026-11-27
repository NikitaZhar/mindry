package com.mindry.library;

/**
 * Раздел со своей страницей в оглавлении источника — для выгрузки оглавления библиотеки (подразделов нет).
 *
 * @param section раздел
 * @param role    его роль
 * @param depth   глубина: 0 — верхний уровень источника
 */
public record PageEntry(Section section, SectionRole role, int depth) {
}
