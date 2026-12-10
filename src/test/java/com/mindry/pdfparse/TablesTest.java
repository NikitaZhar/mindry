package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Таблицы страницы (§156): нарисованная область с текстом в столбцах; врезка, фон кода и фон страницы — нет. */
class TablesTest {

    private static final float WIDTH = 595;
    private static final float HEIGHT = 842;
    private static final BookProfile.Column COLUMN = new BookProfile.Column(42.5f, 552, 42.5f);
    private static final BookProfile PROFILE = new BookProfile(ParagraphAssemblerTest.TEXT, ParagraphAssemblerTest.CODE,
            new BookProfile.Columns(COLUMN, COLUMN), Set.of(), new BookProfile.HeadingStyles(Map.of(), 2));

    /** @return буквы строк таблицы в два столбца: первый от 50, второй от 200 */
    private static List<Glyph> table() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(Lines.join(Lines.body("Method", 50, 100), Lines.body("Description", 200, 100)).glyphs());
        glyphs.addAll(Lines.join(Lines.body("add()", 50, 120), Lines.body("Adds element", 200, 120)).glyphs());
        glyphs.addAll(Lines.body("to the end", 200, 140).glyphs());
        return glyphs;
    }

    @Test
    void drawnCellsWithSecondColumnAreTableButPageBackgroundIsNot() {
        // Boyarsky 830: ячейки — касающиеся прямоугольники; белый фон колонки выше страницы — не часть таблицы.
        List<Area> shapes = List.of(new Area(0, -100, 520, 5000), new Area(45, 85, 195, 145), new Area(195, 85, 550, 145));

        List<Artifact> found = Tables.find(table(), shapes, WIDTH, HEIGHT);

        assertThat(found).containsExactly(new Artifact(Artifact.TABLE, new Area(45, 85, 550, 145),
                "Method Description add() Adds element to the end"));
    }

    /**
     * Boyarsky, таблица 1.1 (§176): столбцы — кодом, второго столбца обычным шрифтом нет, но нарисована сетка (тонкие
     * линии рамки, внутренняя вертикаль и горизонталь) — таблица, пометкой (без сборки в Markdown).
     */
    @Test
    void gridWithCodeColumnsIsTableMarkOnly() {
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(Lines.join(Lines.line("cd C:\\temp", 50, 100, Lines.MONO), Lines.line("cd /tmp", 200, 100, Lines.MONO)).glyphs());
        glyphs.addAll(Lines.join(Lines.line("javac A", 50, 130, Lines.MONO), Lines.line("javac B", 200, 130, Lines.MONO)).glyphs());
        List<Area> shapes = List.of(new Area(45, 85, 550, 86), new Area(45, 144, 550, 145), new Area(45, 85, 46, 145),
                new Area(549, 85, 550, 145), new Area(190, 85, 191, 145), new Area(45, 114.5f, 550, 115.5f));

        List<Artifact> found = Tables.find(glyphs, shapes, WIDTH, HEIGHT);

        assertThat(found).singleElement().satisfies(table -> {
            assertThat(table.area()).isEqualTo(new Area(45, 85, 550, 145));
            assertThat(table.markdown()).isEmpty();
        });
    }

    @Test
    void framedProseListingAndNarrowCodeBackgroundAreNotTables() {
        // Врезка в рамке: отступ первой строки меньше трёх размеров шрифта; код с комментарием справа — моноширинный;
        // фон кода в строке на двух строках подряд — уже доли ширины страницы.
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.addAll(Lines.body("Real World Scenario text", 74, 100).glyphs());
        glyphs.addAll(Lines.body("goes on here.", 50, 120).glyphs());
        glyphs.addAll(Lines.join(Lines.line("int x;", 50, 140, Lines.MONO), Lines.line("// note", 300, 140, Lines.MONO))
                .glyphs());
        glyphs.addAll(Lines.join(Lines.line("int y;", 50, 160, Lines.MONO), Lines.line("// note", 300, 160, Lines.MONO))
                .glyphs());
        glyphs.addAll(Lines.join(Lines.body("a", 50, 300), Lines.body("b", 120, 300)).glyphs());
        glyphs.addAll(Lines.join(Lines.body("c", 50, 320), Lines.body("d", 120, 320)).glyphs());
        List<Area> shapes = List.of(new Area(40, 80, 555, 170), new Area(45, 285, 100, 305), new Area(45, 305, 140, 325));

        assertThat(Tables.find(glyphs, shapes, WIDTH, HEIGHT)).isEmpty();
    }

    @Test
    void assemblerPutsCheckMarkInPlaceOfTable() {
        PageText page = new PageText(7, HEIGHT, List.of(Lines.body("Above the table.", 42.5f, 100),
                Lines.body("Below the table.", 42.5f, 300)), List.of(),
                List.of(new Artifact(Artifact.TABLE, new Area(45, 150, 550, 250), "Method Description")));

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of())).isEqualTo(
                "Above the table.\n\n<!-- проверить: стр. 7 — таблица: «Method Description» -->\n\nBelow the table.\n");
    }

    /** §175: у артефакта с картинкой — пометка и под ней ссылка на его картинку во фрагменте. */
    @Test
    void assemblerPutsPictureUnderCheckMark() {
        PageText page = new PageText(7, HEIGHT, List.of(Lines.body("Above the table.", 42.5f, 100),
                Lines.body("Below the table.", 42.5f, 300)), List.of(),
                List.of(new Artifact(Artifact.TABLE, new Area(45, 150, 550, 250), "Method Description", "", new Artifact.Picture(3, 0))));

        assertThat(ParagraphAssembler.markdown(List.of(page), PROFILE, List.of())).isEqualTo(
                "Above the table.\n\n<!-- проверить: стр. 7 — таблица: «Method Description» -->\n\n![](figure:3)\n\n"
                        + "Below the table.\n");
    }
}
