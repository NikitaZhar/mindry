package com.mindry.study;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Сверка пунктов плана {@link ItemMatch}: номер — индекс старого пункта, {@code -1} — новый. */
class ItemMatchTest {

    @Test
    void sameTitlesKeepTheirItemsEvenWhenOthersAreInsertedOrDeleted() {
        assertThat(ItemMatch.match(List.of("A", "B", "C"), List.of("X", "A", "C"))).containsExactly(-1, 0, 2);
    }

    @Test
    void itemRenamedInPlaceKeepsItsNumber() {
        assertThat(ItemMatch.match(List.of("A", "B", "C"), List.of("A", "B2", "C"))).containsExactly(0, 1, 2);
    }

    @Test
    void itemMovedWithoutRenameKeepsItsNumber() {
        assertThat(ItemMatch.match(List.of("A", "B", "C"), List.of("B", "C", "A"))).containsExactly(1, 2, 0);
    }

    @Test
    void renamedNextToInsertedPairsInOrderBetweenSameTitles() {
        assertThat(ItemMatch.match(List.of("A", "B", "C"), List.of("X", "A", "B2", "C"))).containsExactly(-1, 0, 1, 2);
    }

    @Test
    void duplicateTitlesEachKeepOneItemExtraIsNew() {
        assertThat(ItemMatch.match(List.of("Итоги"), List.of("Итоги", "Итоги"))).containsExactly(0, -1);
        assertThat(ItemMatch.match(List.of(), List.of("A"))).containsExactly(-1);
        assertThat(ItemMatch.match(List.of("A"), List.of())).isEmpty();
    }
}
