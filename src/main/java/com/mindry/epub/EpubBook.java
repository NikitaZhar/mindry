package com.mindry.epub;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.parser.Parser;

/**
 * Книга EPUB (§190): zip-архив ({@code java.util.zip}) с описанием книги {@code .opf} — список файлов (manifest) и
 * порядок глав (spine), оглавлением — {@code nav.xhtml} (EPUB 3) или {@code toc.ncx} (EPUB 2, Boyarsky 830), главами
 * XHTML, таблицами стилей и картинками. Текстовые файлы читаются один раз при открытии, картинки — только нужные
 * фрагменту. Фрагмент — пункт оглавления со всем под ним: от его якоря до якоря следующего пункта того же или более
 * высокого уровня, через один или несколько файлов глав (HTML режется jsoup).
 * <p>Постраничный epub — каждая страница картинкой с невидимым текстом поверх (Sharma: собран из PDF) — не читается:
 * вёрстка объявлена фиксированной ({@code rendition:layout = pre-paginated}) или в главах нет ни абзаца, ни заголовка,
 * ни пункта, ни блока кода.
 */
public final class EpubBook {

    /**
     * Пункт оглавления.
     *
     * @param title    название, как в оглавлении
     * @param target   место в книге; {@code null} — пункт без ссылки (только заголовок группы)
     * @param children вложенные пункты
     */
    public record Entry(String title, Target target, List<Entry> children) {
    }

    /**
     * Место в книге.
     *
     * @param path   файл главы — путь в архиве
     * @param anchor {@code id} элемента в нём; {@code null} — начало файла
     */
    public record Target(String path, String anchor) {
    }

    /**
     * Картинка фрагмента.
     *
     * @param type тип файла из описания книги ({@code image/jpeg}); нет в описании — {@code application/octet-stream}
     * @param data содержимое
     */
    public record Picture(String type, byte[] data) {
    }

    /**
     * Фрагмент: HTML обычной разметкой ({@link EpubHtml}) и его картинки; N-я — по ссылке {@code figure:N}.
     *
     * @param title название пункта, как в оглавлении; может быть пустым
     */
    public record Fragment(String title, String html, List<Picture> pictures) {
    }

    /** Начало адреса картинки во фрагменте — как у разбора PDF ({@code BookParser.FIGURE_LINK}). */
    public static final String FIGURE_LINK = "figure:";
    private static final String CONTAINER = "META-INF/container.xml";
    private static final Set<String> TEXT_FILES = Set.of("opf", "ncx", "xhtml", "html", "htm", "xml", "css");
    private static final String TEXT_TAGS = "p, h1, h2, h3, h4, h5, h6, li, pre";
    private static final String FIXED_LAYOUT = "pre-paginated";
    private static final String UNKNOWN_TYPE = "application/octet-stream";
    /** Больше знаков в файле пункта — это уже его текст, а не титул части ({@link #isPart}); у Mughal — около 50. */
    private static final int MAX_TITLE_PAGE_CHARS = 1000;
    /**
     * Пустой элемент XHTML, записанный как XML ({@code <a id="x"/>}, {@code <span/>}): разбор HTML считает его
     * открытым, и следующий текст попал бы внутрь — пишется парой {@code <a id="x"></a>}. Пустые элементы HTML
     * ({@code br}, {@code img} …) остаются как есть.
     */
    private static final Pattern SELF_CLOSING = Pattern.compile(
            "<(?!(?:br|hr|img|input|meta|link|col|area|base|wbr|source|param|embed|track)\\b)([a-zA-Z][\\w:-]*)(\\s[^<>]*?)?\\s*/>");

    private final byte[] epub;
    private final Map<String, String> texts;
    private final Set<String> files;
    private final Map<String, String> types;
    private final List<String> spine;
    private final List<Entry> contents;
    private final EpubStyles styles;

    private EpubBook(byte[] epub, Map<String, String> texts, Set<String> files, Description description) {
        this.epub = epub;
        this.texts = texts;
        this.files = files;
        this.types = description.types();
        this.spine = description.spine();
        this.contents = description.contents();
        this.styles = new EpubStyles(texts.entrySet().stream().filter(entry -> entry.getKey().endsWith(".css"))
                .map(Map.Entry::getValue).toList());
    }

    /** Описание книги из {@code .opf}: типы файлов, порядок глав, оглавление. */
    private record Description(Map<String, String> types, List<String> spine, List<Entry> contents) {
    }

