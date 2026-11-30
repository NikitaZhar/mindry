package com.mindry.pdf;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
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
    /** Рисунок меньше этого (пункты) — значок или маркер списка, не рисунок. */
    /** Глубже закладки не читаются: в книгах до 5, больше — испорченное (закольцованное) дерево. */
    private static final int MAX_BOOKMARK_DEPTH = 16;
    private static final float MIN_FIGURE = 40;
    /** Поле вокруг вырезки, пункты. */
    private static final float CROP_MARGIN = 3;
    private static final float POINTS_PER_INCH = 72;
    /** Приставка подмножества шрифта в PDF: {@code ABCDEF+SourceCodePro-Regular}. */
    private static final String SUBSET_PREFIX = "^[A-Z]{6}\\+";
    /** Подпись таблицы — строка с «Table N» / «TABLE N» жирным или курсивом. */
    private static final java.util.regex.Pattern TABLE_CAPTION = java.util.regex.Pattern.compile("^(TABLE|Table)\\s*\\d");
    /** Прямоугольник ниже этого (пункты) — линейка, а не ячейка. */
    private static final float RULE_HEIGHT = 2;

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
            java.util.Map<Integer, List<Bookmark>> bookmarks = new java.util.HashMap<>();
            if (document.getDocumentCatalog().getDocumentOutline() != null) {
                collectBookmarks(document, document.getDocumentCatalog().getDocumentOutline(), 1, bookmarks);
            }
            List<PdfPage> pages = new ArrayList<>();
            for (int number = from; number <= last; number++) {
                PdfPage read = page(document, renderer, number);
                pages.add(new PdfPage(read.glyphs(), read.figures(), read.height(), bookmarks.getOrDefault(number, List.of())));
            }
            log.info("pdf read pages={}-{}", from, last);
            return pages;
        } catch (IOException unreadable) {
            throw new PdfException("Файл не читается как PDF: " + unreadable.getMessage(), unreadable);
        }
    }

    /**
     * Закладки PDF (оглавление-закладки издательства) по страницам, на которые они ведут: обход дерева закладок,
     * глубина — от 1. Закладка без страницы (ведёт на действие, а не на место, на удалённую страницу или испорчена)
     * пропускается: испорченные закладки не мешают читать страницы. Глубже {@link #MAX_BOOKMARK_DEPTH} не обходится
     * (защита от закольцованного дерева).
     *
     * @param pages номер страницы (с 1) → закладки на ней по порядку дерева
     */
    private static void collectBookmarks(PDDocument document, PDOutlineNode node, int depth,
                                         java.util.Map<Integer, List<Bookmark>> pages) {
        if (depth > MAX_BOOKMARK_DEPTH) {
            return;
        }
        for (PDOutlineItem item : node.children()) {
            int index;
            try {
                PDPage target = item.findDestinationPage(document);
                index = target == null ? -1 : document.getPages().indexOf(target);
            } catch (IOException | RuntimeException broken) {
                index = -1;
            }
            if (index >= 0 && item.getTitle() != null) {
                pages.computeIfAbsent(index + 1, page -> new ArrayList<>()).add(new Bookmark(item.getTitle().strip(), depth));
            }
            collectBookmarks(document, item, depth + 1, pages);
        }
    }

    private PdfPage page(PDDocument document, PDFRenderer renderer, int number) throws IOException {
        PDPage page = document.getPage(number - 1);
        PDRectangle box = page.getCropBox();
        Shapes shapes = new Shapes(page, box);
        shapes.processPage(page);
        GlyphCollector collected = collect(document, number);
        List<Glyph> glyphs = collected.glyphs;
        List<Area> tables = tables(glyphs, shapes, box);
        // Повёрнутая таблица — картинкой; ложные «таблицы» из рамок её ячеек (в координатах страницы) — не нужны.
        Area turned = TurnedTable.area(collected.turned);
        if (turned != null) {
            tables.removeIf(table -> table.touches(turned, 0));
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
        List<Figure> figures = new ArrayList<>();
        BufferedImage rendered = null;
        for (int index = 0; index < tables.size(); index++) {
            rendered = rendered == null ? renderer.renderImageWithDPI(number - 1, imageDpi, ImageType.RGB) : rendered;
            figures.add(new Figure(tables.get(index), crop(rendered, tables.get(index)), plain(inTables.get(index))));
        }
        if (turned != null) {
            rendered = rendered == null ? renderer.renderImageWithDPI(number - 1, imageDpi, ImageType.RGB) : rendered;
            BufferedImage readable = rotate(cut(rendered, turned), TurnedTable.clockwiseTurns(collected.turned));
            figures.add(new Figure(turned, png(readable),
                    plain(collected.turned.stream().map(TurnedTable.Letter::glyph).toList())));
        }
        for (Area image : shapes.images) {
            if (image.width() >= MIN_FIGURE && image.height() >= MIN_FIGURE && tables.stream().noneMatch(t -> t.touches(image, 0))
                    && (turned == null || !turned.touches(image, 0))) {
                rendered = rendered == null ? renderer.renderImageWithDPI(number - 1, imageDpi, ImageType.RGB) : rendered;
                figures.add(new Figure(image, crop(rendered, image), ""));
            }
        }
        return new PdfPage(text, figures, box.getHeight());
    }

    /**
     * Таблицы по рамкам ячеек (продолженные вниз по линейкам строк — {@link Tables#extendDown}) и по линейкам под
     * подписью, в которых хватает текста и нет листинга кода.
     */
    private static List<Area> tables(List<Glyph> glyphs, Shapes shapes, PDRectangle box) {
        List<PdfMarkdown.Line> captions = PdfMarkdown.lines(glyphs).stream().filter(PdfReader::isTableCaption).toList();
        List<Area> tables = new ArrayList<>(Tables.find(shapes.rectangles, box.getWidth(), box.getHeight()).stream()
                .map(table -> Tables.extendDown(table, shapes.segments, box.getWidth(), box.getHeight(),
                        captionBelow(captions, table)))
                .filter(table -> Tables.isTable(inside(glyphs, table))).toList());
        // Шапка из 2–3 ячеек — таблица, только если под ней строки линейками (продолжение таблицы без подписи).
        for (Area header : Tables.headers(shapes.rectangles, box.getWidth(), box.getHeight())) {
            Area table = Tables.extendDown(header, shapes.segments, box.getWidth(), box.getHeight(), captionBelow(captions, header));
            if (!table.equals(header) && tables.stream().noneMatch(other -> other.touches(table, 0))
                    && Tables.isTable(inside(glyphs, table))) {
                tables.add(table);
            }
        }
        for (PdfMarkdown.Line line : captions) {
            Area table = Tables.underCaption(line.bottom(), shapes.segments, box.getWidth(), box.getHeight());
            if (table != null && tables.stream().noneMatch(other -> other.touches(table, 0)) && Tables.isTable(inside(glyphs, table))) {
                tables.add(table);
            }
        }
        return tables;
    }

    /** @return верх ближайшей подписи таблицы ниже области; {@link Float#MAX_VALUE} — ниже подписей нет */
    private static float captionBelow(List<PdfMarkdown.Line> captions, Area area) {
        return (float) captions.stream().mapToDouble(PdfMarkdown::top).filter(top -> top > area.bottom())
                .min().orElse(Float.MAX_VALUE);
    }

    /** @return строка — подпись таблицы: «Table N» / «TABLE N» не обычным шрифтом (жирным или курсивом) */
    private static boolean isTableCaption(PdfMarkdown.Line line) {
        Glyph first = line.glyphs().stream().filter(glyph -> !glyph.text().isBlank()).findFirst().orElse(null);
        return first != null && TABLE_CAPTION.matcher(PdfMarkdown.plain(line)).find()
                && !PdfMarkdown.kind(first.font()).equals(PdfMarkdown.TEXT_KIND);
    }

    private static List<Glyph> inside(List<Glyph> glyphs, Area area) {
        return glyphs.stream().filter(glyph -> contains(area, glyph)).toList();
    }

    private static boolean contains(Area area, Glyph glyph) {
        Area letter = glyph.area();
        return area.contains((letter.x0() + letter.x1()) / 2, (letter.top() + letter.bottom()) / 2);
    }

    /** @return буквы страницы: обычные и повёрнутые ({@link TurnedTable}) — отдельно */
    private static GlyphCollector collect(PDDocument document, int number) throws IOException {
        GlyphCollector collector = new GlyphCollector();
        collector.setStartPage(number);
        collector.setEndPage(number);
        collector.getText(document);
        return collector;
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

    /** @return часть картинки страницы под областью, с полем {@link #CROP_MARGIN} */
    private BufferedImage cut(BufferedImage page, Area area) {
        float scale = imageDpi / POINTS_PER_INCH;
        int x = Math.max(0, Math.round((area.x0() - CROP_MARGIN) * scale));
        int y = Math.max(0, Math.round((area.top() - CROP_MARGIN) * scale));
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
     * Повёрнутые буквы ({@code getDir()} не 0) — отдельно, с началом буквы на странице ({@code getX}, {@code getY} —
     * отсчёт от левого верхнего угла): из них складывается повёрнутая таблица ({@link TurnedTable}).
     */
    private static final class GlyphCollector extends PDFTextStripper {

        private final List<Glyph> glyphs = new ArrayList<>();
        private final List<TurnedTable.Letter> turned = new ArrayList<>();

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
            int dir = Math.round(position.getDir());
            if (dir == TurnedTable.UPRIGHT) {
                glyphs.add(glyph);
            } else {
                turned.add(new TurnedTable.Letter(glyph, position.getX(), position.getY(), dir));
            }
        }
    }

    /**
     * Рисунки, прямоугольники и горизонтальные линейки страницы. PDFGraphicsStreamEngine сообщает о каждой фигуре
     * в координатах страницы (отсчёт от левого нижнего угла); здесь они переводятся в отсчёт от левого верхнего.
     * Линейка — горизонтальный отрезок пути, который рисуется линией ({@code strokePath}), или прямоугольник ниже
     * {@link #RULE_HEIGHT}. Остальные операции рисования не нужны.
     */
    private static final class Shapes extends PDFGraphicsStreamEngine {

        private final PDRectangle box;
        private final List<Area> rectangles = new ArrayList<>();
        private final List<Area> images = new ArrayList<>();
        private final List<Area> segments = new ArrayList<>();
        /** Горизонтальные отрезки текущего пути — станут линейками, если путь рисуется линией. */
        private final List<Area> pending = new ArrayList<>();
        private final Point2D.Float current = new Point2D.Float();

        Shapes(PDPage page, PDRectangle box) {
            super(page);
            this.box = box;
        }

        @Override
        public void appendRectangle(Point2D p0, Point2D p1, Point2D p2, Point2D p3) {
            double minX = Math.min(Math.min(p0.getX(), p1.getX()), Math.min(p2.getX(), p3.getX()));
            double maxX = Math.max(Math.max(p0.getX(), p1.getX()), Math.max(p2.getX(), p3.getX()));
            double minY = Math.min(Math.min(p0.getY(), p1.getY()), Math.min(p2.getY(), p3.getY()));
            double maxY = Math.max(Math.max(p0.getY(), p1.getY()), Math.max(p2.getY(), p3.getY()));
            Area rectangle = area(minX, minY, maxX, maxY);
            if (rectangle.height() < RULE_HEIGHT) {
                segments.add(rectangle);
            } else {
                rectangles.add(rectangle);
            }
        }

        @Override
        public void drawImage(PDImage image) {
            Matrix ctm = getGraphicsState().getCurrentTransformationMatrix();
            double x = ctm.getTranslateX();
            double y = ctm.getTranslateY();
            images.add(area(x, y, x + ctm.getScalingFactorX(), y + ctm.getScalingFactorY()));
        }

        private Area area(double minX, double minY, double maxX, double maxY) {
            float left = box.getLowerLeftX();
            float upper = box.getUpperRightY();
            return new Area((float) (minX - left), (float) (upper - maxY), (float) (maxX - left), (float) (upper - minY));
        }

        @Override
        public void clip(int windingRule) {
        }

        @Override
        public void moveTo(float x, float y) {
            current.setLocation(x, y);
        }

        @Override
        public void lineTo(float x, float y) {
            // Точки пути PDFBox передаёт уже в координатах страницы (с учётом CTM), как и в appendRectangle.
            if (Math.abs(current.y - y) < 1 && Math.abs(current.x - x) > 1) {
                pending.add(area(Math.min(current.x, x), y, Math.max(current.x, x), y));
            }
            current.setLocation(x, y);
        }

        @Override
        public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
            current.setLocation(x3, y3);
        }

        @Override
        public Point2D getCurrentPoint() {
            return current;
        }

        @Override
        public void closePath() {
        }

        @Override
        public void endPath() {
            pending.clear();
        }

        @Override
        public void strokePath() {
            segments.addAll(pending);
            pending.clear();
        }

        @Override
        public void fillPath(int windingRule) {
            pending.clear();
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
