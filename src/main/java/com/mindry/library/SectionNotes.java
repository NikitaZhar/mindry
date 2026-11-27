package com.mindry.library;

import java.util.List;

/**
 * Описание раздела с сайта.
 *
 * @param summary       краткое описание или {@code null}
 * @param prerequisites требования раздела по пунктам; пусто, если их нет
 */
public record SectionNotes(String summary, List<String> prerequisites) {
}
