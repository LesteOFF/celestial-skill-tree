package dev.lesteoff.celestialskilltree.editor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReadableIdsTest {
    @Test
    void idsBecomeReadableNames() {
        assertEquals("Conditional attribute", ReadableIds.of("conditional_attribute"));
        assertEquals("Regeneration", ReadableIds.of("minecraft:regeneration"));
        assertEquals("Moon shard", ReadableIds.of("celestialskilltree:textures/skill_icons/moon_shard.png"));
        assertEquals("_", ReadableIds.of("_"));
    }
}
