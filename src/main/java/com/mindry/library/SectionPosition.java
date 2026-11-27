package com.mindry.library;

/**
 * Место раздела в оглавлении.
 *
 * @param sourceId источник
 * @param parentId родительский раздел или {@code null} для раздела верхнего уровня
 * @param ord      порядок среди разделов того же родителя, с 0
 */
public record SectionPosition(long sourceId, Long parentId, int ord) {
}
