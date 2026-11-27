package com.mindry.library;

import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Формы добавления раздела. Окно «Добавить раздел»: ссылка на раздел сайта ({@link #LINK_MODE}) или фрагмент файла
 * PDF — файл и страницы ({@link #FRAGMENT_MODE}). Фрагмент открывается в окне правки текста ({@link #TEXT_MODE}),
 * оттуда текст сохраняется. Обязательность полей зависит от режима — её проверяет контроллер.
 */
public class ImportForm {

    public static final String LINK_MODE = "link";
    public static final String FRAGMENT_MODE = "fragment";
    public static final String TEXT_MODE = "text";

    private String mode = LINK_MODE;

    @Size(max = 2000, message = "Не длиннее 2000 знаков")
    private String address;

    private MultipartFile file;

    @Min(value = 1, message = "Страницы считаются с 1")
    private Integer fromPage;

    @Min(value = 1, message = "Страницы считаются с 1")
    private Integer toPage;

    private String markdown;

    /** Разделы — пререквизиты источника: в оглавлении первыми. */
    private boolean prerequisite;

    public boolean isFragment() {
        return FRAGMENT_MODE.equals(mode);
    }

    public boolean isText() {
        return TEXT_MODE.equals(mode);
    }

    /** @return выбран файл */
    public boolean hasFile() {
        return file != null && !file.isEmpty();
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public MultipartFile getFile() {
        return file;
    }

    public void setFile(MultipartFile file) {
        this.file = file;
    }

    public Integer getFromPage() {
        return fromPage;
    }

    public void setFromPage(Integer fromPage) {
        this.fromPage = fromPage;
    }

    public Integer getToPage() {
        return toPage;
    }

    public void setToPage(Integer toPage) {
        this.toPage = toPage;
    }

    public String getMarkdown() {
        return markdown;
    }

    public void setMarkdown(String markdown) {
        this.markdown = markdown;
    }

    public boolean isPrerequisite() {
        return prerequisite;
    }

    public void setPrerequisite(boolean prerequisite) {
        this.prerequisite = prerequisite;
    }
}