    /**
     * @param epub содержимое файла
     * @return книга с оглавлением
     * @throws IOException              если архив не читается
     * @throws IllegalArgumentException если это не epub, он постраничный или без оглавления — сообщение для
     *                                  пользователя
     */
    public static EpubBook read(byte[] epub) throws IOException {
        Set<String> files = new HashSet<>();
        Map<String, String> texts = new HashMap<>();
        entries(epub, name -> {
            files.add(name);
            return TEXT_FILES.contains(extension(name));
        }).forEach((name, data) -> texts.put(name, new String(data, StandardCharsets.UTF_8)));
        String container = texts.get(CONTAINER);
        Element rootFile = container == null ? null : xml(container).selectFirst("rootfile[full-path]");
        if (rootFile == null || !texts.containsKey(rootFile.attr("full-path"))) {
            throw new IllegalArgumentException("Файл не EPUB: нет описания книги (" + CONTAINER + ")");
        }
        String opfPath = rootFile.attr("full-path");
        Document opf = xml(texts.get(opfPath));
        if (named(opf, "meta").anyMatch(meta -> "rendition:layout".equals(meta.attr("property"))
                && FIXED_LAYOUT.equals(meta.text().strip()))) {
            throw paged();
        }
        Description description = describe(opf, opfPath, texts);
        boolean hasText = description.spine().stream().map(texts::get)
                .anyMatch(html -> html != null && !Jsoup.parse(html).body().select(TEXT_TAGS).isEmpty());
        if (!hasText) {
            throw paged();
        }
        if (description.contents().isEmpty()) {
            throw new IllegalArgumentException("В EPUB нет оглавления");
        }
        return new EpubBook(epub, texts, files, description);
    }

    private static IllegalArgumentException paged() {
        return new IllegalArgumentException("EPUB постраничный (картинки страниц, собран из PDF) — загрузите PDF");
    }

    /**
     * Часть книги — группа глав (§232): вложенные пункты лежат в других файлах, чем она, а у самой — только титул. У главы
     * вложенные — её разделы: места в том же файле.
     *
     * @param entry пункт оглавления этой книги
     */
    public boolean isPart(Entry entry) {
        Target own = entry.target();
        List<Target> below = entry.children().stream().map(Entry::target).toList();
        if (below.isEmpty() || below.stream().anyMatch(target -> target == null || own != null && target.path().equals(own.path()))) {
            return false;
        }
        if (own == null) {
            return below.stream().map(Target::path).distinct().count() > 1;
        }
        String html = texts.get(own.path());
        return html == null || parse(html).text().length() <= MAX_TITLE_PAGE_CHARS;
    }

    /** @return название ближайшей части ({@link #isPart}), в которой лежит пункт; пусто — он не в части */
    public Optional<String> partOf(List<Integer> path) {
        String part = null;
        List<Entry> level = contents;
        for (int index : path.subList(0, path.size() - 1)) {
            if (index >= level.size()) {
                return Optional.empty();
            }
            Entry entry = level.get(index);
            if (isPart(entry)) {
                part = entry.title();
            }
            level = entry.children();
        }
        return Optional.ofNullable(part);
    }

    /** @return тело файла книги */
    private static Element parse(String html) {
        return Jsoup.parse(SELF_CLOSING.matcher(html).replaceAll("<$1$2></$1>")).body();
    }

    /** @return пункты оглавления верхнего уровня */
    public List<Entry> contents() {
        return contents;
    }

