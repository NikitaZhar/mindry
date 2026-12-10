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
 * @param parser       разбор фрагмента: {@link #NEW_PARSER} — новый ({@code com.mindry.pdfparse}), иначе нынешний
 *                     (переход постепенный, §170–§171; нет строки в {@code application.yml} — нынешний)
 */
@ConfigurationProperties("mindry.pdf")
public record PdfProperties(int maxPages, int imageDpi, List<String> junkPatterns, String parser) {

    /** Значение {@code mindry.pdf.parser} для нового разбора. */
    public static final String NEW_PARSER = "new";

    /** @return фрагмент собирает новый разбор */
    public boolean newParser() {
        return NEW_PARSER.equals(parser);
    }
}
