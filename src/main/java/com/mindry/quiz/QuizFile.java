package com.mindry.quiz;

import java.util.List;

/**
 * Файл вопросов главы, как его готовит ассистент (JSON). Состояния повторения в файле нет — оно в базе.
 *
 * @param chapter   название главы — должно совпасть с главой, в которую файл загружается
 * @param questions вопросы по порядку
 */
public record QuizFile(String chapter, List<Item> questions) {

    /**
     * @param section     название раздела или подраздела главы, к которому относится вопрос
     * @param question    текст вопроса; у вопроса с несколькими ответами — с пометкой «(Choose Two)» в конце
     * @param options     варианты ответа
     * @param answer      номера верных вариантов, с 0
     * @param explanation пояснение — показывается после ответа
     */
    public record Item(String section, String question, List<String> options, List<Integer> answer,
                       String explanation) {
    }
}
