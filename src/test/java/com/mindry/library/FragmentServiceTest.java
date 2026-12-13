package com.mindry.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

/**
 * Фрагмент PDF (§171, §188) — без базы и без книги: файл не PDF, источника нет, страницы фрагмента, ссылки на картинки.
 */
class FragmentServiceTest {

    private static final long SOURCE = 10;
    private static final int MAX = 200;
    private static final byte[] NOT_PDF = "не PDF".getBytes(StandardCharsets.UTF_8);

    private FragmentService service(Optional<Source> source) {
        SourceRepository sources = mock(SourceRepository.class);
        when(sources.findById(SOURCE)).thenReturn(source);
        return new FragmentService(sources, mock(AssetRepository.class), new PdfProperties(MAX, 120, List.of()),
                mock(PdfProfiles.class));
    }

    @Test
    void fileThatIsNotPdfIsRefused() {
        Source source = new Source(SOURCE, new SourceCard("Mughal", SourceKind.BOOK, "Java", null, null),
                LocalDate.of(2026, 12, 10));

        assertThatThrownBy(() -> service(Optional.of(source)).convert(SOURCE, NOT_PDF, 1, 0))
                .isInstanceOf(ImportException.class).hasMessageStartingWith("Файл не читается как PDF: ");
    }

    @Test
    void missingSourceIsRefused() {
        assertThatThrownBy(() -> service(Optional.empty()).convert(SOURCE, NOT_PDF, 1, 0))
                .isInstanceOf(SourceNotFoundException.class);
    }

    @Test
    void figureLinksBecomeAssetLinksAndOneDoesNotTouchTen() {
        AssetRepository assets = mock(AssetRepository.class);
        // Номер рисунка в базе — 100 + номер картинки во фрагменте (из адреса «pdf-figure:N»).
        when(assets.insert(eq(SOURCE), isNull(), any(ImportedFile.class))).thenAnswer(call -> 100L
                + Long.parseLong(call.<ImportedFile>getArgument(2).url().substring("pdf-figure:".length())));
        FragmentService service = new FragmentService(mock(SourceRepository.class), assets,
                new PdfProperties(MAX, 120, List.of()), mock(PdfProfiles.class));
        List<byte[]> figures = Collections.nCopies(10, new byte[0]);

        String result = service.withPictures(SOURCE, "![](figure:1) text ![](figure:10)", figures, "figure:");

        assertThat(result).isEqualTo("![](/assets/101) text ![](/assets/110)");
    }

    @Test
    void zeroMeansLastPageOfFile() {
        assertThat(FragmentService.lastPage(5, 0, 120, MAX)).isEqualTo(120);
        assertThat(FragmentService.lastPage(5, 7, 120, MAX)).isEqualTo(7);
    }

    @Test
    void pagesOutsideFileOrTooManyAreRefused() {
        assertThatThrownBy(() -> FragmentService.lastPage(5, 130, 120, MAX)).isInstanceOf(ImportException.class)
                .hasMessage("В файле страницы 1–120; указано 5–130");
        assertThatThrownBy(() -> FragmentService.lastPage(9, 7, 120, MAX)).isInstanceOf(ImportException.class);
        assertThatThrownBy(() -> FragmentService.lastPage(1, 0, 1200, MAX)).isInstanceOf(ImportException.class)
                .hasMessage("За раз — не больше 200 страниц; указано 1200");
    }
}
