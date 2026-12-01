package com.mindry.web;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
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
import com.mindry.quiz.QuizService;

/**
 * Блок вопросов узла (флажок ставится и снимается в окне «Изменить» — {@link SectionController#update}): разделить
 * по разделам, текст блока для подготовки
 * вопросов ({@code .md}), загрузка файла вопросов ({@code .json}), вопросы для прохождения (JSON для страницы), запись
 * ответа и комментария.
 */
@Controller
public class QuizController {

    private static final String QUESTIONS_DIALOG = "questions-dialog";

    private final QuizService quiz;
    private final SectionService sections;

    public QuizController(QuizService quiz, SectionService sections) {
        this.quiz = quiz;
        this.sections = sections;
    }

    /** Текст блока вопросов со всем, что под узлом, — файл Markdown для скачивания. */
    @GetMapping("/sections/{id}/chapter.md")
    public ResponseEntity<String> chapterText(@PathVariable long id) {
        String text = quiz.blockText(id);
        String name = sections.section(id).heading().title().replaceAll("[\\\\/:*?\"<>|]", " ").strip() + ".md";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(text);
    }

    /**
     * Загружает файл вопросов блока; при нарушениях — та же страница с открытым окном и списком нарушений.
     */
    @PostMapping("/sections/{id}/questions")
    public String load(@PathVariable long id, @RequestParam("file") MultipartFile file, RedirectAttributes redirect) {
        try {
            if (file.isEmpty()) {
                throw new QuizException(List.of("Выберите файл вопросов."));
            }
            int count = quiz.load(id, file.getBytes());
            redirect.addFlashAttribute("quizLoaded", count);
        } catch (QuizException refused) {
            redirect.addFlashAttribute("quizProblems", refused.problems());
        } catch (java.io.IOException unreadable) {
            redirect.addFlashAttribute("quizProblems", List.of("Файл не прочитан: " + unreadable.getMessage()));
        }
        redirect.addFlashAttribute("openDialog", QUESTIONS_DIALOG);
        return "redirect:/sections/" + id;
    }

    /** Переносит флажок «Вопросы» на разделы под узлом; вопросы переходят в блоки своих заголовков. */
    @PostMapping("/sections/{id}/quiz-block/split")
    public String splitBlock(@PathVariable long id, RedirectAttributes redirect) {
        try {
            int removed = quiz.splitBlock(id);
            if (removed > 0) {
                redirect.addFlashAttribute("blockDone", "Удалено вопросов к тексту самого узла: " + removed + ".");
            }
        } catch (QuizException refused) {
            redirect.addFlashAttribute("blockProblems", refused.problems());
        }
        return "redirect:/sections/" + id;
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
