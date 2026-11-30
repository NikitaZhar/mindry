package com.mindry.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.mindry.library.Source;
import com.mindry.library.SourceService;
import com.mindry.study.PlanException;
import com.mindry.study.PlanService;
import com.mindry.study.Topic;
import com.mindry.study.TopicForm;
import com.mindry.study.TopicService;
import com.mindry.study.TopicState;

import jakarta.validation.Valid;

/**
 * Раздел «Обучение»: страница {@code /study} — темы по состоянию и окно «Добавить»;
 * страница темы {@code /study/topics/{id}} — план, его правка в редакторе Markdown и загрузка из файла, изменение и
 * удаление темы с подтверждением; {@code /study/library/{sourceId}} — оглавление источника для окна «Вставить из
 * библиотеки» редактора плана (кусок HTML, его подставляет {@code app.js}).
 * Неизвестный номер — ответ 404.
 * После сохранения — переход (Post/Redirect/Get); при ошибке в форме страница возвращается с открытым окном.
 */
@Controller
public class StudyController {

    private static final String TOPIC_DIALOG = "topic-dialog";
    private static final String PLAN_DIALOG = "plan-dialog";
    private static final String EDITOR_DIALOG = "plan-editor";

    private final TopicService topics;
    private final PlanService plans;
    private final SourceService sources;

    public StudyController(TopicService topics, PlanService plans, SourceService sources) {
        this.topics = topics;
        this.plans = plans;
        this.sources = sources;
    }

    @GetMapping("/study")
    public String study(Model model) {
        return renderList(model, TopicForm.empty(), null);
    }

    /** @return страница новой темы или «Обучение» с открытым окном и ошибками */
    @PostMapping("/study/topics")
    public String create(@Valid @ModelAttribute("form") TopicForm form, BindingResult binding, Model model) {
        if (binding.hasErrors()) {
            return renderList(model, form, TOPIC_DIALOG);
        }
        return "redirect:/study/topics/" + topics.create(form);
    }

    @GetMapping("/study/topics/{id}")
    public String topic(@PathVariable long id, Model model) {
        Topic topic = topics.get(id);
        String plan = plans.text(id);
        model.addAttribute("form", TopicForm.of(topic));
        model.addAttribute("planText", plan);
        return renderTopic(topic, plan, model, null);
    }

    /** @return страница темы или она же с открытым окном и ошибками; название на странице — сохранённое */
    @PostMapping("/study/topics/{id}")
    public String update(@PathVariable long id, @Valid @ModelAttribute("form") TopicForm form,
                         BindingResult binding, Model model) {
        if (binding.hasErrors()) {
            String plan = plans.text(id);
            model.addAttribute("planText", plan);
            return renderTopic(topics.get(id), plan, model, TOPIC_DIALOG);
        }
        topics.update(id, form);
        return "redirect:/study/topics/" + id;
    }

    /**
     * Файл плана {@code .md} → очищенный текст в окне редактора на той же странице; план сохранится только по
     * «Сохранить». При ошибке — страница темы с открытым окном загрузки и причиной (flash-атрибуты переживают
     * переход Post/Redirect/Get).
     */
    @PostMapping("/study/topics/{id}/plan/file")
    public String loadPlan(@PathVariable long id, @RequestParam("file") MultipartFile file, Model model,
                           RedirectAttributes redirect) {
        try {
            if (file.isEmpty()) {
                throw new PlanException("Выберите файл плана.");
            }
            Topic topic = topics.get(id);
            model.addAttribute("form", TopicForm.of(topic));
            model.addAttribute("planText", plans.fromFile(file.getBytes()));
            return renderTopic(topic, plans.text(id), model, EDITOR_DIALOG);
        } catch (PlanException refused) {
            redirect.addFlashAttribute("planProblem", refused.getMessage());
        } catch (java.io.IOException unreadable) {
            redirect.addFlashAttribute("planProblem", "Файл не прочитан: " + unreadable.getMessage());
        }
        redirect.addFlashAttribute("openDialog", PLAN_DIALOG);
        return "redirect:/study/topics/" + id;
    }

    /** Сохраняет текст плана из окна редактора, заменяя прежний. */
    @PostMapping("/study/topics/{id}/plan")
    public String savePlan(@PathVariable long id, @RequestParam("markdown") String markdown) {
        plans.save(id, markdown);
        return "redirect:/study/topics/" + id;
    }

    /**
     * Оглавление источника для окна «Вставить из библиотеки»: фрагмент {@code tree} шаблона {@code fragments/picker}
     * (имя вида «шаблон :: фрагмент» — Thymeleaf отдаёт только этот кусок страницы). Неизвестный источник — 404.
     */
    @GetMapping("/study/library/{sourceId}")
    public String libraryChoices(@PathVariable long sourceId, Model model) {
        Source source = sources.get(sourceId);
        model.addAttribute("sourceTitle", source.card().title());
        model.addAttribute("choices", plans.libraryChoices(source));
        return "fragments/picker :: tree";
    }

    /** Удаляет тему после подтверждения в окне и возвращает в «Обучение». */
    @PostMapping("/study/topics/{id}/delete")
    public String delete(@PathVariable long id) {
        topics.delete(id);
        return "redirect:/study";
    }

    /** @param openDialog окно, открытое сразу (форма вернулась с ошибками), или {@code null} */
    private String renderList(Model model, TopicForm form, String openDialog) {
        model.addAttribute("groups", topics.groupedByState());
        model.addAttribute("form", form);
        model.addAttribute("states", TopicState.values());
        model.addAttribute("openDialog", openDialog);
        return "study";
    }

    /**
     * @param topic      тема
     * @param savedPlan  сохранённый текст плана — дерево на странице (в окне редактора может быть другой текст —
     *                   загруженный из файла, {@code planText})
     * @param openDialog окно, открытое сразу (форма вернулась с ошибками), или {@code null}
     */
    private String renderTopic(Topic topic, String savedPlan, Model model, String openDialog) {
        model.addAttribute("topic", topic);
        model.addAttribute("plan", plans.plan(topic.id(), savedPlan));
        model.addAttribute("libraryGroups", sources.groupedByTechnology());
        model.addAttribute("states", TopicState.values());
        if (openDialog != null || !model.containsAttribute("openDialog")) {
            model.addAttribute("openDialog", openDialog);
        }
        return "topic";
    }
}
