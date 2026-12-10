package com.mindry.pdf;

import com.mindry.pdfparse.Area;
import com.mindry.pdfparse.Glyph;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Пометки «проверить» (§90): строка страницы, которой нет в тексте, сноска без текста, код, прерванный строкой, и
 * сомнения {@code PdfReader}. Буквы — как в вопросах Boyarsky 829: текст 10 pt, ширина буквы 5.
 */
class PdfDoubtsTest {

    private static final String FONT = "UniversLTStd";
    private static final float LEFT = 72;
    private static final float HEIGHT = 666;
    private static final String PROSE = "This line of the paragraph is long enough to be the main text of the page";

    @Test
    void lineMissingFromTextIsMarkedWithPageAfterItsParagraph() {
        List<Glyph> glyphs = new ArrayList<>(word(PROSE, 200));
        glyphs.addAll(word("4. What is the output of the following code snippet?", 220));
        glyphs.addAll(word("And this sentence closes the question about the code.", 240));
        String markdown = PROSE + "\n\nAnd this sentence closes the question about the code.\n";

        String marked = PdfDoubts.mark(markdown, List.of(new PdfPage(glyphs, List.of(), HEIGHT)), 161, List.of());

        // В пометке — исправление: пропавшая строка книги, готовая встать вместо пометки (§92).
        assertThat(marked).isEqualTo(PROSE + "\n\n<!-- проверить: стр. 161 — строки нет в тексте: "
                + "«4. What is the output of the following code snippet?»\n4. What is the output of the following code snippet?\n-->"
                + "\n\n\nAnd this sentence closes the question about the code.\n");
    }

    @Test
    void repeatedLineIsFoundOnlyNearItsPlace() {
        String question = "What is the output of the following code snippet?";
        List<Glyph> glyphs = new ArrayList<>(word("13. " + question, 200));
        glyphs.addAll(word("A quite unique sentence that anchors the place in this text.", 220));
        glyphs.addAll(word("4. " + question, 240));
        String markdown = "13. " + question + "\n\nA quite unique sentence that anchors the place in this text.\n\n14. " + question + "\n";

        String marked = PdfDoubts.mark(markdown, List.of(new PdfPage(glyphs, List.of(), HEIGHT)), 1, List.of());

        assertThat(marked).contains("строки нет в тексте: «4. " + question);
    }

    @Test
    void textPresentRunningHeadAndShortLinesAreNotMarked() {
        List<Glyph> first = new ArrayList<>(word("Review Questions 95", 30));
        first.addAll(word(PROSE, 200));
        first.addAll(word("12", 640));
        List<Glyph> second = new ArrayList<>(word("Review Questions 96", 30));
        second.addAll(word("Another paragraph line that is present in the text as well.", 200));
        String markdown = PROSE + "\n\nAnother paragraph line that is present in the text as well.\n";

        String marked = PdfDoubts.mark(markdown, List.of(new PdfPage(first, List.of(), HEIGHT),
                new PdfPage(second, List.of(), HEIGHT)), 1, List.of());

        assertThat(marked).isEqualTo(markdown);
    }

    @Test
    void footnoteWithoutTextAndBrokenCodeAreMarkedOutsideCodeBlocks() {
        String markdown = """
                The range is 2[^31] wide.

                ```
                3. var evening = 2;
                ```

                5. `var day = 1/0;`

                ```
                6. var winter = 12;

                7. var fall = 2;
                ```
                """;

        String marked = PdfDoubts.mark(markdown, List.of(), 1, List.of());

        assertThat(marked).contains("<!-- проверить: сноска без текста: «The range is 2[^31]» -->",
                "<!-- проверить: код прерван строкой: «5. `var day = 1/0;`» -->");
        assertThat(marked.indexOf("код прерван")).isLessThan(marked.indexOf("```\n6. var winter"));
    }

