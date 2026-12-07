package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Маркеры пунктов: вид и продолжение нумерации. */
class ListMarkerTest {

    private static ListMarker marker(String line) {
        return ListMarker.of(Lines.body(line, 48.3f, 100), ParagraphAssemblerTest.TEXT).orElseThrow();
    }

    @Test
    void kindsOfMarkers() {
        assertThat(marker("• Item").kind()).isEqualTo(ListMarker.Kind.BULLET);
        assertThat(marker("10. Item").kind()).isEqualTo(ListMarker.Kind.NUMBER);
        assertThat(marker("(1)–(3) Item").kind()).isEqualTo(ListMarker.Kind.LABEL);
        assertThat(marker("(1) Item").content().text(Lines.SPACE)).isEqualTo("(1) Item");
        assertThat(ListMarker.of(Lines.body("Plain text", 48.3f, 100), ParagraphAssemblerTest.TEXT)).isEmpty();
        assertThat(ListMarker.of(Lines.body("1.", 48.3f, 100), ParagraphAssemblerTest.TEXT)).isEmpty();
    }

    @Test
    void numberFollowsNumberingOrStartsIt() {
        // Mughal: «10.» после «9.»; «p. 256)» в начале строки продолжения — не номер (ни первый, ни следующий).
        assertThat(marker("10. Item").follows("9.")).isTrue();
        assertThat(marker("b) Item").follows("a)")).isTrue();
        assertThat(marker("b) Item").follows("a.")).isFalse();
        assertThat(marker("1. Item").follows("3.")).isTrue();
        assertThat(marker("a. Item").follows(null)).isTrue();
        assertThat(marker("p. 256)").follows(null)).isFalse();
        assertThat(marker("• Item").follows(null)).isTrue();
    }
}
