package com.mindry.study;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mindry.library.OutlineNode;
import com.mindry.library.Section;
import com.mindry.library.SectionHeading;
import com.mindry.library.SectionKind;
import com.mindry.library.SectionNotes;
import com.mindry.library.SectionPosition;
import com.mindry.library.SectionService;
import com.mindry.library.Source;
import com.mindry.library.SourceCard;
import com.mindry.library.SourceKind;

/** Правила {@link PlanService} без базы: репозиторий и оглавление библиотеки заменены заглушками Mockito. */
class PlanServiceTest {

    private PlanRepository repository;
    private SectionService sections;
    private PlanService service;

    @BeforeEach
    void setUp() {
        repository = mock(PlanRepository.class);
        sections = mock(SectionService.class);
        service = new PlanService(repository, sections);
    }

    @Test
    void fileWithByteOrderMarkBecomesCleanPlanFileWithoutPlanNodesIsRejected() {
        assertThat(service.fromFile("﻿## Этап 1\n- [Курс](https://a.b)\n".getBytes(StandardCharsets.UTF_8)))
                .isEqualTo("# Этап 1\n\n- [Курс](https://a.b)");
        // Этапы того же уровня, что заголовок плана, — вне плана: одни «Источники» планом не считаются.
        byte[] onlySources = "# Анализ\n- [Книга](https://a.b/c)\n\n# Учебный план\n\n# Этап 1\n- m\n"
                .getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> service.fromFile(onlySources)).isInstanceOf(PlanException.class);
    }

    @Test
    void saveStripsTextNullIsEmptyMissingTopicIsNotFound() {
        when(repository.updatePlan(eq(5L), anyString())).thenReturn(1);
        when(repository.updatePlan(eq(9L), anyString())).thenReturn(0);

        service.save(5, "\n  # Этап 1\n\n");
        service.save(5, null);

        verify(repository).updatePlan(5, "# Этап 1");
        verify(repository).updatePlan(5, "");
        assertThatThrownBy(() -> service.save(9, "# Этап")).isInstanceOf(TopicNotFoundException.class);
    }

    @Test
    void planIsTreeWithHtmlAndLibraryLinksKnowThePlan() {
        when(sections.existing(java.util.Set.of(45L))).thenReturn(java.util.Set.of(45L));
        Plan plan = service.plan(7, "Вступление\n\n# Этап 1\n- 📖 [Глава](/sections/45) — Книга\n## 1.1 Сети\n");

        assertThat(plan.leadingHtml()).contains("Вступление");
        assertThat(plan.items()).extracting(PlanItem::title).containsExactly("Этап 1");
        PlanItem stage = plan.items().get(0);
        assertThat(stage.html()).contains("/sections/45?plan=7", "from=45", "<span class=\"library-mark\">Библиотека</span>");
        assertThat(stage.children()).singleElement().satisfies(section -> assertThat(section.html()).isEmpty());
        assertThat(service.plan(7, "").isEmpty()).isTrue();
    }

    @Test
    void libraryMarkAtEndOfTextIsWrappedToo() {
        when(sections.existing(java.util.Set.of(45L))).thenReturn(java.util.Set.of(45L));
        Plan plan = service.plan(7, "# Этап\n- 📖[Глава](/sections/45)\n- **📖**\n- Обозначения: 📘 · 📖\n");

        assertThat(plan.items().get(0).html()).contains("<span class=\"library-mark\">Библиотека</span><a",
                "<strong><span class=\"library-mark\">Библиотека</span></strong>", "📘 · <span class=\"library-mark\">Библиотека</span>");
    }

    @Test
    void libraryMarkInLinkTitleStaysInsideAttribute() {
        Plan plan = service.plan(7, "# Этап\n- Тема — [сайт](https://site.org/ \"📖 подпись\")\n");

        assertThat(plan.items().get(0).html()).contains("title=\"📖 подпись\"", ">сайт</a>")
                .doesNotContain("library-mark");
    }

    @Test
    void libraryChoicesFollowOutlineWithLinesToInsert() {
        Section chapter = section(10, null, "Глава 1");
        Section part = section(11, 10L, "1.1 Операторы");
        when(sections.outline(3)).thenReturn(List.of(new OutlineNode(chapter, List.of(new OutlineNode(part, List.of())))));
        Source source = new Source(3, new SourceCard("Kelly", SourceKind.BOOK, "Azure", null, null), LocalDate.of(2026, 11, 30));

        List<LibraryChoice> choices = service.libraryChoices(source);

        assertThat(choices).singleElement().satisfies(choice -> {
            assertThat(choice.title()).isEqualTo("Глава 1");
            assertThat(choice.line()).isEqualTo("- 📖 [Глава 1](/sections/10) — Kelly");
            assertThat(choice.children()).extracting(LibraryChoice::line)
                    .containsExactly("- 📖 [1.1 Операторы](/sections/11) — Kelly");
        });
    }

    private static Section section(long id, Long parentId, String title) {
        return new Section(id, new SectionPosition(3, parentId, 0), new SectionHeading(SectionKind.TEXT, title, "text:" + id),
                new SectionNotes(null, List.of()), false);
    }

    @Test
    void linkToDeletedSectionIsMarked() {
        when(sections.existing(java.util.Set.of(45L, 46L))).thenReturn(java.util.Set.of(45L));

        Plan plan = service.plan(7, "# Этап\n- 📖 [Глава](/sections/45) — Книга\n- 📖 [Раздел](/sections/46) — Книга\n");

        String html = plan.items().get(0).html();
        assertThat(html).contains("/sections/45?plan=7", "Раздел <em>(раздел удалён)</em>").doesNotContain("/sections/46");
    }
}
