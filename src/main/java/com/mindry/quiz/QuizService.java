package com.mindry.quiz;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindry.library.ImportException;
import com.mindry.library.OutlineNode;
import com.mindry.library.Section;
import com.mindry.library.SectionService;
import com.mindry.library.SectionsChanged;

/**
 * Блоки вопросов (технический проект §0б, п. 11–16): флажок «Вопросы» на узле, текст блока для подготовки вопросов,
 * загрузка файла с проверкой правил, прохождение и повторение. Блок покрывает текст узла с флажком и всё под ним;
 * вложенных блоков нет. Одинаково у книг и материалов с сайта.
 */
@Service
public class QuizService {

    /** Строка, которой в тексте вопроса начинается и заканчивается блок кода, как в Markdown (§252). */
    private static final String CODE_FENCE = "```";

    private final QuizRepository questions;
    private final SectionService sections;
    private final ObjectMapper json;
    private final TransactionTemplate transactions;
    private final Clock clock;

    /** Конструктор для Spring: конструкторов два, второй — с часами для теста. */
    @Autowired
    public QuizService(QuizRepository questions, SectionService sections, ObjectMapper json,
                       TransactionTemplate transactions) {
        this(questions, sections, json, transactions, Clock.systemDefaultZone());
    }

    QuizService(QuizRepository questions, SectionService sections, ObjectMapper json,
                TransactionTemplate transactions, Clock clock) {
        this.questions = questions;
        this.sections = sections;
        this.json = json;
        this.transactions = transactions;
        this.clock = clock;
    }

    /**
     * Сохраняет узел из окна «Изменить» ({@link SectionService#saveSection}) и его флажок «Вопросы» — поставлен
     * ({@link #addBlock}) или снят ({@link #removeBlock}) — одной транзакцией. Правила флажка проверяются по уже новому
     * тексту (флажок и текст ставятся вместе); при отказе не сохраняется ничего — ни текст, ни флажок.
     *
     * @param quiz флажок в окне «Изменить»
     * @throws QuizException   если флажок поставить нельзя (п. 12)
     * @throws ImportException если текст не начинается с заголовка узла
     */
    public void saveNode(long id, String markdown, boolean quiz) {
        transactions.executeWithoutResult(status -> {
            boolean flagged = sections.section(id).quiz();
            sections.saveSection(id, markdown);
            if (quiz && !flagged) {
                addBlock(id);
            } else if (!quiz && flagged) {
                removeBlock(id);
            }
        });
    }

    /**
     * Ставит флажок «Вопросы». Блоки под узлом собираются в его блок: их вопросы с историей ответов переходят
     * в него, их флажки снимаются (перенос флажка вверх, п. 15).
     *
     * @throws QuizException если узел — заголовок внутри текста, уже в блоке (свой флажок или флажок выше) или ни у
     *                       него, ни под ним нет текста (п. 12)
     */
    public void addBlock(long nodeId) {
        requireFree(sections.section(nodeId));
        transactions.executeWithoutResult(status -> {
            for (Section below : sections.blocksBelow(nodeId)) {
                questions.moveBlock(below.id(), nodeId);
                sections.setQuiz(below.id(), false);
            }
            sections.setQuiz(nodeId, true);
        });
    }

    /** Узел может получить свой блок вопросов: своя страница, вне других блоков, есть текст (п. 12). */
    private void requireFree(Section node) {
        long nodeId = node.id();
        String title = node.heading().title();
        if (!node.page()) {
            throw new QuizException(List.of("«" + title + "» — заголовок внутри текста: блок вопросов вставляется в узел со своей страницей."));
        }
        sections.blockOf(nodeId).ifPresent(owner -> {
            throw new QuizException(List.of(owner.id() == nodeId
                    ? "У «" + title + "» уже есть блок вопросов."
                    : "«" + title + "» уже в блоке вопросов «" + owner.heading().title()
                      + "»; вложенных блоков нет — сначала разделите тот блок по разделам или уберите его вопросы."));
        });
        if (!sections.hasTextIn(nodeId)) {
            throw new QuizException(List.of("Ни у «" + title + "», ни под ним нет текста для вопросов."));
        }
    }

    /**
     * Снимает флажок «Вопросы»: вопросы блока и история ответов удаляются (п. 14).
     *
     * @throws QuizException если у узла нет флажка
     */
    public void removeBlock(long nodeId) {
        requireBlock(nodeId);
        transactions.executeWithoutResult(status -> {
            questions.deleteBlock(nodeId);
            sections.setQuiz(nodeId, false);
        });
    }

