package com.mindry.quiz;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Повторение по коробкам (система Лейтнера): чем выше коробка, тем длиннее время до следующего показа.
 * Верный ответ поднимает вопрос на коробку выше, неверный — возвращает в первую (решение владельца 22.12.2026, §246).
 * Без базы — проверяется тестом.
 */
public final class Review {

    /** Новый вопрос — ещё не отвечен; показывается сразу. */
    public static final int NEW = 0;
    /**
     * Время до показа из коробки 1, 2, … 6. Решение владельца — первые два: после ошибки 12 часов, после верного ответа
     * 24 часа; остальные предварительные, владелец проверит их позже.
     */
    static final List<Duration> INTERVALS = List.of(Duration.ofHours(12), Duration.ofHours(24), Duration.ofDays(3),
            Duration.ofDays(7), Duration.ofDays(14), Duration.ofDays(30));
    static final int TOP = INTERVALS.size();
    private static final int AFTER_MISTAKE = 1;
    private static final int FIRST_CORRECT = 2;

    private Review() {
    }

    /**
     * @return коробка после ответа: верный — на одну выше (новый, отвеченный сразу верно, — во вторую), неверный —
     *         первая, из какой бы коробки вопрос ни был
     */
    public static int nextBox(int box, boolean correct) {
        if (!correct) {
            return AFTER_MISTAKE;
        }
        return box == NEW ? FIRST_CORRECT : Math.min(box + 1, TOP);
    }

    /** @return время следующего показа вопроса, который после ответа в момент {@code now} попал в эту коробку */
    public static LocalDateTime nextReview(int box, LocalDateTime now) {
        return now.plus(INTERVALS.get(box - 1));
    }

    /** @return вопрос пора показать: новый или время показа наступило */
    public static boolean isDue(int box, LocalDateTime nextReview, LocalDateTime now) {
        return box == NEW || nextReview == null || !nextReview.isAfter(now);
    }
}
