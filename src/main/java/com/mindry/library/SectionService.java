package com.mindry.library;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.mindry.text.HtmlMarkdown;
import com.mindry.text.Markdown;

/**
 * Оглавление источника, страница фрагмента и импорт раздела.
 * <p>Импорт в два хода: сначала раздел целиком загружается с сайта (без базы — это может занять десятки секунд),
 * затем сохраняется одной транзакцией: раздел появляется целиком или не появляется вовсе.
 * Повторный импорт адреса заменяет раздел только на том же месте (тот же родитель); другие места не трогаются —
 * один модуль может стоять в нескольких learning paths. Unit встаёт в каждое место, где стоит его модуль.
 */
@Service
public class SectionService {

    private static final String ASSET_PATH = "/assets/";
    /** Адрес раздела текста: у вставленного текста адреса на сайте нет, адрес только отличает разделы друг от друга. */
    private static final String TEXT_ADDRESS = "text:";
    private static final String PART_ADDRESS = "part:";
    private static final int MAX_HEADING_LEVEL = 6;
    /** Меньше стольких слов — у раздела нет своего текста для вопросов ({@link #hasText}). */
    public static final int MIN_TEXT_WORDS = 20;
    /** Ссылка текста на рисунок приложения: {@code /assets/12}. */
    private static final Pattern ASSET_REFERENCE = Pattern.compile("/assets/(\\d+)");
    /** Картинки, которые кладут в буфер Просмотр, Chrome и снимок экрана; другое вставкой не принимается. */
    private static final Set<String> PASTED_IMAGE_TYPES = Set.of("image/png", "image/jpeg", "image/gif", "image/webp");
    /** Предел картинки из буфера: снимок страницы книги — сотни килобайт, 20 МБ — с большим запасом. */
    private static final int MAX_PASTED_IMAGE_BYTES = 20 * 1024 * 1024;
    /** Адрес картинки из буфера: у неё нет адреса на сайте, адрес только отличает рисунки друг от друга. */
    private static final String PASTED_ADDRESS = "pasted:";

    private final SectionRepository sections;
    private final AssetRepository assets;
    private final SourceRepository sources;
    private final SectionLoader loader;
    private final TransactionTemplate transactions;
    private final ApplicationEventPublisher events;

    public SectionService(LibraryRepositories repositories, SectionLoader loader, TransactionTemplate transactions,
                          ApplicationEventPublisher events) {
        this.sections = repositories.sections();
        this.assets = repositories.assets();
        this.sources = repositories.sources();
        this.loader = loader;
        this.transactions = transactions;
        this.events = events;
    }

    /** @return оглавление источника; пусто, если разделов нет */
    public List<OutlineNode> outline(long sourceId) {
        return Outline.build(sections.findBySource(sourceId));
    }

    /**
     * Непроверенное (§161): узел со своей страницей и сколько пометок «проверить» (§90) в тексте его окна «Изменить» —
     * его текст и заголовки внутри ({@link #editorMarkdown}).
     *
     * @param page  узел со своей страницей
     * @param count пометок, больше нуля
     */
    public record Unchecked(Section page, int count) {
    }

    /**
     * @return узлы со своей страницей — сам узел и под ним — с пометками «проверить» в тексте, по порядку оглавления;
     *         пусто — непроверенного нет
     * @throws SectionNotFoundException если раздела нет
     */
    public List<Unchecked> unchecked(long id) {
        Section section = section(id);
        return unchecked(List.of(new OutlineNode(section,
                Outline.childrenOf(sections.findBySource(section.position().sourceId()), id))));
    }

    /** @return то же для всего источника ({@link #unchecked(long)}) */
    public List<Unchecked> uncheckedInSource(long sourceId) {
        return unchecked(outline(sourceId));
    }

    private List<Unchecked> unchecked(List<OutlineNode> roots) {
        Map<Long, SectionRepository.SectionText> texts = sections.findTexts(ids(roots));
        List<Unchecked> found = new ArrayList<>();
        collectUnchecked(roots, texts, found);
        return found;
    }

    /** Пометки заголовка внутри текста — у ближайшего узла со своей страницей: они в тексте его окна «Изменить». */
    private static void collectUnchecked(List<OutlineNode> nodes, Map<Long, SectionRepository.SectionText> texts,
                                         List<Unchecked> found) {
        for (OutlineNode node : nodes) {
            if (node.section().page()) {
                int count = marks(node, texts);
                if (count > 0) {
                    found.add(new Unchecked(node.section(), count));
                }
                collectUnchecked(node.children(), texts, found);
            }
        }
    }

    /** @return пометок «проверить» в тексте узла и его заголовков внутри текста (без узлов со своей страницей под ним) */
    private static int marks(OutlineNode node, Map<Long, SectionRepository.SectionText> texts) {
        SectionRepository.SectionText own = texts.get(node.section().id());
        String markdown = own == null || own.markdown() == null ? "" : own.markdown();
        int count = (int) CHECK_MARK.matcher(markdown).results().count();
        for (OutlineNode child : node.children()) {
            if (!child.section().page()) {
                count += marks(child, texts);
            }
        }
        return count;
    }

