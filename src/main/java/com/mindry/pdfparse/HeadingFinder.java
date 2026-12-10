package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.IntPredicate;

/**
 * Заголовки страницы (§141) — второй обязательный объект нового разбора.
 * <ul>
 *   <li><b>По закладке.</b> Строка или несколько строк подряд (до {@link #MAX_TITLE_LINES}), чьи слова покрывают не меньше
 *   {@link #TITLE_COVER} слов названия закладки этой страницы и не длиннее его больше чем на {@link #EXTRA_WORDS}
 *   слова, — заголовок уровня закладки (глава — 1, раздел — 2; {@link Bookmarks}). Каждая строка блока — тоже не меньше
 *   чем на {@link #TITLE_COVER} из слов названия (строка без слов — «}» конца листинга — не часть названия, §142), а
 *   первая не кончается точкой: конец абзаца над заголовком
 *   («p. 198). 3.7 Constructors», «thread. 3.4 Using Thread Builders…») — не его часть.</li>
 *   <li><b>По виду строки</b> (заголовка без закладки; решение владельца 07.12.2026). Строка набрана одним размером
 *   ({@link TextLine#isOneSize}), не меньше основного, ни одной буквой основного стиля ({@link TextLine#hasStyle}); крупнее
 *   основного — может и разными начертаниями (код в заголовке бывает жирным курсивом — Boyarsky «The <i>for</i> Loop»,
 *   §148), основного размера — одним стилем ({@link TextLine#isWholeStyle}: подпись листинга Mughal «<b>Example 1.1</b>
 *   <i>Basic Elements…</i>» — выделение, не заголовок) или разными начертаниями одного семейства, отличного от семейства
 *   основного текста ({@link TextLine#family}; §153: Boyarsky «Avoiding a <i>NullPointerException</i>» —
 *   {@code LiberationSans-Bold} и {@code -BoldItalic} при основном {@code LiberationSerif}; подпись Mughal — семейство
 *   основного текста {@code PT-Serif}), начинается от левого края колонки (с
 *   допуском {@link #CODE_MARGIN_SPACES} пробела — поле фона кода: «`final` Parameters»), отделена промежутком больше
 *   границы абзаца сверху и снизу и не кончается точкой (абзац курсивом — не заголовок); строки того же стиля подряд
 *   на шаге строк — один заголовок. Уровень — по стилю
 *   ({@link BookProfile.HeadingStyles#levelOf}). Из имени шрифта — только семейство (П-3): стиль — сам шрифт и размер.</li>
 * </ul>
 * Mughal (стр. 237–950): по виду строки — 360 заголовков без закладок, лишних ≈5; подразделы h4 и h5 набраны одинаково —
 * один уровень, различие правится в дереве заголовков.
 */
final class HeadingFinder {

    private static final int MAX_TITLE_LINES = 3;
    private static final double TITLE_COVER = 0.8;
    private static final int EXTRA_WORDS = 2;
    /** Строка начинается от левого края колонки, если её начало не дальше стольких пробелов книги. */
    private static final float CODE_MARGIN_SPACES = 1.5f;
    /**
     * Слова строки при сверке с закладкой разделяет и просвет шире половины размера шрифта (§174): номер и название
     * раздела бывают разделены просветом без символа пробела (Lauret: «1.3» и «When» — 18,8 pt при размере 12,5); без
     * этого «3when» не совпадает со словами закладки «3», «when». Пробел книги профиль ещё не знает (сверка нужна и ему,
     * {@link ProfileBuilder}), поэтому — доля размера: {@link TextLine#text} ставит пробел в просвет шире 1,5 пробела.
     */
    private static final float TITLE_GAP_SIZES = 0.5f / 1.5f;
    /** Заголовок не кончается точкой (вопрос — бывает: «Is a Thread Virtual?»). */
    private static final char SENTENCE_END = '.';

    private HeadingFinder() {
    }

    /**
     * Заголовок: строки страницы с {@code first} по {@code last} включительно.
     *
     * @param first первая строка
     * @param last  последняя строка
     * @param level уровень: 1 — {@code #}
     */
    record Heading(int first, int last, int level) {
    }

