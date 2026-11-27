package com.mindry.webpage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * Вложенные страницы по меню сайта: в меню (документация Spring на Antora, Sphinx, MkDocs и многие другие) у пункта
 * со ссылкой на текущую страницу — вложенный список пунктов. Порядок — как в меню. Без сети — проверяется тестом.
 */
public final class PageNav {

    private PageNav() {
    }

    /**
     * @param title    название пункта меню
     * @param url      полный адрес страницы без якоря
     * @param children вложенные пункты
     */
    public record Item(String title, String url, List<Item> children) {
    }

    /**
     * @param page страница, разобранная jsoup с её адресом
     * @return вложенные пункты меню под пунктом этой страницы; пусто — меню с ними не найдено
     */
    public static List<Item> subpages(Document page) {
        String self = normal(page.location());
        for (Element link : page.select("a[href]")) {
            if (!normal(link.absUrl("href")).equals(self)) {
                continue;
            }
            Element item = link.closest("li");
            Element list = item == null ? null : nestedList(item);
            if (list != null) {
                Set<String> seen = new HashSet<>();
                seen.add(self);
                return items(list, seen);
            }
        }
        return List.of();
    }

    private static List<Item> items(Element list, Set<String> seen) {
        List<Item> items = new ArrayList<>();
        for (Element item : list.children()) {
            if (!item.tagName().equals("li")) {
                continue;
            }
            Element nested = nestedList(item);
            List<Item> children = nested == null ? List.of() : items(nested, seen);
            Element link = ownLink(item);
            String url = link == null ? "" : normal(link.absUrl("href"));
            if (url.isEmpty() || !seen.add(url)) {
                items.addAll(children);   // пункт-заголовок группы без своей страницы: его страницы — на этом уровне
            } else {
                items.add(new Item(link.text().strip(), url, children));
            }
        }
        return items;
    }

    /** @return вложенный список пункта — его прямой потомок {@code ul} или {@code ol}; нет — {@code null} */
    private static Element nestedList(Element item) {
        for (Element child : item.children()) {
            if (child.tagName().equals("ul") || child.tagName().equals("ol")) {
                return child;
            }
        }
        return null;
    }

    /** @return первая ссылка пункта, не из его вложенного списка */
    private static Element ownLink(Element item) {
        for (Element link : item.select("a[href]")) {
            if (link.closest("li") == item) {
                return link;
            }
        }
        return null;
    }

    /** Адрес без якоря и без завершающей косой черты: так сравниваются ссылки меню с адресом страницы. */
    static String normal(String url) {
        String plain = url == null ? "" : url.strip();
        int anchor = plain.indexOf('#');
        if (anchor >= 0) {
            plain = plain.substring(0, anchor);
        }
        return plain.endsWith("/") ? plain.substring(0, plain.length() - 1) : plain;
    }
}
