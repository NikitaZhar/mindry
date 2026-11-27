package com.mindry.library;

/**
 * Карточка источника — поля, которые пользователь вводит и меняет.
 *
 * @param title          название, не пустое
 * @param kind           вид источника
 * @param technology     технология, по которой источник попадает в группу Библиотеки
 * @param productVersion версия продукта («Java 21») или {@code null}
 * @param address        ссылка или имя файла, или {@code null}; в библиотеке не повторяется
 */
public record SourceCard(String title, SourceKind kind, String technology, String productVersion, String address) {
}
