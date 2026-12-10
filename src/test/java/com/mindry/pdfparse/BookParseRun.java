package com.mindry.pdfparse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Прогон нового разбора на настоящей книге (не проверка): профиль по всему файлу и текст страниц {@code from}–{@code to}
 * в файл — для меры {@code scripts/epub-compare.py}. Обычной сборкой не запускается (нет свойства {@code pdf}). Запуск:
 * {@code mvn test -Dtest=BookParseRun -Dpdf=<файл> -Dfrom=237 -Dto=2452 -Dout=<файл .md>}; рядом — {@code .profile.txt}.
 */
class BookParseRun {

    /** Шаблоны мусора — как {@code mindry.pdf.junk-patterns} и прогон нынешнего разбора ({@code PdfSampleRun}). */
    private static final List<Pattern> JUNK = List.of("^\\s*©.*", ".*t\\.me/.*", ".*doi\\.org/.*",
            "Click here to view code image").stream().map(Pattern::compile).toList();

    /** Разрешение картинок артефактов — как {@code mindry.pdf.image-dpi}; в файл прогона картинки не пишутся. */
    private static final float IMAGE_DPI = 120;

    @Test
    @EnabledIfSystemProperty(named = "pdf", matches = ".+")
    void parsesBookToFile() throws Exception {
        BookParser.Result result = BookParser.parse(Files.readAllBytes(Path.of(System.getProperty("pdf"))),
                Integer.parseInt(System.getProperty("from")), Integer.parseInt(System.getProperty("to")), JUNK, IMAGE_DPI);
        Path out = Path.of(System.getProperty("out"));
        Files.createDirectories(out.toAbsolutePath().getParent());
        Files.writeString(out, result.markdown());
        Files.writeString(Path.of(out.toString().replace(".md", ".profile.txt")), result.profile() + "\n");
    }
}
