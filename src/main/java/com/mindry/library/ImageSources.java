package com.mindry.library;

import java.util.Map;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/** Замена адресов рисунков в сохранённом HTML unit. */
final class ImageSources {

    private ImageSources() {
    }

    /**
     * @param html    очищенный HTML unit
     * @param sources полный адрес рисунка на сайте → адрес сохранённой копии ({@code /assets/12})
     * @return тот же HTML, где у скачанных рисунков адрес копии; остальные рисунки не меняются
     */
    static String replace(String html, Map<String, String> sources) {
        Document document = Jsoup.parseBodyFragment(html);
        for (Element image : document.select("img[src]")) {
            String local = sources.get(image.attr("src"));
            if (local != null) {
                image.attr("src", local);
            }
        }
        return document.body().html();
    }
}
