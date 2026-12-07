package com.mindry.pdf;

import com.mindry.pdfparse.Area;

/**
 * Пояснение сбоку от кода листинга ({@link CodeNotes}): выводится под блоком кода, а не в нём.
 *
 * @param text   текст пояснения одной строкой
 * @param area   место на странице
 * @param target середина строки кода, к которой относится пояснение (по выноске или по линии строки);
 *               {@link Float#NaN} — строка не ясна, пояснение без строки
 */
public record CodeNote(String text, Area area, float target) {
}
