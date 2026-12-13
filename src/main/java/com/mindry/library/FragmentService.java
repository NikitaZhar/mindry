package com.mindry.library;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;

import com.mindry.epub.EpubBook;
import com.mindry.pdfparse.BookParser;
import com.mindry.pdfparse.BookProfile;
import com.mindry.pdfparse.Contents;
import com.mindry.text.HtmlMarkdown;

/**
 * Режим «Скопировать фрагмент»: страницы файла PDF становятся текстом Markdown для правки в редакторе.
 * Рисунки и таблицы сохраняются сразу — черновыми рисунками источника ({@link AssetRepository}); в тексте они
 * ссылками {@code /assets/N}. Раздел они получают, когда пользователь сохранит текст ({@link SectionService#importText}).
 * <p>Разбор — {@link BookParser} (прежний удалён, §188): на месте нераспознанного (таблицы без сетки, рисунки,
 * схемы) — пометка «проверить» и картинка под ней (§175, §187); из пометок сомнений — «сноска без текста» (§181);
 * профиль книги — у источника ({@link PdfProfiles}, §183).
 * <p>Часть книги EPUB (§190) — пункт оглавления со всем под ним ({@link EpubBook}): HTML книги — обычной разметкой,
 * затем Markdown ({@link HtmlMarkdown}), картинки — черновыми рисунками, как у PDF.
 */
@Service
public class FragmentService {

    private static final String PNG = "image/png";
    private static final String ASSET_PATH = "/assets/";
    private static final String FIGURE_ADDRESS = "pdf-figure:";
    private static final String EPUB_FIGURE_ADDRESS = "epub-figure:";
    private static final String KEY = "\\d{1,4}(\\.\\d{1,4})*";
    private static final String UNTITLED = "(без названия)";

    private final SourceRepository sources;
    private final AssetRepository assets;
    private final PdfProperties properties;
    private final PdfProfiles profiles;
    private final List<Pattern> junk;

    /**
     * @param properties страниц за один фрагмент ({@code mindry.pdf.max-pages}), разрешение картинок, шаблоны
     *                   строк-мусора книг ({@code mindry.pdf.junk-patterns}): водяные знаки, служебные надписи
     */
    public FragmentService(SourceRepository sources, AssetRepository assets, PdfProperties properties,
            PdfProfiles profiles) {
        this.sources = sources;
        this.assets = assets;
        this.properties = properties;
        this.profiles = profiles;
        this.junk = properties.junkPatterns().stream().map(Pattern::compile).toList();
    }

    /**
     * @param sourceId источник
     * @param pdf      содержимое файла
     * @param from     первая страница, с 1
     * @param to       последняя страница включительно; 0 — до конца файла
     * @return текст Markdown фрагмента с рисунками {@code /assets/N}
     * @throws SourceNotFoundException если источника нет
     * @throws ImportException         если файл не читается или страницы указаны неверно
     */
    public String convert(long sourceId, byte[] pdf, int from, int to) {
        return convertPdf(sourceId, pdf,
                pageCount -> new BookParser.Pages(from, lastPage(from, to, pageCount, properties.maxPages())));
    }

    /**
     * Часть книги PDF по закладке (§190): страницы и высоты их обрезки — по месту закладки и следующей
     * ({@link Contents#pages}).
     *
     * @param tocItem пункт оглавления ({@link TocEntry#key})
     * @return текст Markdown части с рисунками {@code /assets/N}
     * @throws SourceNotFoundException если источника нет
     * @throws ImportException         если пункт не выбран, его нет или в нём больше страниц, чем за раз
     */
    public String convertPdfEntry(long sourceId, byte[] pdf, String tocItem) {
        List<Integer> path = path(tocItem);
        return convertPdf(sourceId, pdf, pageCount -> {
            BookParser.Pages pages = Contents.read(pdf).pages(path);
            int count = pages.to() - pages.from() + 1;
            if (count > properties.maxPages()) {
                throw new ImportException("В пункте " + count + " страниц, за раз — не больше " + properties.maxPages()
                        + ": выберите пункт поменьше");
            }
            return pages;
        });
    }

    /** Страницы части книги по числу страниц файла — номерами из формы или по закладке. */
    @FunctionalInterface
    private interface PageRange {
        BookParser.Pages of(int pageCount) throws IOException;
    }

    private String convertPdf(long sourceId, byte[] pdf, PageRange range) {
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        try {
            int pageCount = BookParser.pageCount(pdf);
            BookParser.Pages pages = range.of(pageCount);
            BookProfile profile = profiles.of(sourceId, pdf, pageCount);
            BookParser.Result result = BookParser.parse(pdf, profile, pages, junk, properties.imageDpi());
            List<ImportedFile> pictures = IntStream.range(0, result.figures().size())
                    .mapToObj(index -> new ImportedFile(FIGURE_ADDRESS + (index + 1), PNG, result.figures().get(index)))
                    .toList();
            return withPictures(sourceId, result.markdown(), pictures, BookParser.FIGURE_LINK);
        } catch (IOException unreadable) {
            throw new ImportException("Файл не читается как PDF: " + unreadable.getMessage(), unreadable);
        } catch (IllegalStateException | IllegalArgumentException wrong) {
            // Профиль не строится (в файле нет текста — скан), страниц с такими номерами нет или пункта нет.
            throw new ImportException(wrong.getMessage(), wrong);
        }
    }

