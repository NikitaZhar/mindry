package com.mindry.pdf;

import com.mindry.pdfparse.Area;
import com.mindry.pdfparse.Glyph;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Листинги с пояснениями сбоку (§87), как в главе 6 Lauret: текст — NewBaskerville 10, код — CourierStd 8 (ширина буквы
 * 4.8), пояснения — HumanistMann 9 справа от кода; выноска — скобка у пояснения, линия и стрелка к строке кода.
 */
class CodeNotesTest {

    private static final Type TEXT = new Type("NewBaskerville-Roman", 10, 5);
    private static final Type CODE = new Type("CourierStd", 8, 4.8f);
    private static final Type NOTE = new Type("HumanistMann521-BoldCondensed", 9, 5);
    private static final float LEFT = 102;
    private static final float PAGE_HEIGHT = 666;
    private static final String PROSE = "This line of the paragraph is long enough to be the main text of the page.";

    @Test
    void sideNoteWithCalloutGoesUnderBlockWithItsCodeLine() {
        List<Glyph> glyphs = new ArrayList<>(word(PROSE, TEXT, LEFT, 180));
        glyphs.addAll(word("paths:", CODE, LEFT, 200));
        glyphs.addAll(word("  /products:", CODE, LEFT, 210));
        glyphs.addAll(word("    summary: Catalog", CODE, LEFT, 220));
        glyphs.addAll(word("Catalog resource path", NOTE, 250, 214));
        glyphs.addAll(word(PROSE, TEXT, LEFT, 250));
        // Стрелка у строки «/products:» (y 207), линия к скобке, скобка у левого края пояснения.
        List<Area> callout = List.of(new Area(226, 205, 231, 209), new Area(231, 206.9f, 242, 207.1f), new Area(242, 200, 242.3f, 216));

        CodeNotes.Split split = CodeNotes.split(glyphs, callout, glyph -> glyph.font().equals(TEXT.font()));
        String markdown = PdfMarkdown.build(List.of(new PdfPage(split.text(), List.of(), PAGE_HEIGHT, List.of(),
                new PageMarks(List.of(), split.notes(), List.of()))), List.of()).markdown();

        assertThat(split.callouts()).containsExactlyInAnyOrderElementsOf(callout);
        assertThat(markdown).contains("""
                ```
                paths:
                  /products:
                    summary: Catalog
                ```

                - `/products:` — Catalog resource path
                """);
    }

    @Test
    void noteWithoutCalloutOffCodeLinesHasNoLine() {
        List<Glyph> glyphs = new ArrayList<>(word(PROSE, TEXT, LEFT, 180));
        glyphs.addAll(word("paths:", CODE, LEFT, 200));
        glyphs.addAll(word("  /products:", CODE, LEFT, 210));
        glyphs.addAll(word("Short description", NOTE, 250, 205));

        CodeNotes.Split split = CodeNotes.split(glyphs, List.of(), glyph -> glyph.font().equals(TEXT.font()));

        assertThat(split.notes()).singleElement().satisfies(note -> {
            assertThat(note.text()).isEqualTo("Short description");
            assertThat(note.target()).isNaN();
        });
    }

    @Test
    void mainFontTextBesideCodeRunningHeadAndPageNumberAreNotNotes() {
        List<Glyph> glyphs = new ArrayList<>(word(PROSE, TEXT, LEFT, 180));
        glyphs.addAll(word("Chapter 2 Getting Started", NOTE, 300, 190));
        glyphs.addAll(word("x++", CODE, LEFT, 200));
        glyphs.addAll(word("Increments the value", TEXT, 250, 200));
        glyphs.addAll(word("169", NOTE, 450, 215));

        CodeNotes.Split split = CodeNotes.split(glyphs, List.of(), glyph -> glyph.font().equals(TEXT.font()));

        assertThat(split.notes()).isEmpty();
        assertThat(split.text()).isEqualTo(glyphs);
    }

    @Test
    void continuationMarkInsideCodeContinuesTheLine() {
        List<Glyph> glyphs = new ArrayList<>(word(PROSE, TEXT, LEFT, 180));
        glyphs.addAll(word("\"200\":", CODE, LEFT, 200));
        glyphs.addAll(word("  description: Products matching filters found or", CODE, LEFT, 210));
        glyphs.addAll(word("➥", new Type("ZapfDingbats", 8, 5), 141, 220));
        glyphs.addAll(word("no products matching filters", CODE, LEFT + 10 * CODE.width(), 220));
        glyphs.addAll(word(PROSE, TEXT, LEFT, 250));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("""
                ```
                "200":
                  description: Products matching filters found or
                          no products matching filters
                ```
                """).doesNotContain("➥", "- ");
    }

    @Test
    void listingAcrossPagesKeepsIndentFromEachPageMargin() {
        // Нечётная страница — поле 102, чётная — 93: код на второй странице стоит левее, но отступ у него тот же.
        List<Glyph> first = new ArrayList<>();
        first.addAll(word(PROSE, TEXT, LEFT, 500));
        first.addAll(word(PROSE, TEXT, LEFT, 513));
        first.addAll(word("paths:", CODE, LEFT, 540));
        first.addAll(word("  /products/{productReference}:", CODE, LEFT, 550));
        List<Glyph> second = new ArrayList<>();
        second.addAll(word("    put:", CODE, 93, 150));
        second.addAll(word("      summary: Modify a product", CODE, 93, 160));
        second.addAll(word(PROSE, TEXT, 93, 190));
        second.addAll(word(PROSE, TEXT, 93, 203));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(first, List.of(), PAGE_HEIGHT),
                new PdfPage(second, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("""
                ```
                paths:
                  /products/{productReference}:
                    put:
                      summary: Modify a product
                ```
                """);
    }

    /** Буквы строки: одна буква — одна ширина; пробел — место без буквы. */
    private static List<Glyph> word(String text, Type type, float x, float bottom) {
        List<Glyph> glyphs = new ArrayList<>();
        for (int index = 0; index < text.length(); index++) {
            String letter = String.valueOf(text.charAt(index));
            float left = x + index * type.width();
            if (!letter.equals(" ")) {
                glyphs.add(new Glyph(letter, new Area(left, bottom - type.size(), left + type.width(), bottom), type.size(), type.font()));
            }
        }
        return glyphs;
    }

    /**
     * Набор букв в тесте.
     *
     * @param font  имя шрифта
     * @param size  размер
     * @param width ширина буквы
     */
    private record Type(String font, float size, float width) {
    }
}