    /**
     * @param id номер раздела
     * @return страница узла: свой текст, заголовки внутри текста, отдельные узлы под ним, соседи
     * @throws SectionNotFoundException если раздела нет
     */
    public SectionReading reading(long id) {
        return reading(id, null);
    }

    /**
     * Страница раздела, как {@link #reading(long)}, но листание — только внутри раздела {@code scopeId} и его
     * вложенных: так раздел, открытый из учебного плана, не уводит дальше по книге — за последней страницей
     * пользователь возвращается в план.
     *
     * @param scopeId раздел, внутри которого листать, или {@code null} — по всему источнику; подраздел этой страницы
     *                (у него нет своей страницы) — соседей нет; раздел другого источника или вне страницы не
     *                ограничивает листание
     * @throws SectionNotFoundException если раздела нет
     */
    public SectionReading reading(long id, Long scopeId) {
        Section section = sections.findById(id).orElseThrow(() -> new SectionNotFoundException(id));
        List<Section> all = sections.findBySource(section.position().sourceId());
        List<OutlineNode> tree = Outline.build(all);
        List<OutlineNode> children = Outline.childrenOf(all, id);
        List<Section> contents = children.stream().map(OutlineNode::section).filter(Section::page).toList();
        List<SectionReading.Part> parts = new ArrayList<>();
        List<OutlineNode> inside = inline(children);
        appendParts(inside, 2, parts, sections.findTexts(ids(inside)));
        List<Section> pages = Outline.pages(tree);
        Set<Long> scope = scopeId == null ? Set.of() : subtreeIds(all, scopeId);
        if (scope.contains(id)) {
            pages = pages.stream().filter(page -> scope.contains(page.id())).toList();
        } else if (scopeId != null && pageIn(all, scopeId) == id) {
            // Из плана — заголовок внутри текста этой страницы (своей страницы у него нет): листать некуда, только назад.
            pages = List.of(section);
        }
        Section block = blockIn(all, id).orElse(null);
        Set<Long> subtree = subtreeIds(all, id);
        List<Section> below = all.stream().filter(each -> each.quiz() && each.id() != id && subtree.contains(each.id())).toList();
        List<Section> splitTargets = section.quiz()
                ? contents.stream().filter(child -> hasTextIn(all, child.id())).toList() : List.of();
        boolean questionText = block == null && hasTextIn(all, id);
        return new SectionReading(section, new SectionReading.Block(block, below, splitTargets, questionText),
                sections.findContent(id).orElse(null), List.copyOf(parts),
                new SectionReading.Navigation(Outline.trail(all, section), contents, Outline.neighbours(pages, id)));
    }

    /** @return узел с флажком «Вопросы», чей блок покрывает узел {@code id}: сам узел или узел над ним */
    private static Optional<Section> blockIn(List<Section> all, long id) {
        Map<Long, Section> byId = new HashMap<>();
        all.forEach(each -> byId.put(each.id(), each));
        Section node = byId.get(id);
        while (node != null && !node.quiz()) {
            node = byId.get(node.position().parentId());
        }
        return Optional.ofNullable(node);
    }

    /** @return у узла или под ним есть текст для вопросов ({@link #hasText}) */
    private boolean hasTextIn(List<Section> all, long id) {
        return subtreeIds(all, id).stream().anyMatch(this::hasText);
    }

    /** @return узлы-заголовки внутри текста — без отдельных узлов ({@link Section#page}) и всего, что под ними */
    private static List<OutlineNode> inline(List<OutlineNode> nodes) {
        return nodes.stream().filter(node -> !node.section().page())
                .map(node -> new OutlineNode(node.section(), inline(node.children()))).toList();
    }

    /** @return номера раздела и всех его вложенных; пусто, если раздела нет среди {@code all} */
    private static Set<Long> subtreeIds(List<Section> all, long rootId) {
        Set<Long> ids = new HashSet<>();
        if (all.stream().anyMatch(section -> section.id() == rootId)) {
            ids.add(rootId);
            appendIds(Outline.childrenOf(all, rootId), ids);
        }
        return ids;
    }

    private static void appendIds(List<OutlineNode> nodes, Set<Long> ids) {
        for (OutlineNode node : nodes) {
            ids.add(node.section().id());
            appendIds(node.children(), ids);
        }
    }

    /**
     * @return раздел
     * @throws SectionNotFoundException если раздела нет
     */
    public Section section(long id) {
        return sections.findById(id).orElseThrow(() -> new SectionNotFoundException(id));
    }

    /**
     * @return узел с флажком «Вопросы», чей блок покрывает узел: сам узел или узел над ним; пусто — вне блоков
     * @throws SectionNotFoundException если раздела нет
     */
    public Optional<Section> blockOf(long id) {
        Section section = section(id);
        return blockIn(sections.findBySource(section.position().sourceId()), id);
    }

    /**
     * @return узлы с флажком «Вопросы» под узлом (без него самого); пусто, если их нет
     * @throws SectionNotFoundException если раздела нет
     */
    public List<Section> blocksBelow(long id) {
        Section section = section(id);
        List<Section> all = sections.findBySource(section.position().sourceId());
        Set<Long> subtree = subtreeIds(all, id);
        return all.stream().filter(each -> each.quiz() && each.id() != id && subtree.contains(each.id())).toList();
    }

