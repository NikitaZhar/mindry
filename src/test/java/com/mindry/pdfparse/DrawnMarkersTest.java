package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Нарисованные маркеры пунктов (§149): фигура у начала строки — знак «•»; крупная, черта, далёкая — нет. */
class DrawnMarkersTest {

    private static final float SPACE = 3;

    @Test
    void smallRoundShapeBeforeLineBecomesBulletOthersDoNot() {
        // Boyarsky 830: кружок 4 пункта в 10 пунктах слева от строки, середина — на высоте строчных букв.
        TextLine marked = Lines.body("Converts files", 105, 200);
        TextLine big = Lines.body("Big shape", 105, 230);
        TextLine rule = Lines.body("Thin rule", 105, 260);
        TextLine far = Lines.body("Far shape", 105, 290);

        List<TextLine> lines = DrawnMarkers.attach(List.of(marked, big, rule, far), List.of(
                new Area(91, 193, 95, 197),
                new Area(91, 222, 99, 230),
                new Area(93, 255, 99, 256),
                new Area(81, 283, 85, 287)));

        assertThat(lines.stream().map(line -> line.text(SPACE)).toList())
                .containsExactly("• Converts files", "Big shape", "Thin rule", "Far shape");
        assertThat(ListMarker.of(lines.getFirst(), ParagraphAssemblerTest.TEXT))
                .hasValueSatisfying(marker -> assertThat(marker.kind()).isEqualTo(ListMarker.Kind.BULLET));
    }
}
