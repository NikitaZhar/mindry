package com.mindry.pdf;

/** Файл не прочитан как PDF или страницы указаны неверно; сообщение — для пользователя. */
public class PdfException extends RuntimeException {

    public PdfException(String message) {
        super(message);
    }

    public PdfException(String message, Throwable cause) {
        super(message, cause);
    }
}
