package com.mindry.topic;

import java.util.List;

/**
 * Блок каркаса темы.
 *
 * @param title название, например «3. Spring MVC для REST»
 * @param items источники по порядку; пусто — пробел: в библиотеке нет источника по этому блоку
 */
public record TopicBlock(String title, List<TopicItem> items) {
}
