package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Текст страниц по профилю книги ({@link BookProfile}) — обязательные объекты нового разбора (правила разбора PDF §0):
 * заголовки ({@link HeadingFinder}, §141) — строкой Markdown {@code #} нужного уровня, и абзацы. Строки основного
 * текста ({@link TextLine#isBody}) складываются в абзацы; новый абзац начинается:
 * <ul>
 *   <li>на той же странице — если промежуток между линиями строк больше границы абзаца профиля;</li>
 *   <li>на следующей странице (промежутка не видно) — если первое слово новой страницы поместилось бы в конце последней
 *   строки предыдущей (до правого края колонки, через пробел): строку оборвали не по ширине — абзац кончился; или если
 *   последняя строка кончается знаком конца предложения {@link #SENTENCE_END}. Проверено на 6986 парах строк Mughal
 *   внутри страниц, где ответ известен по промежутку (§140): склеек 0, разрывов 5 % продолжений.</li>
 * </ul>
 * Строка кода на шаге строк под строкой абзаца (не дальше {@link #LINE_PITCH_TOLERANCE} шага) — код внутри абзаца
 * («wizard.pandorasbox.», «Integer.MAX_VALUE.»), абзац продолжается; блок кода отделён промежутком (Mughal: 41 pt против
 * шага 21, §140). Моноширинные куски в абзацах и заголовках — кодом в строке {@code `…`}, выделенные (курсив, жирный)
 * — {@code *…*} ({@link TextLine#markdown}, §144): в абзаце выделено всё не основным стилем книги, в заголовке — не
 * стилем самого заголовка (жирный заголовок не выделяется целиком).
 * <p>Блок кода (§142): строки кода подряд — блок {@code ```}; строка — по столбцам моноширинных букв от левого края кода
 * ({@link TextLine#codeText}); промежуток в два шага строк кода и больше — пустые строки листинга; блок продолжается на
 * следующей странице, если страница кончилась кодом и следующая им начинается (листинг через переход страницы).
 * Остальные строки (подписи, таблицы — артефакты, следующие срезы) выводятся как есть, построчно, отдельными блоками;
 * они отделяют абзацы друг от друга. Колонтитулы и номера страниц профиля и строки, целиком
 * совпавшие с шаблоном мусора, убираются. Перенос по слогам (дефис U+2010 или мягкий перенос в конце строки перед
 * строчной буквой) склеивается без дефиса (правила разбора Р3); дефис «-» в конце строки перед строчной буквой — дефис
 * слова («top-level»): строки склеиваются без пробела, дефис остаётся.
 */
public final class ParagraphAssembler {

    private static final char SYLLABLE_HYPHEN = '\u2010';
    private static final char SOFT_HYPHEN = '\u00AD';
    private static final char HYPHEN = '-';
    private static final char CODE_QUOTE = '`';
    private static final char EMPHASIS_MARK = '*';
    private static final char ESCAPE = '\\';
    /** Строка не дальше стольких шагов строк от предыдущей стоит на шаге строк (как в профиле, {@link ProfileBuilder}). */
    private static final float LINE_PITCH_TOLERANCE = 1.15f;
    /** Глубже шести уровней заголовков в Markdown нет. */
    private static final int MAX_LEVEL = 6;
    /** Последняя строка страницы, кончающаяся одним из этих знаков, не продолжается на следующей. */
    private static final String SENTENCE_END = ".:!?";

    private final BookProfile profile;
    private final List<String> blocks = new ArrayList<>();
    private final StringBuilder paragraph = new StringBuilder();
    private final List<String> other = new ArrayList<>();
    private final List<String> code = new ArrayList<>();
    private int lastPage;
    private TextLine last;

    private ParagraphAssembler(BookProfile profile) {
        this.profile = profile;
    }

    /**
     * @param pages   страницы фрагмента по порядку
     * @param profile профиль книги
     * @param junk    шаблоны строк-мусора (водяные знаки, служебные надписи): строка, совпавшая целиком, убирается
     * @return текст Markdown: блоки через пустую строку
     */
    public static String markdown(List<PageText> pages, BookProfile profile, List<Pattern> junk) {
        ParagraphAssembler assembler = new ParagraphAssembler(profile);
        float wordSpace = profile.text().wordSpace();
        for (PageText page : pages) {
            List<TextLine> kept = page.lines().stream().filter(line -> {
                String edge = Edges.key(line, page.height());
                String text = line.text(wordSpace);
                return (edge == null || !profile.edgeLines().contains(edge))
                        && junk.stream().noneMatch(pattern -> pattern.matcher(text).matches());
            }).toList();
            List<HeadingFinder.Heading> headings = HeadingFinder.find(
                    new PageText(page.number(), page.height(), kept, page.bookmarks()), profile);
            int index = 0;
            for (HeadingFinder.Heading heading : headings) {
                for (; index < heading.first(); index++) {
                    assembler.add(page.number(), kept.get(index));
                }
                assembler.heading(page.number(), kept.subList(heading.first(), heading.last() + 1), heading.level());
                index = heading.last() + 1;
            }
            for (; index < kept.size(); index++) {
                assembler.add(page.number(), kept.get(index));
            }
        }
        assembler.flushAll();
        return String.join("\n\n", assembler.blocks) + "\n";
    }

    /** Заголовок — отдельным блоком {@code #}… уровня, строки — через пробел; абзац перед ним кончается. */
    private void heading(int page, List<TextLine> lines, int level) {
        flushAll();
        StringBuilder text = new StringBuilder("#".repeat(Math.min(level, MAX_LEVEL)));
        lines.forEach(line -> text.append(' ').append(line.markdown(profile.text().wordSpace(), line.style(),
                line.textSize())));
        blocks.add(text.toString());
        lastPage = page;
        last = lines.getLast();
    }

    private void add(int page, TextLine line) {
        BookProfile.Text text = profile.text();
        boolean inlineCode = line.isCode() && !paragraph.isEmpty() && page == lastPage
                && line.bottom() - last.bottom() <= LINE_PITCH_TOLERANCE * text.linePitch();
        if (line.isBody(text.bodySize()) || inlineCode) {
            flushOther();
            flushCode();
            if (!paragraph.isEmpty() && !continues(page, line)) {
                flushParagraph();
            }
            append(line.markdown(text.wordSpace(), text.bodyStyle(), text.bodySize()));
        } else if (line.isCode()) {
            flushParagraph();
            flushOther();
            addCode(page, line);
        } else {
            flushParagraph();
            flushCode();
            if (!other.isEmpty() && (page != lastPage || line.bottom() - last.bottom() > text.paragraphBreak())) {
                flushOther();
            }
            other.add(line.text(text.wordSpace()));
        }
        lastPage = page;
        last = line;
    }

    /**
     * Строка листинга: продолжает открытый блок на той же странице (не дальше границы абзаца; через промежуток в два шага
     * строк кода и больше — с пустыми строками) или на следующей (страница кончилась этим блоком); иначе — новый блок.
     */
    private void addCode(int page, TextLine line) {
        if (!code.isEmpty() && page == lastPage) {
            float gap = line.bottom() - last.bottom();
            if (gap > profile.text().paragraphBreak()) {
                flushCode();
            } else {
                int blanks = Math.round(gap / profile.code().linePitch()) - 1;
                code.addAll(Collections.nCopies(Math.max(0, blanks), ""));
            }
        } else if (!code.isEmpty() && page != lastPage + 1) {
            flushCode();
        }
        code.add(line.codeText(profile.column(page).codeLeft(), profile.code().charWidth(), profile.text().wordSpace()));
    }

    /**
     * @return строка продолжает абзац: на той же странице — без промежутка абзаца; на следующей — её первое слово не
     *         поместилось бы в последнюю строку, и та не кончается знаком конца предложения
     */
    private boolean continues(int page, TextLine line) {
        BookProfile.Text text = profile.text();
        if (page == lastPage) {
            return line.bottom() - last.bottom() <= text.paragraphBreak();
        }
        boolean wrapped = last.right() + text.wordSpace() + line.firstWordWidth(text.wordSpace())
                > profile.column(lastPage).right();
        char end = paragraph.charAt(paragraph.length() - 1);
        return page == lastPage + 1 && wrapped && SENTENCE_END.indexOf(end) < 0;
    }

    /**
     * Строка абзаца — к абзацу: через пробел; перенос по слогам — без дефиса и пробела, дефис слова — без пробела. Метки
     * кода и выделения не мешают: метка в конце абзаца и в начале строки пропускается. Слово кода, перенесённое через
     * конец строки («`module-`» и «`info`», «`Concur‐`» и «`rentMap`»), склеивается в один кусок кода (§142); выделение,
     * которое идёт через конец строки, — один кусок {@code *…*} и без переноса (§144); дефис слова между двумя кусками
     * выделения (дефис набран не курсивом и остался снаружи: «*self*-» и «*referential*») уходит внутрь куска.
     */
    private void append(String line) {
        char closing = mark(paragraph);
        int hyphenAt = paragraph.length() - (closing == 0 ? 1 : 2);
        char ending = hyphenAt >= 0 ? paragraph.charAt(hyphenAt) : ' ';
        char opening = line.length() > 1 && (line.charAt(0) == CODE_QUOTE || line.charAt(0) == EMPHASIS_MARK)
                ? line.charAt(0) : 0;
        boolean wordGoesOn = Character.isLowerCase(line.charAt(opening == 0 ? 0 : 1));
        boolean syllable = wordGoesOn && (ending == SYLLABLE_HYPHEN || ending == SOFT_HYPHEN);
        boolean joined = syllable || wordGoesOn && ending == HYPHEN;
        if (syllable) {
            paragraph.deleteCharAt(hyphenAt);
        }
        String text = line;
        boolean hyphenOutside = joined && !syllable && closing == 0 && opening != 0
                && mark(paragraph.subSequence(0, hyphenAt)) == opening;
        if (hyphenOutside) {
            paragraph.deleteCharAt(hyphenAt - 1);
            text = line.substring(1);
        } else if (opening != 0 && mark(paragraph) == opening && (joined || opening == EMPHASIS_MARK)) {
            paragraph.setLength(paragraph.length() - 1);
            text = line.substring(1);
        }
        if (!joined && !paragraph.isEmpty()) {
            paragraph.append(' ');
        }
        paragraph.append(text);
    }

    /**
     * @return метка кода или выделения, которой кончается текст; звёздочка после нечётного числа обратных черт —
     *         экранированная, не метка ({@link TextLine#markdown}); нет — 0
     */
    private static char mark(CharSequence text) {
        int end = text.length() - 1;
        char last = end >= 0 ? text.charAt(end) : 0;
        int escapes = 0;
        while (end - escapes > 0 && text.charAt(end - escapes - 1) == ESCAPE) {
            escapes++;
        }
        return last == CODE_QUOTE || last == EMPHASIS_MARK && escapes % 2 == 0 ? last : 0;
    }

    private void flushParagraph() {
        if (!paragraph.isEmpty()) {
            blocks.add(paragraph.toString());
            paragraph.setLength(0);
        }
    }

    private void flushAll() {
        flushParagraph();
        flushOther();
        flushCode();
    }

    private void flushCode() {
        if (!code.isEmpty()) {
            blocks.add("```\n" + String.join("\n", code) + "\n```");
            code.clear();
        }
    }

    private void flushOther() {
        if (!other.isEmpty()) {
            blocks.add(String.join("\n", other));
            other.clear();
        }
    }
}
