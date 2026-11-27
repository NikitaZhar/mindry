package com.mindry.topic;

/**
 * Источник в блоке темы: глава или раздел библиотеки — или внешняя ссылка, ещё не загруженная.
 *
 * @param title     название: у пункта библиотеки — «источник → раздел»
 * @param note      где искать и зачем, например «глава 3: версионирование, обработка ошибок»; может быть {@code null}
 * @param sectionId раздел библиотеки или {@code null}
 * @param url       внешняя ссылка или {@code null}
 */
public record TopicItem(String title, String note, Long sectionId, String url) {

    /** @return пункт — раздел библиотеки */
    public boolean inLibrary() {
        return sectionId != null;
    }
}
