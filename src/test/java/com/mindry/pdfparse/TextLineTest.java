package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Строки страницы по линиям букв. */
class TextLineTest {

    private static final float SPACE = 3;

    @Test
    void codeOnTheSameBaselineStaysInLineAndSpacesComeFromSpaceCharactersOrWideGaps() {
        // Mughal стр. 359: «throw an ArithmeticException at runtime» — код в строке (Menlo 8,6) на линии строки ±1 pt;
        // символ пробела — только между «w» и «an», у кода просвет 6 (поле фона и пробел) — шире полутора пробелов.
        List<Glyph> glyphs = List.of(
                new Glyph("w", new Area(100, 244, 106, 256), 12, "PT-Serif"),
                new Glyph(" ", new Area(106, 244, 109, 256), 12, "PT-Serif"),
                new Glyph("an", new Area(109, 244, 121, 256), 12, "PT-Serif"),
                new Glyph("Ex", new Area(127, 247.4f, 137, 256.6f), 8.6f, "Menlo"),
                new Glyph("at", new Area(143, 244, 155, 256), 12, "PT-Serif"),
                new Glyph("Next", new Area(100, 265, 124, 277), 12, "PT-Serif"));

        List<TextLine> lines = TextLine.of(glyphs);

        assertThat(lines).hasSize(2);
        assertThat(lines.getFirst().text(SPACE)).isEqualTo("w an Ex at");
        assertThat(lines.getFirst().markdown(SPACE, Lines.BODY_STYLE, Lines.SIZE)).isEqualTo("w an `Ex` at");
        assertThat(lines.getFirst().isCode()).isFalse();
        assertThat(lines.getFirst().textSize()).isEqualTo(12f);
        assertThat(lines.get(1).text(SPACE)).isEqualTo("Next");
    }

    @Test
    void styleChangeWithoutSpaceCharacterIsSpaceButCodeMarginIsNot() {
        // Mughal: «Example 3.11» жирным и «Passing» курсивом через 2,2 pt без символа пробела; «non-» и код «void» через
        // 3,0 pt — поле фона кода, пробела нет; «void» и «method» через 5,9 — пробел.
        TextLine line = new TextLine(List.of(
                new Glyph("3.11", new Area(100, 100, 120, 112), 12, "PT-Serif-Bold"),
                new Glyph("Passing", new Area(122.2f, 100, 160, 112), 12, "PT-Serif-Italic"),
                new Glyph("non-", new Area(170, 100, 190, 112), 12, "PT-Serif"),
                new Glyph("void", new Area(193, 103, 222, 112), 8.6f, "Menlo"),
                new Glyph("method", new Area(227.9f, 100, 260, 112), 12, "PT-Serif")), List.of(), 112);

        assertThat(line.text(SPACE)).isEqualTo("3.11 Passing non-void method");
        assertThat(line.firstWordWidth(SPACE)).isEqualTo(20f);
    }

    @Test
    void otherStyleOfBodySizeIsEmphasisButSmallerSizeAndBareSignsAreNot() {
        // Mughal: курсив «final class» основного размера — выделение, запятая после него (знак без букв) — по соседям:
        // справа простой текст, значит, снаружи; «*» текста экранируется; курсив меньшего размера — не выделение.
        TextLine line = Lines.join(
                Lines.body("a", 100, 100),
                Lines.line("final class", 109, 100, Lines.ITALIC),
                Lines.body(", is 3 * 4", 172, 100),
                Lines.line("x", 223, 100, Lines.ITALIC, 9.6f));

        assertThat(line.markdown(SPACE, Lines.BODY_STYLE, Lines.SIZE)).isEqualTo("a *final class*, is 3 \\* 4 x");
        // Mughal стр. II-462: «\» обычным шрифтом перед курсивом «Line terminator» — экранируется, иначе отменит метку.
        TextLine escape = Lines.join(Lines.body("the \\", 100, 100), Lines.line("Line end", 127, 100, Lines.ITALIC));
        assertThat(escape.markdown(SPACE, Lines.BODY_STYLE, Lines.SIZE)).isEqualTo("the \\\\*Line end*");
    }

    @Test
    void headingInItsOwnStyleIsNotEmphasised() {
        TextLine title = Lines.line("Bold Title", 42.5f, 300, Lines.BOLD);

        assertThat(title.markdown(SPACE, title.style(), title.textSize())).isEqualTo("Bold Title");
        assertThat(title.markdown(SPACE, Lines.BODY_STYLE, Lines.SIZE)).isEqualTo("*Bold Title*");
    }

