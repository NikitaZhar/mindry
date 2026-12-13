package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Пометка «сноска без текста» (§181): ссылка без примечания — пометка после её блока; с примечанием — нет. */
class MissingNotesTest {

    @Test
    void referenceWithoutNoteIsMarkedAfterItsBlock() {
        List<String> blocks = List.of("A long is 2[^63] bits.", "Spring native[^2] and more.", "Next paragraph.",
                "[^2]: `https://spring.io`");

        assertThat(MissingNotes.mark(blocks, List.of(41, 42, 42, 42))).containsExactly(
                "A long is 2[^63] bits.",
                "<!-- проверить: стр. 41 — сноска без текста: «A long is 2[^63]» -->",
                "Spring native[^2] and more.", "Next paragraph.", "[^2]: `https://spring.io`");
    }

    @Test
    void referenceIsCheckedAgainstNearestFollowingNotesSoChaptersRestartNumbers() {
        List<String> blocks = List.of("First[^3] chapter.", "[^3]: note one", "Second[^3] chapter.", "Again[^3] here.",
                "[^1]: other note");

        assertThat(MissingNotes.mark(blocks, List.of(1, 1, 2, 2, 2))).containsExactly(
                "First[^3] chapter.", "[^3]: note one",
                "Second[^3] chapter.", "<!-- проверить: стр. 2 — сноска без текста: «Second[^3]» -->",
                "Again[^3] here.", "[^1]: other note");
    }

    @Test
    void quoteIsLastLineOfBlockUpToReferenceWithoutClosingQuote() {
        assertThat(MissingNotes.quote("- item one\n  see «this» note[^7] here", 32)).isEqualTo("  see «this\" note[^7]");
    }
}
