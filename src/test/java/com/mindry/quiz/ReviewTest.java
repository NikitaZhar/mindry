package com.mindry.quiz;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/** Повторение по коробкам. */
class ReviewTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 27, 18, 30);

    @Test
    void correctMovesUpWrongReturnsToFirst() {
        assertThat(Review.nextBox(Review.NEW, true)).isEqualTo(2);
        assertThat(Review.nextBox(Review.NEW, false)).isEqualTo(1);
        assertThat(Review.nextBox(1, true)).isEqualTo(2);
        assertThat(Review.nextBox(3, true)).isEqualTo(4);
        assertThat(Review.nextBox(5, false)).isEqualTo(1);
        assertThat(Review.nextBox(Review.TOP, true)).isEqualTo(Review.TOP);
    }

    @Test
    void mistakeReturnsIn12HoursFirstCorrectIn24() {
        assertThat(Review.nextReview(Review.nextBox(Review.NEW, false), NOW)).isEqualTo(NOW.plusHours(12));
        assertThat(Review.nextReview(Review.nextBox(Review.NEW, true), NOW)).isEqualTo(NOW.plusHours(24));
        assertThat(Review.nextReview(Review.TOP, NOW)).isEqualTo(NOW.plusDays(30));
    }

    @Test
    void newAndOverdueQuestionsAreDue() {
        assertThat(Review.isDue(Review.NEW, null, NOW)).isTrue();
        assertThat(Review.isDue(2, NOW, NOW)).isTrue();
        assertThat(Review.isDue(2, NOW.plusMinutes(1), NOW)).isFalse();
    }
}
