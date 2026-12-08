package com.mindry.pdfparse;

/**
 * Нераспознанный фрагмент страницы (артефакт, правила разбора §0): его буквы в текст не идут, на его месте — пометка
 * «проверить» ({@link ParagraphAssembler}); в предпросмотре фрагмент выделяется в «Оригинале» и вставляется таблицей
 * («Распознать») или картинкой (решение владельца 08.12, §156).
 *
 * @param kind  вид: {@link #TABLE}, {@link #FIGURE}
 * @param area  место на странице
 * @param quote    первые слова фрагмента — по ним место находится в «Оригинале»
 * @param markdown распознанный текст фрагмента (таблица Markdown, {@link TableText}, §158) — встаёт вместо пометки;
 *                 пусто — пометка «проверить»
 */
public record Artifact(String kind, Area area, String quote, String markdown) {

    /** Артефакт без распознанного текста — пометкой. */
    public Artifact(String kind, Area area, String quote) {
        this(kind, area, quote, "");
    }

    /** Вид артефакта — таблица ({@link Tables}). */
    public static final String TABLE = "таблица";
    /** Вид артефакта — рисунок ({@link Figures}, §157). */
    public static final String FIGURE = "рисунок";
}
