package com.mindry.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Сборка Markdown из букв страницы. Буквы задаются как в главе 2 Boyarsky 830: текст — LiberationSerif 15,
 * код — LiberationMono 12 (ширина буквы 7.2), заголовки — LiberationSans-Bold 21.2 и 16.9.
 */
class PdfMarkdownTest {

    private static final String SERIF = "LiberationSerif";
    private static final String MONO = "LiberationMono";
    private static final String SANS_BOLD = "LiberationSans-Bold";
    private static final float LEFT = 77;
    private static final float SERIF_WIDTH = 7;
    private static final float MONO_WIDTH = 7.2f;
    private static final float PAGE_HEIGHT = 792;
    /** Межстрочный интервал текста главы 2 Boyarsky 830. */
    private static final float LEADING = 17.3f;

    @Test
    void codeLinesBecomeOneBlockWithIndentsAndBlankLine() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Consider the following:", SERIF, 15, SERIF_WIDTH, LEFT, 100));
        glyphs.addAll(word("if (time instanceof Integer)", MONO, 12, MONO_WIDTH, LEFT, 130));
        glyphs.addAll(word("System.out.print(time);  // 1", MONO, 12, MONO_WIDTH, LEFT + 3 * MONO_WIDTH, 144));
        glyphs.addAll(word("int herd = 1;", MONO, 12, MONO_WIDTH, LEFT, 172));
        glyphs.addAll(word("After the code.", SERIF, 15, SERIF_WIDTH, LEFT, 200));
        glyphs.addAll(word("Applying Unary Operators", SANS_BOLD, 21.2f, 12, LEFT, 240));
        glyphs.addAll(word("Body text of the section with more words to be the main font.", SERIF, 15, SERIF_WIDTH, LEFT, 270));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), "java", List.of()).markdown();

        assertThat(markdown).isEqualTo("""
                Consider the following:

                ```java
                if (time instanceof Integer)
                   System.out.print(time);  // 1

                int herd = 1;
                ```

                After the code.

                # Applying Unary Operators

                Body text of the section with more words to be the main font.
                """);
    }

    @Test
    void monospaceInsideTextIsInlineCodeAndSpecialCharactersAreEscaped() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("The result of", SERIF, 15, SERIF_WIDTH, LEFT, 100));
        glyphs.addAll(word("9 % 3", MONO, 12, MONO_WIDTH, LEFT + 14 * SERIF_WIDTH, 100));
        glyphs.addAll(word("is List<String> *zero*.", SERIF, 15, SERIF_WIDTH, LEFT + 14 * SERIF_WIDTH + 6 * MONO_WIDTH, 100));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), "java", List.of()).markdown();

        assertThat(markdown).isEqualTo("The result of `9 % 3` is List\\<String> \\*zero\\*.\n");
    }

    @Test
    void figureStandsInItsPlaceWithTableTextAsDescription() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Before the table.", SERIF, 15, SERIF_WIDTH, LEFT, 100));
        glyphs.addAll(word("After the table.", SERIF, 15, SERIF_WIDTH, LEFT, 400));
        Figure table = new Figure(new Area(LEFT, 150, 500, 350), new byte[] {1}, "Operator Example ++ a++");

        PdfMarkdown.Result result = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(table), PAGE_HEIGHT)), "", List.of());

        assertThat(result.markdown()).isEqualTo("""
                Before the table.

                ![Operator Example ++ a++](figure:1)

                After the table.
                """);
        assertThat(result.figures()).containsExactly(table);
    }

    @Test
    void linesOfParagraphJoinAndRunningHeadsAndPageNumbersAreRemoved() {
        List<PdfPage> pages = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            List<Glyph> glyphs = new ArrayList<>();
            glyphs.addAll(word("Chapter 2 * Operators " + (60 + page), SERIF, 10, 5, LEFT, 40));
            // Текст — ниже поля колонтитулов (15% высоты): одинаковые строки в поле на всех страницах — колонтитул.
            glyphs.addAll(word("First line of a long paragraph that goes on", SERIF, 15, SERIF_WIDTH, LEFT, 200));
            glyphs.addAll(word("and the second line ends with a hyphen-", SERIF, 15, SERIF_WIDTH, LEFT, 200 + LEADING));
            glyphs.addAll(word("ated word.", SERIF, 15, SERIF_WIDTH, LEFT, 200 + 2 * LEADING));
            glyphs.addAll(word("Next paragraph after a bigger gap.", SERIF, 15, SERIF_WIDTH, LEFT, 200 + 4 * LEADING));
            glyphs.addAll(word(String.valueOf(60 + page), SERIF, 10, 5, 300, 760));
            pages.add(new PdfPage(glyphs, List.of(), PAGE_HEIGHT));
        }

        String markdown = PdfMarkdown.build(pages.subList(0, 1), "", List.of()).markdown();
        String all = PdfMarkdown.build(pages, "", List.of()).markdown();

        assertThat(markdown).startsWith("""
                Chapter 2 \\* Operators 60

                First line of a long paragraph that goes on and the second line ends with a hyphen-ated word.

                Next paragraph after a bigger gap.
                """);
        assertThat(all).doesNotContain("Chapter 2", "61", "62")
                .contains("goes on and the second line ends with a hyphen-ated word.");
    }

    @Test
    void bulletContinuesOnNextLine() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("■ Use primitives and wrapper", SERIF, 15, SERIF_WIDTH, LEFT, 100));
        glyphs.addAll(word("classes in expressions.", SERIF, 15, SERIF_WIDTH, LEFT + 15, 100 + LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), "", List.of()).markdown();

        assertThat(markdown).isEqualTo("- Use primitives and wrapper classes in expressions.\n");
    }

    @Test
    void paragraphsWithoutGapAreFoundByFirstLineIndentAndShortLastLine() {
        float indent = 4 * SERIF_WIDTH;
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Every year there are tweets and blog posts announcing that Java", SERIF, 15, SERIF_WIDTH, LEFT, 100));
        glyphs.addAll(word("the sensitive information they manage.", SERIF, 15, SERIF_WIDTH, LEFT, 100 + LEADING));
        glyphs.addAll(word("One of the most popular frameworks written in Java is", SERIF, 15, SERIF_WIDTH, LEFT + indent, 100 + 2 * LEADING));
        glyphs.addAll(word("the Spring Framework and it is used by many developers every day.", SERIF, 15, SERIF_WIDTH, LEFT, 100 + 3 * LEADING));
        glyphs.addAll(word("A short ending.", SERIF, 15, SERIF_WIDTH, LEFT, 100 + 4 * LEADING));
        glyphs.addAll(word("No indent but a new paragraph after the short line above it.", SERIF, 15, SERIF_WIDTH, LEFT, 100 + 5 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), "", List.of()).markdown();

        assertThat(markdown).isEqualTo("""
                Every year there are tweets and blog posts announcing that Java the sensitive information they manage.

                One of the most popular frameworks written in Java is the Spring Framework and it is used by many developers every day. A short ending.

                No indent but a new paragraph after the short line above it.
                """);
    }

    @Test
    void raisedSmallDigitIsFootnoteAndFootnoteTextGoesBeforeNextHeading() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Spring Native", SERIF, 15, SERIF_WIDTH, LEFT, 200));
        glyphs.addAll(word("3", SERIF, 8, 4, LEFT + 13 * SERIF_WIDTH + 1, 195));
        glyphs.addAll(word("is next in this long sentence about native images.", SERIF, 15, SERIF_WIDTH, LEFT + 15 * SERIF_WIDTH, 200));
        glyphs.addAll(word("3", SERIF, 8, 4, LEFT, 600));
        glyphs.addAll(word("https://docs.spring.io", MONO, 12, MONO_WIDTH, LEFT + 8, 603));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), "", List.of()).markdown();

        assertThat(markdown).isEqualTo("Spring Native[^3] is next in this long sentence about native images.\n\n[^3]: `https://docs.spring.io`\n");
    }

    @Test
    void otherFontOfBodySizeIsNoteAndShortBoldLineIsHeading() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Running a Program", SERIF + "-Bold", 15, SERIF_WIDTH, LEFT, 100));
        glyphs.addAll(word("It is the bytecode in the class files that is executed when a program", SERIF, 15, SERIF_WIDTH, LEFT, 100 + 2 * LEADING));
        glyphs.addAll(word("is run by the virtual machine.", SERIF, 15, SERIF_WIDTH, LEFT, 100 + 3 * LEADING));
        glyphs.addAll(word("In the previous edition this chapter had a long list.", "HelveticaNeueLTStd-Cn", 15, SERIF_WIDTH, LEFT, 100 + 5 * LEADING));
        glyphs.addAll(word("Back to the main text of the chapter, which goes on and on and", SERIF, 15, SERIF_WIDTH, LEFT, 100 + 7 * LEADING));
        glyphs.addAll(word("on until the end.", SERIF, 15, SERIF_WIDTH, LEFT, 100 + 8 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), "", List.of(java.util.regex.Pattern.compile("t\\.me/"))).markdown();

        assertThat(markdown).isEqualTo("""
                # Running a Program

                It is the bytecode in the class files that is executed when a program is run by the virtual machine.

                > [!NOTE]
                > In the previous edition this chapter had a long list.

                Back to the main text of the chapter, which goes on and on and on until the end.
                """);
    }

    /** Слово или строка: буквы одна за другой, пробел — пустое место шириной в букву. */
    private static List<Glyph> word(String text, String font, float size, float width, float x, float bottom) {
        List<Glyph> glyphs = new ArrayList<>();
        for (int index = 0; index < text.length(); index++) {
            String letter = String.valueOf(text.charAt(index));
            float left = x + index * width;
            if (!letter.equals(" ")) {
                glyphs.add(new Glyph(letter, new Area(left, bottom - size, left + width, bottom), size, font));
            }
        }
        return glyphs;
    }
}
