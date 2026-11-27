package com.mindry.webpage;

import java.util.List;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import com.mindry.mslearn.MsLearnPages;
import com.mindry.text.SafeHtml;

/**
 * Основной текст веб-страницы без меню, шапки и подвала — для импорта страницы любого сайта.
 * Текст ищется по общепринятой разметке ({@code <article>}, {@code <main>}, {@code role="main"}, {@code #content});
 * у страницы unit MS Learn — её блок текста с вкладками и вариантами (как при импорте модуля). Ссылки и рисунки —
 * полными адресами. Без сети — проверяется тестом.
 */
public final class PageContent {

    /** Где искать текст, по порядку: первое найденное, в котором есть абзац или заголовок. */
    private static final List<String> MAIN = List.of("article", "main article", "[role=main]", "main", "#content",
            ".content", "#main", ".main-content", ".doc", "body");
    /** Не текст: навигация, служебные блоки, формы. */
    private static final String CHROME = "script, style, noscript, template, nav, header, footer, aside, form, button, "
            + "iframe, svg, [role=navigation], [role=banner], [role=contentinfo], [aria-hidden=true], .breadcrumb, "
            + ".breadcrumbs, .toc, #toc, .sidebar, .feedback, .page-actions, .edit-this-page, .pagination, .nav, "
            + ".navbar, .cookie, .skip-link, .visually-hidden, .sr-only";
    /** Врезки документации Spring и других сайтов на Antora/Asciidoctor → врезки Markdown ({@code > [!NOTE]}). */
    private static final List<String> ADMONITIONS = List.of("note", "tip", "important", "warning", "caution");

    private PageContent() {
    }

    /**
     * @param title название страницы: первый заголовок {@code h1} текста или {@code <title>}
     * @param html  очищенный HTML основного текста ({@link SafeHtml}) с полными адресами ссылок и рисунков
     * @param url   адрес страницы — окончательный, после перенаправлений
     */
    public record Page(String title, String html, String url) {
    }

    /** @param page страница, разобранная jsoup с её адресом ({@code Jsoup.parse(html, url)}) */
    public static Page extract(Document page) {
        String title = page.title().strip();
        if (page.selectFirst("#module-unit-content") != null) {
            Element heading = page.selectFirst("h1");
            return new Page(heading == null ? title : heading.text().strip(), MsLearnPages.unitHtml(page), page.location());
        }
        Element content = main(page);
        // Название — до чистки: заголовок h1 часто стоит в <header> статьи, который чистка удаляет.
        Element heading = content.selectFirst("h1");
        if (heading != null) {
            title = heading.text().strip();
            heading.remove();
        }
        content.select(CHROME).remove();
        admonitions(content);
        tabs(content);
        calloutLists(content);
        content.select("a[href]").forEach(link -> link.attr("href", link.absUrl("href")));
        content.select("img[src]").forEach(image -> image.attr("src", image.absUrl("src")));
        return new Page(title.isEmpty() ? page.location() : title, SafeHtml.clean(content.html(), page.location()),
                page.location());
    }

    private static Element main(Document page) {
        for (String selector : MAIN) {
            Element candidate = page.selectFirst(selector);
            if (candidate != null && candidate.selectFirst("p, h1, h2, h3, pre, li") != null) {
                return candidate.clone();
            }
        }
        return page.body() == null ? new Element("div") : page.body().clone();
    }

    /**
     * Вкладки с вариантами кода (Java / Kotlin у документации Spring): список названий вкладок и панели по порядку →
     * каждая панель с подписью «название» перед ней ({@code p.variant-label} → жирная строка), как варианты CLI /
     * PowerShell у MS Learn. Список названий удаляется.
     */
    private static void tabs(Element content) {
        for (Element block : content.select("div.tabs")) {
            List<Element> panels = block.select(".tabpanel, [role=tabpanel]");
            Element tabList = block.selectFirst(".tablist, [role=tablist]");
            List<String> labels = tabList == null ? List.of() : tabList.select("li, [role=tab]").eachText();
            if (panels.isEmpty() || labels.size() < panels.size()) {
                continue;
            }
            Element variants = new Element("div");
            for (int index = 0; index < panels.size(); index++) {
                variants.appendElement("p").addClass("variant-label").text(labels.get(index));
                variants.appendChildren(panels.get(index).childNodesCopy());
            }
            block.replaceWith(variants);
        }
    }

    /**
     * Пояснения к коду (Asciidoctor {@code div.colist}: таблица «номер — текст» под листингом) → нумерованный список.
     */
    private static void calloutLists(Element content) {
        for (Element block : content.select("div.colist")) {
            Element list = new Element("ol");
            for (Element row : block.select("tr")) {
                List<Element> cells = row.select("td");
                if (!cells.isEmpty()) {
                    list.appendElement("li").html(cells.get(cells.size() - 1).html());
                }
            }
            if (list.childrenSize() > 0) {
                block.replaceWith(list);
            }
        }
    }

    /** {@code div.admonitionblock.note} с таблицей «значок — текст» → {@code div.NOTE} с текстом. */
    private static void admonitions(Element content) {
        for (Element block : content.select("div.admonitionblock")) {
            String kind = ADMONITIONS.stream().filter(block::hasClass).findFirst().orElse("note");
            Element text = block.selectFirst("td.content");
            Element callout = new Element("div").addClass(kind.toUpperCase(java.util.Locale.ROOT));
            callout.html(text == null ? block.html() : text.html());
            block.replaceWith(callout);
        }
    }
}
