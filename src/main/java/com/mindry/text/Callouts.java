package com.mindry.text;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/**
 * Врезки Obsidian: цитата, первая строка которой {@code [!note]} (или {@code [!tip]}, {@code [!warning]} …,
 * необязательно с заголовком после метки), становится блоком {@code div.callout callout-<вид>} с заголовком
 * {@code p.callout-title}. Цитата без метки остаётся цитатой.
 */
final class Callouts {

    /** Метка в начале первой строки цитаты и заголовок до конца строки. */
    private static final Pattern MARK = Pattern.compile("^\\s*\\[!([A-Za-z]+)\\][-+]?[ \\t]*([^\\n]*)\\n?");

    private Callouts() {
    }

    /**
     * @param html HTML из Markdown до очистки (переносы строк в тексте ещё есть)
     * @return тот же HTML с врезками вместо цитат с меткой
     */
    static String apply(String html) {
        Document document = Jsoup.parseBodyFragment(html);
        for (Element quote : document.select("blockquote")) {
            Element first = quote.children().first();
            if (first == null || !first.tagName().equals("p") || first.childNodeSize() == 0
                    || !(first.childNode(0) instanceof TextNode text)) {
                continue;
            }
            Matcher mark = MARK.matcher(text.getWholeText());
            if (!mark.find()) {
                continue;
            }
            String kind = mark.group(1).toLowerCase(Locale.ROOT);
            String title = mark.group(2).isBlank() ? capitalized(kind) : mark.group(2).strip();
            text.text(text.getWholeText().substring(mark.end()));
            if (first.text().isBlank() && first.children().isEmpty()) {
                first.remove();
            }
            Element callout = new Element("div").addClass("callout").addClass("callout-" + kind);
            if (quote.hasAttr("data-line")) {
                callout.attr("data-line", quote.attr("data-line"));
            }
            callout.appendElement("p").addClass("callout-title").text(title);
            for (Node child : quote.childNodesCopy()) {
                callout.appendChild(child);
            }
            quote.replaceWith(callout);
        }
        return document.body().html();
    }

    private static String capitalized(String kind) {
        return kind.substring(0, 1).toUpperCase(Locale.ROOT) + kind.substring(1);
    }
}
