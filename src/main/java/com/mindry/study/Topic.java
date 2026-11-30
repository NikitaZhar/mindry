package com.mindry.study;

/**
 * Сохранённая тема обучения.
 *
 * @param id    номер темы
 * @param title название, например «AZ-104» или «Java в Azure»
 * @param state состояние
 */
public record Topic(long id, String title, TopicState state) {
}
