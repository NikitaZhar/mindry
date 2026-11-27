package com.mindry.library;

import java.util.List;

/**
 * Группа Библиотеки: технология и её источники, по названию.
 *
 * @param technology технология, как она записана у источников
 * @param sources    источники этой технологии
 */
public record TechnologyGroup(String technology, List<Source> sources) {
}
