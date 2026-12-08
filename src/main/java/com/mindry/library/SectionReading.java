package com.mindry.library;

import java.util.List;

/**
 * Всё для страницы узла (технический проект §0б) — одинаково для книг и материалов с сайта: свой текст, заголовки
 * внутри текста (подразделы как обычный текст) и список отдельных узлов под ним. Внизу — предыдущая и следующая
 * страница.
 *
 * @param section    узел
 * @param block      блок вопросов, к которому относится узел, и что можно сделать с флажком «Вопросы»
 * @param html       очищенный HTML своего текста или {@code null} (своего текста нет — например, у модуля)
 * @param parts      заголовки внутри его текста — тексты по порядку; пусто, если их нет
 * @param navigation узлы над ним и под ним, соседние страницы
 */
public record SectionReading(Section section, Block block, String html, List<Part> parts, Navigation navigation) {

    /**
     * Переходы со страницы узла.
     *
     * @param trail    узлы над ним — от верхнего уровня к родителю
     * @param contents отдельные узлы под ним — ссылки на их страницы; пусто, если их нет
     * @param pager    соседние страницы в сквозном порядке листания ({@link Outline#pages})
     */
    public record Navigation(List<Section> trail, List<Section> contents, Pager pager) {
    }

    /**
     * @return узел выше, если у него своя страница, — в него узел можно вернуть («Вернуть в …», §160); иначе
     *         {@code null}
     */
    public Section parentPage() {
        List<Section> trail = navigation.trail();
        return section.page() && !trail.isEmpty() && trail.getLast().page() ? trail.getLast() : null;
    }

    /**
     * Хлебные крошки страницы, открытой из учебного плана: разделы над страницей, начиная с раздела из плана.
     *
     * @param planSectionId раздел, на который ссылается план
     * @return разделы от раздела из плана (включительно) до родителя страницы; пусто, если страница — сам раздел из
     *         плана или он не выше неё
     */
    public List<Section> trailFrom(long planSectionId) {
        List<Section> trail = navigation.trail();
        for (int index = 0; index < trail.size(); index++) {
            if (trail.get(index).id() == planSectionId) {
                return trail.subList(index, trail.size());
            }
        }
        return List.of();
    }

    /**
     * Заголовок внутри текста узла.
     *
     * @param section узел-заголовок
     * @param level   уровень заголовка на странице: 2 — под узлом, 3 — глубже
     * @param html    очищенный HTML его текста; может быть пустым
     */
    public record Part(Section section, int level, String html) {
    }

    /**
     * Блок вопросов страницы (технический проект §0б, п. 11–15).
     *
     * @param owner        узел с флажком «Вопросы», чей блок покрывает страницу: сама страница или узел над ней;
     *                     {@code null} — страница вне блоков
     * @param below        узлы с флажком под страницей — при флажке на ней их блоки соберутся в один
     * @param splitTargets у страницы с флажком — отдельные узлы прямо под ней с текстом: куда переходит блок при
     *                     «Разделить по разделам»; иначе пусто
     * @param questionText вне блоков — у страницы или под ней есть текст для вопросов (флажок можно поставить)
     */
    public record Block(Section owner, List<Section> below, List<Section> splitTargets, boolean questionText) {
    }

    /** @return у страницы свой флажок «Вопросы»: здесь подготовка и прохождение вопросов */
    public boolean ownBlock() {
        return block.owner() != null && block.owner().id() == section.id();
    }

    /** @return флажок можно поставить: страница вне блоков, и у неё или под ней есть текст */
    public boolean canAddBlock() {
        return block.owner() == null && block.questionText();
    }

    /**
     * @param previous предыдущая страница или {@code null}
     * @param next     следующая страница или {@code null}
     */
    public record Pager(Section previous, Section next) {
    }
}
