package com.mindry.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mindry.pdfparse.Area;

/** Таблицы страницы в {@link PdfReader} без файла PDF (§162). */
class PdfReaderTest {

    /** Boyarsky 830, стр. 351, таблица 5.1: 4 границы столбцов — 4 одинаковые области после extendDown. */
    @Test
    void sameTableFromEveryColumnBorderIsOneTable() {
        List<Area> tables = new ArrayList<>();
        Area table = new Area(77.25f, 96.75f, 534.75f, 420.75f);
        for (int border = 0; border < 4; border++) {
            PdfReader.addOrJoin(tables, new Area(table.x0(), table.top(), table.x1(), table.bottom()));
        }

        assertThat(tables).containsExactly(table);
    }

    @Test
    void separateTablesStaySeparate() {
        List<Area> tables = new ArrayList<>();
        PdfReader.addOrJoin(tables, new Area(77, 100, 534, 200));
        PdfReader.addOrJoin(tables, new Area(77, 300, 534, 400));

        assertThat(tables).hasSize(2);
    }
}
