package com.mindry.study;

import java.time.LocalDate;

/**
 * Сохранённая тема обучения (технический проект §3б, п. 1).
 *
 * @param id       номер темы
 * @param title    название, например «AZ-104» или «Java в Azure»
 * @param goal     цель — свободный текст («сдать AZ-104»); {@code null} — не указана
 * @param deadline срок (например, дата экзамена); {@code null} — срока нет
 */
public record Topic(long id, String title, String goal, LocalDate deadline) {
}
