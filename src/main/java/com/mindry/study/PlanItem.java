package com.mindry.study;

import java.util.List;

/**
 * Узел плана для страницы темы.
 *
 * @param title    название
 * @param html     очищенный HTML текста под заголовком (материалы), может быть пустым
 * @param children вложенные узлы по порядку
 */
public record PlanItem(String title, String html, List<PlanItem> children) {
}
