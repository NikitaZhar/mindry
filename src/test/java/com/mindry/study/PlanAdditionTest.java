package com.mindry.study;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.mindry.library.OutlineNode;
import com.mindry.library.Section;
import com.mindry.library.SectionHeading;
import com.mindry.library.SectionKind;
import com.mindry.library.SectionNotes;
import com.mindry.library.SectionPosition;

/** Отмеченные разделы источника текстом плана: заголовки, ссылки, вложенность. */
class PlanAdditionTest {

    /** Глава 1 (1.1 с подразделом, 1.2) и глава 2. */
    private static final List<OutlineNode> BOOK = List.of(
            node(1, "Chapter 1", node(2, "1.1 Types", node(3, "Primitives")), node(4, "1.2 Loops")),
            node(5, "Chapter 2"));

    @Test
    void chaptersWithSectionsBecomeGroupsWithLinkedItems() {
        assertThat(addition(1, 2, 4, 5).items(1)).isEqualTo("""
                # Chapter 1

                ## 1.1 Types
                - [1.1 Types](/sections/2)

                ## 1.2 Loops
                - [1.2 Loops](/sections/4)

                # Chapter 2
                - [Chapter 2](/sections/5)""");
    }

    @Test
    void sectionWithoutItsChapterStartsAtGivenLevel() {
        assertThat(addition(3, 4).items(2)).isEqualTo("""
                ## Primitives
                - [Primitives](/sections/3)

                ## 1.2 Loops
                - [1.2 Loops](/sections/4)""");
    }

    @Test
    void materialsAreLinksOnlyWithoutGroupsAndForeignSectionsAreIgnored() {
        assertThat(addition(1, 2, 4, 99).materials()).isEqualTo("""
                - [1.1 Types](/sections/2)
                - [1.2 Loops](/sections/4)""");
        assertThat(addition(1, 2, 99).count()).isEqualTo(2);
    }

    private static PlanAddition addition(long... chosen) {
        return new PlanAddition(BOOK, java.util.Arrays.stream(chosen).boxed().collect(java.util.stream.Collectors.toSet()));
    }

    private static OutlineNode node(long id, String title, OutlineNode... children) {
        return new OutlineNode(new Section(id, new SectionPosition(1, null, 0),
                new SectionHeading(SectionKind.TEXT, title, "text:" + id), new SectionNotes(null)), List.of(children));
    }
}
