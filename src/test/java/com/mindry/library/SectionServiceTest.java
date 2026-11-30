package com.mindry.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
        service = new SectionService(sections, assets, sources, loader, transactions);
    }

    @Test
    void parentOfUnitIsItsModule() {
        assertThat(SectionService.parentAddress(UNIT)).isEqualTo(MODULE);
    }

    @Test
    void newPrerequisiteModuleGoesLastAtTopWithUnitsInOrderAndLocalImages() {
        ImportedFile image = new ImportedFile(MODULE + "media/a.png", "image/png", new byte[] {1});
        ImportedSection unit = new ImportedSection(new SectionHeading(SectionKind.UNIT, "Introduction", UNIT),
                new SectionNotes(null, List.of()), new UnitContent("<img src=\"" + image.url() + "\">", List.of(image)), List.of());
        ImportedSection module = new ImportedSection(new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE),
                new SectionNotes("About", List.of("VMs")), null, List.of(unit));
        when(loader.load(MODULE)).thenReturn(module);
        when(sections.findAt(SOURCE, null, MODULE)).thenReturn(Optional.empty());
        when(sections.nextOrd(SOURCE, null)).thenReturn(2);
        when(sections.insert(any(), eq(module.heading()), any(), isNull(), anyBoolean())).thenReturn(100L);
        when(sections.insert(any(), eq(unit.heading()), any(), anyString(), anyBoolean())).thenReturn(101L);
        when(assets.insert(SOURCE, 101L, image)).thenReturn(7L);

        service.importSection(SOURCE, MODULE, true);

        verify(sections, never()).delete(anyLong());
        verify(sections).insert(new SectionPosition(SOURCE, null, 2), module.heading(), module.notes(), null, true);
        verify(sections).insert(new SectionPosition(SOURCE, 100L, 0), unit.heading(), unit.notes(), unit.content().html(), false);
        verify(sections).updateContent(101L, "<img src=\"/assets/7\">");
    }

    @Test
    void reimportKeepsPlaceOfSection() {
        ImportedSection module = new ImportedSection(new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE),
                new SectionNotes(null, List.of()), null, List.of());
        SectionPosition place = new SectionPosition(SOURCE, 1L, 3);
        when(loader.load(MODULE)).thenReturn(module);
        when(sections.findAt(SOURCE, null, MODULE))
                .thenReturn(Optional.of(new Section(5, place, module.heading(), module.notes(), false)));

        service.importSection(SOURCE, MODULE, false);

        verify(sections).delete(5);
        verify(sections).insert(place, module.heading(), module.notes(), null, false);
        verify(sections, never()).nextOrd(anyLong(), any());
    }

    @Test
    void unitWithoutItsModuleIsRejected() {
        ImportedSection unit = new ImportedSection(new SectionHeading(SectionKind.UNIT, "Introduction", UNIT),
                new SectionNotes(null, List.of()), new UnitContent("", List.of()), List.of());
        when(loader.load(UNIT)).thenReturn(unit);
        when(sections.findByAddress(eq(SOURCE), anyString())).thenReturn(List.of());

        assertThatThrownBy(() -> service.importSection(SOURCE, UNIT, false))
                .isInstanceOf(ImportException.class)
                .hasMessageContaining(MODULE);
        verify(sections, never()).delete(anyLong());
    }

    @Test
    void unitGoesIntoEveryPlaceOfItsModule() {
        ImportedSection unit = new ImportedSection(new SectionHeading(SectionKind.UNIT, "Introduction", UNIT),
                new SectionNotes(null, List.of()), new UnitContent("<p>Text</p>", List.of()), List.of());
        SectionHeading moduleHeading = new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE);
        Section inFundamentals = new Section(20, new SectionPosition(SOURCE, 1L, 0), moduleHeading,
                new SectionNotes(null, List.of()), false);
        Section inAdministrator = new Section(30, new SectionPosition(SOURCE, 2L, 4), moduleHeading,
                new SectionNotes(null, List.of()), false);
        SectionPosition oldPlace = new SectionPosition(SOURCE, 20L, 0);
        when(loader.load(UNIT)).thenReturn(unit);
        when(sections.findByAddress(SOURCE, MODULE)).thenReturn(List.of(inFundamentals, inAdministrator));
        when(sections.findAt(SOURCE, 20L, UNIT)).thenReturn(Optional.of(new Section(21, oldPlace, unit.heading(), unit.notes(), false)));
        when(sections.findAt(SOURCE, 30L, UNIT)).thenReturn(Optional.empty());
        when(sections.nextOrd(SOURCE, 30L)).thenReturn(6);

        service.importSection(SOURCE, UNIT, false);

        verify(sections).delete(21);
        verify(sections).insert(oldPlace, unit.heading(), unit.notes(), "<p>Text</p>", false);
        verify(sections).insert(new SectionPosition(SOURCE, 30L, 6), unit.heading(), unit.notes(), "<p>Text</p>", false);
    }

    @Test
    void importIntoMissingSourceFails() {
        assertThatThrownBy(() -> service.importSection(99, MODULE, false)).isInstanceOf(SourceNotFoundException.class);
        verify(loader, never()).load(anyString());
    }

    @Test
    void textHeadingsBecomeSectionsWithTheirOwnText() {
        when(sections.nextOrd(SOURCE, null)).thenReturn(4, 5);
        when(sections.insert(any(), any(), any(), any(), anyBoolean())).thenReturn(60L, 61L, 62L, 63L);

        service.importText(SOURCE, """
                # Chapter 2 Operators
                Intro.
                ## Unary operators
                Text about **unary**.
                ### Increment
                ```java
                int a = 1;
                ```
                # Chapter 3 Decisions
                """, true);

        org.mockito.ArgumentCaptor<SectionPosition> position = org.mockito.ArgumentCaptor.forClass(SectionPosition.class);
        org.mockito.ArgumentCaptor<SectionHeading> heading = org.mockito.ArgumentCaptor.forClass(SectionHeading.class);
        org.mockito.ArgumentCaptor<String> html = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.ArgumentCaptor<Boolean> prerequisite = org.mockito.ArgumentCaptor.forClass(Boolean.class);
        verify(sections, org.mockito.Mockito.times(4))
                .insert(position.capture(), heading.capture(), any(), html.capture(), prerequisite.capture());

        assertThat(heading.getAllValues()).extracting(SectionHeading::title)
                .containsExactly("Chapter 2 Operators", "Unary operators", "Increment", "Chapter 3 Decisions");
        assertThat(heading.getAllValues()).extracting(SectionHeading::kind).containsOnly(SectionKind.TEXT);
        assertThat(position.getAllValues()).containsExactly(
                new SectionPosition(SOURCE, null, 4), new SectionPosition(SOURCE, 60L, 0),
                new SectionPosition(SOURCE, 61L, 0), new SectionPosition(SOURCE, null, 5));
        assertThat(prerequisite.getAllValues()).containsExactly(true, false, false, true);
        assertThat(html.getAllValues().get(1)).isEqualTo("<p>Text about <strong>unary</strong>.</p>");
        assertThat(html.getAllValues().get(2)).contains("<code class=\"language-java\">int a = 1;");
        verify(sections).updateMarkdown(61L, "Text about **unary**.");
        verify(assets).deleteDrafts(SOURCE);
    }

    @Test
    void chapterShowsItsSectionsAndSectionShowsItsSubsections() {
        Section chapter = text(1, null, 0, "Introducing Spring");
        Section whatIs = text(2, 1L, 0, "What Is Spring?");
        Section evolution = text(3, 2L, 0, "Evolution");
        Section next = text(4, null, 1, "Getting Started");
        List<Section> all = List.of(next, evolution, whatIs, chapter);
        for (Section each : all) {
            when(sections.findById(each.id())).thenReturn(Optional.of(each));
        }
        when(sections.findBySource(SOURCE)).thenReturn(all);
        when(sections.findContent(1)).thenReturn(Optional.of("<p>Intro</p>"));
        when(sections.findContent(2)).thenReturn(Optional.of("<p>Spring</p>"));
        when(sections.findContent(3)).thenReturn(Optional.of("<p>Evolution</p>"));

        SectionReading chapterPage = service.reading(1);
        SectionReading sectionPage = service.reading(2);

        assertThat(chapterPage.role()).isEqualTo(SectionRole.CHAPTER);
        assertThat(chapterPage.contents()).containsExactly(whatIs);
        assertThat(chapterPage.parts()).isEmpty();
        assertThat(chapterPage.pager()).isEqualTo(new SectionReading.Pager(null, whatIs));
        assertThat(sectionPage.contents()).isEmpty();
        assertThat(sectionPage.parts()).containsExactly(new SectionReading.Part(evolution, 2, "<p>Evolution</p>"));
        assertThat(sectionPage.pager()).isEqualTo(new SectionReading.Pager(chapter, next));
        assertThat(service.pageOf(3)).isEqualTo(2);
        assertThat(service.pageOf(2)).isEqualTo(2);
        // Из учебного плана: листание только внутри раздела из плана; раздел вне его — листание по всему источнику.
        assertThat(service.reading(2, 1L).pager()).isEqualTo(new SectionReading.Pager(chapter, null));
        assertThat(service.reading(2, 2L).pager()).isEqualTo(new SectionReading.Pager(null, null));
        assertThat(service.reading(2, 4L).pager()).isEqualTo(new SectionReading.Pager(chapter, next));
        // Из плана — подраздел 3 (своей страницы нет, открывается страница 2): соседей нет, только назад в план.
        assertThat(service.reading(2, 3L).pager()).isEqualTo(new SectionReading.Pager(null, null));
        // Раздел из плана — страница глубже открытой (адрес набран вручную): листание по всему источнику.
        assertThat(service.reading(1, 2L).pager()).isEqualTo(new SectionReading.Pager(null, whatIs));
        // Хлебные крошки из плана — от раздела из плана до родителя страницы.
        assertThat(sectionPage.trailFrom(1)).containsExactly(chapter);
        assertThat(sectionPage.trailFrom(2)).isEmpty();
    }

    private static Section text(long id, Long parentId, int ord, String title) {
        return new Section(id, new SectionPosition(SOURCE, parentId, ord),
                new SectionHeading(SectionKind.TEXT, title, "text:" + id), new SectionNotes(null, List.of()), false);
    }

    @Test
    void textAddedToChapterGoesToItsEndAsSections() {
        Section chapter = text(1, null, 0, "Describe cloud computing");
        when(sections.findById(1)).thenReturn(Optional.of(chapter));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(chapter));
        when(sections.nextOrd(SOURCE, 1L)).thenReturn(8);
        when(sections.insert(any(), any(), any(), any(), anyBoolean())).thenReturn(20L, 21L);

        service.importText(SOURCE, 1L, "# Cloud page\n<!-- source: https://docs.spring.io/a.html -->\nText.\n## Detail\nMore.\n### Deep\nDeepest.", true);

        org.mockito.ArgumentCaptor<SectionPosition> position = org.mockito.ArgumentCaptor.forClass(SectionPosition.class);
        verify(sections, org.mockito.Mockito.times(2)).insert(position.capture(), any(), any(), any(), eq(false));
        assertThat(position.getAllValues()).containsExactly(
                new SectionPosition(SOURCE, 1L, 8), new SectionPosition(SOURCE, 20L, 0));
        verify(sections).insert(eq(new SectionPosition(SOURCE, 1L, 8)),
                eq(new SectionHeading(SectionKind.TEXT, "Cloud page", "https://docs.spring.io/a.html")), any(), any(), eq(false));
        verify(sections).updateMarkdown(20L, "Text.");
        verify(sections).updateMarkdown(21L, "More.\n### Deep\nDeepest.");
    }

    @Test
    void textAddedToSubtopicBecomesItsChapters() {
        Section part = new Section(1, new SectionPosition(SOURCE, null, 0),
                new SectionHeading(SectionKind.PART, "Part II", "part:1"), new SectionNotes(null, List.of()), false);
        when(sections.findById(1)).thenReturn(Optional.of(part));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(part));
        when(sections.insert(any(), any(), any(), any(), anyBoolean())).thenReturn(20L, 21L, 22L);

        service.importText(SOURCE, 1L, "# Declarations\nA.\n## Arrays\nB.\n### Array Initializers\nC.", false);

        org.mockito.ArgumentCaptor<SectionPosition> position = org.mockito.ArgumentCaptor.forClass(SectionPosition.class);
        verify(sections, org.mockito.Mockito.times(3)).insert(position.capture(), any(), any(), any(), eq(false));
        assertThat(position.getAllValues()).extracting(SectionPosition::parentId).containsExactly(1L, 20L, 21L);
    }

    @Test
    void subtopicGoesIntoSourceOrSubtopicWithIntroImages() {
        when(sections.nextOrd(SOURCE, null)).thenReturn(3);
        when(sections.insert(any(), any(), any(), any(), anyBoolean())).thenReturn(40L);

        long id = service.addSubtopic(SOURCE, null, " Core Technologies ", "https://docs.spring.io/core.html",
                "<p>Intro</p><img src=\"/assets/7\">", true);

        assertThat(id).isEqualTo(40L);
        org.mockito.ArgumentCaptor<SectionHeading> heading = org.mockito.ArgumentCaptor.forClass(SectionHeading.class);
        verify(sections).insert(eq(new SectionPosition(SOURCE, null, 3)), heading.capture(), any(),
                eq("<p>Intro</p><img src=\"/assets/7\">"), eq(true));
        assertThat(heading.getValue().kind()).isEqualTo(SectionKind.PART);
        assertThat(heading.getValue().title()).isEqualTo("Core Technologies");
        assertThat(heading.getValue().address()).isEqualTo("https://docs.spring.io/core.html");
        verify(assets).attach(SOURCE, 40L, List.of(7L));
        verify(assets).deleteDrafts(SOURCE);

        Section chapter = text(5, null, 0, "Chapter");
        when(sections.findById(5)).thenReturn(Optional.of(chapter));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(chapter));
        assertThatThrownBy(() -> service.addSubtopic(SOURCE, 5L, "Inside chapter", null, null, false))
                .isInstanceOf(ImportException.class);
    }

    @Test
    void textIsAddedOnlyIntoChapter() {
        Section chapter = text(1, null, 0, "Chapter");
        Section section = text(2, 1L, 0, "Section");
        when(sections.findById(2)).thenReturn(Optional.of(section));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(chapter, section));

        assertThatThrownBy(() -> service.importText(SOURCE, 2L, "# Page\nText.", false)).isInstanceOf(ImportException.class);
    }

    @Test
    void draftImagesGoToTheSectionThatShowsThem() {
        when(sections.nextOrd(SOURCE, null)).thenReturn(0);
        when(sections.insert(any(), any(), any(), any(), anyBoolean())).thenReturn(70L, 71L);

        service.importText(SOURCE, "# Operators\n![](/assets/5)\n## Table\n![Operator Example](/assets/6) and /assets/7", false);

        verify(assets).attach(SOURCE, 70L, List.of(5L));
        verify(assets).attach(SOURCE, 71L, List.of(6L, 7L));
        verify(assets).deleteDrafts(SOURCE);
    }

    @Test
    void textWithoutHeadingIsRejected() {
        assertThatThrownBy(() -> service.importText(SOURCE, "Some text\n## Later heading", false))
                .isInstanceOf(ImportException.class);
        verify(sections, never()).insert(any(), any(), any(), any(), anyBoolean());
    }

    @Test
    void editorShowsSectionWithSubsectionsAndSiteHtmlAsMarkdown() {
        Section module = new Section(90, new SectionPosition(SOURCE, null, 0),
                new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE), new SectionNotes(null, List.of()), false);
        Section unit = new Section(91, new SectionPosition(SOURCE, 90L, 0),
                new SectionHeading(SectionKind.UNIT, "Introduction", UNIT), new SectionNotes(null, List.of()), false);
        when(sections.findById(90)).thenReturn(Optional.of(module));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(module, unit));
        when(sections.findContent(91)).thenReturn(Optional.of("<p>Use <code>az</code>.</p>"));

        assertThat(service.editorMarkdown(90))
                .isEqualTo("# Cloud Shell\n\n## Introduction\n\n<!-- source: " + UNIT + " -->\n\nUse `az`.\n");
    }

    @Test
    void savingSectionRebuildsSubsectionsAndKeepsReferencedImages() {
        Section module = new Section(90, new SectionPosition(SOURCE, null, 0),
                new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE), new SectionNotes(null, List.of()), false);
        Section unit = new Section(91, new SectionPosition(SOURCE, 90L, 0),
                new SectionHeading(SectionKind.UNIT, "Introduction", UNIT), new SectionNotes(null, List.of()), false);
        when(sections.findById(90)).thenReturn(Optional.of(module));
        when(sections.findBySource(SOURCE)).thenReturn(List.of(module, unit));
        when(sections.insert(any(), any(), any(), any(), anyBoolean())).thenReturn(95L, 96L);

        service.saveSection(90, "# Azure Cloud Shell\nAbout.\n## Introduction\n![](/assets/4)\n## Summary\nDone.");

        verify(assets).detach(List.of(90L, 91L));
        verify(sections).delete(91);
        verify(sections).updateText(90, "Azure Cloud Shell", "About.", "<p>About.</p>");
        verify(sections).insert(eq(new SectionPosition(SOURCE, 90L, 0)), any(), any(), any(), eq(false));
        verify(sections).insert(eq(new SectionPosition(SOURCE, 90L, 1)), any(), any(), any(), eq(false));
        verify(assets).attach(SOURCE, 95L, List.of(4L));
        verify(assets).deleteDrafts(SOURCE);
    }

    @Test
    void sectionTextMustStartWithItsOnlyTopHeading() {
        Section module = new Section(90, new SectionPosition(SOURCE, null, 0),
                new SectionHeading(SectionKind.MODULE, "Cloud Shell", MODULE), new SectionNotes(null, List.of()), false);
        when(sections.findById(90)).thenReturn(Optional.of(module));

        assertThatThrownBy(() -> service.saveSection(90, "Text\n# A")).isInstanceOf(ImportException.class);
        assertThatThrownBy(() -> service.saveSection(90, "# A\n# B")).isInstanceOf(ImportException.class);
        verify(sections, never()).updateText(anyLong(), any(), any(), any());
    }

    @Test
    void deletingSectionTellsWhereToReturn() {
        SectionPosition place = new SectionPosition(SOURCE, 5L, 2);
        when(sections.findById(82)).thenReturn(Optional.of(new Section(82, place,
                new SectionHeading(SectionKind.UNIT, "Summary", UNIT), new SectionNotes(null, List.of()), false)));

        assertThat(service.delete(82)).isEqualTo(place);
        verify(sections).delete(82);
    }
}
