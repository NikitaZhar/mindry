package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * Абзацы по профилю: промежуток на странице; переход страницы — первое слово не поместилось бы в последнюю строку и та
 * не кончается точкой; перенос, колонтитул и мусор.
 */
class ParagraphAssemblerTest {

    private static final float HEIGHT = 842;
    /** Правый край 480: строка «Two … of it» кончается на 465,5, «and» (18) через пробел (3) не поместилось бы. */
    private static final BookProfile.Column COLUMN = new BookProfile.Column(42.5f, 480, 42.5f);
    /** Код в тестах — шаг 10 (меньше шага текста, как в книгах), буква 6 ({@link Lines}). */
    static final BookProfile.Code CODE = new BookProfile.Code(10, 6);
    static final BookProfile.Text TEXT = new BookProfile.Text(12, "PT-Serif|12.0", 21, 30, Lines.SPACE);
    private static final BookProfile PROFILE = new BookProfile(TEXT, CODE, new BookProfile.Columns(COLUMN, COLUMN),
            Set.of("низ:#"), new BookProfile.HeadingStyles(Map.of(), 0));

    @Test
    void gapStartsParagraphAndWrappedLineAtPageEndContinuesIt() {
        PageText first = new PageText(1, HEIGHT, List.of(
                Lines.body("Click here to view code image", 42.5f, 60),
                Lines.body("One goes on", 42.5f, 100),
                Lines.body("and ends.", 42.5f, 121),
                Lines.body("Two is a paragraph whose last line on this page is full to the right edge of it", 42.5f, 160),
                Lines.line("101", 290, 820, "Georgia")), List.of());
        PageText second = new PageText(2, HEIGHT, List.of(
                Lines.body("and goes on here. Three", 42.5f, 100),
                Lines.line("int x = 1;", 42.5f, 139, Lines.MONO),
                Lines.line("x++;", 42.5f, 149, Lines.MONO),
                Lines.body("Four ends short.", 42.5f, 199)), List.of());
        // «Four ends short.» кончается точкой — «Five» с новой страницы — новый абзац.
        PageText third = new PageText(3, HEIGHT, List.of(Lines.body("Five starts a new page.", 42.5f, 100)), List.of());

        String markdown = ParagraphAssembler.markdown(List.of(first, second, third), PROFILE,
                List.of(Pattern.compile("Click here to view code image")));

        assertThat(markdown.split("\n\n")).containsExactly(
                "One goes on and ends.",
                "Two is a paragraph whose last line on this page is full to the right edge of it and goes on here. Three",
                "```\nint x = 1;\nx++;\n```",
                "Four ends short.",
                "Five starts a new page.\n");
    }

    @Test
    void syllableBreakJoinsWithoutHyphenAndWordHyphenStays() {
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("the tradi\u2010", 42.5f, 100),
                Lines.body("tional top-", 42.5f, 121),
                Lines.body("level switch", 42.5f, 142)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of()))
                .isEqualTo("the traditional top-level switch\n");
    }

    @Test
    void codeWordBrokenAtLineEndJoinsIntoOneCodeSpan() {
        // Mughal: «`module-`» в конце строки и «`info` file» в начале следующей — «`module-info` file»; перенос по слогам
        // внутри кода («`Concur‐`» и «`rentMap`») — без дефиса.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.join(Lines.body("the", 42.5f, 100), Lines.line("module-", 66.5f, 100, Lines.MONO)),
                Lines.join(Lines.line("info", 42.5f, 121, Lines.MONO), Lines.body("file and", 72.5f, 121)),
                Lines.line("Concur\u2010", 42.5f, 142, Lines.MONO),
                Lines.join(Lines.line("rentMap", 42.5f, 163, Lines.MONO), Lines.body("is it.", 92.5f, 163))), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of()))
                .isEqualTo("the `module-info` file and `ConcurrentMap` is it.\n");
    }

    @Test
    void emphasisAcrossLineEndIsOneSpanAndSyllableBreakInsideItJoins() {
        // Mughal: курсивное слово перенесено по слогам, дефис — другим шрифтом (Hiragino) снаружи выделения; курсив
        // «very good» идёт через конец строки — один кусок; дефис слова обычным шрифтом в конце строки между курсивными
        // «self» и «aware» — внутрь куска.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.join(Lines.body("The", 42.5f, 100), Lines.line("inter", 66.5f, 100, Lines.ITALIC),
                        Lines.line("\u2010", 96.5f, 100, "Hiragino-Mincho-ProN-Light")),
                Lines.join(Lines.line("face", 42.5f, 121, Lines.ITALIC), Lines.body("is", 72.5f, 121),
                        Lines.line("very", 90.5f, 121, Lines.ITALIC)),
                Lines.join(Lines.line("good", 42.5f, 142, Lines.ITALIC), Lines.body("and", 72.5f, 142),
                        Lines.line("self", 96.5f, 142, Lines.ITALIC), Lines.body("-", 120.5f, 142)),
                Lines.join(Lines.line("aware", 42.5f, 163, Lines.ITALIC), Lines.body("now.", 78.5f, 163))), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of()))
                .isEqualTo("The *interface* is *very good* and *self-aware* now.\n");
    }

    @Test
    void listingKeepsIndentBlankLineAndGoesOnToNextPage() {
        // Mughal: отступ — в моноширинных буквах от края кода, пустая строка — промежуток в два шага, листинг на
        // следующей странице продолжается.
        PageText first = new PageText(1, HEIGHT, List.of(
                Lines.body("The code:", 42.5f, 100),
                Lines.line("class A {", 42.5f, 139, Lines.MONO),
                Lines.line("int x;", 54.5f, 149, Lines.MONO),
                Lines.line("void m() {}", 54.5f, 169, Lines.MONO)), List.of());
        PageText second = new PageText(2, HEIGHT, List.of(
                Lines.line("}", 42.5f, 100, Lines.MONO),
                Lines.body("After it.", 42.5f, 139)), List.of());

        // Текст целиком: пустая строка внутри листинга — не граница блоков.
        assertThat(ParagraphAssembler.markdown(List.of(first, second), PROFILE, List.of()))
                .isEqualTo("The code:\n\n```\nclass A {\n  int x;\n\n  void m() {}\n}\n```\n\nAfter it.\n");
    }

    @Test
    void codeLineOnLinePitchIsCodeInsideParagraph() {
        // Mughal стр. 349 книги: последняя строка абзаца — код «wizard.pandorasbox.» на шаге строк; блок кода — через
        // промежуток.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("placed in the package", 42.5f, 100),
                Lines.line("wizard.pandorasbox.", 42.5f, 121, Lines.MONO),
                Lines.line("class Clown {}", 42.5f, 162, Lines.MONO)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of()).split("\n\n"))
                .containsExactly("placed in the package `wizard.pandorasbox.`", "```\nclass Clown {}\n```\n");
    }
}
