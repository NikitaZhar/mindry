package com.mindry.mslearn;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.mindry.library.ImportException;
import com.mindry.text.SafeHtml;

/**
 * Разбор страниц и каталога MS Learn — без сети, проверяется тестами на образцах страниц.
 * <p>Опора на вёрстку сайта (проверено на страницах 26.11.2026): вид страницы — {@code meta ms.topic};
 * у модуля требования — {@code div.prerequisites li}, units — {@code #unit-list a.unit-title};
 * текст unit — {@code #module-unit-content}; версии кода — вкладки {@code div.tabGroup} и блоки
 * {@code div.zone[data-pivot]}. Если сайт поменяет вёрстку, править нужно только этот класс.
 */
public final class MsLearnPages {

    /** Вид страницы по {@code meta ms.topic}. */
    public enum Topic { LEARNING_PATH, MODULE, UNIT, OTHER }

    private static final String HOST = "learn.microsoft.com";
    private static final Pattern LOCALE = Pattern.compile("^/[a-z]{2}-[a-z]{2}/.*");
    private static final Map<String, String> PIVOT_LABELS = Map.of("cli", "Azure CLI", "powershell", "Azure PowerShell");
    private static final ObjectMapper JSON = new ObjectMapper();

    private MsLearnPages() {
    }

    /**
     * @param address адрес, как его ввёл пользователь
     * @return адрес — раздел обучения на learn.microsoft.com ({@code /training/…}: learning path, модуль, unit), который
     *         загружает загрузчик MS Learn; {@code false} — любая другая страница или не адрес
     */
    public static boolean isTraining(String address) {
        try {
            URI uri = new URI(address.strip());
            return uri.getHost() != null && uri.getHost().equalsIgnoreCase(HOST) && uri.getPath() != null
                    && uri.getPath().contains("/training/");
        } catch (URISyntaxException wrong) {
            return false;
        }
    }

    /**
     * Адрес в едином виде для запроса: https, без параметров и якоря, с языком в пути.
     * Адрес, под которым раздел сохраняется, — канонический адрес страницы ({@link #canonical}).
     *
     * @param address адрес, как его ввёл пользователь или как он стоит на сайте
     * @param locale  язык, который подставляется, если в пути его нет ({@code en-us})
     * @throws ImportException если это не адрес раздела обучения на learn.microsoft.com
     */
    public static String normalize(String address, String locale) {
        URI uri;
        try {
            uri = new URI(address.strip());
        } catch (URISyntaxException wrong) {
            throw new ImportException("Это не адрес страницы: " + address);
        }
        if (uri.getHost() == null || !uri.getHost().equalsIgnoreCase(HOST) || uri.getPath() == null
                || !uri.getPath().contains("/training/")) {
            throw new ImportException("Нужен адрес learning path, модуля или unit на " + HOST + "/training/…");
        }
        String path = uri.getPath().toLowerCase();
        if (!LOCALE.matcher(path).matches()) {
            path = "/" + locale + path;
        }
        return "https://" + HOST + path;
    }

    /**
     * Канонический адрес страницы ({@code link rel=canonical}) — один и тот же, как бы ни был набран адрес:
     * у learning path и модуля с «/» в конце, у unit без него. От него же считаются относительные ссылки и рисунки.
     *
     * @param html       HTML страницы
     * @param fetchedUrl адрес, по которому страница получена, — если канонического нет
     */
    public static String canonical(String html, String fetchedUrl) {
        Element link = Jsoup.parse(html, fetchedUrl).selectFirst("link[rel=canonical]");
        String url = link == null ? fetchedUrl : link.absUrl("href");
        int cut = url.indexOf('?');
        return cut < 0 ? url : url.substring(0, cut);
    }

    /** @return вид страницы */
    public static Topic topic(Document page) {
        return switch (meta(page, "ms.topic")) {
            case "learning-path" -> Topic.LEARNING_PATH;
            case "module" -> Topic.MODULE;
            case "unit" -> Topic.UNIT;
            default -> Topic.OTHER;
        };
    }

