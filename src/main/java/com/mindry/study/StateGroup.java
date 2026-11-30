package com.mindry.study;

import java.util.List;

/**
 * Темы одного состояния — группа на странице «Обучение».
 *
 * @param state  состояние
 * @param topics темы по алфавиту названия, без учёта регистра; не пусто
 */
public record StateGroup(TopicState state, List<Topic> topics) {
}
