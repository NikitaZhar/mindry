package com.mindry.pdfparse;

/**
 * Прямоугольник на странице в пунктах (1/72 дюйма), отсчёт от левого верхнего угла страницы.
 *
 * @param x0     левый край
 * @param top    верхний край
 * @param x1     правый край
 * @param bottom нижний край
 */
public record Area(float x0, float top, float x1, float bottom) {

    /** @return точка {@code (x, y)} внутри прямоугольника */
    public boolean contains(float x, float y) {
        return x >= x0 && x <= x1 && y >= top && y <= bottom;
    }

    /** @return прямоугольники касаются или пересекаются с допуском {@code gap} */
    public boolean touches(Area other, float gap) {
        return other.x0 <= x1 + gap && other.x1 >= x0 - gap && other.top <= bottom + gap && other.bottom >= top - gap;
    }

    /** @return наименьший прямоугольник, содержащий оба */
    public Area union(Area other) {
        return new Area(Math.min(x0, other.x0), Math.min(top, other.top), Math.max(x1, other.x1),
                Math.max(bottom, other.bottom));
    }

    public float width() {
        return x1 - x0;
    }

    public float height() {
        return bottom - top;
    }
}
