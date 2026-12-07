package com.mindry.pdfparse;

import java.util.regex.Pattern;

/** Признаки шрифта по имени. По имени определяется только моноширинность (правила разбора П-3). */
final class Fonts {

    private static final Pattern MONO = Pattern.compile("Mono|Courier|Menlo|Code|Consol|Typewriter", Pattern.CASE_INSENSITIVE);

    private Fonts() {
    }

    /** @return шрифт моноширинный — им набран код */
    static boolean isMono(String font) {
        return MONO.matcher(font).find();
    }
}
