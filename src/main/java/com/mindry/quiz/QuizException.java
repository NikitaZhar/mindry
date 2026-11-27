package com.mindry.quiz;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Файл вопросов не принят (не читается, не та глава, нарушены правила) или раздел — не глава. */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class QuizException extends RuntimeException {

    private final List<String> problems;

    public QuizException(List<String> problems) {
        super(String.join(" ", problems));
        this.problems = List.copyOf(problems);
    }

    /** @return нарушения по порядку */
    public List<String> problems() {
        return problems;
    }
}
