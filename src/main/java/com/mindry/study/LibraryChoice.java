package com.mindry.study;

import java.util.List;

/**
 * Раздел библиотеки в окне «Вставить из библиотеки» редактора плана.
 *
 * @param title    название раздела
 * @param line     строка плана, которая вставляется по щелчку ({@link PlanFile#libraryLine})
 * @param children вложенные разделы по порядку
 */
public record LibraryChoice(String title, String line, List<LibraryChoice> children) {
}
