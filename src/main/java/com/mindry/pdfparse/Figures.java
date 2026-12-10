package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Рисунки страницы (§157): картинки, которые больше значка. Картинка не уже {@link #MIN_WIDTH_SHARE} ширины и не ниже
 * {@link #MIN_HEIGHT_SHARE} высоты страницы — рисунок; меньше — значок (ссылка Boyarsky 830 — 14 × 16 пунктов), больше
 * {@link #BACKGROUND_SHARE} площади страницы — фон или скан страницы. Касающиеся картинки (рисунок кусками) — один
 * рисунок. Рисунок в таблице — часть таблицы ({@link Tables}). Надписи поверх рисунка в текст не идут (в Boyarsky 830 и
 * Mughal их нет — проверено pdfplumber). Проба [pdfplumber]: Boyarsky 830 — 148 рисунков, Mughal — ≈154 (каждая
 * вторая страница — 77), фон — 3 картинки.
 * <p>Схема, нарисованная линиями (§177–§178, {@link #drawn}), — тоже рисунок, если рядом подпись «Figure N» и внутри нет
 * абзацев: рамка без подписи — почти всегда врезка с текстом (Boyarsky, Mughal, Dynowski), её текст остаётся текстом.
 */
final class Figures {

    private static final float MIN_WIDTH_SHARE = 0.15f;
    private static final float MIN_HEIGHT_SHARE = 0.05f;
    private static final float BACKGROUND_SHARE = 0.6f;
    /** Картинки ближе стольких пунктов — один рисунок. */
    private static final float TOUCH = 2;
    /** Цитата пометки — строка не дальше стольких её размеров под рисунком (подпись) или над ним. */
    private static final float QUOTE_DISTANCE_SIZES = 3;
    /** Подпись рисунка: «Figure 2.1», «FIGURE 1-15», «Fig. 3» — как у нынешнего разбора ({@code PdfReader}). */
    private static final Pattern CAPTION = Pattern.compile("^(?:figure|fig\\.)[\\s\\u00A0]*\\d", Pattern.CASE_INSENSITIVE);
    /** Абзац в рамке — столько строк основного стиля страницы ... */
    private static final int PROSE_LINES = 2;
    /** ... каждая не короче этой доли ширины страницы (надписи схемы короткие). */
    private static final float PROSE_WIDTH_SHARE = 0.5f;
    /** Подложка кода — моноширинных букв в области не меньше этой доли. */
    private static final float CODE_SHARE = 0.5f;

    private Figures() {
    }

    /**
     * @param images рамки картинок страницы ({@link MarkReader})
     * @param lines  строки страницы без букв таблиц и рисунков
     * @param tables таблицы страницы ({@link Tables})
     * @param width  ширина видимой страницы
     * @param height высота видимой страницы
     * @return рисунки страницы сверху вниз; цитата — ближайшая строка под рисунком или над ним, иначе пусто
     */
    static List<Artifact> find(List<Area> images, List<TextLine> lines, List<Artifact> tables, float width,
                               float height) {
        List<Area> figures = new ArrayList<>();
        for (Area image : images) {
            if (image.width() < MIN_WIDTH_SHARE * width || image.height() < MIN_HEIGHT_SHARE * height
                    || image.width() * image.height() > BACKGROUND_SHARE * width * height
                    || tables.stream().anyMatch(table -> table.area().touches(image, 0))) {
                continue;
            }
            Area merged = image;
            for (int index = figures.size() - 1; index >= 0; index--) {
                if (figures.get(index).touches(merged, TOUCH)) {
                    merged = merged.union(figures.remove(index));
                }
            }
            figures.add(merged);
        }
        return figures.stream().sorted(Comparator.comparingDouble(Area::top))
                .map(figure -> new Artifact(Artifact.FIGURE, figure, quote(figure, lines))).toList();
    }

    /**
     * Схемы, нарисованные линиями (§178): область касающихся нарисованных путей ({@link Tables#regions}, без фона) не
     * меньше рисунка ({@link #MIN_WIDTH_SHARE}, {@link #MIN_HEIGHT_SHARE}), не задевает таблицы и рисунки страницы, не
     * подложка кода ({@link #CODE_SHARE}), без абзацев ({@link #PROSE_LINES} строк основного стиля страницы не короче
     * {@link #PROSE_WIDTH_SHARE} ширины) и с подписью «Figure N» (не основным стилем страницы) не дальше
     * {@link #QUOTE_DISTANCE_SIZES} её размеров над или под ней. Области с одной подписью — один рисунок. Надписи схемы в текст не идут ({@code BookParser}).
     *
     * @param shapes  нарисованные пути страницы ({@link MarkReader})
     * @param lines   строки страницы без букв таблиц
     * @param taken   таблицы и рисунки-картинки страницы
     * @param width   ширина видимой страницы
     * @param height  высота видимой страницы
     * @return схемы страницы; цитата — подпись
     */
    static List<Artifact> drawn(List<Area> shapes, List<TextLine> lines, List<Artifact> taken, float width, float height) {
        String pageStyle = Edges.pageStyle(lines);
        Map<TextLine, Area> byCaption = new LinkedHashMap<>();
        for (List<Area> group : Tables.regions(shapes, width, height)) {
            Area region = group.stream().reduce(Area::union).orElseThrow();
            if (region.width() < MIN_WIDTH_SHARE * width || region.height() < MIN_HEIGHT_SHARE * height
                    || taken.stream().anyMatch(artifact -> artifact.area().touches(region, 0))) {
                continue;
            }
            List<TextLine> inside = lines.stream().filter(line -> region.contains((line.left() + line.right()) / 2,
                    (line.top() + line.bottom()) / 2)).toList();
            List<Glyph> letters = inside.stream().flatMap(line -> line.glyphs().stream()).toList();
            long mono = letters.stream().filter(glyph -> Fonts.isMono(glyph.font())).count();
            long prose = inside.stream().filter(line -> line.style().equals(pageStyle)
                    && line.right() - line.left() >= PROSE_WIDTH_SHARE * width).count();
            if (!letters.isEmpty() && mono >= CODE_SHARE * letters.size() || prose >= PROSE_LINES) {
                continue;
            }
            caption(region, lines, inside, pageStyle).ifPresent(caption -> byCaption.merge(caption, region, Area::union));
        }
        return byCaption.entrySet().stream()
                .map(entry -> new Artifact(Artifact.FIGURE, entry.getValue(), Tables.quote(List.of(entry.getKey()))))
                .toList();
    }

    /**
     * @return подпись «Figure N» над областью или под ней — не дальше {@link #QUOTE_DISTANCE_SIZES} её размеров, набранная
     *         не основным стилем страницы: строка абзаца «Figure 1.2 shows a call…» (Lauret) — не подпись (так и у
     *         нынешнего разбора — {@code BodyStyle.isCaption})
     */
    private static Optional<TextLine> caption(Area region, List<TextLine> lines, List<TextLine> inside, String pageStyle) {
        return lines.stream().filter(line -> !inside.contains(line) && !line.style().equals(pageStyle)
                && CAPTION.matcher(line.text(Float.POSITIVE_INFINITY).strip()).find()
                && line.right() > region.x0() && line.left() < region.x1()).filter(line -> {
                    float size = line.glyphs().getFirst().size();
                    float gap = line.top() >= region.bottom() ? line.top() - region.bottom()
                            : region.top() >= line.bottom() ? region.top() - line.bottom() : Float.MAX_VALUE;
                    return gap <= QUOTE_DISTANCE_SIZES * size;
                }).findFirst();
    }

    /** @return ближайшая строка под рисунком (подпись) или над ним — не дальше {@link #QUOTE_DISTANCE_SIZES} размеров */
    private static String quote(Area figure, List<TextLine> lines) {
        TextLine best = null;
        float distance = Float.MAX_VALUE;
        for (TextLine line : lines) {
            float gap = line.top() >= figure.bottom() ? line.top() - figure.bottom()
                    : figure.top() >= line.bottom() ? figure.top() - line.bottom() : Float.MAX_VALUE;
            float size = line.glyphs().getFirst().size();
            if (gap <= QUOTE_DISTANCE_SIZES * size && gap < distance && line.right() > figure.x0()
                    && line.left() < figure.x1()) {
                best = line;
                distance = gap;
            }
        }
        return best == null ? "" : Tables.quote(List.of(best));
    }
}
