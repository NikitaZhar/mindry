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

/** Какие разделы источника видны в окне «Добавить в план». */
class PlanOutlineTest {

    private static final boolean PAGE = true;
    private static final boolean INLINE = false;

    @Test
    void subsectionsAreHiddenWhetherSectionHasItsPageOrNot() {
        // Глава 1: раздел со своей страницей; глава 3: разделы внутри текста главы.
        List<OutlineNode> outline = PlanOutline.of(List.of(
                node(1, SectionKind.TEXT, PAGE, node(2, SectionKind.TEXT, PAGE, node(3, SectionKind.TEXT, INLINE))),
                node(4, SectionKind.TEXT, PAGE, node(5, SectionKind.TEXT, INLINE, node(6, SectionKind.TEXT, INLINE)))));

        assertThat(ids(outline)).isEqualTo("1(2)4(5)");
        assertThat(PlanOutline.find(outline, 5)).isPresent();
        assertThat(PlanOutline.find(outline, 6)).isEmpty();
    }

    @Test
    void partsAreNotCountedAndOwnPagesAreSeenAtAnyDepth() {
        List<OutlineNode> outline = PlanOutline.of(List.of(node(1, SectionKind.PART, PAGE,
                node(2, SectionKind.TEXT, PAGE, node(3, SectionKind.TEXT, PAGE,
                        node(4, SectionKind.TEXT, PAGE), node(5, SectionKind.TEXT, INLINE))))));

        assertThat(ids(outline)).isEqualTo("1(2(3(4)))");
    }

    private static String ids(List<OutlineNode> nodes) {
        StringBuilder ids = new StringBuilder();
        nodes.forEach(node -> ids.append(node.section().id())
                .append(node.children().isEmpty() ? "" : "(" + ids(node.children()) + ")"));
        return ids.toString();
    }

    private static OutlineNode node(long id, SectionKind kind, boolean page, OutlineNode... children) {
        return new OutlineNode(new Section(id, new SectionPosition(1, null, 0), new SectionHeading(kind, "S" + id, "text:" + id),
                new SectionNotes(null), new Section.Flags(page, false)), List.of(children));
    }
}
