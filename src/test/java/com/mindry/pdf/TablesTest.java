package com.mindry.pdf;

import com.mindry.pdfparse.Area;
import com.mindry.pdfparse.Glyph;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Таблицы по рамкам ячеек. */
class TablesTest {

    @Test
    void touchingCellsMakeOneTableAndLonelyFrameIsNot() {
        List<Area> cells = List.of(
                new Area(77, 100, 200, 120), new Area(200, 100, 400, 120),
                new Area(77, 120, 200, 140), new Area(200, 120, 400, 140),
                new Area(90, 500, 500, 600),
                new Area(0, 0, 612, 792));

        assertThat(Tables.find(cells, 612, 792)).containsExactly(new Area(77, 100, 400, 140));
    }

    @Test
    void ruledTableUnderCaptionSpansFromFirstToLastRuleAndColumnPiecesJoin() {
        // Линейки по колонкам (куски) — одна линейка; сплошная линейка далеко под таблицей (580) — уже не её
        // (Boyarsky 829, таблица 3.1).
        List<Area> segments = List.of(
                new Area(36, 260, 100, 260), new Area(102, 260, 470, 260),
                new Area(36, 275, 100, 275), new Area(102, 275, 470, 275),
                new Area(36, 500, 100, 500), new Area(102, 500, 470, 500),
                new Area(36, 580, 470, 580),
                new Area(36, 700, 90, 700));

        assertThat(Tables.underCaption(250, segments, 504, 720, Float.MAX_VALUE)).isEqualTo(new Area(36, 260, 470, 500));
        assertThat(Tables.underCaption(600, segments, 504, 720, Float.MAX_VALUE)).isNull();
    }

    @Test
    void ruledTableUnderCaptionStopsAtNextTableCaption() {
        // Boyarsky 830, страница 95: таблица 1.3 — линейки 234,4–320,2; подпись «TABLE 1.4» (430); линейки таблицы 1.4
        // 456,8–649,6 той же ширины.
        List<Area> segments = new java.util.ArrayList<>();
        for (float top : new float[] {234.4f, 253.5f, 318.2f, 320.2f, 456.8f, 476, 649.6f}) {
            segments.add(new Area(103.7f, top, 508.3f, top));
        }

        assertThat(Tables.underCaption(219.9f, segments, 612, 792, 430)).isEqualTo(new Area(103.7f, 234.4f, 508.3f, 320.2f));
        assertThat(Tables.underCaption(442.3f, segments, 612, 792, Float.MAX_VALUE))
                .isEqualTo(new Area(103.7f, 456.8f, 508.3f, 649.6f));
    }

    @Test
    void areaWithLittleTextOrCodeIsNotTable() {
        Glyph text = new Glyph("a", new Area(0, 0, 5, 10), 10, "PT-Serif");
        Glyph code = new Glyph("a", new Area(0, 0, 5, 10), 10, "Menlo");

        assertThat(Tables.isTable(java.util.Collections.nCopies(25, text), false)).isTrue();
        assertThat(Tables.isTable(java.util.Collections.nCopies(5, text), false)).isFalse();
        assertThat(Tables.isTable(java.util.Collections.nCopies(25, code), false)).isFalse();
        // Под подписью «Table N» — таблица, даже если в ней один код (Boyarsky 829, таблица 1.7).
        assertThat(Tables.isTable(java.util.Collections.nCopies(25, code), true)).isTrue();
    }

    @Test
    void shadedHeaderTableExtendsDownByRowRulesUntilNextTableCaption() {
        // Pluta, страница 83: продолжение таблицы 2-1 — залитая шапка 81,5–105,3, строки до линейки 196,6;
        // ниже подпись «TABLE 2-2» (264,9) и линейки таблицы 2-2 той же ширины.
        Area header = new Area(131, 81.5f, 504, 105.3f);
        List<Area> segments = new java.util.ArrayList<>();
        for (float top : new float[] {105.3f, 132.9f, 160.5f, 196.6f, 280.3f, 296.1f, 332.2f, 606.1f}) {
            segments.add(new Area(131, top, 202.2f, top));
            segments.add(new Area(202.2f, top, 504, top));
        }

        assertThat(Tables.extendDown(header, segments, 621, 747, 264.9f)).isEqualTo(new Area(131, 81.5f, 504, 196.6f));
        assertThat(Tables.extendDown(header, List.of(), 621, 747, Float.MAX_VALUE)).isEqualTo(header);
        // Таблица в рамках и чужая линейка далеко под ней — не продолжается.
        Area boxed = new Area(50, 100, 500, 300);
        assertThat(Tables.extendDown(boxed, List.of(new Area(50, 450, 500, 450)), 600, 800, Float.MAX_VALUE)).isEqualTo(boxed);
    }

