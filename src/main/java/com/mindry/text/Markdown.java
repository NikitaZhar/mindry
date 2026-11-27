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

    private static final Pattern HEADING = Pattern.compile("^(#{1,6})\\s+(.+?)\\s*#*\\s*$");
    private static final Pattern FENCE = Pattern.compile("^\\s{0,3}(```|~~~)");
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
     * @param markdown текст под заголовком до следующего заголовка-раздела (без самого заголовка)
     */
    public record Part(String title, int depth, String markdown) {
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
                    parts.add(new Part(title, depth, body.toString().strip()));
                }
                title = heading.group(2);
                depth = heading.group(1).length() - top;
                body = new StringBuilder();
            } else {
                body.append(line).append('\n');
            }
        }
        if (title != null) {
            parts.add(new Part(title, depth, body.toString().strip()));
        }
        return new Split(leading.toString().strip(), parts);
    }

    /**
     * @param leading текст до первого заголовка
     * @param parts   части под заголовками
     */
    public record Split(String leading, List<Part> parts) {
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
