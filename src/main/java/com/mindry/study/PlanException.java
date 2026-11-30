package com.mindry.study;

/** Файл плана не принят: причина — в сообщении, оно показывается пользователю. */
public class PlanException extends RuntimeException {

    public PlanException(String message) {
        super(message);
    }
}
