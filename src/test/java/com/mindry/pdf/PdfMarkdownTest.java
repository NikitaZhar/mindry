package com.mindry.pdf;

import com.mindry.pdfparse.Area;
import com.mindry.pdfparse.Bookmark;
import com.mindry.pdfparse.Glyph;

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
    /**
     * Буквы ответов Boyarsky 830 так, как их отдаёт PDFBox (стр. 1128, §125): размер 20, номер «4.» шириной 11 pt.
     */
    private static final Type ANSWER = new Type(SERIF, 20, 5.5f);
    /** Обычный пробел после номера ответа: 3,49 pt — уже порога метки висячего отступа (0,2 × 20 = 4). */
    private static final float ANSWER_SPACE = 3.49f;
    /** Левый край номера ответа и левый край текста ответа после «N. ». */
    private static final float ANSWER_LEFT = 92;
    private static final float ANSWER_TEXT = ANSWER_LEFT + 2 * 5.5f + ANSWER_SPACE;

    @Test
    void codeLinesBecomeOneBlockWithIndentsAndNoBlankLines() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Consider the following:", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100));
        glyphs.addAll(word("if (time instanceof Integer)", new Type(MONO, 12, MONO_WIDTH), LEFT, 130));
        glyphs.addAll(word("System.out.print(time);  // 1", new Type(MONO, 12, MONO_WIDTH), LEFT + 3 * MONO_WIDTH, 144));
        glyphs.addAll(word("int herd = 1;", new Type(MONO, 12, MONO_WIDTH), LEFT, 172));
        glyphs.addAll(word("After the code.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200));
        glyphs.addAll(word("Applying Unary Operators", new Type(SANS_BOLD, 21.2f, 12), LEFT, 240));
        glyphs.addAll(word("Body text of the section with more words to be the main font.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 270));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).isEqualTo("""
                Consider the following:

                ```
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
        glyphs.addAll(word("The result of", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100));
        glyphs.addAll(word("9 % 3", new Type(MONO, 12, MONO_WIDTH), LEFT + 14 * SERIF_WIDTH, 100));
        glyphs.addAll(word("is List<String> *zero*.", new Type(SERIF, 15, SERIF_WIDTH), LEFT + 14 * SERIF_WIDTH + 6 * MONO_WIDTH, 100));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).isEqualTo("The result of `9 % 3` is List\\<String> \\*zero\\*.\n");
    }

    @Test
    void figureStandsInItsPlaceWithTableTextAsDescription() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Before the table.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100));
        glyphs.addAll(word("After the table.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 400));
        Figure table = new Figure(new Area(LEFT, 150, 500, 350), new byte[] {1}, "Operator Example ++ a++");

        PdfMarkdown.Result result = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(table), PAGE_HEIGHT)), List.of());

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
            glyphs.addAll(word("Chapter 2 * Operators " + (60 + page), new Type(SERIF, 10, 5), LEFT, 40));
            // Текст — ниже поля колонтитулов (15% высоты): одинаковые строки в поле на всех страницах — колонтитул.
            glyphs.addAll(word("First line of a long paragraph that goes on", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200));
            glyphs.addAll(word("and the second line ends with a hyphen-", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200 + LEADING));
            glyphs.addAll(word("ated word.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200 + 2 * LEADING));
            glyphs.addAll(word("Next paragraph after a bigger gap.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200 + 4 * LEADING));
            glyphs.addAll(word(String.valueOf(60 + page), new Type(SERIF, 10, 5), 300, 760));
            pages.add(new PdfPage(glyphs, List.of(), PAGE_HEIGHT));
        }

        String markdown = PdfMarkdown.build(pages.subList(0, 1), List.of()).markdown();
        String all = PdfMarkdown.build(pages, List.of()).markdown();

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
        glyphs.addAll(word("■ Use primitives and wrapper", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100));
        glyphs.addAll(word("classes in expressions.", new Type(SERIF, 15, SERIF_WIDTH), LEFT + 15, 100 + LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).isEqualTo("- Use primitives and wrapper classes in expressions.\n");
    }

    @Test
    void paragraphsWithoutGapAreFoundByFirstLineIndentAndShortLastLine() {
        float indent = 4 * SERIF_WIDTH;
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Every year there are tweets and blog posts announcing that Java", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100));
        glyphs.addAll(word("the sensitive information they manage.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + LEADING));
        glyphs.addAll(word("One of the most popular frameworks written in Java is", new Type(SERIF, 15, SERIF_WIDTH), LEFT + indent, 100 + 2 * LEADING));
        glyphs.addAll(word("the Spring Framework and it is used by many developers every day.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + 3 * LEADING));
        glyphs.addAll(word("A short ending.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + 4 * LEADING));
        glyphs.addAll(word("No indent but a new paragraph after the short line above it.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + 5 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).isEqualTo("""
                Every year there are tweets and blog posts announcing that Java the sensitive information they manage.

                One of the most popular frameworks written in Java is the Spring Framework and it is used by many developers every day. A short ending.

                No indent but a new paragraph after the short line above it.
                """);
    }

    /**
     * Mughal стр. 364 (§167): шаблон синтаксиса — две строки курсивом 8,6 при тексте 12; первая целиком мелкая, над второй
     * с просветом 3 пункта — своя строка, а не буквы вперемешку со второй («re(tfuorrnm_atyl_ppea…»).
     */
    @Test
    void smallLineAboveAnotherStaysItsOwnLine() {
        // Середина первой строки (224,2) — в окне 1,2 основного размера над низом второй (238 − 14,4 = 223,6): прежнее
        // правило приклеивало её ко второй; по высоте строки не пересекаются (низ первой 228,5 < 229,4 — верх второй).
        Type italic = new Type("TimesNewRoman-Italic", 8.6f, 4.3f);
        List<Glyph> glyphs = new ArrayList<>(word("method_modifiers return_type method_name", italic, 50, 228.5f));
        glyphs.addAll(word("(", new Type(MONO, 8.6f, 5.2f), 117.5f, 238));
        glyphs.addAll(word("formal_parameter_list", italic, 122.7f, 238));
        glyphs.addAll(word(") // Method header", new Type(MONO, 8.6f, 5.2f), 214, 238));

        List<String> lines = PdfMarkdown.lines(glyphs, 12).stream()
                .map(line -> line.glyphs().stream().map(Glyph::text).collect(java.util.stream.Collectors.joining())).toList();

        assertThat(lines).containsExactly("method_modifiersreturn_typemethod_name", "(formal_parameter_list)//Methodheader");
    }

    @Test
    void raisedSmallDigitIsFootnoteAndFootnoteTextGoesBeforeNextHeading() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Spring Native", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200));
        glyphs.addAll(word("3", new Type(SERIF, 8, 4), LEFT + 13 * SERIF_WIDTH + 1, 195));
        glyphs.addAll(word("is next in this long sentence about native images.", new Type(SERIF, 15, SERIF_WIDTH), LEFT + 15 * SERIF_WIDTH, 200));
        glyphs.addAll(word("3", new Type(SERIF, 8, 4), LEFT, 600));
        glyphs.addAll(word("https://docs.spring.io", new Type(MONO, 12, MONO_WIDTH), LEFT + 8, 603));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).isEqualTo("Spring Native[^3] is next in this long sentence about native images.\n\n[^3]: `https://docs.spring.io`\n");
    }

    @Test
    void smallNumberAboveFootnoteAreaIsEndnoteWhenItsReferenceHasNoText() {
        // Dynowski стр. 34 и 95 (§120): ссылка «2» в тексте главы, примечания — списком в конце главы с верха страницы;
        // мелкий номер стоит строкой выше своего текста.
        Type text = new Type(SERIF, 15, SERIF_WIDTH);
        Type number = new Type(SERIF, 8, 4);
        List<Glyph> chapter = new ArrayList<>();
        chapter.addAll(word("The web browser uses the JavaScript web API to", text, LEFT, 100));
        chapter.addAll(word("interact with the web server.", text, LEFT, 100 + LEADING));
        chapter.addAll(word("2", number, LEFT + 30 * SERIF_WIDTH, 100 + LEADING - 5));
        List<Glyph> notes = new ArrayList<>();
        notes.addAll(word("The following chapter will present common design patterns.", text, LEFT, 100));
        notes.addAll(word("2", number, LEFT, 100 + 2 * LEADING - 10));
        notes.addAll(word("See the browser JavaScript Web API reference.", text, LEFT + 10, 100 + 2 * LEADING + 8));
        // Примечание 3 без ссылки в тексте (ссылка — в подписи рисунка, ушедшего в картинку) — своё примечание.
        notes.addAll(word("3", number, LEFT, 100 + 3 * LEADING - 2));
        notes.addAll(word("This image was generated by a tool.", text, LEFT + 10, 100 + 3 * LEADING + 16));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(chapter, List.of(), PAGE_HEIGHT), new PdfPage(notes, List.of(), PAGE_HEIGHT)),
                List.of()).markdown();

        assertThat(markdown).contains("web server.[^2]").containsPattern("\\[\\^2\\]: +See the browser JavaScript Web API reference\\.\\n")
                .containsPattern("\\[\\^3\\]: +This image was generated by a tool\\.")
                .doesNotContain("\n2\n");
    }

    @Test
    void smallNumbersOfListAboveFootnoteAreaAreItemsAndLongItemDoesNotSwallowNext() {
        // Lauret стр. 136: номера пунктов упражнения — мелкие (7 пт при тексте 10), но список вверху страницы — не сноски
        // (Р9); пункт 2 доходит до правого края, и пункт 3 всё равно — новый абзац (Р2).
        Type text = new Type(SERIF, 15, SERIF_WIDTH);
        Type number = new Type(SERIF, 8, 4);
        float item = LEFT + 20;
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Following are scenarios for a reservation system, each paired with a code:", text, LEFT, 100));
        glyphs.addAll(word("1", number, LEFT, 100 + LEADING));
        glyphs.addAll(word("404: A client searches for available tables, but none match the time", text, item, 100 + LEADING));
        glyphs.addAll(word("or party size.", text, item, 100 + 2 * LEADING));
        glyphs.addAll(word("2", number, LEFT, 100 + 3 * LEADING));
        glyphs.addAll(word("500: A client tries to update reservation details with an invalid ID.", text, item, 100 + 3 * LEADING));
        glyphs.addAll(word("3", number, LEFT, 100 + 4 * LEADING));
        glyphs.addAll(word("204: A client cancels.", text, item, 100 + 4 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).doesNotContain("[^")
                .contains("\n\n1 404: A client searches for available tables, but none match the time or party size.\n\n"
                        + "2 500: A client tries to update reservation details with an invalid ID.\n\n3 204: A client cancels.");
    }

    @Test
    void otherFontWithoutLabelOrFrameIsParagraphAndShortBoldLineIsHeading() {
        // Р8 правил разбора PDF: другой шрифт сам по себе — не врезка, а обычный абзац (решение владельца 02.12).
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Running a Program", new Type(SERIF + "-Bold", 15, SERIF_WIDTH), LEFT, 100));
        glyphs.addAll(word("It is the bytecode in the class files that is executed when a program", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + 2 * LEADING));
        glyphs.addAll(word("is run by the virtual machine.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + 3 * LEADING));
        glyphs.addAll(word("In the previous edition this chapter had a long list.", new Type("HelveticaNeueLTStd-Cn", 15, SERIF_WIDTH), LEFT, 100 + 5 * LEADING));
        glyphs.addAll(word("Back to the main text of the chapter, which goes on and on and", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + 7 * LEADING));
        glyphs.addAll(word("on until the end.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + 8 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of(java.util.regex.Pattern.compile("t\\.me/"))).markdown();

        assertThat(markdown).isEqualTo("""
                # Running a Program

                It is the bytecode in the class files that is executed when a program is run by the virtual machine.

                In the previous edition this chapter had a long list.

                Back to the main text of the chapter, which goes on and on and on until the end.
                """);
    }

    @Test
    void boldTextOverSeveralLinesIsOneBoldRunAndBrokenAddressJoinsWithoutSpace() {
        // Врезка Pluta (стр. 65 книги): весь текст полужирным, адрес перенесён после «/».
        String bold = SERIF + "-Bold";
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Body text of the section with more words to be the main font.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100));
        glyphs.addAll(word("Body text goes on with the second line of the very same paragraph.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + LEADING));
        glyphs.addAll(word("The sections are in a random order. For the full list of", new Type(bold, 15, SERIF_WIDTH), LEFT, 100 + 3 * LEADING));
        glyphs.addAll(word("objectives, visit https://learn.microsoft.com/en-us/guides/", new Type(bold, 15, SERIF_WIDTH), LEFT, 100 + 4 * LEADING));
        glyphs.addAll(word("az-104.", new Type(bold, 15, SERIF_WIDTH), LEFT, 100 + 5 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("**The sections are in a random order. For the full list of objectives, visit "
                + "https://learn.microsoft.com/en-us/guides/az-104.**").doesNotContain("** **");
    }

    @Test
    void runningHeadWithSectionNameSeenOnceIsFoundByPageNumber() {
        // Pluta: на чётных страницах «60 CHAPTER 1 Manage …» (повторяется), на нечётных — название раздела, у «Chapter
        // summary» — один раз за главу; номер растёт на единицу.
        String[] heads = {"60 CHAPTER 1 Manage Azure identities", "Skill 1.1: Manage users CHAPTER 1 61",
                "62 CHAPTER 1 Manage Azure identities", "Chapter summary CHAPTER 1 63"};
        List<PdfPage> pages = new ArrayList<>();
        for (String head : heads) {
            List<Glyph> glyphs = new ArrayList<>(word(head, new Type(SERIF, 9, 5), LEFT, 40));
            glyphs.addAll(word("Body text of the page with enough words to be the main font of it.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 300));
            pages.add(new PdfPage(glyphs, List.of(), PAGE_HEIGHT));
        }

        String markdown = PdfMarkdown.build(pages, List.of()).markdown();

        assertThat(markdown).doesNotContain("CHAPTER", "Chapter summary", "Skill 1.1").contains("Body text of the page");
    }

    @Test
    void bookmarksGiveLevelsToHeadingsOfOneSizeWhateverTheirWeight() {
        // Pluta: «Skill 2.1» и раздел внутри него набраны одним размером; уровень даёт глубина закладки, а не шрифт.
        // Подраздел мельче (его нет в закладках) — на уровень ниже последнего заголовка из закладок.
        String body = "Body text of the section with more words to be the main font of it.";
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Implement storage", new Type(SANS_BOLD, 30, 16), LEFT, 100));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 150));
        glyphs.addAll(word("Skill 2.1: Configure access", new Type("LiberationSans", 21.2f, 12), LEFT, 200));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 250));
        glyphs.addAll(word("Configure storage firewalls", new Type(SANS_BOLD, 21.2f, 12), LEFT, 300));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 350));
        glyphs.addAll(word("Virtual network rules", new Type(SANS_BOLD, 16.9f, 10), LEFT, 400));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 450));
        List<Bookmark> bookmarks = List.of(new Bookmark("Chapter 2 Implement storage", 1),
                new Bookmark("Skill 2.1: Configure access to storage", 2), new Bookmark("Configure storage firewalls", 3));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT, bookmarks)), List.of()).markdown();

        assertThat(markdown).contains("\n## Skill 2.1: Configure access\n",
                "\n### Configure storage firewalls\n", "\n#### Virtual network rules\n").startsWith("# Implement storage");
    }

    @Test
    void titleSetOverSeveralLinesMatchesOneBookmark() {
        // Boyarsky 829: на странице «Chapter» и «Operators» разными размерами, закладка — «Chapter 2 Operators».
        String body = "Body text of the section with more words to be the main font of it.";
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Chapter", new Type(SANS_BOLD, 21.2f, 12), LEFT, 100));
        glyphs.addAll(word("Operators", new Type(SANS_BOLD, 30, 16), LEFT, 140));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200));
        glyphs.addAll(word("Applying Unary Operators", new Type(SANS_BOLD, 21.2f, 12), LEFT, 250));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 300));
        List<Bookmark> bookmarks = List.of(new Bookmark("Chapter 2 Operators", 1), new Bookmark("Applying Unary Operators", 2));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT, bookmarks)), List.of()).markdown();

        assertThat(markdown).startsWith("# Chapter Operators\n").contains("\n## Applying Unary Operators\n");
    }

    @Test
    void headingOverTwoLinesLabelAboveTitleAndStartOfLongerTitle() {
        // Boyarsky 829: «Working with Binary» / «Arithmetic Operators» — одна закладка, хотя есть и закладка «Arithmetic
        // Operators» глубже. Pro Spring: «CHAPTER 3» над названием главы. Pluta: подраздел «Storage firewall» — начало
        // названия раздела, но не он.
        String body = "Body text of the section with more words to be the main font of it.";
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("CHAPTER 3", new Type(SANS_BOLD, 16.9f, 10), LEFT, 60));
        glyphs.addAll(word("Introducing Operators", new Type(SANS_BOLD, 30, 16), LEFT, 140));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200));
        glyphs.addAll(word("Working with Binary", new Type(SANS_BOLD, 21.2f, 12), LEFT, 250));
        glyphs.addAll(word("Arithmetic Operators", new Type(SANS_BOLD, 21.2f, 12), LEFT, 275));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 320));
        glyphs.addAll(word("Storage firewall", new Type(SANS_BOLD, 16.9f, 10), LEFT, 370));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 420));
        List<Bookmark> bookmarks = List.of(new Bookmark("Chapter 3: Introducing Operators", 1),
                new Bookmark("Working with Binary Arithmetic Operators", 2), new Bookmark("Arithmetic Operators", 3),
                new Bookmark("Configure Azure Storage firewalls and virtual networks", 3));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT, bookmarks)), List.of()).markdown();

        assertThat(markdown).startsWith("# CHAPTER 3 Introducing Operators\n")
                .contains("\n## Working with Binary Arithmetic Operators\n", "\n### Storage firewall\n");
    }

    @Test
    void sectionRightUnderChapterTitleStaysSeparateHeading() {
        // Аудит §55: «Chapter 2 Operators» и через 40 пт «Overview» — вместе покрывают закладку главы, но «Overview» не
        // кусок её названия: отдельный раздел.
        String body = "Body text of the section with more words to be the main font of it.";
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Chapter 2 Operators", new Type(SANS_BOLD, 30, 16), LEFT, 100));
        glyphs.addAll(word("Overview", new Type(SANS_BOLD, 21.2f, 12), LEFT, 140));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200));
        List<Bookmark> bookmarks = List.of(new Bookmark("Chapter 2 Operators", 1), new Bookmark("Overview", 2));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT, bookmarks)), List.of()).markdown();

        assertThat(markdown).startsWith("# Chapter 2 Operators\n").contains("\n## Overview\n");
    }

    @Test
    void finishedAddressAtLineEndKeepsSpaceBeforeNextWord() {
        String text = "Body text of the section with more words to be the main font of it.";
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word(text, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100));
        glyphs.addAll(word("For details visit https://learn.microsoft.com/", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + LEADING));
        glyphs.addAll(word("to learn more about the service and its many options.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + 2 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("https://learn.microsoft.com/ to learn more");
    }

    @Test
    void chapterOnlyBookmarksStillGiveSectionAndSubsectionLevels() {
        // Решение владельца 30.11: закладки только у глав — разделы `##`, подразделы `###`, как по размеру шрифта.
        String body = "Body text of the section with more words to be the main font of it.";
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Operators", new Type(SANS_BOLD, 30, 16), LEFT, 100));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 150));
        glyphs.addAll(word("Unary Operators", new Type(SANS_BOLD, 21.2f, 12), LEFT, 200));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 250));
        glyphs.addAll(word("Increment Operators", new Type(SANS_BOLD, 16.9f, 10), LEFT, 300));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 350));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT,
                List.of(new Bookmark("Chapter 2 Operators", 1)))), List.of()).markdown();

        assertThat(markdown).startsWith("# Operators\n").contains("\n## Unary Operators\n", "\n### Increment Operators\n");
    }

    @Test
    void bodyTextLineEndingWithPageNumberIsKept() {
        // Решение владельца 30.11: строка основного шрифта внизу страницы 61 с «61» на конце — текст, не колонтитул.
        String[] heads = {"60 CHAPTER 1 Manage Azure identities", "Skill 1.1: Manage users CHAPTER 1 61",
                "62 CHAPTER 1 Manage Azure identities"};
        List<PdfPage> pages = new ArrayList<>();
        for (String head : heads) {
            List<Glyph> glyphs = new ArrayList<>(word(head, new Type(SERIF, 9, 5), LEFT, 40));
            glyphs.addAll(word("Body text of the page with enough words to be the main font of it.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 300));
            pages.add(new PdfPage(glyphs, List.of(), PAGE_HEIGHT));
        }
        List<Glyph> second = new ArrayList<>(pages.get(1).glyphs());
        second.addAll(word("and the value of the counter is 61", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 740));
        pages.set(1, new PdfPage(second, List.of(), PAGE_HEIGHT));

        String markdown = PdfMarkdown.build(pages, List.of()).markdown();

        assertThat(markdown).contains("the value of the counter is 61").doesNotContain("Skill 1.1");
    }

    @Test
    void smallCaptionLabelStaysWholeAtStartOfItsCaption() {
        // Pluta: метка «FIGURE 1-2» (7 пт) мельче текста подписи (8 пт) и основного (9 пт); первые буквы метки дальше
        // трёх основных размеров от начала текста подписи.
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Body text of the section with more words to be the main font.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100));
        glyphs.addAll(word("FIGURE 1-2", new Type(SERIF + "-Bold", 10, 5), LEFT, 200));
        glyphs.addAll(word("New Group blade in the Azure portal", new Type(SERIF, 13, 6), LEFT + 63, 200));
        glyphs.addAll(word("Body text goes on after the figure with the second paragraph.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200 + 2 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("**FIGURE 1-2** New Group blade in the Azure portal\n");
    }

    @Test
    void headingStyleFromBookmarksNoteAsParagraphSymbolBulletAndSyllableBreak() {
        // Lauret, глава 1: заголовки «FranklinGothic-DemiItal» (не «Bold»); заметка «NOTE» — обычный абзац (врезок нет,
        // решение владельца 02.12); маркер списка — знак Wingdings2 U+F0A1; перенос «con-» + «suming» — слово «consuming» есть в тексте.
        String demi = "FranklinGothic-DemiItal";
        String body = "Body text of the section with more words to be the main font of it.";
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("1.1.1 A web API is a remote interface", new Type(demi, 15, 9), LEFT, 100));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 140));
        glyphs.addAll(word("1.1.2 A web API uses the HTTP protocol", new Type(demi, 15, 9), LEFT, 190));
        glyphs.addAll(word("An application consuming an API may or may not have end", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 230));
        glyphs.addAll(word("users. An application con-", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 230 + LEADING));
        glyphs.addAll(word("suming an API is a client of it, which ends the paragraph here.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 230 + 2 * LEADING));
        glyphs.addAll(word("\uF0A1 A remote interface for applications", new Type(SERIF, 15, SERIF_WIDTH), LEFT + 20, 300));
        glyphs.addAll(word("1.1.3 A web API is an interface to an implementation", new Type(demi, 15, 9), LEFT, 350));
        glyphs.addAll(word("NOTE", new Type("FranklinGothic-Demi", 12, 8), LEFT + 20, 400));
        glyphs.addAll(word("A web API enables communication between mobile", new Type(SERIF, 15, SERIF_WIDTH), LEFT + 60, 400));
        glyphs.addAll(word("or web applications and their backends.", new Type(SERIF, 15, SERIF_WIDTH), LEFT + 20, 400 + LEADING));
        glyphs.addAll(word(body, new Type(SERIF, 15, SERIF_WIDTH), LEFT, 400 + 3 * LEADING));
        List<Bookmark> bookmarks = List.of(new Bookmark("1.1.1 A web API is a remote interface", 2),
                new Bookmark("1.1.2 A web API uses the HTTP protocol", 2));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT, bookmarks)), List.of()).markdown();

        assertThat(markdown).contains("## 1.1.1 A web API is a remote interface\n", "\n## 1.1.2 A web API uses the HTTP protocol\n",
                "\n## 1.1.3 A web API is an interface to an implementation\n",
                "An application consuming an API may or may not have end users. An application consuming an API is a client",
                "\n- A remote interface for applications\n",
                "\nNOTE A web API enables communication between mobile or web applications and their backends.\n\n" + body)
                .doesNotContain("\uF0A1");
    }

    @Test
    void runningHeadsAboveTextBlockAreRemovedEvenWhenMatchingBookmark() {
        // Lauret стр. 53: колонтитул «1.6 Designing APIs step by step 15» — тем же семейством и размером, что текст, но
        // жирным курсивом; на этой же странице начинается раздел 1.6 (закладка). Колонтитулы — всё выше блока текста
        // (Р9): убираются; заголовок внутри блока остаётся.
        String[] heads = {"12 CHAPTER 1 What is API design?", "1.5 How do we design web APIs? 13", "14 CHAPTER 1 What is API design?",
                "1.6 Designing APIs step by step 15"};
        List<PdfPage> pages = new ArrayList<>();
        for (int index = 0; index < heads.length; index++) {
            List<Glyph> glyphs = new ArrayList<>(word(heads[index], new Type(SERIF + "-BoldItalic", 15, SERIF_WIDTH), LEFT, 40));
            glyphs.addAll(word("Body text at the top of the text block of the page, main font.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 80));
            glyphs.addAll(word("Body text of the page with enough words to be the main font of it.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 300));
            List<Bookmark> bookmarks = List.of();
            if (index == heads.length - 1) {
                glyphs.addAll(word("1.6 Designing APIs step by step", new Type(SANS_BOLD, 21.2f, 12), LEFT, 200));
                bookmarks = List.of(new Bookmark("1.6 Designing APIs step by step", 2));
            }
            pages.add(new PdfPage(glyphs, List.of(), PAGE_HEIGHT, bookmarks));
        }

        String markdown = PdfMarkdown.build(pages, List.of()).markdown();

        assertThat(markdown).doesNotContain("step by step 15", "CHAPTER").contains("# 1.6 Designing APIs step by step\n");
    }

    @Test
    void numberAtLineStartInsideParagraphIsNotHangingLabel() {
        // Lauret стр. 44: «…The Kitchen Radar in figure / 1.5 has an interface…» — номер рисунка в начале строки, следующая
        // строка — у левого края: это продолжение абзаца, а не метка висячего отступа.
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Transposing the flaws we may find in APIs to an everyday object helps. The Kitchen Radar in figure", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100));
        glyphs.addAll(word("1.5 has an interface that doesn't help us determine what it is or how to operate it at", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + LEADING));
        glyphs.addAll(word("all, and pressing the button appears to start it, but it stops when we release the button.", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 100 + 2 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("in figure 1.5 has an interface").doesNotContain("figure\n");
    }

    @Test
    void answerWithOrdinarySpaceAfterNumberStartsParagraphAfterFullLine() {
        // Boyarsky 830, ответы стр. 1128: «4. B. The code…» — номер выступает влево, после него обычный пробел (уже порога
        // метки), строка выше — полная: ответ 4 приклеивался к ответу 3 (§125).
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(numbered("3.", "B. The first answer starts here and runs to the right edge of the", 200));
        glyphs.addAll(word("text column of the page, so this line is long and is full width.", ANSWER, ANSWER_TEXT, 200 + LEADING));
        glyphs.addAll(numbered("4.", "B. The second answer must start its own paragraph and not join on", 200 + 2 * LEADING));
        glyphs.addAll(word("to the first answer, although the line above it is a full line.", ANSWER, ANSWER_TEXT, 200 + 3 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("edge of the text column", "full width.\n\n4. B. The second answer").doesNotContain("full width. 4.");
    }

    @Test
    void answerAtTopOfPageStartsParagraphWhenItHangsOutOfLastLineOfPreviousPage() {
        // Boyarsky 830 стр. 1144: ответ 16 — первая строка страницы; абзац прошлой страницы на ней не продолжается (§125).
        List<Glyph> first = new ArrayList<>(numbered("3.", "B. The first answer starts here and runs to the right edge of the", 200));
        first.addAll(word("text column of the page, so this line is long and is full width.", ANSWER, ANSWER_TEXT, 200 + LEADING));
        List<Glyph> second = new ArrayList<>(numbered("4.", "B. The second answer must start its own paragraph and not join on", 200));
        second.addAll(word("to the first answer, although the line above it is a full line.", ANSWER, ANSWER_TEXT, 200 + LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(first, List.of(), PAGE_HEIGHT), new PdfPage(second, List.of(), PAGE_HEIGHT)),
                List.of()).markdown();

        assertThat(markdown).contains("edge of the text column", "full width.\n\n4. B. The second answer").doesNotContain("full width. 4.");
    }

    @Test
    void numberUnderIndentedFirstLineOfParagraphStaysInParagraph() {
        // Красная строка: вторая строка абзаца начинается числом, текст после него — под отступом первой строки. Это не
        // пункт с висячим отступом: прошлая строка — первая строка абзаца (§125).
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("As the previous chapter shows, the important thing to remember is item", ANSWER, LEFT + "12.".length() * ANSWER.width() + ANSWER_SPACE, 200));
        glyphs.addAll(numbered("12.", LEFT, "is the number of this example, and the line goes on with the text here", 200 + LEADING));
        glyphs.addAll(word("so the number at the start of the second line is part of the sentence.", ANSWER, LEFT, 200 + 2 * LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("remember is item 12. is the number");
    }

    @Test
    void codeWordEndingSentenceIsTextNotCodeBlock() {
        // Boyarsky 830 стр. 1021: «…two files, Bear.java and / Bear.class.» — во второй строке только слово кода и точка
        // обычным шрифтом: конец предложения, а не строка кода (§127).
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(word("Finally, the animals directory contains two files, Bear.java and", new Type(SERIF, 15, SERIF_WIDTH), LEFT, 200));
        glyphs.addAll(word("Bear.class", new Type(MONO, 15, MONO_WIDTH), LEFT, 200 + LEADING));
        glyphs.addAll(word(".", new Type(SERIF, 15, SERIF_WIDTH), LEFT + "Bear.class".length() * MONO_WIDTH, 200 + LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("Bear.java and `Bear.class`.").doesNotContain("```");
    }

    @Test
    void optionsWithCodeAfterPlainNumberAreItemsNotCodeBlock() {
        // Boyarsky 830 стр. 134: номер варианта обычным шрифтом, за ним код. Длинный вариант («3. var evening = 2;…») —
        // моноширинных больше 90 % — уходил в блок кода, короткие оставались пунктами (§129).
        List<Glyph> glyphs = new ArrayList<>();
        String[] options = {"var spring = null;", "var evening = 2; evening = null;", "var night = Integer.valueOf(3);"};
        for (int index = 0; index < options.length; index++) {
            float bottom = 200 + index * LEADING;
            glyphs.addAll(word((index + 1) + ".", new Type(SERIF, 15, SERIF_WIDTH), LEFT, bottom));
            glyphs.addAll(word(options[index], new Type(MONO, 15, MONO_WIDTH), LEFT + 3 * SERIF_WIDTH, bottom));
        }

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("1. `var spring = null;`", "2. `var evening = 2; evening = null;`",
                "3. `var night = Integer.valueOf(3);`").doesNotContain("```");
    }

    @Test
    void questionAfterOneLineOptionStartsParagraph() {
        // Boyarsky 830 стр. 134: последний вариант ответа в одну строку («8. …» с x 117), за ним следующий вопрос левее
        // («9. Which…» с x 90), после номера — обычный пробел: вопрос приклеивался к варианту (§129).
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(numbered("8.", 117, "var morning = \"\"; morning = null;", 200));
        glyphs.addAll(numbered("9.", 90, "Which of the following is correct?", 200 + LEADING));

        String markdown = PdfMarkdown.build(List.of(new PdfPage(glyphs, List.of(), PAGE_HEIGHT)), List.of()).markdown();

        assertThat(markdown).contains("morning = null;\n\n9. Which of the following is correct?");
    }

    private static List<Glyph> numbered(String label, String text, float bottom) {
        return numbered(label, ANSWER_LEFT, text, bottom);
    }

    /**
     * Строка ответа, как у Boyarsky 830: номер у края {@code left}, знак пробела шириной {@link #ANSWER_SPACE}, затем текст.
     */
    private static List<Glyph> numbered(String label, float left, String text, float bottom) {
        float space = left + label.length() * ANSWER.width();
        List<Glyph> glyphs = new ArrayList<>(word(label, ANSWER, left, bottom));
        glyphs.add(new Glyph(" ", new Area(space, bottom - ANSWER.size(), space + ANSWER_SPACE, bottom), ANSWER.size(), ANSWER.font()));
        glyphs.addAll(word(text, ANSWER, space + ANSWER_SPACE, bottom));
        return glyphs;
    }

    /** Слово или строка: буквы одна за другой, пробел — пустое место шириной в букву. */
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
     * Набор букв слова в тесте.
     *
     * @param font  имя шрифта
     * @param size  размер
     * @param width ширина буквы
     */
    private record Type(String font, float size, float width) {
    }
}
