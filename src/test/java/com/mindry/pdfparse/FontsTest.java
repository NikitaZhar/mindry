package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Семейство шрифта по имени: без приставки подмножества и начертания. */
class FontsTest {

    @Test
    void familyDropsSubsetPrefixAndFace() {
        assertThat(Fonts.family("LiberationSans-BoldItalic")).isEqualTo("LiberationSans");
        assertThat(Fonts.family("ABCDEF+LiberationSans-Bold")).isEqualTo("LiberationSans");
        assertThat(Fonts.family("Arial,Bold")).isEqualTo("Arial");
        assertThat(Fonts.family("LiberationSerif")).isEqualTo("LiberationSerif");
        assertThat(Fonts.family("TRZIGB+PT-Serif-Bold")).isEqualTo(Fonts.family("PT-Serif"));
    }
}
