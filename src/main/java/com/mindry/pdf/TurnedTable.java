package com.mindry.pdf;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Таблица, повёрнутая на странице боком («альбомная» таблица на книжной странице, как таблица 2-3 у Pluta): её буквы
 * идут снизу вверх или сверху вниз. Такую таблицу нельзя собрать в строки вместе с остальным текстом — координаты
 * повёрнутых букв по направлению текста ({@code getXDirAdj}) лежат в повёрнутой системе и перемешиваются с текстом
 * страницы. Поэтому повёрнутые буквы в текст не идут, а их общая рамка на странице становится картинкой, повёрнутой
 * так, чтобы читалась (решение владельца 30.11). Без PDF — проверяется тестом.
 */
final class TurnedTable {

    /** Направление обычного текста ({@code TextPosition.getDir()}): слева направо. */
    static final int UPRIGHT = 0;
    private static final int QUARTER = 90;
    private static final int TURNS = 4;

    private TurnedTable() {
    }

    /**
     * Повёрнутая буква.
     *
     * @param glyph буква с местом по направлению текста — по нему собирается текст таблицы строками
     * @param x     начало буквы на странице, слева
     * @param y     начало буквы на странице, сверху
     * @param dir   направление текста в градусах: 90, 180 или 270 ({@code TextPosition.getDir()})
     */
    record Letter(Glyph glyph, float x, float y, int dir) {
    }

    /**
     * @param letters повёрнутые буквы страницы
     * @return рамка таблицы на странице — начала букв с полем в размер самого крупного шрифта (буква уходит от
     *         начала в любую сторону не дальше) — или {@code null}, если видимых букв меньше, чем в таблице
     *         ({@link Tables#MIN_GLYPHS}): одна повёрнутая подпись у рисунка — не таблица
     */
    static Area area(List<Letter> letters) {
        List<Letter> visible = letters.stream().filter(letter -> !letter.glyph().text().isBlank()).toList();
        if (visible.size() < Tables.MIN_GLYPHS) {
            return null;
        }
        float margin = (float) visible.stream().mapToDouble(letter -> letter.glyph().size()).max().orElse(0);
        float x0 = (float) visible.stream().mapToDouble(Letter::x).min().orElse(0);
        float x1 = (float) visible.stream().mapToDouble(Letter::x).max().orElse(0);
        float top = (float) visible.stream().mapToDouble(Letter::y).min().orElse(0);
        float bottom = (float) visible.stream().mapToDouble(Letter::y).max().orElse(0);
        return new Area(x0 - margin, top - margin, x1 + margin, bottom + margin);
    }

    /**
     * @param letters повёрнутые буквы таблицы
     * @return на сколько четвертей оборота повернуть картинку по часовой стрелке, чтобы текст читался слева направо:
     *         текст снизу вверх (90°) — на одну, вверх ногами (180°) — на две, сверху вниз (270°) — на три
     */
    static int clockwiseTurns(List<Letter> letters) {
        int dir = letters.stream().collect(Collectors.groupingBy(Letter::dir, Collectors.counting())).entrySet().stream()
                .max(Map.Entry.<Integer, Long>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).orElse(UPRIGHT);
        return Math.floorMod(dir / QUARTER, TURNS);
    }
}
