package com.mindry.pdfparse;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.interactive.action.PDAction;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionGoTo;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitWidthDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageXYZDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Оглавление книги PDF — дерево её закладок (§190) — для выбора части книги пунктом, а не страницами. Закладка ведёт на
 * страницу и, обычно, на высоту на ней ({@code /XYZ} или {@code /FitH} с верхом): часть — от выбранной закладки до
 * следующей того же или более высокого уровня, а на первой и последней странице — по этой высоте ({@link #pages}).
 * Испорченное дерево (ошибка обхода) — оглавления нет: страницы указываются полями, как раньше.
 */
public final class Contents {

    /**
     * Пункт оглавления.
     *
     * @param title    название закладки
     * @param place    куда она ведёт; {@code null} — никуда (только заголовок группы) или на удалённую страницу
     * @param children вложенные закладки
     */
    public record Entry(String title, Place place, List<Entry> children) {
    }

    /**
     * Место закладки.
     *
     * @param page номер страницы, с 1
     * @param top  высота от верха видимой страницы, пункты; {@link #UNKNOWN} — закладка ведёт на страницу целиком
     */
    public record Place(int page, float top) {
    }

    /** Высота места закладки не задана: на странице целиком или страница повёрнута. */
    public static final float UNKNOWN = -1;
    private static final Logger log = LoggerFactory.getLogger(Contents.class);
    /** Глубже закладки не читаются — как у {@link Bookmarks}: больше — испорченное (закольцованное) дерево. */
    private static final int MAX_DEPTH = 16;
    /** {@code getTop()} PDFBox: верх не задан. */
    private static final int UNKNOWN_TOP = -1;
    private static final int FULL_TURN = 360;

    private final List<Entry> entries;
    private final int pageCount;

    private Contents(List<Entry> entries, int pageCount) {
        this.entries = entries;
        this.pageCount = pageCount;
    }

    /**
     * @param pdf содержимое файла
     * @return оглавление; закладок нет или дерево испорчено — пустое
     * @throws IOException если файл не читается
     */
    public static Contents read(byte[] pdf) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            Map<COSDictionary, Integer> numbers = new IdentityHashMap<>();
            for (PDPage page : document.getPages()) {
                numbers.put(page.getCOSObject(), numbers.size() + 1);
            }
            PDDocumentOutline outline = document.getDocumentCatalog().getDocumentOutline();
            List<Entry> entries = List.of();
            if (outline != null) {
                try {
                    entries = children(new Walk(document, numbers, Collections.newSetFromMap(new IdentityHashMap<>())),
                            outline, 1);
                } catch (RuntimeException broken) {
                    log.warn("pdf outline skipped: {}", broken.toString());
                }
            }
            return new Contents(entries, document.getNumberOfPages());
        }
    }

    /** @return закладки верхнего уровня */
    public List<Entry> entries() {
        return entries;
    }

    /**
     * Часть книги по закладке: от её места (у закладки без места — первой вложенной с местом) до места следующей
     * закладки не внутри неё. Следующая на той же или дальней странице с высотой ниже верха — последняя страница её,
     * обрезанная по этой высоте; без высоты или с верха страницы — страница перед ней. Следующей нет — до конца файла.
     *
     * @param path номера закладки на каждом уровне, с 0
     * @return страницы части и высоты, по которым обрезаются первая и последняя
     * @throws IllegalArgumentException если закладки нет или у неё и вложенных нет места — сообщение для пользователя
     */
    public BookParser.Pages pages(List<Integer> path) {
        List<List<Integer>> paths = new ArrayList<>();
        List<Entry> order = new ArrayList<>();
        flatten(entries, List.of(), paths, order);
        int index = paths.indexOf(path);
        if (index < 0) {
            throw new IllegalArgumentException("Пункта оглавления нет — выберите его заново");
        }
        Place start = firstPlace(order.get(index));
        if (start == null) {
            throw new IllegalArgumentException("Закладка не ведёт на страницу — выберите пункт ниже");
        }
        Place end = null;
        for (int next = index + 1; next < order.size() && end == null; next++) {
            List<Integer> other = paths.get(next);
            if (!(other.size() >= path.size() && other.subList(0, path.size()).equals(path))) {
                end = order.get(next).place();
            }
        }
        float startTop = start.top() == UNKNOWN ? 0 : start.top();
        if (end == null || end.page() < start.page()) {
            return new BookParser.Pages(start.page(), end == null ? pageCount : start.page(), startTop, Float.MAX_VALUE);
        }
        // Следующая — с верха страницы (глава с новой страницы) или без высоты: часть кончается страницей перед ней.
        if (end.top() == UNKNOWN || end.top() <= 0 || end.page() == start.page() && end.top() <= startTop) {
            return new BookParser.Pages(start.page(), Math.max(start.page(), end.page() - 1), startTop, Float.MAX_VALUE);
        }
        return new BookParser.Pages(start.page(), end.page(), startTop, end.top());
    }

    private static Place firstPlace(Entry entry) {
        Deque<Entry> pending = new ArrayDeque<>(List.of(entry));
        while (!pending.isEmpty()) {
            Entry next = pending.pollFirst();
            if (next.place() != null) {
                return next.place();
            }
            for (int child = next.children().size() - 1; child >= 0; child--) {
                pending.addFirst(next.children().get(child));
            }
        }
        return null;
    }

    private static void flatten(List<Entry> entries, List<Integer> prefix, List<List<Integer>> paths, List<Entry> order) {
        for (int index = 0; index < entries.size(); index++) {
            List<Integer> path = Stream.concat(prefix.stream(), Stream.of(index)).toList();
            paths.add(path);
            order.add(entries.get(index));
            flatten(entries.get(index).children(), path, paths, order);
        }
    }

    /** Обход закладок: уже пройденная (закольцованное дерево) и всё глубже {@link #MAX_DEPTH} не обходятся. */
    private static List<Entry> children(Walk walk, PDOutlineNode node, int depth) {
        List<Entry> found = new ArrayList<>();
        if (depth > MAX_DEPTH) {
            return found;
        }
        for (PDOutlineItem item : node.children()) {
            if (!walk.seen().add(item.getCOSObject())) {
                break;
            }
            String title = item.getTitle() == null ? "" : item.getTitle().strip();
            found.add(new Entry(title, place(walk, item), children(walk, item, depth + 1)));
        }
        return found;
    }

    /** @return место закладки; страницы нет или закладка испорчена — {@code null} */
    private static Place place(Walk walk, PDOutlineItem item) {
        try {
            PDPage page = item.findDestinationPage(walk.document());
            Integer number = page == null ? null : walk.numbers().get(page.getCOSObject());
            if (number == null) {
                return null;
            }
            return new Place(number, top(walk.document(), item, page));
        } catch (IOException | RuntimeException broken) {
            return null;
        }
    }

    /**
     * @return высота места закладки от верха видимой страницы: у {@code /XYZ} и {@code /FitH} верх задан в координатах
     *         PDF (от низа страницы) — от верха обрезки; не задан, другой вид места или страница повёрнута —
     *         {@link #UNKNOWN}
     */
    private static float top(PDDocument document, PDOutlineItem item, PDPage page) throws IOException {
        PDDestination destination = item.getDestination();
        PDAction action = item.getAction();
        if (destination == null && action instanceof PDActionGoTo goTo) {
            destination = goTo.getDestination();
        }
        if (destination instanceof PDNamedDestination named) {
            destination = document.getDocumentCatalog().findNamedDestinationPage(named);
        }
        int top = UNKNOWN_TOP;
        if (destination instanceof PDPageXYZDestination xyz) {
            top = xyz.getTop();
        } else if (destination instanceof PDPageFitWidthDestination fitWidth) {
            top = fitWidth.getTop();
        }
        if (top == UNKNOWN_TOP || page.getRotation() % FULL_TURN != 0) {
            return UNKNOWN;
        }
        return Math.max(0, page.getCropBox().getUpperRightY() - top);
    }

    /**
     * Обход дерева закладок ({@link #children}).
     *
     * @param document документ
     * @param numbers  страница PDF → её номер с 1
     * @param seen     уже пройденные закладки (по тождеству)
     */
    private record Walk(PDDocument document, Map<COSDictionary, Integer> numbers, Set<COSDictionary> seen) {
    }
}
