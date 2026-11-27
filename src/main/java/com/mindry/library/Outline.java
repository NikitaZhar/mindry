package com.mindry.library;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Дерево оглавления из плоского списка разделов одного источника. Без базы — проверяется тестом.
 */
final class Outline {

    private static final Comparator<Section> SITE_ORDER = Comparator
            .comparing((Section section) -> !section.prerequisite())
            .thenComparingInt(section -> section.position().ord());

    private Outline() {
    }

    /**
     * @param sections все разделы источника в любом порядке
     * @return разделы верхнего уровня с вложенными; на каждом уровне сначала пререквизиты, затем по {@code ord}
     */
    static List<OutlineNode> build(List<Section> sections) {
        Map<Long, List<Section>> byParent = new HashMap<>();
        for (Section section : sections) {
            byParent.computeIfAbsent(section.position().parentId(), parent -> new ArrayList<>()).add(section);
        }
        return children(null, byParent);
    }

    /**
     * @param sections все разделы источника
     * @param section  раздел, для которого нужен путь
     * @return разделы над ним — от верхнего уровня к родителю; пусто для раздела верхнего уровня
     */
    static List<Section> trail(List<Section> sections, Section section) {
        Map<Long, Section> byId = new HashMap<>();
        sections.forEach(each -> byId.put(each.id(), each));
        List<Section> trail = new ArrayList<>();
        Section parent = byId.get(section.position().parentId());
        while (parent != null) {
            trail.addFirst(parent);
            parent = byId.get(parent.position().parentId());
        }
        return trail;
    }

    private static List<OutlineNode> children(Long parentId, Map<Long, List<Section>> byParent) {
        return byParent.getOrDefault(parentId, List.of()).stream()
                .sorted(SITE_ORDER)
                .map(section -> new OutlineNode(section, children(section.id(), byParent)))
                .toList();
    }

    /**
     * @param sections все разделы источника
     * @param id       раздел
     * @return вложенные разделы этого раздела деревом; пусто, если их нет
     */
    static List<OutlineNode> childrenOf(List<Section> sections, long id) {
        return build(sections).stream()
                .map(node -> findNode(node, id))
                .filter(Objects::nonNull)
                .findFirst()
                .map(OutlineNode::children)
                .orElse(List.of());
    }

    private static OutlineNode findNode(OutlineNode node, long id) {
        if (node.section().id() == id) {
            return node;
        }
        return node.children().stream().map(child -> findNode(child, id)).filter(Objects::nonNull)
                .findFirst().orElse(null);
    }

    /**
     * @param roots дерево из {@link #build}
     * @return роль каждого раздела по номеру ({@link SectionRole#of})
     */
    static Map<Long, SectionRole> roles(List<OutlineNode> roots) {
        Map<Long, SectionRole> roles = new HashMap<>();
        assignRoles(roots, null, roles);
        return roles;
    }

    private static void assignRoles(List<OutlineNode> nodes, SectionRole parent, Map<Long, SectionRole> roles) {
        for (OutlineNode node : nodes) {
            SectionRole role = SectionRole.of(node.section().heading().kind(), parent);
            roles.put(node.section().id(), role);
            assignRoles(node.children(), role, roles);
        }
    }

    /**
     * Порядок листания — сквозной по всему источнику: обход дерева сверху вниз (подтема, её главы, у каждой главы —
     * её разделы); подразделов в нём нет, у них нет своей страницы.
     *
     * @param roots дерево из {@link #build}
     * @param roles роли из {@link #roles}
     * @return разделы со своей страницей по порядку
     */
    static List<Section> pages(List<OutlineNode> roots, Map<Long, SectionRole> roles) {
        List<Section> pages = new ArrayList<>();
        appendPages(roots, roles, pages);
        return pages;
    }

    private static void appendPages(List<OutlineNode> nodes, Map<Long, SectionRole> roles, List<Section> pages) {
        for (OutlineNode node : nodes) {
            if (roles.get(node.section().id()).hasPage()) {
                pages.add(node.section());
                appendPages(node.children(), roles, pages);
            }
        }
    }

    /** @return соседи раздела в порядке {@link #pages}; {@code null} — соседа нет */
    static SectionReading.Pager neighbours(List<Section> pages, long id) {
        for (int index = 0; index < pages.size(); index++) {
            if (pages.get(index).id() == id) {
                return new SectionReading.Pager(index > 0 ? pages.get(index - 1) : null,
                        index + 1 < pages.size() ? pages.get(index + 1) : null);
            }
        }
        return new SectionReading.Pager(null, null);
    }
}
