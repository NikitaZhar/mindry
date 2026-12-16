package com.mindry.web;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import com.mindry.library.DuplicateAddressException;
import com.mindry.library.DuplicateSection;
import com.mindry.library.DuplicateSectionsException;
import com.mindry.library.FragmentService;
import com.mindry.library.ImportException;
import com.mindry.library.ImportForm;
import com.mindry.library.SectionService;
import com.mindry.library.SourceForm;
import com.mindry.library.SourceKind;
import com.mindry.library.SourceService;
import com.mindry.library.Subtopic;
import com.mindry.mslearn.MsLearnPages;
import com.mindry.quiz.QuizService;
import com.mindry.webpage.PageContent;
import com.mindry.webpage.PageService;

import jakarta.validation.Valid;

/**
 * Страница источника {@code /sources/{id}}: карточка и её изменение, удаление с подтверждением,
 * оглавление и окно «Добавить раздел», картинка из буфера в редакторе текста. Неизвестный номер — ответ 404.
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
    private final PageService pages;

    public SourceController(SourceService sources, SectionService sections, FragmentService fragments,
                            QuizService quiz, PageService pages) {
        this.sources = sources;
        this.sections = sections;
        this.fragments = fragments;
        this.quiz = quiz;
        this.pages = pages;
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
     *   <li>веб-страница с адресом курса MS Learn ({@link MsLearnPages#isTraining}) в источнике — загрузчик MS Learn
     *   (до десятков секунд, без окна правки: learning path → модули → units), затем страница источника; в подтеме
     *   и главе — ошибка у поля: курс добавляется в источник;</li>
     *   <li>веб-страница и часть книги PDF, которую надо проверить ({@link SectionService#needsReview}), становятся
     *   текстом, и страница источника возвращается с открытым окном правки;</li>
     *   <li>пункты оглавления EPUB (§206) и остальные части PDF сохраняются сразу, без окна правки (§220, §221); если
     *   такие разделы уже есть — после ответов на вопросы о них;</li>
     *   <li>текст — исправленный текст сохраняется разделами, затем страница источника или — если текст
     *   добавлялся в главу — страница главы; раздел, который уже есть, заменяется
     *   только с согласия пользователя: вопрос — до окна правки, без него — до сохранения (§208, §220).</li>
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
            if (importForm.isPage() && MsLearnPages.isTraining(importForm.getAddress())) {
                if (importForm.getParentId() != null) {
                    throw new ImportException("Курс MS Learn добавляется в источник: «Добавить» на странице источника");
                }
                sections.importSection(id, importForm.getAddress());
                return "redirect:/sources/" + id;
            }
            if (importForm.isFragment() || importForm.isEpub() || importForm.isPage()) {
                String markdown = converted(id, importForm).strip();
                List<DuplicateSection> duplicates = sections.duplicates(id, importForm.getParentId(), markdown);
                boolean withoutEditor = importForm.isEpub()
                        || importForm.isFragment() && !sections.needsReview(markdown);
                if (withoutEditor && duplicates.isEmpty()) {
                    sections.importText(id, importForm.getParentId(), markdown, List.of());
                    return afterImport(id, importForm);
                }
                importForm.setMarkdown(markdown);
                importForm.setMode(ImportForm.TEXT_MODE);
                model.addAttribute("withoutEditor", withoutEditor);
                return duplicates.isEmpty() ? render(id, model, EDITOR_DIALOG) : renderDuplicates(id, model, duplicates, false);
            }
            if (importForm.isSubtopic()) {
                long subtopic = addSubtopic(id, importForm);
                return "redirect:/sections/" + subtopic;
            }
            if (!importForm.isText()) {
                // Окно, открытое до обновления страницы, могло прислать прежний режим «Курс MS Learn».
                throw new ImportException("Выберите, что добавить, и повторите");
            }
            sections.importText(id, importForm.getParentId(), importForm.getMarkdown(),
                    importForm.getReplace());
            return afterImport(id, importForm);
        } catch (DuplicateSectionsException found) {
            // Заголовок в окне правки переименован в название другого раздела — тот же вопрос перед сохранением.
            return renderDuplicates(id, model, found.duplicates(), true);
        } catch (ImportException failed) {
            binding.rejectValue(fieldOf(importForm), "import", failed.getMessage());
            return render(id, model, dialog);
        } catch (IOException unreadable) {
            binding.rejectValue("file", "import", "Файл не прочитан: " + unreadable.getMessage());
            return render(id, model, dialog);
        }
    }

    /** @return страница узла, в который добавлен текст, или источника */
    private static String afterImport(long id, ImportForm form) {
        return form.getParentId() != null ? "redirect:/sections/" + form.getParentId() : "redirect:/sources/" + id;
    }

    /** @return текст страницы сайта, отмеченных пунктов оглавления EPUB или пункта PDF; у PDF без выбранного пункта — страниц из полей */
    private String converted(long id, ImportForm form) throws IOException {
        if (form.isPage()) {
            return pages.convert(id, form.getAddress());
        }
        if (form.isEpub()) {
            return fragments.convertEpub(id, form.getFile().getBytes(), form.getTocItem(),
                    form.getParentId() == null);
        }
        if (!form.getTocItem().isEmpty()) {
            return fragments.convertPdfEntry(id, form.getFile().getBytes(), form.getTocItem().getFirst());
        }
        return fragments.convert(id, form.getFile().getBytes(), form.getFromPage() == null ? 1 : form.getFromPage(),
                form.getToPage() == null ? 0 : form.getToPage());
    }

    /**
     * Оглавление книги для окна «Добавить» (§190): {@code app.js} присылает выбранный файл, как только он выбран, и
     * подставляет ответ — кусок HTML ({@code fragments/toc :: tree}) — под полем файла. Файл не хранится: с формой
     * он уходит ещё раз вместе с выбранным пунктом. У PDF без закладок дерево пустое — страницы указываются полями.
     *
     * @param file файл книги
     * @param mode режим окна: {@code epub} — EPUB, иначе PDF
     * @return дерево пунктов или сообщение, почему его нет (не EPUB, постраничный, без оглавления, файл не читается)
     */
    @PostMapping("/toc")
    public String contents(@PathVariable long id, @RequestParam("file") MultipartFile file,
                           @RequestParam(defaultValue = ImportForm.FRAGMENT_MODE) String mode, Model model) {
        sources.get(id);   // источника нет — 404, как у страницы источника
        boolean epub = ImportForm.EPUB_MODE.equals(mode);
        model.addAttribute("several", epub);   // у EPUB — флажки, у PDF — один пункт (§206)
        try {
            model.addAttribute("entries", epub
                    ? fragments.epubContents(file.getBytes()) : fragments.pdfContents(file.getBytes()));
        } catch (ImportException failed) {
            model.addAttribute("error", failed.getMessage());
        } catch (IOException unreadable) {
            model.addAttribute("error", "Файл не прочитан: " + unreadable.getMessage());
        }
        return "fragments/toc :: tree";
    }

    /** Подтема: название из формы или страницы по адресу; вводный текст — текст страницы. */
    private long addSubtopic(long sourceId, ImportForm form) {
        String title = form.getTitle();
        String html = null;
        String origin = null;
        if (form.getAddress() != null && !form.getAddress().isBlank()) {
            PageContent.Page page = pages.intro(sourceId, form.getAddress());
            html = page.html();
            origin = page.url();
            if (title == null || title.isBlank()) {
                title = page.title();
            }
        }
        return sections.addSubtopic(sourceId, form.getParentId(), new Subtopic(title, origin, html));
    }

    /** Поле, обязательное в режиме формы, заполнено. */
    private static void requireFilled(ImportForm form, BindingResult binding) {
        if (form.isSubtopic()) {
            if ((form.getTitle() == null || form.getTitle().isBlank()) && (form.getAddress() == null || form.getAddress().isBlank())) {
                binding.rejectValue("title", "required", "Введите название или адрес страницы");
            }
        } else if ((form.isFragment() || form.isEpub()) && !form.hasFile()) {
            binding.rejectValue("file", "required", form.isEpub() ? "Выберите файл EPUB" : "Выберите файл PDF");
        } else if (form.isEpub() && form.getTocItem().isEmpty()) {
            binding.rejectValue("file", "required", "Отметьте пункты оглавления");
        } else if (form.isText() && (form.getMarkdown() == null || form.getMarkdown().isBlank())) {
            binding.rejectValue("markdown", "required", "Текст пуст");
        } else if (!form.isFragment() && !form.isEpub() && !form.isText()
                && (form.getAddress() == null || form.getAddress().isBlank())) {
            binding.rejectValue("address", "required", "Вставьте адрес страницы");
        }
    }

    private static String fieldOf(ImportForm form) {
        if (form.isSubtopic()) {
            return form.getAddress() == null || form.getAddress().isBlank() ? "title" : "address";
        }
        if (form.isFragment() || form.isEpub()) {
            return "file";
        }
        return form.isText() ? "markdown" : "address";
    }

    /**
     * Картинка из буфера в редакторе текста источника ({@link SectionService#addPastedImage}): тело запроса —
     * содержимое картинки, тип — заголовок {@code Content-Type}.
     *
     * @return 200 и адрес рисунка ({@code /assets/12}) для ссылки в тексте; 400 и сообщение — не картинка, пуста или
     *         слишком велика; 404 — источника нет
     */
    @PostMapping(value = "/assets", produces = "text/plain;charset=UTF-8")
    public ResponseEntity<String> pasteImage(@PathVariable long id,
                                             @RequestHeader(HttpHeaders.CONTENT_TYPE) String contentType,
                                             @RequestBody byte[] image) {
        try {
            return ResponseEntity.ok(sections.addPastedImage(id, contentType, image));
        } catch (ImportException refused) {
            return ResponseEntity.badRequest().body(refused.getMessage());
        }
    }

    /** Удаляет источник со всеми разделами после подтверждения в окне и возвращает в Библиотеку. */
    @PostMapping("/delete")
    public String delete(@PathVariable long id) {
        sources.delete(id);
        return "redirect:/library";
    }

    /**
     * Вопросы «Заменить / Отменить» — отдельное окно на каждый раздел, который в источнике уже есть (§208, §210); окна
     * по очереди открывает {@code app.js}, за ними — окно правки или, если оно не нужно (атрибут
     * {@code withoutEditor}), — сразу сохранение (§220, §221).
     *
     * @param saving текст уже правили и сохраняют: «Отменить» оставляет раздел в тексте, а не убирает из него
     */
    private String renderDuplicates(long id, Model model, List<DuplicateSection> duplicates, boolean saving) {
        model.addAttribute("duplicates", duplicates);
        model.addAttribute("saving", saving);
        return render(id, model, null);
    }

    /** @param openDialog окно, открытое сразу (форма вернулась с ошибками), или {@code null} */
    private String render(long id, Model model, String openDialog) {
        model.addAttribute("source", sources.get(id));
        model.addAttribute("outline", sections.outline(id));
        model.addAttribute("unchecked", sections.uncheckedInSource(id));
        model.addAttribute("due", quiz.due(id));
        model.addAttribute("kinds", SourceKind.values());
        model.addAttribute("technologies", sources.technologies());
        model.addAttribute("openDialog", openDialog);
        // Добавление в узел: окна показывают его название.
        Object form = model.getAttribute("importForm");
        if (form instanceof ImportForm importForm && importForm.getParentId() != null) {
            model.addAttribute("parentTitle", sections.section(importForm.getParentId()).heading().title());
            model.addAttribute("parentRole", "NODE");
        }
        return "source";
    }
}
