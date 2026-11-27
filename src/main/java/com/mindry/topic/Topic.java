package com.mindry.topic;

/**
 * Тема — подбиблиотека: каркас из блоков, в каждом блоке — источники.
 *
 * @param id    номер
 * @param title название, например «REST API на Spring Boot»
 */
public record Topic(long id, String title) {
}