    @Test
    void smallDigitAttachedToWordIsFootnoteReferenceButPowerAndSubscriptAreNot() {
        // Dynowski (§150): «architecture.³» — ссылка на сноску; Mughal: степень «2⁸» (после цифры) и нижний индекс «N₂»
        // (ниже буквы) — нет.
        TextLine line = new TextLine(List.of(
                new Glyph("architecture.", new Area(100, 88, 178, 100), 12, "PT-Serif"),
                new Glyph("3", new Area(178, 92, 183, 98), 8.4f, "DejaVuSans"),
                new Glyph("2", new Area(186, 88, 192, 100), 12, "PT-Serif"),
                new Glyph("8", new Area(192, 90, 196, 95), 8.4f, "DejaVuSans"),
                new Glyph("N", new Area(199, 88, 205, 100), 12, "PT-Serif"),
                new Glyph("2", new Area(205, 96, 209, 103), 8.4f, "PT-Serif")),
                List.of(new Area(183, 88, 186, 100), new Area(196, 88, 199, 100)), 103);

        assertThat(line.markdown(SPACE, Lines.BODY_STYLE, Lines.SIZE)).isEqualTo("architecture.[^3] 28 N2");
    }

    @Test
    void firstWordAndRestOfLine() {
        TextLine line = Lines.body("1. Import the class", 48.3f, 100);

        assertThat(line.firstWord(SPACE)).isEqualTo("1.");
        assertThat(line.withoutFirstWord(SPACE)).hasValueSatisfying(rest -> {
            assertThat(rest.text(SPACE)).isEqualTo("Import the class");
            assertThat(rest.left()).isEqualTo(48.3f + 2 * 6 + SPACE);
        });
        assertThat(Lines.body("Alone", 48.3f, 100).withoutFirstWord(SPACE)).isEmpty();
    }

    /** JLS стр. 22 (§173): строка выровнена по ширине — символ пробела заходит под следующую букву на 0,82 pt. */
    @Test
    void spaceCharacterOverlappingNextLetterIsStillSpace() {
        TextLine line = new TextLine(List.of(
                new Glyph("On", new Area(72, 100, 84.2f, 111), 11, "Times-Roman"),
                new Glyph("a", new Area(86.2f, 100, 91.1f, 111), 11, "Times-Roman")),
                List.of(new Area(84.2f, 100, 87.02f, 111)), 111);

        assertThat(line.text(2.8f)).isEqualTo("On a");
    }

    /** Boyarsky 829 стр. 137: символ пробела без просвета, целиком под следующей буквой, — не пробел («-true»). */
    @Test
    void spaceCharacterUnderNextLetterIsNotSpace() {
        TextLine line = new TextLine(List.of(
                new Glyph("-t", new Area(72, 100, 82.8f, 109), 9, Lines.MONO),
                new Glyph("rue", new Area(82.8f, 100, 99, 109), 9, Lines.MONO)),
                List.of(new Area(82.8f, 100, 88.2f, 109)), 109);

        assertThat(line.text(2.8f)).isEqualTo("-true");
    }

    /**
     * JLS (§173): код в тексте — Courier 8 (буква 4,8), листинг — Courier 9 (5,4); столбцы листинга — по ширине его букв,
     * а не книги: иначе пробелы внутри слов («args.le ngth»).
     */
    @Test
    void listingColumnsUseWidthOfItsOwnLetters() {
        List<Glyph> glyphs = new ArrayList<>();
        String code = "    i++;";
        for (int index = 0; index < code.length(); index++) {
            if (code.charAt(index) != ' ') {
                glyphs.add(new Glyph(String.valueOf(code.charAt(index)),
                        new Area(108 + index * 5.4f, 100, 108 + (index + 1) * 5.4f, 109), 9, Lines.MONO));
            }
        }

        assertThat(new TextLine(glyphs, List.of(), 109).codeText(108, 4.8f, 2.8f)).isEqualTo("    i++;");
    }

    @Test
    void lineOfMonospaceIsCodeAndNotBody() {
        TextLine code = Lines.line("int x = 1;", 42.5f, 300, Lines.MONO);

        assertThat(code.isCode()).isTrue();
        // Столбцы по ширине буквы (в {@link Lines} — 6): «int x = 1;» с отступом в два знака от края кода 42,5.
        assertThat(Lines.line("int x = 1;", 54.5f, 300, Lines.MONO).codeText(42.5f, 6, SPACE)).isEqualTo("  int x = 1;");
        assertThat(code.isBody(Lines.SIZE)).isFalse();
        assertThat(Lines.body("Plain text", 42.5f, 300).isBody(Lines.SIZE)).isTrue();
    }

    @Test
    void headingMarkdownKeepsCodeButNoEmphasis() {
        // Boyarsky (§154): слово кода жирным курсивом длиннее текста — основной стиль строки — курсив, выделение легло бы
        // на текст; заголовок — без выделения, моноширинное — кодом.
        // В тестовой строке слово — одна «буква»: курсивом два слова, жирным одно.
        TextLine title = Lines.join(Lines.line("Using", 42.5f, 100, "LiberationSans-Bold", 12),
                Lines.line("Arrays mismatch", 78.5f, 100, "LiberationSans-BoldItalic", 12),
                Lines.line("now", 171.5f, 100, Lines.MONO, 12));

        assertThat(title.markdown(SPACE, title.style(), title.textSize())).isEqualTo("*Using* Arrays mismatch `now`");
        assertThat(title.headingMarkdown(SPACE)).isEqualTo("Using Arrays mismatch `now`");
    }
}
