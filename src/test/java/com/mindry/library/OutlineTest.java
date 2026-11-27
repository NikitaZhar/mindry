package com.mindry.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Дерево оглавления из плоского списка разделов. */
class OutlineTest {

    private static final Section PATH = section(1, null, 0, SectionKind.LEARNING_PATH);
    private static final Section CLOUD_SHELL = section(2, 1L, 0, SectionKind.MODULE);
    private static final Section ARM = section(3, 1L, 1, SectionKind.MODULE);
    private static final Section SHELL_INTRO = section(4, 2L, 0, SectionKind.UNIT);
    private static final Section SHELL_SUMMARY = section(5, 2L, 1, SectionKind.UNIT);
    private static final Section ARM_INTRO = section(6, 3L, 0, SectionKind.UNIT);
    private static final List<Section> SHUFFLED = List.of(ARM_INTRO, SHELL_SUMMARY, ARM, PATH, SHELL_INTRO, CLOUD_SHELL);

    @Test
    void buildsTreeInSiteOrder() {
        List<OutlineNode> outline = Outline.build(SHUFFLED);

        assertThat(outline).extracting(OutlineNode::section).containsExactly(PATH);
        assertThat(outline.getFirst().children()).extracting(OutlineNode::section).containsExactly(CLOUD_SHELL, ARM);
        assertThat(outline.getFirst().children().getFirst().children())
                .extracting(OutlineNode::section).containsExactly(SHELL_INTRO, SHELL_SUMMARY);
    }

    @Test
    void rolesComeFromKindAndParent() {
        java.util.Map<Long, SectionRole> roles = Outline.roles(Outline.build(SHUFFLED));

        assertThat(roles).containsEntry(PATH.id(), SectionRole.SUBTOPIC)
                .containsEntry(CLOUD_SHELL.id(), SectionRole.CHAPTER)
                .containsEntry(SHELL_INTRO.id(), SectionRole.SECTION);
        assertThat(SectionRole.of(SectionKind.TEXT, null)).isEqualTo(SectionRole.CHAPTER);
        assertThat(SectionRole.of(SectionKind.TEXT, SectionRole.CHAPTER)).isEqualTo(SectionRole.SECTION);
        assertThat(SectionRole.of(SectionKind.TEXT, SectionRole.SECTION)).isEqualTo(SectionRole.SUBSECTION);
        assertThat(SectionRole.of(SectionKind.MODULE, null)).isEqualTo(SectionRole.CHAPTER);
        assertThat(SectionRole.of(SectionKind.PART, null)).isEqualTo(SectionRole.SUBTOPIC);
        assertThat(SectionRole.of(SectionKind.PART, SectionRole.SUBTOPIC)).isEqualTo(SectionRole.SUBTOPIC);
        assertThat(SectionRole.of(SectionKind.TEXT, SectionRole.SUBTOPIC)).isEqualTo(SectionRole.CHAPTER);
    }

    @Test
    void pagesGoThroughWholeSourceWithoutSubsections() {
        Section evolution = section(7, 4L, 0, SectionKind.TEXT);
        List<Section> all = new java.util.ArrayList<>(SHUFFLED);
        all.add(evolution);
        List<OutlineNode> tree = Outline.build(all);

        List<Section> pages = Outline.pages(tree, Outline.roles(tree));

        assertThat(pages).containsExactly(PATH, CLOUD_SHELL, SHELL_INTRO, SHELL_SUMMARY, ARM, ARM_INTRO);
        assertThat(Outline.neighbours(pages, SHELL_SUMMARY.id())).isEqualTo(new SectionReading.Pager(SHELL_INTRO, ARM));
        assertThat(Outline.neighbours(pages, ARM_INTRO.id())).isEqualTo(new SectionReading.Pager(ARM, null));
        assertThat(Outline.neighbours(pages, PATH.id())).isEqualTo(new SectionReading.Pager(null, CLOUD_SHELL));
    }

    @Test
    void trailGoesFromTopToParent() {
        assertThat(Outline.trail(SHUFFLED, ARM_INTRO)).containsExactly(PATH, ARM);
        assertThat(Outline.trail(SHUFFLED, PATH)).isEmpty();
    }

    @Test
    void prerequisitesComeFirstAtTop() {
        Section fundamentals = new Section(7, new SectionPosition(10, null, 1),
                new SectionHeading(SectionKind.LEARNING_PATH, "AZ-900", "https://learn.microsoft.com/7"),
                new SectionNotes(null, List.of()), true);

        assertThat(Outline.build(List.of(PATH, fundamentals))).extracting(OutlineNode::section)
                .containsExactly(fundamentals, PATH);
    }

    @Test
    void childrenOfSectionAreItsSubtree() {
        assertThat(Outline.childrenOf(SHUFFLED, CLOUD_SHELL.id())).extracting(OutlineNode::section)
                .containsExactly(SHELL_INTRO, SHELL_SUMMARY);
        assertThat(Outline.childrenOf(SHUFFLED, SHELL_INTRO.id())).isEmpty();
    }

    private static Section section(long id, Long parentId, int ord, SectionKind kind) {
        return new Section(id, new SectionPosition(10, parentId, ord),
                new SectionHeading(kind, kind.name() + id, "https://learn.microsoft.com/" + id),
                new SectionNotes(null, List.of()), false);
    }
}
