package com.mindry.quiz;

import java.util.List;

/**
 * Вопрос для окна вопросов главы (JSON для страницы). Верный ответ проверяется на странице сразу после ответа,
 * поэтому номера верных вариантов отдаются вместе с вопросом.
 *
 * @param id           номер вопроса — для записи ответа и комментария
 * @param sectionTitle раздел главы
 * @param sectionId    страница раздела или {@code null}, если раздела с таким названием в главе уже нет
 * @param question     текст
 * @param options      варианты
 * @param answer       номера верных вариантов
 * @param explanation  пояснение
 * @param comment      комментарий владельца или {@code null}
 */
public record QuizCard(long id, String sectionTitle, Long sectionId, String question, List<String> options,
                       List<Integer> answer, String explanation, String comment) {
}
