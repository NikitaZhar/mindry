package com.mindry.library;

/** Форма окна «Изменить раздел»: весь раздел одним текстом Markdown — заголовок раздела и подразделы. */
public class SectionForm {

    private String markdown;

    /** @return форма с текстом раздела */
    public static SectionForm of(String markdown) {
        SectionForm form = new SectionForm();
        form.markdown = markdown;
        return form;
    }

    public String getMarkdown() {
        return markdown;
    }

    public void setMarkdown(String markdown) {
        this.markdown = markdown;
    }
}
