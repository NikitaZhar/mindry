package com.mindry.library;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Данные формы карточки источника — одной и той же для «Создать» и «Обновить».
 * Класс с get/set, а не record: так Spring заполняет его из полей формы, а Thymeleaf — поля формы из него.
 * Правила полей заданы аннотациями Bean Validation; сообщения показываются у поля.
 */
public class SourceForm {

    @NotBlank(message = "Введите название")
    @Size(max = 300, message = "Не длиннее 300 знаков")
    private String title;

    @NotNull(message = "Выберите вид")
    private SourceKind kind;

    @NotBlank(message = "Введите технологию")
    @Size(max = 100, message = "Не длиннее 100 знаков")
    private String technology;

    @Size(max = 100, message = "Не длиннее 100 знаков")
    private String productVersion;

    @Size(max = 2000, message = "Не длиннее 2000 знаков")
    private String address;

    /** При изменении карточки передаётся скрытым полем и не сохраняется. */
    @NotNull(message = "Укажите дату")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate addedOn;

    /**
     * Пустая форма нового источника.
     *
     * @param today дата, которая стоит в поле «Дата добавления»
     * @return форма без введённых данных
     */
    public static SourceForm empty(LocalDate today) {
        SourceForm form = new SourceForm();
        form.addedOn = today;
        return form;
    }

    /**
     * Форма, заполненная данными сохранённого источника, — для «Изменить карточку».
     *
     * @param source сохранённый источник
     * @return форма с полями источника
     */
    public static SourceForm of(Source source) {
        SourceForm form = new SourceForm();
        SourceCard card = source.card();
        form.title = card.title();
        form.kind = card.kind();
        form.technology = card.technology();
        form.productVersion = card.productVersion();
        form.address = card.address();
        form.addedOn = source.addedOn();
        return form;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public SourceKind getKind() {
        return kind;
    }

    public void setKind(SourceKind kind) {
        this.kind = kind;
    }

    public String getTechnology() {
        return technology;
    }

    public void setTechnology(String technology) {
        this.technology = technology;
    }

    public String getProductVersion() {
        return productVersion;
    }

    public void setProductVersion(String productVersion) {
        this.productVersion = productVersion;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public LocalDate getAddedOn() {
        return addedOn;
    }

    public void setAddedOn(LocalDate addedOn) {
        this.addedOn = addedOn;
    }
}
