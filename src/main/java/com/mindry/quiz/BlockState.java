package com.mindry.quiz;

import java.time.LocalDateTime;

/**
 * Вопросы блока теории сейчас — для плана обучения (§213): что предложить — учить, повторить или ждать срока.
 *
 * @param total    всего вопросов; 0 — вопросов нет
 * @param answered отвечены хотя бы раз
 * @param due      пора показать: новые и те, чей срок наступил
 * @param next     ближайший срок повторения; {@code null} — отвеченных нет
 */
public record BlockState(int total, int answered, int due, LocalDateTime next) {

    /** Вопросов у блока нет. */
    public static final BlockState EMPTY = new BlockState(0, 0, 0, null);

    /** @return вопросы есть, ни на один ещё не отвечали */
    public boolean toLearn() {
        return total > 0 && answered == 0;
    }

    /** @return отвечали, и есть что показать сейчас */
    public boolean toRepeat() {
        return answered > 0 && due > 0;
    }
}