    /**
     * @param pdf содержимое файла PDF
     * @return оглавление книги — дерево закладок — для окна «Добавить» (§190); закладок нет — пустое: страницы полями
     * @throws ImportException если файл не читается как PDF
     */
    public List<TocEntry> pdfContents(byte[] pdf) {
        try {
            return entries(Contents.read(pdf).entries(), "", Contents.Entry::title, Contents.Entry::children);
        } catch (IOException unreadable) {
            throw new ImportException("Файл не читается как PDF: " + unreadable.getMessage(), unreadable);
        }
    }

    /**
     * @param epub содержимое файла EPUB
     * @return оглавление книги для окна «Добавить» (§190)
     * @throws ImportException если файл не EPUB, он постраничный (собран из PDF) или без оглавления
     */
    public List<TocEntry> epubContents(byte[] epub) {
        try {
            return entries(EpubBook.read(epub).contents(), "", EpubBook.Entry::title, EpubBook.Entry::children);
        } catch (IOException unreadable) {
            throw new ImportException("Файл не читается как EPUB: " + unreadable.getMessage(), unreadable);
        } catch (IllegalArgumentException wrong) {
            throw new ImportException(wrong.getMessage(), wrong);
        }
    }

    /**
     * @param sourceId источник
     * @param epub     содержимое файла EPUB
     * @param tocItem  пункт оглавления ({@link TocEntry#key})
     * @return текст Markdown пункта со всем под ним, с рисунками {@code /assets/N}
     * @throws SourceNotFoundException если источника нет
     * @throws ImportException         если файл не EPUB или пункт не выбран, его нет или у него нет текста
     */
    public String convertEpub(long sourceId, byte[] epub, String tocItem) {
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        List<Integer> path = path(tocItem);
        try {
            EpubBook.Fragment fragment = EpubBook.read(epub).fragment(path);
            List<EpubBook.Picture> found = fragment.pictures();
            List<ImportedFile> pictures = IntStream.range(0, found.size())
                    .mapToObj(index -> new ImportedFile(EPUB_FIGURE_ADDRESS + (index + 1), found.get(index).type(),
                            found.get(index).data()))
                    .toList();
            return withPictures(sourceId, HtmlMarkdown.convert(fragment.html()), pictures, EpubBook.FIGURE_LINK);
        } catch (IOException unreadable) {
            throw new ImportException("Файл не читается как EPUB: " + unreadable.getMessage(), unreadable);
        } catch (IllegalArgumentException wrong) {
            throw new ImportException(wrong.getMessage(), wrong);
        }
    }

    /**
     * @param title    название пункта книги
     * @param children вложенные пункты книги
     * @return пункты оглавления книги (EPUB или PDF) с ключами: номер на каждом уровне через точку; пустое название —
     *         «(без названия)»
     */
    private static <T> List<TocEntry> entries(List<T> entries, String prefix, Function<T, String> title,
            Function<T, List<T>> children) {
        List<TocEntry> result = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            T entry = entries.get(index);
            String key = prefix.isEmpty() ? String.valueOf(index) : prefix + "." + index;
            String name = title.apply(entry);
            result.add(new TocEntry(name.isBlank() ? UNTITLED : name, key,
                    entries(children.apply(entry), key, title, children)));
        }
        return result;
    }

    /**
     * @return номера пункта на каждом уровне по ключу {@link TocEntry#key}
     * @throws ImportException если пункт не выбран или ключ не такой, какой даёт окно
     */
    private static List<Integer> path(String tocItem) {
        if (tocItem == null || !tocItem.matches(KEY)) {
            throw new ImportException("Выберите пункт оглавления");
        }
        return List.of(tocItem.split("\\.")).stream().map(Integer::valueOf).toList();
    }

    /**
     * Картинки фрагмента — черновыми рисунками источника; ссылки {@code (<link>N)} в тексте — на {@code /assets/id}.
     * С последней: «figure:1» не задевает «figure:10» — ссылка сравнивается со скобками. Доступен пакету — для теста.
     *
     * @param pictures картинки по номерам: N-я — {@code pictures.get(N - 1)}
     * @param link     начало ссылки разбора: {@code figure:}
     */
    String withPictures(long sourceId, String markdown, List<ImportedFile> pictures, String link) {
        String result = markdown;
        for (int index = pictures.size(); index >= 1; index--) {
            long id = assets.insert(sourceId, null, pictures.get(index - 1));
            result = result.replace("(" + link + index + ")", "(" + ASSET_PATH + id + ")");
        }
        return result;
    }

    /**
     * Страницы фрагмента: проверка номеров страниц и сообщения пользователю.
     *
     * @param to    последняя страница; 0 — до конца файла
     * @param pages страниц в файле
     * @param max   страниц за один фрагмент
     * @return последняя страница фрагмента
     * @throws ImportException если страниц с такими номерами нет или их больше {@code max}
     */
    static int lastPage(int from, int to, int pages, int max) {
        int last = to == 0 ? pages : to;
        if (from < 1 || last > pages || from > last) {
            throw new ImportException("В файле страницы 1–" + pages + "; указано " + from + "–" + last);
        }
        if (last - from + 1 > max) {
            throw new ImportException("За раз — не больше " + max + " страниц; указано " + (last - from + 1));
        }
        return last;
    }
}
