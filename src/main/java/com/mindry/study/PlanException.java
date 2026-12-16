package com.mindry.study;

/** Разделы в план не добавлены; сообщение — для пользователя. План не изменён. */
public class PlanException extends RuntimeException {

    public PlanException(String message) {
        super(message);
    }
}
