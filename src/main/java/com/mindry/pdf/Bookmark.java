package com.mindry.pdf;

/**
 * Закладка PDF (outline — оглавление-закладки, которое делает издательство), ведущая на страницу.
 * По закладкам находятся уровни заголовков ({@link PdfMarkdown}): вложенность в них записана явно и от оформления
 * книги не зависит (решение владельца 30.11).
 *
 * @param title название, как в закладке («Chapter 2 Operators», «Skill 2.1: Configure access to storage»)
 * @param depth глубина: 1 — верхний уровень закладок, 2 — вложенная в него и т. д.
 */
public record Bookmark(String title, int depth) {
}
