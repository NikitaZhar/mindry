package com.mindry.pdfparse;

import java.util.regex.Pattern;

/**
 * Признаки шрифта по имени (правила разбора П-3): моноширинность и семейство. Жирность и курсив по имени не определяются.
 */
final class Fonts {

    private static final Pattern MONO = Pattern.compile("Mono|Courier|Menlo|Code|Consol|Typewriter", Pattern.CASE_INSENSITIVE);
    /** Приставка подмножества шрифта в PDF: шесть заглавных букв и «+» ({@code ABCDEF+PT-Serif}). */
    private static final Pattern SUBSET = Pattern.compile("^[A-Z]{6}\\+");
    /** Начертание за именем семейства: после «-» ({@code LiberationSans-BoldItalic}) или «,» ({@code Arial,Bold}). */
    private static final Pattern FACE = Pattern.compile("[-,].*$");

    private Fonts() {
    }

    /** @return шрифт моноширинный — им набран код */
    static boolean isMono(String font) {
        return MONO.matcher(font).find();
    }

    /**
     * @return семейство шрифта — имя без приставки подмножества и без начертания: {@code LiberationSans-BoldItalic} →
     *         {@code LiberationSans}; сравнивается только «то же или другое», жирность и курсив из него не выводятся.
     *         Дефис в имени семейства режет его ({@code PT-Serif} → {@code PT}): {@code PT-Serif} и {@code PT-Sans} — одно
     *         семейство, правило по семейству тогда не срабатывает (ошибка в осторожную сторону)
     */
    static String family(String font) {
        return FACE.matcher(SUBSET.matcher(font).replaceFirst("")).replaceFirst("");
    }
}
