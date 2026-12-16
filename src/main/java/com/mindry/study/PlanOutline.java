package com.mindry.study;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mindry.library.OutlineNode;
import com.mindry.library.SectionKind;

/**
 * Оглавление источника до уровня, который бывает пунктом плана (решение владельца 16.12, §228): части, главы и их
 * разделы. Подразделы — заголовки внутри текста раздела — не показываются и в план не добавляются: они — его содержимое.
 * Раздел со своей страницей есть на любой глубине. Без базы — проверяется тестом.
 */
final class PlanOutline {

    /** Уровни под частью или источником: глава и раздел. */
    private static final int LEVELS = 2;

    private PlanOutline() {
    }

    /** @return то же дерево без подразделов */
    static List<OutlineNode> of(List<OutlineNode> outline) {
        return visible(outline, 0);
    }

    /** @param above сколько уровней — от главы — над узлами; часть (подтема, learning path) уровнем не считается */
    private static List<OutlineNode> visible(List<OutlineNode> nodes, int above) {
        List<OutlineNode> visible = new ArrayList<>();
        for (OutlineNode node : nodes) {
            if (above < LEVELS || node.section().page()) {
                visible.add(new OutlineNode(node.section(), visible(node.children(), isPart(node) ? 0 : above + 1)));
            }
        }
        return visible;
    }

    private static boolean isPart(OutlineNode node) {
        SectionKind kind = node.section().heading().kind();
        return kind == SectionKind.PART || kind == SectionKind.LEARNING_PATH;
    }

    /** @return узел раздела {@code id} в дереве; пусто, если его там нет */
    static Optional<OutlineNode> find(List<OutlineNode> nodes, long id) {
        for (OutlineNode node : nodes) {
            Optional<OutlineNode> found = node.section().id() == id ? Optional.of(node) : find(node.children(), id);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }
}
