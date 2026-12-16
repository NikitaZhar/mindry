package com.mindry.text;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.commonmark.Extension;
import org.commonmark.ext.footnotes.FootnotesExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.Block;
import org.commonmark.node.Document;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.AttributeProvider;
import org.commonmark.renderer.html.HtmlRenderer;

/**
 * Текст Markdown, вставленный пользователем: деление по заголовкам на разделы и превращение в очищенный HTML.
 * Разметка — CommonMark с таблицами GFM, сносками {@code [^1]} и врезками {@code > [!note]}, как в Obsidian. Без сети и без базы — проверяется тестом.
 */
public final class Markdown {

    /** Сколько уровней заголовков становятся разделами: верхний уровень источника и два вложенных. */
    public static final int SECTION_LEVELS = 3;

    /** Заголовок ATX; закрывающие {@code #} — только после пробела, иначе «Learn C#» потерял бы «#» (как в CommonMark). */
    public static final Pattern HEADING = Pattern.compile("^(#{1,6})\\s+(.+?)(?:\\s+#+)?\\s*$");
    /**
     * Начало и конец блока кода: строки внутри него — не заголовки. Блок бывает внутри пункта списка — с любым отступом
     * и сразу после маркера («1. ```», §230): не увидеть такое начало — принять его конец за начало следующего. После
     * {@code ```} на той же строке нет {@code `} — иначе это код в строке.
     */
    public static final Pattern FENCE = Pattern.compile("^\\s*(?:(?:[-*+]|\\d{1,9}[.)])\\s+)*(?:```[^`]*$|~~~)");
    private static final List<Extension> EXTENSIONS = List.of(TablesExtension.create(), FootnotesExtension.create());
    private static final Parser PARSER = Parser.builder().extensions(EXTENSIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder().extensions(EXTENSIONS).build();
    /** Предпросмотр: при разборе запоминается, с какой строки текста начался блок (source spans). */
    private static final Parser PREVIEW_PARSER = Parser.builder().extensions(EXTENSIONS)
            .includeSourceSpans(IncludeSourceSpans.BLOCKS).build();
    /** Предпросмотр: блоку верхнего уровня — атрибут {@code data-line} с номером его первой строки (с 0). */
    private static final HtmlRenderer PREVIEW_RENDERER = HtmlRenderer.builder().extensions(EXTENSIONS)
            .attributeProviderFactory(context -> new LineNumbers()).build();
    private static final String LINE_ATTRIBUTE = "data-line";
    /** Адрес только для проверки ссылок при очистке: относительные ссылки текста ({@code /assets/12}) остаются как есть. */
    private static final String LOCAL_BASE = "http://mindry.local/";

    private Markdown() {
    }

    /**
     * Часть текста под одним заголовком.
     *
     * @param title    текст заголовка
     * @param depth    0 — раздел верхнего уровня, 1 — его подраздел, 2 — подраздел подраздела
     * @param markdown текст под заголовком до следующего заголовка-раздела (без самого заголовка и пометки адреса)
     * @param origin   адрес страницы, из которой текст ({@link #ORIGIN_MARK}), или {@code null}
     */
    public record Part(String title, int depth, String markdown, String origin) {

        /** Часть без адреса страницы — текст из PDF или набранный вручную. */
        public Part(String title, int depth, String markdown) {
            this(title, depth, markdown, null);
        }
    }

    /**
     * Строка-пометка адреса страницы сразу под заголовком: {@code <!-- source: https://… -->}. Её ставит импорт
     * веб-страницы и окно правки главы; в предпросмотре и на странице её не видно (комментарии HTML удаляются).
     */
    public static final String ORIGIN_MARK = "<!-- source: %s -->";
    private static final Pattern ORIGIN = Pattern.compile("^<!--\\s*source:\\s*(https?://\\S+?)\\s*-->\\s*$");

    /**
     * Строка-пометка подтемы сразу под верхним заголовком: {@code <!-- subtopic: Part II -->} — раздел загружается в
     * подтему источника с этим названием (§232). Ставит импорт части EPUB; в текст раздела не входит.
     */
    public static final Pattern SUBTOPIC = Pattern.compile("\\A<!-- subtopic: ([^\\n]*?) -->[ \\t]*(?:\\n|\\z)");

    /** @return строка-пометка подтемы для текста под заголовком */
    public static String subtopicMark(String title) {
        return "<!-- subtopic: " + title + " -->";
    }

    /** @return строка-пометка адреса страницы для текста под заголовком */
    public static String originMark(String url) {
        return ORIGIN_MARK.formatted(url);
    }

    /** Часть по заголовку: адрес страницы — из пометки в первой строке текста; сама пометка в текст не входит. */
    private static Part part(String title, int depth, String body) {
        String text = body.strip();
        int end = text.indexOf('\n');
        Matcher origin = ORIGIN.matcher(end < 0 ? text : text.substring(0, end));
        if (origin.matches()) {
            return new Part(title, depth, end < 0 ? "" : text.substring(end + 1).strip(), origin.group(1));
        }
        return new Part(title, depth, text);
    }

    /**
     * Деление по заголовкам. Верхний уровень — самый крупный заголовок текста (меньше всего {@code #});
     * разделами становятся он и два уровня ниже, более мелкие заголовки остаются в тексте раздела.
     * Строки внутри блоков кода ({@code ```}) заголовками не считаются.
     *
     * @param text вставленный текст
     * @return текст до первого заголовка ({@code leading}, может быть пустым) и части по порядку
     */
    public static Split split(String text) {
        return split(text, SECTION_LEVELS);
    }

    /**
     * Деление по заголовкам, как {@link #split(String)}, но разделами становятся только {@code levels} уровней:
     * текст, добавляемый в главу, даёт её разделы и подразделы — два уровня.
     */
    public static Split split(String text, int levels) {
        List<String> lines = text.replace("\r\n", "\n").lines().toList();
        int top = topLevel(lines);
        List<Part> parts = new ArrayList<>();
        StringBuilder leading = new StringBuilder();
        StringBuilder body = leading;
        String title = null;
        int depth = 0;
        boolean inCode = false;
        for (String line : lines) {
            if (FENCE.matcher(line).find()) {
                inCode = !inCode;
            }
            Matcher heading = inCode ? null : HEADING.matcher(line);
            if (heading != null && heading.matches() && heading.group(1).length() - top < levels) {
                if (title != null) {
                    parts.add(part(title, depth, body.toString()));
                }
                title = plainTitle(heading.group(2));
                depth = heading.group(1).length() - top;
                body = new StringBuilder();
            } else {
                body.append(line).append('\n');
            }
        }
        if (title != null) {
            parts.add(part(title, depth, body.toString()));
        }
        return new Split(leading.toString().strip(), parts, top);
    }

    /**
     * Строки, с которых начинаются верхние разделы текста ({@link #split(String)}): самый крупный заголовок и первый,
     * если он мельче (над ним раздела нет). Строки внутри блоков кода — не заголовки.
     *
     * @return номера строк по порядку, с 0; пусто — заголовков нет
     */
    public static List<Integer> topLines(String text) {
        List<String> lines = text.replace("\r\n", "\n").lines().toList();
        int top = topLevel(lines);
        List<Integer> found = new ArrayList<>();
        boolean inCode = false;
        for (int index = 0; index < lines.size(); index++) {
            if (FENCE.matcher(lines.get(index)).find()) {
                inCode = !inCode;
            }
            Matcher heading = HEADING.matcher(lines.get(index));
            if (!inCode && heading.matches()) {
                int depth = heading.group(1).length() - top;
                if (depth == 0 || found.isEmpty() && depth < SECTION_LEVELS) {
                    found.add(index);
                }
            }
        }
        return found;
    }

    /**
     * @param leading текст до первого заголовка
     * @param parts   части под заголовками
     * @param top     число {@code #} у заголовков верхнего уровня (у части глубины {@code d} их {@code top + d})
     */
    public record Split(String leading, List<Part> parts, int top) {
    }

    /**
     * Части, у которых нет родителя уровнем выше, — в текст предыдущей части: {@code ###} сразу после {@code #} (до
     * первого {@code ##}) остаётся заголовком в тексте главы, а не становится разделом. Иначе такой подраздел
     * поднимался бы на уровень разделов, и при следующей правке вместо {@code ###} стоял бы {@code ##}.
     *
     * Заголовок влитой части — с тем же числом {@code #}, что в тексте ({@code top + depth}: после {@code ##} заголовок
     * {@code ####} остаётся {@code ####}), под ним — пометка адреса её страницы, если он был: при следующей правке
     * часть снова получит свой адрес.
     *
     * @param split деление текста ({@link #split}); первая часть — верхнего уровня
     * @return части, в которых каждая следующая не глубже предыдущей больше чем на один уровень
     */
    public static List<Part> nested(Split split) {
        List<Part> result = new ArrayList<>();
        for (Part part : split.parts()) {
            Part previous = result.isEmpty() ? null : result.getLast();
            if (previous != null && part.depth() > previous.depth() + 1) {
                String heading = "#".repeat(split.top() + part.depth()) + " " + part.title()
                        + (part.origin() == null ? "" : "\n" + originMark(part.origin()));
                String text = (previous.markdown() + "\n\n" + heading + "\n\n" + part.markdown()).strip();
                result.set(result.size() - 1, new Part(previous.title(), previous.depth(), text, previous.origin()));
            } else {
                result.add(part);
            }
        }
        return result;
    }

    /**
     * Текст части книги — под одним верхним заголовком, чтобы при сохранении он стал одним узлом (§206). Начинается
     * единственным верхним заголовком — как есть; текст перед ним (Cosmina: авторские права над названием главы) —
     * под него; верхних заголовков несколько (Mughal: «Appendix A» и название отдельно) или ни одного — под заголовок
     * {@code title}, остальные — уровнем ниже.
     *
     * @param text  текст части
     * @param title название части — для заголовка, если своего единственного нет
     * @return текст, в котором первая строка — единственный заголовок верхнего уровня
     */
    public static String underOneHeading(String text, String title) {
        Split split = split(text, 1);
        if (split.parts().size() != 1) {
            return "# " + title + "\n\n" + demoteHeadings(text, 2).strip();
        }
        if (split.leading().isEmpty()) {
            return text.strip();
        }
        Part part = split.parts().getFirst();
        return "#".repeat(split.top()) + " " + part.title() + "\n\n" + split.leading() + "\n\n" + part.markdown();
    }

    /** @return очищенный HTML текста ({@link SafeHtml}) с врезками; ссылки на рисунки приложения ({@code /assets/12}) остаются */
    public static String toHtml(String markdown) {
        // Врезки — до очистки: очистка сводит переносы строк в пробелы, а заголовок врезки — до конца первой строки.
        return SafeHtml.clean(Callouts.apply(RENDERER.render(PARSER.parse(markdown))), LOCAL_BASE);
    }

    /**
     * HTML для предпросмотра в редакторе: как {@link #toHtml}, и у каждого блока верхнего уровня — номер его
     * первой строки в тексте ({@code data-line}), чтобы предпросмотр прокручивался к месту курсора.
     */
    public static String previewHtml(String markdown) {
        return SafeHtml.cleanPreview(Callouts.apply(PREVIEW_RENDERER.render(PREVIEW_PARSER.parse(markdown))), LOCAL_BASE);
    }

    /** Номер первой строки блока верхнего уровня; у блока кода — на {@code pre}, а не на {@code code}. */
    private static final class LineNumbers implements AttributeProvider {

        @Override
        public void setAttributes(org.commonmark.node.Node node, String tagName, java.util.Map<String, String> attributes) {
            boolean code = node instanceof FencedCodeBlock || node instanceof IndentedCodeBlock;
            if (node instanceof Block && node.getParent() instanceof Document && !node.getSourceSpans().isEmpty()
                    && (!code || tagName.equals("pre"))) {
                attributes.put(LINE_ATTRIBUTE, String.valueOf(node.getSourceSpans().getFirst().getLineIndex()));
            }
        }
    }

    /** Самый крупный уровень заголовка вне блоков кода; нет заголовков — 1. */
    private static final Pattern LINK = Pattern.compile("!?\\[([^\\]]*)\\]\\([^)]*\\)");
    /** Жирный и курсив звёздочками; подчёркивания не трогаются — они бывают в именах ({@code SCOPE_SESSION}). */
    private static final Pattern EMPHASIS = Pattern.compile("(\\*\\*|\\*)(\\S(?:.*?\\S)?)\\1");
    private static final Pattern ESCAPE = Pattern.compile("\\\\([\\\\`*_{}\\[\\]()#+\\-.!<>|])");

    /**
     * @return название раздела из заголовка без разметки: код, жирный и курсив, ссылки — текстом
     *         («The `ResourceLoader` Interface» → «The ResourceLoader Interface»); название показывается простым текстом
     */
    public static String plainTitle(String heading) {
        String title = LINK.matcher(heading).replaceAll("$1").replace("`", "");
        String previous;
        do {
            previous = title;
            title = EMPHASIS.matcher(title).replaceAll("$2");
        } while (!title.equals(previous));
        return ESCAPE.matcher(title).replaceAll("$1").strip();
    }

    /**
     * Опускает заголовки текста так, чтобы самый крупный стал уровня {@code minLevel} (не глубже 6), сохраняя их
     * соотношение; строки внутри блоков кода не меняются. Нужен для текста unit с сайта в общем тексте главы:
     * его собственные заголовки ({@code <h2>}) не должны совпасть с заголовками разделов и стать разделами.
     *
     * @param text     текст Markdown
     * @param minLevel уровень самого крупного заголовка после сдвига
     * @return текст со сдвинутыми заголовками; если заголовки уже не крупнее {@code minLevel} — без изменений
     */
    public static String demoteHeadings(String text, int minLevel) {
        List<String> lines = text.replace("\r\n", "\n").lines().toList();
        int shift = minLevel - topLevel(lines);
        if (shift <= 0 || lines.stream().noneMatch(line -> HEADING.matcher(line).matches())) {
            return text;
        }
        StringBuilder out = new StringBuilder();
        boolean inCode = false;
        for (String line : lines) {
            if (FENCE.matcher(line).find()) {
                inCode = !inCode;
            }
            Matcher heading = inCode ? null : HEADING.matcher(line);
            if (heading != null && heading.matches()) {
                int level = Math.min(heading.group(1).length() + shift, 6);
                out.append("#".repeat(level)).append(' ').append(heading.group(2));
            } else {
                out.append(line);
            }
            out.append('\n');
        }
        return out.toString();
    }

    private static int topLevel(List<String> lines) {
        int top = Integer.MAX_VALUE;
        boolean inCode = false;
        for (String line : lines) {
            if (FENCE.matcher(line).find()) {
                inCode = !inCode;
                continue;
            }
            Matcher heading = HEADING.matcher(line);
            if (!inCode && heading.matches()) {
                top = Math.min(top, heading.group(1).length());
            }
        }
        return top == Integer.MAX_VALUE ? 1 : top;
    }
}
