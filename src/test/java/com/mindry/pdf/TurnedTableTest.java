package com.mindry.pdf;

import com.mindry.pdfparse.Area;
import com.mindry.pdfparse.Glyph;
import com.mindry.pdfparse.TurnedGlyph;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Повёрнутая таблица {@link TurnedTable}: рамка на странице и поворот картинки — без PDF. */
class TurnedTableTest {

    private static final float SIZE = 8;

    @Test
    void turnedTableIsOneGroupWithFrameMarginOfFontSize() {
        List<TurnedGlyph> letters = new ArrayList<>();
        for (int row = 0; row < 5; row++) {
            for (int column = 0; column < 4; column++) {
                letters.add(letter("a", 100 + row * 20, 200 + column * 50, 90));
            }
        }
        letters.add(letter(" ", 10, 10, 90));

        List<List<TurnedGlyph>> groups = TurnedTable.groups(letters);

        assertThat(groups).hasSize(1);
        assertThat(TurnedTable.area(groups.getFirst())).isEqualTo(new Area(100 - SIZE, 200 - SIZE, 180 + SIZE, 350 + SIZE));
    }

    @Test
    void farApartCaptionsAreSeparateGroupsAndShortOneIsKept() {
        // Подписи осей двух графиков в разных концах страницы: две картинки, а не одна рамка через текст между ними.
        List<TurnedGlyph> letters = new ArrayList<>();
        for (int index = 0; index < 4; index++) {
            letters.add(letter("y", 60, 150 + index * 5, 90));
            letters.add(letter("t", 60, 550 + index * 5, 90));
        }

        List<List<TurnedGlyph>> groups = TurnedTable.groups(letters);

        assertThat(groups).hasSize(2);
        assertThat(TurnedTable.area(groups.get(0))).isEqualTo(new Area(60 - SIZE, 150 - SIZE, 60 + SIZE, 165 + SIZE));
        assertThat(TurnedTable.area(groups.get(1))).isEqualTo(new Area(60 - SIZE, 550 - SIZE, 60 + SIZE, 565 + SIZE));
    }

    @Test
    void imageTurnsClockwiseByMostCommonTextDirection() {
        assertThat(TurnedTable.clockwiseTurns(List.of(letter("a", 0, 0, 90), letter("b", 0, 0, 90),
                letter("c", 0, 0, 270)))).isEqualTo(1);
        assertThat(TurnedTable.clockwiseTurns(List.of(letter("a", 0, 0, 270)))).isEqualTo(3);
        assertThat(TurnedTable.clockwiseTurns(List.of(letter("a", 0, 0, 180)))).isEqualTo(2);
    }

    private static TurnedGlyph letter(String text, float x, float y, int dir) {
        return new TurnedGlyph(new Glyph(text, new Area(0, 0, SIZE, SIZE), SIZE, "SegoePro"), x, y, dir);
    }
}
