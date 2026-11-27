package com.mindry.library;

/**
 * Сохранённый рисунок для отдачи браузеру.
 *
 * @param contentType тип содержимого
 * @param data        содержимое файла
 */
public record Asset(String contentType, byte[] data) {
}
