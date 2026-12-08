package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Таблица Markdown из таблицы с сеткой (§158): ячейки по линиям; без сетки и с пустыми ячейками — пусто. */
class TableTextTest {

    private static final Area REGION = new Area(45, 85, 550, 165);
    /** Рамка таблицы (по краю области — не граница), вертикаль между столбцами и две горизонтали между строками. */
    private static final List<Area> GRID = List.of(new Area(45, 85, 46, 165), new Area(549, 85, 550, 165),
            new Area(195, 85, 196, 165), new Area(45, 105, 550, 106), new Area(45, 125, 550, 126));

    private static List<TextLine> lines(boolean full) {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(Lines.join(Lines.body("Method", 50, 100), Lines.body("Description", 200, 100)).glyphs());
        glyphs.addAll(Lines.join(Lines.line("add()", 50, 120, Lines.MONO), Lines.body("Adds element", 200, 120))
                .glyphs());
        if (full) {
            glyphs.addAll(Lines.join(Lines.body("remove()", 50, 140), Lines.body("Re‐", 200, 140)).glyphs());
            glyphs.addAll(Lines.body("moves last", 200, 158).glyphs());
        } else {
            glyphs.addAll(Lines.body("remove()", 50, 140).glyphs());
        }
        List<Area> spaces = new ArrayList<>();
        Lines.body("Adds element", 200, 120).spaces().forEach(spaces::add);
        Lines.body("moves last", 200, 158).spaces().forEach(spaces::add);
        List<TextLine> raw = TextLine.of(glyphs);
        return raw.stream().map(line -> new TextLine(line.glyphs(), spaces, line.bottom())).toList();
    }

    @Test
    void ruledTableBecomesMarkdownWithCodeAndCellOnTwoLines() {
        assertThat(TableText.markdown(lines(true), GRID, REGION)).contains("""
                | Method | Description |
                | --- | --- |
                | `add()` | Adds element |
                | remove() | Removes last |""");
    }

    @Test
    void tableWithoutGridOrWithEmptyCellsStaysCheckMark() {
        // Mughal: фон таблицы и полоса шапки — сетки нет; пустая ячейка в каждой третьей строке — сомнение.
        assertThat(TableText.markdown(lines(true), List.of(REGION, new Area(45, 85, 550, 105)), REGION)).isEmpty();
        assertThat(TableText.markdown(lines(false), GRID, REGION)).isEmpty();
    }
}
