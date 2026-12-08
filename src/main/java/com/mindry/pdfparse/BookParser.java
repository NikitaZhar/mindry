package com.mindry.pdfparse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;

/**
 * Новый разбор книги PDF (правила разбора PDF §0, технический проект §5а): профиль по всем страницам файла, затем
 * шесть обязательных объектов на страницах фрагмента. Сделано: абзацы и заголовки ({@link ParagraphAssembler}).
 * Закладки PDF ({@link Bookmarks}) — опора заголовков.
 */
public final class BookParser {

    private static final int QUARTER = 90;
    private static final int FULL_TURN = 360;

    private BookParser() {
    }

    /**
     * Результат разбора.
     *
     * @param profile  профиль книги
     * @param markdown текст фрагмента
     */
    public record Result(BookProfile profile, String markdown) {
    }

    /**
     * @param pdf  содержимое файла
     * @param from первая страница фрагмента, с 1
     * @param to   последняя страница включительно
     * @param junk шаблоны строк-мусора
     * @return профиль книги и текст фрагмента
     * @throws IOException              если файл не читается
     * @throws IllegalArgumentException если страниц с такими номерами в файле нет
     */
    public static Result parse(byte[] pdf, int from, int to, List<Pattern> junk) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            int count = document.getNumberOfPages();
            if (from < 1 || to > count || from > to) {
                throw new IllegalArgumentException("В файле страницы 1–" + count + "; указано " + from + "–" + to);
            }
            Map<Integer, List<Bookmark>> bookmarks = Bookmarks.read(document);
            ProfileBuilder builder = new ProfileBuilder();
            for (int number = 1; number <= count; number++) {
                builder.add(page(document, number, bookmarks));
            }
            BookProfile profile = builder.build();
            List<PageText> pages = new ArrayList<>();
            for (int number = from; number <= to; number++) {
                pages.add(page(document, number, bookmarks));
            }
            return new Result(profile, ParagraphAssembler.markdown(pages, profile, junk));
        }
    }

    /**
     * @return строки и закладки страницы, как она видна (с учётом {@code /Rotate}); нарисованный маркер пункта — знаком
     *         «•» в начале строки ({@link DrawnMarkers}, §149); буквы таблиц ({@link Tables}, §156) — не в строках, а
     *         таблицы — артефактами
     */
    private static PageText page(PDDocument document, int number, Map<Integer, List<Bookmark>> bookmarks)
            throws IOException {
        PDPage page = document.getPage(number - 1);
        PDRectangle box = page.getCropBox();
        int rotation = Math.floorMod(Math.round(page.getRotation() / (float) QUARTER) * QUARTER, FULL_TURN);
        boolean upright = rotation % (2 * QUARTER) == 0;
        float height = upright ? box.getHeight() : box.getWidth();
        float width = upright ? box.getWidth() : box.getHeight();
        List<Glyph> glyphs = GlyphReader.read(document, number, rotation, true).upright();
        List<Area> shapes = MarkReader.read(page, rotation);
        List<Artifact> tables = Tables.find(glyphs, shapes, width, height);
        List<TextLine> lines = TextLine.of(glyphs.stream()
                .filter(glyph -> tables.stream().noneMatch(table -> Tables.inside(glyph, table.area()))).toList());
        return new PageText(number, height, DrawnMarkers.attach(lines, shapes), bookmarks.getOrDefault(number, List.of()),
                tables);
    }
}
