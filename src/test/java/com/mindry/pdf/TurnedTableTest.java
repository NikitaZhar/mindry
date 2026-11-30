package com.mindry.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Повёрнутая таблица {@link TurnedTable}: рамка на странице и поворот картинки — без PDF. */
class TurnedTableTest {

    private static final float SIZE = 8;

    @Test
    void enoughTurnedLettersGiveTableFrameWithMarginOfFontSize() {
        List<TurnedTable.Letter> letters = new ArrayList<>();
        for (int row = 0; row < 5; row++) {
            for (int column = 0; column < 4; column++) {
                letters.add(letter("a", 100 + row * 20, 200 + column * 50, 90));
            }
        }
        letters.add(letter(" ", 10, 10, 90));

        assertThat(TurnedTable.area(letters)).isEqualTo(new Area(100 - SIZE, 200 - SIZE, 180 + SIZE, 350 + SIZE));
    }

    @Test
    void fewTurnedLettersAreNotTable() {
        List<TurnedTable.Letter> caption = new ArrayList<>();
        for (int index = 0; index < Tables.MIN_GLYPHS - 1; index++) {
            caption.add(letter("x", 50, 100 + index * 5, 90));
        }

        assertThat(TurnedTable.area(caption)).isNull();
    }

    @Test
    void imageTurnsClockwiseByMostCommonTextDirection() {
        assertThat(TurnedTable.clockwiseTurns(List.of(letter("a", 0, 0, 90), letter("b", 0, 0, 90),
                letter("c", 0, 0, 270)))).isEqualTo(1);
        assertThat(TurnedTable.clockwiseTurns(List.of(letter("a", 0, 0, 270)))).isEqualTo(3);
        assertThat(TurnedTable.clockwiseTurns(List.of(letter("a", 0, 0, 180)))).isEqualTo(2);
    }

    private static TurnedTable.Letter letter(String text, float x, float y, int dir) {
        return new TurnedTable.Letter(new Glyph(text, new Area(0, 0, SIZE, SIZE), SIZE, "SegoePro"), x, y, dir);
    }
}
