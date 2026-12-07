package com.mindry.pdf;

import java.awt.Graphics2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.pdfbox.util.Matrix;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Чтение страниц PDF библиотекой Apache PDFBox: шрифт и место каждой буквы, места рисунков, прямоугольники и
 * горизонтальные линейки — по ним находятся таблицы ({@link Tables}); рисунки и таблицы вырезаются со страницы
 * картинками PNG. Сборка текста — {@link PdfMarkdown}.
 */
@Component
public class PdfReader {

    private static final Logger log = LoggerFactory.getLogger(PdfReader.class);
    /** Четверть оборота и полный оборот, градусы: поворот страницы ({@code /Rotate}) и направление букв. */
    private static final int QUARTER = 90;
    private static final int FULL_TURN = 360;
    /** Глубже закладки не читаются: в книгах до 5, больше — испорченное (закольцованное) дерево. */
    private static final int MAX_BOOKMARK_DEPTH = 16;
    /** Название закладки главы: «Chapter 2 Operators», «Chapter 1: Building Blocks», «1. Pattern Matching …». */
    private static final Pattern CHAPTER_TITLE = Pattern.compile("^(?i:chapter\\s*)?\\d+\\s*[.:]?\\s");
    /** Глубина глав — та, где закладок-глав ({@link #CHAPTER_TITLE}) не меньше стольких. */
    private static final int MIN_CHAPTERS = 2;
    /** Линейка рамки из двойных линеек ({@link #frames}) — шире этой доли страницы. */
    private static final float FRAME_WIDTH_SHARE = 0.6f;
    /** Две линейки двойной линейки — не дальше этого (пункты) друг от друга по высоте… */
    private static final float DOUBLE_RULE_GAP = 1.5f;
    /** …и с краями не дальше этого (пункты). */
    private static final float FRAME_EDGE = 2;
    /** Подпись рисунка; пробел после «FIGURE» бывает неразрывным, как у {@link #TABLE_CAPTION}. */
    private static final Pattern FIGURE_CAPTION = Pattern.compile("^(FIGURE|Figure)[\\s\\u00A0]*\\d");
    /** Нарисованное, низ которого не дальше этого (пункты) над подписью рисунка, — начало схемы. */
    private static final float DIAGRAM_SEED = 40;
    /** Части схемы и подписи её стрелок — не дальше этого (пункты) друг от друга. */
    private static final float DIAGRAM_GAP = 12;
    /** Букв основного шрифта в схеме не больше этого: подписи стрелок мельче основного. */
    private static final int DIAGRAM_MAX_TEXT = 20;
    /** Путь почти во всю высоту или ширину страницы — фон, а не часть схемы. */
    private static final float BACKGROUND_SHARE = 0.9f;
    /** Подпись таблицы — не дальше этого (пункты) над её рамкой. */
    private static final float CAPTION_GAP = 40;
    /** Рисунок меньше этого (пункты) — значок или маркер списка, не рисунок. */
    private static final float MIN_FIGURE = 40;
    /** Строка для сомнений разбора ({@link #doubts}) — не короче стольких букв, и с каждой стороны края картинки — не меньше {@link #CUT_LETTERS}. */
    private static final int DOUBT_LETTERS = 20;
    private static final int CUT_LETTERS = 3;
    /** Длинная строка основного текста внутри картинки — не короче стольких букв… */
    private static final int PICTURED_LINE_LETTERS = 40;
    /** …и таких строк в картинке без подписи не меньше стольких — текст ушёл в картинку. */
    private static final int PICTURED_LINES = 4;
    /** Длинная строка — не короче этой доли ширины страницы: по таким строкам ищется основной шрифт ({@link #mainStyle}). */
    private static final float LONG_LINE_SHARE = 0.5f;
    /** Строка кода по фону — мельче основного шрифта страницы не меньше чем в такую долю. */
    private static final float CODE_SIZE_SHARE = 0.85f;
    /** Строка рядом с полосой может задевать её край на столько пунктов по высоте (соседний абзац сразу за полосой). */
    private static final float STRIPE_TOUCH = 2;
    /** Строка текста сплошная: просвет между соседними буквами не больше стольких её размеров (надписи схемы — с разрывами). */
    private static final float TEXT_GAP_SHARE = 1;
    /** Строка крупнее основного шрифта страницы во столько раз — заголовок, надёжный текст, не надпись схемы. */
    private static final float HEADING_SHARE = 1.3f;
    /** Рамка не выше стольких строк вокруг длинной строки — рамка надписи схемы, а не текст в рамке. */
    private static final float LABEL_BOX_LINES = 3;
    /** Заголовок — не меньше стольких букв (строка крупных точек в схеме — не заголовок). */
    private static final int MIN_HEADING_LETTERS = 2;
    /** Путь, закрытый строками текста хотя бы на эту долю площади, — подложка под текстом, не рисунок. */
    private static final float BACKING_SHARE = 0.5f;
    /** Следующая строка подписи рисунка — не дальше стольких размеров её шрифта от предыдущей. */
    private static final float CAPTION_LINE_SHARE = 1.6f;
    /** Поле вокруг вырезки, пункты. */
    private static final float CROP_MARGIN = 3;
    private static final float POINTS_PER_INCH = 72;
    /** Приставка подмножества шрифта в PDF: {@code ABCDEF+SourceCodePro-Regular}. */
    private static final String SUBSET_PREFIX = "^[A-Z]{6}\\+";
    /** Подпись таблицы; пробел после «TABLE» бывает неразрывным (Boyarsky 829, «TABLE 1.7»), а {@code \\s} его не берёт. */
    private static final Pattern TABLE_CAPTION = Pattern.compile("^(TABLE|Table)[\\s\\u00A0]*\\d");
    /** Прямоугольник ниже этого (пункты) — линейка, а не ячейка. */
    private static final float RULE_HEIGHT = 2;
    /**
     * Прямоугольник обрезки шире и выше этой доли страницы — разметка страницы (колонка текста, вся страница), а не
     * область рисунка: у Boyarsky 830 обрезки по колонке 0,76 × 0,82 страницы; области схем Boyarsky 829 и Pluta — не
     * выше 0,26 высоты страницы.
     */
    private static final float LAYOUT_CLIP_SHARE = 0.5f;

    private final int maxPages;
    private final int imageDpi;

    public PdfReader(PdfProperties properties) {
        this.maxPages = properties.maxPages();
        this.imageDpi = properties.imageDpi();
    }