    /**
     * Переносит флажок «Вопросы» с узла на отдельные узлы прямо под ним, у которых есть текст
     * ({@link SectionService#splitTargets}). Каждый вопрос с историей ответов переходит в блок, который покрывает его
     * заголовок; вопрос к тексту самого узла (его название или заголовок внутри его текста) удаляется (п. 15).
     *
     * @return сколько вопросов удалено
     * @throws QuizException если у узла нет флажка или под ним нет узлов с текстом
     */
    public int splitBlock(long nodeId) {
        Section node = requireBlock(nodeId);
        List<Section> targets = sections.splitTargets(nodeId);
        if (targets.isEmpty()) {
            throw new QuizException(List.of("Под «" + node.heading().title() + "» нет разделов с текстом, на которые перенести вопросы."));
        }
        Map<String, Long> target = new HashMap<>();
        for (Section each : targets) {
            target.putIfAbsent(normal(each.heading().title()), each.id());
            sections.subtree(each.id()).forEach(child -> collect(child, each.id(), target));
        }
        return transactions.execute(status -> {
            Map<Long, Integer> nextOrd = new HashMap<>();
            int removed = 0;
            for (QuizQuestion question : questions.findByBlock(nodeId)) {
                Long to = target.get(normal(question.item().section()));
                if (to == null) {
                    questions.delete(question.id());
                    removed++;
                } else {
                    questions.moveQuestion(question.id(), to, nextOrd.merge(to, 1, Integer::sum) - 1);
                }
            }
            targets.forEach(each -> sections.setQuiz(each.id(), true));
            sections.setQuiz(nodeId, false);
            return removed;
        });
    }

    private static void collect(OutlineNode node, long targetId, Map<String, Long> target) {
        target.putIfAbsent(normal(node.section().heading().title()), targetId);
        node.children().forEach(child -> collect(child, targetId, target));
    }

    /**
     * Заголовки узлов источника изменились: вопросы, чьих заголовков в блоке больше нет, удаляются (п. 16).
     * Слушатель события Spring — вызывается тут же, в потоке того, кто сообщил.
     */
    @EventListener
    public void sectionsChanged(SectionsChanged event) {
        questions.prune(event.sourceId());
    }

    /** @return текст узла со всем, что под ним, в Markdown — для подготовки вопросов; вопросов у узла может ещё не быть */
    public String blockText(long blockId) {
        return sections.blockMarkdown(blockId);
    }

    /**
     * Загружает файл вопросов блока. Файл проверяется целиком ({@link QuizAudit}, название узла с флажком, разделы и их
     * покрытие); при нарушениях не сохраняется ничего. Повторение всех вопросов начинается заново (решение владельца
     * 22.12.2026, §250); у вопроса с тем же текстом остаётся комментарий; вопросы, которых в файле нет, удаляются.
     * Вопросов у узла ещё не было — он становится блоком вопросов (§215), если может ({@link #requireFree}) и у узлов под
     * ним своих вопросов нет: иначе они попали бы под замену.
     *
     * @return число вопросов
     * @throws QuizException со списком нарушений
     */
    public int load(long blockId, byte[] file) {
        Section block = sections.section(blockId);
        if (!block.quiz()) {
            requireFree(block);
            List<Section> below = sections.blocksBelow(blockId);
            if (!below.isEmpty()) {
                throw new QuizException(List.of("Вопросы уже есть у разделов под «" + block.heading().title() + "»: "
                        + below.stream().map(each -> "«" + each.heading().title() + "»").collect(Collectors.joining(", ")) + "."));
            }
        }
        QuizFile quiz;
        try {
            quiz = json.readValue(file, QuizFile.class);
        } catch (IOException unreadable) {
            throw new QuizException(List.of("Файл не читается как JSON вопросов: " + unreadable.getMessage()));
        }
        List<String> problems = new ArrayList<>();
        String title = block.heading().title();
        if (quiz.chapter() == null || !normal(quiz.chapter()).equals(normal(title))) {
            problems.add("Файл для «" + quiz.chapter() + "», а загружается в «" + title + "».");
        }
        problems.addAll(QuizAudit.check(quiz));
        List<OutlineNode> subtree = sections.subtree(blockId);
        if (problems.isEmpty()) {
            checkSections(quiz, block, subtree, problems);
        }
        if (!problems.isEmpty()) {
            throw new QuizException(problems);
        }
        transactions.executeWithoutResult(status -> {
            if (!block.quiz()) {
                sections.setQuiz(blockId, true);
            }
            for (int ord = 0; ord < quiz.questions().size(); ord++) {
                questions.save(blockId, ord, quiz.questions().get(ord));
            }
            questions.deleteOthers(blockId, quiz.questions().stream().map(item -> item.question().strip()).toList());
        });
        return quiz.questions().size();
    }

