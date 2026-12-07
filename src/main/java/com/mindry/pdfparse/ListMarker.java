package com.mindry.pdfparse;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Маркер пункта списка — первое слово строки основного размера, не моноширинное (§145). Три вида:
 * <ul>
 *   <li>{@link Kind#BULLET} — знак без букв («•», «–»);</li>
 *   <li>{@link Kind#NUMBER} — номер: цифры либо одна буква с «.» или «)» («1.», «10.», «a.»); маркер, только если
 *   продолжает нумерацию ({@link #follows}) — «p. 256)» в начале строки не номер;</li>
 *   <li>{@link Kind#LABEL} — метка «(1)», «(1)–(3)»: ссылка на метку кода, остаётся текстом пункта.</li>
 * </ul>
 * Где маркер начинает пункт (отступ, новый блок) и как он выглядит в Markdown (номер — как в книге, остальное — «-»),
 * решает {@link ParagraphAssembler}.
 *
 * @param kind вид маркера
 * @param word маркер, как в книге
 * @param line строка целиком
 * @param text строка без маркера; её левый край — край текста пункта
 */
record ListMarker(Kind kind, String word, TextLine line, TextLine text) {

    /** Вид маркера; {@link #PLAIN} — пункт без маркера (вложенный список без знаков), маркером не находится. */
    enum Kind { BULLET, NUMBER, LABEL, PLAIN }

    private static final Pattern NUMBER = Pattern.compile("(\\d{1,3}|[a-zA-Z])([.)])");
    private static final Pattern LABEL = Pattern.compile("\\(\\d{1,3}[a-z]?\\)(–\\(\\d{1,3}[a-z]?\\))?:?");
    /** Знаки маркеров списков. */
    private static final String BULLETS = "•◦▪▫■□●○‣⁃–—-";
    /** Первые номера нумерации: цифрами, буквами, римскими. */
    private static final String FIRST_NUMBERS = "1aAiI";

    /**
     * @param line строка страницы
     * @param text величины основного текста книги
     * @return маркер, если первое слово строки — маркер и за ним есть текст
     */
    static Optional<ListMarker> of(TextLine line, BookProfile.Text text) {
        if (line.textSize() != text.bodySize() || Fonts.isMono(line.glyphs().getFirst().font())) {
            return Optional.empty();
        }
        String word = line.firstWord(text.wordSpace());
        Kind kind = word.length() == 1 && BULLETS.indexOf(word.charAt(0)) >= 0 ? Kind.BULLET
                : NUMBER.matcher(word).matches() ? Kind.NUMBER : LABEL.matcher(word).matches() ? Kind.LABEL : null;
        return kind == null ? Optional.empty()
                : line.withoutFirstWord(text.wordSpace()).map(rest -> new ListMarker(kind, word, line, rest));
    }

    /** @return текст пункта: строка без маркера; у метки — со словом метки */
    TextLine content() {
        return kind == Kind.LABEL ? line : text;
    }

    /**
     * @param previous маркер предыдущего пункта того же уровня; нет — {@code null}
     * @return номер продолжает нумерацию: первый номер («1», «a», «i» — новая нумерация) или следующий за предыдущим
     *         номером того же вида («9.» → «10.», «a)» → «b)»); знак и метка — всегда
     */
    boolean follows(String previous) {
        if (kind != Kind.NUMBER) {
            return true;
        }
        Matcher number = NUMBER.matcher(word);
        Matcher before = NUMBER.matcher(previous == null ? "" : previous);
        String value = number.matches() ? number.group(1) : "";
        boolean first = value.length() == 1 && FIRST_NUMBERS.indexOf(value.charAt(0)) >= 0;
        if (!before.matches() || !before.group(2).equals(number.group(2))) {
            return first;
        }
        String last = before.group(1);
        boolean digits = Character.isDigit(value.charAt(0));
        boolean next = digits == Character.isDigit(last.charAt(0)) && (digits
                ? Integer.parseInt(value) == Integer.parseInt(last) + 1
                : value.length() == 1 && last.length() == 1 && value.charAt(0) == last.charAt(0) + 1);
        return first || next;
    }
}
