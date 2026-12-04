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
            String whole = text.getWholeText();
            // Строка метки продолжается разметкой («… not *The Design*. The book …»): заголовок — вся строка до переноса,
            // а не только текст до первого выделения, иначе выделение с остатком строки уходило в следующий абзац.
            Node after = text.nextSibling();
            boolean lineBreak = after instanceof Element element && element.tagName().equals("br");
            if (lineBreak && mark.end() == whole.length()) {
                after.remove();   // «[!NOTE]» и жёсткий перенос: строка метки кончилась, заголовок — по виду врезки
            }
            boolean lineGoesOn = mark.end() == whole.length() && !whole.endsWith("\n") && !lineBreak && after != null;
            Element heading = new Element("p").addClass("callout-title");
            heading.appendText(mark.group(2).isBlank() && !lineGoesOn ? capitalized(kind)
                    : lineGoesOn ? mark.group(2).stripLeading() : mark.group(2).strip());
            text.text(whole.substring(mark.end()));
            if (lineGoesOn) {
                restOfLine(text, heading);
            }
            if (first.text().isBlank() && first.children().isEmpty()) {
                first.remove();
            }
            Element callout = new Element("div").addClass("callout").addClass("callout-" + kind);
            if (quote.hasAttr("data-line")) {
                callout.attr("data-line", quote.attr("data-line"));
            }
            callout.appendChild(heading);
            for (Node child : quote.childNodesCopy()) {
                callout.appendChild(child);
            }
            quote.replaceWith(callout);
        }
        return document.body().html();
    }

    /**
     * Переносит в заголовок врезки всё, что стоит после метки на той же строке: узлы после {@code start} до первого
     * переноса строки (в тексте — {@code \n}, или {@code <br>}). Текст после переноса остаётся в абзаце.
     *
     * @param start   текст после метки (пустой — метка и начало строки уже в заголовке)
     * @param heading заголовок врезки
     */
    private static void restOfLine(TextNode start, Element heading) {
        Node node = start.nextSibling();
        while (node != null) {
            Node next = node.nextSibling();
            if (node instanceof Element element && element.tagName().equals("br")) {
                element.remove();
                return;
            }
            if (node instanceof TextNode part && part.getWholeText().contains("\n")) {
                String value = part.getWholeText();
                int end = value.indexOf('\n');
                heading.appendText(value.substring(0, end));
                part.text(value.substring(end + 1));
                return;
            }
            heading.appendChild(node);
            node = next;
        }
    }

    private static String capitalized(String kind) {
        return kind.substring(0, 1).toUpperCase(Locale.ROOT) + kind.substring(1);
    }
}
