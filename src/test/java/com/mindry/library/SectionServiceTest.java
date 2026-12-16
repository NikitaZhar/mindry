package com.mindry.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Правила импорта {@link SectionService} без базы и без сети: репозитории и загрузка — заглушки Mockito. */
class SectionServiceTest {

    private static final long SOURCE = 10;
    private static final String MODULE = "https://learn.microsoft.com/en-us/training/modules/intro-to-azure-cloud-shell/";
    private static final String UNIT = MODULE + "1-introduction";

    private SectionRepository sections;
    private AssetRepository assets;
    private SectionLoader loader;
    private SectionService service;

    @BeforeEach
    void setUp() {
        sections = mock(SectionRepository.class);
        assets = mock(AssetRepository.class);
        loader = mock(SectionLoader.class);
        SourceRepository sources = mock(SourceRepository.class);
        when(sources.findById(SOURCE)).thenReturn(Optional.of(new Source(SOURCE,
                new SourceCard("AZ-104", SourceKind.COURSE, "Azure", null, null), LocalDate.of(2026, 11, 26))));
        TransactionTemplate transactions = new TransactionTemplate(mock(PlatformTransactionManager.class));
        service = new SectionService(new LibraryRepositories(sections, assets, sources), loader, transactions,
                mock(ApplicationEventPublisher.class));
    }

    @Test
    void parentOfUnitIsItsModule() {
        assertThat(SectionService.parentAddress(UNIT)).isEqualTo(MODULE);
    }

    @Test
    void newModuleGoesLastAtTopWithUnitsInOrderAndLocalImages() {
        ImportedFile image = new ImportedFile(MODULE + "media/a.png", "image/png", new byte[] {1});
        ImportedSection unit = new ImportedSection(new SectionHeading(SectionKind.UNIT, "Introduction", UNIT),
                new SectionNotes(null), new UnitContent("<img src=\"" + image.url() + "\">", List.of(image)), List.of());
        ImportedSection module = new ImportedSection(new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE),
                new SectionNotes("About"), null, List.of(unit));
        when(loader.load(MODULE)).thenReturn(module);
        when(sections.findAt(SOURCE, null, MODULE)).thenReturn(Optional.empty());
        when(sections.nextOrd(SOURCE, null)).thenReturn(2);
        when(sections.insert(any(), eq(module.heading()), any(), isNull())).thenReturn(100L);
        when(sections.insert(any(), eq(unit.heading()), any(), anyString())).thenReturn(101L);
        when(assets.insert(SOURCE, 101L, image)).thenReturn(7L);

        service.importSection(SOURCE, MODULE);

