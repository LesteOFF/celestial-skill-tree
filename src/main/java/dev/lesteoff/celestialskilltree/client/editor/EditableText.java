package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.graph.GraphParser;

record EditableText(String stored, String shown) {
    static EditableText of(String stored) {
        String translated = EditorGui.readable(stored).getString();
        return new EditableText(stored, translated.length() <= GraphParser.MAX_TEXT ? translated : stored);
    }

    String store(String typed) {
        return typed.equals(shown) ? stored : typed;
    }
}
