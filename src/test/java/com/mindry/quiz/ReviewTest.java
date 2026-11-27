package com.mindry.quiz;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** Повторение по коробкам. */
class ReviewTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 27);

    @Test
    void correctMovesUpWrongMovesOneDown() {
        assertThat(Review.nextBox(Review.NEW, true)).isEqualTo(2);
        assertThat(Review.nextBox(Review.NEW, false)).isEqualTo(1);
        assertThat(Review.nextBox(3, true)).isEqualTo(4);
        assertThat(Review.nextBox(3, false)).isEqualTo(2);
        assertThat(Review.nextBox(1, false)).isEqualTo(1);
        assertThat(Review.nextBox(6, true)).isEqualTo(6);
    }

    @Test
    void intervalGrowsWithBox() {
        assertThat(Review.nextReview(1, TODAY)).isEqualTo(TODAY.plusDays(1));
        assertThat(Review.nextReview(6, TODAY)).isEqualTo(TODAY.plusDays(60));
    }

    @Test
    void newAndOverdueQuestionsAreDue() {
        assertThat(Review.isDue(Review.NEW, null, TODAY)).isTrue();
        assertThat(Review.isDue(2, TODAY, TODAY)).isTrue();
        assertThat(Review.isDue(2, TODAY.plusDays(1), TODAY)).isFalse();
    }
}
