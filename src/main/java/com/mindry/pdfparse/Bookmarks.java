package com.mindry.pdfparse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Закладки PDF (оглавление-закладки издательства) по страницам — опора уровней заголовков: вложенность в них записана
 * явно и от оформления книги не зависит (решение владельца 30.11). Перенесено из {@code PdfReader} (§141).
 */
public final class Bookmarks {

    private static final Logger log = LoggerFactory.getLogger(Bookmarks.class);
    /** Глубже закладки не читаются: в книгах до 5, больше — испорченное (закольцованное) дерево. */
    private static final int MAX_BOOKMARK_DEPTH = 16;
    /** Название закладки главы: «Chapter 2 Operators», «Chapter 1: Building Blocks», «1. Pattern Matching …». */
    private static final Pattern CHAPTER_TITLE = Pattern.compile("^(?i:chapter\\s*)?\\d+\\s*[.:]?\\s");
    /** Глубина глав — та, где закладок-глав ({@link #CHAPTER_TITLE}) не меньше стольких. */
    private static final int MIN_CHAPTERS = 2;

    /**
     * Закладки PDF (оглавление-закладки издательства) по страницам, на которые они ведут; глубина — от 1. Номера
     * страниц собираются один раз (страница → номер), а не поиском по списку страниц для каждой закладки. Испорченное
     * дерево закладок не мешает читать страницы: ошибка обхода — фрагмент без закладок (уровни по размеру шрифта).
     *
     * @param document открытый файл PDF
     * @return номер страницы (с 1) → закладки на ней по порядку дерева
     */
    public static Map<Integer, List<Bookmark>> read(PDDocument document) {
        Map<Integer, List<Bookmark>> pages = new HashMap<>();
        PDDocumentOutline outline = document.getDocumentCatalog().getDocumentOutline();
        if (outline == null) {
            return pages;
        }
        Map<COSDictionary, Integer> numbers = new IdentityHashMap<>();
        for (PDPage page : document.getPages()) {
            numbers.put(page.getCOSObject(), numbers.size() + 1);
        }
        try {
            collectBookmarks(new BookmarkWalk(document, numbers, Collections.newSetFromMap(new IdentityHashMap<>()), pages),
                    outline, 1);
        } catch (RuntimeException broken) {
            log.warn("pdf outline skipped: {}", broken.toString());
            pages.clear();
        }
        return fromChapters(pages);
    }

    /**
     * Глубина закладок — от глав (решение владельца 01.12: первый уровень — глава): глава — 1, раздел — 2 и т. д., что
     * выше глав (часть книги, Mughal «Part I») — тоже 1. Глубина глав — самая верхняя, где хотя бы {@link #MIN_CHAPTERS}
     * закладок названы как глава; таких нет — глубины как в PDF. Глава на другой глубине (Lauret: глава 1 — вне частей)
     * — тоже 1, её разделы — от неё. Так уровни заголовков одной книги одинаковы при любом
     * диапазоне страниц: фрагмент из середины главы начинается с {@code ##}, а не с {@code #}.
     *
     * @param pages номер страницы → закладки с глубиной от верхнего уровня PDF
     * @return то же с глубиной от глав
     */
    static Map<Integer, List<Bookmark>> fromChapters(Map<Integer, List<Bookmark>> pages) {
        Map<Integer, Integer> chapters = new HashMap<>();
        pages.values().forEach(marks -> marks.stream().filter(mark -> CHAPTER_TITLE.matcher(mark.title()).find())
                .forEach(mark -> chapters.merge(mark.depth(), 1, Integer::sum)));
        int chapter = chapters.entrySet().stream().filter(entry -> entry.getValue() >= MIN_CHAPTERS)
                .mapToInt(Map.Entry::getKey).min().orElse(1);
        // Глубина — от ближайшей главы выше: глава бывает выше общей глубины глав (Lauret: глава 1 — на верхнем уровне,
        // остальные — внутри «Part»). Закладка не глубже текущей главы и сама не глава (часть, приложение) — снова от
        // общей глубины глав. Закладка с номером глубже глав — раздел (Mughal: «1 Pattern Matching…» внутри главы).
        Map<Integer, List<Bookmark>> shifted = new HashMap<>();
        int current = chapter;
        for (Integer page : pages.keySet().stream().sorted().toList()) {
            List<Bookmark> marks = new ArrayList<>();
            for (Bookmark mark : pages.get(page)) {
                if (CHAPTER_TITLE.matcher(mark.title()).find() && mark.depth() <= chapter) {
                    current = mark.depth();
                } else if (mark.depth() <= current) {
                    current = chapter;
                }
                marks.add(new Bookmark(mark.title(), Math.max(1, mark.depth() - current + 1)));
            }
            shifted.put(page, marks);
        }
        return shifted;
    }

    /**
     * Обход дерева закладок. Закладка без страницы (ведёт на действие, а не на место, на удалённую страницу или
     * испорчена — ошибка при поиске её страницы) пропускается одна. Закладка, уже пройденная (закольцованное дерево), и всё глубже
     * {@link #MAX_BOOKMARK_DEPTH} не обходятся.
     */
    private static void collectBookmarks(BookmarkWalk walk, PDOutlineNode node, int depth) {
        if (depth > MAX_BOOKMARK_DEPTH) {
            return;
        }
        for (PDOutlineItem item : node.children()) {
            if (!walk.seen().add(item.getCOSObject())) {
                return;
            }
            Integer number;
            try {
                PDPage target = item.findDestinationPage(walk.document());
                number = target == null ? null : walk.numbers().get(target.getCOSObject());
            } catch (IOException | RuntimeException broken) {
                number = null;
            }
            if (number != null && item.getTitle() != null) {
                walk.pages().computeIfAbsent(number, page -> new ArrayList<>()).add(new Bookmark(item.getTitle().strip(), depth));
            }
            collectBookmarks(walk, item, depth + 1);
        }
    }

    /**
     * Обход дерева закладок ({@link #collectBookmarks}).
     *
     * @param document документ
     * @param numbers  страница PDF → её номер с 1
     * @param seen     уже пройденные закладки (по тождеству)
     * @param pages    результат: номер страницы → её закладки
     */
    private record BookmarkWalk(PDDocument document, Map<COSDictionary, Integer> numbers, Set<COSDictionary> seen,
                                Map<Integer, List<Bookmark>> pages) {
    }

    private Bookmarks() {
    }
}
