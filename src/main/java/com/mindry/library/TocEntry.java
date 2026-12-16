package com.mindry.library;

import java.util.List;

/**
 * Пункт оглавления книги в окне «Добавить» (§190): пользователь выбирает один (PDF) или отмечает
 * несколько (EPUB, §206) — каждый импортируется со всем под ним.
 *
 * @param title    название, как в книге
 * @param key      номера пункта на каждом уровне, с 0, через точку ({@code 3.1}); уходит с формой ({@code tocItem})
 * @param children вложенные пункты
 * @param part     часть EPUB — группа глав (§232): сама не импортируется, отметка — на всех её главах
 */
public record TocEntry(String title, String key, List<TocEntry> children, boolean part) {
}
