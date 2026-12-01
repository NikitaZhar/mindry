package com.mindry.library;

/**
 * Событие: заголовки узлов источника могли измениться — узел изменён, удалён или в него загружен текст. По нему
 * вопросы, чьих заголовков в блоке больше нет, удаляются (технический проект §0б, п. 16).
 * <p>Событие Spring ({@code ApplicationEventPublisher}): библиотека сообщает, вопросы слушают — так пакет
 * {@code library} не зависит от {@code quiz}.
 *
 * @param sourceId источник
 */
public record SectionsChanged(long sourceId) {
}
