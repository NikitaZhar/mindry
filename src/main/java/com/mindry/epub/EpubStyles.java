package com.mindry.epub;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.nodes.Element;

/**
 * Роли классов CSS книги (§190): в части epub разметка — только классом. Boyarsky 830 (Wiley, классы Calibre) — код
 * абзацем {@code <p class="class_sv">} или блоком {@code <div class="class_srf8">}, код в строке {@code <span
 * class="class_sztv">}, у всех роль задаёт только таблица стилей ({@code font-family: monospace}). Читается простое
 * правило «элемент.класс { … }» (как {@code scripts/epub-compare.py}); сложные селекторы ({@code #id .класс}, {@code p
 * + p}) не читаются — у книг с настоящей разметкой ({@code <pre>}, {@code <code>}, Mughal) они не нужны.
 */
public final class EpubStyles {

    /** Роль класса: моноширинный шрифт — код, жирный, курсив, рамка — врезка. */
    public enum Role { MONO, BOLD, ITALIC, FRAME }

    private static final Pattern RULE = Pattern.compile("([^{}]+)\\{([^}]*)}");
    private static final Pattern SIMPLE_SELECTOR = Pattern.compile("\\s*[a-zA-Z0-9]*\\.([\\w-]+)\\s*");
    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Map<Role, Pattern> DECLARATIONS = Map.of(
            Role.MONO, Pattern.compile("font-family:[^;]*(monospace|courier|consolas|menlo)", Pattern.CASE_INSENSITIVE),
            Role.BOLD, Pattern.compile("font-weight:\\s*(bold|[6-9]00)", Pattern.CASE_INSENSITIVE),
            Role.ITALIC, Pattern.compile("font-style:\\s*italic", Pattern.CASE_INSENSITIVE),
            Role.FRAME, Pattern.compile("border(-(top|bottom|left|right))?:[^;]*(solid|dashed|double)",
                    Pattern.CASE_INSENSITIVE));

    private final Map<String, Set<Role>> roles = new HashMap<>();

    /** @param sheets тексты таблиц стилей книги ({@code .css}) */
    public EpubStyles(Collection<String> sheets) {
        for (String sheet : sheets) {
            Matcher rule = RULE.matcher(COMMENT.matcher(sheet).replaceAll(""));
            while (rule.find()) {
                Set<Role> found = EnumSet.noneOf(Role.class);
                DECLARATIONS.forEach((role, declaration) -> {
                    if (declaration.matcher(rule.group(2)).find()) {
                        found.add(role);
                    }
                });
                if (found.isEmpty()) {
                    continue;
                }
                for (String selector : rule.group(1).split(",")) {
                    Matcher simple = SIMPLE_SELECTOR.matcher(selector);
                    if (simple.matches()) {
                        roles.computeIfAbsent(simple.group(1), name -> EnumSet.noneOf(Role.class)).addAll(found);
                    }
                }
            }
        }
    }

    /** @return у элемента есть роль по одному из его классов */
    public boolean has(Element element, Role role) {
        return element.classNames().stream().anyMatch(name -> roles.getOrDefault(name, Set.of()).contains(role));
    }
}
