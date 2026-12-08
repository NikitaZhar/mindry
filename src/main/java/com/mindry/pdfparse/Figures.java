package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Рисунки страницы (§157): картинки, которые больше значка. Картинка не уже {@link #MIN_WIDTH_SHARE} ширины и не ниже
 * {@link #MIN_HEIGHT_SHARE} высоты страницы — рисунок; меньше — значок (ссылка Boyarsky 830 — 14 × 16 пунктов), больше
 * {@link #BACKGROUND_SHARE} площади страницы — фон или скан страницы. Касающиеся картинки (рисунок кусками) — один
 * рисунок. Рисунок в таблице — часть таблицы ({@link Tables}). Надписи поверх рисунка в текст не идут (в Boyarsky 830 и
 * Mughal их нет — проверено pdfplumber). Проба [pdfplumber]: Boyarsky 830 — 148 рисунков, Mughal — ≈154 (каждая
 * вторая страница — 77), фон — 3 картинки.
 */
final class Figures {

    private static final float MIN_WIDTH_SHARE = 0.15f;
    private static final float MIN_HEIGHT_SHARE = 0.05f;
    private static final float BACKGROUND_SHARE = 0.6f;
    /** Картинки ближе стольких пунктов — один рисунок. */
    private static final float TOUCH = 2;
    /** Цитата пометки — строка не дальше стольких её размеров под рисунком (подпись) или над ним. */
    private static final float QUOTE_DISTANCE_SIZES = 3;

    private Figures() {
    }

    /**
     * @param images рамки картинок страницы ({@link MarkReader})
     * @param lines  строки страницы без букв таблиц и рисунков
     * @param tables таблицы страницы ({@link Tables})
     * @param width  ширина видимой страницы
     * @param height высота видимой страницы
     * @return рисунки страницы сверху вниз; цитата — ближайшая строка под рисунком или над ним, иначе пусто
     */
    static List<Artifact> find(List<Area> images, List<TextLine> lines, List<Artifact> tables, float width,
                               float height) {
        List<Area> figures = new ArrayList<>();
        for (Area image : images) {
            if (image.width() < MIN_WIDTH_SHARE * width || image.height() < MIN_HEIGHT_SHARE * height
                    || image.width() * image.height() > BACKGROUND_SHARE * width * height
                    || tables.stream().anyMatch(table -> table.area().touches(image, 0))) {
                continue;
            }
            Area merged = image;
            for (int index = figures.size() - 1; index >= 0; index--) {
                if (figures.get(index).touches(merged, TOUCH)) {
                    merged = merged.union(figures.remove(index));
                }
            }
            figures.add(merged);
        }
        return figures.stream().sorted(Comparator.comparingDouble(Area::top))
                .map(figure -> new Artifact(Artifact.FIGURE, figure, quote(figure, lines))).toList();
    }

    /** @return ближайшая строка под рисунком (подпись) или над ним — не дальше {@link #QUOTE_DISTANCE_SIZES} размеров */
    private static String quote(Area figure, List<TextLine> lines) {
        TextLine best = null;
        float distance = Float.MAX_VALUE;
        for (TextLine line : lines) {
            float gap = line.top() >= figure.bottom() ? line.top() - figure.bottom()
                    : figure.top() >= line.bottom() ? figure.top() - line.bottom() : Float.MAX_VALUE;
            float size = line.glyphs().getFirst().size();
            if (gap <= QUOTE_DISTANCE_SIZES * size && gap < distance && line.right() > figure.x0()
                    && line.left() < figure.x1()) {
                best = line;
                distance = gap;
            }
        }
        return best == null ? "" : Tables.quote(List.of(best));
    }
}
