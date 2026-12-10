package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Arrays;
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
 * Таблица с нарисованной сеткой — сразу таблицей Markdown ({@link TableText}, §158), прочие — пометкой. Область с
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
            boolean column = hasColumn(lines, region);
            // Найдена только по сетке (§176) — пометкой с картинкой, без сборки: сеткой нарисованы и рисунки (Lauret,
            // рисунки 2.2, 3.8, 4.15 — «канвасы»), собранные в таблицу Markdown, они стали бы мусором без пометки.
            if (column || TableText.hasGrid(group, region, lines.getFirst().glyphs().getFirst().size())) {
                found.add(new Artifact(Artifact.TABLE, region, quote(lines),
                        column ? TableText.markdown(lines, group, region).orElse("") : ""));
            }
        }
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

    /** @return в строках области есть второй столбец (см. описание класса) */
    private static boolean hasColumn(List<TextLine> lines, Area region) {
        if (lines.size() < MIN_COLUMN_LINES) {
            return false;
        }
        Map<Integer, Set<Integer>> starts = new HashMap<>();
        for (int index = 0; index < lines.size(); index++) {
            List<Glyph> glyphs = lines.get(index).glyphs();
            for (int at = 0; at < glyphs.size(); at++) {
                Glyph glyph = glyphs.get(at);
                boolean start = at == 0 || glyph.area().x0() - glyphs.get(at - 1).area().x1()
                        > CELL_GAP_SIZES * Math.max(glyph.size(), glyphs.get(at - 1).size());
                if (start && !Fonts.isMono(glyph.font()) && glyph.area().x0() - region.x0() > INDENT_SIZES * glyph.size()) {
                    starts.computeIfAbsent(Math.round(glyph.area().x0() / (COLUMN_STEP_SIZES * glyph.size())),
                            key -> new HashSet<>()).add(index);
                }
            }
        }
        for (Map.Entry<Integer, Set<Integer>> start : starts.entrySet()) {
            Set<Integer> column = new HashSet<>(start.getValue());
            column.addAll(starts.getOrDefault(start.getKey() - 1, Set.of()));
            column.addAll(starts.getOrDefault(start.getKey() + 1, Set.of()));
            if (column.size() >= MIN_COLUMN_LINES && column.size() >= COLUMN_LINE_SHARE * lines.size()) {
                return true;
            }
        }
        return false;
    }
}