    /**
     * @param path номера пункта на каждом уровне оглавления, с 0: {@code [3, 1]} — второй пункт четвёртого
     * @return текст пункта со всем под ним
     * @throws IOException              если картинки не читаются
     * @throws IllegalArgumentException если пункта нет или у него нет своего текста — сообщение для пользователя
     */
    public Fragment fragment(List<Integer> path) throws IOException {
        List<List<Integer>> paths = new ArrayList<>();
        List<Entry> order = new ArrayList<>();
        flatten(contents, List.of(), paths, order);
        int index = paths.indexOf(path);
        if (index < 0) {
            throw new IllegalArgumentException("Пункта оглавления нет — выберите его заново");
        }
        String title = order.get(index).title();
        Target start = firstTarget(order.get(index));
        if (start == null) {
            throw new IllegalArgumentException("У пункта «" + title + "» нет места в книге — выберите пункт ниже");
        }
        Target end = null;
        for (int next = index + 1; next < order.size() && end == null; next++) {
            if (!startsWith(paths.get(next), path)) {
                end = order.get(next).target();
            }
        }
        int first = spine.indexOf(start.path());
        if (first < 0) {
            throw new IllegalArgumentException("Пункт «" + title + "» ведёт за пределы глав книги");
        }
        int last = spine.size() - 1;
        String endAnchor = null;
        int endFile = end == null ? -1 : spine.indexOf(end.path());
        if (endFile >= first) {
            last = end.anchor() == null ? endFile - 1 : endFile;
            endAnchor = end.anchor();
        } else if (end != null) {
            last = first;   // следующий пункт — раньше в порядке глав: только файл самого пункта
        }
        Map<String, Integer> numbers = new LinkedHashMap<>();
        Element out = Document.createShell("").body();
        for (int file = first; file <= last; file++) {
            String html = texts.get(spine.get(file));
            if (html == null) {
                continue;
            }
            Element body = parse(html);
            if (file == first && start.anchor() != null) {
                cutBefore(body, start.anchor());
            }
            if (file == last && endAnchor != null) {
                cutFrom(body, endAnchor);
            }
            String directory = directory(spine.get(file));
            EpubHtml.normalize(body, styles, source -> picture(resolve(directory, source), numbers));
            new ArrayList<>(body.childNodes()).forEach(out::appendChild);
        }
        if (out.text().isBlank() && out.select("img").isEmpty()) {
            throw new IllegalArgumentException("У пункта «" + title + "» нет своего текста — выберите пункт ниже");
        }
        EpubHtml.shiftHeadings(out);
        Map<String, byte[]> data = entries(epub, numbers::containsKey);
        List<Picture> pictures = numbers.keySet().stream()
                .map(name -> new Picture(types.getOrDefault(name, UNKNOWN_TYPE), data.get(name))).toList();
        return new Fragment(title, out.html(), pictures);
    }

    /** @return адрес картинки во фрагменте ({@code figure:N}, по порядку первого появления); файла нет — {@code null} */
    private String picture(String name, Map<String, Integer> numbers) {
        if (name == null || !files.contains(name)) {
            return null;
        }
        return FIGURE_LINK + numbers.computeIfAbsent(name, key -> numbers.size() + 1);
    }

    /** Убирает всё до блока с якорем: якорь на элементе внутри строки — место его блока (заголовок целиком). */
    private static void cutBefore(Element body, String anchor) {
        Element block = blockOf(body.getElementById(anchor), body);
        for (Element node = block; node != null && node != body; node = node.parent()) {
            while (node.previousSibling() != null) {
                node.previousSibling().remove();
            }
        }
    }

    /** Убирает блок с якорем и всё после него. */
    private static void cutFrom(Element body, String anchor) {
        Element block = blockOf(body.getElementById(anchor), body);
        if (block == null) {
            return;
        }
        for (Element node = block; node != null && node != body; node = node.parent()) {
            while (node.nextSibling() != null) {
                node.nextSibling().remove();
            }
        }
        block.remove();
    }

    /** @return блок, в котором стоит элемент; элемента нет — {@code null} (файл не режется) */
    private static Element blockOf(Element element, Element body) {
        Element block = element;
        while (block != null && block.parent() != null && block.parent() != body && EpubHtml.isInline(block)) {
            block = block.parent();
        }
        return block;
    }

