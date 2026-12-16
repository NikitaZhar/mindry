package com.mindry.study;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.mindry.library.OutlineNode;

/**
 * Отмеченные разделы источника — текстом плана («Добавить в план», технический проект §3б, п. 3; стенограмма §225).
 * Вложенность — как в источнике, но только среди отмеченных: раздел, над которым ничего не отмечено, — верхнего уровня.
 * Ссылка — у раздела, под которым ничего не отмечено: у остальных ссылки у вложенных. Без базы — проверяется тестом.
 *
 * @param outline разделы источника, которые можно добавить ({@link PlanOutline})
 * @param chosen  номера отмеченных разделов; номера не из этого оглавления не учитываются
 */
record PlanAddition(List<OutlineNode> outline, Set<Long> chosen) {

    /** Глубже заголовков Markdown нет. */
    private static final int MAX_LEVEL = 6;

    /** @return сколько отмеченных разделов есть в оглавлении */
    int count() {
        return count(outline);
    }

    private int count(List<OutlineNode> nodes) {
        return nodes.stream().mapToInt(node -> (isChosen(node) ? 1 : 0) + count(node.children())).sum();
    }

    /**
     * @param level уровень заголовков верхних отмеченных разделов
     * @return новые пункты: заголовок — название раздела, под ним ссылка на раздел
     */
    String items(int level) {
        List<String> blocks = new ArrayList<>();
        appendItems(outline, level, blocks);
        return String.join("\n\n", blocks);
    }

    private void appendItems(List<OutlineNode> nodes, int level, List<String> blocks) {
        for (OutlineNode node : nodes) {
            if (!isChosen(node)) {
                appendItems(node.children(), level, blocks);
                continue;
            }
            String heading = "#".repeat(Math.min(level, MAX_LEVEL)) + " " + node.section().heading().title();
            blocks.add(count(node.children()) == 0 ? heading + "\n" + link(node) : heading);
            appendItems(node.children(), level + 1, blocks);
        }
    }

    /** @return строки-ссылки на отмеченные разделы, под которыми ничего не отмечено, — по порядку источника */
    String materials() {
        List<String> links = new ArrayList<>();
        appendLinks(outline, links);
        return String.join("\n", links);
    }

    private void appendLinks(List<OutlineNode> nodes, List<String> links) {
        for (OutlineNode node : nodes) {
            if (isChosen(node) && count(node.children()) == 0) {
                links.add(link(node));
            }
            appendLinks(node.children(), links);
        }
    }

    private boolean isChosen(OutlineNode node) {
        return chosen.contains(node.section().id());
    }

    private static String link(OutlineNode node) {
        return PlanText.libraryLine(node.section().heading().title(), node.section().id());
    }
}
