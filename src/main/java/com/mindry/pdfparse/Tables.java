package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Таблицы страницы (§156): нарисованная область с текстом в столбцах.
 * <ul>
 *   <li><b>Область</b> — группа нарисованных путей ({@link MarkReader}), которые касаются друг друга (с допуском
 *   {@link #TOUCH}): рамки ячеек тонкими прямоугольниками (Boyarsky 830), фон таблицы и залитая шапка (Mughal). Фон
 *   страницы или колонки (больше {@link #BACKGROUND_SHARE} площади страницы или выше {@link #BACKGROUND_HEIGHT_SHARE}
 *   её высоты: белый фон Boyarsky — выше страницы) — не область.</li>
 *   <li><b>Таблица</b> — область не уже {@link #WIDTH_SHARE} ширины страницы, где не меньше {@link #MIN_COLUMN_LINES}
 *   строк и не меньше {@link #COLUMN_LINE_SHARE} её строк начинают кусок текста (не моноширинным шрифтом) с одного места
 *   правее левого края области больше чем на {@link #INDENT_SIZES} размера — второй столбец. Кусок начинается в начале
 *   строки или после просвета шире {@link #CELL_GAP_SIZES} размера. Рамка врезки с абзацами (отступ первой строки
 *   меньше), листинг на фоне (моноширинный) и строки кода в строке на фоне (уже области) — не таблицы.</li>
 * </ul>
 * <b>Таблица на линейках</b> (§187, Boyarsky 829): горизонтальные линейки одной ширины (не уже {@link #WIDTH_SHARE}
 * страницы) одна под другой — над шапкой, под шапкой, внизу; вертикальных линий и заливки нет. Полосы между соседними
 * линейками, где есть начала второго столбца — после просвета внутри строки, не в начале строки (список и абзацы врезки
 * между линейками — не таблица), — на тех же местах, что в соседней полосе, — одна таблица (подпись следующей
 * таблицы между линейками той же ширины делит их: её столбцов там нет); в ней второй столбец, как выше. Только пометкой с
 * картинкой.
 * <p><b>Таблица полосами</b> (§187, Mughal: ключевые слова, таблицы истинности): область, где полосы во всю её ширину
 * высотой в строку (не выше {@link #STRIPE_SIZES} размеров шрифта) чередуются с незалитыми строками той же высоты, —
 * таблица и без второго столбца обычным шрифтом (столбцы кодом); листинг на фоне — одна заливка, фон строк кода —
 * полосы подряд, справки API — полосы через несколько строк. Только
 * пометкой с картинкой: решение владельца 11.12 — распознавать не нужно, исправляется вручную.
 * <p>Таблица с нарисованной сеткой — сразу таблицей Markdown ({@link TableText}, §158), прочие — пометкой. Область с
 * нарисованной сеткой ({@link TableText#hasGrid}) — таблица и без второго столбца обычным шрифтом (§176: столбцы кодом —
 * Boyarsky, таблица 1.1 «Setup procedure by operating system»), но только пометкой с картинкой: сеткой нарисованы и
 * рисунки (Lauret).
 * Проба (pdfplumber, эталон — {@code <table>} epub): Boyarsky 830 — 119 из ≈131 таблиц, лишних нет (3 «лишних» —
 * таблицы и схемы, в epub картинками); Mughal (каждая третья страница) — 65, лишние — схемы. Не находятся: таблица
 * целиком кодом без сетки, таблица, где залиты только чётные строки (Mughal), рамка «Exam Objectives» (список в рамке).
 */
final class Tables {

    /** Фигуры, между которыми не больше стольких пунктов, — одна область. */
    private static final float TOUCH = 2;
    /** Фигура больше этой доли площади страницы — фон, не часть таблицы. */
    private static final float BACKGROUND_SHARE = 0.5f;
    /** Фигура выше этой доли высоты страницы — фон (белый фон колонки Boyarsky выше самой страницы). */
    private static final float BACKGROUND_HEIGHT_SHARE = 0.9f;
    /** Таблица не уже этой доли ширины страницы: уже — фон кода в строке и строки рядом. */
    private static final float WIDTH_SHARE = 0.4f;
    /** Столбец — не меньше стольких строк ... */
    private static final int MIN_COLUMN_LINES = 2;
    /** ... и не меньше этой доли строк области. */
    private static final float COLUMN_LINE_SHARE = 0.25f;
    /** Начало столбца правее левого края области больше чем на столько размеров шрифта: ближе — отступ абзаца. */
    private static final float INDENT_SIZES = 3;
    /** Просвет между ячейками в строке — шире стольких размеров шрифта. */
    private static final float CELL_GAP_SIZES = 0.8f;
    /** Начала кусков ближе этой доли размера шрифта — одно место (столбец). */
    private static final float COLUMN_STEP_SIZES = 0.33f;
    /**
     * Пробел цитаты — столько размеров шрифта строки: профиля при поиске таблиц ещё нет; пробел книги — около 0,25
     * размера, а просвет шире полутора пробелов цитаты (0,22) — тоже пробел, если символа пробела нет.
     */
    private static final float QUOTE_SPACE_SIZES = 0.15f;
    /** Слов в цитате пометки. */
    private static final int QUOTE_WORDS = 8;
    /** Линейка — нарисованный путь не выше стольких пунктов. */
    private static final float RULE_HEIGHT = 2;
    /** Линейки одной ширины — края не дальше стольких пунктов. */
    private static final float RULE_ALIGN = 3;
    /** Полоса строки таблицы — не выше стольких размеров шрифта (Mughal: 24 pt при тексте 10). */
    private static final float STRIPE_SIZES = 3;
    /**
     * Полосы строк чередуются с незалитыми строками: просвет между соседними полосами — высота полосы с допуском этой
     * доли (Mughal: 24 и 23 pt); подряд без просвета — фон строк кода, через несколько строк — справки API (§187).
     */
    private static final float ROW_MATCH_SHARE = 0.5f;
    /** Знаки пунктов списка: текст после такого знака в начале строки — не ячейка таблицы на линейках. */
    private static final Set<String> ITEM_MARKS = Set.of("\u2022", "\u25A0", "\u25AA", "\u25CF", "\u25E6", "\u2013");
    /** Найденная таблица задевает другую, если они перекрываются больше чем на столько пунктов (общий край — нет). */
    private static final float OVERLAP = 1;

    private Tables() {
    }

    /**
     * @param glyphs буквы страницы ({@link GlyphReader})
     * @param shapes нарисованные пути ({@link MarkReader})
     * @param width  ширина видимой страницы
     * @param height высота видимой страницы
     * @return таблицы страницы сверху вниз
     */
    static List<Artifact> find(List<Glyph> glyphs, List<Area> shapes, float width, float height) {
        List<Artifact> found = new ArrayList<>();
        for (List<Area> group : regions(shapes, width, height)) {
            Area region = group.stream().reduce(Area::union).orElseThrow();
            if (region.width() < WIDTH_SHARE * width) {
                continue;
            }
            List<TextLine> lines = TextLine.of(glyphs.stream().filter(glyph -> inside(glyph, region)).toList());
            if (lines.size() < MIN_COLUMN_LINES) {
                continue;
            }
            boolean column = hasColumn(lines, region, false);
            float size = lines.getFirst().glyphs().getFirst().size();
            // Найдена только по сетке (§176) или по полосам строк (§187) — пометкой с картинкой, без сборки: сеткой
            // нарисованы и рисунки (Lauret, рисунки 2.2, 3.8, 4.15 — «канвасы»), собранные в таблицу Markdown, они стали
            // бы мусором без пометки.
            if (column || TableText.hasGrid(group, region, size) || striped(group, region, size)) {
                found.add(new Artifact(Artifact.TABLE, region, quote(lines),
                        column ? TableText.markdown(lines, group, region).orElse("") : ""));
            }
        }
        ruled(glyphs, shapes, width, found);
        found.sort((a, b) -> Float.compare(a.area().top(), b.area().top()));
        return found;
    }

    /** @return первые {@link #QUOTE_WORDS} слов строк, без кавычек «» (ими пометка ограничивает цитату) */
    static String quote(List<TextLine> lines) {
        String text = lines.stream().map(line -> line.text(QUOTE_SPACE_SIZES * line.glyphs().getFirst().size()))
                .collect(Collectors.joining(" ")).replaceAll("[«»]", "");
        return Arrays.stream(text.split("\\s+")).filter(word -> !word.isEmpty()).limit(QUOTE_WORDS)
                .collect(Collectors.joining(" "));
    }

    /** @return буква — в области (её середина) */
    static boolean inside(Glyph glyph, Area region) {
        Area area = glyph.area();
        return region.touches(new Area((area.x0() + area.x1()) / 2, (area.top() + area.bottom()) / 2,
                (area.x0() + area.x1()) / 2, (area.top() + area.bottom()) / 2), 0);
    }

    /** @return области — группы касающихся фигур, без фона страницы */
    static List<List<Area>> regions(List<Area> shapes, float width, float height) {
        List<Area> parts = shapes.stream().filter(shape -> shape.width() * shape.height() <= BACKGROUND_SHARE * width * height
                && shape.height() <= BACKGROUND_HEIGHT_SHARE * height).toList();
        int[] group = new int[parts.size()];
        Arrays.setAll(group, index -> index);
        for (int first = 0; first < parts.size(); first++) {
            for (int second = first + 1; second < parts.size(); second++) {
                if (parts.get(first).touches(parts.get(second), TOUCH)) {
                    join(group, first, second);
                }
            }
        }
        Map<Integer, List<Area>> regions = new HashMap<>();
        for (int index = 0; index < parts.size(); index++) {
            regions.computeIfAbsent(root(group, index), key -> new ArrayList<>()).add(parts.get(index));
        }
        return List.copyOf(regions.values());
    }

    private static int root(int[] group, int index) {
        int found = index;
        while (group[found] != found) {
            group[found] = group[group[found]];
            found = group[found];
        }
        return found;
    }

    private static void join(int[] group, int first, int second) {
        group[root(group, first)] = root(group, second);
    }

    /**
     * @return в области две соседние полосы строк во всю её ширину, между которыми незалитая строка той же высоты
     *         ({@link #ROW_MATCH_SHARE}) и нет других фигур (таблица полосами, §187)
     */
    private static boolean striped(List<Area> group, Area region, float size) {
        List<Area> stripes = group.stream().filter(shape -> Math.abs(shape.x0() - region.x0()) <= TOUCH
                && Math.abs(shape.x1() - region.x1()) <= TOUCH && shape.height() > RULE_HEIGHT
                && shape.height() <= STRIPE_SIZES * size).sorted(Comparator.comparingDouble(Area::top)).toList();
        for (int index = 0; index + 1 < stripes.size(); index++) {
            Area upper = stripes.get(index);
            Area lower = stripes.get(index + 1);
            float gap = lower.top() - upper.bottom();
            if (Math.abs(gap - upper.height()) <= ROW_MATCH_SHARE * upper.height() && group.stream().noneMatch(shape ->
                    shape.top() >= upper.bottom() - TOUCH && shape.bottom() <= lower.top() + TOUCH)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Таблицы на линейках (§187) — в {@code found}, если не задевают уже найденные: полосы между линейками одной ширины,
     * где начала второго столбца на тех же местах, что в соседней полосе, — одна таблица, если в ней второй столбец.
     */
    private static void ruled(List<Glyph> glyphs, List<Area> shapes, float width, List<Artifact> found) {
        for (List<Area> stack : stacks(rules(shapes, width))) {
            List<TextLine> run = new ArrayList<>();
            Area area = null;
            Set<Integer> columns = Set.of();
            for (int index = 0; index + 1 < stack.size(); index++) {
                Area band = new Area(stack.get(index).x0(), stack.get(index).top(), stack.get(index).x1(),
                        stack.get(index + 1).bottom());
                List<TextLine> lines = TextLine.of(glyphs.stream().filter(glyph -> inside(glyph, band)).toList());
                Set<Integer> keys = starts(lines, band, true).keySet();
                Set<Integer> previous = columns;
                if (area != null && !keys.isEmpty() && keys.stream().anyMatch(key -> previous.contains(key - 1)
                        || previous.contains(key) || previous.contains(key + 1))) {
                    run.addAll(lines);
                    area = area.union(band);
                    Set<Integer> joined = new HashSet<>(columns);
                    joined.addAll(keys);
                    columns = joined;
                    continue;
                }
                addRuled(run, area, found);
                run = new ArrayList<>(lines);
                area = keys.isEmpty() ? null : band;
                columns = keys;
            }
            addRuled(run, area, found);
        }
    }

    /** Полосы линеек {@code area} со строками {@code lines} — таблица, если в них второй столбец и она не задевает найденные. */
    private static void addRuled(List<TextLine> lines, Area area, List<Artifact> found) {
        if (area != null && hasColumn(lines, area, true)
                && found.stream().noneMatch(table -> table.area().touches(area, -OVERLAP))) {
            found.add(new Artifact(Artifact.TABLE, area, quote(lines), ""));
        }
    }

    /** @return горизонтальные линейки не уже {@link #WIDTH_SHARE} страницы: отрезки на одной высоте встык — одна линейка */
    private static List<Area> rules(List<Area> shapes, float width) {
        List<Area> thin = shapes.stream().filter(shape -> shape.height() <= RULE_HEIGHT && shape.width() > 0)
                .sorted(Comparator.comparingDouble(Area::top).thenComparingDouble(Area::x0)).toList();
        List<Area> merged = new ArrayList<>();
        for (Area segment : thin) {
            Area last = merged.isEmpty() ? null : merged.getLast();
            if (last != null && Math.abs(last.top() - segment.top()) <= TOUCH && segment.x0() <= last.x1() + TOUCH) {
                merged.set(merged.size() - 1, last.union(segment));
            } else {
                merged.add(segment);
            }
        }
        return merged.stream().filter(rule -> rule.width() >= WIDTH_SHARE * width).toList();
    }

    /** @return линейки одной ширины (края не дальше {@link #RULE_ALIGN}) сверху вниз; одиночные — без них */
    private static List<List<Area>> stacks(List<Area> rules) {
        List<List<Area>> stacks = new ArrayList<>();
        for (Area rule : rules) {
            stacks.stream().filter(stack -> Math.abs(stack.getFirst().x0() - rule.x0()) <= RULE_ALIGN
                    && Math.abs(stack.getFirst().x1() - rule.x1()) <= RULE_ALIGN).findFirst()
                    .ifPresentOrElse(stack -> stack.add(rule), () -> stacks.add(new ArrayList<>(List.of(rule))));
        }
        return stacks.stream().filter(stack -> stack.size() > 1).toList();
    }

    /**
     * @param inner второй столбец — только куски после просвета внутри строки (таблица на линейках, §187)
     * @return в строках области есть второй столбец (см. описание класса)
     */
    private static boolean hasColumn(List<TextLine> lines, Area region, boolean inner) {
        if (lines.size() < MIN_COLUMN_LINES) {
            return false;
        }
        Map<Integer, Set<Integer>> starts = starts(lines, region, inner);
        // На линейках столбец — по кускам внутри строк; строки его ячеек, перенесённые с начала строки, — тоже его
        // (Pro Spring, таблица 4-2: описание в несколько строк).
        Map<Integer, Set<Integer>> all = inner ? starts(lines, region, false) : starts;
        for (int key : starts.keySet()) {
            Set<Integer> column = near(all, key);
            if (near(starts, key).size() >= MIN_COLUMN_LINES && column.size() >= MIN_COLUMN_LINES
                    && column.size() >= COLUMN_LINE_SHARE * lines.size()) {
                return true;
            }
        }
        return false;
    }

    /** @return строки, где кусок начинается на месте {@code key} или соседнем */
    private static Set<Integer> near(Map<Integer, Set<Integer>> starts, int key) {
        Set<Integer> column = new HashSet<>(starts.getOrDefault(key, Set.of()));
        column.addAll(starts.getOrDefault(key - 1, Set.of()));
        column.addAll(starts.getOrDefault(key + 1, Set.of()));
        return column;
    }

    /**
     * @return начала кусков текста не моноширинным шрифтом правее края области больше чем на {@link #INDENT_SIZES}
     *         размера — место (в долях {@link #COLUMN_STEP_SIZES} размера) → номера строк; кусок начинается в начале
     *         строки (если не {@code inner}) или после просвета шире {@link #CELL_GAP_SIZES} размера
     */
    private static Map<Integer, Set<Integer>> starts(List<TextLine> lines, Area region, boolean inner) {
        Map<Integer, Set<Integer>> starts = new HashMap<>();
        for (int index = 0; index < lines.size(); index++) {
            List<Glyph> glyphs = lines.get(index).glyphs();
            for (int at = 0; at < glyphs.size(); at++) {
                Glyph glyph = glyphs.get(at);
                // Текст после знака пункта (одиночный знак {@link #ITEM_MARKS}) — не ячейка (Pro Spring, заметка со
                // списком между линейками); «-» не знак: с него начинаются ячейки («-cp», «-d»).
                boolean afterMarker = inner && at == 1 && ITEM_MARKS.contains(glyphs.getFirst().text().strip());
                boolean start = at == 0 ? !inner : !afterMarker && glyph.area().x0() - glyphs.get(at - 1).area().x1()
                        > CELL_GAP_SIZES * Math.max(glyph.size(), glyphs.get(at - 1).size());
                if (start && !Fonts.isMono(glyph.font()) && glyph.area().x0() - region.x0() > INDENT_SIZES * glyph.size()) {
                    starts.computeIfAbsent(Math.round(glyph.area().x0() / (COLUMN_STEP_SIZES * glyph.size())),
                            key -> new HashSet<>()).add(index);
                }
            }
        }
        return starts;
    }
}
