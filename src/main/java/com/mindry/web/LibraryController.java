package com.mindry.web;

import java.time.LocalDate;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import com.mindry.library.DuplicateAddressException;
import com.mindry.library.SourceForm;
import com.mindry.library.SourceKind;
import com.mindry.library.SourceService;

import jakarta.validation.Valid;

/**
 * Страница «Библиотека»: источники по группам технологии и окно «Добавить».
 * После создания — переход на страницу нового источника (Post/Redirect/Get);
 * при ошибке в форме страница возвращается с открытым окном, введёнными данными и сообщениями у полей.
 */
@Controller
public class LibraryController {

    private static final String CREATE_DIALOG = "source-dialog";

    private final SourceService sources;

    public LibraryController(SourceService sources) {
        this.sources = sources;
    }

    /** Главная страница приложения — Библиотека. */
    @GetMapping("/")
    public String home() {
        return "redirect:/library";
    }

    @GetMapping("/library")
    public String library(Model model) {
        return render(model, SourceForm.empty(LocalDate.now()), null);
    }

    /**
     * Создаёт источник из окна «Добавить».
     *
     * @return переход на страницу нового источника или Библиотека с открытым окном и ошибками
     */
    @PostMapping("/library/sources")
    public String create(@Valid @ModelAttribute("form") SourceForm form, BindingResult binding, Model model) {
        if (binding.hasErrors()) {
            return render(model, form, CREATE_DIALOG);
        }
        try {
            return "redirect:/sources/" + sources.create(form);
        } catch (DuplicateAddressException duplicate) {
            binding.rejectValue("address", "duplicate", duplicate.getMessage());
            return render(model, form, CREATE_DIALOG);
        }
    }

    /** @param openDialog окно, открытое сразу (форма вернулась с ошибками), или {@code null} */
    private String render(Model model, SourceForm form, String openDialog) {
        model.addAttribute("groups", sources.groupedByTechnology());
        model.addAttribute("form", form);
        model.addAttribute("kinds", SourceKind.values());
        model.addAttribute("technologies", sources.technologies());
        model.addAttribute("openDialog", openDialog);
        return "library";
    }
}
