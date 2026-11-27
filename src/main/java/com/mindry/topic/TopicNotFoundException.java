package com.mindry.topic;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Темы с таким номером нет — ответ 404. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class TopicNotFoundException extends RuntimeException {

    public TopicNotFoundException(long id) {
        super("Темы " + id + " нет");
    }
}
