package com.mindry.pdf;

import com.mindry.pdfparse.Bookmark;
import com.mindry.pdfparse.Glyph;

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

    /** Самый длинный диапазон регрессии — 505 страниц (Mughal, 15% файла). */
    private static final int MAX_PAGES = 600;
    private static final int IMAGE_DPI = 120;

    @Test
    @EnabledIfSystemProperty(named = "pdf", matches = ".+")
    void convertsPagesToFile() throws Exception {
        PdfReader reader = new PdfReader(new PdfProperties(MAX_PAGES, IMAGE_DPI, List.of(), null));
        List<PdfPage> pages = reader.read(Files.readAllBytes(Path.of(System.getProperty("pdf"))),
                Integer.parseInt(System.getProperty("from", "1")), Integer.parseInt(System.getProperty("to", "0")));
        List<Pattern> junk = List.of("^\\s*©.*", ".*t\\.me/.*", ".*doi\\.org/.*", "Click here to view code image").stream()
                .map(Pattern::compile).toList();
        PdfMarkdown.Result result = PdfMarkdown.build(pages, junk);
        Path out = Path.of(System.getProperty("out", "target/check/sample.md"));
        Files.createDirectories(out.getParent());
        // С пометками «проверить» (§90) — как при загрузке фрагмента в приложении.
        Files.writeString(out, PdfDoubts.mark(result.markdown(), pages, Integer.parseInt(System.getProperty("from", "1")), junk));
        // Картинки всех страниц (рисунки, таблицы, повёрнутое) — для разбора: страница PDF, область, начало текста.
        StringBuilder areas = new StringBuilder();
        int first = Integer.parseInt(System.getProperty("from", "1"));
        for (int index = 0; index < pages.size(); index++) {
            for (Figure figure : pages.get(index).figures()) {
                String text = figure.text().length() > 80 ? figure.text().substring(0, 80) : figure.text();
                areas.append(first + index).append('\t').append(figure.area()).append('\t').append(text).append('\n');
            }
        }
        Files.writeString(Path.of(out.toString().replace(".md", ".figures.tsv")), areas);
        // Заголовки для разбора: основной шрифт, уровни по закладкам и каждая строка-кандидат в заголовки —
        // страница, размер, совпавшая закладка (глубина) или «-», текст.
        PdfMarkdown.Body body = PdfMarkdown.Body.of(pages);
        List<List<PdfMarkdown.Line>> lines = pages.stream().map(page -> PdfMarkdown.lines(page.glyphs(), body.size())).toList();
        BookmarkOutline outline = BookmarkOutline.of(lines, pages.stream().map(PdfPage::bookmarks).toList(), body);
        StringBuilder headings = new StringBuilder("body " + body + "\ndepthLevels " + outline.depthLevels()
                + "\nsizeLevels " + outline.sizes().levels() + "\nsmallest " + outline.sizes().smallest()
                + "\nextras " + outline.sizes().extras() + "\n");
        for (int index = 0; index < lines.size(); index++) {
            for (PdfMarkdown.Line line : lines.get(index)) {
                List<Glyph> visible = PdfMarkdown.visible(line);
                if (PdfMarkdown.isHeadingLine(visible, body) || PdfMarkdown.isBoldLine(visible, body)) {
                    Bookmark bookmark = outline.matched().get(line);
                    headings.append(first + index).append('\t').append(PdfMarkdown.headingSize(visible)).append('\t')
                            .append(PdfMarkdown.isHeadingLine(visible, body) ? "font" : "bold").append('\t')
                            .append(bookmark == null ? "-" : bookmark.depth() + " " + bookmark.title()).append('\t')
                            .append(PdfMarkdown.plain(line)).append('\n');
                }
            }
        }
        Files.writeString(Path.of(out.toString().replace(".md", ".headings.tsv")), headings);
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