    /**
     * @return у узла или под ним есть текст для вопросов ({@link #hasText}) — условие флажка «Вопросы»
     * @throws SectionNotFoundException если раздела нет
     */
    public boolean hasTextIn(long id) {
        Section section = section(id);
        return hasTextIn(sections.findBySource(section.position().sourceId()), id);
    }

    /**
     * @return отдельные узлы прямо под узлом, у которых или под которыми есть текст, — куда переходит его блок
     *         вопросов при «Разделить по разделам» (технический проект §0б, п. 15)
     * @throws SectionNotFoundException если раздела нет
     */
    public List<Section> splitTargets(long id) {
        Section section = section(id);
        List<Section> all = sections.findBySource(section.position().sourceId());
        return Outline.childrenOf(all, id).stream().map(OutlineNode::section).filter(Section::page)
                .filter(child -> hasTextIn(all, child.id())).toList();
    }

    /** @return те из номеров разделов, что есть в библиотеке; пусто, если номеров нет */
    public Set<Long> existing(java.util.Collection<Long> ids) {
        return ids.isEmpty() ? Set.of() : sections.existing(ids);
    }

    /**
     * «Выделить в отдельный узел» (технический проект §0б, п. 9): заголовок внутри текста узла становится отдельным
     * узлом со своей страницей; текст под ним и заголовки глубже переходят с ним (это его текст), номер, вопросы и
     * ссылки сохраняются — блок вопросов покрывает узлы под собой.
     *
     * @return номер узла
     * @throws ImportException          если это не заголовок внутри текста отдельного узла (у вложенного глубже —
     *                                  сначала выделяется заголовок над ним)
     * @throws SectionNotFoundException если раздела нет
     */
    public long promote(long id) {
        Section section = section(id);
        Section parent = section.position().parentId() == null ? null : section(section.position().parentId());
        if (section.page() || parent == null || !parent.page()) {
            throw new ImportException("Выделить можно заголовок внутри текста узла со своей страницей");
        }
        sections.markPage(id);
        return id;
    }

    /**
     * «Вернуть в узел выше» (§160) — обратное к {@link #promote}: узел снова заголовок внутри текста узла выше. Узел
     * не переносился (родитель и место среди соседей те же — {@link #promote} ставит только отметку «своя страница»),
     * поэтому встаёт на прежнее место на странице узла выше; текст, номер и ссылки — при нём.
     *
     * @return номер узла выше — его страница
     * @throws ImportException          если у узла нет своей страницы, узла выше со своей страницей нет, у узла свой
     *                                  блок вопросов (блок — только у узла со своей страницей) или под ним есть узлы
     *                                  со своей страницей (под заголовком внутри текста они пропали бы из листания,
     *                                  {@link Outline#pages})
     * @throws SectionNotFoundException если раздела нет
     */
    public long demote(long id) {
        Section section = section(id);
        Section parent = section.position().parentId() == null ? null : section(section.position().parentId());
        String title = "«" + section.heading().title() + "»";
        if (!section.page() || parent == null || !parent.page()) {
            throw new ImportException("Вернуть можно узел со своей страницей, если узел выше — тоже со своей страницей");
        }
        if (section.quiz()) {
            throw new ImportException("У " + title + " свой блок вопросов — блок бывает только у узла со своей "
                    + "страницей: сначала уберите вопросы блока или разделите его по разделам");
        }
        if (hasPage(Outline.childrenOf(sections.findBySource(section.position().sourceId()), id))) {
            throw new ImportException("Под " + title + " есть узлы со своей страницей — сначала верните их");
        }
        sections.unmarkPage(id);
        return parent.id();
    }

    /** @return среди узлов или под ними есть узел со своей страницей */
    private static boolean hasPage(List<OutlineNode> nodes) {
        return nodes.stream().anyMatch(node -> node.section().page() || hasPage(node.children()));
    }

    /** Ставит или снимает флажок «Вопросы»; правила флажка проверяет тот, кто вызывает (пакет {@code quiz}). */
    public void setQuiz(long id, boolean quiz) {
        sections.updateQuiz(id, quiz);
    }

    /**
     * @return вложенные разделы раздела деревом; пусто, если их нет
     * @throws SectionNotFoundException если раздела нет
     */
    public List<OutlineNode> subtree(long id) {
        Section section = section(id);
        return Outline.childrenOf(sections.findBySource(section.position().sourceId()), id);
    }

    /**
     * @return у раздела есть свой текст для вопросов: не меньше {@link #MIN_TEXT_WORDS} слов. Короткие заглушки
     *         (у Module assessment с сайта — одна строка «Choose the best response…») текстом не считаются.
     */
    public boolean hasText(long id) {
        return sections.findContent(id)
                .map(html -> Jsoup.parse(html).text().strip())
                .map(text -> !text.isEmpty() && text.split("\\s+").length >= MIN_TEXT_WORDS)
                .orElse(false);
    }

