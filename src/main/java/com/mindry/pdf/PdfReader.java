package com.mindry.pdf;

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
            List<PdfPage> pages = new ArrayList<>();
            for (int number = from; number <= last; number++) {
                pages.add(page(document, renderer, number));
            }
            log.info("pdf read pages={}-{}", from, last);
            return pages;
        } catch (IOException unreadable) {
            throw new PdfException("Файл не читается как PDF: " + unreadable.getMessage(), unreadable);
        }
    }

    private PdfPage page(PDDocument document, PDFRenderer renderer, int number) throws IOException {
        PDPage page = document.getPage(number - 1);
        PDRectangle box = page.getCropBox();
        Shapes shapes = new Shapes(page, box);
        shapes.processPage(page);
        List<Glyph> glyphs = glyphs(document, number);
        List<Area> tables = tables(glyphs, shapes, box);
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
        for (Area image : shapes.images) {
            if (image.width() >= MIN_FIGURE && image.height() >= MIN_FIGURE && tables.stream().noneMatch(t -> t.touches(image, 0))) {
                rendered = rendered == null ? renderer.renderImageWithDPI(number - 1, imageDpi, ImageType.RGB) : rendered;
                figures.add(new Figure(image, crop(rendered, image), ""));
            }
        }
        return new PdfPage(text, figures, box.getHeight());
    }

    /** Таблицы по рамкам ячеек и по линейкам под подписью, в которых хватает текста и нет листинга кода. */
    private static List<Area> tables(List<Glyph> glyphs, Shapes shapes, PDRectangle box) {
        List<Area> tables = new ArrayList<>(Tables.find(shapes.rectangles, box.getWidth(), box.getHeight()).stream()
                .filter(table -> Tables.isTable(inside(glyphs, table))).toList());
        for (PdfMarkdown.Line line : PdfMarkdown.lines(glyphs)) {
            Glyph first = line.glyphs().stream().filter(glyph -> !glyph.text().isBlank()).findFirst().orElse(null);
            boolean caption = first != null && TABLE_CAPTION.matcher(PdfMarkdown.plain(line)).find()
                    && !PdfMarkdown.kind(first.font()).equals(PdfMarkdown.TEXT_KIND);
            if (!caption) {
                continue;
            }
            Area table = Tables.underCaption(line.bottom(), shapes.segments, box.getWidth(), box.getHeight());
            if (table != null && tables.stream().noneMatch(other -> other.touches(table, 0)) && Tables.isTable(inside(glyphs, table))) {
                tables.add(table);
            }
        }
        return tables;
    }

    private static List<Glyph> inside(List<Glyph> glyphs, Area area) {
        return glyphs.stream().filter(glyph -> contains(area, glyph)).toList();
    }

    private static boolean contains(Area area, Glyph glyph) {
        Area letter = glyph.area();
        return area.contains((letter.x0() + letter.x1()) / 2, (letter.top() + letter.bottom()) / 2);
    }

    private static List<Glyph> glyphs(PDDocument document, int number) throws IOException {
        GlyphCollector collector = new GlyphCollector();
        collector.setStartPage(number);
        collector.setEndPage(number);
        collector.getText(document);
        return collector.glyphs;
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
        float scale = imageDpi / POINTS_PER_INCH;
        int x = Math.max(0, Math.round((area.x0() - CROP_MARGIN) * scale));
        int y = Math.max(0, Math.round((area.top() - CROP_MARGIN) * scale));
        int width = Math.min(page.getWidth() - x, Math.round((area.width() + 2 * CROP_MARGIN) * scale));
        int height = Math.min(page.getHeight() - y, Math.round((area.height() + 2 * CROP_MARGIN) * scale));
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(page.getSubimage(x, y, Math.max(1, width), Math.max(1, height)), "png", png);
        return png.toByteArray();
    }

    /** Буквы страницы с местом и шрифтом: PDFTextStripper отдаёт каждую букву в {@code processTextPosition}. */
    private static final class GlyphCollector extends PDFTextStripper {

        private final List<Glyph> glyphs = new ArrayList<>();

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
            glyphs.add(new Glyph(position.getUnicode(), area, position.getFontSizeInPt(), font));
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
