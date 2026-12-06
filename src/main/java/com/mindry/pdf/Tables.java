package com.mindry.pdf;

import java.util.ArrayList;
import java.util.Comparator;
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

    /** Сколько ячеек должно быть в группе, чтобы считать её таблицей: одиночная рамка — это рамка текста или фон. */
    static final int MIN_CELLS = 4;
    /**
     * Шапка из меньшего числа ячеек (от двух: «Storage service | Supported operations») — таблица, только если под ней
     * строки линейками ({@link #headers}, {@link #extendDown}).
     */
    private static final int MIN_HEADER_CELLS = 2;
    /** Допуск соприкосновения ячеек, пункты. */
    private static final float TOUCH = 2;
    /**
     * Прямоугольник почти во всю высоту страницы (или выше неё) — фон, а не ячейка: у Boyarsky 830 белый фон колонки
     * 0,76 ширины и в десятки раз выше страницы касался ячеек всех таблиц, и таблицей становилась вся страница.
     */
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
    /** Линеек кусками по колонкам у закрытой таблицы: верх, под шапкой, низ. */
    private static final int CLOSED_TABLE_RULES = 3;
    /** Куски одной линейки (по столбцам) на одной высоте с просветом не больше — одна линейка. */
    private static final float RULE_JOIN = 3;
    /**
     * Края сплошных линеек одной таблицы (верхней и нижней, на этой или следующей странице) совпадают не хуже, пункты
     * (§130). Линейки строк, склеенные из кусков по колонкам, у Boyarsky 830 уже на 2 pt с каждой стороны.
     */
    private static final float SPAN_MATCH = 1;

    private Tables() {
    }

    /**
     * Таблица под подписью, нарисованная линейками.
     *
     * @param caption  нижний край строки подписи «Table N»
     * @param segments горизонтальные отрезки страницы (верх = низ)
     * @param stop     верх подписи следующей таблицы ниже этой — линейки с неё и ниже принадлежат другой таблице
     *                 ({@link Float#MAX_VALUE} — подписи ниже нет); без этого две таблицы на странице (Boyarsky 830,
     *                 таблицы 1.3 и 1.4) становились одной вместе с текстом между ними
     * @return область от первой линейки под подписью до последней линейки таблицы или {@code null}, если линеек меньше двух
     */
    static Area underCaption(float caption, List<Area> segments, float pageWidth, float pageHeight, float stop) {
        List<Area> rules = rules(segments, pageWidth).stream()
                .filter(rule -> rule.top() > caption && rule.top() < stop)
                .sorted(Comparator.comparingDouble(Area::top)).toList();
        if (rules.size() < 2) {
            return null;
        }
        Area table = rules.getFirst();
        int columned = pieces(rules.getFirst(), segments) > 1 ? 1 : 0;
        for (Area rule : rules.subList(1, rules.size())) {
            if (rule.top() - table.bottom() > RULE_STEP_SHARE * pageHeight) {
                break;
            }
            // Линейки таблицы с колонками нарисованы кусками по колонкам. Таблица закрыта, когда таких линеек три (верх,
            // под шапкой, низ); сплошная линейка далеко под закрытой таблицей — уже не её (Boyarsky 829, таблица 3.1:
            // под ней абзац и линейка через 69 пт). Незакрытая таблица (Pro Spring 6, таблица 2-2: верх и линейка под
            // шапкой кусками, низ на краю страницы сплошной) и сплошная рамка вплотную (830, таблицы 1.2–1.3) — её край.
            if (columned >= CLOSED_TABLE_RULES && pieces(rule, segments) == 1 && rule.top() - table.bottom() > RULE_JOIN) {
                break;
            }
            columned += pieces(rule, segments) > 1 ? 1 : 0;
            table = table.union(rule);
        }
        return table.height() > 0 ? table : null;
    }

    /**
     * Таблица под подписью, не закрытая на этой странице (§130): под подписью есть линейка, а ниже неё нет линейки той же
     * ширины — тело таблицы продолжается на следующей странице без подписи (Boyarsky 830, таблицы 1.2, 9.2, 9.7, 9.14:
     * подпись и верхняя линейка внизу страницы, строки — вверху следующей до линейки той же ширины).
     *
     * @param caption  нижний край строки подписи «Table N»
     * @param segments горизонтальные отрезки страницы (верх = низ)
     * @param stop     верх подписи следующей таблицы ниже этой ({@link Float#MAX_VALUE} — подписи ниже нет)
     * @return верхняя линейка незакрытой таблицы или {@code null} — линейки под подписью нет или таблица закрыта
     */
    static Area openUnderCaption(float caption, List<Area> segments, float pageWidth, float stop) {
        List<Area> rules = rules(segments, pageWidth).stream()
                .filter(rule -> rule.top() > caption && rule.top() < stop)
                .sorted(Comparator.comparingDouble(Area::top)).toList();
        if (rules.isEmpty()) {
            return null;
        }
        Area top = rules.getFirst();
        return rules.stream().skip(1).anyMatch(rule -> sameSpan(rule, top, segments)) ? null : top;
    }

    /**
     * Нижняя линейка таблицы, начатой на прошлой странице (§130): первая сплошная линейка той же ширины, что верхняя
     * линейка таблицы, выше подписи следующей таблицы на этой странице. Линейка строк из кусков по колонкам (под шапкой)
     * — не нижняя.
     *
     * @param open     верхняя линейка таблицы на прошлой странице ({@link #openUnderCaption})
     * @param segments горизонтальные отрезки этой страницы
     * @param stop     верх первой подписи таблицы на этой странице ({@link Float#MAX_VALUE} — подписи нет)
     * @return линейка или {@code null} — таблица на этой странице не продолжается
     */
    static Area closing(Area open, List<Area> segments, float pageWidth, float stop) {
        return rules(segments, pageWidth).stream()
                .filter(rule -> rule.top() < stop && sameSpan(rule, open, segments))
                .min(Comparator.comparingDouble(Area::top)).orElse(null);
    }

    /** @return линейка сплошная (не из кусков по колонкам) и её края — края {@code other} */
    private static boolean sameSpan(Area rule, Area other, List<Area> segments) {
        return pieces(rule, segments) == 1
                && Math.abs(rule.x0() - other.x0()) <= SPAN_MATCH && Math.abs(rule.x1() - other.x1()) <= SPAN_MATCH;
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
                .sorted(Comparator.comparingDouble(Area::top)).toList();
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
     * @param inside    буквы внутри области
     * @param captioned у области подпись «Table N» — это таблица, даже если в ней больше половины кода (Boyarsky 829:
     *                  таблица 1.7 «Wrapper classes» — столбцы кода; 830: таблицы опций {@code javac}, {@code java})
     * @return в области хватает текста и это не листинг кода (или таблица с подписью)
     */
    static boolean isTable(List<Glyph> inside, boolean captioned) {
        List<Glyph> visible = inside.stream().filter(glyph -> !glyph.text().isBlank()).toList();
        long mono = visible.stream().filter(glyph -> PdfMarkdown.isMono(glyph.font())).count();
        return visible.size() >= MIN_GLYPHS && (captioned || mono < CODE_SHARE * visible.size());
    }

    /** @return из скольких отрезков сложена линейка (куски по колонкам таблицы) */
    private static long pieces(Area rule, List<Area> segments) {
        return segments.stream().filter(segment -> Math.abs(segment.top() - rule.top()) < RULE_JOIN / 2
                && segment.x0() >= rule.x0() - RULE_JOIN && segment.x1() <= rule.x1() + RULE_JOIN).count();
    }

    /** Куски одной линейки — в одну; остаются линейки не уже доли страницы. */
    private static List<Area> rules(List<Area> segments, float pageWidth) {
        List<Area> sorted = new ArrayList<>(segments);
        sorted.sort(Comparator.comparingDouble((Area segment) -> Math.round(segment.top()))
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

    /**
     * Меньше {@link #MIN_CELLS} ячеек — таблица, только если над ней подпись «Table N» (Mughal: таблица 2.3 «Reserved
     * Keywords Not Currently in Use» — одна строка в одном прямоугольнике).
     *
     * @return группы соприкасающихся прямоугольников из 1–{@code MIN_CELLS - 1} ячеек
     */
    static List<Area> few(List<Area> rectangles, float pageWidth, float pageHeight) {
        return groups(rectangles, pageWidth, pageHeight, 1, MIN_CELLS - 1);
    }

    /** @return группы соприкасающихся прямоугольников (без фона во всю страницу) из {@code min}–{@code max} ячеек */
    private static List<Area> groups(List<Area> rectangles, float pageWidth, float pageHeight, int min, int max) {
        List<Area> boxes = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (Area cell : rectangles) {
            if (cell.height() > BACKGROUND_SHARE * pageHeight) {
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
