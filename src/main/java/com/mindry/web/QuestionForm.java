package com.mindry.web;

import java.util.List;

import com.mindry.quiz.QuizFile;

/** Форма правки вопроса на странице «Вопросы» (§215). Раздел вопроса не правится — он из файла. */
public class QuestionForm {

    private String question;

    /** Варианты по порядку; несколько полей с одним именем Spring собирает в список. */
    private List<String> options = List.of();

    /** Номера верных вариантов, с 0. */
    private List<Integer> answer = List.of();

    private String explanation;

    /** @return содержимое вопроса из формы */
    public QuizFile.Item item(String section) {
        return new QuizFile.Item(section, question, options, answer, explanation);
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public List<String> getOptions() {
        return options;
    }

    public void setOptions(List<String> options) {
        this.options = options;
    }

    public List<Integer> getAnswer() {
        return answer;
    }

    public void setAnswer(List<Integer> answer) {
        this.answer = answer;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }
}
