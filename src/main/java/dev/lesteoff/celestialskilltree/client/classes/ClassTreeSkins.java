package dev.lesteoff.celestialskilltree.client.classes;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ClassTreeSkins {
    private static final Map<String, ClassTreeSkin> SKINS = new ConcurrentHashMap<>();

    private ClassTreeSkins() {
    }

    public static void register(String classId, ClassTreeSkin skin) {
        SKINS.put(classId, skin);
    }

    public static ClassTreeSkin of(String classId) {
        return SKINS.getOrDefault(classId, ClassTreeSkin.DEFAULT);
    }
}
