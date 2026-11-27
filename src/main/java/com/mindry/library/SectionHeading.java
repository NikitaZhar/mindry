package com.mindry.library;

/**
 * Что за раздел: вид, название и адрес на сайте.
 *
 * @param kind    вид раздела
 * @param title   название, как на сайте
 * @param address адрес раздела на сайте; в одном источнике не повторяется
 */
public record SectionHeading(SectionKind kind, String title, String address) {
}