    private static Target firstTarget(Entry entry) {
        Deque<Entry> pending = new ArrayDeque<>(List.of(entry));
        while (!pending.isEmpty()) {
            Entry next = pending.pollFirst();
            if (next.target() != null) {
                return next.target();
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

    private static boolean startsWith(List<Integer> path, List<Integer> prefix) {
        return path.size() >= prefix.size() && path.subList(0, prefix.size()).equals(prefix);
    }

    /** Описание книги: типы файлов и порядок глав из manifest и spine, оглавление — nav (EPUB 3) или ncx (EPUB 2). */
    private static Description describe(Document opf, String opfPath, Map<String, String> texts) {
        String base = directory(opfPath);
        Map<String, String> paths = new HashMap<>();
        Map<String, String> types = new HashMap<>();
        String nav = null;
        for (Element item : named(opf, "item").toList()) {
            String path = resolve(base, item.attr("href"));
            paths.put(item.attr("id"), path);
            types.put(path, item.attr("media-type"));
            if (List.of(item.attr("properties").split("\\s+")).contains("nav")) {
                nav = path;
            }
        }
        String navPath = nav;
        List<String> spine = named(opf, "itemref").map(ref -> paths.get(ref.attr("idref")))
                .filter(path -> path != null && !path.equals(navPath)).toList();
        List<Entry> contents = List.of();
        if (nav != null && texts.containsKey(nav)) {
            contents = navContents(xml(texts.get(nav)), directory(nav));
        }
        Element spineElement = named(opf, "spine").findFirst().orElse(null);
        String ncx = spineElement == null ? null : paths.get(spineElement.attr("toc"));
        if (contents.isEmpty() && ncx != null && texts.containsKey(ncx)) {
            contents = ncxContents(xml(texts.get(ncx)), directory(ncx));
        }
        return new Description(types, spine, contents);
    }

    /** Оглавление EPUB 3: {@code <nav epub:type="toc">} — вложенные {@code ol > li > a}. */
    private static List<Entry> navContents(Document nav, String base) {
        Element toc = named(nav, "nav").filter(element -> element.attr("epub:type").contains("toc")).findFirst()
                .orElse(named(nav, "nav").findFirst().orElse(null));
        Element list = toc == null ? null : named(toc, "ol").findFirst().orElse(null);
        return list == null ? List.of() : navList(list, base);
    }

    private static List<Entry> navList(Element list, String base) {
        List<Entry> entries = new ArrayList<>();
        for (Element item : list.children()) {
            if (!localName(item).equals("li")) {
                continue;
            }
            Element label = item.children().stream().filter(child -> List.of("a", "span").contains(localName(child)))
                    .findFirst().orElse(null);
            Element nested = item.children().stream().filter(child -> localName(child).equals("ol")).findFirst()
                    .orElse(null);
            String href = label == null ? "" : label.attr("href");
            entries.add(new Entry(label == null ? "" : label.text().strip(), target(base, href),
                    nested == null ? List.of() : navList(nested, base)));
        }
        return entries;
    }

    /** Оглавление EPUB 2: {@code navMap} — вложенные {@code navPoint} с {@code navLabel} и {@code content src}. */
    private static List<Entry> ncxContents(Document ncx, String base) {
        Element map = named(ncx, "navMap").findFirst().orElse(null);
        return map == null ? List.of() : navPoints(map, base);
    }

    private static List<Entry> navPoints(Element parent, String base) {
        List<Entry> entries = new ArrayList<>();
        for (Element point : parent.children()) {
            if (!localName(point).equals("navPoint")) {
                continue;
            }
            String title = named(point, "navLabel").findFirst().map(Element::text).orElse("").strip();
            String href = point.children().stream().filter(child -> localName(child).equals("content"))
                    .findFirst().map(content -> content.attr("src")).orElse("");
            entries.add(new Entry(title, target(base, href), navPoints(point, base)));
        }
        return entries;
    }

    /** @return место по ссылке оглавления; пустая ссылка — {@code null} */
    private static Target target(String base, String href) {
        if (href.isBlank()) {
            return null;
        }
        int hash = href.indexOf('#');
        String file = hash < 0 ? href : href.substring(0, hash);
        String anchor = hash < 0 || hash == href.length() - 1 ? null : href.substring(hash + 1);
        return new Target(resolve(base, file), anchor);
    }

    /**
     * @return путь в архиве по ссылке из файла в папке {@code base}: «..» и «.» сокращаются, {@code %20} — пробел;
     *         ссылка с адресом сайта или пустая — {@code null}
     */
    static String resolve(String base, String href) {
        if (href == null || href.isBlank() || href.matches("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")) {
            return null;
        }
        String file = URLDecoder.decode(href.replace("+", "%2B"), StandardCharsets.UTF_8);
        Deque<String> parts = new ArrayDeque<>();
        for (String part : ((base.isEmpty() || file.startsWith("/") ? "" : base + "/") + file).split("/")) {
            if (part.equals("..")) {
                parts.pollLast();
            } else if (!part.isEmpty() && !part.equals(".")) {
                parts.addLast(part);
            }
        }
        return String.join("/", parts);
    }

    private static String directory(String path) {
        int slash = path.lastIndexOf('/');
        return slash < 0 ? "" : path.substring(0, slash);
    }

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static Document xml(String text) {
        return Jsoup.parse(text, "", Parser.xmlParser());
    }

    /** @return элементы с этим именем без приставки пространства имён ({@code item} и {@code opf:item}) */
    private static Stream<Element> named(Element root, String name) {
        return root.getAllElements().stream().filter(element -> localName(element).equals(name));
    }

    private static String localName(Node element) {
        String name = element.nodeName();
        return name.substring(name.indexOf(':') + 1);
    }

    /** @return файлы архива, для которых {@code wanted} — да, по имени; читается архив целиком, по порядку */
    private static Map<String, byte[]> entries(byte[] epub, Predicate<String> wanted) throws IOException {
        Map<String, byte[]> found = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(epub))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (!entry.isDirectory() && wanted.test(entry.getName())) {
                    found.put(entry.getName(), zip.readAllBytes());
                }
            }
        }
        return found;
    }
}