    /**
     * @param id номер раздела
     * @return раздел, на странице которого он показан: сам раздел или — у подраздела — раздел над ним
     * @throws SectionNotFoundException если раздела нет
     */
    public long pageOf(long id) {
        Section section = sections.findById(id).orElseThrow(() -> new SectionNotFoundException(id));
        return pageIn(sections.findBySource(section.position().sourceId()), id);
    }

    /**
     * @param all все разделы источника
     * @param id  номер раздела
     * @return ближайший отдельный узел — сам раздел или узел над ним ({@link #pageOf}); -1, если раздела нет
     *         среди {@code all}
     */
    private static long pageIn(List<Section> all, long id) {
        Map<Long, Section> byId = new HashMap<>();
        all.forEach(each -> byId.put(each.id(), each));
        Section page = byId.get(id);
        while (page != null && !page.page()) {
            page = byId.get(page.position().parentId());
        }
        return page == null ? -1 : page.id();
    }

    /** @param texts тексты всех узлов {@code nodes} и под ними ({@link SectionRepository#findTexts}) */
    private static void appendParts(List<OutlineNode> nodes, int level, List<SectionReading.Part> parts,
                                    Map<Long, SectionRepository.SectionText> texts) {
        for (OutlineNode node : nodes) {
            SectionRepository.SectionText own = texts.get(node.section().id());
            parts.add(new SectionReading.Part(node.section(), level, own == null || own.content() == null ? "" : own.content()));
            appendParts(node.children(), Math.min(level + 1, 3), parts, texts);
        }
    }

    /** @return номера узлов и всех узлов под ними */
    private static List<Long> ids(List<OutlineNode> nodes) {
        List<Long> ids = new ArrayList<>();
        nodes.forEach(node -> collectIds(node, ids));
        return ids;
    }

    /**
     * Текст узла для окна «Изменить»: заголовок узла — {@code #}, заголовки внутри его текста — {@code ##},
     * {@code ###} и т. д., под каждым его текст. Отдельные узлы под ним сюда не входят — они правятся на своих
     * страницах (технический проект §0б, п. 4). Текст с сайта переводится из HTML ({@link HtmlMarkdown}).
     *
     * @throws SectionNotFoundException если раздела нет
     */
    public String editorMarkdown(long id) {
        Section section = sections.findById(id).orElseThrow(() -> new SectionNotFoundException(id));
        return markdown(new OutlineNode(section, inline(Outline.childrenOf(sections.findBySource(section.position().sourceId()), id))));
    }

    /**
     * Весь узел одним текстом — со всеми узлами под ним, отдельными и внутри текста: для подготовки вопросов.
     *
     * @throws SectionNotFoundException если раздела нет
     */
    public String blockMarkdown(long id) {
        Section section = sections.findById(id).orElseThrow(() -> new SectionNotFoundException(id));
        return markdown(new OutlineNode(section, Outline.childrenOf(sections.findBySource(section.position().sourceId()), id)));
    }

    /** Тексты всех узлов читаются одним запросом ({@link SectionRepository#findTexts}), а не по запросу на узел. */
    private String markdown(OutlineNode root) {
        StringBuilder text = new StringBuilder();
        appendEditable(root, 1, text, sections.findTexts(ids(List.of(root))));
        return text.toString().strip() + "\n";
    }

    private static void appendEditable(OutlineNode node, int level, StringBuilder text,
                                       Map<Long, SectionRepository.SectionText> texts) {
        SectionRepository.SectionText own = texts.get(node.section().id());
        // Текст с сайта переводится из HTML; его заголовки опускаются ниже уровней разделов (####), иначе при
        // сохранении главы они стали бы разделами.
        String body = own != null && own.markdown() != null ? own.markdown() : Markdown.demoteHeadings(
                HtmlMarkdown.convert(own == null || own.content() == null ? "" : own.content()), Markdown.SECTION_LEVELS + 1);
        text.append("#".repeat(Math.min(level, MAX_HEADING_LEVEL))).append(' ').append(node.section().heading().title()).append("\n\n");
        // Адрес страницы подраздела — пометкой под заголовком: при сохранении главы подраздел пересоздаётся с ним.
        String address = node.section().heading().address();
        if (level > 1 && address != null && address.startsWith("http")) {
            text.append(Markdown.originMark(address)).append("\n\n");
        }
        if (!body.isBlank()) {
            text.append(body.strip()).append("\n\n");
        }
        node.children().forEach(child -> appendEditable(child, level + 1, text, texts));
    }

