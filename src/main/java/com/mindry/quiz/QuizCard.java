package com.mindry.quiz;

/**
 * Вопрос для окна вопросов блока (JSON для страницы). Верный ответ проверяется на странице сразу после ответа,
 * поэтому номера верных вариантов отдаются вместе с вопросом.
 *
 * @param id        номер вопроса — для записи ответа и комментария
 * @param sectionId страница раздела вопроса или {@code null}, если раздела с таким названием в блоке уже нет
 * @param item      содержимое вопроса: раздел ({@code section}), текст, варианты, номера верных, пояснение
 * @param comment   комментарий владельца или {@code null}
 */
public record QuizCard(long id, Long sectionId, QuizFile.Item item, String comment) {
}
