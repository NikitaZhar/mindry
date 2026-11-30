package com.mindry.study;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Темы с таким номером нет (удалена или номер в адресе страницы неверный); браузер получает 404. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class TopicNotFoundException extends RuntimeException {

    public TopicNotFoundException(long id) {
        super("Тема " + id + " не найдена");
    }
}
