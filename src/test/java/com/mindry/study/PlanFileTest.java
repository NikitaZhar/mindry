package com.mindry.study;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Разбор файла учебного плана {@link PlanFile} — на тексте того же вида, что файлы «learning plans». */
class PlanFileTest {

    private static final String PLAN = """
            # Учебный план «Java в Azure»

            ## Содержание
            - [Часть B. Учебный план](#часть-b)

            # Часть A. Анализ
            ## A.1 Книги
            | Книга | Год |
            |---|---|
            | **Kelly. *Exam Ref*** (Packt) ([O'Reilly](https://oreilly.com/k)) | 2025 |
            | 1 | **Lauret** — [Manning](https://manning.com/l) |
            - Exam page: https://learn.microsoft.com/az-104/
            - [Повтор](https://oreilly.com/k): пояснение
            - 📗 Core Java

            # Часть B. Учебный план

            **Обозначения:** 📘 курс · ✅ проверь себя

            ---

            ## Блок I. Основы Java

            ### Этап 0. Пререквизиты (1–2 недели)

            Цель: инструменты.

            #### 0.1 Инструменты разработчика
            - Git: 📗 [Pro **Git**](https://git-scm.com/book/ru/v2), гл. 1–3 · GitHub: 📘 [GitHub Skills](https://skills.github.com/)
            - 📘 [Describe Azure](https://learn.microsoft.com/x): регионы, AZ. Модуль входит и в путь AZ-104.
            - 📗 K гл. 14 (раздел про Docker)
            - ✅ Объясните разницу
            - OWASP API Security Top 10:
              - API1 BOLA

            🧪 **Лаба 02a:** [Manage RBAC](https://lab.example/02a)
            1. [Practice Assessment](https://aka.ms/pa): стабильно ≥ 85%
            2. Каждую ошибку разбирайте по документации.
            > Врезка: [WAF](https://learn.microsoft.com/waf)
            | [Reliability](https://learn.microsoft.com/rel) | Этап 17 |
            ✅ Разбейте [сеть](https://example.com) на подсети.

            ```bash
            - [не материал](https://example.com)
            # не заголовок
            ```

            ### Этап 1. Язык

            ## Блок II. Spring

            # Часть C. Расписание
            ## Неделя 1
            """;

    @Test
    void takesOnlyPlanPartAndNestsNodesByHeadingLevel() {
        List<PlanFile.Node> roots = PlanFile.parse(PLAN);

        assertThat(roots).extracting(PlanFile.Node::title).containsExactly("Блок I. Основы Java", "Блок II. Spring");
        PlanFile.Node block = roots.get(0);
        assertThat(block.materials()).isEmpty();
        assertThat(block.children()).extracting(PlanFile.Node::title)
                .containsExactly("Этап 0. Пререквизиты (1–2 недели)", "Этап 1. Язык");
        PlanFile.Node stage = block.children().get(0);
        assertThat(stage.materials()).isEmpty();
        assertThat(stage.children()).extracting(PlanFile.Node::title).containsExactly("0.1 Инструменты разработчика");
    }

    @Test
    void materialsAreResourcesUpToTheirLinkWithoutExplanationsSelfCheckQuotesTablesAndCode() {
        PlanFile.Node section = PlanFile.parse(PLAN).get(0).children().get(0).children().get(0);

        assertThat(section.materials()).containsExactly(
                "Git: 📗 [Pro **Git**](https://git-scm.com/book/ru/v2)",
                "GitHub: 📘 [GitHub Skills](https://skills.github.com/)",
                "📘 [Describe Azure](https://learn.microsoft.com/x)",
                "📗 K гл. 14 (раздел про Docker)",
                "OWASP API Security Top 10:",
                "🧪 **Лаба 02a:** [Manage RBAC](https://lab.example/02a)",
                "[Practice Assessment](https://aka.ms/pa)");
        assertThat(section.children()).isEmpty();
    }

    @Test
    void alternativesJoinedInTextKeepAllLinksButLoseTrailingExplanation() {
        assertThat(PlanFile.materials("- IDE: [IntelliJ](https://jetbrains.com) или [VS Code](https://code.visualstudio.com): бесплатно"))
                .containsExactly("IDE: [IntelliJ](https://jetbrains.com) или [VS Code](https://code.visualstudio.com)");
    }

    @Test
    void cleanFileGivesSourcesThenHeadingsFromTopLevelAndMaterialsAsList() {
        assertThat(PlanFile.clean(PLAN)).startsWith("""
                # Источники

                **Обозначения:** 📘 курс · ✅ проверь себя

                ## Книги

                - **Kelly. *Exam Ref*** (Packt) ([O'Reilly](https://oreilly.com/k))
                - **Lauret** — [Manning](https://manning.com/l)
                - Exam page: <https://learn.microsoft.com/az-104/>

                # Блок I. Основы Java

                ## Этап 0. Пререквизиты (1–2 недели)

                ### 0.1 Инструменты разработчика

                - Git: 📗 [Pro **Git**](https://git-scm.com/book/ru/v2)
                - GitHub: 📘 [GitHub Skills](https://skills.github.com/)
                """).endsWith("""
                - [Practice Assessment](https://aka.ms/pa)

                ## Этап 1. Язык

                # Блок II. Spring""");
        assertThat(PlanFile.clean("Текст без заголовков")).isEmpty();
    }

    @Test
    void outlineNestsSectionsByHeadingLevelAndKeepsTextUnderHeadingAsIs() {
        PlanFile.Outline outline = PlanFile.outline("""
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
        assertThat(outline.sections()).extracting(PlanFile.Section::title).containsExactly("Этап 0. Пререквизиты", "Этап 1");
        PlanFile.Section stage = outline.sections().get(0);
        assertThat(stage.markdown()).isEqualTo("- [x] 📘 [Курс](https://learn.microsoft.com/x): моё пояснение");
        assertThat(stage.children()).singleElement()
                .satisfies(section -> assertThat(section.markdown()).isEqualTo("```\n# не заголовок\n```"));
        assertThat(PlanFile.outline("").sections()).isEmpty();
    }

    @Test
    void libraryLineLinksSectionPageWithSourceAndEscapesBrackets() {
        assertThat(PlanFile.libraryLine("Arrays [] and \\ paths", 45, "OCP Java SE 21"))
                .isEqualTo("- 📖 [Arrays \\[\\] and \\\\ paths](/sections/45) — OCP Java SE 21");
    }

    @Test
    void sectionLinksGetPlanContextOtherLinksStayAsIs() {
        assertThat(PlanFile.withPlanContext("- 📖 [Операторы](/sections/45) — OCP · [Сайт](https://x.org/sections/9)", 7))
                .isEqualTo("- 📖 [Операторы](/sections/45?plan=7&from=45) — OCP · [Сайт](https://x.org/sections/9)");
    }

    @Test
    void withoutPlanHeadingWholeFileIsPlan() {
        List<PlanFile.Node> roots = PlanFile.parse("""
                ## Этап 1
                - материал
                ## Этап 2
                """);

        assertThat(roots).extracting(PlanFile.Node::title).containsExactly("Этап 1", "Этап 2");
        assertThat(roots.get(0).materials()).containsExactly("материал");
    }
}
