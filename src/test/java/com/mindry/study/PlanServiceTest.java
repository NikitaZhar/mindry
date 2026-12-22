package com.mindry.study;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.mindry.library.OutlineNode;
import com.mindry.library.Section;
import com.mindry.library.SectionHeading;
import com.mindry.library.SectionKind;
import com.mindry.library.SectionNotes;
import com.mindry.library.SectionPosition;
import com.mindry.library.SectionService;
import com.mindry.quiz.BlockState;
import com.mindry.quiz.QuizService;

/** Правила {@link PlanService} без базы: репозиторий и оглавление библиотеки заменены заглушками Mockito. */
class PlanServiceTest {

    private PlanRepository repository;
    private ItemRepository items;
    private SectionService sections;
    private QuizService quiz;
    private PlanService service;

    @BeforeEach
    void setUp() {
        repository = mock(PlanRepository.class);
        items = mock(ItemRepository.class);
        sections = mock(SectionService.class);
        quiz = mock(QuizService.class);
        service = new PlanService(repository, items, sections, quiz,
                new TransactionTemplate(mock(PlatformTransactionManager.class)));
    }

    @Test
    void saveStripsTextLiftsTopLevelNullIsEmptyMissingTopicIsNotFound() {
        when(repository.findPlan(5)).thenReturn(Optional.of(""));
        when(repository.findPlan(9)).thenReturn(Optional.empty());

        service.save(5, "\n  ## Этап 1\n### 1.1 Сети\n\n");
        service.save(5, null);

        verify(repository).updatePlan(5, "# Этап 1\n## 1.1 Сети");
        verify(items).insert(5, 0, "1.1 Сети");
        verify(repository).updatePlan(5, "");
        assertThatThrownBy(() -> service.save(9, "# Этап")).isInstanceOf(TopicNotFoundException.class);
        verify(items, never()).insert(eq(9L), anyInt(), anyString());
    }

    @Test
    void sectionsAreAddedUnderChosenHeadingOrRefusedWithoutSaving() {
        when(repository.findPlan(5)).thenReturn(Optional.of("# 1. Java\n\n# 2. Maven"));
        when(sections.outline(3)).thenReturn(List.of(new OutlineNode(section(10, null, "Глава 1"), List.of())));

        service.add(5, new PlanAddForm(3, List.of(10L), "1:1. Java", false, null));

        verify(repository).updatePlan(5, "# 1. Java\n\n## Глава 1\n- [Глава 1](/sections/10)\n\n# 2. Maven");

        // Ничего не отмечено; материал без пункта; заголовок с открытия окна переименован.
        for (PlanAddForm refused : List.of(new PlanAddForm(3, null, null, false, null),
                new PlanAddForm(3, List.of(10L), "", true, null), new PlanAddForm(3, List.of(10L), "1:Java", false, null))) {
            assertThatThrownBy(() -> service.add(5, refused)).isInstanceOf(PlanException.class);
        }
        verify(repository).updatePlan(eq(5L), anyString());
    }

    @Test
    void saveKeepsRenamedItemsMovesOthersAddsNew() {
        when(repository.findPlan(5)).thenReturn(Optional.of("старый"));
        when(items.list(5)).thenReturn(List.of(new ItemRepository.StoredItem(30, "Сети"),
                new ItemRepository.StoredItem(31, "Группы"), new ItemRepository.StoredItem(32, "Роли")));

        service.save(5, "# Этап\n## Сети\n## Группы и пользователи\n## Политики\n## Роли\n");

        verify(items, never()).update(eq(30L), anyInt(), anyString());
        verify(items).update(31, 1, "Группы и пользователи");
        verify(items).insert(5, 2, "Политики");
        verify(items).update(32, 3, "Роли");
        verify(items, never()).delete(anyLong(), anyCollection());
    }

    @Test
    void unchangedItemsAreNotRewrittenGoneOnesAreDeleted() {
        when(repository.findPlan(5)).thenReturn(Optional.of("старый"));
        when(items.list(5)).thenReturn(List.of(new ItemRepository.StoredItem(30, "Сети"),
                new ItemRepository.StoredItem(31, "Группы")));

        service.save(5, "# Сети");

        verify(items, never()).update(anyLong(), anyInt(), anyString());
        verify(items).delete(5, Set.of(31L));
    }

    /** HTML текста прямо под первым заголовком плана. */
    private static String firstText(Plan plan) {
        return plan.items().getFirst().sections().getFirst().parts().getFirst().html();
    }

