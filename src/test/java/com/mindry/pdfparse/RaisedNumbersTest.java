package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Поднятые цифры сносок (§150): номер примечания и ссылка — в строку под ними; цифра ячейки таблицы — нет. */
class RaisedNumbersTest {

    private static final float SPACE = 3;

    @Test
    void raisedNoteNumberAndReferenceJoinLineBelowButTableDigitDoesNot() {
        // Dynowski: номер «16» другой гарнитурой поднят над текстом примечания; ссылка «3» мельче текста поднята над концом
        // слова «architecture.»; Mughal: «8» в ячейке таблицы тем же шрифтом — своя строка.
        List<TextLine> lines = RaisedNumbers.join(List.of(
                Lines.line("16", 42.5f, 90, "DejaVuSans", 9),
                Lines.line("First note", 60.5f, 100, Lines.SERIF, 9),
                Lines.line("3", 141.5f, 125, "DejaVuSans", 6),
                Lines.body("the architecture.", 42.5f, 130),
                Lines.body("8", 42.5f, 190),
                Lines.body("byte value", 60.5f, 200)));

        assertThat(lines.stream().map(line -> line.text(SPACE)).toList())
                .containsExactly("16 First note", "the architecture.3", "8", "byte value");
        assertThat(lines.get(1).markdown(SPACE, Lines.BODY_STYLE, Lines.SIZE)).isEqualTo("the architecture.[^3]");
    }
}
