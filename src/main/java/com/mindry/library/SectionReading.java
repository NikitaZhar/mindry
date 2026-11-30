package com.mindry.library;

import java.util.List;

/**
 * Всё для страницы раздела. Страница зависит только от роли раздела ({@link SectionRole}) — одинаково для книг и
 * материалов с сайта: у подтемы — список глав, у главы — свой текст и оглавление (её разделы), у раздела — свой текст
 * и все подразделы подряд. Внизу у всех — предыдущая и следующая страница.
 *
 * @param section  раздел
 * @param role     его роль
 * @param html     очищенный HTML своего текста или {@code null} (своего текста нет — например, у модуля)
 * @param trail    разделы над ним — от верхнего уровня к родителю
 * @param contents у подтемы — её главы, у главы — её разделы (ссылки на их страницы); иначе пусто
 * @param parts    у раздела — тексты всех его подразделов по порядку; иначе пусто
 * @param pager    соседние страницы в сквозном порядке листания ({@link Outline#pages})
 */
public record SectionReading(Section section, SectionRole role, String html, List<Section> trail,
                             List<Section> contents, List<Part> parts, Pager pager) {

    /** @return у раздела есть «Изменить» — правится вся глава одним текстом */
    public boolean editable() {
        return role == SectionRole.CHAPTER;
    }

    /**
     * Хлебные крошки страницы, открытой из учебного плана: разделы над страницей, начиная с раздела из плана.
     *
     * @param planSectionId раздел, на который ссылается план
     * @return разделы от раздела из плана (включительно) до родителя страницы; пусто, если страница — сам раздел из
     *         плана или он не выше неё
     */
    public List<Section> trailFrom(long planSectionId) {
        for (int index = 0; index < trail.size(); index++) {
            if (trail.get(index).id() == planSectionId) {
                return trail.subList(index, trail.size());
            }
        }
        return List.of();
    }

    /** @return у раздела есть «Удалить» — у главы и подтемы */
    public boolean deletable() {
        return role == SectionRole.CHAPTER || role == SectionRole.SUBTOPIC;
    }

    /**
     * Подраздел на странице раздела.
     *
     * @param section подраздел
     * @param level   уровень заголовка на странице: 2 — подраздел, 3 — подраздел подраздела и глубже
     * @param html    очищенный HTML его текста; может быть пустым
     */
    public record Part(Section section, int level, String html) {
    }

    /**
     * @param previous предыдущая страница или {@code null}
     * @param next     следующая страница или {@code null}
     */
    public record Pager(Section previous, Section next) {
    }
}
