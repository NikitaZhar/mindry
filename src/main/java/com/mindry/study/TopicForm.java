package com.mindry.study;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.format.annotation.DateTimeFormat;

/**
 * Данные формы темы — одной и той же для «Создать» и «Изменить».
 * Класс с get/set, а не record, — как {@link com.mindry.library.SourceForm}: Spring заполняет его из полей формы,
 * Thymeleaf — поля формы из него.
 */
public class TopicForm {

    @NotBlank(message = "Введите название")
    @Size(max = 300, message = "Не длиннее 300 знаков")
    private String title;

    @Size(max = 1000, message = "Не длиннее 1000 знаков")
    private String goal;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate deadline;

    /** @return форма новой темы: без цели и срока */
    public static TopicForm empty() {
        return new TopicForm();
    }

    /** @return форма, заполненная данными сохранённой темы, — для «Изменить» */
    public static TopicForm of(Topic topic) {
        TopicForm form = new TopicForm();
        form.title = topic.title();
        form.goal = topic.goal();
        form.deadline = topic.deadline();
        return form;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getGoal() {
        return goal;
    }

    public void setGoal(String goal) {
        this.goal = goal;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDate deadline) {
        this.deadline = deadline;
    }
}
