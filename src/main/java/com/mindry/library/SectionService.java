package com.mindry.library;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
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

    private final SectionRepository sections;
    private final AssetRepository assets;
    private final SourceRepository sources;
    private final SectionLoader loader;
    private final TransactionTemplate transactions;

    public SectionService(SectionRepository sections, AssetRepository assets, SourceRepository sources,
                          SectionLoader loader, TransactionTemplate transactions) {
        this.sections = sections;
        this.assets = assets;
        this.sources = sources;
        this.loader = loader;
        this.transactions = transactions;
    }

    /** @return оглавление источника; пусто, если разделов нет */
    public List<OutlineNode> outline(long sourceId) {
        return Outline.build(sections.findBySource(sourceId));
    }

    /**
     * @param id номер раздела
     * @return страница раздела по его роли: оглавление главы или подтемы, текст раздела с подразделами, соседи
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
        Map<Long, SectionRole> roles = Outline.roles(tree);
        SectionRole role = roles.get(id);
        List<OutlineNode> children = Outline.childrenOf(all, id);
        List<Section> contents = role == SectionRole.SUBTOPIC || role == SectionRole.CHAPTER
                ? children.stream().map(OutlineNode::section).toList()
                : List.of();
        List<SectionReading.Part> parts = new ArrayList<>();
        if (role == SectionRole.SECTION) {
            appendParts(children, 2, parts);
        }
        List<Section> pages = Outline.pages(tree, roles);
        Set<Long> scope = scopeId == null ? Set.of() : subtreeIds(all, scopeId);
        if (scope.contains(id)) {
            pages = pages.stream().filter(page -> scope.contains(page.id())).toList();
        } else if (scopeId != null && pageIn(all, roles, scopeId) == id) {
            // Из плана — подраздел этой страницы (своей страницы у него нет): листать некуда, только назад в план.
            pages = List.of(section);
        }
        return new SectionReading(section, role, sections.findContent(id).orElse(null), Outline.trail(all, section),
                contents, List.copyOf(parts), Outline.neighbours(pages, id));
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
     * @return роль раздела в его источнике
     * @throws SectionNotFoundException если раздела нет
     */
    public SectionRole role(long id) {
        Section section = section(id);
        return Outline.roles(Outline.build(sections.findBySource(section.position().sourceId()))).get(id);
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
        List<Section> all = sections.findBySource(section.position().sourceId());
        return pageIn(all, Outline.roles(Outline.build(all)), id);
    }

    /**
     * @param all   все разделы источника
     * @param roles их роли
     * @param id    номер раздела
     * @return раздел, на странице которого он показан ({@link #pageOf}); -1, если раздела нет среди {@code all}
     */
    private static long pageIn(List<Section> all, Map<Long, SectionRole> roles, long id) {
        Map<Long, Section> byId = new HashMap<>();
        all.forEach(each -> byId.put(each.id(), each));
        Section page = byId.get(id);
        if (page == null) {
            return -1;
        }
        while (!roles.get(page.id()).hasPage()) {
            page = byId.get(page.position().parentId());
        }
        return page.id();
    }

    private void appendParts(List<OutlineNode> nodes, int level, List<SectionReading.Part> parts) {
        for (OutlineNode node : nodes) {
            long id = node.section().id();
            parts.add(new SectionReading.Part(node.section(), level, sections.findContent(id).orElse("")));
            appendParts(node.children(), Math.min(level + 1, 3), parts);
        }
    }

    /**
     * Весь раздел одним текстом для окна «Изменить раздел»: заголовок раздела — {@code #}, подразделы — {@code ##},
     * {@code ###} и т. д., под каждым его текст. Текст разделов с сайта переводится из HTML ({@link HtmlMarkdown}).
     *
     * @throws SectionNotFoundException если раздела нет
     */
    public String editorMarkdown(long id) {
        Section section = sections.findById(id).orElseThrow(() -> new SectionNotFoundException(id));
        OutlineNode root = new OutlineNode(section, Outline.childrenOf(sections.findBySource(section.position().sourceId()), id));
        StringBuilder text = new StringBuilder();
        appendEditable(root, 1, text);
        return text.toString().strip() + "\n";
    }

    private void appendEditable(OutlineNode node, int level, StringBuilder text) {
        long id = node.section().id();
        // Текст с сайта переводится из HTML; его заголовки опускаются ниже уровней разделов (####), иначе при
        // сохранении главы они стали бы разделами.
        String body = sections.findMarkdown(id).orElseGet(() -> Markdown.demoteHeadings(
                HtmlMarkdown.convert(sections.findContent(id).orElse("")), Markdown.SECTION_LEVELS + 1));
        text.append("#".repeat(Math.min(level, MAX_HEADING_LEVEL))).append(' ').append(node.section().heading().title()).append("\n\n");
        // Адрес страницы подраздела — пометкой под заголовком: при сохранении главы подраздел пересоздаётся с ним.
        String address = node.section().heading().address();
        if (level > 1 && address != null && address.startsWith("http")) {
            text.append(Markdown.originMark(address)).append("\n\n");
        }
        if (!body.isBlank()) {
            text.append(body.strip()).append("\n\n");
        }
        node.children().forEach(child -> appendEditable(child, level + 1, text));
    }

    /**
     * Сохраняет раздел из окна «Изменить раздел». Первый заголовок — название раздела, текст под ним — его текст;
     * более мелкие заголовки (два уровня) — подразделы: прежние подразделы удаляются, новые создаются по тексту
     * (вид — раздел текста). Вид и адрес самого раздела не меняются. Рисунки поддерева переходят в те разделы,
     * где на них ссылка; рисунки без ссылки удаляются. Всё — одной транзакцией.
     *
     * @throws SectionNotFoundException если раздела нет
     * @throws ImportException          если текст не начинается с заголовка или заголовков верхнего уровня больше одного
     */
    public void saveSection(long id, String markdown) {
        Section section = sections.findById(id).orElseThrow(() -> new SectionNotFoundException(id));
        Markdown.Split split = Markdown.split(markdown == null ? "" : markdown);
        // Уровни в окне правки ставит пользователь: «###» без «##» над ним — заголовок в тексте, а не раздел.
        List<Markdown.Part> parts = Markdown.nested(split.parts());
        boolean oneRoot = !parts.isEmpty() && parts.stream().filter(part -> part.depth() == 0).count() == 1
                && parts.getFirst().depth() == 0;
        if (!split.leading().isEmpty() || !oneRoot) {
            throw new ImportException("Текст раздела начинается с его заголовка «# Название», и такой заголовок один");
        }
        long sourceId = section.position().sourceId();
        List<OutlineNode> children = Outline.childrenOf(sections.findBySource(sourceId), id);
        transactions.executeWithoutResult(status -> {
            List<Long> subtree = new ArrayList<>(List.of(id));
            children.forEach(child -> collectIds(child, subtree));
            assets.detach(subtree);
            children.forEach(child -> sections.delete(child.section().id()));
            Markdown.Part root = parts.getFirst();
            sections.updateText(id, root.title(), root.markdown(), Markdown.toHtml(root.markdown()));
            attachImages(sourceId, id, root.markdown());
            saveParts(sourceId, id, parts.subList(1, parts.size()), false);
            assets.deleteDrafts(sourceId);
        });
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
     * Добавляет вставленный текст Markdown разделами источника: заголовки верхнего уровня становятся разделами
     * верхнего уровня (последними в оглавлении), следующие два уровня — их подразделами ({@link Markdown#split}).
     * У каждого раздела — свой текст под заголовком.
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
     * Как {@link #importText(long, String, boolean)}, но внутрь подтемы или главы. В подтему: верхние заголовки
     * текста — её главы, два следующих уровня — их разделы и подразделы. В главу: верхние заголовки — её разделы,
     * следующий уровень — подразделы. Новые разделы встают в конец родителя.
     *
     * @param parentId подтема или глава этого источника; {@code null} — верхний уровень источника
     * @throws ImportException если текст не начинается с заголовка или родитель — не подтема и не глава источника
     */
    public void importText(long sourceId, Long parentId, String markdown, boolean prerequisite) {
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        SectionRole parent = parentId == null ? null : parentRole(sourceId, parentId);
        int levels = parent == SectionRole.CHAPTER ? Markdown.SECTION_LEVELS - 1 : Markdown.SECTION_LEVELS;
        Markdown.Split split = Markdown.split(markdown, levels);
        if (!split.leading().isEmpty() || split.parts().isEmpty()) {
            throw new ImportException("Начните текст с заголовка — строки «# Название»: из заголовков строится оглавление");
        }
        List<Markdown.Part> parts = parentId == null ? split.parts() : split.parts().stream()
                .map(part -> new Markdown.Part(part.title(), part.depth() + 1, part.markdown(), part.origin())).toList();
        transactions.executeWithoutResult(status -> {
            saveParts(sourceId, parentId, parts, prerequisite && parentId == null);
            assets.deleteDrafts(sourceId);
        });
    }

    /**
     * Добавляет подтему — в конец верхнего уровня источника или подтемы. Подтема группирует главы и другие подтемы;
     * у неё может быть вводный текст.
     *
     * @param parentId     подтема этого источника или {@code null} — верхний уровень
     * @param title        название
     * @param origin       адрес страницы вводного текста («Открыть оригинал») или {@code null}
     * @param html         очищенный HTML вводного текста или {@code null}; черновые рисунки источника, на которые он
     *                     ссылается ({@code /assets/N}), отдаются подтеме, остальные удаляются
     * @param prerequisite подтема верхнего уровня — пререквизит источника
     * @return номер подтемы
     * @throws ImportException если название пусто или родитель — не подтема источника
     */
    public long addSubtopic(long sourceId, Long parentId, String title, String origin, String html, boolean prerequisite) {
        sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        if (title == null || title.isBlank()) {
            throw new ImportException("Введите название подтемы");
        }
        if (parentId != null && parentRole(sourceId, parentId) != SectionRole.SUBTOPIC) {
            throw new ImportException("Подтема добавляется в источник или в другую подтему");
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

    /** @return роль родителя, в который добавляется текст или подтема: подтема или глава этого источника */
    private SectionRole parentRole(long sourceId, long parentId) {
        Section parent = section(parentId);
        SectionRole role = role(parentId);
        if (parent.position().sourceId() != sourceId || role != SectionRole.SUBTOPIC && role != SectionRole.CHAPTER) {
            throw new ImportException("Добавлять можно в подтему или главу этого источника");
        }
        return role;
    }

    /**
     * Разделы текста по порядку; родитель раздела — последний раздел уровнем выше. Черновые рисунки фрагмента,
     * на которые ссылается текст раздела, отдаются разделу; остальные черновые рисунки источника удаляются.
     */
    private void saveParts(long sourceId, Long rootId, List<Markdown.Part> parts, boolean prerequisite) {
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
