package com.mindry.quiz;

import java.time.LocalDate;

/**
 * Повторение по коробкам (система Лейтнера): чем выше коробка, тем длиннее интервал до следующего показа.
 * Верный ответ поднимает вопрос на коробку выше, неверный — опускает на одну (интервал короче, но не с нуля).
 * Без базы — проверяется тестом.
 */
public final class Review {

    /** Новый вопрос — ещё не отвечен; показывается сразу. */
    public static final int NEW = 0;
    /** Интервал коробки 1, 2, … 6, дней. */
    static final int[] INTERVAL_DAYS = {1, 3, 7, 14, 30, 60};
    static final int TOP = INTERVAL_DAYS.length;

    private Review() {
    }

    /**
     * @return коробка после ответа: верный — на одну выше (новый, отвеченный сразу верно, — во вторую), неверный —
     *         на одну ниже, не ниже первой
     */
    public static int nextBox(int box, boolean correct) {
        if (correct) {
            return box == NEW ? 2 : Math.min(box + 1, TOP);
        }
        return Math.max(box - 1, 1);
    }

    /** @return дата следующего показа вопроса в этой коробке */
    public static LocalDate nextReview(int box, LocalDate today) {
        return today.plusDays(INTERVAL_DAYS[box - 1]);
    }

    /** @return вопрос пора показать: новый или дата показа наступила */
    public static boolean isDue(int box, LocalDate nextReview, LocalDate today) {
        return box == NEW || nextReview == null || !nextReview.isAfter(today);
    }
}
