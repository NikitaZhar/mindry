package com.mindry.text;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

/**
 * Очистка HTML перед сохранением: остаются только разрешённые теги и атрибуты, всё остальное (скрипты, формы,
 * оформление сайтов) удаляется. Сохранённый HTML показывается без экранирования ({@code th:utext}) — поэтому
 * весь HTML разделов проходит через этот класс.
 */
public final class SafeHtml {

    /**
     * Теги текста, кода, таблиц, рисунков и сносок; {@code class} — для Note, подписей версий кода, языка кода и
     * сносок; {@code id} у пункта сноски — цель ссылки {@code #fn-1}.
     */
    private static final Safelist ALLOWED = Safelist.relaxed()
            .addTags("kbd", "section")
            .addAttributes("section", "class")
            .addAttributes("li", "id")
            .addAttributes("sup", "class")
            .addAttributes("a", "class")
            .addAttributes("div", "class")
            .addAttributes("p", "class")
            .addAttributes("code", "class")
            .preserveRelativeLinks(true);

    /** Предпросмотр: то же и номер строки блока {@code data-line} — для прокрутки к месту курсора. */
    private static final Safelist PREVIEW = new Safelist(ALLOWED).addAttributes(":all", "data-line");

    private SafeHtml() {
    }

    /** Как {@link #clean}, с номерами строк блоков — только для предпросмотра, не для сохранения. */
    public static String cleanPreview(String html, String baseUri) {
        return Jsoup.clean(html, baseUri, PREVIEW).strip();
    }

    /**
     * @param html    HTML из любого источника
     * @param baseUri адрес, от которого проверяются относительные ссылки; сами относительные ссылки
     *                ({@code /assets/12}) остаются относительными
     * @return очищенный HTML
     */
    public static String clean(String html, String baseUri) {
        return Jsoup.clean(html, baseUri, ALLOWED).strip();
    }
}