        verify(sections, never()).delete(anyLong());
        verify(sections).insert(new SectionPosition(SOURCE, null, 2), module.heading(), module.notes(), null);
        verify(sections).insert(new SectionPosition(SOURCE, 100L, 0), unit.heading(), unit.notes(), unit.content().html());
        verify(sections).updateContent(101L, "<img src=\"/assets/7\">");
    }

    @Test
    void reimportKeepsPlaceOfSection() {
        ImportedSection module = new ImportedSection(new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE),
                new SectionNotes(null), null, List.of());
        SectionPosition place = new SectionPosition(SOURCE, 1L, 3);
        when(loader.load(MODULE)).thenReturn(module);
        when(sections.findAt(SOURCE, null, MODULE))
                .thenReturn(Optional.of(new Section(5, place, module.heading(), module.notes())));

        service.importSection(SOURCE, MODULE);

        verify(sections).delete(5);
        verify(sections).insert(place, module.heading(), module.notes(), null);
        verify(sections, never()).nextOrd(anyLong(), any());
    }

    @Test
    void unitWithoutItsModuleIsRejected() {
        ImportedSection unit = new ImportedSection(new SectionHeading(SectionKind.UNIT, "Introduction", UNIT),
                new SectionNotes(null), new UnitContent("", List.of()), List.of());
        when(loader.load(UNIT)).thenReturn(unit);
        when(sections.findByAddress(eq(SOURCE), anyString())).thenReturn(List.of());

        assertThatThrownBy(() -> service.importSection(SOURCE, UNIT))
                .isInstanceOf(ImportException.class)
                .hasMessageContaining(MODULE);
        verify(sections, never()).delete(anyLong());
    }

    @Test
    void unitGoesIntoEveryPlaceOfItsModule() {
        ImportedSection unit = new ImportedSection(new SectionHeading(SectionKind.UNIT, "Introduction", UNIT),
                new SectionNotes(null), new UnitContent("<p>Text</p>", List.of()), List.of());
        SectionHeading moduleHeading = new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE);
        Section inFundamentals = new Section(20, new SectionPosition(SOURCE, 1L, 0), moduleHeading,
                new SectionNotes(null));
        Section inAdministrator = new Section(30, new SectionPosition(SOURCE, 2L, 4), moduleHeading,
                new SectionNotes(null));
        SectionPosition oldPlace = new SectionPosition(SOURCE, 20L, 0);
        when(loader.load(UNIT)).thenReturn(unit);
        when(sections.findByAddress(SOURCE, MODULE)).thenReturn(List.of(inFundamentals, inAdministrator));
        when(sections.findAt(SOURCE, 20L, UNIT)).thenReturn(Optional.of(new Section(21, oldPlace, unit.heading(), unit.notes())));
        when(sections.findAt(SOURCE, 30L, UNIT)).thenReturn(Optional.empty());
        when(sections.nextOrd(SOURCE, 30L)).thenReturn(6);

        service.importSection(SOURCE, UNIT);

        verify(sections).delete(21);
        verify(sections).insert(oldPlace, unit.heading(), unit.notes(), "<p>Text</p>");
        verify(sections).insert(new SectionPosition(SOURCE, 30L, 6), unit.heading(), unit.notes(), "<p>Text</p>");
    }

    @Test
    void importIntoMissingSourceFails() {
        assertThatThrownBy(() -> service.importSection(99, MODULE)).isInstanceOf(SourceNotFoundException.class);
        verify(loader, never()).load(anyString());
    }

    @Test
    void textHeadingsBecomeSectionsWithTheirOwnText() {
        when(sections.nextOrd(SOURCE, null)).thenReturn(4, 5);
        when(sections.insert(any(), any(), any(), any())).thenReturn(60L, 61L, 62L, 63L);

        service.importText(SOURCE, null, """
                # Chapter 2 Operators
                Intro.
                ## Unary operators
                Text about **unary**.
                ### Increment
                ```java
                int a = 1;
                ```
                # Chapter 3 Decisions
                """, List.of());

        org.mockito.ArgumentCaptor<SectionPosition> position = org.mockito.ArgumentCaptor.forClass(SectionPosition.class);
        org.mockito.ArgumentCaptor<SectionHeading> heading = org.mockito.ArgumentCaptor.forClass(SectionHeading.class);
        org.mockito.ArgumentCaptor<String> html = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(sections, org.mockito.Mockito.times(4))
                .insert(position.capture(), heading.capture(), any(), html.capture());

        assertThat(heading.getAllValues()).extracting(SectionHeading::title)
                .containsExactly("Chapter 2 Operators", "Unary operators", "Increment", "Chapter 3 Decisions");
        assertThat(heading.getAllValues()).extracting(SectionHeading::kind).containsOnly(SectionKind.TEXT);
        assertThat(position.getAllValues()).containsExactly(
                new SectionPosition(SOURCE, null, 4), new SectionPosition(SOURCE, 60L, 0),
                new SectionPosition(SOURCE, 61L, 0), new SectionPosition(SOURCE, null, 5));
        assertThat(html.getAllValues().get(1)).isEqualTo("<p>Text about <strong>unary</strong>.</p>");
        assertThat(html.getAllValues().get(2)).contains("<code class=\"language-java\">int a = 1;");
        verify(sections).updateMarkdown(61L, "Text about **unary**.");
        verify(assets).deleteDrafts(SOURCE);
    }

    @Test
    void chapterShowsItsSectionsAndSectionShowsItsSubsections() {
        Section chapter = text(1, null, 0, "Introducing Spring");
        Section whatIs = text(2, 1L, 0, "What Is Spring?");
        Section evolution = inline(text(3, 2L, 0, "Evolution"));
        Section next = text(4, null, 1, "Getting Started");
        List<Section> all = List.of(next, evolution, whatIs, chapter);
        for (Section each : all) {
            when(sections.findById(each.id())).thenReturn(Optional.of(each));
        }
        when(sections.findBySource(SOURCE)).thenReturn(all);
        html(Map.of(1L, "<p>Intro</p>", 2L, "<p>Spring</p>", 3L, "<p>Evolution</p>"));

        SectionReading chapterPage = service.reading(1);
        SectionReading sectionPage = service.reading(2);

        // Флажков «Вопросы» нет, а текста для вопросов (не меньше 20 слов) — тоже: флажок поставить нельзя.
        assertThat(chapterPage.block().owner()).isNull();
        assertThat(chapterPage.canAddBlock()).isFalse();
        assertThat(chapterPage.navigation().contents()).containsExactly(whatIs);
        assertThat(chapterPage.parts()).isEmpty();
        assertThat(chapterPage.navigation().pager()).isEqualTo(new SectionReading.Pager(null, whatIs));
        assertThat(sectionPage.navigation().contents()).isEmpty();
        assertThat(sectionPage.parts()).containsExactly(new SectionReading.Part(evolution, 2, "<p>Evolution</p>"));
        assertThat(sectionPage.navigation().pager()).isEqualTo(new SectionReading.Pager(chapter, next));
        assertThat(service.pageOf(3)).isEqualTo(2);
        assertThat(service.pageOf(2)).isEqualTo(2);
        // Из учебного плана: листание только внутри раздела из плана; раздел вне его — листание по всему источнику.
        assertThat(service.reading(2, 1L).navigation().pager()).isEqualTo(new SectionReading.Pager(chapter, null));
        assertThat(service.reading(2, 2L).navigation().pager()).isEqualTo(new SectionReading.Pager(null, null));
        assertThat(service.reading(2, 4L).navigation().pager()).isEqualTo(new SectionReading.Pager(chapter, next));
        // Из плана — подраздел 3 (своей страницы нет, открывается страница 2): соседей нет, только назад в план.
        assertThat(service.reading(2, 3L).navigation().pager()).isEqualTo(new SectionReading.Pager(null, null));
        // Раздел из плана — страница глубже открытой (адрес набран вручную): листание по всему источнику.
        assertThat(service.reading(1, 2L).navigation().pager()).isEqualTo(new SectionReading.Pager(null, whatIs));
        // Хлебные крошки из плана — от раздела из плана до родителя страницы.
        assertThat(sectionPage.trailFrom(1)).containsExactly(chapter);
        assertThat(sectionPage.trailFrom(2)).isEmpty();
    }

    /** @return тот же раздел — заголовок внутри текста узла над ним, а не отдельный узел */
    @Test
    void blockCoversNodeWithFlagAndEverythingBelow() {
        String words = "<p>" + "word ".repeat(SectionService.MIN_TEXT_WORDS) + "</p>";
        Section chapter = flagged(text(1, null, 0, "Chapter"));
        Section first = text(2, 1L, 0, "First");
        Section empty = text(3, 1L, 1, "Empty");
        Section other = text(4, null, 1, "Other");
        Section otherSection = flagged(text(5, 4L, 0, "Other section"));
        List<Section> all = List.of(chapter, first, empty, other, otherSection);
        for (Section each : all) {
            when(sections.findById(each.id())).thenReturn(Optional.of(each));
        }
        when(sections.findBySource(SOURCE)).thenReturn(all);
        when(sections.findContent(2)).thenReturn(Optional.of(words));
        when(sections.findContent(5)).thenReturn(Optional.of(words));

        SectionReading chapterPage = service.reading(1);
        SectionReading firstPage = service.reading(2);
        SectionReading otherPage = service.reading(4);

        assertThat(chapterPage.ownBlock()).isTrue();
        assertThat(chapterPage.block().splitTargets()).containsExactly(first);
        assertThat(firstPage.ownBlock()).isFalse();
        assertThat(firstPage.block().owner()).isEqualTo(chapter);
        assertThat(otherPage.canAddBlock()).isTrue();
        assertThat(otherPage.block().below()).containsExactly(otherSection);
        assertThat(service.blockOf(3)).contains(chapter);
        assertThat(service.blocksBelow(4)).containsExactly(otherSection);
        assertThat(service.hasTextIn(3)).isFalse();
    }

    @Test
    void headingInsideTextOfPageBecomesItsOwnNode() {
        Section chapter = text(1, null, 0, "Chapter");
        Section heading = inline(text(2, 1L, 0, "Heading"));
        Section deeper = inline(text(3, 2L, 0, "Deeper"));
        for (Section each : List.of(chapter, heading, deeper)) {
            when(sections.findById(each.id())).thenReturn(Optional.of(each));
        }

        assertThat(service.promote(2)).isEqualTo(2);

        verify(sections).markPage(2);
        assertThatThrownBy(() -> service.promote(1)).isInstanceOf(ImportException.class);
        assertThatThrownBy(() -> service.promote(3)).isInstanceOf(ImportException.class);
    }

    @Test
    void nodeReturnsIntoTextOfPageAboveUnlessItHasBlockOrPagesBelow() {
        // §160: узел со своей страницей под главой — снова заголовок внутри её текста; с блоком вопросов, с отдельным
        // узлом под ним, без узла выше и заголовок внутри текста — нет.
        Section chapter = text(1, null, 0, "Chapter");
        Section node = text(2, 1L, 0, "Node");
        Section heading = inline(text(3, 2L, 0, "Heading"));
        Section block = flagged(text(4, 1L, 1, "Block"));
        Section withPage = text(5, 1L, 2, "With page");
        Section pageBelow = text(6, 5L, 0, "Page below");
        List<Section> all = List.of(chapter, node, heading, block, withPage, pageBelow);
        all.forEach(each -> when(sections.findById(each.id())).thenReturn(Optional.of(each)));
        when(sections.findBySource(SOURCE)).thenReturn(all);

        assertThat(service.demote(2)).isEqualTo(1);

        verify(sections).unmarkPage(2);
        assertThatThrownBy(() -> service.demote(4)).isInstanceOf(ImportException.class).hasMessageContaining("блок вопросов");
        assertThatThrownBy(() -> service.demote(5)).isInstanceOf(ImportException.class).hasMessageContaining("сначала верните");
        assertThatThrownBy(() -> service.demote(1)).isInstanceOf(ImportException.class);
        assertThatThrownBy(() -> service.demote(3)).isInstanceOf(ImportException.class);
        verify(sections, never()).unmarkPage(4);
    }

    @Test
    void uncheckedMarksAreCountedPerPageWithHeadingsInsideItsText() {
        // §161: пометка заголовка внутри текста — у узла со своей страницей (она в тексте его «Изменить»); узел без
        // пометок — не в списке; порядок — оглавления.
        Section chapter = text(1, null, 0, "Chapter");
        Section inside = inline(text(2, 1L, 0, "Inside"));
        Section clean = text(3, 1L, 1, "Clean");
        Section marked = text(4, 1L, 2, "Marked");
        List<Section> all = List.of(chapter, inside, clean, marked);
        when(sections.findById(1L)).thenReturn(Optional.of(chapter));
        when(sections.findBySource(SOURCE)).thenReturn(all);
        // Пометки считает база (countMarks, §189): раздел 2 — две, 1 и 4 — по одной, 3 — без пометок.
        when(sections.countMarks(SOURCE, "<!-- проверить: ")).thenReturn(Map.of(1L, 1, 2L, 2, 4L, 1));

        assertThat(service.unchecked(1)).containsExactly(new SectionService.Unchecked(chapter, 3),
                new SectionService.Unchecked(marked, 1));
        assertThat(service.uncheckedInSource(SOURCE)).containsExactly(new SectionService.Unchecked(chapter, 3),
                new SectionService.Unchecked(marked, 1));
    }

    /** HTML разделов (текст с сайта, без Markdown) — и по одному ({@code findContent}), и пачкой ({@code findTexts}). */
    private void html(Map<Long, String> contents) {
        contents.forEach((id, content) -> when(sections.findContent(id)).thenReturn(Optional.of(content)));
        when(sections.findTexts(any())).thenAnswer(call -> {
            Map<Long, SectionRepository.SectionText> texts = new HashMap<>();
            for (Long id : call.<Collection<Long>>getArgument(0)) {
                if (contents.containsKey(id)) {
                    texts.put(id, new SectionRepository.SectionText(null, contents.get(id)));
                }
            }
            return texts;
        });
    }

    private static Section flagged(Section section) {
        return new Section(section.id(), section.position(), section.heading(), section.notes(),
                new Section.Flags(section.page(), true));
    }

    private static Section inline(Section section) {
        return new Section(section.id(), section.position(), section.heading(), section.notes(),
                new Section.Flags(false, false));
    }

    private static Section text(long id, Long parentId, int ord, String title) {
        return new Section(id, new SectionPosition(SOURCE, parentId, ord),
                new SectionHeading(SectionKind.TEXT, title, "text:" + id), new SectionNotes(null));
    }

    @Test
    void textAddedToNodeGoesToItsEndTopHeadingAsNodeDeeperInsideText() {
        Section chapter = text(1, null, 0, "Describe cloud computing");
        when(sections.findById(1)).thenReturn(Optional.of(chapter));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(chapter));
        when(sections.nextOrd(SOURCE, 1L)).thenReturn(8);
        when(sections.insert(any(), any(), any(), any())).thenReturn(20L, 21L, 22L);

        service.importText(SOURCE, 1L, "# Cloud page\n<!-- source: https://docs.spring.io/a.html -->\nText.\n## Detail\nMore.\n### Deep\nDeepest.", List.of());

        org.mockito.ArgumentCaptor<SectionPosition> position = org.mockito.ArgumentCaptor.forClass(SectionPosition.class);
        verify(sections, org.mockito.Mockito.times(3)).insert(position.capture(), any(), any(), any());
        assertThat(position.getAllValues()).containsExactly(new SectionPosition(SOURCE, 1L, 8),
                new SectionPosition(SOURCE, 20L, 0), new SectionPosition(SOURCE, 21L, 0));
        verify(sections).insert(eq(new SectionPosition(SOURCE, 1L, 8)),
                eq(new SectionHeading(SectionKind.TEXT, "Cloud page", "https://docs.spring.io/a.html")), any(), any());
        verify(sections).updateMarkdown(20L, "Text.");
        verify(sections).updateMarkdown(21L, "More.");
        verify(sections).updateMarkdown(22L, "Deepest.");
        // Верхний заголовок — отдельный узел, два следующих уровня — заголовки внутри его текста (§0б, п. 7).
        verify(sections, never()).markInline(20L);
        verify(sections).markInline(21L);
        verify(sections).markInline(22L);
    }

    @Test
    void textBeforeFirstHeadingBecomesNodeText() {
        Section chapter = text(1, null, 0, "Describe cloud computing");
        when(sections.findById(1)).thenReturn(Optional.of(chapter));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(chapter));
        when(sections.insert(any(), any(), any(), any())).thenReturn(20L);

        service.importText(SOURCE, 1L, "Extra words.\n# New page\nBody.", List.of());

        verify(sections).updateText(eq(1L), eq("Describe cloud computing"), eq("Extra words."), anyString());
        verify(sections).updateMarkdown(20L, "Body.");
        assertThatThrownBy(() -> service.importText(SOURCE, 1L, " ", List.of())).isInstanceOf(ImportException.class);
    }

    @Test
    void textStartingWithNodeTitleIsTheNodeItself() {
        Section skill = text(1, null, 0, "Skill 1.1: Manage users");
        when(sections.findById(1)).thenReturn(Optional.of(skill));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(skill));
        when(sections.insert(any(), any(), any(), any())).thenReturn(20L, 21L);

        service.importText(SOURCE, 1L, "# Skill 1.1:  Manage users\nIntro.\n## Users\nU.\n### Bulk\nB.", List.of());

        verify(sections).updateText(eq(1L), eq("Skill 1.1: Manage users"), eq("Intro."), anyString());
        verify(sections).insert(eq(new SectionPosition(SOURCE, 1L, 0)),
                org.mockito.ArgumentMatchers.<SectionHeading>argThat(heading -> heading.title().equals("Users")), any(), any());
        verify(sections, never()).markInline(20L);
        verify(sections).markInline(21L);
    }

    @Test
    void sameFragmentAgainReplacesNodeInPlaceOnlyWhenAsked() {
        Section chapter = text(1, null, 0, "Introducing Spring");
        Section whatIs = text(2, 1L, 3, "What Is Spring?");
        Section evolution = inline(text(3, 2L, 0, "Evolution"));
        Section other = text(4, 1L, 4, "Other page");
        List<Section> all = List.of(chapter, whatIs, evolution, other);
        for (Section each : all) {
            when(sections.findById(each.id())).thenReturn(Optional.of(each));
        }
        when(sections.findBySource(SOURCE)).thenReturn(all);
        when(sections.insert(any(), any(), any(), any())).thenReturn(30L);

        String text = "Intro text.\n# What is spring?\nNew.\n## Modules\nM.";
        // Без согласия заменить совпавший раздел не сохраняется ничего (§208).
        assertThatThrownBy(() -> service.importText(SOURCE, 1L, text, List.of()))
                .isInstanceOfSatisfying(DuplicateSectionsException.class, found -> assertThat(found.duplicates())
                        .containsExactly(new DuplicateSection(whatIs, "Introducing Spring", 1, 5)));
        verify(sections, never()).updateText(anyLong(), any(), any(), any());

        service.importText(SOURCE, 1L, text, List.of(2L));

        verify(sections).updateText(eq(1L), eq("Introducing Spring"), eq("Intro text."), anyString());
        // Тот же узел (номер 2) на своём месте — флажок, вопросы и ссылки из плана остаются; название — из текста.
        verify(sections).updateNode(eq(2L), eq("What is spring?"), eq(3), eq(true),
                org.mockito.ArgumentMatchers.argThat(saved -> "New.".equals(saved.markdown())));
        // Адрес без пометки в тексте — прежний.
        verify(sections, never()).updateAddress(anyLong(), anyString());
        verify(assets).detach(List.of(2L));
        // Его заголовки внутри текста — по новому тексту; отдельный узел, которого в тексте нет, остаётся.
        verify(sections).insert(eq(new SectionPosition(SOURCE, 2L, 0)), any(), any(), any());
        verify(sections).markInline(30L);
        verify(sections).delete(3L);
        verify(sections, never()).delete(4L);
        verify(sections, never()).delete(2L);
        verify(assets).deleteDrafts(SOURCE);
    }

    /** Разделы источника, найденные и по одному, и списком; тексты — по номерам. */
    private void stored(Map<Long, String> markdown, Section... all) {
        for (Section each : all) {
            when(sections.findById(each.id())).thenReturn(Optional.of(each));
        }
        when(sections.findBySource(SOURCE)).thenReturn(List.of(all));
        when(sections.findTexts(any())).thenAnswer(call -> {
            Map<Long, SectionRepository.SectionText> texts = new HashMap<>();
            call.<Collection<Long>>getArgument(0).stream().filter(markdown::containsKey)
                    .forEach(id -> texts.put(id, new SectionRepository.SectionText(markdown.get(id), null)));
            return texts;
        });
    }

    @Test
    void sectionsAlreadyInSourceAreReplacedOnlyWithConsent() {
        Section part = text(1, null, 0, "Part I");
        Section chapter = text(2, 1L, 0, "Chapter 2");
        Section summary = text(3, null, 1, "Summary");
        stored(Map.of(2L, "Text ![](/assets/4)", 3L, "Of chapter 1."), part, chapter, summary);
        when(sections.insert(any(), any(), any(), any())).thenReturn(50L);
        // Глава 2 лежит в другом месте источника; второму «Summary» пары уже нет — он новый.
        String text = "# Chapter 2\nText ![](/assets/9)\n# Summary\nOf chapter 2.\n# Summary\nOf chapter 3.";
        DuplicateSection sameTitle = new DuplicateSection(chapter, "Part I", 0, 2);
        DuplicateSection otherSummary = new DuplicateSection(summary, null, 2, 4);

        assertThat(service.duplicates(SOURCE, null, text)).containsExactly(sameTitle, otherSummary);
        // Согласие дано не на все — вопрос только об оставшемся.
        assertThatThrownBy(() -> service.importText(SOURCE, null, text, List.of(2L)))
                .isInstanceOfSatisfying(DuplicateSectionsException.class,
                        found -> assertThat(found.duplicates()).containsExactly(otherSummary));
        verify(sections, never()).insert(any(), any(), any(), any());

        service.importText(SOURCE, null, text, List.of(2L, 3L));

        verify(sections).updateNode(eq(2L), eq("Chapter 2"), eq(0), eq(true), any());
        verify(sections).updateNode(eq(3L), eq("Summary"), eq(1), eq(true),
                org.mockito.ArgumentMatchers.argThat(saved -> "Of chapter 2.".equals(saved.markdown())));
        verify(sections, org.mockito.Mockito.times(1)).insert(any(), any(), any(), any());
        verify(sections).updateMarkdown(50L, "Of chapter 3.");
    }

    @Test
    void sectionRenamedInEditorIsNew() {
        Section summary = text(3, null, 0, "Summary");
        stored(Map.of(3L, "Of chapter 1."), summary);
        when(sections.insert(any(), any(), any(), any())).thenReturn(50L);

        service.importText(SOURCE, null, "# Summary 2\nOf chapter 2.", List.of(3L));

        verify(sections).updateMarkdown(50L, "Of chapter 2.");
        verify(assets, never()).detach(any());
    }

    @Test
    void headingInsideTextOfAnotherSectionIsNotDuplicate() {
        Section chapter = text(1, null, 0, "Chapter 1");
        Section inner = inline(text(2, 1L, 0, "Summary"));
        stored(Map.of(2L, "Of chapter 1."), chapter, inner);

        assertThat(service.duplicates(SOURCE, null, "# Summary\nOf chapter 2.")).isEmpty();
    }

    @Test
    void chaptersOfBookPartGoIntoItsSubtopicCreatedOnce() {
        // §232: «Foreword» другой части — не дубль; подтема создаётся одна на все главы части.
        Section other = new Section(1, new SectionPosition(SOURCE, null, 0),
                new SectionHeading(SectionKind.PART, "Part I", "part:1"), new SectionNotes(null));
        stored(Map.of(), other, text(2, 1L, 0, "Foreword"));
        when(sections.insert(any(), any(), any(), any())).thenReturn(50L, 51L, 52L);
        String text = "# Foreword\n\n<!-- subtopic: Part II -->\n\nF.\n\n# 1. Basics\n\n<!-- subtopic: Part II -->\n\nB.";

        assertThat(service.duplicates(SOURCE, null, text)).isEmpty();
        service.importText(SOURCE, null, text, List.of());

        verify(sections).insert(eq(new SectionPosition(SOURCE, null, 0)),
                argThat(heading -> heading.kind() == SectionKind.PART && heading.title().equals("Part II")), any(), isNull());
        verify(sections).insert(eq(new SectionPosition(SOURCE, 50L, 0)),
                argThat(heading -> heading.title().equals("Foreword")), any(), eq("<p>F.</p>"));
        verify(sections).insert(eq(new SectionPosition(SOURCE, 50L, 0)),
                argThat(heading -> heading.title().equals("1. Basics")), any(), eq("<p>B.</p>"));
    }

    @Test
    void chapterOfBookPartIsFoundInItsExistingSubtopic() {
        Section part = new Section(1, new SectionPosition(SOURCE, null, 0),
                new SectionHeading(SectionKind.PART, "Part II", "part:1"), new SectionNotes(null));
        Section basics = text(2, 1L, 0, "1. Basics");
        stored(Map.of(), part, basics);
        when(sections.insert(any(), any(), any(), any())).thenReturn(60L);
        String text = "# 1. Basics\n\n<!-- subtopic: Part II -->\n\nB.\n\n# 2. Flow\n\n<!-- subtopic: Part II -->\n\nF.";

        assertThat(service.duplicates(SOURCE, null, text)).extracting(DuplicateSection::section).containsExactly(basics);
        service.importText(SOURCE, null, text, List.of(2L));

        verify(sections).updateNode(2, "1. Basics", 0, true, new SectionRepository.SectionText("B.", "<p>B.</p>"));
        verify(sections).insert(eq(new SectionPosition(SOURCE, 1L, 0)), any(), any(), any());
    }

    @Test
    void textWithMarksOrWithoutHeadingAtStartNeedsReview() {
        assertThat(service.needsReview("# Chapter 1\nText.\n\n## 1.1 Types\nT.")).isFalse();
        assertThat(service.needsReview("# Chapter 1\n<!-- проверить: стр. 5 — рисунок: «A» -->")).isTrue();
        assertThat(service.needsReview("End of the previous section.\n\n# Chapter 1\nText.")).isTrue();
        assertThat(service.needsReview("Text only.")).isTrue();
    }

    @Test
    void linesOfDuplicateAreCountedInWholeTextWhenNodeIsLoadedIntoItself() {
        Section chapter = text(1, null, 0, "Chapter 1");
        Section types = text(2, 1L, 0, "1.1 Types");
        stored(Map.of(), chapter, types);

        assertThat(service.duplicates(SOURCE, 1L, "# Chapter 1\n\n## 1.1 Types\nA.\n## 1.2 Variables\nB."))
                .containsExactly(new DuplicateSection(types, "Chapter 1", 2, 4));
    }

    @Test
    void nodeWithTextLoadedAgainIntoItselfIsAskedAbout() {
        Section chapter = text(1, null, 0, "Chapter 1");
        stored(Map.of(1L, "Old."), chapter);
        when(sections.insert(any(), any(), any(), any())).thenReturn(20L);
        String text = "# Chapter 1\nNew.\n## 1.1 Types\nT.";

        assertThat(service.duplicates(SOURCE, 1L, text)).containsExactly(new DuplicateSection(chapter, null, 0, 4));
        assertThatThrownBy(() -> service.importText(SOURCE, 1L, text, List.of()))
                .isInstanceOf(DuplicateSectionsException.class);
        verify(sections, never()).updateText(anyLong(), any(), any(), any());

        service.importText(SOURCE, 1L, text, List.of(1L));
        verify(sections).updateText(eq(1L), eq("Chapter 1"), eq("New."), anyString());
        verify(sections).updateMarkdown(20L, "T.");
    }

    @Test
    void nodeMovesAmongItsSiblingsAndOnlyChangedPlacesAreWritten() {
        Section first = text(1, null, 0, "First");
        Section second = text(2, null, 1, "Second");
        Section inner = text(5, 2L, 0, "Inner");
        Section third = text(3, null, 4, "Third");
        stored(Map.of(), first, second, inner, third);

        service.move(3, 2L);

        verify(sections).updateOrd(3, 1);
        verify(sections).updateOrd(2, 2);
        verify(sections, never()).updateOrd(eq(1L), org.mockito.ArgumentMatchers.anyInt());
        verify(sections, never()).updateOrd(eq(5L), org.mockito.ArgumentMatchers.anyInt());
        // Последним — без соседа; раздел другого родителя — не сосед.
        service.move(1, null);
        verify(sections).updateOrd(1, 2);
        assertThatThrownBy(() -> service.move(1, 5L)).isInstanceOf(ImportException.class);
    }

    @Test
    void textAddedToSubtopicBecomesItsChapters() {
        Section part = new Section(1, new SectionPosition(SOURCE, null, 0),
                new SectionHeading(SectionKind.PART, "Part II", "part:1"), new SectionNotes(null));
        when(sections.findById(1)).thenReturn(Optional.of(part));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(part));
        when(sections.insert(any(), any(), any(), any())).thenReturn(20L, 21L, 22L);

        service.importText(SOURCE, 1L, "# Declarations\nA.\n## Arrays\nB.\n### Array Initializers\nC.", List.of());

        org.mockito.ArgumentCaptor<SectionPosition> position = org.mockito.ArgumentCaptor.forClass(SectionPosition.class);
        verify(sections, org.mockito.Mockito.times(3)).insert(position.capture(), any(), any(), any());
        assertThat(position.getAllValues()).extracting(SectionPosition::parentId).containsExactly(1L, 20L, 21L);
    }

    @Test
    void subtopicGoesIntoSourceOrSubtopicWithIntroImages() {
        when(sections.nextOrd(SOURCE, null)).thenReturn(3);
        when(sections.insert(any(), any(), any(), any())).thenReturn(40L);

        long id = service.addSubtopic(SOURCE, null, new Subtopic(" Core Technologies ", "https://docs.spring.io/core.html",
                "<p>Intro</p><img src=\"/assets/7\">"));

        assertThat(id).isEqualTo(40L);
        org.mockito.ArgumentCaptor<SectionHeading> heading = org.mockito.ArgumentCaptor.forClass(SectionHeading.class);
        verify(sections).insert(eq(new SectionPosition(SOURCE, null, 3)), heading.capture(), any(),
                eq("<p>Intro</p><img src=\"/assets/7\">"));
        assertThat(heading.getValue().kind()).isEqualTo(SectionKind.PART);
        assertThat(heading.getValue().title()).isEqualTo("Core Technologies");
        assertThat(heading.getValue().address()).isEqualTo("https://docs.spring.io/core.html");
        verify(assets).attach(SOURCE, 40L, List.of(7L));
        verify(assets).deleteDrafts(SOURCE);

        // В заголовок внутри текста (не отдельный узел) подтема не добавляется; в отдельный узел — да.
        Section insideText = inline(text(5, null, 0, "Heading inside text"));
        when(sections.findById(5)).thenReturn(Optional.of(insideText));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(insideText));
        assertThatThrownBy(() -> service.addSubtopic(SOURCE, 5L, new Subtopic("Inside heading", null, null)))
                .isInstanceOf(ImportException.class);
    }

    @Test
    void textIsAddedOnlyIntoNodeWithItsOwnPage() {
        Section chapter = text(1, null, 0, "Chapter");
        Section section = inline(text(2, 1L, 0, "Section"));
        when(sections.findById(2)).thenReturn(Optional.of(section));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(chapter, section));

        assertThatThrownBy(() -> service.importText(SOURCE, 2L, "# Page\nText.", List.of())).isInstanceOf(ImportException.class);
    }

    @Test
    void draftImagesGoToTheSectionThatShowsThem() {
        when(sections.nextOrd(SOURCE, null)).thenReturn(0);
        when(sections.insert(any(), any(), any(), any())).thenReturn(70L, 71L);

        service.importText(SOURCE, null, "# Operators\n![](/assets/5)\n## Table\n![Operator Example](/assets/6) and /assets/7", List.of());

        verify(assets).attach(SOURCE, 70L, List.of(5L));
        verify(assets).attach(SOURCE, 71L, List.of(6L, 7L));
        verify(assets).deleteDrafts(SOURCE);
    }

    @Test
    void textWithoutHeadingIsRejected() {
        assertThatThrownBy(() -> service.importText(SOURCE, null, "Some text\n## Later heading", List.of()))
                .isInstanceOf(ImportException.class);
        verify(sections, never()).insert(any(), any(), any(), any());
    }

    @Test
    void editorShowsNodeWithHeadingsInsideTextAndSiteHtmlAsMarkdown() {
        Section module = new Section(90, new SectionPosition(SOURCE, null, 0),
                new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE), new SectionNotes(null));
        Section unit = new Section(91, new SectionPosition(SOURCE, 90L, 0),
                new SectionHeading(SectionKind.UNIT, "Introduction", UNIT), new SectionNotes(null),
                new Section.Flags(false, false));
        Section summary = new Section(92, new SectionPosition(SOURCE, 90L, 1),
                new SectionHeading(SectionKind.UNIT, "Summary", UNIT + "summary"), new SectionNotes(null));
        when(sections.findById(90)).thenReturn(Optional.of(module));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(module, unit, summary));
        html(Map.of(91L, "<p>Use <code>az</code>.</p>", 92L, "<p>Done.</p>"));

        // «Изменить» — текст узла с заголовками внутри; отдельный узел «Summary» правится на своей странице.
        assertThat(service.editorMarkdown(90))
                .isEqualTo("# Cloud Shell\n\n## Introduction\n\n<!-- source: " + UNIT + " -->\n\nUse `az`.\n");
        // Текст для вопросов — со всем, что под узлом.
        assertThat(service.blockMarkdown(90)).contains("## Introduction", "## Summary", "Done.");
    }

    @Test
    void savingSectionKeepsSameHeadingsAddsNewOnesAndKeepsReferencedImages() {
        Section module = new Section(90, new SectionPosition(SOURCE, null, 0),
                new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE), new SectionNotes(null));
        Section unit = new Section(91, new SectionPosition(SOURCE, 90L, 0),
                new SectionHeading(SectionKind.UNIT, "Introduction", UNIT), new SectionNotes(null),
                new Section.Flags(false, false));
        when(sections.findById(90)).thenReturn(Optional.of(module));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(module, unit));
        when(sections.insert(any(), any(), any(), any())).thenReturn(95L);

        service.saveSection(90, "# Azure Cloud Shell\nAbout.\n## Introduction\n![](/assets/4)\n## Summary\nDone.");

        verify(assets).detach(List.of(90L, 91L));
        verify(sections, never()).delete(anyLong());
        verify(sections).updateText(90, "Azure Cloud Shell", "About.", "<p>About.</p>");
        verify(sections).updateNode(eq(91L), eq("Introduction"), eq(0), eq(false), any());
        verify(sections, never()).updateParent(anyLong(), anyLong());
        verify(sections).insert(eq(new SectionPosition(SOURCE, 90L, 1)), any(), any(), any());
        verify(assets).attach(SOURCE, 91L, List.of(4L));
        verify(sections).markInline(95L);
        verify(assets).deleteDrafts(SOURCE);
    }

    @Test
    void movedHeadingKeepsItsNumberAndRemovedOneIsDeletedAfterIt() {
        // §224: «Types» переехал из-под «Basics» на уровень выше, «Basics» удалён, «Loops» переименован — новый.
        Section chapter = text(1, null, 0, "Chapter");
        Section basics = inline(text(2, 1L, 0, "Basics"));
        Section types = inline(text(3, 2L, 0, "Types"));
        Section loops = inline(text(4, 1L, 1, "Loops"));
        stored(Map.of(), chapter, basics, types, loops);
        when(sections.insert(any(), any(), any(), any())).thenReturn(20L);

        service.saveSection(1, "# Chapter\n## Types\nT.\n## While Loops\nW.");

        InOrder order = inOrder(sections);
        order.verify(sections).updateParent(3, 1);
        order.verify(sections).updateNode(3, "Types", 0, false, new SectionRepository.SectionText("T.", "<p>T.</p>"));
        order.verify(sections).delete(2);
        verify(sections).delete(4);
        verify(sections, never()).delete(3);
        verify(sections).insert(eq(new SectionPosition(SOURCE, 1L, 1)), any(), any(), any());
    }

    @Test
    void sectionTextMustStartWithItsOnlyTopHeading() {
        Section module = new Section(90, new SectionPosition(SOURCE, null, 0),
                new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE), new SectionNotes(null));
        when(sections.findById(90)).thenReturn(Optional.of(module));

        assertThatThrownBy(() -> service.saveSection(90, "Text\n# A")).isInstanceOf(ImportException.class);
        assertThatThrownBy(() -> service.saveSection(90, "# A\n# B")).isInstanceOf(ImportException.class);
        verify(sections, never()).updateText(anyLong(), any(), any(), any());
    }

    @Test
    void pastedImageIsDraftOfSourceAndGivesItsAddress() {
        byte[] png = {1, 2, 3};
        when(assets.insert(eq(SOURCE), isNull(), any())).thenReturn(12L);

        assertThat(service.addPastedImage(SOURCE, "image/PNG; charset=binary", png)).isEqualTo("/assets/12");
        verify(assets).insert(eq(SOURCE), isNull(), argThat(file -> file.url().startsWith("pasted:")
                && file.contentType().equals("image/png") && file.data() == png));
    }

    @Test
    void pastedImageMustBeKnownPictureOfAllowedSizeInExistingSource() {
        assertThatThrownBy(() -> service.addPastedImage(SOURCE, "text/html", new byte[] {1}))
                .isInstanceOf(ImportException.class);
        assertThatThrownBy(() -> service.addPastedImage(SOURCE, "image/png", new byte[0]))
                .isInstanceOf(ImportException.class);
        assertThatThrownBy(() -> service.addPastedImage(SOURCE, "image/png", new byte[20 * 1024 * 1024 + 1]))
                .isInstanceOf(ImportException.class);
        assertThatThrownBy(() -> service.addPastedImage(SOURCE + 1, "image/png", new byte[] {1}))
                .isInstanceOf(SourceNotFoundException.class);
        verify(assets, never()).insert(anyLong(), any(), any());
    }

    @Test
    void deletingSectionTellsWhereToReturn() {
        SectionPosition place = new SectionPosition(SOURCE, 5L, 2);
        when(sections.findById(82)).thenReturn(Optional.of(new Section(82, place,
                new SectionHeading(SectionKind.UNIT, "Summary", UNIT), new SectionNotes(null))));

        assertThat(service.delete(82)).isEqualTo(place);
        verify(sections).delete(82);
    }
}
