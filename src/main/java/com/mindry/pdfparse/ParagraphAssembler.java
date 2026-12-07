package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Абзацы страниц по профилю книги ({@link BookProfile}) — первый обязательный объект нового разбора (правила разбора PDF
 * §0). Строки основного текста ({@link TextLine#isBody}) складываются в абзацы; новый абзац начинается:
 * <ul>
 *   <li>на той же странице — если промежуток между линиями строк больше границы абзаца профиля;</li>
 *   <li>на следующей странице (промежутка не видно) — если первое слово новой страницы поместилось бы в конце последней
 *   строки предыдущей (до правого края колонки, через пробел): строку оборвали не по ширине — абзац кончился; или если
 *   последняя строка кончается знаком конца предложения {@link #SENTENCE_END}. Проверено на 6986 парах строк Mughal
 *   внутри страниц, где ответ известен по промежутку (§140): склеек 0, разрывов 5 % продолжений.</li>
 * </ul>
 * Строка кода на шаге строк под строкой абзаца (не дальше {@link #LINE_PITCH_TOLERANCE} шага) — код внутри абзаца
 * («wizard.pandorasbox.», «Integer.MAX_VALUE.»), абзац продолжается; блок кода отделён промежутком (Mughal: 41 pt против
 * шага 21, §140). Остальные строки (код, заголовки, подписи — их распознавание в следующих срезах) выводятся как есть, построчно,
 * отдельными блоками; они отделяют абзацы друг от друга. Колонтитулы и номера страниц профиля и строки, целиком
 * совпавшие с шаблоном мусора, убираются. Перенос по слогам (дефис U+2010 или мягкий перенос в конце строки перед
 * строчной буквой) склеивается без дефиса (правила разбора Р3); дефис «-» в конце строки перед строчной буквой — дефис
 * слова («top-level»): строки склеиваются без пробела, дефис остаётся.
 */
public final class ParagraphAssembler {

    private static final char SYLLABLE_HYPHEN = '\u2010';
    private static final char SOFT_HYPHEN = '\u00AD';
    private static final char HYPHEN = '-';
    /** Строка не дальше стольких шагов строк от предыдущей стоит на шаге строк (как в профиле, {@link ProfileBuilder}). */
    private static final float LINE_PITCH_TOLERANCE = 1.15f;
    /** Последняя строка страницы, кончающаяся одним из этих знаков, не продолжается на следующей. */
    private static final String SENTENCE_END = ".:!?";

    private final BookProfile profile;
    private final List<String> blocks = new ArrayList<>();
    private final StringBuilder paragraph = new StringBuilder();
    private final List<String> other = new ArrayList<>();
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
        for (PageText page : pages) {
            for (TextLine line : page.lines()) {
                String text = line.text(profile.wordSpace());
                String edge = Edges.key(line, page.height());
                boolean kept = (edge == null || !profile.edgeLines().contains(edge))
                        && junk.stream().noneMatch(pattern -> pattern.matcher(text).matches());
                if (kept) {
                    assembler.add(page.number(), line, text);
                }
            }
        }
        assembler.flushParagraph();
        assembler.flushOther();
        return String.join("\n\n", assembler.blocks) + "\n";
    }

    private void add(int page, TextLine line, String text) {
        boolean inlineCode = line.isCode() && !paragraph.isEmpty() && page == lastPage
                && line.bottom() - last.bottom() <= LINE_PITCH_TOLERANCE * profile.linePitch();
        if (line.isBody(profile.bodySize()) || inlineCode) {
            flushOther();
            if (!paragraph.isEmpty() && !continues(page, line)) {
                flushParagraph();
            }
            append(text);
        } else {
            flushParagraph();
            if (!other.isEmpty() && (page != lastPage || line.bottom() - last.bottom() > profile.paragraphBreak())) {
                flushOther();
            }
            other.add(text);
        }
        lastPage = page;
        last = line;
    }

    /**
     * @return строка продолжает абзац: на той же странице — без промежутка абзаца; на следующей — её первое слово не
     *         поместилось бы в последнюю строку, и та не кончается знаком конца предложения
     */
    private boolean continues(int page, TextLine line) {
        if (page == lastPage) {
            return line.bottom() - last.bottom() <= profile.paragraphBreak();
        }
        boolean wrapped = last.right() + profile.wordSpace() + line.firstWordWidth(profile.wordSpace())
                > profile.column(lastPage).right();
        char end = paragraph.charAt(paragraph.length() - 1);
        return page == lastPage + 1 && wrapped && SENTENCE_END.indexOf(end) < 0;
    }

    private void append(String text) {
        int end = paragraph.length() - 1;
        char ending = end >= 0 ? paragraph.charAt(end) : ' ';
        boolean wordGoesOn = Character.isLowerCase(text.charAt(0));
        if (wordGoesOn && (ending == SYLLABLE_HYPHEN || ending == SOFT_HYPHEN)) {
            paragraph.setLength(end);
        } else if (!paragraph.isEmpty() && !(wordGoesOn && ending == HYPHEN)) {
            paragraph.append(' ');
        }
        paragraph.append(text);
    }

    private void flushParagraph() {
        if (!paragraph.isEmpty()) {
            blocks.add(paragraph.toString());
            paragraph.setLength(0);
        }
    }

    private void flushOther() {
        if (!other.isEmpty()) {
            blocks.add(String.join("\n", other));
            other.clear();
        }
    }
}
