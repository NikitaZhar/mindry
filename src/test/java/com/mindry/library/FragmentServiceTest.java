package com.mindry.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.stream.IntStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;

/**
 * Часть книги (§171, §188, §190) — без базы и без книги: файл не PDF и не EPUB, пункт оглавления не выбран, источника
 * нет, страницы фрагмента, ссылки на картинки.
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
    void epubWithoutChosenEntryIsRefused() {
        Source source = new Source(SOURCE, new SourceCard("Boyarsky", SourceKind.BOOK, "Java", null, null),
                LocalDate.of(2026, 12, 13));

        assertThatThrownBy(() -> service(Optional.of(source)).convertEpub(SOURCE, NOT_PDF, List.of(), true))
                .isInstanceOf(ImportException.class).hasMessage("Выберите пункт оглавления");
        assertThatThrownBy(() -> service(Optional.of(source)).convertEpub(SOURCE, NOT_PDF, List.of("1.x"), true))
                .isInstanceOf(ImportException.class).hasMessage("Выберите пункт оглавления");
        assertThatThrownBy(() -> service(Optional.of(source)).convertEpub(SOURCE, NOT_PDF, List.of("1"), true))
                .isInstanceOf(ImportException.class).hasMessageStartingWith("Файл не EPUB");
    }

    /** EPUB 3 из трёх глав; в первой и третьей — по картинке, в первой — раздел 1.1, вторая — без текста. */
    private static byte[] epub() throws IOException {
        return epub("In.");
    }

    /** @param inner текст раздела 1.1 */
    private static byte[] epub(String inner) throws IOException {
        Map<String, String> files = Map.of(
                "META-INF/container.xml", "<container><rootfiles><rootfile full-path=\"book.opf\"/></rootfiles></container>",
                "book.opf", """
                        <package><manifest>
                        <item id="nav" href="nav.xhtml" properties="nav"/>
                        <item id="c1" href="c1.xhtml"/><item id="c2" href="c2.xhtml"/><item id="c3" href="c3.xhtml"/>
                        <item id="i1" href="1.png" media-type="image/png"/><item id="i3" href="3.png" media-type="image/png"/>
                        </manifest><spine><itemref idref="c1"/><itemref idref="c2"/><itemref idref="c3"/></spine></package>""",
                "nav.xhtml", """
                        <html><body><nav epub:type="toc"><ol>
                        <li><a href="c1.xhtml">One</a><ol><li><a href="c1.xhtml#s">1.1 Inner</a></li></ol></li>
                        <li><a href="c2.xhtml">Two</a></li><li><a href="c3.xhtml">Three</a></li></ol></nav></body></html>""",
                "c1.xhtml", "<html><body><h1>One</h1><p><img src=\"1.png\"/></p><h2 id=\"s\">1.1 Inner</h2><p>" + inner + "</p></body></html>",
                "c2.xhtml", "<html><body></body></html>",
                "c3.xhtml", "<html><body><h1>Three</h1><p><img src=\"3.png\"/></p></body></html>",
                "1.png", "PNG1", "3.png", "PNG3");
        return zip(files);
    }

    private static byte[] zip(Map<String, String> files) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, String> file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    /** Источник есть; номер рисунка в базе — 100 + номер картинки по всем пунктам (из адреса «epub-figure:N»). */
    private static FragmentService epubService(AssetRepository assets) {
        SourceRepository sources = mock(SourceRepository.class);
        when(sources.findById(SOURCE)).thenReturn(Optional.of(new Source(SOURCE,
                new SourceCard("Book", SourceKind.BOOK, "Java", null, null), LocalDate.of(2026, 12, 15))));
        when(assets.insert(eq(SOURCE), isNull(), any(ImportedFile.class))).thenAnswer(call -> 100L
                + Long.parseLong(call.<ImportedFile>getArgument(2).url().substring("epub-figure:".length())));
        return new FragmentService(sources, assets, new PdfProperties(MAX, 120, List.of()), mock(PdfProfiles.class));
    }

    @Test
    void chosenEpubEntriesGoOneAfterAnotherEachWithItsPictures() throws IOException {
        // Главы 1 и 3 — не подряд; раздел 1.1 лежит внутри главы 1 и второй раз не берётся.
        String text = epubService(mock(AssetRepository.class)).convertEpub(SOURCE, epub(), List.of("0", "0.0", "2"), true);

        assertThat(text).isEqualTo("# One\n\n![](/assets/101)\n\n## 1.1 Inner\n\nIn.\n\n# Three\n\n![](/assets/102)");
    }

    @Test
    void epubEntryWithoutTextIsNamedAndNoPicturesAreSaved() throws IOException {
        AssetRepository assets = mock(AssetRepository.class);
        FragmentService service = epubService(assets);
        byte[] book = epub();

        assertThatThrownBy(() -> service.convertEpub(SOURCE, book, List.of("0", "1"), true))
                .isInstanceOf(ImportException.class).hasMessage("У пункта «Two» нет своего текста — выберите пункт ниже");
        verify(assets, never()).insert(eq(SOURCE), isNull(), any(ImportedFile.class));
    }

    /** Часть из титула и двух глав в своих файлах; у первой — раздел в её файле. */
    private static byte[] epubWithPart() throws IOException {
        return zip(Map.of(
                "META-INF/container.xml", "<container><rootfiles><rootfile full-path=\"book.opf\"/></rootfiles></container>",
                "book.opf", """
                        <package><manifest><item id="nav" href="nav.xhtml" properties="nav"/>
                        <item id="p" href="p.xhtml"/><item id="c1" href="c1.xhtml"/><item id="c2" href="c2.xhtml"/>
                        </manifest><spine><itemref idref="p"/><itemref idref="c1"/><itemref idref="c2"/></spine></package>""",
                "nav.xhtml", """
                        <html><body><nav epub:type="toc"><ol><li><a href="p.xhtml">Part II</a><ol>
                        <li><a href="c1.xhtml">1. Basics</a><ol><li><a href="c1.xhtml#s">1.1 Inner</a></li></ol></li>
                        <li><a href="c2.xhtml">2. Flow</a></li></ol></li></ol></nav></body></html>""",
                "p.xhtml", "<html><body><h1>Part II</h1></body></html>",
                "c1.xhtml", "<html><body><h2>Basics 1</h2><p>Text.</p><h3 id=\"s\">1.1 Inner</h3><p>In.</p></body></html>",
                "c2.xhtml", "<html><body><h2>Flow 2</h2><p>Loops.</p></body></html>"));
    }

    @Test
    void chaptersOfPartAreMarkedWithItsSubtopicAndNamedAsInContents() throws IOException {
        FragmentService service = epubService(mock(AssetRepository.class));
        byte[] book = epubWithPart();

        TocEntry part = service.epubContents(book).getFirst();
        assertThat(part.part()).isTrue();
        assertThat(part.children()).extracting(TocEntry::part).containsExactly(false, false);

        assertThat(service.convertEpub(SOURCE, book, List.of("0.0", "0.1"), true)).isEqualTo("""
                # 1. Basics

                <!-- subtopic: Part II -->

                Text.

                ## 1.1 Inner

                In.

                # 2. Flow

                <!-- subtopic: Part II -->

                Loops.""");
        // В выбранный пользователем раздел — без подтемы.
        assertThat(service.convertEpub(SOURCE, book, List.of("0.1"), false)).isEqualTo("# 2. Flow\n\nLoops.");
    }

    @Test
    void epubEntryTooLongForOnePageIsRefusedAndNoPicturesAreSaved() throws IOException {
        AssetRepository assets = mock(AssetRepository.class);
        FragmentService service = epubService(assets);
        byte[] book = epub("word ".repeat(FragmentService.MAX_EPUB_CHARS / 5));

        assertThatThrownBy(() -> service.convertEpub(SOURCE, book, List.of("2", "0"), true))
                .isInstanceOf(ImportException.class).hasMessageStartingWith("«One» — слишком много текста");
        verify(assets, never()).insert(eq(SOURCE), isNull(), any(ImportedFile.class));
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
        List<ImportedFile> figures = IntStream.rangeClosed(1, 10)
                .mapToObj(number -> new ImportedFile("pdf-figure:" + number, "image/png", new byte[0])).toList();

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
