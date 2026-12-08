package com.mindry.pdfparse;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.util.Matrix;

/**
 * Нарисованные фигуры страницы (§149): рамка каждого пути, который рисуется (заливкой или линией), на видимой странице
 * (с учётом {@code /Rotate}, отсчёт от левого верхнего угла, как у букв {@link GlyphReader}). Из них маленькие у начала
 * строки — маркеры пунктов ({@link DrawnMarkers}): Boyarsky 830 рисует маркер кружком или квадратиком, а не набирает.
 * Путь, который не рисуется (обрезка), не учитывается; заливки областей — тоже. Рамки картинок — отдельно
 * ({@link Drawing#images}, §157): из них рисунки ({@link Figures}).
 */
final class MarkReader extends PDFGraphicsStreamEngine {

    private static final int QUARTER = 90;

    private final PDRectangle box;
    private final int rotation;
    private final List<Area> shapes = new ArrayList<>();
    private final List<Area> images = new ArrayList<>();
    private final Point2D.Float current = new Point2D.Float();
    /** Рамка текущего пути; {@code null} — путь пуст. */
    private Area path;

    private MarkReader(PDPage page, int rotation) {
        super(page);
        this.box = page.getCropBox();
        this.rotation = rotation;
    }

    /**
     * Нарисованное на видимой странице.
     *
     * @param shapes рамки нарисованных путей
     * @param images рамки картинок
     */
    record Drawing(List<Area> shapes, List<Area> images) {
    }

    /**
     * @param page     страница
     * @param rotation поворот страницы в градусах по часовой стрелке, кратный 90
     * @return рамки нарисованных путей и картинок на видимой странице
     * @throws IOException если страница не читается
     */
    static Drawing read(PDPage page, int rotation) throws IOException {
        MarkReader reader = new MarkReader(page, rotation);
        reader.processPage(page);
        return new Drawing(List.copyOf(reader.shapes), List.copyOf(reader.images));
    }

    @Override
    public void appendRectangle(Point2D p0, Point2D p1, Point2D p2, Point2D p3) {
        for (Point2D point : List.of(p0, p1, p2, p3)) {
            extend(point.getX(), point.getY());
        }
    }

    @Override
    public void moveTo(float x, float y) {
        current.setLocation(x, y);
        extend(x, y);
    }

    @Override
    public void lineTo(float x, float y) {
        current.setLocation(x, y);
        extend(x, y);
    }

    @Override
    public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
        extend(x1, y1);
        extend(x2, y2);
        extend(x3, y3);
        current.setLocation(x3, y3);
    }

    @Override
    public Point2D getCurrentPoint() {
        return current;
    }

    @Override
    public void closePath() {
        // Рамка пути от замыкания не меняется.
    }

    @Override
    public void endPath() {
        path = null;
    }

    @Override
    public void strokePath() {
        painted();
    }

    @Override
    public void fillPath(int windingRule) {
        painted();
    }

    @Override
    public void fillAndStrokePath(int windingRule) {
        painted();
    }

    @Override
    public void clip(int windingRule) {
        // Обрезка не рисует; путь отбросит endPath.
    }

    /** Картинка рисуется в единичный квадрат, перенесённый матрицей: её рамка — рамка четырёх углов квадрата. */
    @Override
    public void drawImage(PDImage image) {
        Matrix matrix = getGraphicsState().getCurrentTransformationMatrix();
        Area saved = path;
        path = null;
        for (Point2D.Float corner : List.of(matrix.transformPoint(0, 0), matrix.transformPoint(1, 0),
                matrix.transformPoint(0, 1), matrix.transformPoint(1, 1))) {
            extend(corner.x, corner.y);
        }
        images.add(path);
        path = saved;
    }

    @Override
    public void shadingFill(COSName shadingName) {
        // Заливка области — не маркер.
    }

    private void painted() {
        if (path != null) {
            shapes.add(path);
        }
        path = null;
    }

    /** Точка пути (координаты страницы, отсчёт от левого нижнего угла) — в рамку пути на видимой странице. */
    private void extend(double x, double y) {
        float right = (float) (x - box.getLowerLeftX());
        float up = (float) (y - box.getLowerLeftY());
        Point2D.Float point = switch (rotation) {
            case QUARTER -> new Point2D.Float(up, right);
            case 2 * QUARTER -> new Point2D.Float(box.getWidth() - right, up);
            case 3 * QUARTER -> new Point2D.Float(box.getHeight() - up, box.getWidth() - right);
            default -> new Point2D.Float(right, box.getHeight() - up);
        };
        Area dot = new Area(point.x, point.y, point.x, point.y);
        path = path == null ? dot : path.union(dot);
    }
}
