package com.mindry.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/**
 * Перевод сохранённого HTML раздела обратно в Markdown — для правки разделов с сайта в редакторе. HTML разделов
 * всегда очищен {@link SafeHtml}, поэтому переводится только этот набор: заголовки, абзацы, списки, блоки кода
 * с языком, таблицы, рисунки, ссылки, жирный, курсив, код в строке, цитаты и врезки. Врезки MS Learn
 * ({@code div.NOTE}, {@code div.TIP} …) становятся врезками Obsidian {@code > [!NOTE]}, подписи версий кода
 * ({@code p.variant-label}) — жирной строкой. Без сети и без базы — проверяется тестом.
 */
public final class HtmlMarkdown {

    private static final Set<String> NOTE_KINDS = Set.of("note", "tip", "important", "warning", "caution");
    private static final Pattern SPECIAL = Pattern.compile("([\\\\`*_\\[\\]<])");
    private static final Pattern CODE_LANGUAGE = Pattern.compile("(?:lang|language)-([\\w+#-]+)");
    private static final String CELL_BREAK = "<br>";

    private HtmlMarkdown() {
    }

    /** @return Markdown того же содержания; пустая строка для пустого HTML */
    public static String convert(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        List<String> blocks = new ArrayList<>();
        blocks(Jsoup.parseBodyFragment(html).body(), blocks);
        return String.join("\n\n", blocks).strip();
    }

    private static void blocks(Element parent, List<String> out) {
        StringBuilder loose = new StringBuilder();
        for (Node node : parent.childNodes()) {
            if (node instanceof Element element && isBlock(element)) {
                addLoose(loose, out);
                block(element, out);
            } else {
                loose.append(node instanceof Element element ? inline(element) : text(node));
            }
        }
        addLoose(loose, out);
    }

    private static void addLoose(StringBuilder loose, List<String> out) {
        if (!loose.toString().isBlank()) {
            out.add(loose.toString().strip());
        }
        loose.setLength(0);
    }

    private static boolean isBlock(Element element) {
        return switch (element.tagName()) {
            case "p", "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "pre", "table", "blockquote", "div", "section", "dl", "hr" -> true;
            default -> false;
        };
    }

    private static void block(Element element, List<String> out) {
        String tag = element.tagName();
        switch (tag) {
            case "h1", "h2", "h3", "h4", "h5", "h6" -> out.add("#".repeat(tag.charAt(1) - '0') + " " + inlineOf(element));
            case "p" -> out.add(element.hasClass("variant-label") ? "**" + inlineOf(element) + "**" : inlineOf(element));
            case "ul", "ol" -> out.add(list(element, 0));
            case "pre" -> out.add(code(element));
            case "table" -> out.add(table(element));
            case "blockquote" -> out.add(quoted(element, null));
            case "hr" -> out.add("---");
            default -> division(element, out);
        }
    }

    /** {@code div}: врезка MS Learn или Obsidian — врезкой; остальное — его содержимым. */
    private static void division(Element element, List<String> out) {
        String kind = element.classNames().stream().map(name -> name.toLowerCase(Locale.ROOT))
                .filter(NOTE_KINDS::contains).findFirst().orElse(null);
        if (kind == null && element.hasClass("callout")) {
            kind = element.classNames().stream().filter(name -> name.startsWith("callout-"))
                    .map(name -> name.substring("callout-".length())).findFirst().orElse("note");
        }
        if (kind == null) {
            blocks(element, out);
            return;
        }
        out.add(quoted(element, kind));
    }

    /** Цитата или врезка: строки содержимого с «> »; у врезки первая строка — {@code [!ВИД]}, её подпись опускается. */
    private static String quoted(Element element, String kind) {
        Element body = element.clone();
        Element first = body.children().first();
        if (kind != null && first != null && first.tagName().equals("p")
                && (first.hasClass("callout-title") || first.text().strip().equalsIgnoreCase(kind))) {
            first.remove();
        }
        List<String> inner = new ArrayList<>();
        blocks(body, inner);
        StringBuilder text = new StringBuilder();
        if (kind != null) {
            text.append("> [!").append(kind.toUpperCase(Locale.ROOT)).append("]\n");
        }
        String content = String.join("\n\n", inner);
        for (String line : content.split("\n", -1)) {
            text.append(line.isEmpty() ? ">" : "> " + line).append('\n');
        }
        return text.toString().stripTrailing();
    }

