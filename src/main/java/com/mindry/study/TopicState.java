package com.mindry.study;

/**
 * Состояние темы обучения. В базе хранится имя константы ({@code STUDYING}…), на страницах — {@link #getLabel()}.
 * Набор совпадает с ограничением {@code check} столбца {@code study_topic.state}; порядок констант — порядок групп
 * на странице «Обучение».
 */
public enum TopicState {
    STUDYING("Изучаю"),
    REVIEWING("Повторяю"),
    POSTPONED("Отложено"),
    DONE("Завершено");

    private final String label;

    TopicState(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
