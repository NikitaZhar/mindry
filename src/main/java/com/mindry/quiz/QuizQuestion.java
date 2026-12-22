package com.mindry.quiz;

import java.time.LocalDateTime;

/**
 * Вопрос блока с состоянием повторения.
 *
 * @param id         номер
 * @param blockId    узел с флажком «Вопросы», в чей блок входит вопрос
 * @param item       содержимое вопроса, как в файле: заголовок внутри блока, текст, варианты, верные номера с 0,
 *                   пояснение
 * @param comment    комментарий владельца или {@code null}
 * @param repetition состояние повторения
 */
public record QuizQuestion(long id, long blockId, QuizFile.Item item, String comment, Repetition repetition) {

    /**
     * Состояние повторения вопроса.
     *
     * @param box        коробка повторения ({@link Review})
     * @param nextReview время следующего показа или {@code null} у нового
     */
    public record Repetition(int box, LocalDateTime nextReview) {
    }
}
