package com.mindry.library;

/** Форма окна «Изменить раздел»: весь раздел одним текстом Markdown — заголовок раздела и подразделы. */
public class SectionForm {

    private String markdown;

    /** Флажок «Вопросы» узла (технический проект §0б, п. 11). */
    private boolean quiz;

    /** Тема учебного плана, из которого открыт раздел ({@code ?plan=} в адресе формы), или {@code null}. */
    private Long plan;

    /** Раздел, на который ссылается план ({@code ?from=}), или {@code null}. */
    private Long from;

    /**
     * @param markdown текст узла с заголовками внутри
     * @param quiz     у узла сейчас флажок «Вопросы»
     * @return форма с текстом раздела
     */
    public static SectionForm of(String markdown, boolean quiz) {
        SectionForm form = new SectionForm();
        form.markdown = markdown;
        form.quiz = quiz;
        return form;
    }

    public boolean isQuiz() {
        return quiz;
    }

    public void setQuiz(boolean quiz) {
        this.quiz = quiz;
    }

    public Long getPlan() {
        return plan;
    }

    public void setPlan(Long plan) {
        this.plan = plan;
    }

    public Long getFrom() {
        return from;
    }

    public void setFrom(Long from) {
        this.from = from;
    }

    public String getMarkdown() {
        return markdown;
    }

    public void setMarkdown(String markdown) {
        this.markdown = markdown;
    }
}
