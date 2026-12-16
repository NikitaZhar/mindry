package com.mindry.study;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.mindry.text.Markdown;

/**
 * Сохранённый текст плана темы обучения (Markdown из редактора). Без базы — проверяется тестом.
 * <ul>
 *   <li>{@link #outline} — текст → дерево для страницы темы: каждый заголовок — узел, текст под ним показывается
 *   как есть;</li>
 *   <li>{@link #libraryLine} — строка плана со ссылкой на раздел библиотеки («Добавить в план»);</li>
 *   <li>{@link #pieces} — текст под заголовком → текст и блоки теории (§213);</li>
 *   <li>{@link #withShortLinks}, {@link #withShownLinks} — строки-материалы при сохранении и в предпросмотре (§229);</li>
 *   <li>{@link #withPlanContext} — пометка плана у таких ссылок при показе;</li>
 *   <li>{@link #withTopLevel}, {@link #itemTitles} — уровни и пункты плана при сохранении;</li>
 *   <li>{@link #places}, {@link #withAdded} — места плана и вставка разделов источника («Добавить в план», §225).</li>
 * </ul>
 * <b>Пункт</b> — заголовок без вложенных заголовков, заголовки над ним — <b>группы</b> (технический проект §3б,
 * п. 2.1). Верхний уровень — {@code #} (решение владельца 14.12, §203). Постоянные номера пунктов хранятся отдельно от
 * текста ({@code study_item}, {@link ItemMatch}): в тексте плана меток нет.
 */
public final class PlanText {

    /** Заголовок ATX — тот же, что у текста разделов ({@link Markdown#HEADING}). */
    private static final Pattern HEADING = Markdown.HEADING;
    /** Начало и конец блока кода: строки внутри него — не заголовки. */
    static final Pattern FENCE = Markdown.FENCE;
    /**
     * Ссылка Markdown на страницу раздела приложения: {@code ](/sections/45)}. Номер — не длиннее 18 цифр: длиннее не
     * помещается в {@code long}, и такая строка — просто текст, а не ссылка.
     */
    private static final Pattern SECTION_LINK = Pattern.compile("\\]\\(/sections/(\\d{1,18})\\)");
    /** Ссылка целиком: {@code [название](/sections/45)}; в названии — экранированные {@code \]} ({@link #libraryLine}). */
    private static final Pattern SECTION_LINK_WHOLE = Pattern.compile("\\[((?:\\\\.|[^\\]\\\\])*)\\]\\(/sections/(\\d{1,18})\\)");
    /** Знаки, которые в названии раздела ломают ссылку Markdown {@code [название](адрес)}: экранируются. */
    private static final Pattern LINK_TEXT_SPECIAL = Pattern.compile("([\\\\\\[\\]])");
    /**
     * Строка — только материал из библиотеки ({@link #libraryLine}): пункт списка или продолжение пункта выше; значок и
     * книга после ссылки — у строк до §229. Группы: 1 — отступ и маркер, 2 — название, 3 — номер раздела, 4 — текст после
     * ссылки, 5 — перенос {@code \} в конце.
     */
    private static final Pattern LIBRARY_LINE = Pattern.compile("^(\\s*(?:[-*+]\\s+)?)(?:📖\\s*)?" + SECTION_LINK_WHOLE.pattern()
            + "(?:\\s*[—–-]\\s*(.*?))?\\s*(\\\\?)\\s*$");
    /** Перенос строки {@code \} в конце текста: строка-материал под ним ушла в блок. */
    private static final Pattern TRAILING_BREAK = Pattern.compile("\\\\\\s*$");
    /** Значок материала из библиотеки в тексте плана: ставился до §229, пользователь мог вписать его сам. */
    public static final String LIBRARY_MARK = "📖";

    /** Место «в конец плана» — вместо номера заголовка ({@link Place#number}). */
    public static final int END = 0;

    private PlanText() {
    }

    /**
     * Заголовок плана как место для новых разделов.
     *
     * @param number номер заголовка по порядку текста, с 1
     * @param level  число {@code #}
     * @param title  название без разметки
     * @param item   пункт: вложенных заголовков нет; иначе — группа
     */
    public record Place(int number, int level, String title, boolean item) {
    }

    /** @return заголовки плана по порядку; пусто, если их нет */
    public static List<Place> places(String plan) {
        List<String> lines = lines(plan);
        int[] levels = headingLevels(lines);
        List<Place> places = new ArrayList<>();
        for (int index = 0; index < levels.length; index++) {
            if (levels[index] > 0) {
                places.add(new Place(places.size() + 1, levels[index], Markdown.plainTitle(heading(lines.get(index))),
                        isItem(levels, index)));
            }
        }
        return places;
    }