    /**
     * @param page    страница (строки — без колонтитулов и мусора)
     * @param profile профиль книги
     * @return заголовки страницы сверху вниз
     */
    static List<Heading> find(PageText page, BookProfile profile) {
        List<TextLine> lines = page.lines();
        List<Heading> found = new ArrayList<>(bookmarked(lines, page.bookmarks()));
        boolean[] taken = new boolean[lines.size()];
        found.forEach(heading -> Arrays.fill(taken, heading.first(), heading.last() + 1, true));
        BookProfile.Text text = profile.text();
        IntPredicate candidate = index -> !taken[index] && isCandidate(lines.get(index), text, profile.column(page.number()));
        int index = 0;
        while (index < lines.size()) {
            if (!candidate.test(index)) {
                index++;
                continue;
            }
            String style = lines.get(index).style();
            int last = index;
            while (last + 1 < lines.size() && candidate.test(last + 1) && lines.get(last + 1).style().equals(style)
                    && gap(lines, last + 1) <= text.paragraphBreak()) {
                last++;
            }
            boolean apartAbove = index == 0 || gap(lines, index) > text.paragraphBreak();
            boolean apartBelow = last == lines.size() - 1 || gap(lines, last + 1) > text.paragraphBreak();
            String ending = lines.get(last).text(text.wordSpace()).strip();
            if (apartAbove && apartBelow && ending.charAt(ending.length() - 1) != SENTENCE_END) {
                found.add(new Heading(index, last, profile.headings().levelOf(style)));
            }
            index = last + 1;
        }
        found.sort(Comparator.comparingInt(Heading::first));
        return found;
    }

    /**
     * @param lines     строки страницы
     * @param bookmarks закладки страницы
     * @return строки, совпавшие с закладками, — заголовки их глубины; строка — не больше чем одной закладке
     */
    static List<Heading> bookmarked(List<TextLine> lines, List<Bookmark> bookmarks) {
        List<Heading> found = new ArrayList<>();
        boolean[] taken = new boolean[lines.size()];
        for (Bookmark bookmark : bookmarks) {
            List<String> title = words(bookmark.title());
            Heading match = match(lines, title, taken, bookmark.depth());
            if (match != null) {
                Arrays.fill(taken, match.first(), match.last() + 1, true);
                found.add(match);
            }
        }
        return found;
    }

    /**
     * @return первые строки подряд (не занятые), чьи слова покрывают название; блок продлевается, пока покрытие растёт
     *         (название в две строки); нет — {@code null}
     */
    private static Heading match(List<TextLine> lines, List<String> title, boolean[] taken, int depth) {
        if (title.isEmpty()) {
            return null;
        }
        for (int first = 0; first < lines.size(); first++) {
            if (lines.get(first).text(Float.POSITIVE_INFINITY).strip().endsWith(String.valueOf(SENTENCE_END))) {
                continue;
            }
            List<String> block = new ArrayList<>();
            Heading best = null;
            long bestCovered = 0;
            for (int last = first; last < Math.min(lines.size(), first + MAX_TITLE_LINES) && !taken[last]; last++) {
                TextLine candidate = lines.get(last);
                List<String> line = words(candidate.text(TITLE_GAP_SIZES * candidate.glyphs().getFirst().size()));
                block.addAll(line);
                if (line.isEmpty() || block.size() > title.size() + EXTRA_WORDS
                        || line.stream().filter(title::contains).count() < TITLE_COVER * line.size()) {
                    break;
                }
                long covered = title.stream().filter(block::contains).count();
                if (covered > bestCovered) {
                    bestCovered = covered;
                    best = covered >= TITLE_COVER * title.size() ? new Heading(first, last, depth) : best;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    private static boolean isCandidate(TextLine line, BookProfile.Text text, BookProfile.Column column) {
        return !line.isCode() && line.isOneSize() && !line.hasStyle(text.bodyStyle())
                && (line.textSize() > text.bodySize() || line.isWholeStyle() || isOtherFamily(line, text))
                && line.textSize() >= text.bodySize()
                && Math.abs(line.left() - column.left()) <= CODE_MARGIN_SPACES * text.wordSpace();
    }

    /** @return строка набрана одним семейством шрифта, и это не семейство основного текста */
    private static boolean isOtherFamily(TextLine line, BookProfile.Text text) {
        String bodyFont = text.bodyStyle().substring(0, text.bodyStyle().lastIndexOf('|'));
        return line.family().filter(family -> !family.equals(Fonts.family(bodyFont))).isPresent();
    }

    /** @return промежуток между линиями строки {@code index} и строки над ней */
    private static float gap(List<TextLine> lines, int index) {
        return lines.get(index).bottom() - lines.get(index - 1).bottom();
    }

    /** @return слова строчными: буквы и цифры, без знаков */
    static List<String> words(String text) {
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")).filter(word -> !word.isEmpty()).toList();
    }
}
