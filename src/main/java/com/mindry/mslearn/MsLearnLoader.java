package com.mindry.mslearn;

import java.util.ArrayList;
import java.util.List;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.mindry.library.ImportException;
import com.mindry.library.ImportedFile;
import com.mindry.library.ImportedSection;
import com.mindry.library.SectionHeading;
import com.mindry.library.SectionKind;
import com.mindry.library.SectionLoader;
import com.mindry.library.SectionNotes;
import com.mindry.library.UnitContent;

/**
 * Загрузка раздела MS Learn по адресу: вид раздела определяется по самой странице.
 * <ul>
 *   <li>learning path — список модулей из каталога MS Learn (на странице learning path его нет: он подгружается
 *   скриптом), затем каждый модуль;</li>
 *   <li>модуль — название, описание, требования и units со страницы модуля, затем каждый unit;</li>
 *   <li>unit — заголовок, текст и рисунки.</li>
 * </ul>
 * Сеть — только через {@link MsLearnClient}, разбор — только через {@link MsLearnPages}.
 */
@Component
public class MsLearnLoader implements SectionLoader {

    private static final Logger log = LoggerFactory.getLogger(MsLearnLoader.class);

    private final MsLearnClient client;
    private final String locale;

    public MsLearnLoader(MsLearnClient client, @Value("${mindry.mslearn.locale}") String locale) {
        this.client = client;
        this.locale = locale;
    }

    @Override
    public ImportedSection load(String address) {
        String url = MsLearnPages.normalize(address, locale);
        Document page = fetch(url);
        return switch (MsLearnPages.topic(page)) {
            case LEARNING_PATH -> learningPath(page);
            case MODULE -> module(page);
            case UNIT -> unit(page);
            case OTHER -> throw new ImportException("Это не learning path, не модуль и не unit: " + url);
        };
    }

    private ImportedSection learningPath(Document page) {
        String uid = MsLearnPages.uid(page);
        List<ImportedSection> modules = new ArrayList<>();
        for (String moduleUid : MsLearnPages.catalogModules(client.catalog("learningPaths", uid))) {
            String moduleUrl = MsLearnPages.normalize(MsLearnPages.catalogUrl(client.catalog("modules", moduleUid)), locale);
            modules.add(module(fetch(moduleUrl)));
        }
        log.info("learning path loaded uid={} modules={}", uid, modules.size());
        return section(SectionKind.LEARNING_PATH, page, new SectionNotes(MsLearnPages.summary(page), List.of()), modules);
    }

    private ImportedSection module(Document page) {
        List<ImportedSection> units = new ArrayList<>();
        for (String unitUrl : MsLearnPages.unitUrls(page)) {
            units.add(unit(fetch(MsLearnPages.normalize(unitUrl, locale))));
        }
        SectionNotes notes = new SectionNotes(MsLearnPages.summary(page), MsLearnPages.prerequisites(page));
        return section(SectionKind.MODULE, page, notes, units);
    }

    private ImportedSection unit(Document page) {
        String html = MsLearnPages.unitHtml(page);
        List<ImportedFile> images = new ArrayList<>();
        for (String imageUrl : MsLearnPages.imageUrls(html)) {
            client.image(imageUrl).ifPresent(images::add);
        }
        SectionHeading heading = new SectionHeading(SectionKind.UNIT, MsLearnPages.title(page), page.location());
        return new ImportedSection(heading, new SectionNotes(null, List.of()), new UnitContent(html, images), List.of());
    }

    private static ImportedSection section(SectionKind kind, Document page, SectionNotes notes,
                                           List<ImportedSection> children) {
        SectionHeading heading = new SectionHeading(kind, MsLearnPages.title(page), page.location());
        return new ImportedSection(heading, notes, null, children);
    }

    /** Страница по адресу; её адрес в документе ({@code location()}) — канонический. */
    private Document fetch(String url) {
        MsLearnClient.FetchedPage fetched = client.page(url);
        return Jsoup.parse(fetched.html(), MsLearnPages.canonical(fetched.html(), fetched.url()));
    }
}
