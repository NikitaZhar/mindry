package com.mindry.library;

/** Раздел не импортирован; сообщение показывается пользователю у поля адреса. */
public class ImportException extends RuntimeException {

    public ImportException(String message) {
        super(message);
    }

    public ImportException(String message, Throwable cause) {
        super(message, cause);
    }
}
