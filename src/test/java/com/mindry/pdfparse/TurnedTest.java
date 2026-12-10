package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Повёрнутый текст страницы (§179): группа — таблица с картинкой, повёрнутой для чтения; на рисунке — часть рисунка. */
class TurnedTest {

    /** Столбец повёрнутых букв (текст снизу вверх, 90°) от {@code (x, y)} вверх с шагом 6. */
    private static List<TurnedGlyph> column(float x, float y, int letters) {
        List<TurnedGlyph> glyphs = new ArrayList<>();
        for (int index = 0; index < letters; index++) {
            glyphs.add(new TurnedGlyph(new Glyph("a", new Area(0, 0, 6, 10), 10, "Serif"), x, y - index * 6, 90));
        }
        return glyphs;
    }

    @Test
    void turnedGroupIsTableTurnedOnceClockwise() {
        // Pluta, стр. 105: таблица 2-3 боком, текст снизу вверх; две соседние строки — одна группа.
        List<TurnedGlyph> letters = new ArrayList<>(column(100, 500, 20));
        letters.addAll(column(115, 500, 20));

        assertThat(Turned.artifacts(letters, List.of())).singleElement().satisfies(table -> {
            assertThat(table.kind()).isEqualTo(Artifact.TABLE);
            assertThat(table.area()).isEqualTo(new Area(90, 376, 125, 510));
            assertThat(table.picture().turns()).isEqualTo(1);
        });
    }

    @Test
    void turnedLettersOnFigureArePartOfIt() {
        // Lauret, рисунок 1.6: вкладка «English» повёрнута — на картинке рисунка, не отдельная таблица.
        Artifact figure = new Artifact(Artifact.FIGURE, new Area(80, 300, 400, 600), "Figure 1.6");

        assertThat(Turned.artifacts(column(100, 500, 7), List.of(figure))).isEmpty();
    }
}
