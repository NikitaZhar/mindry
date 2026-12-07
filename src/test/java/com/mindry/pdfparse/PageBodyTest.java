package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Основной размер страницы (§147): по странице; страница без своего — как соседняя; начертание не в счёт. */
class PageBodyTest {

    private static final float HEIGHT = 842;

    @Test
    void pageSizeIsSizeOfWidestLinesWhateverTheirStyle() {
        assertThat(PageBody.of(page(1, 6, 12))).hasValue(12f);
        assertThat(PageBody.of(page(1, 2, 12))).isEmpty();
        // Mughal: страница целей экзамена — курсива больше, чем прямого; размер тот же — основной размер страницы 12.
        List<TextLine> lines = new ArrayList<>(page(1, 3, 12).lines());
        for (int row = 0; row < 4; row++) {
            lines.add(Lines.line("Italic objective text", 42.5f, 200 + 20 * row, Lines.ITALIC, 12));
        }
        assertThat(PageBody.of(new PageText(1, HEIGHT, lines, List.of()))).hasValue(12f);
    }

    @Test
    void pageWithoutOwnStyleTakesPreviousOneAndFirstPagesTakeNext() {
        List<PageText> pages = List.of(page(1, 2, 12), page(2, 6, 13.2f), page(3, 1, 12), page(4, 6, 15));

        assertThat(PageBody.of(pages, 10)).containsExactly(13.2f, 13.2f, 13.2f, 15f);
        assertThat(PageBody.of(List.of(page(1, 2, 12)), 10)).containsExactly(10f);
    }

    @Test
    void shortRunBetweenSameSizesIsTableOrListingPageNotOtherSetting() {
        // Mughal: стр. 152–153 — «Click here to view code image» (9,6) шире основного текста — выброс; Boyarsky: глава
        // другим размером — много страниц подряд — остаётся; участок у края фрагмента — тоже.
        assertThat(PageBody.sizes(Arrays.asList(12f, 12f, 9.6f, 9.6f, 12f, 13.2f, 13.2f, 13.2f, null), 10))
                .containsExactly(12f, 12f, 12f, 12f, 12f, 13.2f, 13.2f, 13.2f, 13.2f);
        assertThat(PageBody.sizes(Arrays.asList(9.6f, 12f, 12f), 10)).containsExactly(9.6f, 12f, 12f);
        assertThat(PageBody.sizes(Arrays.asList(12f, 9.6f, 9.6f, 9.6f, 12f), 10))
                .containsExactly(12f, 9.6f, 9.6f, 9.6f, 12f);
    }

    /** @return страница из {@code count} строк основного шрифта размера {@code size} */
    private static PageText page(int number, int count, float size) {
        List<TextLine> lines = new ArrayList<>();
        for (int row = 0; row < count; row++) {
            lines.add(Lines.line("Plain text line", 42.5f, 100 + 20 * row, Lines.SERIF, size));
        }
        return new PageText(number, HEIGHT, lines, List.of());
    }
}
