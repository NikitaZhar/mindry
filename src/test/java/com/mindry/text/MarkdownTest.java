package com.mindry.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Деление текста Markdown по заголовкам и превращение в очищенный HTML. */
class MarkdownTest {

    @Test
    void topLevelIsLargestHeadingAndOnlyThreeLevelsBecomeSections() {
        Markdown.Split split = Markdown.split("""
                ## Operators
                Intro
                ### Unary
                #### Increment
                ##### Small note
                Text
                """);

        assertThat(split.leading()).isEmpty();
        assertThat(split.parts()).extracting(Markdown.Part::title).containsExactly("Operators", "Unary", "Increment");
        assertThat(split.parts()).extracting(Markdown.Part::depth).containsExactly(0, 1, 2);
        assertThat(split.parts().get(2).markdown()).isEqualTo("##### Small note\nText");
    }

    @Test
    void partOfBookStandsUnderOneHeading() {
        assertThat(Markdown.underOneHeading("# 1.1 Types\n\nText\n\n## Note\n\nMore", "1.1 Types"))
                .isEqualTo("# 1.1 Types\n\nText\n\n## Note\n\nMore");
        // Cosmina: текст над названием главы — под него.
        assertThat(Markdown.underOneHeading("© Author\n\n# 1. Intro\n\nText\n\n## Note\n\nMore", "1. Intro"))
                .isEqualTo("# 1. Intro\n\n© Author\n\nText\n\n## Note\n\nMore");
        // Mughal: «Appendix A» и название — два заголовка одного уровня.
        assertThat(Markdown.underOneHeading("# Appendix A\n\n# Topics\n\nText", "Appendix A. Topics"))
                .isEqualTo("# Appendix A. Topics\n\n## Appendix A\n\n## Topics\n\nText");
        assertThat(Markdown.underOneHeading("Only text", "Cover")).isEqualTo("# Cover\n\nOnly text");
    }

    @Test
    void topLinesAreWhereTopSectionsStart() {
        assertThat(Markdown.topLines("Intro\n## One\n### Inner\n```\n## code\n```\n## Two")).containsExactly(1, 6);
        assertThat(Markdown.topLines("## First\n# Second")).containsExactly(0, 1);
        assertThat(Markdown.topLines("Text")).isEmpty();
    }

    @Test
    void codeBlockRightAfterListMarkerIsCodeAndDoesNotTurnTheRestInsideOut() {
        // §230, ответы Mughal: код — сразу после «1. », конец блока — с отступом пункта, у вложенного — больше трёх.
        Markdown.Split split = Markdown.split("""
                # Localization
                1. ```
                   # File: a.properties
                   ```
                2. Answer
                  1. ```java
                     int value;
                     ```
                ```not a fence``` text
                ```
                # File: b.properties
                ```
                ## Summary
                Done.
                """);

        assertThat(split.parts()).extracting(Markdown.Part::title).containsExactly("Localization", "Summary");
    }

    @Test
    void hashInsideCodeBlockIsNotHeading() {
        Markdown.Split split = Markdown.split("""
                # Shell
                ```bash
                # comment, not a heading
                az login
                ```
                """);

        assertThat(split.parts()).hasSize(1);
        assertThat(split.parts().getFirst().markdown()).contains("# comment, not a heading");
    }

    @Test
    void hashAtEndOfWordStaysInHeadingClosingHashesAfterSpaceDoNot() {
        assertThat(Markdown.split("# Learn C#\n# F# и C# ##\n").parts()).extracting(Markdown.Part::title)
                .containsExactly("Learn C#", "F# и C#");
        assertThat(Markdown.demoteHeadings("# Learn C#\ntext\n", 2)).isEqualTo("## Learn C#\ntext\n");
    }

    @Test
    void subsectionWithoutSectionAboveStaysHeadingInChapterText() {
        List<Markdown.Part> parts = Markdown.nested(Markdown.split("""
                # Глава
                Вступление.
                ### Навыки главы
                - Skill 1.1
                ## Раздел 1
                ### Подраздел
                Текст.
                """));

        assertThat(parts).extracting(Markdown.Part::title).containsExactly("Глава", "Раздел 1", "Подраздел");
        assertThat(parts.getFirst().markdown()).isEqualTo("Вступление.\n\n### Навыки главы\n\n- Skill 1.1");
        assertThat(parts.get(2).depth()).isEqualTo(2);
    }

    @Test
    void mergedSubsectionKeepsItsHeadingLevelAndPageAddress() {
        // Аудит §55, п. 7: текст главы с «##»; влитый «####» остаётся «####», пометка адреса страницы — под ним.
        List<Markdown.Part> parts = Markdown.nested(Markdown.split("""
                ## Глава
                Вступление.
                #### Деталь
                <!-- source: https://learn.microsoft.com/a -->
                Текст детали.
                """));

        assertThat(parts).hasSize(1);
        assertThat(parts.getFirst().markdown()).isEqualTo(
                "Вступление.\n\n#### Деталь\n<!-- source: https://learn.microsoft.com/a -->\n\nТекст детали.");
    }

