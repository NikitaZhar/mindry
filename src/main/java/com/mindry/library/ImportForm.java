package com.mindry.library;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Формы добавления раздела. Окно «Добавить раздел»: подтема — название и, если нужно, вводный текст страницы
 * ({@link #SUBTOPIC_MODE}), веб-страница любого сайта ({@link #PAGE_MODE}; адрес курса
 * MS Learn загружает загрузчик MS Learn), или часть книги — файл PDF и страницы ({@link #FRAGMENT_MODE}) или файл EPUB и
 * пункты его оглавления ({@link #EPUB_MODE}, §190, §206). Страница и часть PDF, которую надо проверить,
 * открываются в окне правки текста ({@link #TEXT_MODE}), оттуда текст сохраняется; остальное — сразу (§220, §221) — в источник или, если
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

    /**
     * Выбранные пункты оглавления книги — номера на каждом уровне через точку ({@code 3.1}), §190: у PDF — один, у
     * EPUB — сколько отмечено, по порядку книги (§206). Поля формы с одним именем Spring собирает в список.
     */
    private List<String> tocItem = List.of();

    /** Номера разделов источника, которые пользователь согласился заменить загружаемым текстом (§208). */
    private List<Long> replace = List.of();

    /** Подтема или глава, в которую добавляется текст или подтема, или {@code null} — верхний уровень источника. */
    private Long parentId;

    /** Режим «Подтема»: название; пусто — название страницы по адресу. */
    @Size(max = 300, message = "Не длиннее 300 знаков")
    private String title;

    public boolean isSubtopic() {
        return SUBTOPIC_MODE.equals(mode);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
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

    public List<String> getTocItem() {
        return tocItem;
    }

    public void setTocItem(List<String> tocItem) {
        this.tocItem = tocItem;
    }

    public List<Long> getReplace() {
        return replace;
    }

    public void setReplace(List<Long> replace) {
        this.replace = replace;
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
}
