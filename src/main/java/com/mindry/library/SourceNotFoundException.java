package com.mindry.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Источника с таким номером нет (удалён или номер в адресе страницы неверный); браузер получает 404. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class SourceNotFoundException extends RuntimeException {

    public SourceNotFoundException(long id) {
        super("Источник " + id + " не найден");
    }
}