    /** @return идентификатор страницы в каталоге ({@code meta uid}) */
    public static String uid(Document page) {
        return meta(page, "uid");
    }

    /** @return заголовок страницы ({@code h1}) */
    public static String title(Document page) {
        Element heading = page.selectFirst("h1");
        if (heading == null) {
            throw new ImportException("На странице нет заголовка: " + page.location());
        }
        return heading.text();
    }

    /** @return краткое описание ({@code meta description}) или {@code null} */
    public static String summary(Document page) {
        String summary = meta(page, "description");
        return summary.isEmpty() ? null : summary;
    }

    /** @return требования модуля по пунктам; пусто, если их нет */
    public static List<String> prerequisites(Document module) {
        return module.select("div.prerequisites li").eachText();
    }

    /** @return полные адреса units модуля в порядке сайта (до {@link #normalize}) */
    public static List<String> unitUrls(Document module) {
        return module.select("#unit-list a.unit-title").eachAttr("abs:href");
    }

    /**
     * Текст unit: версии кода подписаны («Azure CLI», «Azure PowerShell»), ссылки и рисунки — полными адресами,
     * HTML очищен до разрешённых тегов.
     *
     * @return очищенный HTML; пустая строка, если текста нет (например, у страницы проверки знаний)
     */
    public static String unitHtml(Document unit) {
        Element content = unit.selectFirst("#module-unit-content");
        if (content == null) {
            return "";
        }
        content.select("a[href*='#lightbox']").unwrap();
        content.select("a[href]").forEach(link -> link.attr("href", link.absUrl("href")));
        content.select("img[src]").forEach(image -> image.attr("src", image.absUrl("src")));
        labelTabs(content);
        labelPivots(content);
        return SafeHtml.clean(content.html(), unit.location());
    }

    /** @return различные адреса рисунков в очищенном HTML, по порядку */
    public static List<String> imageUrls(String html) {
        Set<String> urls = new LinkedHashSet<>(Jsoup.parseBodyFragment(html).select("img[src]").eachAttr("src"));
        return new ArrayList<>(urls);
    }

    /** @return идентификаторы модулей learning path из ответа каталога */
    public static List<String> catalogModules(String json) {
        List<String> modules = new ArrayList<>();
        catalogItem(json, "learningPaths").path("modules").forEach(module -> modules.add(module.asText()));
        return modules;
    }

    /** @return адрес модуля из ответа каталога */
    public static String catalogUrl(String json) {
        return catalogItem(json, "modules").path("url").asText();
    }

    private static JsonNode catalogItem(String json, String type) {
        try {
            JsonNode item = JSON.readTree(json).path(type).path(0);
            if (item.isMissingNode()) {
                throw new ImportException("Каталог MS Learn не нашёл раздел");
            }
            return item;
        } catch (JsonProcessingException wrong) {
            throw new ImportException("Каталог MS Learn ответил не JSON", wrong);
        }
    }

    /** Вкладки: каждая панель становится блоком с подписью из её вкладки. */
    private static void labelTabs(Element content) {
        for (Element group : content.select("div.tabGroup")) {
            for (Element tab : group.select("a[role=tab]")) {
                Element panel = group.getElementById(tab.attr("aria-controls"));
                if (panel != null) {
                    group.before(variant(tab.text(), panel));
                }
            }
            group.remove();
        }
    }

    /** Блоки переключателя страницы ({@code data-pivot}): подпись по значению переключателя. */
    private static void labelPivots(Element content) {
        for (Element zone : content.select("div.zone[data-pivot]")) {
            String pivot = zone.attr("data-pivot");
            zone.replaceWith(variant(PIVOT_LABELS.getOrDefault(pivot, pivot), zone));
        }
    }

    private static Element variant(String label, Element body) {
        Element variant = new Element("div").addClass("variant");
        variant.appendElement("p").addClass("variant-label").text(label);
        variant.appendChildren(body.childNodesCopy());
        return variant;
    }

    private static String meta(Document page, String name) {
        Element meta = page.selectFirst("meta[name='" + name + "']");
        return meta == null ? "" : meta.attr("content").strip();
    }
}
