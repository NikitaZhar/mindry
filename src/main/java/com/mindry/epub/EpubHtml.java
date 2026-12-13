package com.mindry.epub;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/**
 * HTML фрагмента epub — в обычную разметку, которую переводит в Markdown {@link com.mindry.text.HtmlMarkdown} (§190):
 * роли классов CSS книги ({@link EpubStyles}) становятся тегами — абзац или блок моноширинным шрифтом — {@code <pre>}
 * (строки — по {@code <br>} и вложенным абзацам), кусок строки — {@code <code>}, жирный — {@code <strong>}, курсив —
 * {@code <em>}, блок в рамке — врезка ({@code div.note}). Обёртки epub 3 ({@code section}, {@code figure},
 * {@code aside} …) — {@code div}, подпись рисунка — абзац. Ссылки внутри книги — текстом; абзац из одних таких ссылок
 * (Mughal: «Click here to view code image» — на картинку листинга) убирается. Рисунок — адрес из {@code image} или
 * убирается, если файла в книге нет.
 */
final class EpubHtml {

    /** Обёртки, которые {@code HtmlMarkdown} не знает: их содержимое — блоками, как у {@code div}. */
    private static final String CONTAINERS = "section, article, aside, header, footer, main, figure, hgroup";
    /** Элементы внутри строки: якорь на них — место в своём блоке. */
    private static final Set<String> INLINE = Set.of("span", "a", "em", "i", "b", "strong", "code", "sup", "sub",
            "small", "abbr", "cite", "var", "samp", "kbd", "u", "s", "q", "br", "img");
    private static final Set<String> LINE_BLOCKS = Set.of("p", "div");
    private static final String BLOCKS_INSIDE = "p, div, pre, ul, ol, table";
    /** Адрес со схемой ({@code https:}, {@code mailto:}) — вне книги; без схемы — файл книги. */
    private static final Pattern EXTERNAL = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*:.*");
    private static final int DEEPEST_HEADING = 6;

    private EpubHtml() {
    }

    /** @return элемент внутри строки — якорь на нём относится к блоку, в котором он стоит */
    static boolean isInline(Element element) {
        return INLINE.contains(element.tagName());
    }

    /**
     * @param body   тело одного файла главы (уже обрезанное по якорям)
     * @param styles роли классов книги
     * @param image  адрес картинки в тексте файла → её адрес во фрагменте ({@code figure:N}); {@code null} — файла нет
     */
    static void normalize(Element body, EpubStyles styles, Function<String, String> image) {
        body.select("script, style, svg, nav, link, meta").remove();
        body.select("p").stream().filter(EpubHtml::onlyBookLinks).toList().forEach(Node::remove);
        for (Element block : body.select("p, div").stream().toList()) {
            if (within(block, body) && block.closest("pre") == null && styles.has(block, EpubStyles.Role.MONO)) {
                block.replaceWith(new Element("pre").text(lines(block)));
            }
        }
        for (Element cell : body.select("li, td, th")) {
            if (styles.has(cell, EpubStyles.Role.MONO) && cell.closest("pre") == null) {
                List<Element> holders = cell.select("p").isEmpty() ? List.of(cell) : cell.select("p");
                holders.stream().filter(holder -> !holder.text().isBlank()).forEach(EpubHtml::wrapInCode);
            }
        }
        for (Element span : body.select("span")) {
            if (span.closest("pre, code") != null) {
                continue;
            }
            if (styles.has(span, EpubStyles.Role.MONO)) {
                span.tagName("code");
            } else if (styles.has(span, EpubStyles.Role.BOLD)) {
                span.tagName("strong");
            } else if (styles.has(span, EpubStyles.Role.ITALIC)) {
                span.tagName("em");
            }
        }
        body.select("div").stream().filter(division -> styles.has(division, EpubStyles.Role.FRAME))
                .forEach(division -> division.addClass("note"));
        body.select(CONTAINERS).forEach(container -> container.tagName("div"));
        body.select("figcaption").forEach(caption -> caption.tagName("p"));
        body.select("h1, h2, h3, h4, h5, h6").forEach(heading ->
                heading.select("br").forEach(lineBreak -> lineBreak.replaceWith(new TextNode(" "))));
        body.select("a").stream().filter(link -> !EXTERNAL.matcher(link.attr("href")).matches()).toList()
                .forEach(Element::unwrap);
        for (Element picture : body.select("img")) {
            String address = image.apply(picture.attr("src"));
            if (address == null) {
                picture.remove();
            } else {
                picture.attr("src", address).attr("alt", picture.attr("alt").replaceAll("\\s+", " ").strip());
            }
        }
    }

