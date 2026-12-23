package dev.lesteoff.celestialskilltree.client.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class ConstellationGlyphTest {
    @Test
    void eachSignIsDrawnUpOnlyOnce() {
        ConstellationGlyph hunter = ConstellationGlyph.of("celestialskilltree:hunter");
        assertSame(hunter, ConstellationGlyph.of("celestialskilltree:hunter"));
        assertNotSame(hunter, ConstellationGlyph.of("celestialskilltree:sage"));
    }
}
