package com.mindry.topic;

import java.util.List;

/**
 * Файл состава темы, как его готовит ассистент (JSON).
 *
 * @param topic  название темы — должно совпасть с темой, в которую файл загружается
 * @param blocks блоки каркаса по порядку
 */
public record TopicFile(String topic, List<Block> blocks) {

    /**
     * @param title название блока
     * @param items источники; пусто — пробел
     */
    public record Block(String title, List<Item> items) {
    }

    /**
     * Источник: либо {@code section} — номер главы или раздела библиотеки из выгрузки, либо {@code url} и
     * {@code title} — внешний, ещё не загруженный.
     *
     * @param section номер раздела библиотеки или {@code null}
     * @param title   название внешнего источника (у раздела библиотеки не нужно — берётся из библиотеки)
     * @param url     адрес внешнего источника или {@code null}
     * @param note    где искать и зачем
     */
    public record Item(Long section, String title, String url, String note) {
    }
}
