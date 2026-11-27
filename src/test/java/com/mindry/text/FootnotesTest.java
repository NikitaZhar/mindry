package com.mindry.text;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FootnotesTest {

    @Test
    void footnoteTextMovesToSectionWithReference() {
        String markdown = """
                # Chapter

                ## Alternatives

                PicoContainer[^16] was small.

                ## Summary

                That is all.

                [^16]: `http://picocontainer.com`
                """;

        assertThat(Footnotes.arrange(markdown)).isEqualTo("""
                # Chapter

                ## Alternatives

                PicoContainer[^16] was small.

                [^16]: `http://picocontainer.com`

                ## Summary

                That is all.
                """);
    }

    @Test
    void labelRepeatedInNextChapterGetsSuffix() {
        String markdown = """
                # One

                Reactor[^1].

                [^1]: first

                # Two

                JDK[^1].

                [^1]: second
                """;

        assertThat(Footnotes.arrange(markdown)).isEqualTo("""
                # One

                Reactor[^1].

                [^1]: first

                # Two

                JDK[^1-2].

                [^1-2]: second
                """);
    }

    @Test
    void codeBlockIsNotChanged() {
        String markdown = """
                # One

                ```
                int[] a = b[^1];
                [^1]: not a footnote
                ```
                """;

        assertThat(Footnotes.arrange(markdown)).isEqualTo(markdown);
    }
}