    /**
     * @param pdf  содержимое файла
     * @param from первая страница, с 1
     * @param to   последняя страница включительно; {@code 0} — до конца файла
     * @return страницы по порядку
     * @throws PdfException если файл не читается как PDF или страницы вне файла или их больше предела
     */
    public List<PdfPage> read(byte[] pdf, int from, int to) {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            int last = to == 0 ? document.getNumberOfPages() : to;
            if (from < 1 || last > document.getNumberOfPages() || from > last) {
                throw new PdfException("В файле страницы 1–" + document.getNumberOfPages() + "; указано " + from + "–" + last);
            }
            if (last - from + 1 > maxPages) {
                throw new PdfException("За раз — не больше " + maxPages + " страниц; указано " + (last - from + 1));
            }
            PDFRenderer renderer = new PDFRenderer(document);
            Map<Integer, List<Bookmark>> bookmarks = bookmarks(document);
            // Два прохода (§118): сначала буквы и нарисованное всех страниц — по ним основной шрифт фрагмента для поиска
            // рисунков от подписи; затем рисунки, картинки и текст каждой страницы.
            List<PageInput> inputs = new ArrayList<>();
            Map<String, Integer> styles = new HashMap<>();
            for (int number = from; number <= last; number++) {
                PageInput input = input(document, number);
                inputs.add(input);
                styleCounts(input.glyphs(), input.width()).forEach((style, count) -> styles.merge(style, count, Integer::sum));
            }
            BodyStyle fragmentBody = BodyStyle.of(topStyle(styles));
            List<PdfPage> pages = new ArrayList<>();
            // Таблица под подписью, не закрытая на странице, продолжается на следующей (§130).
            Area open = null;
            for (PageInput input : inputs) {
                PdfPage read = page(input, renderer, fragmentBody, open);
                open = openTable(input);
                pages.add(new PdfPage(read.glyphs(), read.figures(), read.height(), bookmarks.getOrDefault(input.number(), List.of()),
                        read.marks()));
            }
            log.info("pdf read pages={}-{}", from, last);
            return pages;
        } catch (IOException unreadable) {
            throw new PdfException("Файл не читается как PDF: " + unreadable.getMessage(), unreadable);
        }
    }

    /**
     * Закладки PDF (оглавление-закладки издательства) по страницам, на которые они ведут; глубина — от 1. Номера
     * страниц собираются один раз (страница → номер), а не поиском по списку страниц для каждой закладки. Испорченное
     * дерево закладок не мешает читать страницы: ошибка обхода — фрагмент без закладок (уровни по размеру шрифта).
     *
     * @return номер страницы (с 1) → закладки на ней по порядку дерева
     */
    private static Map<Integer, List<Bookmark>> bookmarks(PDDocument document) {
        Map<Integer, List<Bookmark>> pages = new HashMap<>();
        PDDocumentOutline outline = document.getDocumentCatalog().getDocumentOutline();
        if (outline == null) {
            return pages;
        }
        Map<COSDictionary, Integer> numbers = new IdentityHashMap<>();
        for (PDPage page : document.getPages()) {
            numbers.put(page.getCOSObject(), numbers.size() + 1);
        }
        try {
            collectBookmarks(new BookmarkWalk(document, numbers, Collections.newSetFromMap(new IdentityHashMap<>()), pages),
                    outline, 1);
        } catch (RuntimeException broken) {
            log.warn("pdf outline skipped: {}", broken.toString());
            pages.clear();
        }
        return fromChapters(pages);
    }

    /**
     * Глубина закладок — от глав (решение владельца 01.12: первый уровень — глава): глава — 1, раздел — 2 и т. д., что
     * выше глав (часть книги, Mughal «Part I») — тоже 1. Глубина глав — самая верхняя, где хотя бы {@link #MIN_CHAPTERS}
     * закладок названы как глава; таких нет — глубины как в PDF. Глава на другой глубине (Lauret: глава 1 — вне частей)
     * — тоже 1, её разделы — от неё. Так уровни заголовков одной книги одинаковы при любом
     * диапазоне страниц: фрагмент из середины главы начинается с {@code ##}, а не с {@code #}.
     *
     * @param pages номер страницы → закладки с глубиной от верхнего уровня PDF
     * @return то же с глубиной от глав
     */
    static Map<Integer, List<Bookmark>> fromChapters(Map<Integer, List<Bookmark>> pages) {
        Map<Integer, Integer> chapters = new HashMap<>();
        pages.values().forEach(marks -> marks.stream().filter(mark -> CHAPTER_TITLE.matcher(mark.title()).find())
                .forEach(mark -> chapters.merge(mark.depth(), 1, Integer::sum)));
        int chapter = chapters.entrySet().stream().filter(entry -> entry.getValue() >= MIN_CHAPTERS)
                .mapToInt(Map.Entry::getKey).min().orElse(1);
        // Глубина — от ближайшей главы выше: глава бывает выше общей глубины глав (Lauret: глава 1 — на верхнем уровне,
        // остальные — внутри «Part»). Закладка не глубже текущей главы и сама не глава (часть, приложение) — снова от
        // общей глубины глав. Закладка с номером глубже глав — раздел (Mughal: «1 Pattern Matching…» внутри главы).
        Map<Integer, List<Bookmark>> shifted = new HashMap<>();
        int current = chapter;
        for (Integer page : pages.keySet().stream().sorted().toList()) {
            List<Bookmark> marks = new ArrayList<>();
            for (Bookmark mark : pages.get(page)) {
                if (CHAPTER_TITLE.matcher(mark.title()).find() && mark.depth() <= chapter) {
                    current = mark.depth();
                } else if (mark.depth() <= current) {
                    current = chapter;
                }
                marks.add(new Bookmark(mark.title(), Math.max(1, mark.depth() - current + 1)));
            }
            shifted.put(page, marks);
        }
        return shifted;
    }

    /**
     * Обход дерева закладок. Закладка без страницы (ведёт на действие, а не на место, на удалённую страницу или
     * испорчена — ошибка при поиске её страницы) пропускается одна. Закладка, уже пройденная (закольцованное дерево), и всё глубже
     * {@link #MAX_BOOKMARK_DEPTH} не обходятся.
     */
    private static void collectBookmarks(BookmarkWalk walk, PDOutlineNode node, int depth) {
        if (depth > MAX_BOOKMARK_DEPTH) {
            return;
        }
        for (PDOutlineItem item : node.children()) {
            if (!walk.seen().add(item.getCOSObject())) {
                return;
            }
            Integer number;
            try {
                PDPage target = item.findDestinationPage(walk.document());
                number = target == null ? null : walk.numbers().get(target.getCOSObject());
            } catch (IOException | RuntimeException broken) {
                number = null;
            }
            if (number != null && item.getTitle() != null) {
                walk.pages().computeIfAbsent(number, page -> new ArrayList<>()).add(new Bookmark(item.getTitle().strip(), depth));
            }
            collectBookmarks(walk, item, depth + 1);
        }
    }

    /**
     * Обход дерева закладок ({@link #collectBookmarks}).
     *
     * @param document документ
     * @param numbers  страница PDF → её номер с 1
     * @param seen     уже пройденные закладки (по тождеству)
     * @param pages    результат: номер страницы → её закладки
     */
    private record BookmarkWalk(PDDocument document, Map<COSDictionary, Integer> numbers, Set<COSDictionary> seen,
                                Map<Integer, List<Bookmark>> pages) {
    }

    /**
     * Первый проход по странице: размеры, как страница видна, нарисованное и буквы (строки кода по фону помечены
     * моноширинными, {@link #onStripes}).
     *
     * @param document документ
     * @param number   номер страницы, с 1
     * @return то, что нужно второму проходу ({@link #page})
     * @throws IOException если страница не читается
     */
    private static PageInput input(PDDocument document, int number) throws IOException {
        PDPage page = document.getPage(number - 1);
        PDRectangle box = page.getCropBox();
        // Страница с /Rotate показывается повёрнутой: всё считается так, как страница видна (и как её рисует PDFRenderer).
        int rotation = Math.floorMod(Math.round(page.getRotation() / (float) QUARTER) * QUARTER, FULL_TURN);
        boolean sideways = rotation % (2 * QUARTER) != 0;
        float width = sideways ? box.getHeight() : box.getWidth();
        float height = sideways ? box.getWidth() : box.getHeight();
        Shapes shapes = new Shapes(page, box, rotation);
        shapes.processPage(page);
        GlyphCollector collected = collect(document, number, rotation);
        List<Area> filled = new ArrayList<>(shapes.rectangles);
        filled.addAll(shapes.drawings);
        List<Glyph> glyphs = onStripes(collected.glyphs, filled, shapes.images, width);
        return new PageInput(number, width, height, shapes, collected, glyphs);
    }

    /**
     * Второй проход по странице: таблицы, рисунки, картинки, пояснения к коду и сомнения разбора.
     *
     * @param input        первый проход ({@link #input})
     * @param fragmentBody основной текст всего фрагмента — для рисунков от подписи ({@link #diagrams}, §118) и сомнений
     *                     ({@link #doubts}, §119): на
     *                     странице почти без текста основной шрифт страницы — шрифт подписи или кода рисунка (Lauret,
     *                     стр. 404 и 439)
     * @param open         верхняя линейка таблицы прошлой страницы, не закрытой на ней ({@link #openTable}), или
     *                     {@code null}
     * @return страница без закладок
     * @throws IOException если страница не рисуется картинкой
     */
    private PdfPage page(PageInput input, PDFRenderer renderer, BodyStyle fragmentBody, Area open) throws IOException {
        int number = input.number();
        float width = input.width();
        float height = input.height();
        Shapes shapes = input.shapes();
        GlyphCollector collected = input.collected();
        List<Glyph> glyphs = input.glyphs();
        // Выноски пояснений сбоку листинга (§87) — не схема: в поиск рисунков без подписи ({@link #regions}) не идут,
        // иначе листинг со стрелками к строкам становится картинкой (Lauret, листинги 6.3, 6.8, 7.1, 7.2). Рисунки от
        // подписи «Figure N» ищутся по всему нарисованному: подписи колонок кода на рисунке — часть рисунка.
        BodyStyle body = BodyStyle.of(glyphs, width);
        List<Area> callouts = CodeNotes.split(glyphs, shapes.drawings, body::holds).callouts();
        List<Area> drawings = shapes.drawings.stream().filter(part -> !callouts.contains(part)).toList();
        PageView view = new PageView(glyphs, width, height, body);
        List<Area> tables = tables(view, shapes, open);
        // Повёрнутые буквы — картинками по группам; ложные «таблицы» из рамок ячеек повёрнутой таблицы — не нужны.
        List<List<TurnedTable.Letter>> turnedGroups = TurnedTable.groups(collected.turned);
        List<Area> turned = turnedGroups.stream().map(TurnedTable::area).toList();
        tables.removeIf(table -> turned.stream().anyMatch(group -> table.touches(group, 0)));
        List<Area> taken = new ArrayList<>(tables);
        taken.addAll(turned);
        // Картинка не меньше MIN_FIGURE — сама рисунок; мельче — значок внутри схемы (Pluta, FIGURE 1-15: значки
        // групп и подписок, соединённые линиями, подписи — контурами букв): часть схемы, как нарисованный путь.
        List<Area> icons = shapes.images.stream().filter(image -> !isFigureSize(image)).toList();
        shapes.images.stream().filter(PdfReader::isFigureSize).forEach(taken::add);
        List<Area> drawn = new ArrayList<>(shapes.drawings);
        drawn.addAll(icons);
        List<Area> pictures = shapes.images.stream().filter(PdfReader::isFigureSize).toList();
        int tableCount = tables.size();
        // Сначала рисунки от подписи «Figure N» (сверху и снизу), затем остальные области нарисованного (подпись сбоку,
        // схема без подписи), не задевающие уже найденные.
        List<Area> captioned = diagrams(new PageView(glyphs, width, height, fragmentBody), drawn, taken, pictures);
        tables.addAll(captioned);
        List<Area> found = new ArrayList<>(taken);
        found.addAll(captioned);
        for (Area region : regions(view, drawings, shapes.images, shapes.segments, found)) {
            // Кусок того же рисунка рядом с найденным от подписи (Boyarsky 829, рисунок 3.8) — в тот же рисунок.
            int near = -1;
            for (int index = tableCount; index < tables.size(); index++) {
                if (tables.get(index).touches(region, DIAGRAM_GAP)) {
                    near = index;
                }
            }
            if (near >= 0) {
                tables.set(near, tables.get(near).union(region));
            } else {
                tables.add(region);
            }
        }
        // Повёрнутые буквы на рисунке (Lauret, рисунок 1.6 — вкладка «English» на краю картинки) — часть рисунка, а не
        // отдельная повёрнутая таблица.
        boolean[] onFigure = new boolean[turned.size()];
        for (int group = 0; group < turned.size(); group++) {
            for (int index = tableCount; index < tables.size(); index++) {
                if (tables.get(index).touches(turned.get(group), 0)) {
                    tables.set(index, tables.get(index).union(turned.get(group)));
                    onFigure[group] = true;
                    break;
                }
            }
        }
        List<Glyph> text = new ArrayList<>();
        List<List<Glyph>> inTables = new ArrayList<>();
        tables.forEach(table -> inTables.add(new ArrayList<>()));
        for (Glyph glyph : glyphs) {
            int table = tableOf(glyph, tables);
            if (table < 0) {
                text.add(glyph);
            } else {
                inTables.get(table).add(glyph);
            }
        }
        // Сомнения разбора (§90): строка основного текста, часть букв которой ушла в картинку, и картинка без подписи
        // со строками основного текста — пометки «проверить» в собранном тексте (PdfDoubts).
        List<Doubt> doubts = doubts(glyphs, tables, fragmentBody);
        List<Figure> figures = new ArrayList<>();
        BufferedImage rendered = null;
        for (int index = 0; index < tables.size(); index++) {
            rendered = rendered == null ? renderer.renderImageWithDPI(number - 1, imageDpi, ImageType.RGB) : rendered;
            // Рисунок с подписью (Р6, решение владельца 02.12) — картинкой без описания: надписи схемы не разбираются.
            String description = index < tableCount ? plain(inTables.get(index)) : "";
            figures.add(new Figure(tables.get(index), crop(rendered, tables.get(index)), description));
        }
        for (int index = 0; index < turned.size(); index++) {
            if (onFigure[index]) {
                continue;
            }
            rendered = rendered == null ? renderer.renderImageWithDPI(number - 1, imageDpi, ImageType.RGB) : rendered;
            List<TurnedTable.Letter> group = turnedGroups.get(index);
            BufferedImage readable = rotate(cut(rendered, turned.get(index)), TurnedTable.clockwiseTurns(group));
            figures.add(new Figure(turned.get(index), png(readable), plain(group.stream().map(TurnedTable.Letter::glyph).toList())));
        }
        for (Area image : shapes.images) {
            if (isFigureSize(image) && tables.stream().noneMatch(t -> t.touches(image, 0))
                    && turned.stream().noneMatch(group -> group.touches(image, 0))) {
                rendered = rendered == null ? renderer.renderImageWithDPI(number - 1, imageDpi, ImageType.RGB) : rendered;
                figures.add(new Figure(image, crop(rendered, image), ""));
            }
        }
        taken.addAll(tables);
        List<Area> frames = frames(shapes.segments, width).stream()
                .filter(frame -> taken.stream().noneMatch(area -> area.touches(frame, 0))).toList();
        // Пояснения вынимаются из текста, который остался вне рисунков и таблиц (§87).
        CodeNotes.Split notes = CodeNotes.split(text, shapes.drawings, body::holds);
        return new PdfPage(notes.text(), figures, height, List.of(), new PageMarks(frames, notes.notes(), doubts));
    }

    /**
     * Строка кода по фону (Р5): строка мельче основного шрифта страницы ({@link #CODE_SIZE_SHARE}) на собственной
     * полосе — прямоугольник или нарисованный контур не уже {@link #LONG_LINE_SHARE} страницы, охватывает ровно одну строку и не режет другие,
     * внутри нет картинок. Так набран код в книгах, где при переводе в PDF пропал моноширинный шрифт (Building REST APIs
     * with Spring Boot 4.0 — LiberationSerif 11,2 при тексте 15, серая полоса на каждую строку). Названия сайдбаров на
     * полосе (Boyarsky 829) — размера основного текста, не код. Буквы строки кода помечаются моноширинными
     * ({@link PdfMarkdown#CODE_FONT} перед именем шрифта) — дальше это обычный код.
     *
     * @return буквы страницы, где буквы строк кода по фону помечены моноширинными
     */
    private static List<Glyph> onStripes(List<Glyph> glyphs, List<Area> rectangles, List<Area> images, float width) {
        List<PdfMarkdown.Line> lines = PdfMarkdown.lines(glyphs.stream().filter(glyph -> !glyph.text().isBlank()).toList());
        // Основной шрифт — по буквам вне широких заливок: на странице, где кода больше, чем текста, основным иначе
        // оказался бы шрифт кода. Вне заливок букв нет — страница сплошь код, размер не проверяется.
        List<Area> wide = rectangles.stream().filter(stripe -> stripe.width() >= LONG_LINE_SHARE * width).toList();
        List<Glyph> outside = glyphs.stream().filter(glyph -> wide.stream().noneMatch(area -> contains(area, glyph))).toList();
        String main = mainStyle(outside, width);
        float mainSize = outside.stream().anyMatch(glyph -> !glyph.text().isBlank())
                ? Float.parseFloat(main.substring(main.lastIndexOf('|') + 1)) : Float.MAX_VALUE;
        List<Area> stripes = rectangles.stream().filter(stripe -> stripe.width() >= LONG_LINE_SHARE * width
                && images.stream().noneMatch(image -> stripe.touches(image, 0))
                && lines.stream().filter(line -> encloses(stripe, lineArea(line))
                        && PdfMarkdown.headingSize(line.glyphs()) <= CODE_SIZE_SHARE * mainSize).count() == 1
                && lines.stream().noneMatch(line -> overlap(stripe, lineArea(line)) > STRIPE_TOUCH * lineArea(line).width()
                        && !encloses(stripe, lineArea(line)))
                && lines.stream().filter(line -> encloses(stripe, lineArea(line))).count() == 1).toList();
        if (stripes.isEmpty()) {
            return glyphs;
        }
        return glyphs.stream().map(glyph -> !PdfMarkdown.isMono(glyph.font()) && stripes.stream().anyMatch(stripe -> contains(stripe, glyph))
                ? new Glyph(glyph.text(), glyph.area(), glyph.size(), PdfMarkdown.CODE_FONT + glyph.font()) : glyph).toList();
    }

    /** @return картинка — рисунок сама по себе: не меньше {@link #MIN_FIGURE} в обе стороны (мельче — значок) */
    private static boolean isFigureSize(Area image) {
        return image.width() >= MIN_FIGURE && image.height() >= MIN_FIGURE;
    }

    /**
     * Рисунки от подписи «Figure N» (Р6): подпись — не основным шрифтом страницы ({@link BodyStyle#isCaption}). Рисунок
     * ищется сначала над подписью — нарисованное не дальше {@link #DIAGRAM_SEED} и всё, что его касается (с допуском
     * {@link #DIAGRAM_GAP}), вместе с надписями (буквы не крупнее основного размера, набранные не основным шрифтом
     * страницы), или картинка; затем под подписью — только если над ней нет ни нарисованного, ни картинки (Boyarsky 829: «FIGURE 3.1» стоит над схемой). К найденному добавляются
     * надписи вне его линий ({@link #withLabels}) и все строки подписи ({@link #captionBlock}). Рисунок с основным
     * текстом больше {@link #DIAGRAM_MAX_TEXT} букв, меньше {@link #MIN_FIGURE} или касающийся уже найденного — не берётся.
     *
     * @param drawings нарисованные пути страницы ({@link Shapes#drawings}) и значки — картинки мельче {@link #MIN_FIGURE}
     * @param taken    области, которые уже картинки: таблицы, повёрнутые таблицы и картинки не меньше {@link #MIN_FIGURE}
     * @param pictures картинки не меньше {@link #MIN_FIGURE} — рисунок над подписью или под ней
     * @return области рисунков с подписями
     */
    private static List<Area> diagrams(PageView view, List<Area> drawings, List<Area> taken, List<Area> pictures) {
        List<Glyph> glyphs = view.glyphs();
        float width = view.width();
        float height = view.height();
        List<Area> shapes = drawings.stream().filter(drawing -> drawing.height() < BACKGROUND_SHARE * height
                && drawing.width() < BACKGROUND_SHARE * width && taken.stream().noneMatch(area -> area.touches(drawing, 0))).toList();
        // Основной текст страницы — семейство и размер, которыми набрано больше всего букв. Надпись схемы — буква мельче
        // основного или другого семейства (Lauret: надписи SkippySharp того же размера, что и текст), не код (Р6).
        BodyStyle body = view.body();
        java.util.function.Predicate<Glyph> bodyText = body::holds;
        List<Area> labels = glyphs.stream().filter(glyph -> !glyph.text().isBlank() && !PdfMarkdown.isMono(glyph.font())
                && PdfMarkdown.rounded(glyph.size()) <= body.size() && !bodyText.test(glyph)).map(Glyph::area).toList();
        List<Glyph> text = glyphs.stream().filter(glyph -> bodyText.test(glyph) && !glyph.text().isBlank()).toList();
        List<Area> diagrams = new ArrayList<>();
        for (PdfMarkdown.Line caption : PdfMarkdown.lines(glyphs).stream().filter(line -> body.isCaption(line, FIGURE_CAPTION)).toList()) {
            // Подпись под схемой (Pluta) или над ней (Boyarsky 829: «FIGURE 3.1» — сверху): сначала выше подписи, потом ниже.
            // Ниже — только если над подписью нет картинки (у подписи под картинкой ниже идёт текст, а не её схема).
            float captionTop = PdfMarkdown.top(caption);
            boolean pictureAbove = taken.stream().anyMatch(area -> area.bottom() <= captionTop + 1
                    && captionTop - area.bottom() <= DIAGRAM_SEED && overlapsAcross(caption, area));
            Area found = diagram(caption, shapes, labels, false);
            Area pictureOver = pictures.stream().filter(area -> area.bottom() <= captionTop + 1 && captionTop - area.bottom() <= DIAGRAM_SEED
                    && overlapsAcross(caption, area)).findFirst().orElse(null);
            Area drawnUnder = found != null || pictureOver != null || pictureAbove ? null : diagram(caption, shapes, labels, true);
            Area pictureUnder = pictures.stream().filter(area -> area.top() >= caption.bottom() - 1 && area.top() - caption.bottom() <= DIAGRAM_SEED
                    && overlapsAcross(caption, area)).findFirst().orElse(null);
            Area base = found != null ? found : pictureOver != null ? pictureOver : drawnUnder != null ? drawnUnder
                    : pictureAbove ? null : pictureUnder;
            boolean under = found == null && pictureOver == null;
            // Граница надписей — соседние рисунки и чужое нарисованное размером в рисунок (не меньше MIN_FIGURE в обе
            // стороны), не касающееся этого (Lauret стр. 139: рамка таблицы рисунка 5.2 над рисунком 5.3 ещё не найдена, но её
            // строки — не надписи рисунка 5.3). Мелкие части схемы отдельно от неё (Boyarsky 829, рисунок 1.4: рамка «"b"»
            // под стрелкой) — не граница.
            List<Area> bounds = new ArrayList<>(diagrams);
            if (base != null) {
                shapes.stream().filter(shape -> shape.width() >= MIN_FIGURE && shape.height() >= MIN_FIGURE
                        && !shape.touches(base, DIAGRAM_GAP)).forEach(bounds::add);
            }
            Area grown = base == null ? null : withLabels(base, caption, under, view, bounds);
            Area chosen = grown == null ? null : grown.union(captionBlock(caption, glyphs, body));
            // В схеме — подписи стрелок и код, а не абзацы: основным шрифтом в ней не больше {@link #DIAGRAM_MAX_TEXT}
            // букв (иначе это текст в рамке или под рисунком — Boyarsky 830, Mughal).
            if (chosen != null && chosen.width() >= MIN_FIGURE && chosen.height() >= MIN_FIGURE
                    && text.stream().filter(glyph -> contains(grown, glyph)).count() <= DIAGRAM_MAX_TEXT
                    && diagrams.stream().noneMatch(other -> other.touches(chosen, 0))) {
                diagrams.add(chosen);
            }
        }
        return diagrams;
    }

    /**
     * Надписи рисунка вне его линий (Р6): все строки между рисунком и ближайшей строкой текста по ту сторону рисунка,
     * что дальше от подписи, или ближайшей границей ({@code bounds}). Строка текста ({@link #isTextLine}) — основным
     * шрифтом страницы, кодом или сплошная длинная;
     * надписи схемы, даже собранные в строку на всю ширину, идут с разрывами (Lauret, рисунок 1.3).
     *
     * @param under  рисунок под подписью ({@code true}) или над ней
     * @param bounds соседние рисунки и чужое нарисованное размером в рисунок — за ними надписей этого рисунка нет
     * @return область рисунка с надписями
     */
    private static Area withLabels(Area base, PdfMarkdown.Line caption, boolean under, PageView view, List<Area> bounds) {
        List<Glyph> glyphs = view.glyphs();
        float width = view.width();
        BodyStyle body = view.body();
        List<PdfMarkdown.Line> lines = PdfMarkdown.lines(glyphs.stream().filter(glyph -> !glyph.text().isBlank()).toList());
        java.util.function.Predicate<PdfMarkdown.Line> outside = line -> under ? PdfMarkdown.top(line) >= base.bottom() - 1
                : line.bottom() <= base.top() + 1;
        List<PdfMarkdown.Line> stops = lines.stream().filter(outside).filter(line -> isTextLine(line, body, width)).toList();
        float textLimit = under ? (float) stops.stream().mapToDouble(PdfMarkdown::top).min().orElse(Float.MAX_VALUE)
                : (float) stops.stream().mapToDouble(PdfMarkdown.Line::bottom).max().orElse(0);
        // Соседний рисунок — тоже граница (Lauret стр. 67: рисунки 2.3 и 2.4 один под другим, без текста между).
        float limit = under ? (float) Math.min(textLimit, bounds.stream().filter(area -> area.top() >= base.bottom() - 1)
                .mapToDouble(Area::top).min().orElse(Float.MAX_VALUE))
                : (float) Math.max(textLimit, bounds.stream().filter(area -> area.bottom() <= base.top() + 1)
                .mapToDouble(Area::bottom).max().orElse(0));
        float captionTop = PdfMarkdown.top(caption);
        Area grown = base;
        for (PdfMarkdown.Line line : lines) {
            float middle = (PdfMarkdown.top(line) + line.bottom()) / 2;
            boolean between = under ? middle > caption.bottom() && middle < limit : middle > limit && middle < captionTop;
            if (between && !isTextLine(line, body, width)) {
                for (Glyph glyph : line.glyphs()) {
                    grown = grown.union(glyph.area());
                }
            }
        }
        return grown;
    }

    /**
     * Всё, что не надёжный текст, — картинкой (Р6, решение владельца 02.12): нарисованное (пути, кроме фонов, и
     * картинки) и строки-надписи рядом с ним, не дальше {@link #DIAGRAM_GAP}, — одна область; текст внутри области уходит
     * в картинку. Надёжный текст ({@link #isTextLine}) — основной шрифт страницы, код и сплошные длинные строки (просветы
     * не шире размера шрифта: в строке таблицы-схемы между колонками шире); он к области не присоединяется. Рамка или фон только вокруг надёжного текста — не
     * картинка. Подпись «Figure N» рядом с областью (сверху, снизу или сбоку, не дальше {@link #DIAGRAM_SEED}) — в ту же
     * картинку со всеми строками подписи. Область меньше {@link #MIN_FIGURE} или с основным текстом больше
     * {@link #DIAGRAM_MAX_TEXT} букв — не картинка.
     *
     * @param rules прямые горизонтальные линейки страницы ({@link Shapes#segments}) — разделители, не рисунок
     * @param taken области, которые уже картинки: таблицы, повёрнутые таблицы, картинки не меньше {@link #MIN_FIGURE} и
     *              рисунки от подписей ({@link #diagrams})
     * @return области картинок
     */
    private static List<Area> regions(PageView view, List<Area> drawings, List<Area> images, List<Area> rules,
                                      List<Area> taken) {
        List<Glyph> glyphs = view.glyphs();
        float width = view.width();
        float height = view.height();
        BodyStyle body = view.body();
        List<PdfMarkdown.Line> lines = PdfMarkdown.lines(glyphs.stream().filter(glyph -> !glyph.text().isBlank()).toList());
        List<Area> text = new ArrayList<>();
        List<Area> labels = new ArrayList<>();
        List<Area> prose = new ArrayList<>();
        for (PdfMarkdown.Line line : lines) {
            boolean heading = PdfMarkdown.headingSize(line.glyphs()) >= HEADING_SHARE * body.size()
                    && line.glyphs().stream().filter(glyph -> Character.isLetter(glyph.text().charAt(0))).count() >= MIN_HEADING_LETTERS;
            boolean reliable = heading || isTextLine(line, body, width);
            (reliable ? text : labels).add(lineArea(line));
            boolean code = line.glyphs().stream().filter(glyph -> PdfMarkdown.isMono(glyph.font())).count() * 2 > line.glyphs().size();
            if (reliable && !code && lineArea(line).width() >= LONG_LINE_SHARE * width) {
                prose.add(lineArea(line));
            }
        }
        // Подписи «Figure N» к рисунку присоединяются отдельно: рисунок, касающийся своей подписи, — не подчёркивание текста.
        List<Area> captionAreas = lines.stream().filter(line -> body.isCaption(line, FIGURE_CAPTION)).map(PdfReader::lineArea).toList();
        List<Area> plainText = text.stream().filter(line -> !captionAreas.contains(line)).toList();
        List<Area> seeds = new ArrayList<>();
        java.util.stream.Stream.concat(drawings.stream(), images.stream())
                // Прямая горизонтальная линейка (разделитель над сносками, под заголовком) — не часть рисунка.
                .filter(part -> !(part.height() < RULE_HEIGHT && rules.stream().anyMatch(rule -> Math.abs(rule.x0() - part.x0()) <= 1
                        && Math.abs(rule.x1() - part.x1()) <= 1 && Math.abs(rule.top() - part.top()) <= 1)))
                .filter(part -> part.width() < BACKGROUND_SHARE * width
                        && part.height() < BACKGROUND_SHARE * height && taken.stream().noneMatch(area -> area.touches(part, 0)))
                .filter(part -> images.contains(part) || labels.stream().anyMatch(label -> part.touches(label, 0))
                        || plainText.stream().noneMatch(line -> part.touches(line, 0)))
                .forEach(seeds::add);
        // Заливка или рамка, внутри которой только строки, без других рисунков, — фон текста («This chapter covers»,
        // сайдбар «Conway's law»), а не схема.
        List<Area> lineAreas = new ArrayList<>(text);
        lineAreas.addAll(labels);
        // Повторяется: подложка блока, внутри которой только строки и фоны строк (серая полоса на строку кода), — тоже фон.
        boolean dropped = true;
        while (dropped) {
            List<Area> before = List.copyOf(seeds);
            seeds.removeIf(seed -> lineAreas.stream().anyMatch(line -> encloses(seed, line))
                    && before.stream().noneMatch(other -> other != seed && encloses(seed, other)));
            dropped = seeds.size() < before.size();
        }
        // Подложка под текстом (серый фон кода в строке — Mughal): путь, наполовину и больше закрытый строками текста.
        seeds.removeIf(seed -> text.stream().mapToDouble(line -> overlap(seed, line)).sum() >= BACKING_SHARE * seed.width() * seed.height());
        List<Area> clusters = new ArrayList<>();
        for (Area seed : seeds) {
            Area cluster = seed;
            for (int index = clusters.size() - 1; index >= 0; index--) {
                if (clusters.get(index).touches(cluster, DIAGRAM_GAP)) {
                    cluster = cluster.union(clusters.remove(index));
                }
            }
            clusters.add(cluster);
        }
        boolean grew = true;
        while (grew) {
            grew = false;
            for (int index = 0; index < clusters.size(); index++) {
                Area cluster = clusters.get(index);
                for (Area part : labels) {
                    if (part.touches(cluster, DIAGRAM_GAP) && !cluster.union(part).equals(cluster)) {
                        cluster = cluster.union(part);
                        grew = true;
                    }
                }
                for (int other = clusters.size() - 1; other > index; other--) {
                    if (clusters.get(other).touches(cluster, DIAGRAM_GAP)) {
                        cluster = cluster.union(clusters.remove(other));
                        grew = true;
                    }
                }
                clusters.set(index, cluster);
            }
        }
        List<Glyph> bodyGlyphs = glyphs.stream().filter(glyph -> !glyph.text().isBlank() && body.holds(glyph)).toList();
        List<PdfMarkdown.Line> captions = lines.stream().filter(line -> body.isCaption(line, FIGURE_CAPTION)).toList();
        List<Area> regions = new ArrayList<>();
        for (Area cluster : clusters) {
            // Внутри области — длинная строка текста (абзац заметки, сноска, сайдбар): это текст в рамке или под линейкой,
            // а не схема (Boyarsky 829 — заметка со значком и сайдбар в рамке; Pro Spring 6 — сноски под линейкой).
            boolean holdsProse = prose.stream().anyMatch(line -> cluster.contains((line.x0() + line.x1()) / 2, (line.top() + line.bottom()) / 2)
                    && seeds.stream().noneMatch(box -> encloses(box, line) && box.height() <= LABEL_BOX_LINES * line.height()
                            || box.touches(line, 0) && !encloses(box, line) && !encloses(line, box) && crosses(box, line)));
            // Рисунок не режет строку текста: строка, которую область задевает, но не охватывает целиком, сбоку (Boyarsky
            // 829 стр. 81 — узкий рисунок слева от кода) или сверху и снизу (шапка сайдбара над первой строкой его текста).
            boolean cutsText = text.stream().anyMatch(line -> overlap(line, cluster) > 0
                    && !(line.x0() >= cluster.x0() - DIAGRAM_GAP && line.x1() <= cluster.x1() + DIAGRAM_GAP
                    && line.top() >= cluster.top() - 2 && line.bottom() <= cluster.bottom() + 2));
            if (cluster.width() < MIN_FIGURE || cluster.height() < MIN_FIGURE || holdsProse || cutsText
                    || bodyGlyphs.stream().filter(glyph -> contains(cluster, glyph)).count() > DIAGRAM_MAX_TEXT) {
                continue;
            }
            Area region = cluster;
            boolean captioned = false;
            for (PdfMarkdown.Line caption : captions) {
                Area area = lineArea(caption);
                boolean across = area.x0() < cluster.x1() && area.x1() > cluster.x0();
                boolean along = area.top() < cluster.bottom() && area.bottom() > cluster.top();
                boolean vertical = across && (area.top() >= cluster.bottom() - 1 && area.top() - cluster.bottom() <= DIAGRAM_SEED
                        || area.bottom() <= cluster.top() + 1 && cluster.top() - area.bottom() <= DIAGRAM_SEED);
                boolean side = along && (area.x0() >= cluster.x1() - 1 && area.x0() - cluster.x1() <= DIAGRAM_SEED
                        || area.x1() <= cluster.x0() + 1 && cluster.x0() - area.x1() <= DIAGRAM_SEED);
                if (vertical || side) {
                    region = region.union(captionBlock(caption, glyphs, body));
                    captioned = true;
                    break;
                }
            }
            // Без подписи рисунок — только если само нарисованное, без надписей, не меньше MIN_FIGURE: значок с текстом
            // рядом («Real World Scenario», маркер выноски) — не рисунок.
            Area drawnPart = seeds.stream().filter(seed -> encloses(cluster, seed)).reduce(Area::union).orElse(null);
            if (captioned || drawnPart != null && drawnPart.width() >= MIN_FIGURE && drawnPart.height() >= MIN_FIGURE) {
                regions.add(region);
            }
        }
        return regions;
    }

    /** @return путь проходит сквозь строку сверху вниз (граница ячейки таблицы-схемы), а не лежит рядом с ней */
    private static boolean crosses(Area path, Area line) {
        return path.top() <= line.top() + 1 && path.bottom() >= line.bottom() - 1 && path.x0() > line.x0() && path.x1() < line.x1();
    }

    /** @return площадь пересечения двух областей */
    private static double overlap(Area first, Area second) {
        double across = Math.min(first.x1(), second.x1()) - Math.max(first.x0(), second.x0());
        double down = Math.min(first.bottom(), second.bottom()) - Math.max(first.top(), second.top());
        return across > 0 && down > 0 ? across * down : 0;
    }

    /** @return {@code inner} целиком внутри {@code outer} (с допуском в пункт) */
    private static boolean encloses(Area outer, Area inner) {
        return inner.x0() >= outer.x0() - 1 && inner.x1() <= outer.x1() + 1 && inner.top() >= outer.top() - 1
                && inner.bottom() <= outer.bottom() + 1;
    }

    private static Area lineArea(PdfMarkdown.Line line) {
        return new Area((float) line.glyphs().stream().mapToDouble(glyph -> glyph.area().x0()).min().orElse(0),
                PdfMarkdown.top(line), (float) line.glyphs().stream().mapToDouble(glyph -> glyph.area().x1()).max().orElse(0),
                line.bottom());
    }

    /** @return самый широкий просвет между соседними буквами строки */
    private static float widestGap(PdfMarkdown.Line line) {
        List<Glyph> letters = line.glyphs();
        float widest = 0;
        for (int index = 1; index < letters.size(); index++) {
            widest = Math.max(widest, letters.get(index).area().x0() - letters.get(index - 1).area().x1());
        }
        return widest;
    }

    /** @return строка — текст, а не надпись схемы: основным шрифтом страницы, кодом или сплошная длинная */
    private static boolean isTextLine(PdfMarkdown.Line line, BodyStyle body, float width) {
        List<Glyph> letters = line.glyphs();
        long inBody = letters.stream().filter(body::holds).count();
        long mono = letters.stream().filter(glyph -> PdfMarkdown.isMono(glyph.font())).count();
        if (inBody * 2 > letters.size() || mono * 2 > letters.size()) {
            return true;
        }
        return letters.getLast().area().x1() - letters.getFirst().area().x0() >= LONG_LINE_SHARE * width
                && widestGap(line) <= TEXT_GAP_SHARE * letters.getFirst().size();
    }

    /**
     * @return подпись рисунка целиком: строка «Figure N» и следующие за ней строки того же стиля ({@link PdfMarkdown#styleOf}),
     *         каждая не дальше {@link #CAPTION_LINE_SHARE} размеров от предыдущей; подпись основным шрифтом страницы
     *         (Boyarsky 830) — одна строка: следующая строка того же шрифта — уже текст
     */
    private static Area captionBlock(PdfMarkdown.Line caption, List<Glyph> glyphs, BodyStyle body) {
        List<Glyph> visible = PdfMarkdown.visible(caption);
        String style = PdfMarkdown.styleOf(visible);
        float size = PdfMarkdown.headingSize(visible);
        boolean bodyStyled = style.startsWith(body.family()) && size == body.size();
        Area block = new Area(caption.glyphs().getFirst().area().x0(), PdfMarkdown.top(caption),
                caption.glyphs().getLast().area().x1(), caption.bottom());
        float bottom = caption.bottom();
        for (PdfMarkdown.Line line : PdfMarkdown.lines(glyphs.stream().filter(glyph -> !glyph.text().isBlank()).toList())) {
            Glyph lead = line.glyphs().getFirst();
            if (!bodyStyled && line.bottom() > bottom + 1 && line.bottom() - bottom <= CAPTION_LINE_SHARE * size
                    && PdfMarkdown.styleOf(line.glyphs()).equals(style)) {
                block = block.union(new Area(lead.area().x0(), PdfMarkdown.top(line), line.glyphs().getLast().area().x1(), line.bottom()));
                bottom = line.bottom();
            }
        }
        return block;
    }

    /**
     * @param below схема под подписью ({@code true}) или над ней
     * @return нарисованное не дальше {@link #DIAGRAM_SEED} от подписи с этой стороны и всё, что его касается, с этой же
     *         стороны; {@code null} — ничего не нарисовано
     */
    private static Area diagram(PdfMarkdown.Line caption, List<Area> shapes, List<Area> labels, boolean below) {
        float captionTop = PdfMarkdown.top(caption);
        java.util.function.Predicate<Area> side = below ? part -> part.top() >= caption.bottom() - 1
                : part -> part.bottom() <= captionTop + 1;
        Area diagram = null;
        for (Area shape : shapes) {
            boolean near = below ? shape.top() - caption.bottom() <= DIAGRAM_SEED : captionTop - shape.bottom() <= DIAGRAM_SEED;
            if (side.test(shape) && near && overlapsAcross(caption, shape)) {
                diagram = diagram == null ? shape : diagram.union(shape);
            }
        }
        boolean grew = diagram != null;
        while (grew) {
            grew = false;
            for (List<Area> parts : List.of(shapes, labels)) {
                for (Area part : parts) {
                    if (side.test(part) && part.touches(diagram, DIAGRAM_GAP) && !diagram.union(part).equals(diagram)) {
                        diagram = diagram.union(part);
                        grew = true;
                    }
                }
            }
        }
        return diagram;
    }

    /**
     * Страница для поиска таблиц и рисунков.
     *
     * @param glyphs буквы страницы (код по фону уже помечен — {@link #onStripes})
     * @param width  ширина страницы, как она видна
     * @param height высота страницы, как она видна
     * @param body   основной текст страницы ({@link BodyStyle#of}) — считается один раз на страницу
     */
    private record PageView(List<Glyph> glyphs, float width, float height, BodyStyle body) {
    }

    /**
     * Страница после первого прохода ({@link #input}).
     *
     * @param number    номер страницы, с 1
     * @param width     ширина, как страница видна
     * @param height    высота, как страница видна
     * @param shapes    нарисованное и картинки страницы
     * @param collected буквы страницы как они прочитаны (с повёрнутыми)
     * @param glyphs    буквы страницы, строки кода по фону — моноширинные
     */
    private record PageInput(int number, float width, float height, Shapes shapes, GlyphCollector collected, List<Glyph> glyphs) {
    }

    /**
     * Основной текст страницы.
     *
     * @param family семейство основного шрифта ({@link PdfMarkdown#familyOf})
     * @param size   размер основного шрифта ({@link PdfMarkdown#rounded})
     */
    private record BodyStyle(String family, float size) {

        /** @return основной текст страницы ({@link #mainStyle}) */
        static BodyStyle of(List<Glyph> glyphs, float width) {
            return of(mainStyle(glyphs, width));
        }

        /** @param style {@code «семейство|размер»} ({@link #mainStyle}) */
        static BodyStyle of(String style) {
            return new BodyStyle(style.substring(0, style.lastIndexOf('|')),
                    Float.parseFloat(style.substring(style.lastIndexOf('|') + 1)));
        }

        /** @return буква основным семейством и размером */
        boolean holds(Glyph glyph) {
            return PdfMarkdown.rounded(glyph.size()) == size && PdfMarkdown.familyOf(glyph.font()).equals(family);
        }

        /**
         * @param label начало подписи: {@link #FIGURE_CAPTION} или {@link #TABLE_CAPTION}
         * @return строка — подпись: начата меткой и набрана не основным семейством или размером страницы
         *         («FranklinGothic-Demi» у Lauret — другое семейство, хотя не «Bold»), либо жирным или курсивом. Жирный
         *         и курсив нужны там, где страница почти без текста (Dynowski: на странице только схема и курсивная
         *         подпись — основной шрифт страницы и есть шрифт подписи). Строка основного текста, начатая словами
         *         «Figure 1.1 illustrates…», — не подпись
         */
        boolean isCaption(PdfMarkdown.Line line, Pattern label) {
            Glyph first = line.glyphs().stream().filter(glyph -> !glyph.text().isBlank()).findFirst().orElse(null);
            return first != null && label.matcher(PdfMarkdown.plain(line)).find()
                    && (!holds(first) || !PdfMarkdown.kind(first.font()).equals(PdfMarkdown.TEXT_KIND));
        }
    }

    /**
     * @return основной шрифт страницы ({@code «семейство|размер»}, без букв — {@code «|0»}): семейство и размер, которыми
     *         набрано больше всего букв в длинных строках — не короче {@link #LONG_LINE_SHARE} ширины страницы; нет длинных
     *         строк — во всех. Надписи схемы короткие: на странице с большой схемой (Lauret, рисунок 1.1) их букв бывает
     *         больше, чем букв текста
     */
    private static String mainStyle(List<Glyph> glyphs, float width) {
        return topStyle(styleCounts(glyphs, width));
    }

    /**
     * @return {@code «семейство|размер»} → сколько букв им набрано в длинных строках страницы; нет длинных строк — во
     *         всех буквах ({@link #mainStyle})
     */
    private static Map<String, Integer> styleCounts(List<Glyph> glyphs, float width) {
        List<Glyph> letters = glyphs.stream().filter(glyph -> !glyph.text().isBlank()).toList();
        List<Glyph> inLong = PdfMarkdown.lines(letters).stream()
                .filter(line -> line.glyphs().getLast().area().x1() - line.glyphs().getFirst().area().x0() >= LONG_LINE_SHARE * width
                        && widestGap(line) <= TEXT_GAP_SHARE * line.glyphs().getFirst().size())
                .flatMap(line -> line.glyphs().stream()).toList();
        Map<String, Integer> styles = new HashMap<>();
        (inLong.isEmpty() ? letters : inLong)
                .forEach(glyph -> styles.merge(PdfMarkdown.familyOf(glyph.font()) + "|" + PdfMarkdown.rounded(glyph.size()), 1, Integer::sum));
        return styles;
    }

    /** @return стиль, которым набрано больше всего букв; букв нет — {@code «|0»} */
    private static String topStyle(Map<String, Integer> styles) {
        return styles.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("|0");
    }

    /**
     * Рамки из двойных линеек (Boyarsky 830: «Where Did the JRE Go?», заметки) — две тонкие линейки одной длины на
     * расстоянии в пункт сверху и снизу, боковых сторон нет. Врезкой рамка не оформляется (Р8); строка в ней — не
     * заголовок, если её нет в закладках ({@link PdfPage#frames}). Двойная линейка — пара отрезков шире
     * {@link #FRAME_WIDTH_SHARE} страницы, с теми же краями ({@link #FRAME_EDGE}) и не дальше {@link #DOUBLE_RULE_GAP} по
     * высоте. Двойные линейки по порядку сверху — верх, низ, верх, низ…; при нечётном числе (рамка продолжается с другой
     * страницы) рамок нет. Таблицы и одинарные линейки так не выглядят.
     *
     * @return области рамок
     */
    static List<Area> frames(List<Area> segments, float width) {
        List<Area> wide = segments.stream().filter(segment -> segment.width() > FRAME_WIDTH_SHARE * width)
                .sorted(Comparator.comparingDouble(Area::top)).toList();
        List<Area> doubles = new ArrayList<>();
        for (int index = 0; index + 1 < wide.size(); index++) {
            Area upper = wide.get(index);
            Area lower = wide.get(index + 1);
            if (lower.top() - upper.top() <= DOUBLE_RULE_GAP && Math.abs(lower.x0() - upper.x0()) <= FRAME_EDGE
                    && Math.abs(lower.x1() - upper.x1()) <= FRAME_EDGE) {
                doubles.add(upper.union(lower));
                index++;
            }
        }
        List<Area> frames = new ArrayList<>();
        if (doubles.size() % 2 == 0) {
            for (int index = 0; index + 1 < doubles.size(); index += 2) {
                frames.add(doubles.get(index).union(doubles.get(index + 1)));
            }
        }
        return frames;
    }

    /**
     * Верхняя линейка таблицы под последней подписью страницы, если таблица на странице не закрыта
     * ({@link Tables#openUnderCaption}, §130).
     *
     * @return линейка или {@code null}
     */
    private static Area openTable(PageInput input) {
        BodyStyle body = BodyStyle.of(input.glyphs(), input.width());
        List<PdfMarkdown.Line> captions = PdfMarkdown.lines(input.glyphs()).stream()
                .filter(line -> body.isCaption(line, TABLE_CAPTION)).toList();
        return captions.isEmpty() ? null
                : Tables.openUnderCaption(captions.getLast().bottom(), input.shapes().segments, input.width(), Float.MAX_VALUE);
    }

    /**
     * Таблицы по рамкам ячеек (продолженные вниз по линейкам строк — {@link Tables#extendDown}) и по линейкам под
     * подписью, в которых хватает текста и нет листинга кода. Продолжение таблицы прошлой страницы (§130) — от верха
     * текста в её ширину до её нижней линейки ({@link Tables#closing}); найденные внутри него куски — его части.
     *
     * @param open верхняя линейка незакрытой таблицы прошлой страницы или {@code null}
     */
    private static List<Area> tables(PageView view, Shapes shapes, Area open) {
        List<Glyph> glyphs = view.glyphs();
        float width = view.width();
        float height = view.height();
        BodyStyle body = view.body();
        List<PdfMarkdown.Line> captions = PdfMarkdown.lines(glyphs).stream().filter(line -> body.isCaption(line, TABLE_CAPTION)).toList();
        List<Area> tables = new ArrayList<>(Tables.find(shapes.rectangles, width, height).stream()
                .filter(table -> !Tables.codeBacked(table, shapes.rectangles, glyphs))
                .map(table -> Tables.extendDown(table, shapes.segments, width, height,
                        captionBelow(captions, table.bottom())))
                .map(table -> belowCaption(table, captions))
                .filter(table -> Tables.isTable(inside(glyphs, table), captioned(captions, table))).toList());
        // Шапка из 2–3 ячеек — таблица, только если под ней строки линейками (продолжение таблицы без подписи).
        for (Area header : Tables.headers(shapes.rectangles, width, height)) {
            Area table = belowCaption(Tables.extendDown(header, shapes.segments, width, height,
                    captionBelow(captions, header.bottom())), captions);
            if (!table.equals(header) && tables.stream().noneMatch(other -> other.touches(table, 0))
                    && Tables.isTable(inside(glyphs, table), captioned(captions, table))) {
                tables.add(table);
            }
        }
        for (Area few : Tables.few(shapes.rectangles, width, height)) {
            Area table = belowCaption(few, captions);
            if (captioned(captions, table) && tables.stream().noneMatch(other -> other.touches(table, 0))
                    && Tables.isTable(inside(glyphs, table), true)) {
                tables.add(table);
            }
        }
        for (PdfMarkdown.Line line : captions) {
            Area table = Tables.underCaption(line.bottom(), shapes.segments, width, height,
                    captionBelow(captions, line.bottom()));
            if (table != null && tables.stream().noneMatch(other -> other.touches(table, 0))
                    && Tables.isTable(inside(glyphs, table), true)) {
                tables.add(table);
            }
        }
        Area closing = open == null ? null
                : Tables.closing(open, shapes.segments, width, captions.isEmpty() ? Float.MAX_VALUE : PdfMarkdown.top(captions.getFirst()));
        if (closing != null) {
            List<Glyph> above = inside(glyphs, new Area(open.x0(), 0, open.x1(), closing.top()));
            if (Tables.isTable(above, true)) {
                float top = (float) above.stream().mapToDouble(glyph -> glyph.area().top()).min().orElse(closing.top());
                Area continued = new Area(open.x0(), top, open.x1(), closing.bottom());
                tables.removeIf(table -> table.touches(continued, 0));
                tables.add(continued);
            }
        }
        // Метки строк на поле слева вплотную к таблице — её часть (§135).
        return new ArrayList<>(Tables.withEdgeLabels(tables, glyphs));
    }

    /**
     * Подпись таблицы — текст над картинкой, а не её часть (требование владельца 01.12): если строка подписи попала в
     * верхнюю половину области (рамка таблицы начинается над подписью — Boyarsky 830, таблицы главы 2), верх области —
     * линия подписи.
     */
    private static Area belowCaption(Area table, List<PdfMarkdown.Line> captions) {
        Area result = table;
        for (PdfMarkdown.Line caption : captions) {
            float middle = (PdfMarkdown.top(caption) + caption.bottom()) / 2;
            if (overlapsAcross(caption, result) && middle > result.top() && middle < result.top() + result.height() / 2) {
                result = new Area(result.x0(), caption.bottom(), result.x1(), result.bottom());
            }
        }
        return result;
    }

    /** @return над областью (не дальше {@link #CAPTION_GAP}) или в её верху — подпись таблицы */
    private static boolean captioned(List<PdfMarkdown.Line> captions, Area table) {
        return captions.stream().anyMatch(caption -> overlapsAcross(caption, table)
                && caption.bottom() <= table.top() + 1 && caption.bottom() >= table.top() - CAPTION_GAP);
    }

    private static boolean overlapsAcross(PdfMarkdown.Line caption, Area area) {
        double left = caption.glyphs().stream().mapToDouble(glyph -> glyph.area().x0()).min().orElse(0);
        double right = caption.glyphs().stream().mapToDouble(glyph -> glyph.area().x1()).max().orElse(0);
        return left < area.x1() && right > area.x0();
    }

    /**
     * @param bottom низ области (таблицы или строки подписи)
     * @return верх ближайшей подписи таблицы ниже; {@link Float#MAX_VALUE} — ниже подписей нет
     */
    private static float captionBelow(List<PdfMarkdown.Line> captions, float bottom) {
        return (float) captions.stream().mapToDouble(PdfMarkdown::top).filter(top -> top > bottom)
                .min().orElse(Float.MAX_VALUE);
    }

    private static List<Glyph> inside(List<Glyph> glyphs, Area area) {
        return glyphs.stream().filter(glyph -> contains(area, glyph)).toList();
    }

    private static boolean contains(Area area, Glyph glyph) {
        Area letter = glyph.area();
        return area.contains((letter.x0() + letter.x1()) / 2, (letter.top() + letter.bottom()) / 2);
    }

    /** @return буквы страницы: обычные и повёрнутые ({@link TurnedTable}) — отдельно */
    private static GlyphCollector collect(PDDocument document, int number, int rotation) throws IOException {
        GlyphCollector collector = new GlyphCollector(rotation);
        collector.setStartPage(number);
        collector.setEndPage(number);
        collector.getText(document);
        return collector;
    }

    /**
     * Сомнения разбора страницы (§90, {@link Doubt}): строка основного шрифта фрагмента (не короче {@link #DOUBT_LETTERS}
     * букв), у которой не меньше {@link #CUT_LETTERS} букв в картинке и столько же вне её, — «рисунок режет строку»
     * (ложный рисунок из подложек кода посреди абзаца, Mughal стр. 41); картинка без подписи, куда целиком ушли не меньше
     * {@link #PICTURED_LINES} длинных строк текста (любым шрифтом, кроме моноширинного: врезка набрана своим), —
     * «текст картинкой» (врезка в рамке, Dynowski стр. 62).
     * Картинка с подписью «Figure N»/«Table N» внутри или рядом (не дальше {@link #DIAGRAM_SEED}) — решение владельца
     * (Р6, Р7), не сомнение; рамка врезки, принятая за таблицу (Dynowski стр. 62), подписи не имеет.
     *
     * @param pictures области картинок страницы
     * @param body     основной текст фрагмента (§119): подпись и строка основного текста — как при поиске рисунков
     *                 ({@link #diagrams}); по шрифту страницы почти без текста подпись рисунка — «основной текст»
     *                 (Lauret, стр. 404: рисунок 15.3 с подписью — «текст картинкой»)
     */
    private static List<Doubt> doubts(List<Glyph> glyphs, List<Area> pictures, BodyStyle body) {
        List<Doubt> doubts = new ArrayList<>();
        int[] longLines = new int[pictures.size()];
        List<List<String>> texts = new ArrayList<>();
        pictures.forEach(picture -> texts.add(new ArrayList<>()));
        List<PdfMarkdown.Line> lines = PdfMarkdown.lines(glyphs.stream().filter(glyph -> !glyph.text().isBlank()).toList());
        List<Area> captions = lines.stream().filter(line -> body.isCaption(line, FIGURE_CAPTION) || body.isCaption(line, TABLE_CAPTION))
                .map(PdfReader::lineArea).toList();
        for (PdfMarkdown.Line line : lines) {
            List<Glyph> letters = line.glyphs();
            int inside = 0;
            int picture = -1;
            for (Glyph glyph : letters) {
                int index = tableOf(glyph, pictures);
                if (index >= 0) {
                    inside++;
                    picture = index;
                }
            }
            boolean code = letters.stream().filter(glyph -> PdfMarkdown.isMono(glyph.font())).count() * 2 >= letters.size();
            String text = PdfMarkdown.spaced(line);
            if (inside == letters.size()) {
                // Весь текст картинки по порядку — исправление пометки «текст картинкой» (§92).
                texts.get(picture).add(text);
                longLines[picture] += !code && letters.size() >= PICTURED_LINE_LETTERS ? 1 : 0;
            } else if (inside >= CUT_LETTERS && letters.size() - inside >= CUT_LETTERS && !code && letters.size() >= DOUBT_LETTERS
                    && letters.stream().filter(body::holds).count() * 2 >= letters.size()) {
                doubts.add(new Doubt(Doubt.CUT, text, lineArea(line)));
            }
        }
        for (int index = 0; index < pictures.size(); index++) {
            Area picture = pictures.get(index);
            if (longLines[index] >= PICTURED_LINES && captions.stream().noneMatch(caption -> caption.touches(picture, DIAGRAM_SEED))) {
                doubts.add(new Doubt(Doubt.PICTURED, String.join("\n", texts.get(index)), picture));
            }
        }
        return doubts;
    }

    private static int tableOf(Glyph glyph, List<Area> tables) {
        for (int index = 0; index < tables.size(); index++) {
            if (contains(tables.get(index), glyph)) {
                return index;
            }
        }
        return -1;
    }

    /** Текст таблицы одной строкой — для поиска. */
    private static String plain(List<Glyph> glyphs) {
        StringBuilder text = new StringBuilder();
        Glyph previous = null;
        for (Glyph glyph : glyphs) {
            if (previous != null && (glyph.area().x0() - previous.area().x1() > 1 || glyph.area().bottom() != previous.area().bottom())) {
                text.append(' ');
            }
            text.append(glyph.text());
            previous = glyph;
        }
        return text.toString().replaceAll("\\s+", " ").strip();
    }

    private byte[] crop(BufferedImage page, Area area) throws IOException {
        return png(cut(page, area));
    }

    /**
     * @return часть картинки страницы под областью, с полем {@link #CROP_MARGIN}; область за краем страницы (буквы
     *         за обрезным полем) прижимается к краю, а не роняет вырезку
     */
    private BufferedImage cut(BufferedImage page, Area area) {
        float scale = imageDpi / POINTS_PER_INCH;
        int x = Math.clamp(Math.round((area.x0() - CROP_MARGIN) * scale), 0, page.getWidth() - 1);
        int y = Math.clamp(Math.round((area.top() - CROP_MARGIN) * scale), 0, page.getHeight() - 1);
        int width = Math.min(page.getWidth() - x, Math.round((area.width() + 2 * CROP_MARGIN) * scale));
        int height = Math.min(page.getHeight() - y, Math.round((area.height() + 2 * CROP_MARGIN) * scale));
        return page.getSubimage(x, y, Math.max(1, width), Math.max(1, height));
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        return png.toByteArray();
    }

    /**
     * @param turns четверти оборота по часовой стрелке ({@link TurnedTable#clockwiseTurns})
     * @return картинка, повёрнутая вокруг центра; при нечётном числе четвертей ширина и высота меняются местами.
     *         {@code Graphics2D.rotate} с положительным углом поворачивает по часовой стрелке: ось y картинки — вниз
     */
    private static BufferedImage rotate(BufferedImage image, int turns) {
        if (turns == 0) {
            return image;
        }
        boolean sideways = turns % 2 == 1;
        int width = image.getWidth();
        int height = image.getHeight();
        BufferedImage turned = new BufferedImage(sideways ? height : width, sideways ? width : height, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = turned.createGraphics();
        canvas.translate(turned.getWidth() / 2.0, turned.getHeight() / 2.0);
        canvas.rotate(turns * Math.PI / 2);
        canvas.translate(-width / 2.0, -height / 2.0);
        canvas.drawImage(image, 0, 0, null);
        canvas.dispose();
        return turned;
    }

    /**
     * Буквы страницы с местом и шрифтом: PDFTextStripper отдаёт каждую букву в {@code processTextPosition}.
     * Направление буквы — как она видна: {@code getDir()} (по матрице текста) минус поворот страницы ({@code /Rotate},
     * по часовой стрелке). Прямые буквы идут в текст: у них {@code getDir()} равно повороту страницы, и их место по
     * направлению текста ({@code getXDirAdj}, {@code getYDirAdj}) — место на видимой странице. Повёрнутые на видимой
     * странице — отдельно, с началом буквы на видимой странице ({@code getX}, {@code getY} — с учётом поворота
     * страницы, отсчёт от левого верхнего угла): из них складывается повёрнутая таблица ({@link TurnedTable}).
     */
    private static final class GlyphCollector extends PDFTextStripper {

        private final int rotation;
        private final List<Glyph> glyphs = new ArrayList<>();
        private final List<TurnedTable.Letter> turned = new ArrayList<>();

        GlyphCollector(int rotation) {
            this.rotation = rotation;
        }

        @Override
        protected void processTextPosition(TextPosition position) {
            if (position.getUnicode() == null || position.getUnicode().isEmpty()) {
                return;
            }
            // Верх буквы — линия строки минус размер шрифта: высота самой буквы (getHeightDir) меньше и разная у букв.
            float top = position.getYDirAdj() - position.getFontSizeInPt();
            Area area = new Area(position.getXDirAdj(), top, position.getXDirAdj() + position.getWidthDirAdj(),
                    position.getYDirAdj());
            String font = position.getFont() == null || position.getFont().getName() == null
                    ? "" : position.getFont().getName().replaceFirst(SUBSET_PREFIX, "");
            Glyph glyph = new Glyph(position.getUnicode(), area, position.getFontSizeInPt(), font);
            int dir = Math.floorMod(Math.round(position.getDir()) - rotation, FULL_TURN);
            if (dir == TurnedTable.UPRIGHT) {
                glyphs.add(glyph);
            } else {
                turned.add(new TurnedTable.Letter(glyph, position.getX(), position.getY(), dir));
            }
        }
    }

    /**
     * Рисунки, прямоугольники и горизонтальные линейки страницы. PDFGraphicsStreamEngine сообщает о каждой фигуре
     * в координатах страницы (отсчёт от левого нижнего угла); здесь они переводятся в координаты видимой страницы
     * (с учётом {@code /Rotate}, отсчёт от левого верхнего угла, {@link #visible}).
     * Линейка — горизонтальный отрезок пути, который рисуется линией ({@code strokePath}), или прямоугольник ниже
     * {@link #RULE_HEIGHT}. Остальные операции рисования не нужны.
     * Прямоугольник пути учитывается, когда путь рисуется (заливка или линия) или задаёт обрезку ({@code re W n}:
     * граница, за которой ничего не рисуется) области рисунка: схемы Boyarsky 829 и Pluta собраны в группу ячеек
     * обрезками вокруг них. Обрезка во всю колонку текста или страницу ({@link #LAYOUT_CLIP_SHARE}) — разметка
     * страницы, не учитывается: у Boyarsky 830 по 4–16 таких обрезок на страницу, вместе они давали «таблицу» во всю
     * страницу. Путь, который не рисуется и не обрезает, отбрасывается в {@link #endPath}.
     */
    private static final class Shapes extends PDFGraphicsStreamEngine {

        private final PDRectangle box;
        private final int rotation;
        private final List<Area> rectangles = new ArrayList<>();
        private final List<Area> images = new ArrayList<>();
        private final List<Area> segments = new ArrayList<>();
        /** Нарисованные пути (заливка или линия) — их рамки: из них собираются схемы ({@link PdfReader#diagrams}). */
        private final List<Area> drawings = new ArrayList<>();
        /** Рамка текущего пути; {@code null} — путь пуст. */
        private Area pathBox;
        /** Горизонтальные отрезки текущего пути — станут линейками, если путь рисуется линией. */
        private final List<Area> pending = new ArrayList<>();
        /** Прямоугольники текущего пути — станут ячейками или линейками, если путь рисуется или обрезает рисунок. */
        private final List<Area> pendingRectangles = new ArrayList<>();
        private final Point2D.Float current = new Point2D.Float();
        /**
         * Текущий путь в координатах PDF — для обрезки ({@link #clip}): {@code PDFGraphicsStreamEngine} обрезку в
         * состоянии рисования не ведёт, это делает подкласс (§121).
         */
        private final GeneralPath path = new GeneralPath();

        Shapes(PDPage page, PDRectangle box, int rotation) {
            super(page);
            this.box = box;
            this.rotation = rotation;
        }

        @Override
        public void appendRectangle(Point2D p0, Point2D p1, Point2D p2, Point2D p3) {
            Area rectangle = area(List.of(visible(p0.getX(), p0.getY()), visible(p1.getX(), p1.getY()),
                    visible(p2.getX(), p2.getY()), visible(p3.getX(), p3.getY())));
            pendingRectangles.add(rectangle);
            extend(rectangle);
            path.moveTo(p0.getX(), p0.getY());
            path.lineTo(p1.getX(), p1.getY());
            path.lineTo(p2.getX(), p2.getY());
            path.lineTo(p3.getX(), p3.getY());
            path.closePath();
        }

        private void extend(Area part) {
            pathBox = pathBox == null ? part : pathBox.union(part);
        }

        /** Путь нарисован — его рамка в {@link #drawings}. */
        private void painted() {
            if (pathBox != null) {
                addVisible(drawings, pathBox);
            }
            pathBox = null;
        }

        /** Прямоугольники нарисованного или обрезающего пути: низкие — линейки, остальные — ячейки. */
        /**
         * Прямоугольники пути — в линейки (тоньше {@link #RULE_HEIGHT}) или в прямоугольники. Прямоугольник, от которого
         * внутри обрезки видна только полоска тоньше {@link #RULE_HEIGHT}, — это линия, какой она видна (§133): рамка
         * справки Mughal (стр. 801) — обрезка полоской в 1 pt по линии рамки и заливка прямоугольника во всю высоту
         * рамки; целиком он становился ячейкой и с полосами кода внутри — «таблицей».
         */
        private void paintRectangles() {
            for (Area rectangle : pendingRectangles) {
                Area seen = seenPart(rectangle);
                if (seen == null) {
                    continue;
                }
                if (rectangle.height() < RULE_HEIGHT) {
                    segments.add(rectangle);
                } else if (seen.height() < RULE_HEIGHT) {
                    segments.add(seen);
                } else if (seen.width() < RULE_HEIGHT && rectangle.width() >= RULE_HEIGHT) {
                    rectangles.add(seen);
                } else {
                    rectangles.add(rectangle);
                }
            }
            pendingRectangles.clear();
        }

        @Override
        public void drawImage(PDImage image) {
            Matrix ctm = getGraphicsState().getCurrentTransformationMatrix();
            double x = ctm.getTranslateX();
            double y = ctm.getTranslateY();
            addVisible(images, area(List.of(visible(x, y), visible(x + ctm.getScalingFactorX(), y + ctm.getScalingFactorY()))));
        }

        /**
         * Нарисованное, видимое хотя бы частью — внутри текущей обрезки ({@code W n}), — учитывается целиком, как
         * нарисовано; целиком за обрезкой (или срезанное ею до линии без ширины или высоты) — не учитывается: его на
         * странице не видно (§121, Dynowski стр. 62 и 69 — продолжение серой врезки с прошлой страницы нарисовано
         * прямоугольником выше страницы, за обрезкой поля текста, и склеивалось с врезкой в рисунок). Видимое не
         * обрезается: фон больше страницы, обрезанный до поля текста, перестал бы быть фоном
         * ({@link #BACKGROUND_SHARE}) и вошёл бы в таблицы (Boyarsky 830, Pluta — первая регрессия §121).
         *
         * @param target список нарисованного
         * @param part   рамка нарисованного на видимой странице
         */
        private void addVisible(List<Area> target, Area part) {
            if (seenPart(part) != null) {
                target.add(part);
            }
        }

        /** @return часть нарисованного внутри рамки обрезки или {@code null} — её не видно ({@link #addVisible}) */
        private Area seenPart(Area part) {
            java.awt.geom.Rectangle2D clip = getGraphicsState().getCurrentClippingPath().getBounds2D();
            Area bounds = area(List.of(visible(clip.getMinX(), clip.getMinY()), visible(clip.getMaxX(), clip.getMaxY())));
            float x0 = Math.max(part.x0(), bounds.x0());
            float top = Math.max(part.top(), bounds.top());
            float x1 = Math.min(part.x1(), bounds.x1());
            float bottom = Math.min(part.bottom(), bounds.bottom());
            boolean hidden = x1 - x0 < 0 || bottom - top < 0
                    || x1 == x0 && part.width() > 0 || bottom == top && part.height() > 0;
            return hidden ? null : new Area(x0, top, x1, bottom);
        }

        /**
         * @return точка страницы (отсчёт от левого нижнего угла, без поворота) на видимой странице: отсчёт от левого
         *         верхнего угла, страница повёрнута по часовой стрелке на {@code /Rotate}
         */
        private Point2D.Float visible(double x, double y) {
            float right = (float) (x - box.getLowerLeftX());
            float up = (float) (y - box.getLowerLeftY());
            return switch (rotation) {
                case QUARTER -> new Point2D.Float(up, right);
                case 2 * QUARTER -> new Point2D.Float(box.getWidth() - right, up);
                case 3 * QUARTER -> new Point2D.Float(box.getHeight() - up, box.getWidth() - right);
                default -> new Point2D.Float(right, box.getHeight() - up);
            };
        }

        private static Area area(List<Point2D.Float> points) {
            return new Area((float) points.stream().mapToDouble(point -> point.x).min().orElse(0),
                    (float) points.stream().mapToDouble(point -> point.y).min().orElse(0),
                    (float) points.stream().mapToDouble(point -> point.x).max().orElse(0),
                    (float) points.stream().mapToDouble(point -> point.y).max().orElse(0));
        }

        @Override
        public void clip(int windingRule) {
            float width = rotation % (2 * QUARTER) == 0 ? box.getWidth() : box.getHeight();
            float height = rotation % (2 * QUARTER) == 0 ? box.getHeight() : box.getWidth();
            pendingRectangles.removeIf(rectangle -> rectangle.width() > LAYOUT_CLIP_SHARE * width
                    && rectangle.height() > LAYOUT_CLIP_SHARE * height);
            paintRectangles();
            // Обрезка действует до восстановления состояния (Q): дальше видно только внутри неё (§121).
            path.setWindingRule(windingRule);
            getGraphicsState().intersectClippingPath(path);
        }

        @Override
        public void moveTo(float x, float y) {
            current.setLocation(x, y);
            path.moveTo(x, y);
            extend(area(List.of(visible(x, y))));
        }

        @Override
        public void lineTo(float x, float y) {
            // Точки пути PDFBox передаёт уже в координатах страницы (с учётом CTM), как и в appendRectangle; линейка
            // горизонтальна на видимой странице.
            Point2D.Float from = visible(current.x, current.y);
            Point2D.Float to = visible(x, y);
            if (Math.abs(from.y - to.y) < 1 && Math.abs(from.x - to.x) > 1) {
                pending.add(area(List.of(from, new Point2D.Float(to.x, from.y))));
            }
            extend(area(List.of(from, to)));
            startIfEmpty();
            path.lineTo(x, y);
            current.setLocation(x, y);
        }

        @Override
        public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
            extend(area(List.of(visible(current.x, current.y), visible(x1, y1), visible(x2, y2), visible(x3, y3))));
            startIfEmpty();
            path.curveTo(x1, y1, x2, y2, x3, y3);
            current.setLocation(x3, y3);
        }

        /** Путь без начальной точки (испорченный PDF: линия без {@code m}) — начинается с текущей точки. */
        private void startIfEmpty() {
            if (path.getCurrentPoint() == null) {
                path.moveTo(current.x, current.y);
            }
        }

        @Override
        public Point2D getCurrentPoint() {
            return current;
        }

        @Override
        public void closePath() {
            if (path.getCurrentPoint() != null) {
                path.closePath();
            }
        }

        @Override
        public void endPath() {
            pending.clear();
            pendingRectangles.clear();
            pathBox = null;
            path.reset();
        }

        @Override
        public void strokePath() {
            pending.forEach(segment -> addVisible(segments, segment));
            pending.clear();
            paintRectangles();
            painted();
            path.reset();
        }

        @Override
        public void fillPath(int windingRule) {
            pending.clear();
            paintRectangles();
            painted();
            path.reset();
        }

        @Override
        public void fillAndStrokePath(int windingRule) {
            strokePath();
        }

        @Override
        public void shadingFill(COSName shadingName) {
        }
    }
}
