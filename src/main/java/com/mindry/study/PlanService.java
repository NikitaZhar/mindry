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
import com.mindry.library.SectionNotFoundException;
import com.mindry.library.SectionService;
import com.mindry.quiz.BlockState;
import com.mindry.quiz.QuizService;
import com.mindry.text.Markdown;

/**
 * План темы обучения — текст Markdown, составляется вручную в редакторе (технический проект §3б, п. 2–3; разбор текста —
 * {@link PlanText}): сохранение со сверкой пунктов по названиям, план для страницы, добавление
 * разделов библиотеки.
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
     * @param topicId номер темы
     * @return текст плана для редактора; пустой, если плана нет
     * @throws TopicNotFoundException если темы нет
     */
    public String text(long topicId) {
        return repository.findPlan(topicId).orElseThrow(() -> new TopicNotFoundException(topicId));
    }

    /**
     * Заменяет текст плана; пробелы и пустые строки по краям убираются, верхний уровень становится {@code #}
     * ({@link PlanText#withTopLevel}), ссылки на разделы — короткими ({@link PlanText#withShortLinks}).
     * Пункты плана сверяются с сохранёнными по названиям ({@link ItemMatch}): тот же
     * пункт сохраняет номер, получая новое место и название, новый — новый номер, ушедший из текста удаляется. Всё —
     * одной транзакцией: пункты и текст плана не расходятся.
     *
     * @param topicId номер темы
     * @param plan    текст из редактора; {@code null} — пустой план
     * @throws TopicNotFoundException если темы нет
     */
    public void save(long topicId, String plan) {
        String written = plan == null ? "" : plan.strip();
        String text = PlanText.withTopLevel(PlanText.withShortLinks(written, books(written)));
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

    /** @return разделы источника, которые можно добавить в план, — без подразделов ({@link PlanOutline}) */
    public List<OutlineNode> outline(long sourceId) {
        return PlanOutline.of(sections.outline(sourceId));
    }

    /**
     * @return то же для одного раздела: он и разделы под ним
     * @throws SectionNotFoundException если раздела нет или это подраздел
     */
    public OutlineNode outline(long sourceId, long sectionId) {
        return PlanOutline.find(outline(sourceId), sectionId).orElseThrow(() -> new SectionNotFoundException(sectionId));
    }

    /**
     * Добавляет разделы источника в план (§225): новыми пунктами — заголовок и ссылка, вложенность как в источнике,
     * уровнем ниже выбранного заголовка — или материалом к пункту — только ссылки. Библиотека не меняется.
     *
     * @throws TopicNotFoundException если темы нет
     * @throws PlanException          если ничего не отмечено, у материала не выбран пункт или план с открытия окна
     *                                изменился: заголовка с этим номером и названием нет
     */
    public void add(long topicId, PlanAddForm form) {
        PlanAddition addition = new PlanAddition(outline(form.source()), Set.copyOf(form.sections()));
        if (addition.count() == 0) {
            throw new PlanException("Отметьте разделы, которые добавить в план");
        }
        transactions.executeWithoutResult(status -> {
            String plan = text(topicId);
            PlanText.Place place = place(plan, form.place());
            if (form.material() && place == null) {
                throw new PlanException("Выберите пункт плана, к которому добавить материал");
            }
            String block = form.material() ? addition.materials() : addition.items(place == null ? 1 : place.level() + 1);
            save(topicId, PlanText.withAdded(plan, place == null ? PlanText.END : place.number(), block, form.material()));
        });
    }

    /** @return заголовок плана по значению {@link PlanAddForm#place}; {@code null} — в конец плана */
    private static PlanText.Place place(String plan, String value) {
        if (value.isEmpty()) {
            return null;
        }
        return PlanText.places(plan).stream().filter(each -> value.equals(each.number() + ":" + each.title())).findFirst()
                .orElseThrow(() -> new PlanException("План с тех пор изменился — выберите место ещё раз"));
    }

    /** @return номер раздела → его книга — для разделов, на которые ссылается текст плана; удалённых нет */
    private Map<Long, String> books(String plan) {
        return sections.books(PlanText.sectionIds(plan));
    }

    /**
     * Предпросмотр текста плана: ссылки на разделы — как на странице плана (§229).
     *
     * @param plan текст из редактора
     * @return очищенный HTML с номерами строк блоков ({@link Markdown#previewHtml})
     */
    public String preview(String plan) {
        Map<Long, String> books = books(plan);
        return withLibraryMarks(Markdown.previewHtml(
                PlanText.withDeletedMarked(PlanText.withShownLinks(plan, books), books.keySet())));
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
        Map<Long, String> books = books(text);
        View view = new View(topicId, books, quiz.states(books.keySet()), sections.withConcepts(books.keySet()));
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
        return new Plan(html(outline.leading(), view), list);
    }

    /**
     * Что нужно для показа текста плана: тема, книги разделов, которые в библиотеке есть, вопросы по ним и разделы с
     * ключевыми понятиями (§238).
     */
    private record View(long topicId, Map<Long, String> books, Map<Long, BlockState> quiz, Set<Long> prepared) {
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
        List<PlanText.Piece> pieces = PlanText.pieces(markdown);
        List<PlanText.Link> links = pieces.stream().map(PlanText.Piece::link).filter(Objects::nonNull).toList();
        return pieces.stream()
                .map(piece -> piece.link() == null
                        ? new Plan.Part(html(piece.markdown(), view), null)
                        : new Plan.Part(null, new Plan.Block(piece.link(), view.books().get(piece.link().sectionId()),
                                PlanText.label(piece.link(), links, view.books()),
                                view.quiz().getOrDefault(piece.link().sectionId(), BlockState.EMPTY),
                                view.prepared().contains(piece.link().sectionId()))))
                .toList();
    }

    /**
     * @return HTML текста; ссылки на разделы библиотеки — с пометкой плана ({@link PlanText#withPlanContext}); значок
     *         материала из библиотеки — метка «Библиотека» ({@code span.library-mark}, §103, §110)
     */
    private static String html(String markdown, View view) {
        return markdown.isEmpty() ? ""
                : withLibraryMarks(Markdown.toHtml(PlanText.withPlanContext(
                        PlanText.withDeletedMarked(markdown, view.books().keySet()), view.topicId())));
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
