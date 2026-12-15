package com.mindry.study;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import com.mindry.quiz.BlockState;
import com.mindry.quiz.QuizService;
import com.mindry.text.Markdown;

/**
 * План темы обучения — текст Markdown, составляется вручную в редакторе (технический проект §3б, п. 2–3; разбор текста —
 * {@link PlanText}): сохранение со сверкой пунктов по названиям, план для страницы, выбор материала из
 * библиотеки.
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
    private final QuizService quiz;
    private final TransactionTemplate transactions;

    public PlanService(PlanRepository repository, ItemRepository items, SectionService sections,
                       QuizService quiz, TransactionTemplate transactions) {
        this.repository = repository;
        this.items = items;
        this.sections = sections;
        this.quiz = quiz;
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
     * План для страницы (§213): два верхних уровня заголовков — список слева, всё глубже — подразделы справа.
     *
     * @param topicId номер темы — для пометки ссылок на разделы библиотеки ({@link PlanText#withPlanContext})
     * @param text    сохранённый текст плана ({@link #text})
     * @return план; пустой, если текст пуст
     */
    public Plan plan(long topicId, String text) {
        PlanText.Outline outline = PlanText.outline(text);
        Set<Long> linked = PlanText.sectionIds(text);
        Set<Long> existing = linked.isEmpty() ? Set.of() : sections.existing(linked);
        View view = new View(topicId, existing, quiz.states(existing));
        List<Plan.Item> list = new ArrayList<>();
        int number = 1;
        for (PlanText.Section top : outline.sections()) {
            List<Plan.Item> children = new ArrayList<>();
            int topNumber = number++;
            for (PlanText.Section item : top.children()) {
                List<Plan.Section> content = new ArrayList<>(List.of(new Plan.Section(null, parts(item.markdown(), view))));
                item.children().forEach(child -> collect(child, view, content));
                children.add(item(number++, item.title(), content, List.of()));
            }
            list.add(item(topNumber, top.title(), List.of(new Plan.Section(null, parts(top.markdown(), view))), children));
        }
        return new Plan(html(outline.leading(), topicId, existing), list);
    }

    /** Что нужно для показа текста плана: тема, разделы библиотеки, которые есть, и вопросы по ним. */
    private record View(long topicId, Set<Long> existing, Map<Long, BlockState> quiz) {
    }

    /** Подраздел и всё, что под ним, — подряд, каждый под своим названием. */
    private static void collect(PlanText.Section section, View view, List<Plan.Section> content) {
        List<Plan.Part> parts = parts(section.markdown(), view);
        // Заголовок только над другими заголовками — без «нет теории»: теория у них.
        if (!parts.isEmpty() || section.isItem()) {
            content.add(new Plan.Section(section.title(), parts));
        }
        section.children().forEach(child -> collect(child, view, content));
    }

    /** Строка списка слева: содержимое — без пустого безымянного подраздела. */
    private static Plan.Item item(int number, String title, List<Plan.Section> content, List<Plan.Item> children) {
        List<Plan.Section> shown = content.stream()
                .filter(section -> section.title() != null || !section.parts().isEmpty()).toList();
        boolean repeat = children.stream().anyMatch(Plan.Item::repeat)
                || shown.stream().flatMap(section -> section.parts().stream()).map(Plan.Part::block)
                        .filter(Objects::nonNull).anyMatch(block -> block.quiz().toRepeat());
        // Пункт без всего (ещё не заполнен) — не группа: справа «нет теории».
        boolean unfilled = shown.isEmpty() && children.isEmpty();
        return new Plan.Item(number, title, repeat, unfilled ? content : shown, children);
    }

    private static List<Plan.Part> parts(String markdown, View view) {
        return PlanText.pieces(markdown).stream()
                .map(piece -> piece.link() == null
                        ? new Plan.Part(html(piece.markdown(), view.topicId(), view.existing()), null)
                        : new Plan.Part(null, block(piece.link(), view)))
                .toList();
    }

    private static Plan.Block block(PlanText.Link link, View view) {
        return new Plan.Block(link, view.existing().contains(link.sectionId()),
                view.quiz().getOrDefault(link.sectionId(), BlockState.EMPTY));
    }

    /**
     * @return HTML текста; ссылки на разделы библиотеки — с пометкой плана ({@link PlanText#withPlanContext}); значок
     *         материала из библиотеки — метка «Библиотека» ({@code span.library-mark}, §103, §110)
     */
    private static String html(String markdown, long topicId, Set<Long> existing) {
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
