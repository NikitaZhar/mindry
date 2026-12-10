package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Пометка «сноска без текста» (§181; как у нынешнего разбора — {@code PdfDoubts}, §90): ссылка {@code [^N]}, для которой
 * в тексте фрагмента нет примечания {@code [^N]: …}. Чаще всего это верхний индекс («2[^31]» — степень) или примечание,
 * которое разбор не узнал (Pro Spring 6: «1 https://projectreactor.io», §180). Пометка — сразу после блока со ссылкой;
 * цитата — конец текста блока до ссылки включительно: по ней «Оригинал» находит место; «Исправить» в редакторе
 * ({@code app.js}, {@code doubtFix}) делает верхний индекс, только если ссылка вплотную за цифрой («2^31» — степень);
 * за словом — сноска без узнанного примечания, исправления нет (решение владельца 10.12, §182).
 */
final class MissingNotes {

    /** Причина пометки — как у нынешнего разбора ({@code PdfDoubts.NO_FOOTNOTE}): на неё смотрит редактор. */
    static final String REASON = "сноска без текста";
    private static final Pattern REFERENCE = Pattern.compile("\\[\\^([^\\]]+)\\](?!:)");
    private static final Pattern NOTE = Pattern.compile("^\\[\\^([^\\]]+)\\]:");
    /** Цитата — не длиннее стольких знаков (как у нынешнего разбора). */
    private static final int QUOTE = 80;
    private static final String MARK = "<!-- проверить: ";

    private MissingNotes() {
    }

    /**
     * @param blocks блоки текста фрагмента по порядку
     * @param pages  страница каждого блока
     * @return блоки с пометками после блоков, где есть ссылка без примечания (одна пометка на ссылку)
     */
    static List<String> mark(List<String> blocks, List<Integer> pages) {
        Set<String> notes = new LinkedHashSet<>();
        blocks.forEach(block -> {
            Matcher note = NOTE.matcher(block);
            if (note.find()) {
                notes.add(note.group(1));
            }
        });
        List<String> out = new ArrayList<>();
        Set<String> marked = new LinkedHashSet<>();
        for (int index = 0; index < blocks.size(); index++) {
            String block = blocks.get(index);
            out.add(block);
            if (block.startsWith(MARK) || NOTE.matcher(block).find()) {
                continue;
            }
            Matcher reference = REFERENCE.matcher(block);
            while (reference.find()) {
                if (!notes.contains(reference.group(1)) && marked.add(reference.group(1))) {
                    out.add(MARK + "стр. " + pages.get(index) + " — " + REASON + ": «" + quote(block, reference.end())
                            + "» -->");
                }
            }
        }
        return out;
    }

    /** @return текст блока до {@code end}: с начала его последней строки, не длиннее {@link #QUOTE}, без «»» и «-->» */
    static String quote(String block, int end) {
        String line = block.substring(block.lastIndexOf('\n', end - 1) + 1, end);
        String tail = line.length() > QUOTE ? line.substring(line.length() - QUOTE) : line;
        return tail.replace("»", "\"").replace("-->", "–>");
    }
}
