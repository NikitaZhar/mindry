package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.List;

/** Строки для тестов: слово — одна «буква» с шириной слова, между словами — символ пробела шириной {@link #SPACE}. */
final class Lines {

    static final float SIZE = 12;
    static final String SERIF = "PT-Serif";
    static final String MONO = "Menlo";
    static final String ITALIC = "PT-Serif-Italic";
    static final String BOLD = "PT-Serif-Bold";
    /** Основной стиль книги в тестах ({@link TextLine#style}). */
    static final String BODY_STYLE = SERIF + "|" + SIZE;
    private static final float LETTER = 6;
    static final float SPACE = 3;

    private Lines() {
    }

    /** @return строка слов шрифтом {@code font} от {@code left} на линии {@code bottom} */
    static TextLine line(String text, float left, float bottom, String font) {
        return line(text, left, bottom, font, SIZE);
    }

    /** @return строка слов шрифтом {@code font} размера {@code size} */
    static TextLine line(String text, float left, float bottom, String font, float size) {
        List<Glyph> glyphs = new ArrayList<>();
        List<Area> spaces = new ArrayList<>();
        float x = left;
        for (String word : text.split(" ")) {
            if (!glyphs.isEmpty()) {
                spaces.add(new Area(x, bottom - size, x + SPACE, bottom));
                x += SPACE;
            }
            float width = LETTER * word.length();
            glyphs.add(new Glyph(word, new Area(x, bottom - size, x + width, bottom), size, font));
            x += width;
        }
        return new TextLine(glyphs, spaces, bottom);
    }

    /** @return одна строка из кусков на одной линии (текст и код в строке) */
    static TextLine join(TextLine... parts) {
        List<Glyph> glyphs = new ArrayList<>();
        List<Area> spaces = new ArrayList<>();
        for (TextLine part : parts) {
            glyphs.addAll(part.glyphs());
            spaces.addAll(part.spaces());
        }
        return new TextLine(glyphs, spaces, parts[0].bottom());
    }

    /** @return строка основного шрифта */
    static TextLine body(String text, float left, float bottom) {
        return line(text, left, bottom, SERIF);
    }
}
