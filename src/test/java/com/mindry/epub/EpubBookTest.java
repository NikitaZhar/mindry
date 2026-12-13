package com.mindry.epub;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;

import com.mindry.text.HtmlMarkdown;

/**
 * Книга EPUB (§190) — собранная в тесте: оглавление nav (EPUB 3) и ncx (EPUB 2), пункт со всем под ним — от своего
 * якоря до якоря следующего, код по CSS книги (абзацы в блоке моноширинным шрифтом, как у Boyarsky 830), абзац из одной
 * ссылки внутри книги убирается (Mughal), картинки по порядку; постраничный epub и не epub — отказ.
 */
class EpubBookTest {

    private static final String CONTAINER = """
            <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0"><rootfiles>
            <rootfile full-path="OEBPS/book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""";
    private static final String MANIFEST = """
            <item id="c1" href="text/ch1.xhtml" media-type="application/xhtml+xml"/>
            <item id="c2" href="text/ch2.xhtml" media-type="application/xhtml+xml"/>
            <item id="css" href="style.css" media-type="text/css"/>
            <item id="img" href="images/fig1.png" media-type="image/png"/>""";
    private static final String NAV = """
            <html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><body>
            <nav epub:type="toc"><ol>
            <li><a href="text/ch1.xhtml">Chapter 1 Basics</a><ol>
            <li><a href="text/ch1.xhtml#s1">1.1 Variables</a></li>
            <li><a href="text/ch1.xhtml#s2">1.2 Operators</a></li></ol></li>
            <li><a href="text/ch2.xhtml">Chapter 2 Flow</a></li>
            </ol></nav></body></html>""";
    private static final String CHAPTER_ONE = """
            <html xmlns="http://www.w3.org/1999/xhtml"><head><link href="../style.css" rel="stylesheet"/></head><body>
            <h2>Chapter 1 Basics</h2><p>Intro text.</p>
            <section><h3 id="s1">1.1 Variables</h3>\
            <p class="codelink"><a href="ch1_images.xhtml#c1">Click here to view code image</a></p>\
            <p>Use <span class="mono">var</span> here.</p>\
            <div class="listing"><p class="plain">int x = 1;<br/>  x++;</p></div>\
            <p><img src="../images/fig1.png" alt="A  figure"/></p></section>
            <section><h3 id="s2"><span>1.2 Operators</span></h3><p>Plus and minus.</p></section>
            </body></html>""";
    private static final String CHAPTER_TWO = """
            <html xmlns="http://www.w3.org/1999/xhtml"><body><h2>Chapter 2 Flow</h2><p>Loops.</p></body></html>""";
    private static final String STYLE = """
            /* код — только классом */
            .mono { font-family: "Courier New", monospace; }
            div.listing { font-family: monospace; margin: 0; }
            .plain { margin: 0; }""";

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

    /** EPUB 3: оглавление nav, главы и стили. */
    private static byte[] book(String metadata) throws IOException {
        Map<String, String> files = new HashMap<>();
        files.put("META-INF/container.xml", CONTAINER);
        files.put("OEBPS/book.opf", "<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"3.0\"><metadata>" + metadata
                + "</metadata><manifest><item id=\"nav\" href=\"nav.xhtml\" media-type=\"application/xhtml+xml\""
                + " properties=\"nav\"/>" + MANIFEST + "</manifest><spine><itemref idref=\"nav\"/><itemref idref=\"c1\"/>"
                + "<itemref idref=\"c2\"/></spine></package>");
        files.put("OEBPS/nav.xhtml", NAV);
        files.put("OEBPS/text/ch1.xhtml", CHAPTER_ONE);
        files.put("OEBPS/text/ch2.xhtml", CHAPTER_TWO);
        files.put("OEBPS/style.css", STYLE);
        files.put("OEBPS/images/fig1.png", "PNG");
        return zip(files);
    }

    private static String markdown(EpubBook book, List<Integer> path) throws IOException {
        return HtmlMarkdown.convert(book.fragment(path).html());
    }

    @Test
    void contentsAreReadFromNav() throws IOException {
        List<EpubBook.Entry> contents = EpubBook.read(book("")).contents();

        assertThat(contents).extracting(EpubBook.Entry::title).containsExactly("Chapter 1 Basics", "Chapter 2 Flow");
        assertThat(contents.getFirst().children()).extracting(EpubBook.Entry::title)
                .containsExactly("1.1 Variables", "1.2 Operators");
        assertThat(contents.getFirst().children().getFirst().target())
                .isEqualTo(new EpubBook.Target("OEBPS/text/ch1.xhtml", "s1"));
    }

