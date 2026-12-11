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
 * @param parser       разбор фрагмента: {@link #OLD_PARSER} — нынешний ({@code com.mindry.pdf}), иначе новый
 *                     ({@code com.mindry.pdfparse}); нет строки в {@code application.yml} — новый (по умолчанию с §186;
 *                     нынешний — запасной путь для книг, где новый хуже: таблицы без сетки, Boyarsky 829)
 */
@ConfigurationProperties("mindry.pdf")
public record PdfProperties(int maxPages, int imageDpi, List<String> junkPatterns, String parser) {

    /** Значение {@code mindry.pdf.parser} для нового разбора. */
    public static final String NEW_PARSER = "new";
    /** Значение {@code mindry.pdf.parser} для нынешнего разбора. */
    public static final String OLD_PARSER = "old";

    /** @return фрагмент собирает новый разбор: строки нет или она не {@link #OLD_PARSER} */
    public boolean newParser() {
        return !OLD_PARSER.equals(parser);
    }
}
