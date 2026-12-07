package com.mindry.pdf;

import com.mindry.pdfparse.Area;

import java.util.List;

/**
 * Разметка страницы вне текста: рамки, пояснения к коду и сомнения разбора.
 *
 * @param frames рамки из двойных линеек (Boyarsky 830: «Where Did the JRE Go?», заметки): строка внутри — не заголовок,
 *               если её нет в закладках; врезкой текст не оформляется (Р8)
 * @param notes  пояснения сбоку от кода листингов ({@link CodeNotes}), сверху вниз
 * @param doubts места, где текст, вероятно, ушёл в картинку ({@link Doubt}) — пометки «проверить» ({@link PdfDoubts})
 */
public record PageMarks(List<Area> frames, List<CodeNote> notes, List<Doubt> doubts) {

    /** Без рамок, пояснений и сомнений. */
    static final PageMarks NONE = new PageMarks(List.of(), List.of(), List.of());
}