    @Test
    void readerDoubtStandsAmongPageLines() {
        List<Glyph> glyphs = new ArrayList<>(word(PROSE, 200));
        glyphs.addAll(word("A second paragraph line that follows the picture on the page.", 300));
        Doubt cut = new Doubt(Doubt.CUT, "If the selector expression evaluates to null and no case la-\nbel matches", new Area(LEFT, 240, 400, 250));
        String markdown = PROSE + "\n\nA second paragraph line that follows the picture on the page.\n";

        String marked = PdfDoubts.mark(markdown, List.of(new PdfPage(glyphs, List.of(), HEIGHT, List.of(),
                new PageMarks(List.of(), List.of(), List.of(cut)))), 41, List.of());

        assertThat(marked).isEqualTo(PROSE + "\n\n<!-- проверить: стр. 41 — рисунок режет строку: "
                + "«If the selector expression evaluates to null and no case la-»\n"
                + "If the selector expression evaluates to null and no case label matches\n-->"
                + "\n\n\nA second paragraph line that follows the picture on the page.\n");
    }

    /** Текст картинкой (§165): пометка с цитатой первых слов, без текста картинки внутри. */
    @Test
    void picturedTextIsMarkedWithoutTextInside() {
        List<Glyph> glyphs = new ArrayList<>(word(PROSE, 100));
        Doubt pictured = new Doubt(Doubt.PICTURED, "Java SE 17 Developer Exam Objectives\n[3.2] Createclassesandrecords",
                new Area(LEFT, 200, 400, 300));
        String markdown = PROSE + "\n\n![](figure:1)\n";

        String marked = PdfDoubts.mark(markdown, List.of(new PdfPage(glyphs, List.of(), HEIGHT, List.of(),
                new PageMarks(List.of(), List.of(), List.of(pictured)))), 238, List.of());

        assertThat(marked).contains("<!-- проверить: стр. 238 — текст вставлен картинкой: "
                + "«Java SE 17 Developer Exam Objectives» -->").doesNotContain("Createclassesandrecords");
    }

    @Test
    void codeSpaceWithoutGapAndFootnoteNumberDoNotMarkPresentLines() {
        // «-t rue»: символ пробела без просвета между буквами кода (Boyarsky 829, стр. 137); в собранном коде — «-true».
        List<Glyph> glyphs = new ArrayList<>(word(PROSE, 200));
        float x = LEFT;
        for (String letter : "boolean penguin = -t rue; // DOES NOT COMPILE".split("")) {
            boolean noGap = letter.equals(" ") && x > LEFT + 19 * 6 && x < LEFT + 21 * 6;
            glyphs.add(new Glyph(letter, new Area(x, 210, x + (noGap ? 0 : 6), 220), 10, "SourceCodePro-Regular"));
            x += noGap ? 0 : 6;
        }
        glyphs.addAll(word("4 https://spring.io/projects of the Spring family", 240));
        String markdown = PROSE + "\n\n```\nboolean penguin = -true; // DOES NOT COMPILE\n```\n\n"
                + "[^4-1]: `https://spring.io/projects` of the Spring family\n";

        String marked = PdfDoubts.mark(markdown, List.of(new PdfPage(glyphs, List.of(), HEIGHT)), 1, List.of());

        assertThat(marked).isEqualTo(markdown);
    }

    @Test
    void codeSpaceAsGapWithoutSpaceCharacterDoesNotMarkPresentLine() {
        // Lauret, стр. 530 (§117): пробелы кода — просвет в ширину буквы без символа пробела; в собранном коде — пробел.
        List<Glyph> glyphs = new ArrayList<>(word(PROSE, 200));
        String code = "summary: A trail's segments";
        float charWidth = 4.8f;
        for (int index = 0; index < code.length(); index++) {
            String letter = String.valueOf(code.charAt(index));
            float left = LEFT + index * charWidth;
            if (!letter.equals(" ")) {
                glyphs.add(new Glyph(letter, new Area(left, 212, left + charWidth, 220), 8, "CourierStd"));
            }
        }
        String markdown = PROSE + "\n\n```\n" + code + "\n```\n";

        String marked = PdfDoubts.mark(markdown, List.of(new PdfPage(glyphs, List.of(), HEIGHT)), 1, List.of());

        assertThat(marked).isEqualTo(markdown);
    }

    /** Буквы строки шрифтом {@link #FONT} 10 pt; пробел — место без буквы. */
    private static List<Glyph> word(String text, float bottom) {
        List<Glyph> glyphs = new ArrayList<>();
        for (int index = 0; index < text.length(); index++) {
            String letter = String.valueOf(text.charAt(index));
            float left = LEFT + index * 5;
            if (!letter.equals(" ")) {
                glyphs.add(new Glyph(letter, new Area(left, bottom - 10, left + 5, bottom), 10, FONT));
            }
        }
        return glyphs;
    }
}
