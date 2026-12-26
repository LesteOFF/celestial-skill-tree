package dev.lesteoff.celestialskilltree.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SheetRoomTest {
    @Test
    void everythingFitsOnATallPage() {
        assertEquals(new SheetRoom(104, true, true), SheetRoom.of(200, 104, true, true));
        assertEquals(new SheetRoom(104, false, false), SheetRoom.of(200, 104, false, false));
    }

    @Test
    void theAttackLeavesBeforeTheColors() {
        assertEquals(new SheetRoom(52, true, false), SheetRoom.of(80, 62, true, true));
        assertEquals(new SheetRoom(60, false, false), SheetRoom.of(60, 62, true, true));
    }

    @Test
    void thePictureNeverDisappears() {
        assertEquals(48, SheetRoom.of(20, 62, true, true).picture());
    }
}
