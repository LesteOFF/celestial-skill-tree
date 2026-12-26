package dev.lesteoff.celestialskilltree.compat;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.neoforged.fml.ModList;

public final class PunchyCompat {
    private static final String PUNCHY = "punchy";
    private static final String API = "punchy.api.PunchyApi";
    private static final String CLIP_REQUEST = "punchy.api.PunchyApi$ClipRequest";
    private static final int CLIP_API_VERSION = 3;
    private static final String CLIP_PREFIX = CelestialSkillTree.MODID + "_";

    private PunchyCompat() {
    }

    public static boolean playFirstPerson(String animation) {
        if (!ModList.get().isLoaded(PUNCHY)) {
            return false;
        }
        String clip = CLIP_PREFIX + animation;
        return OptionalEvents.guarded(PUNCHY, false, () -> {
            if (!(Reflection.staticField(API, "VERSION") instanceof Integer version) || version < CLIP_API_VERSION
                    || !Boolean.TRUE.equals(Reflection.callStatic(API, "clipExists", clip))) {
                return false;
            }
            Object request = Reflection.callStatic(CLIP_REQUEST, "named", clip);
            Object ticket = Reflection.callStatic(API, "playClip", CelestialSkillTree.MODID, request);
            return ticket instanceof Long queued && queued != 0L;
        });
    }
}
