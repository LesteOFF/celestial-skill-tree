package dev.lesteoff.celestialskilltree.client.screen;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AllyRowsTest {
    @Test
    void crowdsHideTheHealthiest() {
        assertEquals(new AllyRows.Choice(List.of(0, 1, 2, 3), 0), AllyRows.choose(List.of(1d, 1d, 1d, 1d), false));
        assertEquals(new AllyRows.Choice(List.of(1, 6, 7, 8), 5), AllyRows.choose(List.of(1d, .2, .9, .8, .7, .6, .5, .4, .3), false));
    }

    @Test
    void theHiddenCountTakesARowOnSmallScreens() {
        assertEquals(new AllyRows.Choice(List.of(1, 2, 3), 2), AllyRows.choose(List.of(1d, .2, .3, .4, 1d), true));
    }
}
