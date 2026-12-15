package com.mindry.study;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Сохранённый текст плана {@link PlanText}: дерево, пункты и уровни, строки и пометки ссылок на библиотеку. */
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

    @Test
    void itemsAreHeadingsWithoutNestedHeadingsInPlanOrder() {
        String plan = """
                Вступление
                # 2. Identity
                ## 2.1 Основы **Entra ID**
                - 📖 [Глава](/sections/45) — Книга
                ## 2.2 Пользователи
                ```
                ## не заголовок
                ```
                # 3. Доступ""";

        assertThat(PlanText.itemTitles(plan)).containsExactly("2.1 Основы Entra ID", "2.2 Пользователи", "3. Доступ");
        PlanText.Section group = PlanText.outline(plan).sections().get(0);
        assertThat(group.isItem()).isFalse();
        assertThat(group.children()).allMatch(PlanText.Section::isItem);
    }

    @Test
    void topLevelIsLiftedToOneHashCodeIsUntouched() {
        assertThat(PlanText.withTopLevel("Текст\n## Этап\n### 1.1\n```\n## код\n```"))
                .isEqualTo("Текст\n# Этап\n## 1.1\n```\n## код\n```");
        assertThat(PlanText.withTopLevel("# Этап\n## 1.1")).isEqualTo("# Этап\n## 1.1");
        assertThat(PlanText.withTopLevel("без заголовков")).isEqualTo("без заголовков");
    }

    @Test
    void libraryLinesAreSeparatedFromTextInOrder() {
        // Материал строкой списка и продолжением пункта (перенос «\\» над ним уходит); ссылка внутри строки и в коде — текст.
        assertThat(PlanText.pieces("""
                - Списки\\
                  📖 [Using \\[List\\]](/sections/45) — Boyarsky, Java SE 21
                - 📖 [Map](/sections/46)
                - **Теория** — [Set](/sections/47)
                ```
                - 📖 [Код](/sections/48)
                ```
                """)).containsExactly(
                new PlanText.Piece("- Списки", null),
                new PlanText.Piece(null, new PlanText.Link(45, "Using [List]", "Boyarsky, Java SE 21")),
                new PlanText.Piece(null, new PlanText.Link(46, "Map", "")),
                new PlanText.Piece("- **Теория** — [Set](/sections/47)\n```\n- 📖 [Код](/sections/48)\n```", null));
        assertThat(PlanText.pieces("\n")).isEmpty();
    }
}