    /**
     * Вставляет кусок текста под заголовок плана.
     *
     * @param number   номер заголовка ({@link Place#number}); {@link #END} — в конец плана
     * @param block    вставляемый текст
     * @param material {@code true} — в конец текста самого заголовка, перед вложенными заголовками; {@code false} —
     *                 после всего, что под ним
     * @return новый текст плана
     */
    public static String withAdded(String plan, int number, String block, boolean material) {
        List<String> lines = lines(plan);
        int[] levels = headingLevels(lines);
        int end = lines.size();
        if (number != END) {
            int heading = headingLine(levels, number);
            end = heading + 1;
            while (end < levels.length && (levels[end] == 0 || !material && levels[end] > levels[heading])) {
                end++;
            }
        }
        String before = String.join("\n", lines.subList(0, end)).stripTrailing();
        String after = String.join("\n", lines.subList(end, lines.size())).strip();
        return (before.isEmpty() ? "" : before + (material ? "\n" : "\n\n")) + block + (after.isEmpty() ? "" : "\n\n" + after);
    }

    /** @return номер строки заголовка {@code number} */
    private static int headingLine(int[] levels, int number) {
        int found = 0;
        for (int index = 0; index < levels.length; index++) {
            if (levels[index] > 0 && ++found == number) {
                return index;
            }
        }
        throw new IllegalArgumentException("Заголовка " + number + " в плане нет");
    }

    /**
     * Ссылка плана на раздел библиотеки.
     *
     * @param sectionId номер раздела
     * @param title     название, как в тексте плана
     * @param note      текст после ссылки («— читать до стр. 10»; у строк до §229 — книга); может быть пустым
     */
    public record Link(long sectionId, String title, String note) {
    }

    /**
     * Кусок текста под заголовком: или текст, или строка-материал из библиотеки.
     *
     * @param markdown текст; {@code null} — это материал
     * @param link     материал; {@code null} — это текст
     */
    public record Piece(String markdown, Link link) {
    }

    /**
     * Текст под заголовком по порядку: строки-материалы из библиотеки отдельно, остальное — текстом (§213). Ссылка на
     * раздел внутри другой строки («Теория — …») остаётся текстом; строки в блоках кода — тоже.
     *
     * @param markdown текст узла плана ({@link Section#markdown})
     * @return куски по порядку; пусто, если текста нет
     */
    public static List<Piece> pieces(String markdown) {
        List<Piece> pieces = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        boolean inCode = false;
        for (String line : lines(markdown)) {
            Matcher link = inCode ? null : LIBRARY_LINE.matcher(line);
            if (link != null && link.matches()) {
                addText(pieces, TRAILING_BREAK.matcher(text).replaceFirst(""));
                text.setLength(0);
                pieces.add(new Piece(null, link(link)));
            } else {
                text.append(line).append('\n');
            }
            if (FENCE.matcher(line).find()) {
                inCode = !inCode;
            }
        }
        addText(pieces, text.toString());
        return pieces;
    }

    /** @param line совпавшая строка ({@link #LIBRARY_LINE}) */
    private static Link link(Matcher line) {
        return new Link(Long.parseLong(line.group(3)), Markdown.plainTitle(line.group(2)),
                line.group(4) == null ? "" : line.group(4).strip());
    }

    /**
     * Что показать после названия раздела (§229): своё примечание пользователя; без него — книга, если под тем же
     * заголовком есть разделы других книг: иначе их не различить.
     *
     * @param links все материалы под этим заголовком
     * @param books номер раздела → его книга; раздела нет — он удалён
     * @return текст; пусто — показывать нечего
     */
    public static String label(Link link, List<Link> links, Map<Long, String> books) {
        String note = ownNote(link, books);
        if (!note.isEmpty()) {
            return note;
        }
        boolean several = links.stream().map(each -> books.get(each.sectionId())).filter(Objects::nonNull).distinct().count() > 1;
        return several ? books.getOrDefault(link.sectionId(), "") : "";
    }

    /** @return текст после ссылки; название её книги (строки до §229) — не примечание */
    private static String ownNote(Link link, Map<Long, String> books) {
        return link.note().equals(books.get(link.sectionId())) ? "" : link.note();
    }

    /**
     * Строки-материалы коротко — {@code - [Раздел](/sections/45)}: без значка и книги, которые ставились до §229; своё
     * примечание остаётся. Число строк не меняется.
     *
     * @param books номер раздела → его книга
     */
    public static String withShortLinks(String plan, Map<Long, String> books) {
        return withLabels(plan, (link, links) -> ownNote(link, books));
    }

