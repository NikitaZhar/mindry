package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Рисунки страницы (§157): картинка больше значка; значок, фон страницы и картинка в таблице — нет. */
class FiguresTest {

    private static final float WIDTH = 612;
    private static final float HEIGHT = 792;
    /** Подпись рисунка — своим шрифтом (Lauret: FranklinGothic-Demi 8). */
    private static final String CAPTION_FONT = "FranklinGothic-Demi";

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

    /** Схема Lauret (§178): блоки и стрелки, касающиеся друг друга; короткие надписи; под схемой — «Figure 1.2 …». */
    private static final List<Area> DIAGRAM = List.of(new Area(100, 100, 250, 160), new Area(250, 128, 350, 132),
            new Area(350, 100, 500, 160));

    @Test
    void drawnDiagramWithCaptionIsFigure() {
        List<TextLine> lines = List.of(Lines.body("Consumer", 120, 135), Lines.body("Provider", 370, 135),
                Lines.line("Figure 1.2 A web API", 100, 180, CAPTION_FONT, 8),
                Lines.body("Text under the figure.", 100, 400), Lines.body("Second line of the text.", 100, 421));

        assertThat(Figures.drawn(DIAGRAM, lines, List.of(), WIDTH, HEIGHT)).containsExactly(
                new Artifact(Artifact.FIGURE, new Area(100, 100, 500, 160), "Figure 1.2 A web API"));
    }

    /** Строка абзаца «Figure 1.2 shows a call…» (Lauret) — основным стилем страницы — не подпись. */
    @Test
    void bodyLineStartingWithFigureIsNotCaption() {
        List<TextLine> lines = List.of(Lines.body("Consumer", 120, 135), Lines.body("Provider", 370, 135),
                Lines.body("Figure 1.2 shows a call", 100, 180), Lines.body("Text under the figure.", 100, 400));

        assertThat(Figures.drawn(DIAGRAM, lines, List.of(), WIDTH, HEIGHT)).isEmpty();
    }

    /** Без подписи — врезка или схема, не различить: текст остаётся текстом. */
    @Test
    void drawnFrameWithoutCaptionIsNotFigure() {
        List<TextLine> lines = List.of(Lines.body("Consumer", 120, 135), Lines.body("Provider", 370, 135),
                Lines.body("Text under the frame.", 100, 400));

        assertThat(Figures.drawn(DIAGRAM, lines, List.of(), WIDTH, HEIGHT)).isEmpty();
    }

    /** Врезка с абзацем рядом с подписью рисунка (Boyarsky 830, стр. 196) — не схема. */
    @Test
    void framedProseNearCaptionIsNotFigure() {
        List<Area> frame = List.of(new Area(70, 100, 540, 101), new Area(70, 199, 540, 200), new Area(70, 100, 71, 200),
                new Area(539, 100, 540, 200));
        String prose = "While possible it is a bad idea to reassign a pattern variable in code ok";
        List<TextLine> lines = List.of(Lines.body(prose, 80, 130), Lines.body(prose, 80, 150),
                Lines.line("Figure 3.4 Pattern matching", 80, 220, CAPTION_FONT, 8));

        assertThat(Figures.drawn(frame, lines, List.of(), WIDTH, HEIGHT)).isEmpty();
    }
}
