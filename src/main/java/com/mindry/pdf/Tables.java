package com.mindry.pdf;

import java.util.ArrayList;
import java.util.List;

/**
 * Таблицы страницы. Два способа рисовать таблицы в книгах:
 * <ul>
 *   <li>рамки или заливка ячеек прямоугольниками — группа соприкасающихся прямоугольников ({@link #find});</li>
 *   <li>только горизонтальные линейки (сверху, под шапкой, снизу) под подписью «Table N» — от первой линейки
 *   под подписью до последней ({@link #underCaption}).</li>
 * </ul>
 * Залитая шапка и строки под ней линейками (Pluta, таблица 2-1) — оба способа сразу: таблица по прямоугольникам шапки
 * продолжается вниз по линейкам ({@link #extendDown}).
 * Область — таблица, если в ней хватает текста и это не листинг кода ({@link #isTable}). Без PDF — проверяется тестом.
 */
final class Tables {

    /** Сколько ячеек должно быть в группе, чтобы считать её таблицей: одиночная рамка — это врезка или фон. */
    static final int MIN_CELLS = 4;
    /**
     * Шапка из меньшего числа ячеек (от двух: «Storage service | Supported operations») — таблица, только если под ней
     * строки линейками ({@link #headers}, {@link #extendDown}).
     */
    private static final int MIN_HEADER_CELLS = 2;
    /** Допуск соприкосновения ячеек, пункты. */
    private static final float TOUCH = 2;
    /** Прямоугольник почти во всю страницу — фон, а не ячейка. */
    private static final float BACKGROUND_SHARE = 0.9f;

    /** Букв в таблице должно быть хотя бы столько: меньше — рамка вокруг значка или буквы, не таблица. */
    static final int MIN_GLYPHS = 20;
    /** Доля моноширинных букв, начиная с которой область рамок — листинг кода в рамке, а не таблица. */
    private static final double CODE_SHARE = 0.5;
    /** Линейка таблицы — не уже этой доли ширины страницы. */
    private static final float RULE_SHARE = 0.3f;
    /** Следующая линейка той же таблицы — не дальше этой доли высоты страницы. */
    private static final float RULE_STEP_SHARE = 0.6f;
    /**
     * Строка таблицы под шапкой — не выше этой доли высоты страницы: следующая линейка дальше — уже не эта таблица
     * (у Pluta строки до 70 пт при высоте страницы 657 — около 0,11).
     */
    private static final float ROW_STEP_SHARE = 0.2f;
    /** Куски одной линейки (по столбцам) на одной высоте с просветом не больше — одна линейка. */
    private static final float RULE_JOIN = 3;

    private Tables() {
    }

    /**
     * Таблица под подписью, нарисованная линейками.
     *
     * @param caption  нижний край строки подписи «Table N»
     * @param segments горизонтальные отрезки страницы (верх = низ)
     * @return область от первой линейки под подписью до последней линейки таблицы или {@code null}, если линеек меньше двух
     */
    static Area underCaption(float caption, List<Area> segments, float pageWidth, float pageHeight) {
        List<Area> rules = rules(segments, pageWidth).stream().filter(rule -> rule.top() > caption)
                .sorted(java.util.Comparator.comparingDouble(Area::top)).toList();
        if (rules.size() < 2) {
            return null;
        }
        Area table = rules.getFirst();
        for (Area rule : rules.subList(1, rules.size())) {
            if (rule.top() - table.bottom() > RULE_STEP_SHARE * pageHeight) {
                break;
            }
            table = table.union(rule);
        }
        return table.height() > 0 ? table : null;
    }

