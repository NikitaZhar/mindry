package com.mindry.pdf;

import com.mindry.pdfparse.Glyph;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Пометки «проверить» в собранном тексте фрагмента PDF (§90, §92): где разбор, вероятно, ошибся. Ошибки разбора неизбежны и
 * правятся в редакторе руками; опасны те, которых не видно (решение владельца 03.12): строка, пропавшая молча, или кусок
 * абзаца, ушедший в картинку. Пометка — комментарий Markdown отдельной строкой после ближайшего абзаца (не внутри блока
 * кода): {@code <!-- проверить: стр. 161 — строки нет в тексте: «4. What is the output…» -->}. При чтении она не видна
 * (комментарии HTML убирает очистка {@code SafeHtml}); в редакторе — список «Проверить» со страницей для колонки
 * «Оригинал».
 * <p>Сигналы — общие, не под книгу (замер §89):
 * <ul>
 *   <li><b>строки нет в тексте</b> — строка страницы (по буквам, из которых собран текст; без поднятых номеров сносок,
 *   первого слова-продолжения переноса и последнего слова) не найдена в тексте по порядку: строка, которая встречается в
 *   тексте один раз, — опора; повторяющаяся («What is the output of the following code snippet?») ищется только
 *   недалеко после опоры, целыми словами («4 what» не находится в «14 what»). Колонтитул (строка в крайней
 *   {@link #EDGE_SHARE} страницы, повторённая на двух страницах или не основным шрифтом), номер страницы и строки-мусор
 *   по шаблонам не проверяются;</li>
 *   <li><b>рисунок режет строку</b>, <b>текст вставлен картинкой</b> — замечает {@code PdfReader} ({@link Doubt});
 *   у второй исправления в пометке нет (§165);</li>
 *   <li><b>сноска без текста</b> — ссылка {@code [^N]} без текста сноски: чаще всего верхний индекс («2[^31]»);</li>
 *   <li><b>код прерван строкой</b> — между двумя блоками кода одна строка целиком кодом (вариант ответа кодом стал
 *   пунктом списка).</li>
 * </ul>
 * Одинаковые пометки одной страницы в одном месте — одной пометкой с числом строк. После заголовка пометки — исправление
 * ({@link #fixText}): текст книги, готовый встать вместо пометки (кнопка «Исправить» в редакторе); заголовок и исправление
 * — внутри одного комментария, при чтении не видны.
 */
public final class PdfDoubts {

    /** Начало пометки в тексте; редактор ищет пометки по нему. */
    public static final String MARK = "<!-- проверить: ";
    static final String MISSING = "строки нет в тексте";
    static final String NO_FOOTNOTE = "сноска без текста";
    static final String CODE_BROKEN = "код прерван строкой";

    /** Строка короче (слов) — не проверяется: номер, одно слово, обрывок формулы. */
    private static final int MIN_WORDS = 3;
    /** Ключ строки короче (слов) — строка не проверяется. */
    private static final int MIN_KEY_WORDS = 2;
    /** Строка короче (букв и цифр) — не проверяется. */
    private static final int MIN_LETTERS = 12;
    /** Повторяющаяся строка ищется не дальше стольких знаков нормализованного текста после опоры… */
    private static final int AHEAD = 2500;
    /** …и не раньше стольких до неё (порядок строк в колонке и в тексте бывает разный). */
    private static final int BEHIND = 200;
    /** Колонтитул — в такой доле высоты страницы сверху или снизу. */
    private static final float EDGE_SHARE = 0.1f;
    /** Колонтитул повторяется хотя бы на стольких страницах (цифры не сравниваются). */
    private static final int RUNNING_PAGES = 2;
    /** Цитата строки в пометке — не длиннее (знаков). */
    private static final int QUOTE = 80;
    /** Символ пробела в коде — пробел, если просвет между буквами вокруг него не уже этого (пункты), как в {@code PdfMarkdown}. */
    private static final float MIN_SPACE_WIDTH = 1;
    /** Цифра мельче этой доли основного размера — номер сноски. */
    private static final float SMALL_SHARE = 0.8f;
    /** Просвет между буквами шире этой доли размера — пробел. */
    private static final float SPACE_GAP = 0.2f;

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final Pattern LETTER_DIGIT = Pattern.compile("(?<=\\p{L})(?=\\p{N})|(?<=\\p{N})(?=\\p{L})");
    /** Метка сноски {@code [^1-2]} и {@code [^1-2]:} — номер сноски в тексте книги стоит поднятым и не сравнивается. */
    private static final Pattern FOOTNOTE_LABEL = Pattern.compile("\\[\\^[^\\]]*\\]:?");
    /** Адрес картинки {@code (figure:3)}; описание картинки (таблица) — сравнивается. */
    private static final Pattern IMAGE_ADDRESS = Pattern.compile("!\\[|\\]\\([^)\\s]*\\)");
    /** Свои пометки и метка источника не сравниваются; комментарий внутри кода книги («<!-- lookup … -->») — текст. */
    private static final Pattern COMMENT = Pattern.compile("<!-- (?:проверить|source):.*?-->", Pattern.DOTALL);
    private static final Pattern FOOTNOTE_REFERENCE = Pattern.compile("\\[\\^([^\\]]+)\\](?!:)");
    private static final Pattern FOOTNOTE_TEXT = Pattern.compile("(?m)^\\[\\^([^\\]]+)\\]:");
    private static final Pattern BROKEN_CODE = Pattern.compile("```\\n\\n((?:- |\\d+\\. )?`[^`\\n]+`)\\n\\n```");
    private static final Pattern LEADING_NUMBER = Pattern.compile("^ \\d+ ");
    private static final Pattern PAGE_NUMBER = Pattern.compile("^(\\d{1,4}|[ivxlcdm]{1,8})$", Pattern.CASE_INSENSITIVE);

    private PdfDoubts() {
    }

    /**
     * @param markdown  собранный текст ({@link PdfMarkdown#build})
     * @param pages     прочитанные страницы, из которых он собран
     * @param firstPage номер первой страницы фрагмента в файле — в пометке номер страницы файла (колонка «Оригинал»)
     * @param junk      шаблоны строк-мусора (водяные знаки) — такие строки не проверяются
     * @return текст с пометками; без сомнений — тот же текст
     */
    public static String mark(String markdown, List<PdfPage> pages, int firstPage, List<Pattern> junk) {
        Text text = Text.of(markdown);
        PdfMarkdown.Body body = PdfMarkdown.Body.of(pages);
        Map<String, Integer> running = running(pages);
        List<Place> places = new ArrayList<>();
        TreeMap<Integer, Integer> pageAt = new TreeMap<>();
        Search search = new Search(text);
        for (int index = 0; index < pages.size(); index++) {
            PdfPage page = pages.get(index);
            int number = firstPage + index;
            List<Object> items = new ArrayList<>(PdfMarkdown.lines(page.glyphs(), body.size()));
            items.addAll(page.marks().doubts());
            items.sort(Comparator.comparingDouble(item -> item instanceof Doubt doubt ? doubt.area().top() : PdfMarkdown.top((PdfMarkdown.Line) item)));
            for (Object item : items) {
                if (item instanceof Doubt doubt) {
                    // Текст картинкой — без исправления (§165): «Исправить» оставляет картинку и снимает пометку.
                    places.add(new Place(text.after(search.end), number, doubt.reason(), doubt.text(),
                            Doubt.PICTURED.equals(doubt.reason()) ? Fix.NONE : Fix.PROSE));
                    continue;
                }
                PdfMarkdown.Line line = (PdfMarkdown.Line) item;
                List<String> words = words(line, body);
                String quote = PdfMarkdown.spaced(line);
                if (skipped(line, words, page.height(), body, running) || junk.stream().anyMatch(pattern -> pattern.matcher(quote).find())) {
                    continue;
                }
                String key = core(words, quote);
                if (key == null) {
                    continue;
                }
                if (search.find(key) >= 0 || withoutNumber(search, key)) {
                    pageAt.put(text.rawEnd(search.end), number);
                } else {
                    boolean code = line.glyphs().stream().filter(glyph -> PdfMarkdown.isMono(glyph.font())).count() * 2
                            >= PdfMarkdown.visible(line).size();
                    places.add(new Place(text.after(search.end), number, MISSING, quote, code ? Fix.CODE : Fix.PROSE));
                }
            }
        }
        footnotes(markdown, places, pageAt);
        Matcher broken = BROKEN_CODE.matcher(markdown);
        while (broken.find()) {
            places.add(new Place(Text.paragraphEnd(markdown, broken.start(1)), pageOf(pageAt, broken.start(1)), CODE_BROKEN,
                    broken.group(1), Fix.NONE));
        }
        return insert(markdown, places);
    }

    /** Ссылки на сноски без текста сноски — пометка после абзаца со ссылкой. */
    private static void footnotes(String markdown, List<Place> places, TreeMap<Integer, Integer> pageAt) {
        Set<String> defined = new HashSet<>();
        FOOTNOTE_TEXT.matcher(markdown).results().forEach(found -> defined.add(found.group(1)));
        Matcher reference = FOOTNOTE_REFERENCE.matcher(markdown);
        while (reference.find()) {
            if (!defined.contains(reference.group(1))) {
                String around = markdown.substring(Math.max(0, reference.start() - QUOTE / 2), reference.end());
                places.add(new Place(Text.paragraphEnd(markdown, reference.end()), pageOf(pageAt, reference.start()), NO_FOOTNOTE,
                        around.substring(Math.max(0, around.lastIndexOf('\n') + 1)), Fix.NONE));
            }
        }
    }

    private static int pageOf(TreeMap<Integer, Integer> pageAt, int raw) {
        Map.Entry<Integer, Integer> entry = pageAt.floorEntry(raw);
        return entry == null ? 0 : entry.getValue();
    }

    /** Пометки в текст: одна на место, страницу и причину (с числом строк); вставляются с конца, чтобы места не сдвигались. */
    private static String insert(String markdown, List<Place> places) {
        Map<String, List<Place>> grouped = new LinkedHashMap<>();
        places.forEach(place -> grouped.computeIfAbsent(place.at() + "|" + place.page() + "|" + place.reason(), key -> new ArrayList<>()).add(place));
        TreeMap<Integer, List<String>> marks = new TreeMap<>();
        grouped.values().forEach(group -> {
            Place first = group.getFirst();
            String count = group.size() > 1 ? " (строк: " + group.size() + ")" : "";
            String page = first.page() > 0 ? "стр. " + first.page() + " — " : "";
            String line = first.text().lines().findFirst().orElse("").strip();
            String quote = line.length() > QUOTE ? line.substring(0, QUOTE) + "…" : line;
            String header = MARK + page + first.reason() + count + ": «" + quote.replace("--", "–").replace("»", "\"") + "»";
            String fix = fixText(group);
            marks.computeIfAbsent(first.at(), key -> new ArrayList<>())
                    .add(fix.isEmpty() ? header + " -->" : header + "\n" + fix.replace("-->", "-- >") + "\n-->");
        });
        StringBuilder result = new StringBuilder(markdown);
        for (Map.Entry<Integer, List<String>> entry : marks.descendingMap().entrySet()) {
            String block = String.join("\n", entry.getValue());
            int at = entry.getKey();
            String before = at == 0 || result.charAt(at - 1) == '\n' ? "" : "\n";
            result.insert(at, before + "\n" + block + "\n" + (at < result.length() && result.charAt(at) != '\n' ? "\n" : ""));
        }
        return result.toString();
    }

    /**
     * Исправление в пометке (§92) — то, что кнопка «Исправить» в редакторе ставит вместо пометки: строки книги абзацем
     * (перенос «-» в конце строки перед строчной буквой склеивается) или блоком кода, если строки — код. Сноска без
     * текста и прерванный код исправляются по соседнему тексту — без исправления в пометке.
     */
    private static String fixText(List<Place> group) {
        if (group.getFirst().fix() == Fix.NONE) {
            return "";
        }
        List<String> lines = group.stream().flatMap(place -> place.text().lines()).map(String::strip).filter(line -> !line.isEmpty()).toList();
        if (group.stream().allMatch(place -> place.fix() == Fix.CODE)) {
            return "```\n" + String.join("\n", lines) + "\n```";
        }
        StringBuilder paragraph = new StringBuilder();
        for (String line : lines) {
            boolean hyphen = paragraph.length() > 1 && paragraph.charAt(paragraph.length() - 1) == '-'
                    && Character.isLowerCase(line.charAt(0));
            if (hyphen) {
                paragraph.setLength(paragraph.length() - 1);
            } else if (!paragraph.isEmpty()) {
                paragraph.append(' ');
            }
            paragraph.append(line);
        }
        return paragraph.toString();
    }

    /** @return строка не проверяется: короткая, номер страницы или колонтитул */
    private static boolean skipped(PdfMarkdown.Line line, List<String> words, float height, PdfMarkdown.Body body, Map<String, Integer> running) {
        if (words.size() < MIN_WORDS || String.join("", words).length() < MIN_LETTERS || PAGE_NUMBER.matcher(PdfMarkdown.plain(line)).matches()) {
            return true;
        }
        boolean edge = PdfMarkdown.top(line) < EDGE_SHARE * height || line.bottom() > (1 - EDGE_SHARE) * height;
        return edge && (running.getOrDefault(runningKey(words), 0) >= RUNNING_PAGES || !body.isBodyLine(line));
    }

    /** Строки у края страниц: ключ без цифр → на скольких страницах. */
    private static Map<String, Integer> running(List<PdfPage> pages) {
        Map<String, Integer> counts = new HashMap<>();
        PdfMarkdown.Body body = PdfMarkdown.Body.of(pages);
        for (PdfPage page : pages) {
            Set<String> keys = new HashSet<>();
            for (PdfMarkdown.Line line : PdfMarkdown.lines(page.glyphs(), body.size())) {
                if (PdfMarkdown.top(line) < EDGE_SHARE * page.height() || line.bottom() > (1 - EDGE_SHARE) * page.height()) {
                    keys.add(runningKey(words(line, body)));
                }
            }
            keys.forEach(key -> counts.merge(key, 1, Integer::sum));
        }
        return counts;
    }

    private static String runningKey(List<String> words) {
        return String.join(" ", words).replaceAll("\\d+", "#");
    }

    /**
     * Слова строки — нормализованные ({@link #words(String)}), без номеров сносок (мелкие цифры: поднятые в тексте и в
     * начале текста сноски — в собранном тексте они меткой {@code [^N]}). Между моноширинными буквами пробел — по тому
     * же правилу, что в собранном коде ({@code PdfMarkdown}, §77, §117): просвет шире {@link #SPACE_GAP} размера буквы
     * (Lauret: пробелы кода — просвет без символа пробела) или символ пробела с просветом не уже
     * {@link #MIN_SPACE_WIDTH} (символ пробела без просвета — не пробел: «-t rue» в PDF, «-true» в тексте).
     */
    private static List<String> words(PdfMarkdown.Line line, PdfMarkdown.Body body) {
        StringBuilder text = new StringBuilder();
        Glyph previous = null;
        boolean started = false;
        boolean blank = false;
        for (Glyph glyph : line.glyphs()) {
            boolean small = glyph.size() < SMALL_SHARE * body.size() && Character.isDigit(glyph.text().charAt(0));
            if (glyph.text().isBlank()) {
                blank = true;
                continue;
            }
            if (body.isRaised(glyph, line.bottom()) || small && !started) {
                text.append(' ');
                continue;
            }
            started = true;
            if (previous != null) {
                float gap = glyph.area().x0() - previous.area().x1();
                boolean code = PdfMarkdown.isMono(previous.font()) && PdfMarkdown.isMono(glyph.font());
                if (code ? gap > SPACE_GAP * glyph.size() || blank && gap >= MIN_SPACE_WIDTH : blank || gap > SPACE_GAP * glyph.size()) {
                    text.append(' ');
                }
            }
            blank = false;
            text.append(glyph.text());
            previous = glyph;
        }
        return words(text.toString());
    }

    /** Слова: буквы и цифры строчными (NFKC: лигатуры — буквами), цифры отдельно от букв («reactor1» → «reactor 1»). */
    static List<String> words(String text) {
        List<String> words = new ArrayList<>();
        String normal = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        Matcher word = WORD.matcher(LETTER_DIGIT.matcher(normal).replaceAll(" "));
        while (word.find()) {
            words.add(word.group());
        }
        return words;
    }

    /**
     * Ключ строки для поиска: без последнего слова (перенос в конце строки) и без первого, если строка начинается
     * строчной буквой (продолжение перенесённого слова); номер вопроса «4.» остаётся.
     *
     * @return ключ; {@code null} — осталось меньше {@link #MIN_KEY_WORDS} слов, строка не проверяется
     */
    private static String core(List<String> words, String text) {
        boolean continuation = !text.isBlank() && Character.isLowerCase(text.strip().charAt(0));
        List<String> kept = words.subList(continuation ? 1 : 0, words.size() > MIN_WORDS ? words.size() - 1 : words.size());
        return kept.size() < MIN_KEY_WORDS ? null : " " + String.join(" ", kept) + " ";
    }

    /**
     * Строка, начатая номером (номер текста сноски «4 https://…» обычного размера — в тексте меткой {@code [^4-1]}),
     * найдена без номера — если остаток в тексте единственный; иначе номер различает строки («4. What is the output…»).
     */
    private static boolean withoutNumber(Search search, String key) {
        Matcher number = LEADING_NUMBER.matcher(key);
        if (!number.find()) {
            return false;
        }
        String rest = key.substring(number.end() - 1);
        return rest.split(" ").length > MIN_KEY_WORDS && search.unique(rest);
    }

    /**
     * Место пометки.
     *
     * @param at     позиция в тексте
     * @param page   страница файла; 0 — неизвестна
     * @param reason причина
     * @param text   строка книги (у сомнения {@code PdfReader} — строки через «\n»)
     * @param fix    как текст книги встаёт в исправление ({@link #fixText})
     */
    private record Place(int at, int page, String reason, String text, Fix fix) {
    }

    /** Исправление в пометке: строки книги абзацем, блоком кода или без исправления (его считает редактор). */
    private enum Fix { PROSE, CODE, NONE }

    /** Поиск строк по порядку: опора — строка, единственная в тексте; повторяющаяся — недалеко после опоры. */
    private static final class Search {
        private final Text text;
        private int end;

        Search(Text text) {
            this.text = text;
        }

        /** @return ключ в тексте ровно один раз (место опоры сдвигается к нему) */
        boolean unique(String key) {
            List<Integer> found = text.occurrences(key);
            if (found.size() != 1) {
                return false;
            }
            end = found.getFirst() + key.length() - 1;
            return true;
        }

        /** @return позиция ключа в нормализованном тексте; -1 — не найден */
        int find(String key) {
            List<Integer> found = text.occurrences(key);
            if (found.isEmpty()) {
                return -1;
            }
            int at = found.size() == 1 ? found.getFirst()
                    : found.stream().filter(position -> position >= end - BEHIND).findFirst().orElse(-1);
            if (at < 0 || found.size() > 1 && at > end + AHEAD) {
                return -1;
            }
            end = at + key.length() - 1;
            return at;
        }
    }

    /**
     * Нормализованный текст ({@link #words(String)}) через пробел, с началом каждого слова в исходном тексте.
     *
     * @param normal  « слово слово … »
     * @param offsets позиция в {@code normal} начала слова → позиция конца слова в исходном тексте
     * @param raw     исходный текст
     * @param pairs   пара соседних слов «слово слово» → позиции в {@code normal} пробела перед первым словом
     */
    private record Text(String normal, TreeMap<Integer, Integer> offsets, String raw, Map<String, List<Integer>> pairs) {

        /**
         * @param key « слово слово … » (не меньше двух слов)
         * @return позиции ключа в {@code normal} по возрастанию — среди мест его первых двух слов (указатель
         *         {@code pairs}: поиск без прохода по всему тексту на каждую строку страницы)
         */
        List<Integer> occurrences(String key) {
            String[] words = key.strip().split(" ");
            List<Integer> starts = pairs.getOrDefault(words[0] + " " + words[1], List.of());
            List<Integer> found = new ArrayList<>();
            for (int start : starts) {
                if (normal.startsWith(key, start)) {
                    found.add(start);
                }
            }
            return found;
        }

        static Text of(String markdown) {
            StringBuilder blank = new StringBuilder(markdown);
            for (Pattern hidden : List.of(COMMENT, FOOTNOTE_LABEL, IMAGE_ADDRESS)) {
                Matcher found = hidden.matcher(blank);
                List<int[]> spans = new ArrayList<>();
                while (found.find()) {
                    spans.add(new int[] {found.start(), found.end()});
                }
                spans.forEach(span -> {
                    for (int at = span[0]; at < span[1]; at++) {
                        blank.setCharAt(at, ' ');
                    }
                });
            }
            StringBuilder normal = new StringBuilder(" ");
            TreeMap<Integer, Integer> offsets = new TreeMap<>();
            Map<String, List<Integer>> pairs = new HashMap<>();
            String previous = null;
            int previousStart = 0;
            Matcher word = WORD.matcher(blank);
            while (word.find()) {
                for (String part : words(word.group())) {
                    int start = normal.length();
                    offsets.put(start, word.end());
                    if (previous != null) {
                        pairs.computeIfAbsent(previous + " " + part, key -> new ArrayList<>()).add(previousStart - 1);
                    }
                    previous = part;
                    previousStart = start;
                    normal.append(part).append(' ');
                }
            }
            return new Text(normal.toString(), offsets, markdown, pairs);
        }

        /** @return конец исходного текста для позиции нормализованного */
        int rawEnd(int normal) {
            Map.Entry<Integer, Integer> entry = offsets.floorEntry(normal);
            return entry == null ? 0 : entry.getValue();
        }

        /** @return место пометки после позиции нормализованного текста — конец абзаца ({@link #paragraphEnd}) */
        int after(int normal) {
            return paragraphEnd(raw, rawEnd(normal));
        }

        /**
         * @return конец абзаца, где стоит позиция: перед пустой строкой после неё; внутри блока кода — после блока;
         *         в конце текста — длина текста
         */
        static int paragraphEnd(String markdown, int from) {
            int at = markdown.indexOf("\n\n", from);
            int fences = 0;
            Matcher fence = Pattern.compile("(?m)^```").matcher(markdown);
            int limit = at < 0 ? markdown.length() : at;
            while (fence.find() && fence.start() < limit) {
                fences++;
            }
            if (fences % 2 == 1) {
                Matcher closing = Pattern.compile("(?m)^```\\s*$").matcher(markdown);
                at = closing.find(limit) ? markdown.indexOf('\n', closing.start()) : -1;
            }
            return at < 0 ? markdown.length() : at;
        }
    }
}
