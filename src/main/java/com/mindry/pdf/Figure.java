package com.mindry.pdf;

/**
 * Рисунок или таблица, вырезанные со страницы картинкой.
 *
 * @param area место на странице
 * @param png  картинка PNG
 * @param text текст таблицы для поиска; у рисунка пустой
 */
public record Figure(Area area, byte[] png, String text) {
}
