package com.mindry.quiz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Программная проверка файла вопросов по правилам владельца (правила вопросов, §3): то, что проверяется кодом.
 * Правдоподобность неверных вариантов и уникальность идеи кодом не проверяются — это делает автор вопросов.
 * Без базы — проверяется тестом.
 */
public final class QuizAudit {

    /** §3.1: разница между самым длинным и самым коротким вариантом, слов. */
    static final int MAX_LENGTH_SPREAD = 4;
    /** §3.1: варианты не длиннее стольких слов — категориальные (названия), длина подсказкой не считается. */
    static final int CATEGORICAL_WORDS = 4;
    /** §3.2: столько вхождений с одной стороны при нуле с другой — подсказка. */
    static final int TELL_THRESHOLD = 3;
    static final List<String> TELL_WORDS = List.of("automatically", "always", "only", "never", "requires", "must", "cannot");
    private static final Map<Integer, String> COUNT_WORDS = Map.of(2, "Two", 3, "Three", 4, "Four", 5, "Five");
    private static final Pattern ONLY = word("only");
    /** §3.3: префикс-ответ «Yes,» / «No.» — слово и сразу знак препинания; «No upfront costs» — не префикс. */
    private static final Pattern YES_NO = Pattern.compile("^(yes|no)\\s*[,.;:!\u2014\u2013-]", Pattern.CASE_INSENSITIVE);

    private QuizAudit() {
    }

    /** @return нарушения по порядку; пусто — файл годен */
    public static List<String> check(QuizFile file) {
        List<String> problems = new ArrayList<>();
        if (file.questions() == null || file.questions().isEmpty()) {
            problems.add("В файле нет вопросов.");
            return problems;
        }
        Set<String> texts = new HashSet<>();
        int[] correctTells = new int[TELL_WORDS.size()];
        int[] wrongTells = new int[TELL_WORDS.size()];
        for (int index = 0; index < file.questions().size(); index++) {
            QuizFile.Item item = file.questions().get(index);
            List<String> own = new ArrayList<>();
            if (checkItem(item, own)) {
                countTells(item, correctTells, wrongTells);
            }
            if (!blank(item.question()) && !texts.add(item.question().strip().toLowerCase(Locale.ROOT))) {
                own.add("повторяет другой вопрос");
            }
            String label = "Вопрос " + (index + 1) + (blank(item.question()) ? "" : " «" + item.question().strip() + "»");
            own.forEach(problem -> problems.add(label + ": " + problem + "."));
        }
        for (int word = 0; word < TELL_WORDS.size(); word++) {
            int correct = correctTells[word];
            int wrong = wrongTells[word];
            if (correct >= TELL_THRESHOLD && wrong == 0 || wrong >= TELL_THRESHOLD && correct == 0) {
                problems.add("Слово «" + TELL_WORDS.get(word) + "» встречается только в " + (correct > 0 ? "верных" : "неверных")
                        + " вариантах (" + Math.max(correct, wrong) + " раз) — подсказка (§3.2).");
            }
        }
        return problems;
    }

    /** @return нарушения одного вопроса — правка на странице «Вопросы» (§215); пусто — вопрос годен */
    public static List<String> check(QuizFile.Item item) {
        List<String> problems = new ArrayList<>();
        checkItem(item, problems);
        return problems;
    }

    /** @return варианты и номера верных годны — по ним можно считать подсказки по всему файлу */
    private static boolean checkItem(QuizFile.Item item, List<String> problems) {
        if (blank(item.section())) {
            problems.add("не указан раздел");
        }
        if (blank(item.question())) {
            problems.add("нет текста вопроса");
        }
        if (blank(item.explanation())) {
            problems.add("нет пояснения");
        }
        List<String> options = item.options() == null ? List.of() : item.options();
        if (options.size() < 2 || options.stream().anyMatch(QuizAudit::blank)) {
            problems.add("нужно не меньше двух непустых вариантов");
            return false;
        }
        if (new HashSet<>(options.stream().map(option -> option.strip().toLowerCase(Locale.ROOT)).toList()).size() < options.size()) {
            problems.add("варианты повторяются");
        }
        List<Integer> answer = item.answer() == null ? List.of() : item.answer();
        if (answer.isEmpty() || answer.stream().anyMatch(number -> number == null || number < 0 || number >= options.size())
                || new HashSet<>(answer).size() < answer.size() || answer.size() >= options.size()) {
            problems.add("номера верных вариантов неверны");
            return false;
        }
        if (!blank(item.question())) {
            checkCount(item.question().strip(), answer.size(), problems);
        }
        checkLengths(options, answer, problems);
        checkOnly(options, answer, problems);
        if (options.stream().anyMatch(option -> YES_NO.matcher(option.strip()).find())) {
            problems.add("вариант начинается с Yes/No (§3.3)");
        }
        return true;
    }

