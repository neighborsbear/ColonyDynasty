package com.neighborsbear.colonydynasty.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PickingTest {
    private static final List<Picking.Cell> CELLS = List.of(
            new Picking.Cell(1, 0, 0, 10, 10),
            new Picking.Cell(2, 12, 0, 10, 10),
            new Picking.Cell(3, 0, 12, 10, 10),
            new Picking.Cell(4, 12, 12, 10, 10));

    @Test
    void boxSelectsEveryCellItTouchesInEitherCornerOrder() {
        assertEquals(Set.of(1L), Picking.inBox(CELLS, 2, 2, 3, 3));
        assertEquals(Set.of(1L, 2L, 3L, 4L), Picking.inBox(CELLS, 0, 0, 30, 30));
        // 두 모서리를 거꾸로 잡아도 같다
        assertEquals(Picking.inBox(CELLS, 0, 0, 14, 14), Picking.inBox(CELLS, 14, 14, 0, 0));
        assertTrue(Picking.inBox(CELLS, 100, 100, 120, 120).isEmpty());
    }

    @Test
    void shiftRangeFollowsVisibleOrderAndFallsBackToOneWhenAnchorIsHidden() {
        List<Long> visible = List.of(10L, 11L, 12L, 13L, 14L);
        assertEquals(Set.of(11L, 12L, 13L), Picking.range(visible, 11L, 13L));
        assertEquals(Set.of(11L, 12L, 13L), Picking.range(visible, 13L, 11L));
        assertEquals(Set.of(14L), Picking.range(visible, 99L, 14L));
    }

    @Test
    void addAndRemoveKeepTheRestOfTheSelection() {
        Set<Long> now = Set.of(1L, 2L);
        assertEquals(Set.of(1L, 2L, 3L), Picking.apply(now, Set.of(3L), Picking.Mode.ADD));
        assertEquals(Set.of(2L), Picking.apply(now, Set.of(1L, 9L), Picking.Mode.REMOVE));
        assertEquals(Set.of(3L), Picking.apply(now, Set.of(3L), Picking.Mode.REPLACE));
    }

    @Test
    void clickTogglesOneAndCtrlAAddsEveryVisible() {
        assertEquals(Set.of(1L, 2L), Picking.toggle(Set.of(1L), 2L));
        assertEquals(Set.of(), Picking.toggle(Set.of(1L), 1L));
        assertEquals(Set.of(5L, 6L), Picking.all(List.of(5L, 6L)));
    }

    @Test
    void dragStartStaysWithTheListWhenItScrolls() {
        // 화면 y 40에서 시작해 목록을 100만큼 내리면 시작점은 목록 안의 140이다
        assertEquals(40, Picking.inContent(40, 0));
        assertEquals(140, Picking.inContent(40, 100));
    }
}
