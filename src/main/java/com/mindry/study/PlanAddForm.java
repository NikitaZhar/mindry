package com.mindry.study;

import java.util.List;

/**
 * Форма окна «Добавить в план» (§225).
 *
 * @param source   источник
 * @param sections отмеченные разделы ({@code app.js} шлёт номера одним полем через запятую: их бывает много, а число
 *                 полей формы ограничивает сервер)
 * @param place    место в плане: «номер заголовка:его название» ({@link PlanText.Place}); пусто — в конец плана
 * @param material {@code true} — материалом к пункту (только ссылки), {@code false} — новыми пунктами
 * @param section  раздел, со страницы которого открыто окно; {@code null} — страница плана
 */
public record PlanAddForm(long source, List<Long> sections, String place, boolean material, Long section) {

    public PlanAddForm {
        sections = sections == null ? List.of() : List.copyOf(sections);
        place = place == null ? "" : place;
    }
}
