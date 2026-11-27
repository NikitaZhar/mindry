package com.mindry.web;

import java.io.IOException;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.mindry.library.DuplicateAddressException;
import com.mindry.library.FragmentService;
import com.mindry.library.ImportException;
import com.mindry.library.ImportForm;
import com.mindry.library.SectionService;
import com.mindry.library.SourceForm;
import com.mindry.library.SourceKind;
import com.mindry.library.SourceService;
import com.mindry.quiz.QuizService;

import jakarta.validation.Valid;

/**
 * Страница источника {@code /sources/{id}}: карточка и её изменение, удаление с подтверждением,
 * оглавление и окно «Добавить раздел». Неизвестный номер — ответ 404.
 * <p>Формы, пришедшие параметром {@code @ModelAttribute}, Spring сам кладёт в модель страницы;
 * вторую форму страницы обработчик добавляет явно.
 */
@Controller
@RequestMapping("/sources/{id}")
public class SourceController {

    private static final String CARD_DIALOG = "source-dialog";
    private static final String IMPORT_DIALOG = "import-dialog";
    private static final String EDITOR_DIALOG = "editor-dialog";

    private final SourceService sources;
    private final SectionService sections;
    private final FragmentService fragments;
    private final QuizService quiz;

    public SourceController(SourceService sources, SectionService sections, FragmentService fragments,
                            QuizService quiz) {
        this.sources = sources;
        this.sections = sections;
        this.fragments = fragments;
        this.quiz = quiz;
    }

    @GetMapping
    public String show(@PathVariable long id, Model model) {
        model.addAttribute("form", SourceForm.of(sources.get(id)));
        model.addAttribute("importForm", new ImportForm());
        return render(id, model, null);
    }

    /**
     * Сохраняет карточку из окна «Изменить карточку».
     *
     * @return страница источника или она же с открытым окном и ошибками; карточка на странице — сохранённая
     */
    @PostMapping
    public String update(@PathVariable long id, @Valid @ModelAttribute("form") SourceForm form,
                         BindingResult binding, Model model) {
        model.addAttribute("importForm", new ImportForm());
        if (binding.hasErrors()) {
            return render(id, model, CARD_DIALOG);
        }
        try {
            sources.update(id, form);
            return "redirect:/sources/" + id;
        } catch (DuplicateAddressException duplicate) {
            binding.rejectValue("address", "duplicate", duplicate.getMessage());
            return render(id, model, CARD_DIALOG);
        }
    }

    /**
     * Окна добавления раздела, по режиму формы:
     * <ul>
     *   <li>ссылка — раздел сайта импортируется (до десятков секунд), затем страница источника;</li>
     *   <li>фрагмент — страницы файла PDF становятся текстом, и страница возвращается с открытым окном правки;</li>
     *   <li>текст — исправленный текст фрагмента сохраняется разделами, затем страница источника.</li>
     * </ul>
     * При ошибке — та же страница с открытым окном и причиной у поля.
     */
    @PostMapping("/sections")
    public String importSection(@PathVariable long id, @Valid @ModelAttribute("importForm") ImportForm importForm,
                                BindingResult binding, Model model) {
        model.addAttribute("form", SourceForm.of(sources.get(id)));
        String dialog = importForm.isText() ? EDITOR_DIALOG : IMPORT_DIALOG;
        requireFilled(importForm, binding);
        if (binding.hasErrors()) {
            return render(id, model, dialog);
        }
        try {
            if (importForm.isFragment()) {
                importForm.setMarkdown(fragments.convert(id, importForm.getFile().getBytes(),
                        importForm.getFromPage() == null ? 1 : importForm.getFromPage(),
                        importForm.getToPage() == null ? 0 : importForm.getToPage()));
                importForm.setMode(ImportForm.TEXT_MODE);
                return render(id, model, EDITOR_DIALOG);
            }
            if (importForm.isText()) {
                sections.importText(id, importForm.getMarkdown(), importForm.isPrerequisite());
            } else {
                sections.importSection(id, importForm.getAddress(), importForm.isPrerequisite());
            }
            return "redirect:/sources/" + id;
        } catch (ImportException failed) {
            binding.rejectValue(fieldOf(importForm), "import", failed.getMessage());
            return render(id, model, dialog);
        } catch (IOException unreadable) {
            binding.rejectValue("file", "import", "Файл не прочитан: " + unreadable.getMessage());
            return render(id, model, dialog);
        }
    }

    /** Поле, обязательное в режиме формы, заполнено. */
    private static void requireFilled(ImportForm form, BindingResult binding) {
        if (form.isFragment() && !form.hasFile()) {
            binding.rejectValue("file", "required", "Выберите файл PDF");
        } else if (form.isText() && (form.getMarkdown() == null || form.getMarkdown().isBlank())) {
            binding.rejectValue("markdown", "required", "Текст пуст");
        } else if (!form.isFragment() && !form.isText() && (form.getAddress() == null || form.getAddress().isBlank())) {
            binding.rejectValue("address", "required", "Вставьте ссылку на раздел");
        }
    }

    private static String fieldOf(ImportForm form) {
        if (form.isFragment()) {
            return "file";
        }
        return form.isText() ? "markdown" : "address";
    }

    /** Удаляет источник со всеми разделами после подтверждения в окне и возвращает в Библиотеку. */
    @PostMapping("/delete")
    public String delete(@PathVariable long id) {
        sources.delete(id);
        return "redirect:/library";
    }

    /** @param openDialog окно, открытое сразу (форма вернулась с ошибками), или {@code null} */
    private String render(long id, Model model, String openDialog) {
        model.addAttribute("source", sources.get(id));
        model.addAttribute("outline", sections.outline(id));
        model.addAttribute("due", quiz.due(id));
        model.addAttribute("kinds", SourceKind.values());
        model.addAttribute("technologies", sources.technologies());
        model.addAttribute("openDialog", openDialog);
        return "source";
    }
}
