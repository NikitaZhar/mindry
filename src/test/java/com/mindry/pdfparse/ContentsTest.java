package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageXYZDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode;
import org.junit.jupiter.api.Test;

/**
 * Оглавление PDF по закладкам (§190): страницы 200 × 300 пт, верх места закладки — от низа страницы (как в PDF).
 * Глава 1 (стр. 1, верх) — разделы 1.1 (стр. 2, на высоте 150 от верха) и 1.2 (стр. 3, 100 от верха); глава 2 — стр. 4
 * с верха; глава 3 — без места, её раздел 3.1 — стр. 5 без высоты.
 */
class ContentsTest {

    private static final float HEIGHT = 300;

    private static PDOutlineItem item(PDDocument document, String title, int page, int top) {
        PDOutlineItem item = new PDOutlineItem();
        item.setTitle(title);
        if (page > 0) {
            PDPageXYZDestination destination = new PDPageXYZDestination();
            destination.setPage(document.getPage(page - 1));
            destination.setTop(top);
            item.setDestination(destination);
        }
        return item;
    }

    private static PDOutlineItem add(PDOutlineNode parent, PDOutlineItem item) {
        parent.addLast(item);
        return item;
    }

    private static Contents book() throws IOException {
        try (PDDocument document = new PDDocument()) {
            for (int page = 0; page < 5; page++) {
                document.addPage(new PDPage(new PDRectangle(200, HEIGHT)));
            }
            PDDocumentOutline outline = new PDDocumentOutline();
            document.getDocumentCatalog().setDocumentOutline(outline);
            PDOutlineItem one = add(outline, item(document, "Chapter 1", 1, 300));
            add(one, item(document, "1.1 Variables", 2, 150));
            add(one, item(document, "1.2 Operators", 3, 200));
            add(outline, item(document, "Chapter 2", 4, 300));
            PDOutlineItem three = add(outline, item(document, "Chapter 3", 0, 0));
            add(three, item(document, "3.1 Loops", 5, -1));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return Contents.read(out.toByteArray());
        }
    }

    @Test
    void bookmarksBecomeEntriesWithPlaces() throws IOException {
        List<Contents.Entry> entries = book().entries();

        assertThat(entries).extracting(Contents.Entry::title).containsExactly("Chapter 1", "Chapter 2", "Chapter 3");
        assertThat(entries.getFirst().children().getFirst().place()).isEqualTo(new Contents.Place(2, 150));
        assertThat(entries.get(2).place()).isNull();
        assertThat(entries.get(2).children().getFirst().place()).isEqualTo(new Contents.Place(5, Contents.UNKNOWN));
    }

    @Test
    void sectionIsCutByItsPlaceAndTheNextOne() throws IOException {
        Contents contents = book();

        assertThat(contents.pages(List.of(0, 0))).isEqualTo(new BookParser.Pages(2, 3, 150, 100));
        assertThat(contents.pages(List.of(0, 1))).isEqualTo(new BookParser.Pages(3, 3, 100, Float.MAX_VALUE));
    }

    @Test
    void chapterEndsBeforeNextChapterFromPageTop() throws IOException {
        Contents contents = book();

        assertThat(contents.pages(List.of(0))).isEqualTo(new BookParser.Pages(1, 3, 0, Float.MAX_VALUE));
        assertThat(contents.pages(List.of(1))).isEqualTo(new BookParser.Pages(4, 4, 0, Float.MAX_VALUE));
    }

    @Test
    void entryWithoutPlaceStartsAtFirstNestedAndLastGoesToEndOfFile() throws IOException {
        assertThat(book().pages(List.of(2))).isEqualTo(new BookParser.Pages(5, 5, 0, Float.MAX_VALUE));
    }

    @Test
    void missingEntryIsRefused() throws IOException {
        Contents contents = book();

        assertThatThrownBy(() -> contents.pages(List.of(7))).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Пункта оглавления нет — выберите его заново");
    }
}
