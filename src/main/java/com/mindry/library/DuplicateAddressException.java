package com.mindry.library;

/** Источник с таким адресом уже есть в библиотеке; сообщение показывается у поля «Адрес». */
public class DuplicateAddressException extends RuntimeException {

    public DuplicateAddressException() {
        super("Источник с таким адресом уже есть в библиотеке");
    }
}
