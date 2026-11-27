package com.mindry.quiz;

import java.time.LocalDate;
import java.util.List;

/**
 * Вопрос главы с состоянием повторения.
 *
 * @param id           номер
 * @param chapterId    глава
 * @param sectionTitle название раздела главы, к которому относится вопрос
 * @param question     текст
 * @param options      варианты
 * @param answer       номера верных вариантов, с 0
 * @param explanation  пояснение
 * @param comment      комментарий владельца или {@code null}
 * @param box          коробка повторения ({@link Review})
 * @param nextReview   дата следующего показа или {@code null} у нового
 */
public record QuizQuestion(long id, long chapterId, String sectionTitle, String question, List<String> options,
                           List<Integer> answer, String explanation, String comment, int box, LocalDate nextReview) {
}
