package com.mindry.study;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Сохранённый текст плана {@link PlanText}: дерево, строки и пометки ссылок на библиотеку. */
class PlanTextTest {

    @Test
    void outlineNestsSectionsByHeadingLevelAndKeepsTextUnderHeadingAsIs() {
        PlanText.Outline outline = PlanText.outline("""
                Вступление

                # Этап 0. **Пререквизиты**
                - [x] 📘 [Курс](https://learn.microsoft.com/x): моё пояснение
                ## 0.1 Сети
                ```
                # не заголовок
                ```
                # Этап 1
                """);

        assertThat(outline.leading()).isEqualTo("Вступление");
        assertThat(outline.sections()).extracting(PlanText.Section::title).containsExactly("Этап 0. Пререквизиты", "Этап 1");
        PlanText.Section stage = outline.sections().get(0);
        assertThat(stage.markdown()).isEqualTo("- [x] 📘 [Курс](https://learn.microsoft.com/x): моё пояснение");
        assertThat(stage.children()).singleElement()
                .satisfies(section -> assertThat(section.markdown()).isEqualTo("```\n# не заголовок\n```"));
        assertThat(PlanText.outline("").sections()).isEmpty();
    }

    @Test
    void libraryLineLinksSectionPageWithSourceAndEscapesBrackets() {
        assertThat(PlanText.libraryLine("Arrays [] and \\ paths", 45, "OCP Java SE 21"))
                .isEqualTo("- 📖 [Arrays \\[\\] and \\\\ paths](/sections/45) — OCP Java SE 21");
    }

    @Test
    void sectionLinksGetPlanContextOtherLinksStayAsIs() {
        assertThat(PlanText.withPlanContext("- 📖 [Операторы](/sections/45) — OCP · [Сайт](https://x.org/sections/9)", 7))
                .isEqualTo("- 📖 [Операторы](/sections/45?plan=7&from=45) — OCP · [Сайт](https://x.org/sections/9)");
    }

    @Test
    void linkToDeletedSectionLosesLinkAndGetsMark() {
        String text = "- 📖 [Операторы](/sections/45) — OCP\n- 📖 [Arrays \\[\\]](/sections/46) — OCP";

        assertThat(PlanText.sectionIds(text)).containsExactly(45L, 46L);
        assertThat(PlanText.withDeletedMarked(text, java.util.Set.of(45L)))
                .isEqualTo("- 📖 [Операторы](/sections/45) — OCP\n- 📖 Arrays \\[\\] *(раздел удалён)* — OCP");
    }
}
