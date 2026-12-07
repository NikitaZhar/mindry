package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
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
    void pageSetInOtherSizeSplitsParagraphsBySameShareOfItsSize() {
        // Boyarsky 830 (§147): глава размером 6 при основном 12 — шаг 10,5, промежуток абзацев 19,5: по границе книги
        // (30) это один абзац, по границе страницы (15) — два.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.line("First paragraph line", 42.5f, 100, Lines.SERIF, 6),
                Lines.line("goes on here", 42.5f, 110.5f, Lines.SERIF, 6),
                Lines.line("and ends.", 42.5f, 121, Lines.SERIF, 6),
                Lines.line("Second paragraph line", 42.5f, 140.5f, Lines.SERIF, 6),
                Lines.line("ends too.", 42.5f, 151, Lines.SERIF, 6)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of()))
                .isEqualTo("First paragraph line goes on here and ends.\n\nSecond paragraph line ends too.\n");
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
    void listItemsGoOnAtTheirTextEdgeHoldCodeAndNestAndEndAtColumnEdge() {
        // Mughal стр. II-663: «•» отступом от края колонки, текст пункта — после маркера; продолжение — на краю текста
        // пункта; листинг пункта сдвинут на отступ пункта; номер правее края текста — вложенный пункт; строка на краю
        // колонки закрывает список.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("Items:", 42.5f, 100),
                Lines.body("\u2022 First item", 52.1f, 121),
                Lines.body("goes on", 61.1f, 142),
                Lines.line("int x;", 61.1f, 172, Lines.MONO),
                Lines.body("Back in item.", 61.1f, 202),
                Lines.body("1. Nested", 70.1f, 223),
                Lines.body("\u2022 Second", 52.1f, 244),
                Lines.body("After list.", 42.5f, 283)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of())).isEqualTo("""
                Items:

                - First item goes on

                  ```
                  int x;
                  ```

                  Back in item.

                  1. Nested

                - Second

                After list.
                """);
    }

    @Test
    void labelAtColumnEdgeStartingBlockIsItemButWrappedLabelIsNot() {
        // Mughal стр. II-465: «(1) The least…» — метка на краю колонки, продолжение с висячим отступом; «… in (3) is
        // explicitly» (I-60) — перенос: предыдущая строка полная, метка — текст абзаца.
        String full = String.join(" ", Collections.nCopies(16, "word"));
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("Remarks:", 42.5f, 100),
                Lines.body("(1) First remark", 42.5f, 139),
                Lines.body("goes on.", 63.5f, 160),
                Lines.body("(2) Second", 42.5f, 181),
                Lines.body(full, 42.5f, 220),
                Lines.body("(3) is explicitly typed.", 42.5f, 241)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of())).isEqualTo(
                "Remarks:\n\n- (1) First remark goes on.\n\n- (2) Second\n\n" + full + " (3) is explicitly typed.\n");
    }

    @Test
    void labelItemsHangAtCommonIndentAndNextLabelFollowsFullLine() {
        // Mughal стр. II-1473: метки на 38,9 (левее края колонки); у «(1)–(3)» текст первой строки — правее, продолжение
        // — на общем отступе 60,5; «(4)» после полной строки — следующий пункт (метка у того же края); строка пункта,
        // начатая кодом (63,5), — продолжение, не вложенный пункт.
        String full = String.join(" ", Collections.nCopies(15, "word"));
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("Notes:", 42.5f, 100),
                Lines.body("(1)\u2013(3) Wide label text", 38.9f, 139),
                Lines.body("goes on", 60.5f, 160),
                Lines.body(full, 60.5f, 181),
                Lines.body("(4) Next note", 38.9f, 202),
                Lines.join(Lines.line("finally", 63.5f, 223, Lines.MONO), Lines.body("block.", 111.5f, 223)),
                Lines.body("After.", 42.5f, 262)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of())).isEqualTo(
                "Notes:\n\n- (1)\u2013(3) Wide label text goes on " + full + "\n\n- (4) Next note `finally` block.\n\nAfter.\n");
    }

    @Test
    void lineAtColumnEdgeClosesLabelItemEvenWhenLabelHangsFurtherLeft() {
        // Mughal стр. II-1473: «(13)» на 34,1 — левее края колонки; абзац на краю колонки (42,5) — не висячее
        // продолжение пункта.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("Text:", 42.5f, 100),
                Lines.body("(13) Last note", 34.1f, 139),
                Lines.body("After it.", 42.5f, 160)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of()))
                .isEqualTo("Text:\n\n- (13) Last note\n\nAfter it.\n");
    }

    @Test
    void plainNestedItemsAndPageReferenceAtItemEdge() {
        // Mughal стр. II-491: вложенный список без маркеров правее края текста пункта, пункт — после короткой строки;
        // II-112: «p. 256)» в начале продолжения пункта — не номер.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("\u2022 See (\u00a75.6,", 52.1f, 100),
                Lines.body("p. 256) here.", 61.1f, 121),
                Lines.body("\u2022 Kinds:", 52.1f, 142),
                Lines.body("Static member type", 79.6f, 163),
                Lines.body("Inner class", 79.6f, 184),
                Lines.body("\u2022 Next", 52.1f, 205)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of())).isEqualTo("""
                - See (\u00a75.6, p. 256) here.

                - Kinds:

                  - Static member type

                  - Inner class

                - Next
                """);
    }

    @Test
    void codeNameBrokenWithHyphenBeforeCapitalJoinsWithoutHyphenOnlyBetweenWords() {
        // Mughal стр. II-834: «`Null-`» в конце строки и «`PointerException`» в начале следующей — перенос имени;
        // II-1215: «`META-`» и «`INF`» — дефис имени остаётся.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.join(Lines.body("throws a", 42.5f, 100), Lines.line("Null-", 93.5f, 100, Lines.MONO)),
                Lines.join(Lines.line("PointerException", 42.5f, 121, Lines.MONO), Lines.body("in", 144.5f, 121),
                        Lines.line("META-", 162.5f, 121, Lines.MONO)),
                Lines.join(Lines.line("INF", 42.5f, 142, Lines.MONO), Lines.body("here.", 66.5f, 142))), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of()))
                .isEqualTo("throws a `NullPointerException` in `META-INF` here.\n");
    }

    @Test
    void notesSmallerThanBodyWithNumberInOtherStyleAreFootnotes() {
        // Dynowski (§150): примечание главы — номер другой гарнитурой, текст мельче основного; продолжение — правее номера.
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.body("Text with a note", 42.5f, 100),
                Lines.join(Lines.line("1", 42.5f, 300, "DejaVuSans", 9), Lines.line("First note text", 60.5f, 300, Lines.SERIF, 9)),
                Lines.line("goes on.", 50, 312, Lines.SERIF, 9),
                Lines.join(Lines.line("2", 42.5f, 330, "DejaVuSans", 9), Lines.line("Second note", 60.5f, 330, Lines.SERIF, 9))),
                List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of()))
                .isEqualTo("Text with a note\n\n[^1]: First note text goes on.\n\n[^2]: Second note\n");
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
    void listingGoesOnOverOneBlankLineAndEndsAfterMore() {
        // Boyarsky (§148): шаг кода 13,5, граница абзаца 21,25; пустая строка листинга — два шага кода (27), больше
        // границы абзаца, — листинг не рвётся; три шага (40,5) — две пустые строки — листинг кончился (Mughal: соседние
        // листинги — от трёх шагов).
        BookProfile boyarsky = new BookProfile(new BookProfile.Text(12, "PT-Serif|12.0", 17.5f, 21.25f, Lines.SPACE),
                new BookProfile.Code(13.5f, 6), new BookProfile.Columns(COLUMN, COLUMN), Set.of(),
                new BookProfile.HeadingStyles(Map.of(), 0));
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.line("a();", 42.5f, 100, Lines.MONO),
                Lines.line("b();", 42.5f, 127, Lines.MONO),
                Lines.line("c();", 42.5f, 167.5f, Lines.MONO)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), boyarsky, List.of()))
                .isEqualTo("```\na();\n\nb();\n```\n\n```\nc();\n```\n");
    }

    @Test
    void wrappedLineOfNumberedListingJoinsPreviousLineButNotSeparatorOrUnnumberedListing() {
        // Boyarsky (§148): в листинге с номерами «19: …2025–02–» и «20T06:15» без номера — перенос, после тире без
        // пробела; разделитель «-----» после строки с номером (вывод программы Mughal «3: …») — нет; без номеров строк
        // (Mughal: строка с отступом и строка от края) — две строки.
        String longWord = "x".repeat(70);
        String numbered = "y".repeat(68) + "\u2013";
        String output = "w".repeat(68);
        String dashes = "-".repeat(70);
        PageText page = new PageText(1, HEIGHT, List.of(
                Lines.line(longWord, 54.5f, 100, Lines.MONO),
                Lines.line("Season\");", 42.5f, 110, Lines.MONO),
                Lines.line("19: " + numbered, 42.5f, 120, Lines.MONO),
                Lines.line("20T06:15", 42.5f, 130, Lines.MONO),
                Lines.line("3: " + output, 42.5f, 140, Lines.MONO),
                Lines.line(dashes, 42.5f, 150, Lines.MONO)), List.of());

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of())).isEqualTo("```\n  " + longWord
                + "\nSeason\");\n19: " + numbered + "20T06:15\n3: " + output + "\n" + dashes + "\n```\n");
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