    /** §3.1a: у вопроса с несколькими ответами — «(Choose Two)» в самом конце; у вопроса с одним — без пометки. */
    private static void checkCount(String question, int answers, List<String> problems) {
        if (answers == 1) {
            if (question.contains("(Choose")) {
                problems.add("один верный вариант, а в тексте пометка «(Choose …)»");
            }
            return;
        }
        String mark = " (Choose " + COUNT_WORDS.getOrDefault(answers, String.valueOf(answers)) + ")";
        if (!question.endsWith(mark)) {
            problems.add("верных вариантов " + answers + " — текст должен заканчиваться «" + mark.strip() + "» (§3.1a)");
        }
    }

    /** §3.1: верный не длиннее ни одного неверного; разброс длин не больше 4 слов; кроме коротких названий. */
    private static void checkLengths(List<String> options, List<Integer> answer, List<String> problems) {
        List<Integer> lengths = options.stream().map(QuizAudit::words).toList();
        if (lengths.stream().allMatch(length -> length <= CATEGORICAL_WORDS)) {
            return;
        }
        int longestCorrect = 0;
        int shortestWrong = Integer.MAX_VALUE;
        for (int index = 0; index < options.size(); index++) {
            if (answer.contains(index)) {
                longestCorrect = Math.max(longestCorrect, lengths.get(index));
            } else {
                shortestWrong = Math.min(shortestWrong, lengths.get(index));
            }
        }
        if (longestCorrect > shortestWrong) {
            problems.add("верный вариант длиннее неверного (" + longestCorrect + " слов против " + shortestWrong + ", §3.1)");
        }
        int spread = lengths.stream().max(Integer::compare).orElse(0) - lengths.stream().min(Integer::compare).orElse(0);
        if (spread > MAX_LENGTH_SPREAD) {
            problems.add("разница длины вариантов " + spread + " слов, допустимо " + MAX_LENGTH_SPREAD + " (§3.1)");
        }
    }

    /** §3.2a: «only» только в верных или только в неверных вариантах вопроса. */
    private static void checkOnly(List<String> options, List<Integer> answer, List<String> problems) {
        boolean inCorrect = false;
        boolean inWrong = false;
        for (int index = 0; index < options.size(); index++) {
            if (ONLY.matcher(options.get(index)).find()) {
                if (answer.contains(index)) {
                    inCorrect = true;
                } else {
                    inWrong = true;
                }
            }
        }
        if (inCorrect != inWrong) {
            problems.add("«only» стоит только в " + (inCorrect ? "верном" : "неверных") + " вариант" + (inCorrect ? "е" : "ах") + " (§3.2a)");
        }
    }

    private static void countTells(QuizFile.Item item, int[] correct, int[] wrong) {
        for (int word = 0; word < TELL_WORDS.size(); word++) {
            Pattern pattern = word(TELL_WORDS.get(word));
            for (int index = 0; index < item.options().size(); index++) {
                if (pattern.matcher(item.options().get(index)).find()) {
                    if (item.answer().contains(index)) {
                        correct[word]++;
                    } else {
                        wrong[word]++;
                    }
                }
            }
        }
    }

    static int words(String text) {
        String stripped = text.strip();
        return stripped.isEmpty() ? 0 : stripped.split("\\s+").length;
    }

    private static Pattern word(String word) {
        return Pattern.compile("\\b" + word + "\\b", Pattern.CASE_INSENSITIVE);
    }

    private static boolean blank(String text) {
        return text == null || text.isBlank();
    }
}
