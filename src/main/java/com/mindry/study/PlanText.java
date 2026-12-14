package com.mindry.study;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.mindry.text.Markdown;

/**
 * Сохранённый текст плана темы обучения (Markdown из редактора). Без базы — проверяется тестом.
 * <ul>
 *   <li>{@link #outline} — текст → дерево для страницы темы: каждый заголовок — узел, текст под ним показывается
 *   как есть;</li>
 *   <li>{@link #libraryLine} — строка плана со ссылкой на раздел библиотеки (окно «Вставить из библиотеки»);</li>
 *   <li>{@link #withPlanContext} — пометка плана у таких ссылок при показе;</li>
 *   <li>{@link #withTopLevel}, {@link #itemTitles} — уровни и пункты плана при сохранении.</li>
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
    /** Значок материала из библиотеки в строке плана ({@link #libraryLine}). */
    public static final String LIBRARY_MARK = "📖";

    private PlanText() {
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
     * Строка плана — материал из библиотеки: {@code - 📖 [Название раздела](/sections/45) — Название источника}.
     * Ссылка ведёт на страницу раздела приложения; название источника — потому что разделы разных книг называются
     * одинаково («Introduction»).
     *
     * @param title     название раздела
     * @param sectionId номер раздела
     * @param source    название источника
     * @return строка списка Markdown без перевода строки
     */
    public static String libraryLine(String title, long sectionId, String source) {
        return "- " + LIBRARY_MARK + " [" + LINK_TEXT_SPECIAL.matcher(title).replaceAll("\\\\$1") + "](/sections/" + sectionId + ") — " + source;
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
