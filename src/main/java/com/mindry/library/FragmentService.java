package com.mindry.library;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.mindry.pdf.Figure;
import com.mindry.pdf.PdfException;
import com.mindry.pdf.PdfMarkdown;
import com.mindry.pdf.PdfProperties;
import com.mindry.pdf.PdfReader;

/**
 * Режим «Скопировать фрагмент»: страницы файла PDF становятся текстом Markdown для правки в редакторе.
 * Рисунки и таблицы сохраняются сразу — черновыми рисунками источника ({@link AssetRepository}); в тексте они
 * ссылками {@code /assets/N}. Раздел они получают, когда пользователь сохранит текст ({@link SectionService#importText}).
 */
@Service
public class FragmentService {

    private static final String PNG = "image/png";
    private static final String ASSET_PATH = "/assets/";
    private static final String FIGURE_ADDRESS = "pdf-figure:";
    /** Язык блоков кода по технологии источника; технология не из списка — блоки без языка. */
    private static final Map<String, String> CODE_LANGUAGES = Map.of(
            "java", "java", "spring", "java", "kotlin", "kotlin", "python", "python",
            "javascript", "javascript", "typescript", "typescript", "sql", "sql", "go", "go");

    private final PdfReader reader;
    private final SourceRepository sources;
    private final AssetRepository assets;
    private final List<Pattern> junk;

    /** @param properties шаблоны строк-мусора книг ({@code mindry.pdf.junk-patterns}): водяные знаки, служебные надписи */
    public FragmentService(PdfReader reader, SourceRepository sources, AssetRepository assets, PdfProperties properties) {
        this.reader = reader;
        this.sources = sources;
        this.assets = assets;
        this.junk = properties.junkPatterns().stream().map(Pattern::compile).toList();
    }

    /**
     * @param sourceId источник
     * @param pdf      содержимое файла
     * @param from     первая страница, с 1
     * @param to       последняя страница включительно; 0 — до конца файла
     * @return текст Markdown фрагмента с рисунками {@code /assets/N}
     * @throws SourceNotFoundException если источника нет
     * @throws ImportException         если файл не читается или страницы указаны неверно
     */
    public String convert(long sourceId, byte[] pdf, int from, int to) {
        Source source = sources.findById(sourceId).orElseThrow(() -> new SourceNotFoundException(sourceId));
        PdfMarkdown.Result result;
        try {
            result = PdfMarkdown.build(reader.read(pdf, from, to), language(source.card().technology()), junk);
        } catch (PdfException failed) {
            throw new ImportException(failed.getMessage(), failed);
        }
        String markdown = result.markdown();
        List<Figure> figures = result.figures();
        for (int index = figures.size(); index >= 1; index--) {
            Figure figure = figures.get(index - 1);
            long id = assets.insert(sourceId, null, new ImportedFile(FIGURE_ADDRESS + index, PNG, figure.png()));
            markdown = markdown.replace("(" + PdfMarkdown.FIGURE_LINK + index + ")", "(" + ASSET_PATH + id + ")");
        }
        return markdown;
    }

    static String language(String technology) {
        return CODE_LANGUAGES.getOrDefault(technology.strip().toLowerCase(Locale.ROOT), "");
    }
}
