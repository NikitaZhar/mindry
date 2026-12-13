package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.junit.jupiter.api.Test;

/**
 * Картинки артефактов страницы (§175): у нераспознанного — вырезка и её номер во фрагменте, по порядку страниц;
 * распознанный (таблица с сеткой, §158) — без картинки; страница без нераспознанного не рисуется.
 */
class BookParserTest {

    private static final float DPI = 72;

    private static PageText page(int number, List<Artifact> artifacts) {
        return new PageText(number, 100, List.of(), List.of(), artifacts);
    }

    @Test
    void unrecognizedArtifactsGetNumberedPicturesRecognizedDoNot() throws IOException {
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage(new PDRectangle(200, 100)));
            PDFRenderer renderer = new PDFRenderer(document);
            List<byte[]> figures = new ArrayList<>();
            figures.add(new byte[0]);   // картинка с прошлой страницы фрагмента
            Artifact table = new Artifact(Artifact.TABLE, new Area(20, 10, 60, 40), "Table 1");
            Artifact grid = new Artifact(Artifact.TABLE, new Area(80, 10, 120, 40), "Table 2", "| a |\n|---|");
            Artifact figure = new Artifact(Artifact.FIGURE, new Area(130, 10, 190, 90), "Figure 1");

            PageText result = BookParser.pictured(page(1, List.of(table, grid, figure)), renderer, DPI, figures);

            assertThat(figures).hasSize(3);
            assertThat(result.artifacts()).extracting(Artifact::figure).containsExactly(2, 0, 3);
            assertThat(result.artifacts().get(1).markdown()).isEqualTo("| a |\n|---|");
        }
    }

    @Test
    void pageWithoutUnrecognizedArtifactsIsReturnedAsIs() throws IOException {
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage(new PDRectangle(200, 100)));
            List<byte[]> figures = new ArrayList<>();
            PageText page = page(1, List.of(new Artifact(Artifact.TABLE, new Area(20, 10, 60, 40), "T", "| a |")));

            assertThat(BookParser.pictured(page, new PDFRenderer(document), DPI, figures)).isSameAs(page);
            assertThat(figures).isEmpty();
        }
    }
}
