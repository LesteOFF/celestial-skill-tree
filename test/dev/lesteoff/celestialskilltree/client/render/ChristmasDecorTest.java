package dev.lesteoff.celestialskilltree.client.render;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChristmasDecorTest {
    @ParameterizedTest
    @ValueSource(strings = {"2026-12-01", "2026-12-25", "2026-12-31", "2027-01-01", "2027-01-06", "2027-12-01"})
    void showsFromTheFirstOfDecemberToTheSixthOfJanuary(String date) {
        assertTrue(ChristmasDecor.isSeason(LocalDate.parse(date)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-11-30", "2027-01-07", "2027-06-15", "2028-02-29"})
    void isGoneForTheRestOfTheYear(String date) {
        assertFalse(ChristmasDecor.isSeason(LocalDate.parse(date)));
    }
}
