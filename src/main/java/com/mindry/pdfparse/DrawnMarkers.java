package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Нарисованные маркеры пунктов (§149): Boyarsky 830 рисует маркер залитым кружком (4,0 и 3,7 пункта) или квадратиком
 * (4,5 и 3,5), вложенный пункт — незалитым кружком, а не набирает его буквой. Такой фигуре перед строкой ставится знак
 * «•» — дальше строка разбирается как пункт со знаком ({@link ListMarker}). Пороги — доли размера текста строки
 * ({@link TextLine#textSize}): фигура почти квадратная, от {@link #MIN_SHARE} до {@link #MAX_SHARE} размера, её середина
 * — на высоте строчных букв строки (не выше {@link #MIDDLE_SHARE} размера над линией строки), стоит левее начала
 * строки не дальше {@link #GAP_SHARE} размера (Boyarsky: 8–9,5 пункта при тексте 13,2–15,0). Mughal маркер набирает —
 * у её строк таких фигур нет.
 */
final class DrawnMarkers {

    private static final float MIN_SHARE = 0.15f;
    private static final float MAX_SHARE = 0.5f;
    /** Ширина и высота фигуры различаются не больше чем на эту долю большей — кружок или квадрат, не черта. */
    private static final float SQUARE_SHARE = 0.3f;
    private static final float MIDDLE_SHARE = 0.8f;
    private static final float GAP_SHARE = 1;
    private static final String BULLET = "•";

    private DrawnMarkers() {
    }

    /**
     * @param lines  строки страницы ({@link TextLine#of})
     * @param shapes рамки нарисованного на странице ({@link MarkReader})
     * @return строки страницы; у строки с нарисованным маркером впереди — знак «•» на месте маркера и пробел после него
     */
    static List<TextLine> attach(List<TextLine> lines, List<Area> shapes) {
        List<TextLine> marked = new ArrayList<>();
        for (TextLine line : lines) {
            marked.add(marker(line, shapes).map(mark -> withBullet(line, mark)).orElse(line));
        }
        return marked;
    }

    /** @return ближайшая к началу строки фигура-маркер ({@link DrawnMarkers}); нет — пусто */
    private static Optional<Area> marker(TextLine line, List<Area> shapes) {
        float size = line.textSize();
        if (size == 0) {
            return Optional.empty();
        }
        return shapes.stream().filter(shape -> {
            float big = Math.max(shape.width(), shape.height());
            float middle = (shape.top() + shape.bottom()) / 2;
            return big >= MIN_SHARE * size && big <= MAX_SHARE * size
                    && Math.abs(shape.width() - shape.height()) <= SQUARE_SHARE * big
                    && middle <= line.bottom() && middle >= line.bottom() - MIDDLE_SHARE * size
                    && shape.x1() <= line.left() && line.left() - shape.x1() <= GAP_SHARE * size;
        }).max(Comparator.comparingDouble(Area::x1));
    }

    /** @return строка со знаком «•» на месте маркера и пробелом между ним и строкой */
    private static TextLine withBullet(TextLine line, Area mark) {
        Glyph first = line.glyphs().stream().filter(glyph -> !Fonts.isMono(glyph.font())).findFirst()
                .orElse(line.glyphs().getFirst());
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.add(new Glyph(BULLET, mark, line.textSize(), first.font()));
        glyphs.addAll(line.glyphs());
        List<Area> spaces = new ArrayList<>(line.spaces());
        spaces.add(new Area(mark.x1(), mark.top(), line.left(), mark.bottom()));
        return new TextLine(glyphs, spaces, line.bottom());
    }
}
