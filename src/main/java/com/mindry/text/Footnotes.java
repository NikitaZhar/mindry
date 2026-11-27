package com.mindry.text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Приводит сноски текста Markdown к виду, который переживает деление на разделы.
 * <ul>
 *   <li>Текст сноски {@code [^N]: …} переносится к ссылке: перед первым заголовком после первой ссылки на него.
 *   Раздел показывается отдельной страницей, и сноска, оставшаяся в соседнем разделе, на ней не видна.</li>
 *   <li>В книгах нумерация сносок начинается заново в каждой главе. Глава — часть текста под самым крупным
 *   заголовком. Метка, уже занятая в прежней главе, получает суффикс: {@code [^1]} второй главы — {@code [^1-2]}.</li>
 * </ul>
 * Строки внутри блоков кода не меняются. Без сети и без базы — проверяется тестом.
 */
public final class Footnotes {

    private static final Pattern HEADING = Pattern.compile("^(#{1,6})\\s+\\S.*$");
    private static final Pattern FENCE = Pattern.compile("^\\s{0,3}(```|~~~)");
    private static final Pattern DEFINITION = Pattern.compile("^\\[\\^([^\\]\\s]+)\\]:\\s?(.*)$");
    private static final Pattern REFERENCE = Pattern.compile("\\[\\^([^\\]\\s]+)\\](?!:)");

    private Footnotes() {
    }

    /** @return текст с перенесёнными и, где надо, переименованными сносками */
    public static String arrange(String markdown) {
        List<String> lines = markdown.replace("\r\n", "\n").lines().toList();
        int top = topLevel(lines);
        List<String> out = new ArrayList<>();
        Set<String> usedLabels = new HashSet<>();
        List<String> chapter = new ArrayList<>();
        boolean inCode = false;
        for (String line : lines) {
            boolean fence = FENCE.matcher(line).find();
            if (!inCode && !fence && isHeading(line, top) && !chapter.isEmpty()) {
                out.addAll(chapter(chapter, usedLabels));
                chapter = new ArrayList<>();
            }
            chapter.add(line);
            if (fence) {
                inCode = !inCode;
            }
        }
        out.addAll(chapter(chapter, usedLabels));
        return String.join("\n", out).strip() + "\n";
    }

    /** Одна глава: метки — без повторов с прежними главами, тексты сносок — к ссылкам. */
    private static List<String> chapter(List<String> lines, Set<String> usedLabels) {
        Map<String, String> definitions = new LinkedHashMap<>();
        List<String> body = new ArrayList<>();
        boolean inCode = false;
        for (String line : lines) {
            if (FENCE.matcher(line).find()) {
                inCode = !inCode;
            }
            Matcher definition = inCode ? null : DEFINITION.matcher(line);
            if (definition != null && definition.matches() && !definitions.containsKey(definition.group(1))) {
                definitions.put(definition.group(1), definition.group(2));
            } else {
                body.add(line);
            }
        }
        if (definitions.isEmpty()) {
            return lines;
        }
        Map<String, String> labels = new HashMap<>();
        definitions.keySet().forEach(label -> labels.put(label, unique(label, usedLabels)));

        // Где поставить текст сноски: перед заголовком, следующим за первой ссылкой; без ссылки — в конец главы.
        Set<String> placed = new HashSet<>();
        List<String> pending = new ArrayList<>();
        List<String> out = new ArrayList<>();
        inCode = false;
        for (String line : body) {
            boolean fence = FENCE.matcher(line).find();
            if (!inCode && !fence && HEADING.matcher(line).matches() && !pending.isEmpty()) {
                emit(pending, definitions, labels, out);
                pending.clear();
            }
            if (inCode || fence) {
                out.add(line);
            } else {
                Matcher reference = REFERENCE.matcher(line);
                StringBuilder renamed = new StringBuilder();
                while (reference.find()) {
                    String label = reference.group(1);
                    String target = labels.getOrDefault(label, label);
                    reference.appendReplacement(renamed, Matcher.quoteReplacement("[^" + target + "]"));
                    if (definitions.containsKey(label) && placed.add(label)) {
                        pending.add(label);
                    }
                }
                reference.appendTail(renamed);
                out.add(renamed.toString());
            }
            if (fence) {
                inCode = !inCode;
            }
        }
        definitions.keySet().stream().filter(label -> !placed.contains(label)).forEach(pending::add);
        emit(pending, definitions, labels, out);
        return out;
    }

    private static void emit(List<String> pending, Map<String, String> definitions, Map<String, String> labels, List<String> out) {
        if (pending.isEmpty()) {
            return;
        }
        while (!out.isEmpty() && out.get(out.size() - 1).isBlank()) {
            out.remove(out.size() - 1);
        }
        for (String label : pending) {
            out.add("");
            out.add("[^" + labels.get(label) + "]: " + definitions.get(label));
        }
        out.add("");
    }

    private static String unique(String label, Set<String> used) {
        String candidate = label;
        for (int copy = 2; !used.add(candidate); copy++) {
            candidate = label + "-" + copy;
        }
        return candidate;
    }

    private static boolean isHeading(String line, int top) {
        Matcher heading = HEADING.matcher(line);
        return heading.matches() && heading.group(1).length() == top;
    }

    private static int topLevel(List<String> lines) {
        int top = 7;
        boolean inCode = false;
        for (String line : lines) {
            if (FENCE.matcher(line).find()) {
                inCode = !inCode;
            } else if (!inCode) {
                Matcher heading = HEADING.matcher(line);
                if (heading.matches()) {
                    top = Math.min(top, heading.group(1).length());
                }
            }
        }
        return top;
    }
}
