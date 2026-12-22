package com.mindry.web;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.mindry.library.SectionService;
import com.mindry.quiz.QuizCard;
import com.mindry.quiz.QuizException;
import com.mindry.quiz.QuizQuestion;
import com.mindry.quiz.QuizService;
import com.mindry.study.TopicService;

/**
 * Вопросы раздела: страница «Вопросы» (§215) — список, загрузка, правка; текст раздела для
 * подготовки вопросов ({@code .md}), перенос вопросов на разделы ниже, вопросы для прохождения (JSON для страницы),
 * запись ответа и комментария. Флажок «Вопросы» ставится и снимается и в окне «Изменить» ({@link
 * SectionController#update}).
 */
@Controller
public class QuizController {

    private final QuizService quiz;
    private final SectionService sections;
    private final TopicService topics;

    public QuizController(QuizService quiz, SectionService sections, TopicService topics) {
        this.quiz = quiz;
        this.sections = sections;
        this.topics = topics;
    }

    /**
     * Текст блока вопросов со всем, что под узлом, — файл Markdown для скачивания. В начале — номер раздела
     * ({@code <!-- mindry:section N -->}, комментарий Markdown, при показе не виден): по нему ассистент кладёт ключевые
     * понятия и вопросы раздела в папку подготовленных разделов (§242).
     */
    @GetMapping("/sections/{id}/chapter.md")
    public ResponseEntity<String> chapterText(@PathVariable long id) {
        String text = "<!-- mindry:section " + id + " -->\n\n" + quiz.blockText(id);
        String name = sections.section(id).heading().title().replaceAll("[\\\\/:*?\"<>|]", " ").strip() + ".md";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(text);
    }

    /**
     * Страница «Вопросы» раздела (§215): список, загрузка файла, правка.
     *
     * @param plan     тема плана, из которого открыта страница, или {@code null}; неизвестная — 404
     * @param question вопрос, раскрытый сразу, или {@code null}
     */
    @GetMapping("/sections/{id}/questions")
    public String questions(@PathVariable long id, @RequestParam(required = false) Long plan,
                            @RequestParam(required = false) Long question, Model model) {
        return render(id, plan, question, quiz.list(id), model);
    }

    /** @return сколько вопросов у раздела сейчас — для окна «Подготовить / Редактировать», открытого давно (§250) */
    @GetMapping(value = "/sections/{id}/questions/count", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public int count(@PathVariable long id) {
        return quiz.counts(id).total();
    }

    private String render(long id, Long plan, Long opened, List<QuizService.Listed> list, Model model) {
        model.addAttribute("section", sections.section(id));
        model.addAttribute("plan", plan == null ? null : topics.get(plan));
        model.addAttribute("questions", list);
        model.addAttribute("opened", opened);
        return "questions";
    }

    /** Загружает файл вопросов раздела; при нарушениях не сохраняет ничего — на той же странице их список. */
    @PostMapping("/sections/{id}/questions")
    public String load(@PathVariable long id, @RequestParam("file") MultipartFile file,
                       @RequestParam(required = false) Long plan, RedirectAttributes redirect) {
        try {
            if (file.isEmpty()) {
                throw new QuizException(List.of("Выберите файл вопросов."));
            }
            redirect.addFlashAttribute("loaded", quiz.load(id, file.getBytes()));
        } catch (QuizException refused) {
            redirect.addFlashAttribute("loadProblems", refused.problems());
        } catch (java.io.IOException unreadable) {
            redirect.addFlashAttribute("loadProblems", List.of("Файл не прочитан: " + unreadable.getMessage()));
        }
        return "redirect:" + page(id, plan);
    }

    /**
     * Сохраняет правку вопроса. Нарушены правила — та же страница: вопрос раскрыт с введённым текстом и списком нарушений.
     */
    @PostMapping("/questions/{id}")
    public String edit(@PathVariable long id, @RequestParam(required = false) Long plan,
                       @ModelAttribute("questionForm") QuestionForm form, Model model) {
        QuizQuestion old = quiz.question(id);
        try {
            quiz.edit(id, form.item(old.item().section()));
            return "redirect:" + page(old.blockId(), plan) + "#q-" + id;
        } catch (QuizException refused) {
            model.addAttribute("problems", refused.problems());
            QuizQuestion typed = new QuizQuestion(id, old.blockId(), form.item(old.item().section()), old.comment(), old.repetition());
            return render(old.blockId(), plan, id, quiz.list(old.blockId()).stream()
                    .map(row -> row.question().id() == id ? new QuizService.Listed(typed, row.due()) : row).toList(), model);
        }
    }

    /** Удаляет вопрос после подтверждения на странице. */
    @PostMapping("/questions/{id}/delete")
    public String delete(@PathVariable long id, @RequestParam(required = false) Long plan) {
        long section = quiz.question(id).blockId();
        quiz.delete(id);
        return "redirect:" + page(section, plan);
    }

    private static String page(long id, Long plan) {
        return "/sections/" + id + "/questions" + (plan == null ? "" : "?plan=" + plan);
    }

    /**
     * Переносит флажок «Вопросы» на разделы под узлом; вопросы переходят в блоки своих заголовков. Кнопка — только
     * при чтении из плана (§239): после переноса страница открывается снова в плане.
     *
     * @param plan тема плана, из которого открыта страница, или {@code null}
     * @param from раздел, на который ссылается план; {@code null} — сам {@code id}
     */
    @PostMapping("/sections/{id}/quiz-block/split")
    public String splitBlock(@PathVariable long id, @RequestParam(required = false) Long plan,
                             @RequestParam(required = false) Long from, RedirectAttributes redirect) {
        try {
            int removed = quiz.splitBlock(id);
            if (removed > 0) {
                redirect.addFlashAttribute("blockDone", "Удалено вопросов к тексту самого узла: " + removed + ".");
            }
        } catch (QuizException refused) {
            redirect.addFlashAttribute("blockProblems", refused.problems());
        }
        return "redirect:/sections/" + id + SectionController.planQuery(plan, from, id);
    }

    /** @return вопросы для прохождения: пора повторить, а если таких нет — все */
    @GetMapping(value = "/sections/{id}/quiz", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public List<QuizCard> session(@PathVariable long id) {
        return quiz.session(id);
    }

    @PostMapping("/questions/{id}/answer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void answer(@PathVariable long id, @RequestParam boolean correct) {
        quiz.answer(id, correct);
    }

    @PostMapping(value = "/questions/{id}/comment", consumes = MediaType.TEXT_PLAIN_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void comment(@PathVariable long id, @RequestBody(required = false) String comment) {
        quiz.comment(id, comment);
    }
}
