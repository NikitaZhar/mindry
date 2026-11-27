package com.mindry.topic;

import java.util.List;

/** Тема не создана или файл состава не принят: список причин. */
public class TopicException extends RuntimeException {

    private final List<String> problems;

    public TopicException(List<String> problems) {
        super(String.join(" ", problems));
        this.problems = List.copyOf(problems);
    }

    /** @return причины по порядку */
    public List<String> problems() {
        return problems;
    }
}
