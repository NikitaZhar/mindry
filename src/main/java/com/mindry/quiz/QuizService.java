package com.mindry.quiz;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindry.library.OutlineNode;
import com.mindry.library.Section;
import com.mindry.library.SectionRole;
import com.mindry.library.SectionService;

/**
 * Вопросы главы: текст главы для их подготовки, загрузка файла с проверкой правил, прохождение и повторение.
 * Вопросы есть только у главы — одинаково у главы книги и модуля с сайта.
 */
@Service
public class QuizService {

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
     * @return текст главы в Markdown со всеми разделами — для подготовки вопросов
     * @throws QuizException если раздел не глава
     */
    public String chapterText(long chapterId) {
        requireChapter(chapterId);
        return sections.editorMarkdown(chapterId);
    }

    /**
     * Загружает файл вопросов главы. Файл проверяется целиком ({@link QuizAudit}, название главы, разделы и их
     * покрытие); при нарушениях не сохраняется ничего. Вопрос с тем же текстом сохраняет повторение и комментарий,
     * вопросы, которых в файле нет, удаляются.
     *
     * @return число вопросов
     * @throws QuizException со списком нарушений
     */
    public int load(long chapterId, byte[] file) {
        Section chapter = requireChapter(chapterId);
        QuizFile quiz;
        try {
            quiz = json.readValue(file, QuizFile.class);
        } catch (IOException unreadable) {
            throw new QuizException(List.of("Файл не читается как JSON вопросов: " + unreadable.getMessage()));
        }
        List<String> problems = new ArrayList<>();
        String title = chapter.heading().title();
        if (quiz.chapter() == null || !normal(quiz.chapter()).equals(normal(title))) {
            problems.add("Файл для главы «" + quiz.chapter() + "», а загружается в «" + title + "».");
        }
        problems.addAll(QuizAudit.check(quiz));
        List<OutlineNode> subtree = sections.subtree(chapterId);
        if (problems.isEmpty()) {
            checkSections(quiz, subtree, problems);
        }
        if (!problems.isEmpty()) {
            throw new QuizException(problems);
        }
        transactions.executeWithoutResult(status -> {
            for (int ord = 0; ord < quiz.questions().size(); ord++) {
                questions.save(chapterId, ord, quiz.questions().get(ord));
            }
            questions.deleteOthers(chapterId, quiz.questions().stream().map(item -> item.question().strip()).toList());
        });
        return quiz.questions().size();
    }

    /**
     * Раздел вопроса — раздел или подраздел главы; у каждого раздела главы с текстом есть хотя бы один вопрос
     * (о нём самом или о его подразделах) — правило полноты.
     */
    private void checkSections(QuizFile quiz, List<OutlineNode> subtree, List<String> problems) {
        Map<String, Long> byTitle = titles(subtree);
        Map<Long, Integer> asked = new HashMap<>();
        for (int index = 0; index < quiz.questions().size(); index++) {
            QuizFile.Item item = quiz.questions().get(index);
            Long section = byTitle.get(normal(item.section()));
            if (section == null) {
                problems.add("Вопрос " + (index + 1) + ": раздела «" + item.section().strip() + "» в главе нет.");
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
     * @return вопросы для прохождения, по порядку файла: те, что пора повторить; если таких нет — все вопросы главы
     */
    public List<QuizCard> session(long chapterId) {
        requireChapter(chapterId);
        LocalDate today = LocalDate.now(clock);
        List<QuizQuestion> all = questions.findByChapter(chapterId);
        List<QuizQuestion> due = all.stream().filter(question -> Review.isDue(question.box(), question.nextReview(), today)).toList();
        Map<String, Long> byTitle = titles(sections.subtree(chapterId));
        return (due.isEmpty() ? all : due).stream()
                .map(question -> new QuizCard(question.id(), question.sectionTitle(), byTitle.get(normal(question.sectionTitle())),
                        question.question(), question.options(), question.answer(), question.explanation(), question.comment()))
                .toList();
    }

    /** @return сколько вопросов у главы всего и сколько пора повторить */
    public Counts counts(long chapterId) {
        LocalDate today = LocalDate.now(clock);
        List<QuizQuestion> all = questions.findByChapter(chapterId);
        int due = (int) all.stream().filter(question -> Review.isDue(question.box(), question.nextReview(), today)).count();
        return new Counts(all.size(), due);
    }

    /**
     * @param total всего вопросов
     * @param due   пора повторить
     */
    public record Counts(int total, int due) {
    }

    /**
     * Записывает ответ: коробка выше или ниже ({@link Review}).
     *
     * @throws QuizException если вопроса нет
     */
    public void answer(long questionId, boolean correct) {
        QuizQuestion question = questions.findById(questionId)
                .orElseThrow(() -> new QuizException(List.of("Вопроса " + questionId + " нет.")));
        int box = Review.nextBox(question.box(), correct);
        questions.updateReview(questionId, box, Review.nextReview(box, LocalDate.now(clock)));
    }

    /** Сохраняет комментарий к вопросу; пустой — удаляет. */
    public void comment(long questionId, String comment) {
        questions.updateComment(questionId, comment);
    }

    /**
     * @return сколько вопросов пора повторить — у каждой главы источника и у каждого раздела над главами (сумма);
     *         разделы без таких вопросов не попадают
     */
    public Map<Long, Integer> due(long sourceId) {
        Map<Long, Integer> byChapter = questions.dueByChapter(sourceId, LocalDate.now(clock));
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

    private Section requireChapter(long chapterId) {
        Section section = sections.section(chapterId);
        if (sections.role(chapterId) != SectionRole.CHAPTER) {
            throw new QuizException(List.of("Вопросы есть только у главы, а «" + section.heading().title() + "» — не глава."));
        }
        return section;
    }

    private static Map<String, Long> titles(List<OutlineNode> nodes) {
        Map<String, Long> titles = new HashMap<>();
        collect(nodes, titles);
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
