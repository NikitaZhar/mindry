package com.mindry.web;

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
import org.springframework.web.bind.annotation.ResponseBody;

import com.mindry.library.ImportException;
import com.mindry.library.SectionForm;
import com.mindry.library.SectionPosition;
import com.mindry.library.SectionReading;
import com.mindry.library.SectionService;
import com.mindry.library.SourceService;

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

    public SectionController(SectionService sections, SourceService sources) {
        this.sections = sections;
        this.sources = sources;
    }

    /**
     * Страница раздела по его роли. У подраздела своей страницы нет — переход на страницу раздела к его заголовку.
     * Неизвестный номер — 404.
     */
    @GetMapping("/sections/{id}")
    public String show(@PathVariable long id, Model model) {
        long page = sections.pageOf(id);
        if (page != id) {
            return "redirect:/sections/" + page + "#section-" + id;
        }
        SectionReading reading = sections.reading(id);
        // Текст для окна «Изменить» — только у главы: кнопка есть только у неё.
        model.addAttribute("editForm", SectionForm.of(reading.editable() ? sections.editorMarkdown(id) : ""));
        return render(model, reading, null);
    }

    /**
     * Сохраняет раздел из окна «Изменить раздел»: название, текст и подразделы по заголовкам.
     *
     * @return страница раздела или она же с открытым окном и ошибкой
     */
    @PostMapping("/sections/{id}")
    public String update(@PathVariable long id, @ModelAttribute("editForm") SectionForm form,
                         BindingResult binding, Model model) {
        try {
            sections.saveSection(id, form.getMarkdown());
            return "redirect:/sections/" + id;
        } catch (ImportException refused) {
            binding.rejectValue("markdown", "refused", refused.getMessage());
            return render(model, sections.reading(id), EDIT_DIALOG);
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
        model.addAttribute("source", sources.get(reading.section().position().sourceId()));
        model.addAttribute("openDialog", openDialog);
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
