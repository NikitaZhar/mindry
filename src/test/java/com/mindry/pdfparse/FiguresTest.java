package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Рисунки страницы (§157): картинка больше значка; значок, фон страницы и картинка в таблице — нет. */
class FiguresTest {

    private static final float WIDTH = 612;
    private static final float HEIGHT = 792;

    @Test
    void imageBiggerThanIconIsFigureQuotedByCaptionBelow() {
        // Boyarsky 830, стр. 142: рисунок 77–535 × 72–222, под ним подпись «FIGURE 2.1 Java operation»; значок ссылки
        // 14 × 16; две половины одного рисунка — один рисунок; белый фон страницы — не рисунок.
        List<TextLine> lines = List.of(Lines.body("FIGURE 2.1 Java operation", 77, 245),
                Lines.body("Far below the figure.", 77, 400));
        List<Area> images = List.of(new Area(0, 0, 612, 792), new Area(104, 257 + 300, 118, 273 + 300),
                new Area(77, 72, 300, 222), new Area(300, 72, 535, 222));

        assertThat(Figures.find(images, lines, List.of(), WIDTH, HEIGHT)).containsExactly(
                new Artifact(Artifact.FIGURE, new Area(77, 72, 535, 222), "FIGURE 2.1 Java operation"));
    }

    @Test
    void figureInsideTableIsPartOfTableAndLonelyFigureHasEmptyQuote() {
        Artifact table = new Artifact(Artifact.TABLE, new Area(70, 300, 540, 500), "Method Description");
        List<Area> images = List.of(new Area(100, 320, 300, 420), new Area(77, 600, 535, 750));

        assertThat(Figures.find(images, List.of(), List.of(table), WIDTH, HEIGHT)).containsExactly(
                new Artifact(Artifact.FIGURE, new Area(77, 600, 535, 750), ""));
    }
}