    private static String list(Element list, int depth) {
        StringBuilder text = new StringBuilder();
        int number = 1;
        for (Element item : list.children()) {
            if (!item.tagName().equals("li")) {
                continue;
            }
            String marker = list.tagName().equals("ol") ? number++ + ". " : "- ";
            StringBuilder own = new StringBuilder();
            List<String> nested = new ArrayList<>();
            for (Node node : item.childNodes()) {
                if (node instanceof Element element && (element.tagName().equals("ul") || element.tagName().equals("ol"))) {
                    nested.add(list(element, depth + 1));
                } else if (node instanceof Element element && isBlock(element)) {
                    List<String> inner = new ArrayList<>();
                    block(element, inner);
                    own.append(own.isEmpty() ? "" : "\n\n").append(String.join("\n\n", inner));
                } else {
                    own.append(node instanceof Element element ? inline(element) : text(node));
                }
            }
            String indent = "  ".repeat(depth);
            String body = own.toString().strip().replace("\n", "\n" + indent + " ".repeat(marker.length()));
            text.append(indent).append(marker).append(body).append('\n');
            nested.forEach(sub -> text.append(sub).append('\n'));
        }
        return text.toString().stripTrailing();
    }

    private static String code(Element pre) {
        Element code = pre.selectFirst("code");
        Element source = code == null ? pre : code;
        String language = "";
        var match = CODE_LANGUAGE.matcher(source.className());
        if (match.find()) {
            language = match.group(1);
        }
        return "```" + language + "\n" + source.wholeText().replaceAll("\n+$", "") + "\n```";
    }

    /** Таблица GFM: шапка — первая строка; в ячейке переносы — {@code <br>}. */
    private static String table(Element table) {
        List<List<String>> rows = new ArrayList<>();
        for (Element row : table.select("tr")) {
            List<String> cells = new ArrayList<>();
            for (Element cell : row.select("> th, > td")) {
                List<String> parts = new ArrayList<>();
                blocks(cell, parts);
                cells.add(String.join(CELL_BREAK, parts).replaceAll(" *\n *", CELL_BREAK).replace("|", "\\|"));
            }
            rows.add(cells);
        }
        if (rows.isEmpty()) {
            return "";
        }
        int columns = rows.stream().mapToInt(List::size).max().orElse(1);
        StringBuilder text = new StringBuilder();
        for (int index = 0; index < rows.size(); index++) {
            List<String> cells = new ArrayList<>(rows.get(index));
            while (cells.size() < columns) {
                cells.add("");
            }
            text.append("| ").append(String.join(" | ", cells)).append(" |\n");
            if (index == 0) {
                text.append("|").append(" --- |".repeat(columns)).append('\n');
            }
        }
        return text.toString().stripTrailing();
    }

    private static String inlineOf(Element element) {
        StringBuilder text = new StringBuilder();
        element.childNodes().forEach(node -> text.append(node instanceof Element child ? inline(child) : text(node)));
        return text.toString().replaceAll("[ \\t]+", " ").strip();
    }

    private static String inline(Element element) {
        return switch (element.tagName()) {
            case "strong", "b" -> wrap("**", inlineOf(element));
            case "em", "i" -> wrap("*", inlineOf(element));
            case "code" -> element.text().contains("`") ? "`` " + element.text() + " ``" : "`" + element.text() + "`";
            case "a" -> "[" + inlineOf(element) + "](" + element.attr("href") + ")";
            case "img" -> "![" + element.attr("alt").replace("]", "") + "](" + element.attr("src") + ")";
            case "br" -> "  \n";
            case "kbd", "sup", "sub" -> "<" + element.tagName() + ">" + element.text() + "</" + element.tagName() + ">";
            default -> inlineOf(element);
        };
    }

    private static String wrap(String mark, String content) {
        return content.isBlank() ? content : mark + content + mark;
    }

    private static String text(Node node) {
        return node instanceof TextNode text ? SPECIAL.matcher(text.getWholeText().replace('\n', ' ')).replaceAll("\\\\$1") : "";
    }
}
