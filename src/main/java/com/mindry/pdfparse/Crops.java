package com.mindry.pdfparse;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

/**
 * Картинка артефакта (§175): его область, вырезанная из картинки страницы, с полем {@link #MARGIN} — как у нынешнего
 * разбора ({@code PdfReader.cut}): под пометкой «проверить» видно, что там в книге (решение владельца 10.12, §170).
 */
final class Crops {

    /** Поле вокруг области, пункты. */
    private static final float MARGIN = 3;
    private static final float POINTS_PER_INCH = 72;

    private Crops() {
    }

    /**
     * @param page картинка видимой страницы ({@code PDFRenderer}: обрезка и {@code /Rotate} учтены, как у букв)
     * @param area область в пунктах от левого верхнего угла видимой страницы
     * @param dpi   разрешение картинки страницы
     * @param turns четверти оборота по часовой стрелке, чтобы текст читался (повёрнутая таблица, §179); 0 — без поворота
     * @return вырезка PNG; область за краем страницы прижимается к краю
     * @throws IOException если PNG не записался
     */
    static byte[] png(BufferedImage page, Area area, float dpi, int turns) throws IOException {
        float scale = dpi / POINTS_PER_INCH;
        int x = Math.clamp(Math.round((area.x0() - MARGIN) * scale), 0, page.getWidth() - 1);
        int y = Math.clamp(Math.round((area.top() - MARGIN) * scale), 0, page.getHeight() - 1);
        int width = Math.min(page.getWidth() - x, Math.round((area.width() + 2 * MARGIN) * scale));
        int height = Math.min(page.getHeight() - y, Math.round((area.height() + 2 * MARGIN) * scale));
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(rotate(page.getSubimage(x, y, Math.max(1, width), Math.max(1, height)), turns), "png", png);
        return png.toByteArray();
    }

    /**
     * @return картинка, повёрнутая вокруг центра на {@code turns} четвертей по часовой стрелке (при нечётном числе ширина
     *         и высота меняются местами) — как у нынешнего разбора ({@code PdfReader.rotate})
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
}
