package com.mindry.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Список ключевых понятий из текста поля рамки (§238). */
class KeyConceptsTest {

    @Test
    void markersStrippedIndentedSkippedDuplicatesAndBlanksDropped() {
        KeyConcepts concepts = KeyConcepts.parse("""
                - pass-by-value
                  - A copy of the variable is made
                * autoboxing

                1. unboxing
                Autoboxing
                  varargs parameter
                `Long`\r
                """);

        assertThat(concepts.terms()).containsExactly("pass-by-value", "autoboxing", "unboxing", "`Long`");
        assertThat(concepts.text()).isEqualTo("pass-by-value\nautoboxing\nunboxing\n`Long`");
    }

    @Test
    void emptyTextOrNullIsNoList() {
        assertThat(KeyConcepts.parse(null).terms()).isEmpty();
        assertThat(KeyConcepts.parse(" \n\n- \n").text()).isNull();
    }

    @Test
    void tooLongTermOrTooManyTermsRejected() {
        assertThatThrownBy(() -> KeyConcepts.parse("x".repeat(KeyConcepts.MAX_TERM_LENGTH + 1)))
                .isInstanceOf(KeyConcepts.Invalid.class);
        StringBuilder many = new StringBuilder();
        for (int number = 0; number <= KeyConcepts.MAX_TERMS; number++) {
            many.append("term ").append(number).append('\n');
        }
        assertThatThrownBy(() -> KeyConcepts.parse(many.toString())).isInstanceOf(KeyConcepts.Invalid.class);
        assertThat(KeyConcepts.parse("x".repeat(KeyConcepts.MAX_TERM_LENGTH)).terms()).hasSize(1);
    }
}
