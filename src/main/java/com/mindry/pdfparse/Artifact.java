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
 * @param picture  картинка артефакта: номер во фрагменте — под пометкой его картинка (решение владельца 10.12, §170,
 *                 §175) — и поворот для чтения (§179)
 */
public record Artifact(String kind, Area area, String quote, String markdown, Picture picture) {

    /**
     * Картинка артефакта.
     *
     * @param number номер во фрагменте (с 1; {@link BookParser#FIGURE_LINK}); 0 — картинки нет
     * @param turns  на сколько четвертей оборота по часовой стрелке её повернуть, чтобы текст читался (повёрнутая
     *               таблица, {@link Turned}, §179); 0 — не поворачивать
     */
    public record Picture(int number, int turns) {

        /** Без картинки и без поворота. */
        static final Picture NONE = new Picture(0, 0);
    }

    /** Артефакт без номера картинки (до вырезки или распознанный). */
    public Artifact(String kind, Area area, String quote, String markdown) {
        this(kind, area, quote, markdown, Picture.NONE);
    }

    /** Артефакт без распознанного текста — пометкой. */
    public Artifact(String kind, Area area, String quote) {
        this(kind, area, quote, "");
    }

    /** @return тот же артефакт с номером его картинки во фрагменте ({@link BookParser}, §175) */
    Artifact withFigure(int number) {
        return new Artifact(kind, area, quote, markdown, new Picture(number, picture.turns()));
    }

    /** @return номер картинки во фрагменте; 0 — картинки нет */
    public int figure() {
        return picture.number();
    }

    /** Вид артефакта — таблица ({@link Tables}). */
    public static final String TABLE = "таблица";
    /** Вид артефакта — рисунок ({@link Figures}, §157). */
    public static final String FIGURE = "рисунок";
}
