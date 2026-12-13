package com.mindry.library;

import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Формы добавления раздела. Окно «Добавить раздел»: подтема — название и, если нужно, вводный текст страницы
 * ({@link #SUBTOPIC_MODE}), веб-страница любого сайта, одна или со вложенными по меню ({@link #PAGE_MODE}; адрес курса
 * MS Learn загружает загрузчик MS Learn), или часть книги — файл PDF и страницы ({@link #FRAGMENT_MODE}) или файл EPUB и
 * пункт его оглавления ({@link #EPUB_MODE}, §190). Страница и часть книги открываются в окне правки текста ({@link #TEXT_MODE}), оттуда текст сохраняется — в источник или, если
 * задана {@link #getParentId() глава}, в неё. Обязательность полей зависит от режима — её проверяет контроллер.
 */
public class ImportForm {

    public static final String PAGE_MODE = "page";
    public static final String SUBTOPIC_MODE = "subtopic";
    public static final String FRAGMENT_MODE = "fragment";
    public static final String EPUB_MODE = "epub";
    public static final String TEXT_MODE = "text";

    /** Режим окна при открытии — веб-страница. */
    private String mode = PAGE_MODE;

    @Size(max = 2000, message = "Не длиннее 2000 знаков")
    private String address;

    private MultipartFile file;

    @Min(value = 1, message = "Страницы считаются с 1")
    private Integer fromPage;

    @Min(value = 1, message = "Страницы считаются с 1")
    private Integer toPage;

    private String markdown;

    /** Пункт оглавления книги — номера на каждом уровне через точку ({@code 3.1}), §190. */
    @Size(max = 100, message = "Не длиннее 100 знаков")
    private String tocItem;

    /** Разделы — пререквизиты источника: в оглавлении первыми. */
    private boolean prerequisite;

    /** Подтема или глава, в которую добавляется текст или подтема, или {@code null} — верхний уровень источника. */
    private Long parentId;

    /** Режим «Подтема»: название; пусто — название страницы по адресу. */
    @Size(max = 300, message = "Не длиннее 300 знаков")
    private String title;

    /** Режим «Веб-страница»: со вложенными страницами по меню сайта. */
    private boolean subpages;

    public boolean isSubtopic() {
        return SUBTOPIC_MODE.equals(mode);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public boolean isSubpages() {
        return subpages;
    }

    public void setSubpages(boolean subpages) {
        this.subpages = subpages;
    }

    public boolean isPage() {
        return PAGE_MODE.equals(mode);
    }

    public Long getParentId() {
        return parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public boolean isFragment() {
        return FRAGMENT_MODE.equals(mode);
    }

    public boolean isEpub() {
        return EPUB_MODE.equals(mode);
    }

    public String getTocItem() {
        return tocItem;
    }

    public void setTocItem(String tocItem) {
        this.tocItem = tocItem;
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
