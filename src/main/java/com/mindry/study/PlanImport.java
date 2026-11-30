package com.mindry.study;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.mindry.text.Markdown;

/**
 * Файл учебного плана (как в папке «learning plans») → чистый текст плана для редактора ({@link #clean}). Без базы —
 * проверяется тестом. Первым узлом «Источники» — рекомендованные источники из части файла до плана
 * ({@link #sources}), дальше заголовки узлов плана и строки-материалы. Сохранённый текст плана разбирает
 * {@link PlanText}.
 * Правила разбора файла:
 * <ul>
 *   <li><b>Где план.</b> План — часть файла под последним заголовком, в названии которого есть «учебный план»
 *   («# Часть B. Учебный план»), до следующего заголовка того же или более крупного уровня. Анализ источников,
 *   расписание, ссылки в других частях не берутся. Если такого заголовка нет — весь файл.</li>
 *   <li><b>Узлы.</b> Каждый заголовок внутри плана — узел; вложенность — по уровню заголовка («## Блок» →
 *   «### Этап» → «#### 0.1»).</li>
 *   <li><b>Материалы.</b> Пункт маркированного списка без отступа («- 📘 [Курс](https://…)»), шаг нумерованного
 *   списка со ссылкой и отдельная строка со ссылкой («🧪 **Лаба 02a:** [Manage RBAC](https://…)»). Строка с
 *   несколькими ресурсами через « · » даёт несколько материалов; от каждого остаётся текст до конца последней
 *   ссылки (значок, подпись, ссылки — «IDE: [IntelliJ](…) или [VS Code](…)») — пояснения после неё не берутся.</li>
 *   <li><b>Не берутся</b> (решение владельца 30.11: лишний текст): абзацы («Цель: …»), строки «✅ проверь себя»,
 *   строки с отступом (вложенные списки), врезки, таблицы, код.</li>
 * </ul>
 */
public final class PlanImport {

    private static final Pattern BULLET = Pattern.compile("^[-*+]\\s+(.*)$");
    private static final Pattern NUMBERED = Pattern.compile("^\\d+[.)]\\s+(.*)$");
    /** Начало строки, которая не становится материалом даже со ссылкой: врезка, таблица. */
    private static final Pattern NOT_MATERIAL = Pattern.compile("^[>|]");
    /** Ссылка Markdown с адресом http(s): по ней абзац становится материалом. */
    private static final Pattern WEB_LINK = Pattern.compile("\\[[^\\]]*\\]\\(https?://[^)\\s]+\\)");
    /** Любая ссылка Markdown — до конца последней из них обрезается материал. */
    private static final Pattern ANY_LINK = Pattern.compile("\\[[^\\]]*\\]\\([^)\\s]+\\)");
    /** Разделитель нескольких ресурсов в одной строке плана. */
    private static final String RESOURCE_SEPARATOR = " · ";
    private static final String PLAN_HEADING = "учебный план";
    /** Начало абзаца обозначений плана: «**Обозначения:** 📘 теория · 📗 книга (Kelly = **K**) …». */
    private static final String LEGEND_START = "**Обозначения";
    private static final String SELF_CHECK = "✅";
    /** Горизонтальная линия Markdown. */
    private static final Pattern RULE = Pattern.compile("^ {0,3}(-{3,}|\\*{3,}|_{3,})\\s*$");
    /** Адрес http(s) в строке — в ссылке Markdown или просто текстом («Exam page: https://…»). */
    private static final Pattern ANY_URL = Pattern.compile("https?://[^\\s)>|]+");
    /** Адрес текстом, не внутри ссылки: такой Markdown не показывает ссылкой, он оборачивается в {@code <…>}. */
    private static final Pattern BARE_URL = Pattern.compile("(?<![(<\\[])https?://[^\\s)>|]+");
    /** Строка-разделитель шапки таблицы: {@code |---|:---:|}. */
    private static final Pattern TABLE_RULE = Pattern.compile("^\\|[\\s:|-]+$");
    /** Номер подраздела анализа в начале заголовка: «A.2 ». */
    private static final Pattern SECTION_NUMBER = Pattern.compile("^\\p{Lu}\\.\\d+\\.?\\s+");
    private static final String SOURCES_TITLE = "Источники";
    /** Самый мелкий заголовок Markdown. */
    private static final int MAX_HEADING_LEVEL = 6;

    private PlanImport() {
    }

    /**
     * Узел плана из файла.
     *
     * @param title     название — заголовок без разметки
     * @param materials материалы Markdown по порядку
     * @param children  вложенные узлы по порядку
     */
    record Node(String title, List<String> materials, List<Node> children) {
    }

    /**
     * Файл учебного плана → текст плана: заголовки узлов ({@code #} — верхний уровень плана, глубже — больше
     * {@code #}, не больше шести) и под каждым материалы строками списка {@code - …}.
     *
     * @param file содержимое файла
     * @return текст плана; пустая строка, если в плане файла нет заголовков (одни «Источники» — не план)
     */
    public static String clean(String file) {
        List<String> lines = PlanText.lines(file);
        PlanRange range = planRange(lines);
        List<Node> nodes = nodes(lines, range);
        if (nodes.isEmpty()) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        if (range.start() > 0) {
            text.append(sources(lines.subList(0, range.start() - 1), range.level(),
                    legend(lines.subList(range.start(), range.end()))));
        }
        appendNodes(text, nodes, 1);
        return text.toString().strip();
    }

