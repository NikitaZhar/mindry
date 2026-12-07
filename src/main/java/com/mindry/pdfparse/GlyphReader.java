package com.mindry.pdfparse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * Буквы страницы PDF с местом и шрифтом (Apache PDFBox): {@link PDFTextStripper} отдаёт каждую букву в
 * {@code processTextPosition}. Направление буквы — как она видна: {@code getDir()} (по матрице текста) минус поворот
 * страницы ({@code /Rotate}, по часовой стрелке). Прямые буквы идут в текст: у них {@code getDir()} равно повороту
 * страницы, и их место по направлению текста ({@code getXDirAdj}, {@code getYDirAdj}) — место на видимой странице.
 * Повёрнутые на видимой странице — отдельно, с началом буквы на видимой странице ({@code getX}, {@code getY} — с учётом
 * поворота страницы, отсчёт от левого верхнего угла). Размер буквы — размер шрифта в состоянии текста, целым числом
 * ({@code getFontSizeInPt}: без матрицы страницы, так его берёт нынешний разбор {@code com.mindry.pdf}) или размер,
 * которым буква видна на странице ({@code getYScale}: матрица отрисовки — новый разбор, §147: Boyarsky 830 — главы
 * свёрстаны разным размером, а размер шрифта в состоянии текста у всех 20).
 */
public final class GlyphReader extends PDFTextStripper {

    /** Направление обычного текста ({@code TextPosition.getDir()}): слева направо. */
    public static final int UPRIGHT = 0;
    private static final int FULL_TURN = 360;
    /** Приставка подмножества шрифта в PDF («ABCDEF+PT-Serif») — не часть имени. */
    private static final String SUBSET_PREFIX = "^[A-Z]{6}\\+";

    private final int rotation;
    private final boolean rendered;
    private final List<Glyph> upright = new ArrayList<>();
    private final List<TurnedGlyph> turned = new ArrayList<>();

    private GlyphReader(int rotation, boolean rendered) {
        this.rotation = rotation;
        this.rendered = rendered;
    }

    /**
     * @param document открытый файл PDF
     * @param number   номер страницы, с 1
     * @param rotation поворот страницы в градусах по часовой стрелке, кратный 90
     * @return буквы страницы: прямые и повёрнутые — отдельно
     * @throws IOException если страница не читается
     */
    public static PageGlyphs read(PDDocument document, int number, int rotation) throws IOException {
        return read(document, number, rotation, false);
    }

    /**
     * @param document открытый файл PDF
     * @param number   номер страницы, с 1
     * @param rotation поворот страницы в градусах по часовой стрелке, кратный 90
     * @param rendered размер буквы — каким она видна на странице; иначе — размер шрифта в состоянии текста
     * @return буквы страницы: прямые и повёрнутые — отдельно
     * @throws IOException если страница не читается
     */
    public static PageGlyphs read(PDDocument document, int number, int rotation, boolean rendered) throws IOException {
        GlyphReader reader = new GlyphReader(rotation, rendered);
        reader.setStartPage(number);
        reader.setEndPage(number);
        reader.getText(document);
        return new PageGlyphs(List.copyOf(reader.upright), List.copyOf(reader.turned));
    }

    @Override
    protected void processTextPosition(TextPosition position) {
        if (position.getUnicode() == null || position.getUnicode().isEmpty()) {
            return;
        }
        // Верх буквы — линия строки минус размер шрифта: высота самой буквы (getHeightDir) меньше и разная у букв.
        float size = rendered ? position.getYScale() : position.getFontSizeInPt();
        float top = position.getYDirAdj() - size;
        Area area = new Area(position.getXDirAdj(), top, position.getXDirAdj() + position.getWidthDirAdj(),
                position.getYDirAdj());
        String font = position.getFont() == null || position.getFont().getName() == null
                ? "" : position.getFont().getName().replaceFirst(SUBSET_PREFIX, "");
        Glyph glyph = new Glyph(position.getUnicode(), area, size, font);
        int dir = Math.floorMod(Math.round(position.getDir()) - rotation, FULL_TURN);
        if (dir == UPRIGHT) {
            upright.add(glyph);
        } else {
            turned.add(new TurnedGlyph(glyph, position.getX(), position.getY(), dir));
        }
    }
}
