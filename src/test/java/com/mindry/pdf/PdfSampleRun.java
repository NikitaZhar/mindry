package com.mindry.pdf;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Проверочный прогон конвертера на настоящей книге: страницы PDF → Markdown в файл — чтобы сравнить работу Java-кода
 * с прототипом. Обычной сборкой не запускается (нет свойства {@code pdf}). Запуск:
 * {@code mvn test -Dtest=PdfSampleRun -Dpdf=<файл> -Dfrom=23 -Dto=39 -Ddump=25 -Dout=target/check/sample.md}.
 */
class PdfSampleRun {

    private static final int MAX_PAGES = 200;
    private static final int IMAGE_DPI = 120;

    @Test
    @EnabledIfSystemProperty(named = "pdf", matches = ".+")
    void convertsPagesToFile() throws Exception {
        PdfReader reader = new PdfReader(new PdfProperties(MAX_PAGES, IMAGE_DPI, List.of()));
        List<PdfPage> pages = reader.read(Files.readAllBytes(Path.of(System.getProperty("pdf"))),
                Integer.parseInt(System.getProperty("from", "1")), Integer.parseInt(System.getProperty("to", "0")));
        List<Pattern> junk = List.of("^©", "t\\.me/", "doi\\.org/", "^Click here to view code image$").stream()
                .map(Pattern::compile).toList();
        PdfMarkdown.Result result = PdfMarkdown.build(pages, "java", junk);
        Path out = Path.of(System.getProperty("out", "target/check/sample.md"));
        Files.createDirectories(out.getParent());
        Files.writeString(out, result.markdown());
        // Сырые буквы одной страницы диапазона (-Ddump=номер страницы в файле) — для разбора: текст, шрифт, размер, место.
        int dump = Integer.parseInt(System.getProperty("dump", System.getProperty("from", "1")))
                - Integer.parseInt(System.getProperty("from", "1"));
        StringBuilder glyphs = new StringBuilder();
        for (Glyph glyph : pages.get(dump).glyphs()) {
            glyphs.append(glyph.text()).append('\t').append(glyph.font()).append('\t').append(glyph.size()).append('\t')
                    .append(glyph.area()).append('\n');
        }
        Files.writeString(Path.of(out.toString().replace(".md", ".glyphs.tsv")), glyphs);
        // Картинки рисунков и таблиц страницы разбора — чтобы посмотреть вырезку: <out>-figure-N.png.
        List<Figure> figures = pages.get(dump).figures();
        for (int index = 0; index < figures.size(); index++) {
            Files.write(Path.of(out.toString().replace(".md", "-figure-" + (index + 1) + ".png")), figures.get(index).png());
        }
    }
}