    @Test
    void twoCellHeaderIsTableOnlyWithRowRulesBelow() {
        // Pluta, страница 114: продолжение таблицы 2-4 — шапка из двух залитых ячеек, строки линейками 124,9 и 169,5.
        List<Area> rectangles = List.of(new Area(117, 81.5f, 184, 97.3f), new Area(184, 81.5f, 490, 97.3f),
                new Area(100, 300, 500, 400));
        List<Area> headers = Tables.headers(rectangles, 621, 747);
        List<Area> segments = new java.util.ArrayList<>();
        for (float top : new float[] {81.5f, 97.3f, 124.9f, 169.5f}) {
            segments.add(new Area(117, top, 184, top));
            segments.add(new Area(184, top, 490, top));
        }

        assertThat(headers).containsExactly(new Area(117, 81.5f, 490, 97.3f));
        assertThat(Tables.find(rectangles, 621, 747)).isEmpty();
        assertThat(Tables.extendDown(headers.getFirst(), segments, 621, 747, Float.MAX_VALUE))
                .isEqualTo(new Area(117, 81.5f, 490, 169.5f));
    }

    @Test
    void captionedTableWithoutClosingRuleIsOpenAndClosesOnNextPage() {
        // Boyarsky 830, таблица 1.2: подпись и верхняя линейка внизу стр. 94; строки — вверху стр. 95 до линейки той же
        // ширины, ниже — подпись таблицы 1.3 и её линейки (§130).
        Area top = new Area(103.7f, 706.3f, 508.3f, 706.3f);
        assertThat(Tables.openUnderCaption(690, List.of(top), 612, Float.MAX_VALUE)).isEqualTo(top);
        // Линейка под шапкой — куски по колонкам (105,7–259,5 и 260,8–506,3), склеенные почти во всю ширину: не нижняя.
        List<Area> next = List.of(new Area(105.7f, 72.7f, 259.5f, 72.7f), new Area(260.8f, 72.7f, 506.3f, 72.7f),
                new Area(252, 90, 506, 90), new Area(103.7f, 192.1f, 508.3f, 192.1f),
                new Area(103.7f, 234.4f, 508.3f, 234.4f), new Area(103.7f, 320.2f, 508.3f, 320.2f));
        assertThat(Tables.closing(top, next, 612, 208)).isEqualTo(new Area(103.7f, 192.1f, 508.3f, 192.1f));
        // Таблица 1.3 закрыта на своей странице: под верхней линейкой — линейка той же ширины.
        assertThat(Tables.openUnderCaption(220, next, 612, Float.MAX_VALUE)).isNull();
    }

    @Test
    void tableWithRowRulesOnlyUnderOneColumnIsOpen() {
        // Boyarsky 830, таблица 9.2 (стр. 655): верхняя линейка во всю ширину, линейки строк — только под второй колонкой,
        // нижней нет — продолжение на стр. 656 (§130). На странице без линейки той же ширины таблица не продолжается.
        Area top = new Area(101, 605, 511, 605);
        List<Area> rows = List.of(top, new Area(212, 622, 509, 622), new Area(212, 654, 509, 654), new Area(212, 700, 509, 700));
        assertThat(Tables.openUnderCaption(590, rows, 612, Float.MAX_VALUE)).isEqualTo(top);
        assertThat(Tables.closing(top, List.of(new Area(212, 73, 509, 73)), 612, Float.MAX_VALUE)).isNull();
    }

