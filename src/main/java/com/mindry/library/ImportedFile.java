package com.mindry.library;

/**
 * Файл раздела, полученный при импорте, — рисунок unit.
 *
 * @param url         полный адрес рисунка на сайте — по нему рисунок находится в тексте unit
 * @param contentType тип содержимого, например {@code image/png}
 * @param data        содержимое файла
 */
public record ImportedFile(String url, String contentType, byte[] data) {
}
