package com.mindry.library;

import java.io.IOException;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.mindry.pdfparse.BookParser;
import com.mindry.pdfparse.BookProfile;

/**
 * Режим «Скопировать фрагмент»: страницы файла PDF становятся текстом Markdown для правки в редакторе.
 * Рисунки и таблицы сохраняются сразу — черновыми рисунками источника ({@link AssetRepository}); в тексте они
 * ссылками {@code /assets/N}. Раздел они получают, когда пользователь сохранит текст ({@link SectionService#importText}).
 * <p>Разбор — {@link BookParser} (прежний удалён, §188): на месте нераспознанного (таблицы без сетки, рисунки,
 * схемы) — пометка «проверить» и картинка под ней (§175, §187); из пометок сомнений — «сноска без текста» (§181);
 * профиль книги — у источника ({@link PdfProfiles}, §183).
 */
@Service
public class FragmentService {

    private static final String PNG = "image/png";
    private static final String ASSET_PATH = "/assets/";
    private static final String FIGURE_ADDRESS = "pdf-figure:";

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
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        try {
            int pageCount = BookParser.pageCount(pdf);
            int last = lastPage(from, to, pageCount, properties.maxPages());
            BookProfile profile = profiles.of(sourceId, pdf, pageCount);
            BookParser.Result result = BookParser.parse(pdf, profile, new BookParser.Pages(from, last), junk,
                    properties.imageDpi());
            return withPictures(sourceId, result.markdown(), result.figures(), BookParser.FIGURE_LINK);
        } catch (IOException unreadable) {
            throw new ImportException("Файл не читается как PDF: " + unreadable.getMessage(), unreadable);
        } catch (IllegalStateException | IllegalArgumentException wrong) {
            // Профиль не строится (в файле нет текста — скан) или страниц с такими номерами нет.
            throw new ImportException(wrong.getMessage(), wrong);
        }
    }

    /**
     * Картинки фрагмента — черновыми рисунками источника; ссылки {@code (<link>N)} в тексте — на {@code /assets/id}.
     * С последней: «figure:1» не задевает «figure:10» — ссылка сравнивается со скобками.
     *
     * @param figures картинки PNG по номерам: N-я — {@code figures.get(N - 1)}
     * @param link    начало ссылки разбора: {@code figure:}
     */
    private String withPictures(long sourceId, String markdown, List<byte[]> figures, String link) {
        String result = markdown;
        for (int index = figures.size(); index >= 1; index--) {
            long id = assets.insert(sourceId, null, new ImportedFile(FIGURE_ADDRESS + index, PNG, figures.get(index - 1)));
            result = result.replace("(" + link + index + ")", "(" + ASSET_PATH + id + ")");
        }
        return result;
    }

    /**
     * Страницы фрагмента — как у прежнего разбора ({@code PdfReader.read}): те же правила и сообщения.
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
