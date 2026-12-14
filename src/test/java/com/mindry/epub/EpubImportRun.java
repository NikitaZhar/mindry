package com.mindry.epub;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import com.mindry.text.HtmlMarkdown;

/**
 * Прогон импорта EPUB на настоящей книге (не проверка, §194): каждый пункт оглавления верхнего уровня — тем же путём,
 * что {@code FragmentService.convertEpub} ({@link EpubBook#fragment} → {@link HtmlMarkdown#convert}), — подряд в один
 * файл Markdown, для меры {@code scripts/epub-compare.py}. Картинки в файл не пишутся: в тексте остаются ссылки
 * {@code figure:N}. Пункт, который импорт отклоняет (нет места в книге, нет текста), — строкой {@code <!-- пропущен -->}
 * с сообщением. Обычной сборкой не запускается (нет свойства {@code epub}). Запуск:
 * {@code mvn test -Dtest=EpubImportRun -Depub=<файл .epub> -Dout=<файл .md>}.
 */
class EpubImportRun {

    @Test
    @EnabledIfSystemProperty(named = "epub", matches = ".+")
    void importsBookToFile() throws Exception {
        EpubBook book = EpubBook.read(Files.readAllBytes(Path.of(System.getProperty("epub"))));
        StringBuilder markdown = new StringBuilder();
        List<EpubBook.Entry> entries = book.contents();
        for (int index = 0; index < entries.size(); index++) {
            try {
                markdown.append(HtmlMarkdown.convert(book.fragment(List.of(index)).html())).append("\n\n");
            } catch (IllegalArgumentException rejected) {
                markdown.append("<!-- пропущен: ").append(entries.get(index).title()).append(" — ")
                        .append(rejected.getMessage()).append(" -->\n\n");
            }
        }
        Path out = Path.of(System.getProperty("out"));
        Files.createDirectories(out.toAbsolutePath().getParent());
        Files.writeString(out, markdown);
    }
}
