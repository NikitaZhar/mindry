package com.mindry.web;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.mindry.library.SourceService;
import com.mindry.study.PlanAddForm;
import com.mindry.study.PlanException;
import com.mindry.study.PlanService;
import com.mindry.study.PlanText;
import com.mindry.study.TopicService;

/**
 * Окно «Добавить в план» страницы раздела и «Добавить из библиотеки» страницы плана (технический проект §3б,
 * п. 3; стенограмма §225–§228): разделы с флажками → тема → место в её плане. Содержимое окна и список мест — куски HTML ({@code fragments/plan-add}), их
 * подставляет {@code app.js}. Неизвестный номер источника, раздела или темы — ответ 404.
 */
@Controller
public class PlanAddController {

    private final PlanService plans;
    private final TopicService topics;
    private final SourceService sources;

    public PlanAddController(PlanService plans, TopicService topics, SourceService sources) {
        this.plans = plans;
        this.topics = topics;
        this.sources = sources;
    }

    /** Содержимое окна на странице раздела: в дереве — он и разделы под ним, все отмечены. */
    @GetMapping("/study/add")
    public String dialog(@RequestParam long source, @RequestParam long section, Model model) {
        model.addAttribute("source", sources.get(source));
        model.addAttribute("section", section);
        model.addAttribute("nodes", List.of(plans.outline(source, section)));
        model.addAttribute("topics", topics.list());
        return "fragments/plan-add :: content";
    }

    /** Содержимое окна на странице плана: тема — эта, источник выбирается, его разделы — {@link #tree}. */
    @GetMapping("/study/topics/{id}/add")
    public String dialogOfPlan(@PathVariable long id, Model model) {
        model.addAttribute("topics", List.of(topics.get(id)));
        model.addAttribute("groups", sources.groupedByTechnology());
        model.addAttribute("nodes", List.of());
        return "fragments/plan-add :: content";
    }

    /** Разделы источника с флажками; оглавления нет — пустой ответ. */
    @GetMapping("/study/add/tree")
    public String tree(@RequestParam long source, Model model) {
        model.addAttribute("nodes", plans.outline(sources.get(source).id()));
        return "fragments/plan-add :: nodes";
    }

    /** Места в плане темы — его заголовки; с ними номера разделов, ссылки на которые в плане уже есть. */
    @GetMapping("/study/topics/{id}/places")
    public String places(@PathVariable long id, Model model) {
        String plan = plans.text(id);
        model.addAttribute("places", PlanText.places(plan));
        model.addAttribute("linked", PlanText.sectionIds(plan).stream().map(String::valueOf).collect(Collectors.joining(",")));
        return "fragments/plan-add :: places";
    }

    /** Добавляет разделы в план; причина отказа — на странице, с которой открыто окно. */
    @PostMapping("/study/topics/{id}/add")
    public String add(@PathVariable long id, @ModelAttribute PlanAddForm form, RedirectAttributes redirect) {
        try {
            plans.add(id, form);
        } catch (PlanException refused) {
            redirect.addFlashAttribute("planProblem", refused.getMessage());
        }
        return form.section() == null ? "redirect:/study/topics/" + id : "redirect:/sections/" + form.section();
    }
}
