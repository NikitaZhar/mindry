package com.mindry.study;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Данные формы темы — одной и той же для «Создать» и «Изменить».
 * Класс с get/set, а не record, — как {@link com.mindry.library.SourceForm}: Spring заполняет его из полей формы,
 * Thymeleaf — поля формы из него.
 */
public class TopicForm {

    @NotBlank(message = "Введите название")
    @Size(max = 300, message = "Не длиннее 300 знаков")
    private String title;

    @NotNull(message = "Выберите состояние")
    private TopicState state;

    /** @return форма новой темы: состояние «Изучаю» */
    public static TopicForm empty() {
        TopicForm form = new TopicForm();
        form.state = TopicState.STUDYING;
        return form;
    }

    /** @return форма, заполненная данными сохранённой темы, — для «Изменить» */
    public static TopicForm of(Topic topic) {
        TopicForm form = new TopicForm();
        form.title = topic.title();
        form.state = topic.state();
        return form;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public TopicState getState() {
        return state;
    }

    public void setState(TopicState state) {
        this.state = state;
    }
}