    @Test
    void codeBackingsOnNeighbouringLinesAreNotTableButTableWithCodeCellIs() {
        // Mughal стр. 359 (§134): подложки слов кода в вариантах ответа — 19,5 pt, просвет 1,5 pt, поля 3 pt; каждая
        // нарисована обрезкой и заливкой — три прямоугольника на одном месте.
        List<Area> backings = new java.util.ArrayList<>();
        List<Glyph> glyphs = new java.util.ArrayList<>();
        for (float top : new float[] {240.7f, 261.7f, 282.7f, 303.7f}) {
            // Последняя — код, перенесённый на следующую строку (Mughal стр. 760): у края переноса поля нет.
            Area backing = new Area(253, top, top == 303.7f ? 270 : 273, top + 19.5f);
            backings.addAll(List.of(backing, backing, backing));
            glyphs.add(new Glyph("1", new Area(256, top + 5.5f, 263, top + 17.8f), 12, "Menlo"));
            glyphs.add(new Glyph("0", new Area(263, top + 5.5f, 270, top + 17.8f), 12, "Menlo"));
            glyphs.add(new Glyph("t", new Area(200, top + 5.5f, 205, top + 17.8f), 12, "PT-Serif"));
            glyphs.add(new Glyph("w", new Area(280, top + 5.5f, 288, top + 17.8f), 12, "PT-Serif"));
        }
        List<Area> groups = Tables.find(backings, 595, 842);

        assertThat(groups).containsExactly(new Area(253, 240.7f, 273, 303.7f + 19.5f));
        assertThat(Tables.codeBacked(groups.getFirst(), backings, glyphs)).isTrue();
        // Ячейка таблицы рядом (Mughal стр. 333: строка таблицы с подложками кода) — группа остаётся таблицей.
        List<Area> withCell = new java.util.ArrayList<>(backings);
        withCell.add(new Area(274, 240.7f, 500, 303.7f + 19.5f));
        assertThat(Tables.codeBacked(Tables.find(withCell, 595, 842).getFirst(), withCell, glyphs)).isFalse();
        // Полоса под строкой листинга: строка за её край не выходит — не подложка.
        List<Glyph> listing = glyphs.stream().filter(glyph -> glyph.font().equals("Menlo")).toList();
        assertThat(Tables.codeBacked(groups.getFirst(), backings, listing)).isFalse();
    }

    @Test
    void rowLabelOnPageMarginJoinedToTableIsPartOfTableButCutProseIsNot() {
        // Mughal стр. 24 (§135): рамка целей экзамена 43–553, метка «[3.5]» — 20,2–43,7 вплотную слева, строки текста
        // страницы начинаются с 42,5.
        Area table = new Area(43, 437, 553, 566);
        List<Glyph> label = List.of(
                new Glyph("[", new Area(20.2f, 466, 24, 478), 12, "PT-Serif"),
                new Glyph("3", new Area(24, 466, 30, 478), 12, "PT-Serif"),
                new Glyph(".", new Area(30, 466, 33, 478), 12, "PT-Serif"),
                new Glyph("5", new Area(33, 466, 39.5f, 478), 12, "PT-Serif"),
                new Glyph("]", new Area(39.5f, 466, 43.7f, 478), 12, "PT-Serif"),
                new Glyph("I", new Area(48, 466, 52, 478), 12, "PT-Serif"));
        List<Glyph> glyphs = new java.util.ArrayList<>(label);
        glyphs.add(new Glyph("P", new Area(42.5f, 600, 49, 612), 12, "PT-Serif"));

        assertThat(Tables.withEdgeLabels(List.of(table), glyphs)).containsExactly(new Area(20.2f, 437, 553, 566));
        // Строки страницы начинаются там же, где метка (Boyarsky 830 стр. 613: область таблицы режет строку абзаца), —
        // не метка; других строк на странице нет — тоже.
        glyphs.add(new Glyph("L", new Area(20.2f, 620, 26, 632), 12, "PT-Serif"));
        assertThat(Tables.withEdgeLabels(List.of(table), glyphs)).containsExactly(table);
        assertThat(Tables.withEdgeLabels(List.of(table), label)).containsExactly(table);
    }
}