    @Test
    void textBeforeFirstHeadingIsLeading() {
        assertThat(Markdown.split("Copied text\n# Heading").leading()).isEqualTo("Copied text");
    }

    @Test
    void htmlHasTablesAndCodeButNoScripts() {
        String html = Markdown.toHtml("""
                | Operator | Example |
                |---|---|
                | ++ | a++ |

                <script>alert(1)</script>
                """);

        assertThat(html).contains("<table>", "<th>Operator</th>", "<td>a++</td>").doesNotContain("script", "alert");
    }

    @Test
    void obsidianCalloutBecomesNoteBlockAndPlainQuoteStays() {
        String html = Markdown.toHtml("""
                > [!TIP] Remember
                > Use `var` only for local variables.

                > [!note]
                > Classic mode only.

                > Just a quote.
                """);

        assertThat(html).contains("<div class=\"callout callout-tip\">", "<p class=\"callout-title\">Remember</p>",
                "<code>var</code>", "<div class=\"callout callout-note\">", "<p class=\"callout-title\">Note</p>",
                "<blockquote>").doesNotContain("[!");
    }

    @Test
    void calloutTitleLineWithEmphasisStaysOneLine() {
        String html = Markdown.toHtml("""
                > [!NOTE] AI is not *The Design of Web APIs with AI*. The book focuses on principles.
                > Second line.
                """);

        assertThat(html).contains("<p class=\"callout-title\">AI is not <em>The Design of Web APIs with AI</em>. The book focuses on principles.</p>",
                "Second line.");
    }

    @Test
    void calloutMarkWithHardBreakKeepsKindTitle() {
        String html = Markdown.toHtml("> [!NOTE]\\\n> Body text.\n");

        assertThat(html).contains("<p class=\"callout-title\">Note</p>", "Body text.").doesNotContain("<br");
    }

    @Test
    void previewMarksTopBlocksWithTheirFirstLine() {
        String html = Markdown.previewHtml("# Title\n\nText\n\n```java\nint a;\n```\n");

        assertThat(html).contains("<h1 data-line=\"0\">", "<p data-line=\"2\">", "<pre data-line=\"4\">");
        assertThat(Markdown.toHtml("# Title")).doesNotContain("data-line");
    }

    @Test
    void headingsOfSiteTextGoBelowSectionLevels() {
        String text = "Intro.\n\n## Private cloud\n\nText.\n\n### Detail\n\n```\n## not a heading\n```\n";

        assertThat(Markdown.demoteHeadings(text, 4))
                .isEqualTo("Intro.\n\n#### Private cloud\n\nText.\n\n##### Detail\n\n```\n## not a heading\n```\n");
        assertThat(Markdown.demoteHeadings("#### Already deep\n", 4)).isEqualTo("#### Already deep\n");
    }

    @Test
    void textForChapterSplitsTwoLevels() {
        Markdown.Split split = Markdown.split("# Page\nA.\n## Part\nB.\n### Detail\nC.", 2);

        assertThat(split.parts()).extracting(Markdown.Part::title).containsExactly("Page", "Part");
        assertThat(split.parts().get(1).markdown()).isEqualTo("B.\n### Detail\nC.");
    }

    @Test
    void sectionTitleIsPlainText() {
        assertThat(Markdown.split("# The `ResourceLoader` Interface\nText.").parts().getFirst().title())
                .isEqualTo("The ResourceLoader Interface");
        assertThat(Markdown.plainTitle("Using **bold** and *italic* with [a link](https://x.io) and SCOPE_SESSION \\*"))
                .isEqualTo("Using bold and italic with a link and SCOPE_SESSION *");
    }

    @Test
    void pageAddressUnderHeadingBecomesOriginOfPart() {
        Markdown.Split split = Markdown.split("""
                # The IoC Container
                <!-- source: https://docs.spring.io/core/beans.html -->

                Intro.
                ## Dependencies
                <!-- source: https://docs.spring.io/core/beans/dependencies.html -->
                ## Bean Scopes
                Text.
                """);

        assertThat(split.parts()).extracting(Markdown.Part::origin).containsExactly(
                "https://docs.spring.io/core/beans.html", "https://docs.spring.io/core/beans/dependencies.html", null);
        assertThat(split.parts()).extracting(Markdown.Part::markdown).containsExactly("Intro.", "", "Text.");
        assertThat(Markdown.toHtml("<!-- source: https://x.io -->\n\nText.")).isEqualTo("<p>Text.</p>");
    }
}
