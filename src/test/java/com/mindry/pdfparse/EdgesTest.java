package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Колонтитул по месту и стилю (§174): самая верхняя строка у края, не основным стилем страницы. */
class EdgesTest {

    private static final float HEIGHT = 666;
    private static final String HEAD = "NewBaskerville-BoldItalic";

    @Test
    void topLineInOwnStyleIsStyleKeyButBodyLineIsNot() {
        TextLine head = Lines.line("1.3 When to design web APIs? 11", 66, 36, HEAD, 9);
        List<TextLine> lines = List.of(head, Lines.body("You will create more private APIs", 102, 76),
                Lines.body("than for others and far fewer", 102, 89), Lines.body("for partners or public use.", 102, 102));

        assertThat(Edges.styleKey(head, lines, HEIGHT)).isEqualTo("верх-стиль:" + HEAD + "|9.0");
        assertThat(Edges.styleKey(lines.get(1), lines, HEIGHT)).isNull();
    }

    /** Глава, свёрстанная другим размером (Boyarsky 830, §147): первая строка текста — основной стиль страницы. */
    @Test
    void topLineInPageBodyStyleIsNotStyleKey() {
        List<TextLine> lines = List.of(Lines.line("First line of the page", 102, 40, Lines.SERIF, 9.5f),
                Lines.line("second line of the same text", 102, 53, Lines.SERIF, 9.5f),
                Lines.line("third line of the same text", 102, 66, Lines.SERIF, 9.5f));

        assertThat(Edges.styleKey(lines.getFirst(), lines, HEIGHT)).isNull();
    }
}
