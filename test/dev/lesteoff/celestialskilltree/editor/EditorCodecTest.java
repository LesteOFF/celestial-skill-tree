package dev.lesteoff.celestialskilltree.editor;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorCodecTest {
    @Test
    void packThenUnpackGivesTheSameFiles() {
        Map<String, String> files = new TreeMap<>(EditorDocumentTest.bundled().toText());
        assertEquals(files, EditorCodec.unpack(EditorCodec.pack(files), EditorCodec.MAX_DOCUMENT_BYTES).orElseThrow());
    }

    @Test
    void aBundledCatalogFitsInOnePacket() {
        assertTrue(EditorCodec.pack(EditorDocumentTest.bundled().toText()).length < EditorCodec.MAX_PACKED_BYTES);
    }

    @Test
    void moreThanTheLimitIsRefused() {
        byte[] packed = EditorCodec.pack(Map.of("celestialskilltree/skill_layout/main.json", "x".repeat(5_000)));
        assertTrue(EditorCodec.unpack(packed, 1_000).isEmpty());
    }

    @Test
    void garbageIsRefused() {
        assertTrue(EditorCodec.unpack(new byte[]{1, 2, 3}, EditorCodec.MAX_DOCUMENT_BYTES).isEmpty());
    }

    @Test
    void theLargestFileIsNamed() {
        assertEquals("b.json", EditorCodec.largestFile(Map.of("a.json", "xx", "b.json", "x".repeat(50), "c.json", "")));
    }
}
