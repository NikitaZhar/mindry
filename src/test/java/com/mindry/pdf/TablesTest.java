package com.mindry.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Таблицы по рамкам ячеек. */
class TablesTest {

    @Test
    void touchingCellsMakeOneTableAndLonelyFrameIsNot() {
        List<Area> cells = List.of(
                new Area(77, 100, 200, 120), new Area(200, 100, 400, 120),
                new Area(77, 120, 200, 140), new Area(200, 120, 400, 140),
                new Area(90, 500, 500, 600),
                new Area(0, 0, 612, 792));

        assertThat(Tables.find(cells, 612, 792)).containsExactly(new Area(77, 100, 400, 140));
    }

    @Test
    void ruledTableUnderCaptionSpansFromFirstToLastRuleAndColumnPiecesJoin() {
        List<Area> segments = List.of(
                new Area(36, 260, 100, 260), new Area(102, 260, 470, 260),
                new Area(36, 275, 470, 275),
                new Area(36, 500, 470, 500),
                new Area(36, 700, 90, 700));

        assertThat(Tables.underCaption(250, segments, 504, 720)).isEqualTo(new Area(36, 260, 470, 500));
        assertThat(Tables.underCaption(600, segments, 504, 720)).isNull();
    }

    @Test
    void areaWithLittleTextOrCodeIsNotTable() {
        Glyph text = new Glyph("a", new Area(0, 0, 5, 10), 10, "PT-Serif");
        Glyph code = new Glyph("a", new Area(0, 0, 5, 10), 10, "Menlo");

        assertThat(Tables.isTable(java.util.Collections.nCopies(25, text))).isTrue();
        assertThat(Tables.isTable(java.util.Collections.nCopies(5, text))).isFalse();
        assertThat(Tables.isTable(java.util.Collections.nCopies(25, code))).isFalse();
    }
}
