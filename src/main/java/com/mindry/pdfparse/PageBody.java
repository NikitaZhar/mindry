package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Основной размер страницы (§147): книга бывает свёрстана по частям разным размером (Boyarsky 830: глава 1 — 13,2, главы
 * 2–8 — 15,0, глава 9 — 12,2, глава 10 — 11,8), поэтому основной размер меряется на месте, по странице. Остальные
 * величины вёрстки — доля этого размера из профиля книги ({@link BookProfile#at}); шрифт основного текста — книги
 * (начертание по странице не берётся: на странице целей экзамена Mughal курсива больше, чем прямого).
 * <p>Основной размер страницы — размер, строки которого вместе шире всего: основной текст идёт строками во всю колонку
 * (с кодом в строке), подписи и метки («Click here to view code image», 9,6) — короткие. Часть свёрстана другим размером
 * — это много страниц подряд (глава); участок короче {@link #MIN_RUN} страниц, с одним размером по обе стороны, —
 * страница таблицы или листингов (Mughal: стр. 152–153, 640, 1033–1034, 1415, 1619) — размер соседей.
 */
final class PageBody {

    /** Строк основного размера меньше — страница (рисунок, листинг) основной размер берёт у соседней. */
    private static final int MIN_LINES = 5;
    /** Участок страниц другого размера короче — не другая вёрстка, а страница таблицы или листингов. */
    private static final int MIN_RUN = 3;

    private PageBody() {
    }

    /**
     * @param page страница
     * @return основной размер страницы ({@link TextLine#textSize}): строки не кода этого размера вместе шире всего;
     *         таких строк меньше {@link #MIN_LINES} — пусто
     */
    static Optional<Float> of(PageText page) {
        List<TextLine> text = page.lines().stream().filter(line -> !line.isCode()).toList();
        Map<Float, Double> widths = text.stream().collect(Collectors.groupingBy(TextLine::textSize, TreeMap::new,
                Collectors.summingDouble(line -> line.right() - line.left())));
        return widths.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
                .filter(size -> text.stream().filter(line -> line.textSize() == size).count() >= MIN_LINES);
    }

    /**
     * @param pages    страницы по порядку
     * @param fallback основной размер книги — если ни у одной страницы своего нет
     * @return основной размер каждой страницы ({@link #sizes})
     */
    static List<Float> of(List<PageText> pages, float fallback) {
        return sizes(pages.stream().map(page -> of(page).orElse(null)).toList(), fallback);
    }

    /**
     * @param own      свой основной размер каждой страницы по порядку; нет — {@code null}
     * @param fallback основной размер книги — если ни у одной страницы своего нет
     * @return основной размер каждой страницы: без своего — как у ближайшей предыдущей (у первых — ближайшей следующей);
     *         участок короче {@link #MIN_RUN} страниц с одним размером по обе стороны — размер соседей
     */
    static List<Float> sizes(List<Float> own, float fallback) {
        List<Float> sizes = new ArrayList<>();
        Float last = own.stream().filter(size -> size != null).findFirst().orElse(fallback);
        for (Float size : own) {
            last = size == null ? last : size;
            sizes.add(last);
        }
        int start = 0;
        while (start < sizes.size()) {
            int end = start;
            while (end < sizes.size() && sizes.get(end).equals(sizes.get(start))) {
                end++;
            }
            if (start > 0 && end < sizes.size() && end - start < MIN_RUN
                    && sizes.get(start - 1).equals(sizes.get(end))) {
                for (int index = start; index < end; index++) {
                    sizes.set(index, sizes.get(start - 1));
                }
            }
            start = end;
        }
        return sizes;
    }
}
