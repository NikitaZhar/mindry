package com.mindry.pdfparse;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

/**
 * Разбор книги PDF (правила разбора PDF §0, технический проект §5а): профиль по всем страницам файла
 * ({@link #profile}; импорт хранит его у источника, §183), затем текст страниц фрагмента в Markdown
 * ({@link ParagraphAssembler}): абзацы, заголовки, код, списки, выделение, сноски, таблицы и рисунки (§140–§187).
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
     * @param markdown текст фрагмента; картинки артефактов — ссылками {@code ![](figure:N)}
     * @param figures  картинки артефактов PNG по номерам: N-я — {@code figures.get(N - 1)}
     */
    public record Result(BookProfile profile, String markdown, List<byte[]> figures) {
    }

    /** Ссылка на картинку артефакта в тексте фрагмента до сохранения: {@code figure:N} (как у прежнего разбора). */
    public static final String FIGURE_LINK = "figure:";

    /**
     * Профиль и текст фрагмента за одно чтение файла — для прогона на книге ({@code BookParseRun}).
     *
     * @param pdf  содержимое файла
     * @param from первая страница фрагмента, с 1
     * @param to   последняя страница включительно
     * @param junk шаблоны строк-мусора
     * @param dpi  разрешение картинок артефактов ({@code mindry.pdf.image-dpi})
     * @return профиль книги, текст фрагмента и картинки его артефактов
     * @throws IOException              если файл не читается
     * @throws IllegalStateException    если профиль не строится (в файле нет текста)
     * @throws IllegalArgumentException если страниц с такими номерами в файле нет
     */
    public static Result parse(byte[] pdf, int from, int to, List<Pattern> junk, float dpi) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return fragment(document, profile(document), new Pages(from, to), junk, dpi);
        }
    }

    /**
     * Текст фрагмента по готовому профилю книги — сохранённому у источника (§183) или построенному {@link #profile}.
     *
     * @param pdf     содержимое файла
     * @param profile профиль этого файла
     * @param pages   страницы фрагмента: первая и последняя включительно, с 1
     * @param junk    шаблоны строк-мусора
     * @param dpi     разрешение картинок артефактов ({@code mindry.pdf.image-dpi})
     * @return тот же профиль, текст фрагмента и картинки его артефактов
     * @throws IOException              если файл не читается
     * @throws IllegalArgumentException если страниц с такими номерами в файле нет
     */
    public static Result parse(byte[] pdf, BookProfile profile, Pages pages, List<Pattern> junk, float dpi)
            throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return fragment(document, profile, pages, junk, dpi);
        }
    }

    /**
     * Страницы фрагмента.
     *
     * @param from     первая, с 1
     * @param to       последняя включительно
     * @param startTop на первой странице — только строки и артефакты ниже этой высоты от верха (закладка, §190); 0 —
     *                 страница целиком
     * @param endTop   на последней — только выше неё (место следующей закладки); {@link Float#MAX_VALUE} — целиком
     */
    public record Pages(int from, int to, float startTop, float endTop) {

        /** Страницы целиком — номерами из окна «Добавить». */
        public Pages(int from, int to) {
            this(from, to, 0, Float.MAX_VALUE);
        }
    }

    /**
     * @param pdf содержимое файла
     * @return профиль книги по всем страницам файла
     * @throws IOException           если файл не читается
     * @throws IllegalStateException если профиль не строится (в файле нет текста — скан)
     */
    public static BookProfile profile(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return profile(document);
        }
    }

    /** @return профиль книги по всем страницам документа */
    private static BookProfile profile(PDDocument document) throws IOException {
        Map<Integer, List<Bookmark>> bookmarks = Bookmarks.read(document);
        ProfileBuilder builder = new ProfileBuilder();
        for (int number = 1; number <= document.getNumberOfPages(); number++) {
            builder.add(page(document, number, bookmarks));
        }
        return builder.build();
    }

    /** @return текст страниц фрагмента по профилю и картинки их артефактов */
    private static Result fragment(PDDocument document, BookProfile profile, Pages fragment, List<Pattern> junk,
            float dpi) throws IOException {
        int count = document.getNumberOfPages();
        int from = fragment.from();
        int to = fragment.to();
        if (from < 1 || to > count || from > to) {
            throw new IllegalArgumentException("В файле страницы 1–" + count + "; указано " + from + "–" + to);
        }
        Map<Integer, List<Bookmark>> bookmarks = Bookmarks.read(document);
        List<PageText> pages = new ArrayList<>();
        PDFRenderer renderer = new PDFRenderer(document);
        List<byte[]> figures = new ArrayList<>();
        for (int number = from; number <= to; number++) {
            PageText page = page(document, number, bookmarks);
            if (number == from) {
                page = below(page, fragment.startTop());
            }
            if (number == to) {
                page = above(page, fragment.endTop());
            }
            pages.add(pictured(page, renderer, dpi, figures));
        }
        return new Result(profile, ParagraphAssembler.markdown(pages, profile, junk), List.copyOf(figures));
    }

    /**
     * Картинки артефактов страницы без распознанного текста (§175): страница рисуется один раз, область каждого — в
     * {@code figures}, артефакт получает её номер; распознанные (таблица с сеткой, §158) — без картинки. Доступен
     * пакету — для теста.
     *
     * @return страница с пронумерованными артефактами
     */
    static PageText pictured(PageText page, PDFRenderer renderer, float dpi, List<byte[]> figures)
            throws IOException {
        if (page.artifacts().stream().noneMatch(artifact -> artifact.markdown().isEmpty())) {
            return page;
        }
        BufferedImage rendered = renderer.renderImageWithDPI(page.number() - 1, dpi, ImageType.RGB);
        List<Artifact> numbered = new ArrayList<>();
        for (Artifact artifact : page.artifacts()) {
            if (artifact.markdown().isEmpty()) {
                figures.add(Crops.png(rendered, artifact.area(), dpi, artifact.picture().turns()));
                numbered.add(artifact.withFigure(figures.size()));
            } else {
                numbered.add(artifact);
            }
        }
        return new PageText(page.number(), page.height(), page.lines(), page.bookmarks(), List.copyOf(numbered));
    }

    /**
     * @param pdf содержимое файла
     * @return страниц в файле — импорт по нему понимает «до конца файла» и проверяет страницы фрагмента (§171)
     * @throws IOException если файл не читается
     */
    public static int pageCount(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return document.getNumberOfPages();
        }
    }

    /**
     * @return строки и закладки страницы, как она видна (с учётом {@code /Rotate}); нарисованный маркер пункта — знаком
     *         «•» в начале строки ({@link DrawnMarkers}, §149); буквы таблиц ({@link Tables}, §156) и надписи на
     *         рисунках ({@link Figures}, §157) и схемах ({@link Figures#drawn}, §178) — не в строках, а таблицы и
     *         рисунки — артефактами
     */
    private static PageText page(PDDocument document, int number, Map<Integer, List<Bookmark>> bookmarks)
            throws IOException {
        PDPage page = document.getPage(number - 1);
        PDRectangle box = page.getCropBox();
        int rotation = Math.floorMod(Math.round(page.getRotation() / (float) QUARTER) * QUARTER, FULL_TURN);
        boolean upright = rotation % (2 * QUARTER) == 0;
        float height = upright ? box.getHeight() : box.getWidth();
        float width = upright ? box.getWidth() : box.getHeight();
        PageGlyphs read = GlyphReader.read(document, number, rotation);
        List<Glyph> glyphs = read.upright();
        MarkReader.Drawing drawing = MarkReader.read(page, rotation);
        List<Artifact> tables = Tables.find(glyphs, drawing.shapes(), width, height);
        List<TextLine> text = TextLine.of(outside(glyphs, tables));
        List<Artifact> artifacts = new ArrayList<>(tables);
        artifacts.addAll(Figures.find(drawing.images(), text, tables, width, height));
        // Схемы, нарисованные линиями, с подписью «Figure N» (§178): после таблиц и картинок — не задевают их.
        artifacts.addAll(Figures.drawn(drawing.shapes(), text, List.copyOf(artifacts), width, height));
        // Повёрнутый текст (§179) — таблицей с картинкой, повёрнутой для чтения; задевает таблицу или рисунок — их часть.
        artifacts.addAll(Turned.artifacts(read.turned(), List.copyOf(artifacts)));
        artifacts.sort(Comparator.comparingDouble(artifact -> artifact.area().top()));
        List<TextLine> lines = TextLine.of(outside(glyphs, artifacts));
        return new PageText(number, height, DrawnMarkers.attach(lines, drawing.shapes()),
                bookmarks.getOrDefault(number, List.of()), List.copyOf(artifacts));
    }

    /** @return страница без строк и артефактов выше {@code top}: начало части — место её закладки (§190) */
    private static PageText below(PageText page, float top) {
        return new PageText(page.number(), page.height(),
                page.lines().stream().filter(line -> line.bottom() >= top).toList(), page.bookmarks(),
                page.artifacts().stream().filter(artifact -> artifact.area().bottom() >= top).toList());
    }

    /** @return страница без строк и артефактов ниже {@code top}: конец части — место следующей закладки (§190) */
    private static PageText above(PageText page, float top) {
        return new PageText(page.number(), page.height(),
                page.lines().stream().filter(line -> line.bottom() < top).toList(), page.bookmarks(),
                page.artifacts().stream().filter(artifact -> artifact.area().top() < top).toList());
    }

    /** @return буквы вне артефактов */
    private static List<Glyph> outside(List<Glyph> glyphs, List<Artifact> artifacts) {
        return glyphs.stream()
                .filter(glyph -> artifacts.stream().noneMatch(artifact -> Tables.inside(glyph, artifact.area()))).toList();
    }
}