    /**
     * Сохраняет узел из окна «Изменить». Первый заголовок — название узла, текст под ним — его текст; более мелкие
     * заголовки — заголовки внутри текста: прежние удаляются, новые создаются по тексту (вид — раздел текста).
     * Отдельные узлы под ним не меняются. Вид и адрес самого узла не меняются. Рисунки переходят в те разделы, где на
     * них ссылка; рисунки без ссылки удаляются. Всё — одной транзакцией.
     *
     * @throws SectionNotFoundException если раздела нет
     * @throws ImportException          если текст не начинается с заголовка или заголовков верхнего уровня больше одного
     */
    public void saveSection(long id, String markdown) {
        Section section = sections.findById(id).orElseThrow(() -> new SectionNotFoundException(id));
        Markdown.Split split = Markdown.split(markdown == null ? "" : markdown);
        // Уровни в окне правки ставит пользователь: «###» без «##» над ним — заголовок в тексте, а не раздел.
        List<Markdown.Part> parts = Markdown.nested(split);
        boolean oneRoot = !parts.isEmpty() && parts.stream().filter(part -> part.depth() == 0).count() == 1
                && parts.getFirst().depth() == 0;
        if (!split.leading().isEmpty() || !oneRoot) {
            throw new ImportException("Текст раздела начинается с его заголовка «# Название», и такой заголовок один");
        }
        long sourceId = section.position().sourceId();
        List<OutlineNode> children = inline(Outline.childrenOf(sections.findBySource(sourceId), id));
        transactions.executeWithoutResult(status -> {
            List<Long> subtree = new ArrayList<>(List.of(id));
            children.forEach(child -> collectIds(child, subtree));
            assets.detach(subtree);
            children.forEach(child -> sections.delete(child.section().id()));
            Markdown.Part root = parts.getFirst();
            sections.updateText(id, root.title(), root.markdown(), Markdown.toHtml(root.markdown()));
            attachImages(sourceId, id, root.markdown());
            saveParts(sourceId, id, parts.subList(1, parts.size()), false, false);
            assets.deleteDrafts(sourceId);
        });
        events.publishEvent(new SectionsChanged(sourceId));
    }

    private static void collectIds(OutlineNode node, List<Long> ids) {
        ids.add(node.section().id());
        node.children().forEach(child -> collectIds(child, ids));
    }

    /**
     * Удаляет раздел со всеми подразделами и рисунками.
     *
     * @return место удалённого раздела: источник и родитель ({@code null} — раздел был верхнего уровня) — куда вернуться
     * @throws SectionNotFoundException если раздела нет
     */
    public SectionPosition delete(long id) {
        Section section = sections.findById(id).orElseThrow(() -> new SectionNotFoundException(id));
        sections.delete(id);
        events.publishEvent(new SectionsChanged(section.position().sourceId()));
        return section.position();
    }

    /** @return сохранённый рисунок или пусто */
    public Optional<Asset> asset(long id) {
        return assets.findById(id);
    }

    /** @return очищенный HTML текста Markdown с номерами строк блоков — для предпросмотра в редакторе */
    public String preview(String markdown) {
        return Markdown.previewHtml(markdown);
    }

    /**
     * Добавляет вставленный текст Markdown разделами источника: заголовки верхнего уровня становятся отдельными узлами
     * верхнего уровня (последними в оглавлении), следующие два уровня — заголовками внутри их текста
     * ({@link Markdown#split}; технический проект §0б, п. 7). У каждого — свой текст под заголовком.
     *
     * @param sourceId     источник
     * @param markdown     вставленный текст
     * @param prerequisite разделы верхнего уровня — пререквизиты источника
     * @throws SourceNotFoundException если источника нет
     * @throws ImportException         если текст не начинается с заголовка
     */
    public void importText(long sourceId, String markdown, boolean prerequisite) {
        importText(sourceId, null, markdown, prerequisite);
    }

    /**
     * Как {@link #importText(long, String, boolean)}, но внутрь узла (технический проект §0б, п. 5–8): текст до первого
     * заголовка — текст узла (заменяет прежний); если текст начинается заголовком с названием узла — это сам узел, его
     * текст — под заголовком. Верхние заголовки — отдельные узлы под ним, два следующих уровня — заголовки внутри их
     * текста. Отдельный узел под ним с тем же названием (без регистра и лишних пробелов) обновляется на месте — номер,
     * флажок «Вопросы», вопросы и ссылки из плана остаются, его заголовки внутри текста — по новому тексту; новые
     * заголовки встают последними; отдельные узлы, которых в тексте нет, остаются. Так повторная загрузка того же
     * фрагмента обновляет узел, а другой фрагмент — добавляется.
     *
     * @param parentId отдельный узел этого источника; {@code null} — верхний уровень источника
     * @throws ImportException если текст пуст, на верхнем уровне не начинается с заголовка или родитель — не отдельный
     *                         узел источника
     */
    public void importText(long sourceId, Long parentId, String markdown, boolean prerequisite) {
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        Markdown.Split whole = Markdown.split(markdown == null ? "" : markdown, Markdown.SECTION_LEVELS);
        if (parentId == null && (!whole.leading().isEmpty() || whole.parts().isEmpty())) {
            throw new ImportException("Начните текст с заголовка — строки «# Название»: из заголовков строится оглавление");
        }
        if (parentId == null) {
            transactions.executeWithoutResult(status -> {
                saveParts(sourceId, null, whole.parts(), prerequisite, true);
                assets.deleteDrafts(sourceId);
            });
            events.publishEvent(new SectionsChanged(sourceId));
            return;
        }
        Section parent = requireNode(sourceId, parentId);
        Markdown.Split split = withoutOwnHeading(markdown, whole, parent.heading().title());
        if (split.leading().isEmpty() && split.parts().isEmpty()) {
            throw new ImportException("Текст пуст");
        }
        transactions.executeWithoutResult(status -> {
            List<OutlineNode> children = Outline.childrenOf(sections.findBySource(sourceId), parentId);
            if (!split.leading().isEmpty()) {
                assets.detach(List.of(parentId));
                sections.updateText(parentId, parent.heading().title(), split.leading(), Markdown.toHtml(split.leading()));
                attachImages(sourceId, parentId, split.leading());
            }
            // Заголовки внутри прежнего текста узла уходят вместе с ним, только если текст узла заменён.
            merge(new Children(sourceId, parentId, children), drafts(split.parts()), true, !split.leading().isEmpty());
            assets.deleteDrafts(sourceId);
        });
        events.publishEvent(new SectionsChanged(sourceId));
    }

