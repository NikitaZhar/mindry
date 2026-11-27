package com.mindry.webpage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;

import com.mindry.library.AssetRepository;
import com.mindry.library.ImportException;
import com.mindry.library.SourceNotFoundException;
import com.mindry.library.SourceRepository;
import com.mindry.mslearn.MsLearnClient;
import com.mindry.text.HtmlMarkdown;
import com.mindry.text.Markdown;

/**
 * Режим «Веб-страница»: страница любого сайта становится текстом Markdown для правки в редакторе — как фрагмент PDF.
 * Рисунки скачиваются сразу и сохраняются черновыми рисунками источника; раздел они получают, когда текст сохранён.
 */
@Service
public class PageService {

    private static final String ASSET_PATH = "/assets/";
    /** Больше рисунков с одной страницы не скачивается — остальные остаются ссылками на сайт. */
    static final int MAX_IMAGES = 200;

    private final MsLearnClient http;
    private final SourceRepository sources;
    private final AssetRepository assets;

    public PageService(MsLearnClient http, SourceRepository sources, AssetRepository assets) {
        this.http = http;
        this.sources = sources;
        this.assets = assets;
    }

    /** Больше страниц за одну загрузку со вложенными не скачивается. */
    static final int MAX_PAGES = 100;

    /**
     * @param sourceId источник
     * @param address  адрес страницы
     * @param subpages со вложенными страницами по меню сайта
     * @return текст: заголовок {@code #} — название страницы; под заголовками страниц — пометка их адреса
     *         ({@link Markdown#ORIGIN_MARK}). Одна страница: её заголовки — от {@code ##}.
     *         Со вложенными: страницы первого уровня меню — {@code ##}, второго — {@code ###}, глубже — {@code ####}
     *         и мельче; заголовки внутри страниц — ниже заголовка своей страницы и не крупнее {@code ####}, чтобы не
     *         стать разделами. Рисунки — {@code /assets/N}
     * @throws SourceNotFoundException если источника нет
     * @throws ImportException         если адрес неверен, сайт не ответил, текста или меню со вложенными страницами нет
     */
    public String convert(long sourceId, String address, boolean subpages) {
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        Document document = fetch(address);
        PageContent.Page page = PageContent.extract(document);
        StringBuilder text = new StringBuilder("# ").append(page.title()).append("\n\n")
                .append(Markdown.originMark(page.url())).append("\n\n");
        String body = body(sourceId, page, subpages ? Markdown.SECTION_LEVELS + 1 : 2);
        if (body.isEmpty() && !subpages) {
            throw new ImportException("На странице не найден текст — возможно, сайт собирает её скриптом в браузере");
        }
        text.append(body).append("\n\n");
        if (subpages) {
            List<PageNav.Item> items = PageNav.subpages(document);
            if (items.isEmpty()) {
                throw new ImportException("В меню сайта у этой страницы нет вложенных страниц — снимите флажок, "
                        + "чтобы загрузить одну страницу");
            }
            appendPages(sourceId, items, 2, new int[] {0}, text);
        }
        return text.toString().strip() + "\n";
    }

    /**
     * Вводный текст страницы для подтемы — без вложенных страниц и без правки.
     *
     * @return название страницы и очищенный HTML её текста; рисунки — черновые рисунки источника {@code /assets/N}
     */
    public PageContent.Page intro(long sourceId, String address) {
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        PageContent.Page page = PageContent.extract(fetch(address));
        return new PageContent.Page(page.title(), localImages(sourceId, page.html()), page.url());
    }

    private void appendPages(long sourceId, List<PageNav.Item> items, int level, int[] loaded, StringBuilder text) {
        for (PageNav.Item item : items) {
            if (loaded[0] >= MAX_PAGES) {
                text.append("> [!WARNING]\n> Загружено ").append(MAX_PAGES).append(" страниц — остальные не загружались.\n\n");
                return;
            }
            loaded[0]++;
            text.append("#".repeat(Math.min(level, 6))).append(' ').append(item.title()).append("\n\n");
            if (level <= Markdown.SECTION_LEVELS) {
                text.append(Markdown.originMark(item.url())).append("\n\n");   // у разделов и подразделов — их страница
            }
            try {
                PageContent.Page page = PageContent.extract(fetch(item.url()));
                String body = body(sourceId, page, Math.max(level + 1, Markdown.SECTION_LEVELS + 1));
                if (!body.isEmpty()) {
                    text.append(body).append("\n\n");
                }
            } catch (ImportException failed) {
                text.append("> [!WARNING]\n> Страница не загрузилась: ").append(item.url()).append(" — ")
                        .append(failed.getMessage()).append("\n\n");
            }
            appendPages(sourceId, item.children(), level + 1, loaded, text);
        }
    }

    /** Текст страницы в Markdown; самый крупный её заголовок — уровня {@code minLevel}. */
    private String body(long sourceId, PageContent.Page page, int minLevel) {
        return Markdown.demoteHeadings(HtmlMarkdown.convert(localImages(sourceId, page.html())), minLevel).strip();
    }

    private Document fetch(String address) {
        String url = address == null ? "" : address.strip();
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new ImportException("Адрес страницы начинается с http:// или https://");
        }
        MsLearnClient.FetchedPage fetched = http.page(url);
        return Jsoup.parse(fetched.html(), fetched.url());
    }

    /** Рисунки страницы → черновые рисунки источника; не скачавшийся рисунок остаётся ссылкой на сайт. */
    private String localImages(long sourceId, String html) {
        Document fragment = Jsoup.parseBodyFragment(html);
        Map<String, String> local = new LinkedHashMap<>();
        for (Element image : fragment.select("img[src]")) {
            String src = image.attr("src");
            if (!src.startsWith("http") || local.size() >= MAX_IMAGES && !local.containsKey(src)) {
                continue;
            }
            String path = local.computeIfAbsent(src, url -> http.image(url)
                    .map(file -> ASSET_PATH + assets.insert(sourceId, null, file))
                    .orElse(url));
            image.attr("src", path);
        }
        return fragment.body().html();
    }
}