    /**
     * Уровни заголовков фрагмента — от первого: самый крупный заголовок становится {@code h1} (глава Mughal — {@code
     * h2}, раздел — {@code h4}); дальше Markdown режет текст на узлы по ним, как у фрагмента PDF.
     */
    static void shiftHeadings(Element body) {
        int top = body.select("h1, h2, h3, h4, h5, h6").stream().mapToInt(EpubHtml::level).min().orElse(1);
        for (Element heading : body.select("h1, h2, h3, h4, h5, h6")) {
            heading.tagName("h" + Math.min(DEEPEST_HEADING, level(heading) - top + 1));
        }
    }

    private static int level(Element heading) {
        return heading.tagName().charAt(1) - '0';
    }

    /** @return абзац с текстом, весь текст которого — ссылки внутри книги, без картинок */
    private static boolean onlyBookLinks(Element paragraph) {
        if (paragraph.text().isBlank() || !paragraph.select("img").isEmpty()) {
            return false;
        }
        Element rest = paragraph.clone();
        rest.select("a[href]").stream().filter(link -> !EXTERNAL.matcher(link.attr("href")).matches())
                .forEach(Node::remove);
        return rest.text().isBlank() && rest.select("a[href]").isEmpty();
    }

    /** @return элемент ещё в теле — внешний блок кода, уже заменённый на {@code <pre>}, отрезает вложенные */
    private static boolean within(Element element, Element body) {
        for (Element node = element; node != null; node = node.parent()) {
            if (node == body) {
                return true;
            }
        }
        return false;
    }

    /** Содержимое элемента — внутрь {@code <code>}: ячейка или пункт моноширинным шрифтом — код в строке. */
    private static void wrapInCode(Element holder) {
        List<Node> content = new ArrayList<>(holder.childNodes());
        Element code = holder.appendElement("code");
        content.forEach(code::appendChild);
        code.select(BLOCKS_INSIDE).forEach(Element::unwrap);
    }

    /**
     * @return текст блока кода: {@code <br>} и границы вложенных абзацев — переводы строки; перевод строки в самом HTML
     *         — пробел (у этих книг строки кода разделяет {@code <br>}); неразрывный пробел — пробел; пробелы в конце
     *         строки и пустые строки в начале и конце убираются
     */
    static String lines(Element block) {
        StringBuilder text = new StringBuilder();
        collectLines(block, text);
        String joined = text.toString().replace('\u00a0', ' ').replaceAll("[ \\t]+\n", "\n");
        return joined.replaceAll("^\n+", "").replaceAll("\\s+$", "");
    }

    private static void collectLines(Element element, StringBuilder text) {
        for (Node child : element.childNodes()) {
            if (child instanceof TextNode piece) {
                text.append(piece.getWholeText().replace('\n', ' '));
            } else if (child instanceof Element inner && inner.tagName().equals("br")) {
                text.append('\n');
            } else if (child instanceof Element inner) {
                boolean line = LINE_BLOCKS.contains(inner.tagName());
                if (line && !text.isEmpty() && text.charAt(text.length() - 1) != '\n') {
                    text.append('\n');
                }
                collectLines(inner, text);
                if (line) {
                    text.append('\n');
                }
            }
        }
    }
}
