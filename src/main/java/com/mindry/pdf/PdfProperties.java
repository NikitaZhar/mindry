package com.mindry.pdf;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки чтения PDF из {@code application.yml}, раздел {@code mindry.pdf}. Spring заполняет запись по именам
 * ({@code max-pages} → {@code maxPages}); список шаблонов задаётся в YAML списком — {@code @Value} списки не читает.
 *
 * @param maxPages     страниц за один фрагмент
 * @param imageDpi     разрешение вырезки рисунков и таблиц
 * @param junkPatterns регулярные выражения строк-мусора
 */
@ConfigurationProperties("mindry.pdf")
public record PdfProperties(int maxPages, int imageDpi, List<String> junkPatterns) {
}
