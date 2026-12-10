package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Повёрнутый текст страницы (§179): таблица боком на книжной странице (Pluta, стр. 105, таблица 2-3 — текст снизу вверх).
 * Повёрнутые буквы в строки не идут ({@link GlyphReader} — отдельно); без этого класса они терялись молча. Каждая
 * группа — таблица пометкой с картинкой, повёрнутой так, чтобы читалась (решение владельца 30.11.2026, стенограмма
 * §48–§53; перенесено из нынешнего разбора — {@code com.mindry.pdf.TurnedTable}). Группа, задевающая таблицу или рисунок
 * страницы (вкладка «English» на рисунке Lauret 1.6), — часть их картинки.
 */
final class Turned {

    private static final int QUARTER = 90;
    private static final int TURNS = 4;
    /** Буквы ближе стольких размеров шрифта друг к другу — одна группа (строки и столбцы таблицы ближе). */
    private static final float GROUP_GAP = 8;

    private Turned() {
    }

    /**
     * @param letters повёрнутые буквы страницы
     * @param taken   таблицы и рисунки страницы
     * @return таблицы из групп повёрнутых букв, не задевающих {@code taken}; цитаты нет (порядок повёрнутых букв в
     *         тексте pdf.js не тот) — «Оригинал» откроет страницу
     */
    static List<Artifact> artifacts(List<TurnedGlyph> letters, List<Artifact> taken) {
        List<Artifact> found = new ArrayList<>();
        for (List<TurnedGlyph> group : groups(letters)) {
            Area area = area(group);
            if (taken.stream().noneMatch(artifact -> artifact.area().touches(area, 0))) {
                found.add(new Artifact(Artifact.TABLE, area, "", "", new Artifact.Picture(0, clockwiseTurns(group))));
            }
        }
        return found;
    }

    /** @return видимые повёрнутые буквы группами: ближе {@link #GROUP_GAP} размеров шрифта (по началам) — одна группа */
    static List<List<TurnedGlyph>> groups(List<TurnedGlyph> letters) {
        List<TurnedGlyph> visible = letters.stream().filter(letter -> !letter.glyph().text().isBlank()).toList();
        int[] parent = new int[visible.size()];
        for (int index = 0; index < parent.length; index++) {
            parent[index] = index;
        }
        float gap = GROUP_GAP * (float) visible.stream().mapToDouble(letter -> letter.glyph().size()).max().orElse(1);
        for (int first = 0; first < visible.size(); first++) {
            for (int second = first + 1; second < visible.size(); second++) {
                if (Math.hypot(visible.get(first).x() - visible.get(second).x(),
                        visible.get(first).y() - visible.get(second).y()) < gap) {
                    parent[root(parent, first)] = root(parent, second);
                }
            }
        }
        Map<Integer, List<TurnedGlyph>> groups = new LinkedHashMap<>();
        for (int index = 0; index < visible.size(); index++) {
            groups.computeIfAbsent(root(parent, index), key -> new ArrayList<>()).add(visible.get(index));
        }
        return List.copyOf(groups.values());
    }

    /** @return рамка группы — начала букв с полем в размер самого крупного шрифта (буква уходит от начала не дальше) */
    static Area area(List<TurnedGlyph> group) {
        float margin = (float) group.stream().mapToDouble(letter -> letter.glyph().size()).max().orElse(0);
        float x0 = (float) group.stream().mapToDouble(TurnedGlyph::x).min().orElse(0);
        float x1 = (float) group.stream().mapToDouble(TurnedGlyph::x).max().orElse(0);
        float top = (float) group.stream().mapToDouble(TurnedGlyph::y).min().orElse(0);
        float bottom = (float) group.stream().mapToDouble(TurnedGlyph::y).max().orElse(0);
        return new Area(x0 - margin, top - margin, x1 + margin, bottom + margin);
    }

    /**
     * @return на сколько четвертей оборота повернуть картинку по часовой стрелке: текст снизу вверх (90°) — на одну,
     *         вверх ногами (180°) — на две, сверху вниз (270°) — на три
     */
    static int clockwiseTurns(List<TurnedGlyph> letters) {
        int dir = letters.stream().collect(Collectors.groupingBy(TurnedGlyph::dir, HashMap::new, Collectors.counting()))
                .entrySet().stream().max(Map.Entry.<Integer, Long>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).orElse(0);
        return Math.floorMod(dir / QUARTER, TURNS);
    }

    private static int root(int[] parent, int index) {
        int root = index;
        while (parent[root] != root) {
            root = parent[root];
        }
        return root;
    }
}