    /** Первая строка текста — заголовок с названием узла: «# Skill 1.1 …» у фрагмента PDF, загруженного в «Skill 1.1». */
    /** Пометка «проверить» разбора PDF в тексте узла (§90; {@code DOUBT} в app.js). */
    private static final Pattern CHECK_MARK = Pattern.compile("<!-- проверить: ");
    private static final Pattern FIRST_HEADING = Pattern.compile("\\A\\s*#{1,6}[ \\t]+([^\\n]*)\\n?(?:[ \\t]*<!-- source: [^\\n]*-->[ \\t]*\\n?)?");

    /**
     * Текст, который начинается заголовком с названием узла и других заголовков этого уровня не имеет, — сам узел:
     * текст под заголовком — текст узла, заголовки ниже — его дети. Иначе текст как есть.
     */
    private static Markdown.Split withoutOwnHeading(String markdown, Markdown.Split whole, String title) {
        if (!whole.leading().isEmpty() || whole.parts().isEmpty()
                || !normalTitle(whole.parts().getFirst().title()).equals(normalTitle(title))
                || whole.parts().stream().filter(part -> part.depth() == 0).count() != 1) {
            return whole;
        }
        java.util.regex.Matcher heading = FIRST_HEADING.matcher(markdown);
        return heading.lookingAt() ? Markdown.split(markdown.substring(heading.end()), Markdown.SECTION_LEVELS) : whole;
    }

    /**
     * Часть текста с частями под ней — заголовок и его вложенные заголовки.
     *
     * @param part     заголовок и текст под ним
     * @param children вложенные части
     */
    private record Draft(Markdown.Part part, List<Draft> children) {
    }

    /** @return части деревом: родитель части — последняя часть уровнем выше */
    private static List<Draft> drafts(List<Markdown.Part> parts) {
        List<Draft> roots = new ArrayList<>();
        List<Draft> open = new ArrayList<>();
        for (Markdown.Part part : parts) {
            Draft draft = new Draft(part, new ArrayList<>());
            while (open.size() > part.depth()) {
                open.removeLast();
            }
            // Пропущенный уровень (за «#» сразу «###») — часть встаёт под последнюю открытую.
            (open.isEmpty() ? roots : open.getLast().children()).add(draft);
            open.add(draft);
        }
        return roots;
    }

    /**
     * Сводит детей узла с частями текста по названию: совпавший обновляется на месте (на уровне отдельных узлов —
     * на своём месте в порядке), новые встают последними. Заголовки внутри текста, которых в тексте нет, удаляются —
     * они часть прежнего текста; отдельные узлы, которых нет, остаются.
     *
     * @param page       дети — отдельные узлы (верхние заголовки текста); глубже — заголовки внутри текста
     * @param textChanged текст узла {@code parentId} заменён: его прежние заголовки внутри текста, которых нет в новом,
     *                   удаляются
     */
    private void merge(Children children, List<Draft> drafts, boolean page, boolean textChanged) {
        long sourceId = children.sourceId();
        long parentId = children.parentId();
        List<OutlineNode> unused = new ArrayList<>(children.nodes());
        int nextOrd = page ? sections.nextOrd(sourceId, parentId) : 0;
        for (Draft draft : drafts) {
            Markdown.Part part = draft.part();
            String title = normalTitle(part.title());
            // Заголовок внутри текста совпадает и с выделенным из текста узлом (§66) — тот остаётся отдельным.
            OutlineNode match = unused.stream().filter(node -> (!page || node.section().page())
                            && normalTitle(node.section().heading().title()).equals(title)).findFirst().orElse(null);
            long id;
            List<OutlineNode> below = List.of();
            if (match != null) {
                unused.remove(match);
                id = match.section().id();
                below = match.children();
                assets.detach(List.of(id));
                int ord = page ? match.section().position().ord() : nextOrd++;
                // Адрес меняется только у раздела текста: у разделов с сайта он ещё отличает их при повторной загрузке.
                String address = match.section().heading().kind() == SectionKind.TEXT ? part.origin() : null;
                sections.updateNode(id, part.title(), ord, page || match.section().page(),
                        new SectionRepository.SectionText(part.markdown(), Markdown.toHtml(part.markdown())));
                if (address != null) {
                    sections.updateAddress(id, address);
                }
            } else {
                String address = part.origin() != null ? part.origin() : TEXT_ADDRESS + UUID.randomUUID();
                id = sections.insert(new SectionPosition(sourceId, parentId, nextOrd++),
                        new SectionHeading(SectionKind.TEXT, part.title(), address), new SectionNotes(null, List.of()),
                        Markdown.toHtml(part.markdown()), false);
                sections.updateMarkdown(id, part.markdown());
                if (!page) {
                    sections.markInline(id);
                }
            }
            attachImages(sourceId, id, part.markdown());
            merge(new Children(sourceId, id, below), draft.children(), false, true);
        }
        if (textChanged) {
            unused.stream().filter(node -> !node.section().page()).forEach(node -> sections.delete(node.section().id()));
        }
    }