    /**
     * Часть файла, где план.
     *
     * @param start первая строка после заголовка «… учебный план» (0 — заголовка нет, план — весь файл)
     * @param end   строка следующего заголовка того же или более крупного уровня или конец файла (не включая)
     * @param level уровень заголовка плана; 0 — заголовка нет
     */
    private record PlanRange(int start, int end, int level) {
    }

    /**
     * Часть файла до заголовка плана (анализ источников) → узел «# Источники». Берутся строки с адресом http(s):
     * пункты списка, абзацы и врезки — до конца последней ссылки (без пояснений), строки таблиц — ячейка со ссылкой
     * целиком (название, издание, ссылки), без остальных столбцов. Источник, адрес которого уже был, пропускается.
     * Ссылки под заголовками подразделов («### Книги», «## A.2 Сравнение ресурсов» — без номера «A.2») — во
     * вложенных узлах {@code ##}, под заголовками уровня частей файла — прямо в «Источниках».
     *
     * @param lines     строки до заголовка плана
     * @param planLevel уровень заголовка плана: заголовки этого уровня и крупнее — части файла
     * @param legend    строка «Обозначения» плана — первой в «Источниках»; может быть пустой
     * @return текст узла с пустой строкой в конце; пустая строка, если источников и обозначений нет
     */
    static String sources(List<String> lines, int planLevel, String legend) {
        List<String> direct = new ArrayList<>();
        Map<String, List<String>> groups = new LinkedHashMap<>();
        Set<String> seen = new HashSet<>();
        List<String> target = direct;
        boolean inCode = false;
        for (String line : lines) {
            if (PlanText.FENCE.matcher(line).find()) {
                inCode = !inCode;
                continue;
            }
            int level = inCode ? 0 : PlanText.headingLevel(line);
            if (level > 0) {
                String title = SECTION_NUMBER.matcher(Markdown.plainTitle(PlanText.heading(line))).replaceFirst("");
                target = level <= planLevel ? direct : groups.computeIfAbsent(title, group -> new ArrayList<>());
                continue;
            }
            String source = inCode ? null : source(line);
            if (source != null && seen.add(firstUrl(source))) {
                target.add(source);
            }
        }
        groups.values().removeIf(List::isEmpty);
        if (direct.isEmpty() && groups.isEmpty() && legend.isEmpty()) {
            return "";
        }
        StringBuilder text = new StringBuilder("# ").append(SOURCES_TITLE).append("\n\n");
        if (!legend.isEmpty()) {
            text.append(legend).append("\n\n");
        }
        appendList(text, direct);
        groups.forEach((title, list) -> {
            text.append("## ").append(title).append("\n\n");
            appendList(text, list);
        });
        return text.toString();
    }

    /** @return источник из строки анализа или {@code null}, если в строке нет адреса http(s) */
    private static String source(String line) {
        String text = line.strip().replaceFirst("^>\\s?", "").strip();
        if (!ANY_URL.matcher(text).find() || TABLE_RULE.matcher(text).matches()) {
            return null;
        }
        String source;
        if (text.startsWith("|")) {
            source = null;
            for (String cell : text.split("\\|")) {
                if (ANY_URL.matcher(cell).find()) {
                    source = cell.strip();
                    break;
                }
            }
        } else {
            Matcher bullet = BULLET.matcher(text);
            Matcher numbered = NUMBERED.matcher(text);
            source = upToLastLink(bullet.matches() ? bullet.group(1) : numbered.matches() ? numbered.group(1) : text);
        }
        return source == null ? null : BARE_URL.matcher(source).replaceAll("<$0>");
    }

    /** @return первый адрес http(s) источника — по нему пропускаются повторы */
    private static String firstUrl(String source) {
        Matcher url = ANY_URL.matcher(source);
        return url.find() ? url.group() : source;
    }

    /**
     * @return абзац «**Обозначения…**» между заголовком плана и первым узлом одной строкой (в файле он бывает в две
     *         строки); пустая строка, если его нет. Другой текст там не берётся.
     */
    private static String legend(List<String> plan) {
        StringBuilder legend = new StringBuilder();
        for (String line : plan) {
            if (PlanText.headingLevel(line) > 0 || !legend.isEmpty() && (line.isBlank() || RULE.matcher(line).matches())) {
                break;
            }
            if (!legend.isEmpty() || line.strip().startsWith(LEGEND_START)) {
                legend.append(legend.isEmpty() ? "" : " ").append(line.strip());
            }
        }
        return legend.toString();
    }

    private static void appendList(StringBuilder text, List<String> items) {
        items.forEach(item -> text.append("- ").append(item).append('\n'));
        if (!items.isEmpty()) {
            text.append('\n');
        }
    }

