package com.mindry.pdfparse;

/**
 * Буква на странице.
 *
 * @param text буква (иногда несколько — лигатура)
 * @param area место буквы; {@code bottom} — линия строки
 * @param size размер шрифта в пунктах
 * @param font имя шрифта без приставки подмножества ({@code LiberationMono}, {@code SourceCodePro-Regular})
 */
public record Glyph(String text, Area area, float size, String font) {
}