    /**
     * Таблица, найденная по прямоугольникам (часто это только залитая шапка), — вместе со строками под ней,
     * разделёнными линейками: от таблицы вниз по линейкам, которые перекрывают её по ширине, пока следующая не дальше
     * {@link #ROW_STEP_SHARE} высоты страницы и выше {@code stop}. Продолжается, только если линейка идёт от самого низа
     * таблицы (низ шапки) — чужие линейки ниже таблицы в рамках не захватываются. Продолжение таблицы на следующей
     * странице (шапка повторена, подписи нет) находится так же.
     *
     * @param table    таблица по прямоугольникам
     * @param segments горизонтальные отрезки страницы
     * @param stop     верх подписи следующей таблицы ниже этой — линейки с неё и ниже принадлежат другой таблице
     *                 ({@link Float#MAX_VALUE} — подписи ниже нет)
     * @return таблица со строками под шапкой; без линеек под ней — она же
     */
    static Area extendDown(Area table, List<Area> segments, float pageWidth, float pageHeight, float stop) {
        List<Area> below = rules(segments, pageWidth).stream()
                .filter(rule -> rule.top() >= table.top() && rule.top() < stop)
                .filter(rule -> rule.x0() < table.x1() && rule.x1() > table.x0())
                .sorted(java.util.Comparator.comparingDouble(Area::top)).toList();
        if (below.stream().noneMatch(rule -> Math.abs(rule.top() - table.bottom()) <= TOUCH)) {
            return table;
        }
        Area extended = table;
        for (Area rule : below) {
            if (rule.top() - extended.bottom() > ROW_STEP_SHARE * pageHeight) {
                break;
            }
            extended = extended.union(rule);
        }
        return extended;
    }

    /**
     * @param inside буквы внутри области
     * @return в области хватает текста и это не листинг кода
     */
    static boolean isTable(List<Glyph> inside) {
        List<Glyph> visible = inside.stream().filter(glyph -> !glyph.text().isBlank()).toList();
        long mono = visible.stream().filter(glyph -> PdfMarkdown.isMono(glyph.font())).count();
        return visible.size() >= MIN_GLYPHS && mono < CODE_SHARE * visible.size();
    }

    /** Куски одной линейки — в одну; остаются линейки не уже доли страницы. */
    private static List<Area> rules(List<Area> segments, float pageWidth) {
        List<Area> sorted = new ArrayList<>(segments);
        sorted.sort(java.util.Comparator.comparingDouble((Area segment) -> Math.round(segment.top()))
                .thenComparingDouble(Area::x0));
        List<Area> merged = new ArrayList<>();
        for (Area segment : sorted) {
            if (!merged.isEmpty() && Math.abs(merged.getLast().top() - segment.top()) < RULE_JOIN / 2
                    && segment.x0() - merged.getLast().x1() <= RULE_JOIN) {
                merged.set(merged.size() - 1, merged.getLast().union(segment));
            } else {
                merged.add(segment);
            }
        }
        return merged.stream().filter(rule -> rule.width() > RULE_SHARE * pageWidth).toList();
    }

    /**
     * @param rectangles прямоугольники, нарисованные на странице
     * @param pageWidth  ширина страницы
     * @param pageHeight высота страницы
     * @return области таблиц
     */
    static List<Area> find(List<Area> rectangles, float pageWidth, float pageHeight) {
        return groups(rectangles, pageWidth, pageHeight, MIN_CELLS, Integer.MAX_VALUE);
    }

    /**
     * Залитые шапки из 2–3 ячеек — таблица, если {@link #extendDown} находит под ними строки линейками (продолжение
     * таблицы на следующей странице без подписи: Pluta, таблица 2-4 на странице 99 книги).
     *
     * @return группы соприкасающихся прямоугольников из {@link #MIN_HEADER_CELLS}–{@code MIN_CELLS - 1} ячеек
     */
    static List<Area> headers(List<Area> rectangles, float pageWidth, float pageHeight) {
        return groups(rectangles, pageWidth, pageHeight, MIN_HEADER_CELLS, MIN_CELLS - 1);
    }

    /** @return группы соприкасающихся прямоугольников (без фона во всю страницу) из {@code min}–{@code max} ячеек */
    private static List<Area> groups(List<Area> rectangles, float pageWidth, float pageHeight, int min, int max) {
        List<Area> boxes = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (Area cell : rectangles) {
            if (cell.width() > BACKGROUND_SHARE * pageWidth && cell.height() > BACKGROUND_SHARE * pageHeight) {
                continue;
            }
            Area merged = cell;
            int count = 1;
            boolean grew = true;
            while (grew) {
                grew = false;
                for (int index = boxes.size() - 1; index >= 0; index--) {
                    if (boxes.get(index).touches(merged, TOUCH)) {
                        merged = merged.union(boxes.remove(index));
                        count += counts.remove(index);
                        grew = true;
                    }
                }
            }
            boxes.add(merged);
            counts.add(count);
        }
        List<Area> tables = new ArrayList<>();
        for (int index = 0; index < boxes.size(); index++) {
            if (counts.get(index) >= min && counts.get(index) <= max) {
                tables.add(boxes.get(index));
            }
        }
        return tables;
    }
}
