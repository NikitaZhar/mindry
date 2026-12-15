package com.mindry.study;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.TextNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.mindry.library.OutlineNode;
import com.mindry.library.SectionService;
import com.mindry.library.Source;
import com.mindry.text.Markdown;

/**
 * План темы обучения — текст Markdown, составляется вручную в редакторе (технический проект §3б, п. 2–3; разбор текста —
 * {@link PlanText}): сохранение со сверкой пунктов по названиям, дерево для страницы, выбор материала из библиотеки.
 */
@Service
public class PlanService {

    /** Класс метки материала из библиотеки в HTML плана — для оформления. */
    private static final String LIBRARY_MARK_CLASS = "library-mark";
    /** Метка вместо значка при показе плана: видно, что материал — из Библиотеки, а не просто книга (§110). */
    private static final String LIBRARY_MARK_LABEL = "Библиотека";
    /** Значок как разделитель текста ({@link String#split}): без особых знаков регулярного выражения. */
    private static final String LIBRARY_MARK_SPLIT = java.util.regex.Pattern.quote(PlanText.LIBRARY_MARK);

    private final PlanRepository repository;
    private final ItemRepository items;
    private final SectionService sections;
    private final TransactionTemplate transactions;

    public PlanService(PlanRepository repository, ItemRepository items, SectionService sections,
                       TransactionTemplate transactions) {
        this.repository = repository;
        this.items = items;
        this.sections = sections;
        this.transactions = transactions;
    }

    /**
     * Оглавление источника библиотеки для окна «Вставить из библиотеки»: у каждого раздела — строка плана со
     * ссылкой на него.
     *
     * @param source источник библиотеки
     * @return разделы верхнего уровня с вложенными; пусто, если оглавление не загружено
     */
    public List<LibraryChoice> libraryChoices(Source source) {
        return choices(sections.outline(source.id()), source.card().title());
    }

    private static List<LibraryChoice> choices(List<OutlineNode> nodes, String source) {
        return nodes.stream()
                .map(node -> new LibraryChoice(node.section().heading().title(),
                        PlanText.libraryLine(node.section().heading().title(), node.section().id(), source),
                        choices(node.children(), source)))
                .toList();
    }

    /**
     * @param topicId номер темы
     * @return текст плана для редактора; пустой, если плана нет
     * @throws TopicNotFoundException если темы нет
     */
    public String text(long topicId) {
        return repository.findPlan(topicId).orElseThrow(() -> new TopicNotFoundException(topicId));
    }

    /**
     * Заменяет текст плана; пробелы и пустые строки по краям убираются, верхний уровень становится {@code #}
     * ({@link PlanText#withTopLevel}). Пункты плана сверяются с сохранёнными по названиям ({@link ItemMatch}): тот же
     * пункт сохраняет номер, получая новое место и название, новый — новый номер, ушедший из текста удаляется. Всё —
     * одной транзакцией: пункты и текст плана не расходятся.
     *
     * @param topicId номер темы
     * @param plan    текст из редактора; {@code null} — пустой план
     * @throws TopicNotFoundException если темы нет
     */
    public void save(long topicId, String plan) {
        String text = PlanText.withTopLevel(plan == null ? "" : plan.strip());
        List<String> titles = PlanText.itemTitles(text);
        transactions.executeWithoutResult(status -> {
            if (repository.findPlan(topicId).isEmpty()) {
                throw new TopicNotFoundException(topicId);
            }
            List<ItemRepository.StoredItem> stored = items.list(topicId);
            int[] matched = ItemMatch.match(stored.stream().map(ItemRepository.StoredItem::title).toList(), titles);
            repository.updatePlan(topicId, text);
            Set<Long> removed = new HashSet<>();
            stored.forEach(item -> removed.add(item.id()));
            for (int ord = 0; ord < titles.size(); ord++) {
                if (matched[ord] == ItemMatch.NEW) {
                    items.insert(topicId, ord, titles.get(ord));
                } else {
                    ItemRepository.StoredItem item = stored.get(matched[ord]);
                    // Сохранённые пункты идут по ord подряд с 0: то же место и название — писать нечего.
                    if (matched[ord] != ord || !item.title().equals(titles.get(ord))) {
                        items.update(item.id(), ord, titles.get(ord));
                    }
                    removed.remove(item.id());
                }
            }
            if (!removed.isEmpty()) {
                items.delete(topicId, removed);
            }
        });
    }

    /**
     * Дерево плана для страницы. Ссылка на удалённый раздел библиотеки — названием без ссылки с пометкой «раздел
     * удалён» ({@link PlanText#withDeletedMarked}).
     *
     * @param topicId номер темы — для пометки ссылок на разделы библиотеки ({@link PlanText#withPlanContext})
     * @param text    сохранённый текст плана ({@link #text})
     * @return дерево с HTML текста узлов; пустой план, если текст пуст
     */
    public Plan plan(long topicId, String text) {
        PlanText.Outline outline = PlanText.outline(text);
        java.util.Set<Long> linked = PlanText.sectionIds(text);
        java.util.Set<Long> existing = linked.isEmpty() ? java.util.Set.of() : sections.existing(linked);
        return new Plan(html(outline.leading(), topicId, existing), items(outline.sections(), topicId, existing));
    }

    private static List<PlanItem> items(List<PlanText.Section> sections, long topicId, java.util.Set<Long> existing) {
        return sections.stream()
                .map(section -> new PlanItem(section.title(), html(section.markdown(), topicId, existing),
                        items(section.children(), topicId, existing)))
                .toList();
    }

    /**
     * @return HTML текста; ссылки на разделы библиотеки — с пометкой плана ({@link PlanText#withPlanContext}); значок
     *         материала из библиотеки — метка «Библиотека» ({@code span.library-mark}, §103, §110)
     */
    private static String html(String markdown, long topicId, java.util.Set<Long> existing) {
        return markdown.isEmpty() ? ""
                : withLibraryMarks(Markdown.toHtml(PlanText.withPlanContext(PlanText.withDeletedMarked(markdown, existing), topicId)));
    }

    /**
     * Значок материала из библиотеки в тексте заменяется меткой «Библиотека» ({@code span.library-mark}); в значениях
     * атрибутов (адрес, подпись ссылки) значок остаётся как есть — замена строки по всему HTML разорвала бы атрибут.
     * В сохранённом тексте плана значок не меняется.
     *
     * @param html очищенный HTML ({@link Markdown#toHtml})
     * @return тот же HTML; без значка — без изменений
     */
    private static String withLibraryMarks(String html) {
        if (!html.contains(PlanText.LIBRARY_MARK)) {
            return html;
        }
        Document document = Jsoup.parseBodyFragment(html);
        document.outputSettings().prettyPrint(false);
        List<TextNode> texts = new ArrayList<>();
        document.body().traverse((node, depth) -> {
            if (node instanceof TextNode text && text.getWholeText().contains(PlanText.LIBRARY_MARK)) {
                texts.add(text);
            }
        });
        // Текст с значком заменяется кусками: текст — метка в span — текст …; значок в начале или в конце узла —
        // пустой кусок не вставляется.
        for (TextNode text : texts) {
            String[] pieces = text.getWholeText().split(LIBRARY_MARK_SPLIT, -1);
            for (int index = 0; index < pieces.length; index++) {
                if (index > 0) {
                    text.before(new Element("span").addClass(LIBRARY_MARK_CLASS).text(LIBRARY_MARK_LABEL));
                }
                if (!pieces[index].isEmpty()) {
                    text.before(new TextNode(pieces[index]));
                }
            }
            text.remove();
        }
        return document.body().html();
    }
}
