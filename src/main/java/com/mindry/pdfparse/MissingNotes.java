package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Пометка «сноска без текста» (§181; как у прежнего разбора — {@code PdfDoubts}, §90): ссылка {@code [^N]}, для которой
 * в ближайшем следующем списке примечаний нет примечания {@code [^N]: …} (§189). Чаще всего это верхний индекс («2[^31]» — степень) или примечание,
 * которое разбор не узнал (Pro Spring 6: «1 https://projectreactor.io», §180). Пометка — сразу после блока со ссылкой;
 * цитата — конец текста блока до ссылки включительно: по ней «Оригинал» находит место; «Исправить» в редакторе
 * ({@code app.js}, {@code doubtFix}) делает верхний индекс, только если ссылка вплотную за цифрой («2^31» — степень);
 * за словом — сноска без узнанного примечания, исправления нет (решение владельца 10.12, §182).
 */
final class MissingNotes {

    /** Причина пометки — как у прежнего разбора ({@code PdfDoubts.NO_FOOTNOTE}): на неё смотрит редактор. */
    static final String REASON = "сноска без текста";
    private static final Pattern REFERENCE = Pattern.compile("\\[\\^([^\\]]+)\\](?!:)");
    private static final Pattern NOTE = Pattern.compile("^\\[\\^([^\\]]+)\\]:");
    /** Цитата — не длиннее стольких знаков (как у прежнего разбора). */
    private static final int QUOTE = 80;
    private static final String MARK = "<!-- проверить: ";

    private MissingNotes() {
    }

    /**
     * Ссылка сверяется с ближайшим следующим списком примечаний (примечания подряд — внизу страницы или в конце главы,
     * как в {@code scripts/footnote-check.py}): номера сносок по главам начинаются заново, и «[^3]:» первой главы не
     * закрывает «[^3]» второй. Ссылка после последнего списка — без примечания.
     *
     * @param blocks блоки текста фрагмента по порядку
     * @param pages  страница каждого блока
     * @return блоки с пометками после блоков, где есть ссылка без примечания (одна пометка на номер до каждого списка)
     */
    static List<String> mark(List<String> blocks, List<Integer> pages) {
        List<Set<String>> following = followingNotes(blocks);
        List<String> out = new ArrayList<>();
        // Отмеченные номера — по спискам (по самому множеству списка): тот же номер до другого списка — другая сноска.
        Map<Set<String>, Set<String>> marked = new IdentityHashMap<>();
        for (int index = 0; index < blocks.size(); index++) {
            String block = blocks.get(index);
            out.add(block);
            if (block.startsWith(MARK) || NOTE.matcher(block).find()) {
                continue;
            }
            Set<String> notes = following.get(index);
            Matcher reference = REFERENCE.matcher(block);
            while (reference.find()) {
                String number = reference.group(1);
                if (!notes.contains(number) && marked.computeIfAbsent(notes, list -> new HashSet<>()).add(number)) {
                    out.add(MARK + "стр. " + pages.get(index) + " — " + REASON + ": «" + quote(block, reference.end())
                            + "» -->");
                }
            }
        }
        return out;
    }

    /**
     * @return для каждого блока — номера ближайшего следующего за ним списка примечаний (у блока-примечания — его
     *         списка); списков дальше нет — пустое множество. Пометки «проверить» между примечаниями список не рвут
     */
    private static List<Set<String>> followingNotes(List<String> blocks) {
        List<Set<String>> following = new ArrayList<>(Collections.nCopies(blocks.size(), Set.<String>of()));
        Set<String> current = new LinkedHashSet<>();
        boolean inList = false;
        for (int index = blocks.size() - 1; index >= 0; index--) {
            String block = blocks.get(index);
            Matcher note = NOTE.matcher(block);
            if (note.find()) {
                if (!inList) {
                    current = new LinkedHashSet<>();
                    inList = true;
                }
                current.add(note.group(1));
            } else if (!block.startsWith(MARK)) {
                inList = false;
            }
            following.set(index, current);
        }
        return following;
    }

    /** @return текст блока до {@code end}: с начала его последней строки, не длиннее {@link #QUOTE}, без «»» и «-->» */
    static String quote(String block, int end) {
        String line = block.substring(block.lastIndexOf('\n', end - 1) + 1, end);
        String tail = line.length() > QUOTE ? line.substring(line.length() - QUOTE) : line;
        return tail.replace("»", "\"").replace("-->", "–>");
    }
}
