package com.mindry.library;

/**
 * Раздел источника с тем же названием, что у раздела в загружаемом тексте (§208, §210): заменяется только с согласия
 * пользователя.
 *
 * @param section     раздел, который уже есть
 * @param parentTitle название раздела над ним; {@code null} — верхний уровень источника
 * @param fromLine    первая строка раздела в загружаемом тексте, с 0 — его заголовок
 * @param toLine      строка после последней: «Отменить» убирает из текста строки от первой до неё
 */
public record DuplicateSection(Section section, String parentTitle, int fromLine, int toLine) {
}