    private static void appendNodes(StringBuilder text, List<Node> nodes, int level) {
        for (Node node : nodes) {
            text.append("#".repeat(Math.min(level, MAX_HEADING_LEVEL))).append(' ').append(node.title()).append("\n\n");
            for (String material : node.materials()) {
                text.append("- ").append(material).append('\n');
            }
            if (!node.materials().isEmpty()) {
                text.append('\n');
            }
            appendNodes(text, node.children(), level + 1);
        }
    }

    /**
     * @param text содержимое файла
     * @return узлы верхнего уровня плана по порядку; пусто, если в плане нет заголовков
     */
    static List<Node> parse(String text) {
        List<String> lines = PlanText.lines(text);
        return nodes(lines, planRange(lines));
    }

    private static List<Node> nodes(List<String> lines, PlanRange range) {
        List<Draft> roots = new ArrayList<>();
        Deque<Draft> open = new ArrayDeque<>();
        Draft current = null;
        boolean inCode = false;
        for (String line : lines.subList(range.start(), range.end())) {
            if (PlanText.FENCE.matcher(line).find()) {
                inCode = !inCode;
                continue;
            }
            int level = inCode ? 0 : PlanText.headingLevel(line);
            if (level > range.level()) {
                current = new Draft(Markdown.plainTitle(PlanText.heading(line)), level);
                while (!open.isEmpty() && open.peek().level >= level) {
                    open.pop();
                }
                (open.isEmpty() ? roots : open.peek().children).add(current);
                open.push(current);
            } else if (current != null && !inCode) {
                current.materials.addAll(materials(line));
            }
        }
        return roots.stream().map(Draft::toNode).toList();
    }

    /** @return материалы строки плана по порядку; пусто, если строка — не материал */
    static List<String> materials(String line) {
        String text = materialText(line);
        if (text == null || text.startsWith(SELF_CHECK)) {
            return List.of();
        }
        List<String> parts = new ArrayList<>();
        for (String part : text.split(Pattern.quote(RESOURCE_SEPARATOR))) {
            String resource = upToLastLink(part);
            if (!resource.isEmpty()) {
                parts.add(resource);
            }
        }
        return parts;
    }

    /**
     * @return текст до конца последней ссылки Markdown (без пояснения после неё) вместе с закрывающими скобками,
     *         которые ссылка оставила бы непарными («Форматы ([RFC 3339](…))»); без ссылок — весь текст
     */
    private static String upToLastLink(String text) {
        Matcher link = ANY_LINK.matcher(text);
        int end = text.length();
        if (link.find()) {
            do {
                end = link.end();
            } while (link.find());
            while (end < text.length() && text.charAt(end) == ')' && unclosed(text.substring(0, end))) {
                end++;
            }
        }
        return text.substring(0, end).strip();
    }

    /** @return в тексте открывающих круглых скобок больше, чем закрывающих */
    private static boolean unclosed(String text) {
        return text.chars().filter(sign -> sign == '(').count() > text.chars().filter(sign -> sign == ')').count();
    }

    /** @return текст строки-материала без маркера списка или {@code null}, если строка — не материал */
    private static String materialText(String line) {
        if (line.isBlank() || Character.isWhitespace(line.charAt(0)) || NOT_MATERIAL.matcher(line).find()) {
            return null;
        }
        Matcher bullet = BULLET.matcher(line);
        if (bullet.matches()) {
            return bullet.group(1).strip();
        }
        Matcher numbered = NUMBERED.matcher(line);
        String text = numbered.matches() ? numbered.group(1) : line;
        return WEB_LINK.matcher(text).find() ? text.strip() : null;
    }

    /**
     * @return строки после последнего заголовка «… учебный план» до следующего заголовка того же или более крупного
     *         уровня; без такого заголовка — весь файл, уровень 0
     */
    private static PlanRange planRange(List<String> lines) {
        int start = -1;
        int planLevel = 0;
        boolean inCode = false;
        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index);
            int level = inCode ? 0 : PlanText.headingLevel(line);
            if (level > 0 && PlanText.heading(line).toLowerCase(Locale.ROOT).contains(PLAN_HEADING)) {
                start = index + 1;
                planLevel = level;
            }
            if (PlanText.FENCE.matcher(line).find()) {
                inCode = !inCode;
            }
        }
        if (start < 0) {
            return new PlanRange(0, lines.size(), 0);
        }
        int end = lines.size();
        inCode = false;
        for (int index = start; index < lines.size(); index++) {
            int level = inCode ? 0 : PlanText.headingLevel(lines.get(index));
            if (level > 0 && level <= planLevel) {
                end = index;
                break;
            }
            if (PlanText.FENCE.matcher(lines.get(index)).find()) {
                inCode = !inCode;
            }
        }
        return new PlanRange(start, end, planLevel);
    }

    /** Узел файла во время разбора: материалы и вложенные узлы накапливаются строка за строкой. */
    private static final class Draft {

        private final String title;
        private final int level;
        private final List<String> materials = new ArrayList<>();
        private final List<Draft> children = new ArrayList<>();

        private Draft(String title, int level) {
            this.title = title;
            this.level = level;
        }

        private Node toNode() {
            return new Node(title, List.copyOf(materials), children.stream().map(Draft::toNode).toList());
        }
    }
}
