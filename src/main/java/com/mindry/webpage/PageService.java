package com.mindry.webpage;

import java.util.LinkedHashMap;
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

    /**
     * @param sourceId источник
     * @param address  адрес страницы
     * @return текст: заголовок {@code #} — название страницы, под ним — пометка её адреса ({@link Markdown#ORIGIN_MARK});
     *         заголовки страницы — от {@code ##}. Рисунки — {@code /assets/N}
     * @throws SourceNotFoundException если источника нет
     * @throws ImportException         если адрес неверен, сайт не ответил или текста нет
     */
    public String convert(long sourceId, String address) {
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        PageContent.Page page = PageContent.extract(fetch(address));
        String body = body(sourceId, page, 2);
        if (body.isEmpty()) {
            throw new ImportException("На странице не найден текст — возможно, сайт собирает её скриптом в браузере");
        }
        return "# " + page.title() + "\n\n" + Markdown.originMark(page.url()) + "\n\n" + body + "\n";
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
