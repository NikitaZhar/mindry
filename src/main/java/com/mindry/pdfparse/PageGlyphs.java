package com.mindry.pdfparse;

import java.util.List;

/**
 * Буквы одной страницы, как их прочитал {@link GlyphReader}.
 *
 * @param upright буквы, прямые на видимой странице, — из них собирается текст
 * @param turned  повёрнутые буквы
 */
public record PageGlyphs(List<Glyph> upright, List<TurnedGlyph> turned) {
}