    /** Строки-материалы так, как их показывает страница плана ({@link #label}), — для предпросмотра. */
    public static String withShownLinks(String plan, Map<Long, String> books) {
        return withLabels(plan, (link, links) -> label(link, links, books));
    }

    /** @param label текст после ссылки по ней и всем материалам под тем же заголовком */
    private static String withLabels(String plan, BiFunction<Link, List<Link>, String> label) {
        List<String> lines = new ArrayList<>(lines(plan));
        int[] levels = headingLevels(lines);
        Map<Integer, Matcher> found = new LinkedHashMap<>();      // строки-материалы под текущим заголовком
        boolean inCode = false;
        for (int index = 0; index < lines.size(); index++) {
            if (levels[index] > 0) {
                relabel(lines, found, label);
                found.clear();
            }
            Matcher line = LIBRARY_LINE.matcher(lines.get(index));
            if (!inCode && line.matches()) {
                found.put(index, line);
            }
            if (FENCE.matcher(lines.get(index)).find()) {
                inCode = !inCode;
            }
        }
        relabel(lines, found, label);
        return String.join("\n", lines);
    }

    private static void relabel(List<String> lines, Map<Integer, Matcher> found, BiFunction<Link, List<Link>, String> label) {
        List<Link> links = found.values().stream().map(PlanText::link).toList();
        found.forEach((index, line) -> {
            String text = label.apply(link(line), links);
            lines.set(index, line.group(1) + "[" + line.group(2) + "](/sections/" + line.group(3) + ")"
                    + (text.isEmpty() ? "" : " — " + text) + line.group(5));
        });
    }

    private static void addText(List<Piece> pieces, String text) {
        if (!text.isBlank()) {
            pieces.add(new Piece(text.stripTrailing(), null));
        }
    }

    /**
     * Узел сохранённого плана.
     *
     * @param title    название — заголовок без разметки
     * @param markdown текст под заголовком до следующего заголовка (материалы и всё, что написано в редакторе)
     * @param children вложенные узлы по порядку
     */
    public record Section(String title, String markdown, List<Section> children) {

        /** @return узел — пункт плана: заголовок без вложенных заголовков; иначе — группа */
        public boolean isItem() {
            return children.isEmpty();
        }
    }

    /**
     * Сохранённый план деревом.
     *
     * @param leading  текст до первого заголовка, может быть пустым
     * @param sections узлы верхнего уровня по порядку
     */
    public record Outline(String leading, List<Section> sections) {
    }

    /**
     * Строка плана — материал из библиотеки: {@code - [Название раздела](/sections/45)}. Ссылка ведёт на страницу
     * раздела приложения; книгу страница плана берёт из библиотеки ({@link #label}, §229).
     *
     * @param title     название раздела
     * @param sectionId номер раздела
     * @return строка списка Markdown без перевода строки
     */
    public static String libraryLine(String title, long sectionId) {
        return "- [" + LINK_TEXT_SPECIAL.matcher(title).replaceAll("\\\\$1") + "](/sections/" + sectionId + ")";
    }

    /**
     * Ссылки плана на разделы библиотеки получают пометку плана: {@code /sections/45?plan=7&from=45}. Страница
     * раздела по ней листает только внутри раздела 45 и в конце возвращает в план темы 7. В сохранённом тексте
     * пометки нет — она добавляется только при показе.
     *
     * @param markdown текст узла плана
     * @param topicId  номер темы
     * @return текст с помеченными ссылками
     */
    public static String withPlanContext(String markdown, long topicId) {
        return SECTION_LINK.matcher(markdown).replaceAll("](/sections/$1?plan=" + topicId + "&from=$1)");
    }

    /**
     * @return номера разделов библиотеки, на которые ссылается текст плана ({@code ](/sections/45)})
     */
    public static java.util.Set<Long> sectionIds(String markdown) {
        java.util.Set<Long> ids = new java.util.LinkedHashSet<>();
        SECTION_LINK.matcher(markdown).results().forEach(found -> ids.add(Long.parseLong(found.group(1))));
        return ids;
    }

    /**
     * Ссылка на раздел, которого в библиотеке больше нет (удалён), — без ссылки, названием с пометкой
     * «раздел удалён» (технический проект §0б, п. 17). Только для показа: сохранённый текст плана не меняется.
     *
     * @param existing разделы, которые есть
     */
    public static String withDeletedMarked(String markdown, java.util.Set<Long> existing) {
        return SECTION_LINK_WHOLE.matcher(markdown).replaceAll(found -> existing.contains(Long.parseLong(found.group(2)))
                ? java.util.regex.Matcher.quoteReplacement(found.group())
                : java.util.regex.Matcher.quoteReplacement(found.group(1) + " *(раздел удалён)*"));
    }

