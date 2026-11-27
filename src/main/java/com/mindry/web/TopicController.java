package com.mindry.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.mindry.topic.Topic;
import com.mindry.topic.TopicException;
import com.mindry.topic.TopicService;

/**
 * Раздел «Темы»: список тем и создание, страница темы, выгрузка состава ({@code .md}) для подготовки в чате и
 * загрузка состава ({@code .json}), удаление темы.
 */
@Controller
public class TopicController {

    private static final String CREATE_DIALOG = "topic-dialog";
    private static final String COMPOSITION_DIALOG = "composition-dialog";

    private final TopicService topics;

    public TopicController(TopicService topics) {
        this.topics = topics;
    }

    @GetMapping("/topics")
    public String list(Model model) {
        model.addAttribute("topics", topics.list());
        return "topics";
    }

    /** Создаёт тему из окна «Добавить»; при ошибке — список с открытым окном и причиной. */
    @PostMapping("/topics")
    public String create(@RequestParam String title, RedirectAttributes redirect) {
        try {
            return "redirect:/topics/" + topics.create(title);
        } catch (TopicException refused) {
            redirect.addFlashAttribute("problems", refused.problems());
            redirect.addFlashAttribute("title", title);
            redirect.addFlashAttribute("openDialog", CREATE_DIALOG);
            return "redirect:/topics";
        }
    }

    @GetMapping("/topics/{id}")
    public String show(@PathVariable long id, Model model) {
        model.addAttribute("topic", topics.get(id));
        model.addAttribute("blocks", topics.blocks(id));
        return "topic";
    }

    /** Состав темы и оглавление библиотеки — файл Markdown для чата. */
    @GetMapping("/topics/{id}/composition.md")
    public ResponseEntity<String> export(@PathVariable long id) {
        Topic topic = topics.get(id);
        String name = topic.title().replaceAll("[\\\\/:*?\"<>|]", " ").strip() + " — состав.md";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(topics.export(id));
    }

    /** Загружает состав темы из файла; при нарушениях — та же страница с окном и списком. */
    @PostMapping("/topics/{id}/composition")
    public String load(@PathVariable long id, @RequestParam("file") MultipartFile file, RedirectAttributes redirect) {
        try {
            if (file.isEmpty()) {
                throw new TopicException(List.of("Выберите файл состава."));
            }
            redirect.addFlashAttribute("loaded", topics.load(id, file.getBytes()));
        } catch (TopicException refused) {
            redirect.addFlashAttribute("problems", refused.problems());
        } catch (IOException unreadable) {
            redirect.addFlashAttribute("problems", List.of("Файл не прочитан: " + unreadable.getMessage()));
        }
        redirect.addFlashAttribute("openDialog", COMPOSITION_DIALOG);
        return "redirect:/topics/" + id;
    }

    @PostMapping("/topics/{id}/delete")
    public String delete(@PathVariable long id) {
        topics.delete(id);
        return "redirect:/topics";
    }
}