    @Test
    void sectionIsCutByAnchorsWithCodeByStylesAndPicture() throws IOException {
        EpubBook.Fragment fragment = EpubBook.read(book("")).fragment(List.of(0, 0));

        assertThat(HtmlMarkdown.convert(fragment.html())).isEqualTo("""
                # 1.1 Variables

                Use `var` here.

                ```
                int x = 1;
                  x++;
                ```

                ![A figure](figure:1)""");
        assertThat(fragment.pictures()).singleElement().satisfies(picture -> {
            assertThat(picture.type()).isEqualTo("image/png");
            assertThat(picture.data()).isEqualTo("PNG".getBytes(StandardCharsets.UTF_8));
        });
    }

    @Test
    void chapterTakesEverythingUnderItUpToNextChapter() throws IOException {
        EpubBook book = EpubBook.read(book(""));

        assertThat(markdown(book, List.of(0))).startsWith("# Chapter 1 Basics\n\nIntro text.\n\n## 1.1 Variables")
                .contains("## 1.2 Operators\n\nPlus and minus.").doesNotContain("Loops");
        assertThat(markdown(book, List.of(1))).isEqualTo("# Chapter 2 Flow\n\nLoops.");
    }

    @Test
    void contentsAreReadFromNcxInEpubTwo() throws IOException {
        Map<String, String> files = new HashMap<>();
        files.put("META-INF/container.xml", CONTAINER);
        files.put("OEBPS/book.opf", "<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"2.0\"><metadata/>"
                + "<manifest><item id=\"ncx\" href=\"toc.ncx\" media-type=\"application/x-dtbncx+xml\"/>" + MANIFEST
                + "</manifest><spine toc=\"ncx\"><itemref idref=\"c1\"/><itemref idref=\"c2\"/></spine></package>");
        files.put("OEBPS/toc.ncx", """
                <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1"><navMap>
                <navPoint id="p1"><navLabel><text>Chapter 1 Basics</text></navLabel><content src="text/ch1.xhtml"/>
                <navPoint id="p2"><navLabel><text>1.2 Operators</text></navLabel><content src="text/ch1.xhtml#s2"/>
                </navPoint></navPoint>
                <navPoint id="p3"><navLabel><text>Chapter 2 Flow</text></navLabel><content src="text/ch2.xhtml"/></navPoint>
                </navMap></ncx>""");
        files.put("OEBPS/text/ch1.xhtml", CHAPTER_ONE);
        files.put("OEBPS/text/ch2.xhtml", CHAPTER_TWO);
        files.put("OEBPS/style.css", STYLE);
        EpubBook book = EpubBook.read(zip(files));

        assertThat(book.contents()).extracting(EpubBook.Entry::title).containsExactly("Chapter 1 Basics", "Chapter 2 Flow");
        assertThat(markdown(book, List.of(0, 0))).isEqualTo("# 1.2 Operators\n\nPlus and minus.");
    }

    @Test
    void pagedEpubIsRefused() {
        assertThatThrownBy(() -> EpubBook.read(book("<meta property=\"rendition:layout\">pre-paginated</meta>")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("EPUB постраничный");
    }

    @Test
    void epubOfPagePicturesWithoutTextIsRefused() throws IOException {
        Map<String, String> files = new HashMap<>();
        files.put("META-INF/container.xml", CONTAINER);
        files.put("OEBPS/book.opf", "<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"3.0\"><metadata/>"
                + "<manifest>" + MANIFEST + "</manifest><spine><itemref idref=\"c1\"/></spine></package>");
        files.put("OEBPS/text/ch1.xhtml", "<html><body><div><img src=\"../images/fig1.png\"/></div></body></html>");

        assertThatThrownBy(() -> EpubBook.read(zip(files))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("EPUB постраничный");
    }

    @Test
    void fileThatIsNotEpubIsRefused() {
        assertThatThrownBy(() -> EpubBook.read("не EPUB".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("Файл не EPUB");
    }

    @Test
    void missingEntryIsRefused() throws IOException {
        EpubBook book = EpubBook.read(book(""));

        assertThatThrownBy(() -> book.fragment(List.of(5))).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Пункта оглавления нет — выберите его заново");
    }

    @Test
    void referencePathIsResolvedAgainstItsFolder() {
        assertThat(EpubBook.resolve("OEBPS/text", "../images/a%20b.png")).isEqualTo("OEBPS/images/a b.png");
        assertThat(EpubBook.resolve("OEBPS", "https://example.com/x")).isNull();
    }
}
