package com.mindry.web;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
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
import com.mindry.library.KeyConcepts;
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
     *             листание только внутри {@code from}, вверху — «← Вернуться в план …» и разделы от {@code from},
     *             за последней страницей — «Вернуться в план … →»; неизвестная тема — 404
     * @param from раздел, на который ссылается план; {@code null} — сам {@code id}
     */
    @GetMapping("/sections/{id}")
    public String show(@PathVariable long id, @RequestParam(required = false) Long plan,
                       @RequestParam(required = false) Long from, @RequestParam(required = false) String check,
                       Model model) {
        // Открыт из учебного плана (?plan=тема&from=раздел из плана): листание только внутри раздела из плана,
        // ссылки страницы несут ту же пометку, за последней страницей — «Вернуться в план».
        String planQuery = planQuery(plan, from, id);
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
        // ?check — окно «Изменить» сразу, на первой пометке «проверить» (§161; ссылки строки «Не проверено»).
        if (check != null && plan == null) {
            model.addAttribute("openDialog", "edit-dialog");
            model.addAttribute("checkFirst", true);
        }
        // Окно и ошибки после загрузки вопросов приходят из перенаправления (flash-атрибуты).
        return render(model, reading, (String) model.getAttribute("openDialog"));
    }

    /**
     * Сохраняет узел из окна «Изменить»: название, текст и заголовки внутри текста вместе с флажком «Вопросы» — одной
     * транзакцией ({@link QuizService#saveNode}). Отказ (текст без заголовка узла, правила флажка) — окно открывается
     * снова с текстом пользователя и ошибкой; не сохраняется ничего. Страница, открытая из учебного плана, после
     * сохранения открывается снова в плане: пометка плана приходит в адресе формы ({@link SectionForm#getPlan}).
     *
     * @return страница раздела или она же с открытым окном и ошибкой
     */
    @PostMapping("/sections/{id}")
    public String update(@PathVariable long id, @ModelAttribute("editForm") SectionForm form,
                         BindingResult binding, Model model) {
        try {
            quiz.saveNode(id, form.getMarkdown(), form.isQuiz());
            return "redirect:/sections/" + id + planQuery(form.getPlan(), form.getFrom(), id);
        } catch (QuizException refused) {
            binding.rejectValue("quiz", "refused", String.join(" ", refused.problems()));
        } catch (ImportException refused) {
            binding.rejectValue("markdown", "refused", refused.getMessage());
        }
        model.addAttribute("planQuery", planQuery(form.getPlan(), form.getFrom(), id));
        return render(model, sections.reading(id), EDIT_DIALOG);
    }

    /**
     * @return пометка учебного плана для адреса страницы раздела {@code ?plan=…&from=…}; без темы — пустая строка
     *         ({@code from} не задан — сам раздел)
     */
    static String planQuery(Long plan, Long from, long id) {
        return plan == null ? "" : "?plan=" + plan + "&from=" + (from == null ? id : from);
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

    /**
     * «Вернуть в узел выше» (§160): узел снова заголовок внутри текста узла выше; открывается страница узла выше на
     * этом заголовке. Отказ — строкой на странице узла.
     */
    @PostMapping("/sections/{id}/demote")
    public String demote(@PathVariable long id, RedirectAttributes redirect) {
        try {
            return "redirect:/sections/" + sections.demote(id) + "#section-" + id;
        } catch (ImportException refused) {
            redirect.addFlashAttribute("blockProblems", List.of(refused.getMessage()));
            return "redirect:/sections/" + id;
        }
    }

    /**
     * Переставляет раздел среди соседей (§207) — запрос {@code app.js} после перетаскивания; страница не меняется.
     *
     * @param before сосед, перед которым встаёт раздел; пусто — последним
     * @return 204; 409 — список на странице устарел ({@code app.js} открывает её заново); 404 — раздела нет
     */
    @PostMapping("/sections/{id}/move")
    public ResponseEntity<Void> move(@PathVariable long id, @RequestParam(required = false) Long before) {
        try {
            sections.move(id, before);
            return ResponseEntity.noContent().build();
        } catch (ImportException changed) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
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
        // Непроверенное (§161): строка «Не проверено мест» под кнопками; из учебного плана — нет.
        model.addAttribute("unchecked", model.containsAttribute("planTopic") ? List.of()
                : sections.unchecked(reading.section().id()));
        if (!model.containsAttribute("planQuery")) {
            model.addAttribute("planQuery", "");
        }
        long sourceId = reading.section().position().sourceId();
        model.addAttribute("source", sources.get(sourceId));
        model.addAttribute("openDialog", openDialog);
        model.addAttribute("concepts", sections.concepts(reading.section().id()).terms());
        model.addAttribute("due", quiz.due(sourceId));
        if (reading.ownBlock()) {
            model.addAttribute("quiz", quiz.counts(reading.section().id()));
        }
        // В любой узел можно добавлять: окно «Добавить» (форма — как у источника, с родителем).
        ImportForm importForm = new ImportForm();
        importForm.setParentId(reading.section().id());
        importForm.setMode(ImportForm.PAGE_MODE);
        model.addAttribute("importForm", importForm);
        return "section";
    }

    /**
     * Ключевые понятия узла (§238) из рамки под заголовком: страница не перезагружается (app.js), место чтения не
     * теряется. Неизвестный номер — 404.
     *
     * @param text текст поля: термин в строке; пустой — списка нет
     * @return сохранённый список (JSON) — его показывает рамка
     */
    @PostMapping("/sections/{id}/concepts")
    @ResponseBody
    public List<String> saveConcepts(@PathVariable long id, @RequestParam String text) {
        return sections.saveConcepts(id, text).terms();
    }

    /** @return ключевые понятия узла (§240): «Редактировать» в плане открывает окно с ними; неизвестный номер — 404 */
    @GetMapping("/sections/{id}/concepts")
    @ResponseBody
    public List<String> concepts(@PathVariable long id) {
        return sections.concepts(id).terms();
    }

    /** Список понятий не сохранён (§238): 400 и причина текстом — рамка показывает её под полем. */
    @ExceptionHandler(KeyConcepts.Invalid.class)
    public ResponseEntity<String> invalidConcepts(KeyConcepts.Invalid error) {
        return ResponseEntity.badRequest().contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .body(error.getMessage());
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
