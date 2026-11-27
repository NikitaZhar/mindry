package com.mindry.library;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Раздела с таким номером нет (удалён при повторном импорте или номер в адресе неверный); браузер получает 404. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class SectionNotFoundException extends RuntimeException {

    public SectionNotFoundException(long id) {
        super("Раздел " + id + " не найден");
    }
}