    /**
     * Дети узла, с которыми сводится текст ({@link #merge}).
     *
     * @param sourceId источник
     * @param parentId узел
     * @param nodes    его дети сейчас
     */
    private record Children(long sourceId, long parentId, List<OutlineNode> nodes) {
    }

    /** Название для сравнения: без регистра и лишних пробелов. */
    private static String normalTitle(String title) {
        return title.strip().replaceAll("[\\s\\u00A0]+", " ").toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Добавляет подтему — в конец верхнего уровня источника или подтемы. Подтема группирует главы и другие подтемы;
     * у неё может быть вводный текст.
     *
     * @param parentId     отдельный узел этого источника или {@code null} — верхний уровень
     * @param subtopic     название, адрес оригинала и вводный текст
     * @param prerequisite подтема верхнего уровня — пререквизит источника
     * @return номер подтемы
     * @throws ImportException если название пусто или родитель — не отдельный узел источника
     */
    public long addSubtopic(long sourceId, Long parentId, Subtopic subtopic, boolean prerequisite) {
        String title = subtopic.title();
        String origin = subtopic.origin();
        String html = subtopic.html();
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        if (title == null || title.isBlank()) {
            throw new ImportException("Введите название подтемы");
        }
        if (parentId != null) {
            requireNode(sourceId, parentId);
        }
        return transactions.execute(status -> {
            String address = origin != null && origin.startsWith("http") ? origin.strip() : PART_ADDRESS + UUID.randomUUID();
            SectionHeading heading = new SectionHeading(SectionKind.PART, title.strip(), address);
            long id = sections.insert(new SectionPosition(sourceId, parentId, sections.nextOrd(sourceId, parentId)),
                    heading, new SectionNotes(null, List.of()), html == null || html.isBlank() ? null : html,
                    prerequisite && parentId == null);
            if (html != null) {
                attachImages(sourceId, id, html);
            }
            assets.deleteDrafts(sourceId);
            return id;
        });
    }

    /** @return родитель, в который добавляется текст или подтема, — отдельный узел этого источника */
    private Section requireNode(long sourceId, long parentId) {
        Section parent = section(parentId);
        if (parent.position().sourceId() != sourceId || !parent.page()) {
            throw new ImportException("Добавлять можно в раздел этого источника со своей страницей");
        }
        return parent;
    }

    /**
     * Разделы текста по порядку; родитель раздела — последний раздел уровнем выше. Черновые рисунки фрагмента,
     * на которые ссылается текст раздела, отдаются разделу; остальные черновые рисунки источника удаляются.
     *
     * @param topPages верхние заголовки текста — отдельные узлы (загрузка); {@code false} — все разделы — заголовки
     *                 внутри текста узла {@code rootId} (окно «Изменить»). Глубже верхних — всегда внутри текста.
     */
    private void saveParts(long sourceId, Long rootId, List<Markdown.Part> parts, boolean prerequisite, boolean topPages) {
        int topDepth = rootId == null ? 0 : 1;
        // Глубина части — от родителя: текст, добавленный в подтему или главу, начинается с глубины 1.
        Long[] lastAtDepth = new Long[Markdown.SECTION_LEVELS + 1];
        lastAtDepth[0] = rootId;
        Map<Long, Integer> nextOrd = new HashMap<>();
        for (Markdown.Part part : parts) {
            Long parentId = null;
            for (int depth = part.depth() - 1; depth >= 0 && parentId == null; depth--) {
                parentId = lastAtDepth[depth];
            }
            // Порядок — после разделов, что уже есть у родителя (текст, добавленный в главу, встаёт в её конец).
            Long parent = parentId;
            int ord = parentId == null
                    ? sections.nextOrd(sourceId, null)
                    : nextOrd.compute(parentId, (key, last) -> last == null ? sections.nextOrd(sourceId, parent) : last + 1);
            // Адрес — страница, из которой текст («Открыть оригинал»), иначе служебный.
            String address = part.origin() != null ? part.origin() : TEXT_ADDRESS + UUID.randomUUID();
            SectionHeading heading = new SectionHeading(SectionKind.TEXT, part.title(), address);
            long id = sections.insert(new SectionPosition(sourceId, parentId, ord), heading,
                    new SectionNotes(null, List.of()), Markdown.toHtml(part.markdown()), prerequisite && parentId == null);
            sections.updateMarkdown(id, part.markdown());
            if (!topPages || part.depth() != topDepth) {
                sections.markInline(id);
            }
            attachImages(sourceId, id, part.markdown());
            lastAtDepth[part.depth()] = id;
            for (int deeper = part.depth() + 1; deeper < lastAtDepth.length; deeper++) {
                lastAtDepth[deeper] = null;
            }
        }
    }

    /**
     * Импортирует раздел по адресу в источник.
     *
     * @param sourceId     источник
     * @param address      адрес learning path, модуля или unit
     * @param prerequisite раздел — пререквизит источника (относится к самому разделу, не к вложенным)
     * @throws SourceNotFoundException если источника нет
     * @throws ImportException         если адрес не подходит, сайт не ответил или для unit в источнике нет его модуля
     */
    public void importSection(long sourceId, String address, boolean prerequisite) {
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        ImportedSection root = loader.load(address);
        transactions.executeWithoutResult(status -> replace(sourceId, root, prerequisite));
        events.publishEvent(new SectionsChanged(sourceId));
    }

    /** В каждом месте: прежний раздел с этим адресом удаляется, новый встаёт на его место или последним. */
    private void replace(long sourceId, ImportedSection root, boolean prerequisite) {
        String address = root.heading().address();
        for (Long parentId : parentsFor(sourceId, root)) {
            Optional<Section> existing = sections.findAt(sourceId, parentId, address);
            SectionPosition position = existing.map(Section::position)
                    .orElseGet(() -> new SectionPosition(sourceId, parentId, sections.nextOrd(sourceId, parentId)));
            existing.ifPresent(previous -> sections.delete(previous.id()));
            save(position, root, prerequisite);
        }
    }

    /**
     * Куда встаёт раздел: unit — в каждый модуль источника с адресом его модуля; остальное — на верхний уровень
     * ({@code null}).
     */
    private List<Long> parentsFor(long sourceId, ImportedSection root) {
        if (root.heading().kind() != SectionKind.UNIT) {
            return Collections.singletonList(null);
        }
        String moduleAddress = parentAddress(root.heading().address());
        List<Long> modules = sections.findByAddress(sourceId, moduleAddress).stream().map(Section::id).toList();
        if (modules.isEmpty()) {
            throw new ImportException("Сначала добавьте модуль этого unit: " + moduleAddress);
        }
        return modules;
    }

    private void save(SectionPosition position, ImportedSection section, boolean prerequisite) {
        UnitContent content = section.content();
        long id = sections.insert(position, section.heading(), section.notes(),
                content == null ? null : content.html(), prerequisite);
        if (content != null && !content.images().isEmpty()) {
            Map<String, String> local = new HashMap<>();
            for (ImportedFile image : content.images()) {
                local.put(image.url(), ASSET_PATH + assets.insert(position.sourceId(), id, image));
            }
            sections.updateContent(id, ImageSources.replace(content.html(), local));
        }
        List<ImportedSection> children = section.children();
        for (int ord = 0; ord < children.size(); ord++) {
            save(new SectionPosition(position.sourceId(), id, ord), children.get(ord), false);
        }
    }

    /**
     * Картинка, вставленная из буфера в редактор текста (окно «Изменить» узла или черновик фрагмента перед
     * сохранением): сохраняется черновым рисунком источника. Раздел она получает при сохранении текста, если ссылка
     * на неё осталась в тексте ({@link #attachImages}); иначе удаляется при ближайшем сохранении текста этого
     * источника, как любой черновой рисунок (окно закрыто без сохранения — до того момента она лежит в базе).
     *
     * @param sourceId    источник, в тексте которого вставка
     * @param contentType тип содержимого из запроса браузера, может быть с параметрами ({@code image/png; …})
     * @param data        содержимое картинки
     * @return адрес рисунка для ссылки в тексте ({@code /assets/12})
     * @throws SourceNotFoundException если источника нет
     * @throws ImportException         если это не картинка PNG, JPEG, GIF или WebP, она пуста или больше 20 МБ
     */
    public String addPastedImage(long sourceId, String contentType, byte[] data) {
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        String type = contentType == null ? "" : contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (!PASTED_IMAGE_TYPES.contains(type)) {
            throw new ImportException("В буфере не картинка PNG, JPEG, GIF или WebP");
        }
        if (data == null || data.length == 0 || data.length > MAX_PASTED_IMAGE_BYTES) {
            throw new ImportException("Картинка пуста или больше 20 МБ");
        }
        return ASSET_PATH + assets.insert(sourceId, null, new ImportedFile(PASTED_ADDRESS + UUID.randomUUID(), type, data));
    }

    /** Черновые рисунки источника, на которые ссылается текст раздела, отдаются разделу. */
    private void attachImages(long sourceId, long sectionId, String markdown) {
        List<Long> images = assetIds(markdown);
        if (!images.isEmpty()) {
            assets.attach(sourceId, sectionId, images);
        }
    }

    /** @return номера рисунков приложения, на которые ссылается текст ({@code /assets/12}) */
    private static List<Long> assetIds(String markdown) {
        return ASSET_REFERENCE.matcher(markdown).results().map(found -> Long.parseLong(found.group(1))).distinct().toList();
    }

    /** Адрес модуля unit — адрес unit без последней части: {@code …/modules/m/1-introduction} → {@code …/modules/m/}. */
    static String parentAddress(String unitAddress) {
        return unitAddress.substring(0, unitAddress.lastIndexOf('/') + 1);
    }
}
