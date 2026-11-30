package com.mindry.study;

import java.util.List;

/**
 * План темы для страницы.
 *
 * @param leadingHtml очищенный HTML текста до первого заголовка, может быть пустым
 * @param items       узлы верхнего уровня по порядку
 */
public record Plan(String leadingHtml, List<PlanItem> items) {

    /** @return план не загружен или пуст */
    public boolean isEmpty() {
        return leadingHtml.isEmpty() && items.isEmpty();
    }
}
