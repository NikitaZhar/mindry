package com.mindry.pdfparse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Профиль книги по страницам: величины Mughal (§140) — шаг 21, промежуток абзацев 39, номер страницы внизу. */
class ProfileBuilderTest {

    private static final float HEIGHT = 842;

    @Test
    void measuresPitchParagraphBreakColumnAndPageNumbers() {
        ProfileBuilder builder = new ProfileBuilder();
        for (int number = 1; number <= 4; number++) {
            builder.add(page(number));
        }

        BookProfile profile = builder.build();

        assertThat(profile.text().bodySize()).isEqualTo(12f);
        assertThat(profile.text().bodyStyle()).isEqualTo("PT-Serif|12.0");
        assertThat(profile.text().linePitch()).isEqualTo(21f);
        assertThat(profile.text().paragraphBreak()).isEqualTo(30f);
        assertThat(profile.text().wordSpace()).isEqualTo(3f);
        // Раздел с закладкой глубины 2 набран Bold 13,5: заголовок этого стиля без закладки — тоже уровень 2;
        // стиль, которого у закладок нет, — уровень 3.
        assertThat(profile.headings().levels()).containsExactly(Map.entry("PT-Serif-Bold|13.5", 2));
        assertThat(profile.headings().levelOf("PT-Serif-Bold|12.0")).isEqualTo(3);
        assertThat(profile.edgeLines()).containsExactly("низ:#");
        assertThat(profile.column(1).left()).isEqualTo(42.5f);
        // Правый край колонки — правее него кончается не больше 1 % строк: полные строки кончаются на 375,5.
        assertThat(profile.column(2).right()).isEqualTo(375.5f);
    }

    /** Страница: раздел с закладкой, два абзаца по три строки (шаг 21, между абзацами 39), номер страницы внизу. */
    private static PageText page(int number) {
        List<TextLine> lines = new ArrayList<>();
        lines.add(Lines.line("1." + number + " Basics", 42.5f, 100, "PT-Serif-Bold", 13.5f));
        float bottom = 140;
        for (int paragraph = 0; paragraph < 2; paragraph++) {
            for (int row = 0; row < 3; row++) {
                String text = row == 2 ? "Short end." : "Full line of text that runs to the right edge of the column ok";
                lines.add(Lines.body(text, 42.5f, bottom));
                bottom += row == 2 ? 39 : 21;
            }
        }
        lines.add(Lines.line(String.valueOf(number + 100), 290, 820, "Georgia"));
        return new PageText(number, HEIGHT, lines, List.of(new Bookmark("1." + number + " Basics", 2)));
    }
}
