package com.mindry.web;

import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.mindry.library.ImportException;
import com.mindry.library.ImportForm;
import com.mindry.library.SectionForm;
import com.mindry.library.SectionPosition;
import com.mindry.library.SectionReading;
import com.mindry.library.SectionService;
import com.mindry.library.SourceService;
import com.mindry.quiz.QuizException;
import com.mindry.quiz.QuizService;
import com.mindry.study.TopicService;

/**
 * Страница раздела {@code /sections/{id}} с правкой (весь раздел с подразделами) и удалением, рисунки разделов
 * {@code /assets/{id}} и предпросмотр текста Markdown.
 */
@Controller
public class SectionController {

    private static final String EDIT_DIALOG = "edit-dialog";

    /** Рисунок после импорта не меняется: браузер может держать его у себя. */
    private static final long ASSET_CACHE_DAYS = 30;

    private final SectionService sections;
    private final SourceService sources;
    private final QuizService quiz;

    private final TopicService topics;

    public SectionController(SectionService sections, SourceService sources, QuizService quiz, TopicService topics) {
        this.sections = sections;
        this.sources = sources;
        this.quiz = quiz;
        this.topics = topics;
    }

    /**
     * Страница узла. У заголовка внутри текста своей страницы нет — переход на страницу раздела к его заголовку.
     * Неизвестный номер — 404.
     *
     * @param id   номер раздела
     * @param plan тема учебного плана, из которого открыт раздел, или {@code null} — открыт из библиотеки; тогда
     *             листание только внутри {@code from}, крошки — «План «…»» и разделы от {@code from}, за последней
     *             страницей — «Вернуться в план»; неизвестная тема — 404
     * @param from раздел, на который ссылается план; {@code null} — сам {@code id}
     */
    @GetMapping("/sections/{id}")
    public String show(@PathVariable long id, @RequestParam(required = false) Long plan,
                       @RequestParam(required = false) Long from, Model model) {
        // Открыт из учебного плана (?plan=тема&from=раздел из плана): листание только внутри раздела из плана,
        // ссылки страницы несут ту же пометку, за последней страницей — «Вернуться в план».
        String planQuery = plan == null ? "" : "?plan=" + plan + "&from=" + (from == null ? id : from);
        long page = sections.pageOf(id);
        if (page != id) {
            return "redirect:/sections/" + page + planQuery + "#section-" + id;
        }
        Long planSection = plan == null ? null : from == null ? (Long) id : from;
        SectionReading reading = sections.reading(id, planSection);
        if (plan != null) {
            model.addAttribute("planTopic", topics.get(plan));
            model.addAttribute("planSection", planSection);
        }
        model.addAttribute("planQuery", planQuery);
        // Текст для окна «Изменить» — текст узла с заголовками внутри (отдельные узлы под ним — на своих страницах).
        model.addAttribute("editForm", SectionForm.of(sections.editorMarkdown(id), reading.ownBlock()));
        // Окно и ошибки после загрузки вопросов приходят из перенаправления (flash-атрибуты).
        return render(model, reading, (String) model.getAttribute("openDialog"));
    }

    /**
     * Сохраняет узел из окна «Изменить»: название, текст и заголовки внутри текста, затем флажок «Вопросы» — поставлен
     * ({@link QuizService#addBlock}) или снят ({@link QuizService#removeBlock}). Нарушение правил флажка — строкой на
     * странице.
     *
     * @return страница раздела или она же с открытым окном и ошибкой
     */
    @PostMapping("/sections/{id}")
    public String update(@PathVariable long id, @ModelAttribute("editForm") SectionForm form,
                         BindingResult binding, Model model, RedirectAttributes redirect) {
        try {
            boolean flagged = sections.section(id).quiz();
            sections.saveSection(id, form.getMarkdown());
            if (form.isQuiz() && !flagged) {
                quiz.addBlock(id);
            } else if (!form.isQuiz() && flagged) {
                quiz.removeBlock(id);
            }
            return "redirect:/sections/" + id;
        } catch (QuizException refused) {
            redirect.addFlashAttribute("blockProblems", refused.problems());
            return "redirect:/sections/" + id;
        } catch (ImportException refused) {
            binding.rejectValue("markdown", "refused", refused.getMessage());
            return render(model, sections.reading(id), EDIT_DIALOG);
        }
    }

    /**
     * «Выделить в отдельный узел»: заголовок внутри текста страницы становится узлом со своей страницей; открывается
     * его страница. Отказ — строкой на странице узла над ним.
     */
    @PostMapping("/sections/{id}/promote")
    public String promote(@PathVariable long id, RedirectAttributes redirect) {
        try {
            return "redirect:/sections/" + sections.promote(id);
        } catch (ImportException refused) {
            redirect.addFlashAttribute("blockProblems", List.of(refused.getMessage()));
            return "redirect:/sections/" + sections.pageOf(id);
        }
    }

    /** Удаляет раздел с подразделами и рисунками; возвращает в раздел уровнем выше или в источник. */
    @PostMapping("/sections/{id}/delete")
    public String delete(@PathVariable long id) {
        SectionPosition place = sections.delete(id);
        return place.parentId() == null ? "redirect:/sources/" + place.sourceId() : "redirect:/sections/" + place.parentId();
    }

    private String render(Model model, SectionReading reading, String openDialog) {
        model.addAttribute("reading", reading);
        if (!model.containsAttribute("planQuery")) {
            model.addAttribute("planQuery", "");
        }
        long sourceId = reading.section().position().sourceId();
        model.addAttribute("source", sources.get(sourceId));
        model.addAttribute("openDialog", openDialog);
        model.addAttribute("due", quiz.due(sourceId));
        if (reading.ownBlock()) {
            model.addAttribute("quiz", quiz.counts(reading.section().id()));
        }
        // В любой узел можно добавлять: окно «Добавить» (форма — как у источника, с родителем).
        if (reading.deletable()) {
            ImportForm importForm = new ImportForm();
            importForm.setParentId(reading.section().id());
            importForm.setMode(ImportForm.PAGE_MODE);
            model.addAttribute("importForm", importForm);
        }
        return "section";
    }

    /**
     * Предпросмотр текста Markdown в окне «Добавить раздел»: тело запроса — текст, ответ — очищенный HTML.
     */
    @PostMapping(value = "/markdown/preview", consumes = MediaType.TEXT_PLAIN_VALUE,
            produces = "text/html;charset=UTF-8")
    @ResponseBody
    public String preview(@RequestBody String markdown) {
        return sections.preview(markdown);
    }

    /** Сохранённый рисунок; неизвестный номер — 404. */
    @GetMapping("/assets/{id}")
    public ResponseEntity<byte[]> asset(@PathVariable long id) {
        return sections.asset(id)
                .map(asset -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(asset.contentType()))
                        .cacheControl(CacheControl.maxAge(ASSET_CACHE_DAYS, TimeUnit.DAYS))
                        .body(asset.data()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