    @Test
    void twoTopLevelsAreListDeeperOnesAreSectionsWithBlocks() {
        when(sections.books(Set.of(45L, 46L, 47L))).thenReturn(Map.of(45L, "Boyarsky", 46L, "Mughal"));
        when(quiz.states(Set.of(45L, 46L))).thenReturn(Map.of(
                45L, new BlockState(12, 12, 3, LocalDateTime.of(2026, 12, 15, 9, 0))));

        when(sections.withConcepts(anyCollection())).thenReturn(Set.of(46L));

        Plan plan = service.plan(7, """
                Вступление

                # Комментарии
                Текст
                # 1. Java
                ## 1.1 Java для серверного приложения
                ### Коллекции
                - 📖 [List](/sections/45) — Boyarsky
                - [Map](/sections/46)
                #### Порядок
                - 📖 [Sorting](/sections/47) — Boyarsky
                ### Неизменяемость
                ## 1.2 Maven
                """);

        assertThat(plan.leadingHtml()).contains("Вступление");
        assertThat(plan.items()).extracting(Plan.Item::title).containsExactly("Комментарии", "1. Java");
        Plan.Item group = plan.items().get(1);
        assertThat(group.sections()).isEmpty();      // своего текста нет — справа показывать нечего
        assertThat(group.repeat()).isTrue();
        Plan.Item item = group.children().getFirst();
        assertThat(item.number()).isEqualTo(3);      // номера — по порядку строк списка
        assertThat(item.repeat()).isTrue();
        assertThat(item.sections()).extracting(Plan.Section::title).containsExactly("Коллекции", "Порядок", "Неизменяемость");
        assertThat(item.sections().getFirst().parts()).extracting(Plan.Part::block).containsExactly(
                new Plan.Block(new PlanText.Link(45, "List", "Boyarsky"), "Boyarsky", "Boyarsky",
                        new BlockState(12, 12, 3, LocalDateTime.of(2026, 12, 15, 9, 0)), false),
                new Plan.Block(new PlanText.Link(46, "Map", ""), "Mughal", "Mughal", BlockState.EMPTY, true));      // понятия есть (§238)
        assertThat(item.sections().get(1).parts().getFirst().block().exists()).isFalse();      // раздел удалён
        assertThat(item.namedByBlock()).isFalse();      // несколько разделов — название пункта над ними (§240)
        assertThat(item.sections().get(2).parts()).isEmpty();      // «нет теории»
        // Пустой пункт — тоже «нет теории», повторять нечего.
        Plan.Item empty = group.children().get(1);
        assertThat(empty.sections()).containsExactly(new Plan.Section(null, List.of()));
        assertThat(empty.repeat()).isFalse();
        assertThat(service.plan(7, "").isEmpty()).isTrue();
    }

    @Test
    void itemOfOneSectionWithItsTitleIsNamedByBlock() {
        when(sections.books(Set.of(45L, 46L))).thenReturn(Map.of(45L, "Boyarsky", 46L, "Boyarsky"));

        Plan plan = service.plan(7, "# Chapter 1\n## List\n- [List](/sections/45)\n## Maps\n- [Map](/sections/46)\n");

        assertThat(plan.items().getFirst().children()).extracting(Plan.Item::namedByBlock).containsExactly(true, false);
    }

    @Test
    void libraryLinkInsideTextLineStaysTextWithPlanContextAndMark() {
        when(sections.books(Set.of(45L))).thenReturn(Map.of(45L, "Boyarsky"));

        Plan plan = service.plan(7, "# Этап\n- Теория: 📖 [Глава](/sections/45)\n- **📖**\n- Обозначения: 📘 · 📖\n");

        assertThat(firstText(plan)).contains("/sections/45?plan=7", "from=45",
                "<span class=\"library-mark\">Библиотека</span> <a",
                "<strong><span class=\"library-mark\">Библиотека</span></strong>", "📘 · <span class=\"library-mark\">Библиотека</span>");
    }

    @Test
    void libraryMarkInLinkTitleStaysInsideAttribute() {
        Plan plan = service.plan(7, "# Этап\n- Тема — [сайт](https://site.org/ \"📖 подпись\")\n");

        assertThat(firstText(plan)).contains("title=\"📖 подпись\"", ">сайт</a>").doesNotContain("library-mark");
    }

    @Test
    void previewShowsLinksAsPlanPageAndSavingShortensThem() {
        when(repository.findPlan(5)).thenReturn(Optional.of(""));
        when(sections.books(Set.of(45L))).thenReturn(Map.of(45L, "Boyarsky"));
        String plan = "# Списки\n- 📖 [List](/sections/45) — Boyarsky";

        assertThat(service.preview(plan)).contains(">List</a>").doesNotContain("Boyarsky", "📖", "library-mark");
        service.save(5, plan);

        verify(repository).updatePlan(5, "# Списки\n- [List](/sections/45)");
    }

    private static Section section(long id, Long parentId, String title) {
        return new Section(id, new SectionPosition(3, parentId, 0), new SectionHeading(SectionKind.TEXT, title, "text:" + id),
                new SectionNotes(null));
    }

    @Test
    void linkToDeletedSectionInsideTextIsMarked() {
        when(sections.books(Set.of(46L))).thenReturn(Map.of());

        Plan plan = service.plan(7, "# Этап\n- Теория: [Раздел](/sections/46)\n");

        assertThat(firstText(plan)).contains("Раздел <em>(раздел удалён)</em>").doesNotContain("/sections/46");
    }
}