    /**
     * Раздел вопроса — сам узел с флажком (его вводный текст; технический проект §0б, п. 13) или узел и заголовок под
     * ним; у каждого узла под ним с текстом есть хотя бы один вопрос (о нём самом или о его подразделах) — правило
     * полноты. Вопрос к вводному тексту узла с флажком разрешён, но не обязателен (решение владельца 02.12).
     */
    private void checkSections(QuizFile quiz, Section block, List<OutlineNode> subtree, List<String> problems) {
        Map<String, Long> byTitle = titles(block, subtree);
        Map<Long, Integer> asked = new HashMap<>();
        for (int index = 0; index < quiz.questions().size(); index++) {
            QuizFile.Item item = quiz.questions().get(index);
            Long section = byTitle.get(normal(item.section()));
            if (section == null) {
                problems.add("Вопрос " + (index + 1) + ": раздела «" + item.section().strip() + "» в блоке нет.");
            } else {
                asked.merge(section, 1, Integer::sum);
            }
        }
        for (OutlineNode node : subtree) {
            if (hasText(node) && count(node, asked) == 0) {
                problems.add("К разделу «" + node.section().heading().title() + "» нет вопросов.");
            }
        }
    }

    private boolean hasText(OutlineNode node) {
        return sections.hasText(node.section().id()) || node.children().stream().anyMatch(this::hasText);
    }

    private static int count(OutlineNode node, Map<Long, Integer> asked) {
        return asked.getOrDefault(node.section().id(), 0)
                + node.children().stream().mapToInt(child -> count(child, asked)).sum();
    }

    /**
     * @return вопросы для прохождения, по порядку файла: те, что пора повторить; если таких нет — все вопросы блока
     */
    public List<QuizCard> session(long blockId) {
        Section block = requireBlock(blockId);
        LocalDateTime now = LocalDateTime.now(clock);
        List<QuizQuestion> all = questions.findByBlock(blockId);
        List<QuizQuestion> due = all.stream().filter(question -> isDue(question, now)).toList();
        Map<String, Long> byTitle = titles(block, sections.subtree(blockId));
        return (due.isEmpty() ? all : due).stream()
                .map(question -> new QuizCard(question.id(), byTitle.get(normal(question.item().section())), question.item(),
                        question.comment()))
                .toList();
    }

