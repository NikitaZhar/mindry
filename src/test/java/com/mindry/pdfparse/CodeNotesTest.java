package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Пояснения сбоку листинга (§185): вынимаются из строк кода и выводятся списком под блоком. */
class CodeNotesTest {

    private static final String NOTE_FONT = "HumanistMann";
    private static final float NOTE_SIZE = 9;
    private static final float CODE_LEFT = 42.5f;
    private static final float NOTE_LEFT = 300;
    private static final BookProfile.Column COLUMN = new BookProfile.Column(CODE_LEFT, 480, CODE_LEFT);
    private static final BookProfile PROFILE = new BookProfile(ParagraphAssemblerTest.TEXT, ParagraphAssemblerTest.CODE,
            new BookProfile.Columns(COLUMN, COLUMN), Set.of(), new BookProfile.HeadingStyles(Map.of(), 0));

    private static TextLine codeWithNote(String code, String note, float bottom) {
        return Lines.join(Lines.line(code, CODE_LEFT, bottom, Lines.MONO),
                Lines.line(note, NOTE_LEFT, bottom, NOTE_FONT, NOTE_SIZE));
    }

    @Test
    void noteOnCodeLineIsCutOffAndKnowsItsLine() {
        CodeNotes.Split split = CodeNotes.split(List.of(codeWithNote("openapi: 3.1.0", "OpenAPI version", 100)),
                Lines.BODY_STYLE, Lines.SPACE);

        TextLine code = split.lines().getFirst();
        assertThat(code.isCode()).isTrue();
        assertThat(code.right()).isLessThan(NOTE_LEFT);
        assertThat(split.notes().get(code)).singleElement().satisfies(note -> {
            assertThat(note.target()).isEqualTo("openapi: 3.1.0");
            assertThat(note.text()).isEqualTo("OpenAPI version");
        });
    }

    @Test
    void lineUnderNoteFarBelowCodeContinuesIt() {
        TextLine code = Lines.line("schema: {}", CODE_LEFT, 100, Lines.MONO);
        TextLine first = Lines.line("Needed to make", NOTE_LEFT, 120, NOTE_FONT, NOTE_SIZE);
        TextLine second = Lines.line("definition valid", NOTE_LEFT, 130, NOTE_FONT, NOTE_SIZE);

        CodeNotes.Split split = CodeNotes.split(List.of(code, first, second), Lines.BODY_STYLE, Lines.SPACE);

        assertThat(split.lines()).containsExactly(code);
        assertThat(split.notes().get(code)).singleElement()
                .satisfies(note -> assertThat(note.text()).isEqualTo("Needed to make definition valid"));
    }

    @Test
    void bodyTextRightOfCodeIsNotNote() {
        List<TextLine> lines = List.of(Lines.join(Lines.line("x = 1;", CODE_LEFT, 100, Lines.MONO),
                Lines.body("plain words", NOTE_LEFT, 100)));

        assertThat(CodeNotes.split(lines, Lines.BODY_STYLE, Lines.SPACE).lines()).isSameAs(lines);
    }

    @Test
    void noteOnTwoLinesIsOneItemUnderListingWithoutLine() {
        PageText page = new PageText(1, 842, List.of(
                codeWithNote("paths:", "Short description", 100),
                codeWithNote("summary: Catalog", "of the resource", 110),
                Lines.body("Text after.", CODE_LEFT, 150)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of()))
                .isEqualTo("```\npaths:\nsummary: Catalog\n```\n\n- Short description of the resource\n\nText after.\n");
    }
}
