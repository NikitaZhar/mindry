package com.mindry.pdf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Таблица, повёрнутая на странице боком («альбомная» таблица на книжной странице, как таблица 2-3 у Pluta): её буквы
 * идут снизу вверх или сверху вниз. Такую таблицу нельзя собрать в строки вместе с остальным текстом — координаты
 * повёрнутых букв по направлению текста ({@code getXDirAdj}) лежат в повёрнутой системе и перемешиваются с текстом
 * страницы. Поэтому повёрнутые буквы в текст не идут, а рамка каждой их группы ({@link #groups}) становится
 * картинкой, повёрнутой так, чтобы читалась (решения владельца 30.11). Без PDF — проверяется тестом.
 */
final class TurnedTable {

    /** Направление обычного текста ({@code TextPosition.getDir()}): слева направо. */
    static final int UPRIGHT = 0;
    private static final int QUARTER = 90;
    private static final int TURNS = 4;
    /** Буквы ближе стольких размеров шрифта друг к другу — одна группа (строки и столбцы таблицы ближе). */
    private static final float GROUP_GAP = 8;
    /** Множитель столбца в ключе клетки сетки: строк на странице меньше. */
    private static final long CELL_KEY = 1_000_000L;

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
     * Повёрнутые буквы страницы по группам: буквы, между которыми меньше {@link #GROUP_GAP} размеров шрифта (по
     * началам букв), — одна группа (таблица, подпись оси графика). Две подписи в разных концах страницы — две
     * картинки, а не одна рамка через прямой текст между ними. Короткая подпись — тоже картинка (решение владельца
     * 30.11): её буквы не теряются.
     *
     * @param letters повёрнутые буквы страницы
     * @return группы видимых букв по порядку первой буквы
     */
    static List<List<Letter>> groups(List<Letter> letters) {
        List<Letter> visible = letters.stream().filter(letter -> !letter.glyph().text().isBlank()).toList();
        int[] parent = new int[visible.size()];
        for (int index = 0; index < parent.length; index++) {
            parent[index] = index;
        }
        // Соседи ищутся по клеткам сетки размером в расстояние группы: только в своей и восьми соседних клетках.
        float gap = GROUP_GAP * (float) visible.stream().mapToDouble(letter -> letter.glyph().size()).max().orElse(1);
        Map<Long, List<Integer>> cells = new HashMap<>();
        for (int index = 0; index < visible.size(); index++) {
            long column = (long) Math.floor(visible.get(index).x() / gap);
            long row = (long) Math.floor(visible.get(index).y() / gap);
            for (long near = column - 1; near <= column + 1; near++) {
                for (long nearRow = row - 1; nearRow <= row + 1; nearRow++) {
                    for (int other : cells.getOrDefault(cell(near, nearRow), List.of())) {
                        if (Math.hypot(visible.get(index).x() - visible.get(other).x(),
                                visible.get(index).y() - visible.get(other).y()) < gap) {
                            parent[root(parent, index)] = root(parent, other);
                        }
                    }
                }
            }
            cells.computeIfAbsent(cell(column, row), key -> new ArrayList<>()).add(index);
        }
        Map<Integer, List<Letter>> groups = new LinkedHashMap<>();
        for (int index = 0; index < visible.size(); index++) {
            groups.computeIfAbsent(root(parent, index), key -> new ArrayList<>()).add(visible.get(index));
        }
        return List.copyOf(groups.values());
    }

    /**
     * @param group повёрнутые буквы одной группы ({@link #groups})
     * @return рамка группы на странице — начала букв с полем в размер самого крупного шрифта (буква уходит от начала в
     *         любую сторону не дальше)
     */
    static Area area(List<Letter> group) {
        float margin = (float) group.stream().mapToDouble(letter -> letter.glyph().size()).max().orElse(0);
        float x0 = (float) group.stream().mapToDouble(Letter::x).min().orElse(0);
        float x1 = (float) group.stream().mapToDouble(Letter::x).max().orElse(0);
        float top = (float) group.stream().mapToDouble(Letter::y).min().orElse(0);
        float bottom = (float) group.stream().mapToDouble(Letter::y).max().orElse(0);
        return new Area(x0 - margin, top - margin, x1 + margin, bottom + margin);
    }

    private static long cell(long column, long row) {
        return column * CELL_KEY + row;
    }

    private static int root(int[] parent, int index) {
        int root = index;
        while (parent[root] != root) {
            root = parent[root];
        }
        while (parent[index] != root) {
            int next = parent[index];
            parent[index] = root;
            index = next;
        }
        return root;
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
