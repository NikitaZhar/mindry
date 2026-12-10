package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Заголовки страницы: по закладке (в две строки) и по виду строки; жирное внутри абзаца и примечание с отступом — нет. */
class HeadingFinderTest {

    private static final float HEIGHT = 842;
    private static final BookProfile.Column COLUMN = new BookProfile.Column(42.5f, 552, 42.5f);
    private static final BookProfile PROFILE = new BookProfile(ParagraphAssemblerTest.TEXT, ParagraphAssemblerTest.CODE,
            new BookProfile.Columns(COLUMN, COLUMN), Set.of(),
            new BookProfile.HeadingStyles(Map.of("PT-Serif-Bold|13.5", 2), 2));
    private static final String BOLD = "PT-Serif-Bold";

    @Test
    void findsBookmarkedTitleAndStandaloneStyledLinesOnly() {
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.line("1.1 Type Pattern Matching with the", 42.5f, 100, BOLD, 13.5f),
                Lines.line("Pattern Match Operator", 42.5f, 121, BOLD, 13.5f),
                Lines.body("Text of the section.", 42.5f, 160),
                Lines.line("Using Type Patterns", 42.5f, 200, BOLD, 12),
                Lines.body("Paragraph under it", 42.5f, 239),
                Lines.line("Bold words inside", 42.5f, 260, BOLD, 12),
                Lines.body("the same paragraph.", 42.5f, 281),
                Lines.line("only covered in this chapter", 66.9f, 320, "PT-Serif-Italic", 12),
                Lines.body("Last paragraph.", 42.5f, 359)),
                List.of(new Bookmark("1.1 Type Pattern Matching with the Pattern Match Operator", 2)));

        assertThat(HeadingFinder.find(page, PROFILE)).containsExactly(
                new HeadingFinder.Heading(0, 1, 2),
                new HeadingFinder.Heading(3, 3, 3));
    }

    /**
     * Lauret стр. 48 (§174): номер «1.3» и название разделены просветом 18,8 pt без символа пробела; по символам пробела
     * строка — «1.3When to design…», «3when» не совпадает с закладкой — заголовок пропадал (у «1.1» спасала совпавшая
     * «1»).
     */
    @Test
    void bookmarkedTitleWithNumberApartByGapWithoutSpaceCharacter() {
        TextLine title = Lines.join(Lines.line("1.3", 57.2f, 428, BOLD, 12.5f),
                Lines.line("When to design web APIs?", 93.2f, 428, BOLD, 12.5f));
        PageText page = new PageText(48, HEIGHT, List.of(
                Lines.body("Text before.", 42.5f, 400), title, Lines.body("Text after it.", 42.5f, 460)),
                List.of(new Bookmark("1.3 When to design web APIs?", 1)));

        assertThat(HeadingFinder.bookmarked(page.lines(), page.bookmarks())).containsExactly(new HeadingFinder.Heading(1, 1, 1));
    }

    @Test
    void paragraphEndAboveTitleCodeStartAndItalicSentence() {
        // Mughal: «p. 198). 3.7 Constructors» — конец абзаца над разделом не входит в заголовок; «`final` Parameters» —
        // начало строки с полем фона кода (на 3 pt правее края) — заголовок; абзац курсивом с точкой — не заголовок;
        // вопрос «Is a Thread Virtual?» — заголовок.
        TextLine codeStart = new TextLine(List.of(
                new Glyph("final", new Area(45.5f, 188, 75.5f, 200), 8.6f, "Menlo"),
                new Glyph("Parameters", new Area(81.4f, 188, 141.4f, 200), 12, BOLD)), List.of(), 200);
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("overriding (§5.1, p. 198).", 42.5f, 100),
                Lines.line("3.7 Constructors", 42.5f, 121, BOLD, 13.5f),
                Lines.body("Text.", 42.5f, 160),
                codeStart,
                Lines.body("More text.", 42.5f, 239),
                Lines.line("This subsection is not on any exam.", 42.5f, 278, "PT-Serif-Italic", 12),
                Lines.body("Last.", 42.5f, 317),
                Lines.line("Is a Thread Virtual?", 42.5f, 356, BOLD, 12),
                Lines.body("Yes.", 42.5f, 395)),
                List.of(new Bookmark("3.7 Constructors", 2)));

        assertThat(HeadingFinder.find(page, PROFILE)).containsExactly(
                new HeadingFinder.Heading(1, 1, 2),
                new HeadingFinder.Heading(3, 3, 3),
                new HeadingFinder.Heading(7, 7, 3));
    }

    @Test
    void codeWordInOtherStyleStaysInLargerHeadingButNotInBodySizeCaption() {
        // Boyarsky (§148): «The for Loop» крупнее текста — «for» жирным курсивом, остальное жирным: заголовок; Mughal:
        // подпись листинга основного размера «Example 1.1» жирным и название курсивом — нет; строка с буквой основного
        // стиля — нет.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("Text above.", 42.5f, 100),
                Lines.join(Lines.line("The", 42.5f, 139, BOLD, 14), Lines.line("for", 66.5f, 139, "PT-Serif-BoldItalic", 14),
                        Lines.line("Loop", 90.5f, 139, BOLD, 14)),
                Lines.body("Text below.", 42.5f, 178),
                Lines.join(Lines.line("Example 1.1", 42.5f, 217, BOLD, 12),
                        Lines.line("Basic Elements", 117.5f, 217, "PT-Serif-Italic", 12)),
                Lines.body("Text.", 42.5f, 256),
                Lines.join(Lines.line("Bold", 42.5f, 295, BOLD, 14), Lines.body("plain", 72.5f, 295)),
                Lines.body("Last.", 42.5f, 334)), List.of());

        assertThat(HeadingFinder.find(page, PROFILE)).containsExactly(new HeadingFinder.Heading(1, 1, 3));
    }

    @Test
    void bodySizeLineOfOtherFamilyInTwoFacesIsHeading() {
        // Boyarsky (§153): «Avoiding a NullPointerException» основного размера — LiberationSans-Bold и -BoldItalic при
        // основном шрифте другого семейства: заголовок; два семейства в строке — нет.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("Text above.", 42.5f, 100),
                Lines.join(Lines.line("Avoiding a", 42.5f, 139, "LiberationSans-Bold", 12),
                        Lines.line("NullPointerException", 105.5f, 139, "LiberationSans-BoldItalic", 12)),
                Lines.body("Text below.", 42.5f, 178),
                Lines.join(Lines.line("Mixed", 42.5f, 217, "LiberationSans-Bold", 12),
                        Lines.line("families", 75.5f, 217, "Arial,Italic", 12)),
                Lines.body("Last.", 42.5f, 256)), List.of());

        assertThat(HeadingFinder.find(page, PROFILE)).containsExactly(new HeadingFinder.Heading(1, 1, 3));
    }

    @Test
    void assemblerWritesHeadingsAsMarkdownLevels() {
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.line("Using Type Patterns", 42.5f, 100, BOLD, 12),
                Lines.body("Paragraph under it.", 42.5f, 139)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of()))
                .isEqualTo("### Using Type Patterns\n\nParagraph under it.\n");
    }
}
