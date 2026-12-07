package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Поднятые цифры сносок (§150): надстрочная цифра бывает поднята выше допуска строки ({@link TextLine#of}) — тогда она
 * отдельная строка (Dynowski: номер примечания «16» над его текстом, ссылка над концом слова). Строка из одних цифр не
 * дальше {@link #MAX_RAISE_SHARE} размера текста над следующей строкой присоединяется к ней: ссылка — цифра мельче её
 * текста ({@link #SMALLER_SHARE}) в её пределах по горизонтали; номер примечания — цифра другого стиля левее начала
 * строки, не дальше {@link #MAX_GAP_SHARE} размера. Цифры в ячейках таблиц — того же размера и стиля — не присоединяются.
 */
final class RaisedNumbers {

    private static final Pattern NUMBER = Pattern.compile("\\d{1,3}");
    private static final float MAX_RAISE_SHARE = 2;
    private static final float SMALLER_SHARE = 0.85f;
    private static final float MAX_GAP_SHARE = 2;

    private RaisedNumbers() {
    }

    /**
     * @param lines строки страницы сверху вниз
     * @return строки; поднятая цифра — внутри строки под ней
     */
    static List<TextLine> join(List<TextLine> lines) {
        List<TextLine> joined = new ArrayList<>(lines);
        for (int index = joined.size() - 2; index >= 0; index--) {
            TextLine number = joined.get(index);
            TextLine line = joined.get(index + 1);
            if (raised(number, line)) {
                joined.set(index + 1, merged(number, line));
                joined.remove(index);
            }
        }
        return joined;
    }

    /** @return строка {@code number} — поднятая цифра строки {@code line} ({@link RaisedNumbers}) */
    private static boolean raised(TextLine number, TextLine line) {
        float size = line.textSize();
        if (number.isCode() || line.isCode() || size == 0 || !NUMBER.matcher(number.text(Float.POSITIVE_INFINITY)).matches()
                || line.bottom() - number.bottom() > MAX_RAISE_SHARE * size || line.bottom() <= number.bottom()) {
            return false;
        }
        boolean reference = number.textSize() < SMALLER_SHARE * size && number.left() > line.left()
                && number.left() <= line.right() + size;
        boolean note = number.right() <= line.left() && line.left() - number.right() <= MAX_GAP_SHARE * size
                && !number.style().equals(line.style());
        return reference || note;
    }

    /** @return строка с цифрой на её месте; у номера примечания — с пробелом после номера */
    private static TextLine merged(TextLine number, TextLine line) {
        List<Glyph> glyphs = new ArrayList<>(line.glyphs());
        glyphs.addAll(number.glyphs());
        glyphs.sort(Comparator.comparingDouble(glyph -> glyph.area().x0()));
        List<Area> spaces = new ArrayList<>(line.spaces());
        if (number.right() <= line.left()) {
            spaces.add(new Area(number.right(), line.top(), line.left(), line.bottom()));
        }
        return new TextLine(glyphs, spaces, line.bottom());
    }
}
