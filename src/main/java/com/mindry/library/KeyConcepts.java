package com.mindry.library;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Ключевые понятия узла (стенограмма §238): термины, на которые обратить внимание при чтении, — рамка под заголовком
 * страницы узла. Хранятся в {@code lib_section.concepts} по одному в строке.
 *
 * @param terms термины по порядку, без пустых и без повторов; пусто — списка нет
 */
public record KeyConcepts(List<String> terms) {

    /** Длиннее — уже не термин, а пояснение. */
    public static final int MAX_TERM_LENGTH = 200;

    /** Больше — не рамка «обратить внимание», а конспект. */
    public static final int MAX_TERMS = 100;

    /** Маркер пункта списка в начале строки: «- », «* », «+ », «1. », «1) »; и один маркер без текста («-»). */
    private static final Pattern LIST_MARKER = Pattern.compile("^(?:[-*+]|\\d+[.)])(?:\\s+|$)");

    public KeyConcepts {
        terms = List.copyOf(terms);
    }

    /**
     * Список из текста поля рамки или из базы: строка — термин. Маркер списка в начале строки снимается — список можно
     * вставить из Markdown. Строки с отступом пропускаются: это второй уровень списка (пояснения к термину), а в рамке
     * только термины (решение владельца 22.12). Пустые строки и повторы (без учёта регистра) отбрасываются.
     *
     * @param text текст; {@code null} — списка нет
     * @return список; пустой, если терминов нет
     * @throws Invalid если термин длиннее {@link #MAX_TERM_LENGTH} или терминов больше {@link #MAX_TERMS}
     */
    public static KeyConcepts parse(String text) {
        if (text == null) {
            return new KeyConcepts(List.of());
        }
        List<String> terms = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String line : text.split("\\R")) {
            if (!line.isEmpty() && Character.isWhitespace(line.charAt(0)) && !line.isBlank()) {
                continue;
            }
            String term = LIST_MARKER.matcher(line.strip()).replaceFirst("").strip();
            if (term.length() > MAX_TERM_LENGTH) {
                throw new Invalid("Понятие длиннее " + MAX_TERM_LENGTH + " знаков: «" + term.substring(0, 40) + "…»");
            }
            if (!term.isEmpty() && seen.add(term.toLowerCase(Locale.ROOT))) {
                terms.add(term);
            }
        }
        if (terms.size() > MAX_TERMS) {
            throw new Invalid("Понятий больше " + MAX_TERMS + ": " + terms.size());
        }
        return new KeyConcepts(terms);
    }

    /** @return текст для базы — термин в строке; {@code null} — списка нет */
    public String text() {
        return terms.isEmpty() ? null : String.join("\n", terms);
    }

    /** Текст поля не годится для списка понятий; сообщение — для пользователя. */
    public static class Invalid extends IllegalArgumentException {

        public Invalid(String message) {
            super(message);
        }
    }
}
