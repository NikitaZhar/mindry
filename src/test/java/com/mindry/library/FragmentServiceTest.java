package com.mindry.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mindry.pdf.PdfException;
import com.mindry.pdf.PdfProperties;
import com.mindry.pdf.PdfReader;

/** Выбор разбора фрагмента PDF ({@code mindry.pdf.parser}, §171) и страницы фрагмента — без базы и без книги. */
class FragmentServiceTest {

    private static final long SOURCE = 10;
    private static final int MAX = 200;
    private static final byte[] NOT_PDF = "не PDF".getBytes(StandardCharsets.UTF_8);

    private PdfReader reader;
    private SourceRepository sources;

    @BeforeEach
    void setUp() {
        reader = mock(PdfReader.class);
        sources = mock(SourceRepository.class);
        when(sources.findById(SOURCE)).thenReturn(Optional.of(new Source(SOURCE,
                new SourceCard("Mughal", SourceKind.BOOK, "Java", null, null), LocalDate.of(2026, 12, 10))));
    }

    private FragmentService service(String parser) {
        return new FragmentService(reader, sources, mock(AssetRepository.class),
                new PdfProperties(MAX, 120, List.of(), parser), mock(PdfProfiles.class));
    }

    @Test
    void oldReadsByCurrentParser() {
        when(reader.read(any(), anyInt(), anyInt())).thenThrow(new PdfException("В файле страницы 1–5; указано 7–7"));

        assertThatThrownBy(() -> service(PdfProperties.OLD_PARSER).convert(SOURCE, NOT_PDF, 7, 7))
                .isInstanceOf(ImportException.class).hasMessage("В файле страницы 1–5; указано 7–7");
        verify(reader, times(1)).read(NOT_PDF, 7, 7);
    }

    @Test
    void withoutSettingOrNewTheNewParserReads() {
        for (String parser : new String[] {null, PdfProperties.NEW_PARSER}) {
            assertThatThrownBy(() -> service(parser).convert(SOURCE, NOT_PDF, 1, 0))
                    .isInstanceOf(ImportException.class).hasMessageStartingWith("Файл не читается как PDF: ");
        }
        verify(reader, never()).read(any(), anyInt(), anyInt());
    }

    @Test
    void zeroMeansLastPageOfFile() {
        assertThat(FragmentService.lastPage(5, 0, 120, MAX)).isEqualTo(120);
        assertThat(FragmentService.lastPage(5, 7, 120, MAX)).isEqualTo(7);
    }

    @Test
    void pagesOutsideFileOrTooManyAreRefusedAsByCurrentParser() {
        assertThatThrownBy(() -> FragmentService.lastPage(5, 130, 120, MAX)).isInstanceOf(ImportException.class)
                .hasMessage("В файле страницы 1–120; указано 5–130");
        assertThatThrownBy(() -> FragmentService.lastPage(9, 7, 120, MAX)).isInstanceOf(ImportException.class);
        assertThatThrownBy(() -> FragmentService.lastPage(1, 0, 1200, MAX)).isInstanceOf(ImportException.class)
                .hasMessage("За раз — не больше 200 страниц; указано 1200");
    }
}
