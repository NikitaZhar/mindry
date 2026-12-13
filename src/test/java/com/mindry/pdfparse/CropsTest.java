package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

/**
 * Картинка артефакта (§175, §179): область с полем 3 pt, прижатие к краю страницы, поворот для чтения. При 72 dpi
 * пункт — один пиксель.
 */
class CropsTest {

    private static final float DPI = 72;

    /** Страница 100 × 50: левая половина красная, правая белая. */
    private static BufferedImage page() {
        BufferedImage page = new BufferedImage(100, 50, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = page.createGraphics();
        canvas.setColor(Color.WHITE);
        canvas.fillRect(0, 0, 100, 50);
        canvas.setColor(Color.RED);
        canvas.fillRect(0, 0, 50, 50);
        canvas.dispose();
        return page;
    }

    private static BufferedImage read(byte[] png) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(png));
    }

    @Test
    void areaIsCutWithMargin() throws IOException {
        BufferedImage crop = read(Crops.png(page(), new Area(20, 10, 60, 30), DPI, 0));

        assertThat(crop.getWidth()).isEqualTo(46);
        assertThat(crop.getHeight()).isEqualTo(26);
    }

    @Test
    void areaBeyondPageEdgeIsPressedToEdge() throws IOException {
        BufferedImage crop = read(Crops.png(page(), new Area(-10, -10, 120, 70), DPI, 0));

        assertThat(crop.getWidth()).isEqualTo(100);
        assertThat(crop.getHeight()).isEqualTo(50);
    }

    @Test
    void quarterTurnClockwiseSwapsSidesAndMovesLeftToTop() throws IOException {
        BufferedImage crop = read(Crops.png(page(), new Area(3, 3, 97, 47), DPI, 1));

        assertThat(crop.getWidth()).isEqualTo(50);
        assertThat(crop.getHeight()).isEqualTo(100);
        assertThat(new Color(crop.getRGB(25, 10))).isEqualTo(Color.RED);
        assertThat(new Color(crop.getRGB(25, 90))).isEqualTo(Color.WHITE);
    }
}
