package com.mindry.library;

/**
 * Подтема, которую добавляет пользователь ({@link SectionService#addSubtopic}).
 *
 * @param title  название
 * @param origin адрес страницы вводного текста («Открыть оригинал») или {@code null}
 * @param html   очищенный HTML вводного текста или {@code null}; черновые рисунки источника, на которые он ссылается
 *               ({@code /assets/N}), отдаются подтеме, остальные удаляются
 */
public record Subtopic(String title, String origin, String html) {
}
