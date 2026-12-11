package com.mindry.library;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки разбора фрагмента PDF из {@code application.yml}, раздел {@code mindry.pdf}. Spring заполняет запись по
 * именам ({@code max-pages} → {@code maxPages}); список шаблонов задаётся в YAML списком — {@code @Value} списки не
 * читает. Перенесена из удалённого пакета прежнего разбора {@code com.mindry.pdf} (§188) без поля выбора разбора.
 *
 * @param maxPages     страниц за один фрагмент
 * @param imageDpi     разрешение картинок нераспознанного (таблицы, рисунки)
 * @param junkPatterns регулярные выражения строк-мусора
 */
@ConfigurationProperties("mindry.pdf")
public record PdfProperties(int maxPages, int imageDpi, List<String> junkPatterns) {
}
