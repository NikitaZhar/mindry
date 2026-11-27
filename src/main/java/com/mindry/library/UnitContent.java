package com.mindry.library;

import java.util.List;

/**
 * Текст unit после импорта.
 *
 * @param html   очищенный HTML; рисунки в нём — полными адресами сайта
 * @param images скачанные рисунки; рисунок, который не скачался, в списке отсутствует и остаётся ссылкой на сайт
 */
public record UnitContent(String html, List<ImportedFile> images) {
}
