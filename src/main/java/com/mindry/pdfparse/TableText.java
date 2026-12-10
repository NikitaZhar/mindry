package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Таблица Markdown из таблицы с нарисованной сеткой (§158; решение владельца 08.12): столбцы — тонкие вертикали внутри
 * области (рамки ячеек Boyarsky 830; ближе размера шрифта — одна граница), строки — тонкие горизонтали. Буквы строки
 * — в ячейку по середине буквы; куски одной ячейки в несколько строк — через пробел, перенос по слогам («Para‐» и
 * «meter») — без знака, дефис слова («floating-point») — остаётся; код — кодом в строке ({@link TextLine#markdown}); первая строка — шапка; «|» экранируется.
 * Без сетки (Mughal — фон и полоса шапки) или с сомнением — пусто, на месте таблицы пометка: пустых ячеек больше
 * {@link #DOUBT_SHARE} или строк, где заполнено не больше одной ячейки, больше {@link #DOUBT_SHARE}.
 * Проба [pdfplumber, эталон — ячейки {@code <table>} epub]: Boyarsky 830 — с сеткой 114 из 126, без сомнения 89, верно 85.
 */
final class TableText {

    /** Линия сетки не толще стольких пунктов. */
    private static final float RULE_WIDTH = 2;
    /** Линия сетки — внутри области дальше стольких пунктов от её края (край области — рамка таблицы). */
    private static final float INSIDE = 2;
    /** Горизонталь сетки — не короче стольких размеров шрифта (подчёркивание слова — не граница строки). */
    private static final float MIN_RULE_SIZES = 3;
    /** Доля пустых ячеек или строк с одной ячейкой, начиная с которой таблица сомнительна. */
    private static final float DOUBT_SHARE = 0.2f;
    /** Пробел в ячейке — столько размеров шрифта: просвет шире полутора таких — пробел (профиля ещё нет). */
    private static final float SPACE_SIZES = 0.15f;
    /** Знаки переноса по слогам: при склейке строк ячейки убираются (дефис слова «-» — нет). */
    private static final String SYLLABLE = "\u2010\u00AD";

    private TableText() {
    }

    /**
     * @param lines  строки области ({@link TextLine#of})
     * @param shapes нарисованные пути области
     * @param region область
     * @return таблица Markdown; нет сетки, меньше двух строк или столбцов, сомнение — пусто
     */
    static Optional<String> markdown(List<TextLine> lines, List<Area> shapes, Area region) {
        if (lines.isEmpty()) {
            return Optional.empty();
        }
        float size = lines.getFirst().glyphs().getFirst().size();
        List<Float> columns = columns(shapes, region, size);
        List<Float> rows = rows(shapes, region, size);
        if (columns.isEmpty() || rows.isEmpty()) {
            return Optional.empty();
        }
        String[][] cells = new String[rows.size() + 1][columns.size() + 1];
        Arrays.stream(cells).forEach(row -> Arrays.fill(row, ""));
        for (TextLine line : lines) {
            int row = index(rows, (line.top() + line.bottom()) / 2);
            for (int column = 0; column <= columns.size(); column++) {
                int at = column;
                List<Glyph> part = line.glyphs().stream()
                        .filter(glyph -> index(columns, (glyph.area().x0() + glyph.area().x1()) / 2) == at).toList();
                if (!part.isEmpty()) {
                    TextLine piece = new TextLine(part, line.spaces(), line.bottom());
                    String text = piece.markdown(SPACE_SIZES * size, piece.style(), piece.textSize()).strip();
                    cells[row][column] = joined(cells[row][column], text);
                }
            }
        }
        List<String[]> filled = Arrays.stream(cells).filter(row -> Arrays.stream(row)
                .anyMatch(cell -> !cell.isEmpty())).toList();
        if (filled.size() < 2 || doubtful(filled)) {
            return Optional.empty();
        }
        List<String> out = new ArrayList<>();
        out.add(row(filled.getFirst()));
        out.add(row(Arrays.stream(filled.getFirst()).map(cell -> "---").toArray(String[]::new)));
        filled.stream().skip(1).forEach(line -> out.add(row(line)));
        return Optional.of(String.join("\n", out));
    }

    /**
     * @param shapes нарисованные пути области
     * @param region область
     * @param size   размер шрифта текста области
     * @return в области нарисована сетка — хотя бы одна внутренняя вертикаль и горизонталь ({@link #markdown}): по ней
     *         таблица находится и без второго столбца обычным шрифтом (§176: столбцы кодом — Boyarsky, таблица 1.1)
     */
    static boolean hasGrid(List<Area> shapes, Area region, float size) {
        return !columns(shapes, region, size).isEmpty() && !rows(shapes, region, size).isEmpty();
    }

    /** @return границы столбцов — тонкие вертикали внутри области */
    private static List<Float> columns(List<Area> shapes, Area region, float size) {
        return borders(shapes.stream().filter(shape -> shape.width() <= RULE_WIDTH
                && shape.height() >= size).map(shape -> (shape.x0() + shape.x1()) / 2)
                .filter(x -> x > region.x0() + INSIDE && x < region.x1() - INSIDE).toList(), size);
    }

    /** @return границы строк — тонкие горизонтали внутри области, не короче {@link #MIN_RULE_SIZES} размеров */
    private static List<Float> rows(List<Area> shapes, Area region, float size) {
        return borders(shapes.stream().filter(shape -> shape.height() <= RULE_WIDTH
                && shape.width() >= MIN_RULE_SIZES * size).map(shape -> (shape.top() + shape.bottom()) / 2)
                .filter(y -> y > region.top() + INSIDE && y < region.bottom() - INSIDE).toList(), size);
    }

    /** @return границы — середины линий, ближе размера шрифта — одна граница */
    private static List<Float> borders(List<Float> positions, float size) {
        List<Float> out = new ArrayList<>();
        for (float position : new TreeSet<>(positions)) {
            if (out.isEmpty() || position - out.getLast() > size) {
                out.add(position);
            }
        }
        return out;
    }

    /** @return номер ячейки — сколько границ левее (выше) {@code position} */
    private static int index(List<Float> borders, float position) {
        return (int) borders.stream().filter(border -> border < position).count();
    }

    /**
     * @return кусок к тексту ячейки: через пробел; перенос по слогам (U+2010, мягкий: «Para‐» и «meter») — без знака и
     *         пробела; дефис слова («floating-» и «point») — остаётся, без пробела
     */
    private static String joined(String cell, String text) {
        if (cell.isEmpty() || text.isEmpty()) {
            return cell + text;
        }
        char last = cell.charAt(cell.length() - 1);
        if (SYLLABLE.indexOf(last) >= 0 && Character.isLowerCase(text.charAt(0))) {
            return cell.substring(0, cell.length() - 1) + text;
        }
        return last == '-' && Character.isLetter(text.charAt(0)) ? cell + text : cell + " " + text;
    }

    /** @return пустых ячеек или строк с одной заполненной ячейкой — больше {@link #DOUBT_SHARE} */
    private static boolean doubtful(List<String[]> rows) {
        long cells = rows.stream().mapToLong(row -> row.length).sum();
        long empty = rows.stream().flatMap(Arrays::stream).filter(String::isEmpty).count();
        long single = rows.stream().filter(row -> Arrays.stream(row).filter(cell -> !cell.isEmpty()).count() <= 1).count();
        return empty > DOUBT_SHARE * cells || single > DOUBT_SHARE * rows.size();
    }

    /** @return строка таблицы Markdown */
    private static String row(String[] cells) {
        return Arrays.stream(cells).map(cell -> cell.replace("|", "\\|"))
                .collect(Collectors.joining(" | ", "| ", " |"));
    }
}
