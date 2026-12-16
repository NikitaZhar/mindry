package com.mindry.study;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

/** Сохранённый текст плана {@link PlanText}: дерево, пункты и уровни, строки и пометки ссылок на библиотеку. */
class PlanTextTest {

    private static final Map<Long, String> BOOKS = Map.of(45L, "Boyarsky", 46L, "Mughal");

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
    void libraryLineLinksSectionPageAndEscapesBrackets() {
        assertThat(PlanText.libraryLine("Arrays [] and \\ paths", 45))
                .isEqualTo("- [Arrays \\[\\] and \\\\ paths](/sections/45)");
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
    void savedLinksLoseMarkAndTheirBookButKeepOwnNote() {
        // Книга переносом «\\» продолжает пункт; ссылка в коде и внутри строки не трогается.
        String plan = """
                # Списки
                - Тема\\
                  📖 [List](/sections/45) — Boyarsky\\
                  📖 [Map](/sections/46) — Mughal
                - 📖 [Set](/sections/45) — читать до стр. 10
                - Теория: 📖 [List](/sections/45)
                ```
                - 📖 [List](/sections/45) — Boyarsky
                ```""";

        assertThat(PlanText.withShortLinks(plan, BOOKS)).isEqualTo("""
                # Списки
                - Тема\\
                  [List](/sections/45)\\
                  [Map](/sections/46)
                - [Set](/sections/45) — читать до стр. 10
                - Теория: 📖 [List](/sections/45)
                ```
                - 📖 [List](/sections/45) — Boyarsky
                ```""");
    }

    @Test
    void bookIsShownOnlyWhereOneItemHasSeveralBooks() {
        assertThat(PlanText.withShownLinks("""
                # Списки
                - [List](/sections/45)
                - [Map](/sections/46)
                # Множества
                - [Set](/sections/45)
                - [Удалён](/sections/47)""", BOOKS)).isEqualTo("""
                # Списки
                - [List](/sections/45) — Boyarsky
                - [Map](/sections/46) — Mughal
                # Множества
                - [Set](/sections/45)
                - [Удалён](/sections/47)""");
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

    @Test
    void placesAreHeadingsInOrderGroupsAndItems() {
        assertThat(PlanText.places("Intro\n# 1. Java\n## 1.1 `Types`\ntext\n# 2. Maven")).containsExactly(
                new PlanText.Place(1, 1, "1. Java", false), new PlanText.Place(2, 2, "1.1 Types", true),
                new PlanText.Place(3, 1, "2. Maven", true));
    }

    @Test
    void newItemsStandAfterEverythingUnderHeadingMaterialAfterItsOwnText() {
        String plan = "# 1. Java\n- link\n\n## 1.1 Types\n- types\n\n# 2. Maven";

        assertThat(PlanText.withAdded(plan, 1, "## New", false))
                .isEqualTo("# 1. Java\n- link\n\n## 1.1 Types\n- types\n\n## New\n\n# 2. Maven");
        assertThat(PlanText.withAdded(plan, 1, "- more", true))
                .isEqualTo("# 1. Java\n- link\n- more\n\n## 1.1 Types\n- types\n\n# 2. Maven");
        assertThat(PlanText.withAdded(plan, 3, "- pom", true)).isEqualTo(plan + "\n- pom");
        assertThat(PlanText.withAdded(plan, PlanText.END, "# 3. Git", false)).isEqualTo(plan + "\n\n# 3. Git");
        assertThat(PlanText.withAdded("", PlanText.END, "# 3. Git", false)).isEqualTo("# 3. Git");
    }
}