    /** @return сколько вопросов у блока всего и сколько пора повторить */
    public Counts counts(long blockId) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<QuizQuestion> all = questions.findByBlock(blockId);
        int due = (int) all.stream().filter(question -> isDue(question, now)).count();
        return new Counts(all.size(), due);
    }

    /**
     * Вопрос в списке страницы «Вопросы».
     *
     * @param due пора показать: новый или срок повторения подошёл
     */
    public record Listed(QuizQuestion question, boolean due) {
    }

    /** @return вопросы узла по порядку файла; пусто, если их нет */
    public List<Listed> list(long blockId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return questions.findByBlock(blockId).stream()
                .map(question -> new Listed(question, isDue(question, now))).toList();
    }

    /**
     * @return вопрос
     * @throws QuizException если вопроса нет
     */
    public QuizQuestion question(long id) {
        return questions.findById(id).orElseThrow(() -> new QuizException(List.of("Вопроса " + id + " нет.")));
    }

    /**
     * Правит вопрос (§215): по тем же правилам, что при загрузке файла ({@link QuizAudit}); повторение и комментарий
     * остаются. Переносы строк в вариантах становятся пробелами: в базе варианты разделены переносом; в тексте
     * вопроса — тоже, если в нём нет блока кода (§252).
     *
     * @param item новое содержимое; раздел — прежний
     * @throws QuizException со списком нарушений или если вопроса нет
     */
    public void edit(long id, QuizFile.Item item) {
        QuizQuestion old = question(id);
        QuizFile.Item edited = new QuizFile.Item(old.item().section(), questionText(item.question()),
                item.options().stream().map(QuizService::oneLine).toList(), item.answer(),
                item.explanation() == null ? "" : item.explanation().strip());
        List<String> problems = new ArrayList<>(QuizAudit.check(edited));
        if (questions.findByBlock(old.blockId()).stream()
                .anyMatch(other -> other.id() != id && normal(other.item().question()).equals(normal(edited.question())))) {
            problems.add("такой вопрос уже есть");
        }
        if (!problems.isEmpty()) {
            throw new QuizException(problems);
        }
        questions.update(id, edited);
    }

    /** Удаляет вопрос с историей ответов. */
    public void delete(long id) {
        questions.delete(id);
    }

    /** @return текст вопроса после правки: с блоком кода — со своими строками (браузер шлёт переносы как CR LF), без него — одной строкой */
    private static String questionText(String text) {
        return text != null && text.contains(CODE_FENCE) ? text.strip().replace("\r\n", "\n") : oneLine(text);
    }

    private static String oneLine(String text) {
        return text == null ? "" : text.strip().replaceAll("\\s*\\R\\s*", " ");
    }

    /** @return состояние вопросов узлов сейчас — для плана обучения (§213); узел без вопросов не попадает */
    public Map<Long, BlockState> states(Set<Long> nodeIds) {
        return nodeIds.isEmpty() ? Map.of() : questions.states(nodeIds, LocalDateTime.now(clock));
    }

    /**
     * @param total всего вопросов
     * @param due   пора повторить
     */
    public record Counts(int total, int due) {
    }

    /**
     * Записывает ответ: новая коробка и время следующего показа ({@link Review}).
     *
     * @throws QuizException если вопроса нет
     */
    public void answer(long questionId, boolean correct) {
        QuizQuestion question = question(questionId);
        int box = Review.nextBox(question.repetition().box(), correct);
        questions.updateReview(questionId, box, Review.nextReview(box, LocalDateTime.now(clock)));
    }

    /** Сохраняет комментарий к вопросу; пустой — удаляет. */
    public void comment(long questionId, String comment) {
        questions.updateComment(questionId, comment);
    }

    /**
     * @return сколько вопросов пора повторить — у каждого блока источника и у каждого узла над блоками (сумма);
     *         разделы без таких вопросов не попадают
     */
    public Map<Long, Integer> due(long sourceId) {
        Map<Long, Integer> byChapter = questions.dueByBlock(sourceId, LocalDateTime.now(clock));
        Map<Long, Integer> due = new HashMap<>();
        sections.outline(sourceId).forEach(node -> sum(node, byChapter, due));
        return due;
    }

    private static int sum(OutlineNode node, Map<Long, Integer> byChapter, Map<Long, Integer> due) {
        int total = byChapter.getOrDefault(node.section().id(), 0);
        for (OutlineNode child : node.children()) {
            total += sum(child, byChapter, due);
        }
        if (total > 0) {
            due.put(node.section().id(), total);
        }
        return total;
    }

    private static boolean isDue(QuizQuestion question, LocalDateTime now) {
        return Review.isDue(question.repetition().box(), question.repetition().nextReview(), now);
    }

    private Section requireBlock(long nodeId) {
        Section section = sections.section(nodeId);
        if (!section.quiz()) {
            throw new QuizException(List.of("У «" + section.heading().title() + "» нет блока вопросов."));
        }
        return section;
    }

    /**
     * @return раздел блока по названию: узлы и заголовки под узлом с флажком, затем он сам. Узел под ним с тем же
     *         названием, что у блока, остаётся разделом своих вопросов
     */
    private static Map<String, Long> titles(Section block, List<OutlineNode> nodes) {
        Map<String, Long> titles = new HashMap<>();
        collect(nodes, titles);
        titles.putIfAbsent(normal(block.heading().title()), block.id());
        return titles;
    }

    private static void collect(List<OutlineNode> nodes, Map<String, Long> titles) {
        for (OutlineNode node : nodes) {
            titles.putIfAbsent(normal(node.section().heading().title()), node.section().id());
            collect(node.children(), titles);
        }
    }

    private static String normal(String text) {
        return text == null ? "" : text.strip().replaceAll("[\\s\\u00A0]+", " ").toLowerCase(Locale.ROOT);
    }
}