    /**
     * Сохранённый текст плана → дерево. Вложенность — по числу {@code #}; строки внутри блоков кода заголовками не
     * считаются.
     *
     * @param plan текст плана, может быть пустым
     * @return дерево плана
     */
    public static Outline outline(String plan) {
        List<SectionDraft> roots = new ArrayList<>();
        Deque<SectionDraft> open = new ArrayDeque<>();
        StringBuilder leading = new StringBuilder();
        StringBuilder body = leading;
        boolean inCode = false;
        for (String line : plan.replace("\r\n", "\n").lines().toList()) {
            int level = inCode ? 0 : headingLevel(line);
            if (level > 0) {
                SectionDraft section = new SectionDraft(Markdown.plainTitle(heading(line)), level);
                while (!open.isEmpty() && open.peek().level >= level) {
                    open.pop();
                }
                (open.isEmpty() ? roots : open.peek().children).add(section);
                open.push(section);
                body = section.markdown;
            } else {
                body.append(line).append('\n');
            }
            if (FENCE.matcher(line).find()) {
                inCode = !inCode;
            }
        }
        return new Outline(leading.toString().strip(), roots.stream().map(SectionDraft::toSection).toList());
    }

    /**
     * Верхний уровень плана — {@code #} (решение владельца 14.12, §203): самый крупный заголовок плана мельче
     * {@code #} — все заголовки поднимаются на столько уровней, чтобы он стал {@code #}; вложенность не меняется.
     * Строки внутри блоков кода не трогаются.
     *
     * @param plan текст плана
     * @return тот же текст, если заголовков нет или самый крупный — {@code #}
     */
    public static String withTopLevel(String plan) {
        List<String> lines = lines(plan);
        int[] levels = headingLevels(lines);
        int top = java.util.Arrays.stream(levels).filter(level -> level > 0).min().orElse(1);
        if (top == 1) {
            return plan;
        }
        List<String> shifted = new ArrayList<>(lines.size());
        for (int index = 0; index < lines.size(); index++) {
            shifted.add(levels[index] == 0 ? lines.get(index) : lines.get(index).substring(top - 1));
        }
        return String.join("\n", shifted);
    }

    /**
     * @param plan текст плана
     * @return названия пунктов — заголовков без вложенных заголовков — по порядку, без разметки (как {@link #outline})
     */
    public static List<String> itemTitles(String plan) {
        List<String> lines = lines(plan);
        int[] levels = headingLevels(lines);
        List<String> titles = new ArrayList<>();
        for (int index = 0; index < lines.size(); index++) {
            if (levels[index] > 0 && isItem(levels, index)) {
                titles.add(Markdown.plainTitle(heading(lines.get(index))));
            }
        }
        return titles;
    }

    /** @return уровень заголовка каждой строки; 0 — не заголовок или строка внутри блока кода */
    private static int[] headingLevels(List<String> lines) {
        int[] levels = new int[lines.size()];
        boolean inCode = false;
        for (int index = 0; index < lines.size(); index++) {
            levels[index] = inCode ? 0 : headingLevel(lines.get(index));
            if (FENCE.matcher(lines.get(index)).find()) {
                inCode = !inCode;
            }
        }
        return levels;
    }

    /** @return заголовок строки {@code index} — пункт: следующий заголовок не глубже его (или его нет) */
    private static boolean isItem(int[] levels, int index) {
        for (int next = index + 1; next < levels.length; next++) {
            if (levels[next] > 0) {
                return levels[next] <= levels[index];
            }
        }
        return true;
    }

    /** @return строки текста; переводы строк Windows — как {@code \n} */
    static List<String> lines(String text) {
        return text.replace("\r\n", "\n").lines().toList();
    }

    /** @return число {@code #} заголовка или 0, если строка — не заголовок */
    static int headingLevel(String line) {
        Matcher heading = HEADING.matcher(line);
        return heading.matches() ? heading.group(1).length() : 0;
    }

    /** @return текст заголовка без {@code #}; не заголовок — строка как есть */
    static String heading(String line) {
        Matcher heading = HEADING.matcher(line);
        return heading.matches() ? heading.group(2) : line;
    }

    /** Узел сохранённого плана во время разбора: текст под заголовком накапливается строка за строкой. */
    private static final class SectionDraft {

        private final String title;
        private final int level;
        private final StringBuilder markdown = new StringBuilder();
        private final List<SectionDraft> children = new ArrayList<>();

        private SectionDraft(String title, int level) {
            this.title = title;
            this.level = level;
        }

        private Section toSection() {
            return new Section(title, markdown.toString().strip(), children.stream().map(SectionDraft::toSection).toList());
        }
    }
}
