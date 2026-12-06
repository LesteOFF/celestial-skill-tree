package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.PunchyCompat;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import net.neoforged.fml.ModList;

import java.util.UUID;

public final class PlayerGestures {
    private static final String ANIMATOR = "playeranimator";
    private static final String ACCESS = "dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess";
    private static final String REGISTRY = "dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry";
    private static final String KEYFRAME_PLAYER = "dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer";
    private static final String MODIFIER_LAYER = "dev.kosmx.playerAnim.api.layered.ModifierLayer";
    private static final String MIRROR = "dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier";
    private static final int LAYER_PRIORITY = 4_200;

    private PlayerGestures() {
    }

    public static void play(UUID playerId, String animation) {
        Minecraft minecraft = Minecraft.getInstance();
        ResourceLocation animationId = ResourceLocation.tryBuild(CelestialSkillTree.MODID, animation);
        boolean playable = animationId != null && minecraft.level != null;
        if (playable && minecraft.level.getPlayerByUUID(playerId) instanceof AbstractClientPlayer player) {
            boolean punchyQueued = player == minecraft.player && minecraft.options.getCameraType().isFirstPerson()
                    && PunchyCompat.playFirstPerson(animation);
            perform(player, animationId, punchyQueued);
        }
    }

    public static void playOn(AbstractClientPlayer player, String animation, int tick) {
        ResourceLocation animationId = ResourceLocation.tryBuild(CelestialSkillTree.MODID, animation);
        if (animationId != null && ModList.get().isLoaded(ANIMATOR)) {
            OptionalEvents.guard(ANIMATOR, () -> {
                Object playable = Reflection.callStatic(REGISTRY, "getAnimation", animationId);
                if (playable != null) {
                    Object gesture = Reflection.construct(KEYFRAME_PLAYER, playable, tick);
                    addLayer(player, player.getMainArm() == HumanoidArm.LEFT ? mirrored(gesture) : gesture);
                }
            });
        }
    }

    public static void tick(AbstractClientPlayer player) {
        if (ModList.get().isLoaded(ANIMATOR)) {
            OptionalEvents.guard(ANIMATOR, () -> Reflection.call(Reflection.callStatic(ACCESS, "getPlayerAnimLayer", player), "tick"));
        }
    }

    private static void perform(AbstractClientPlayer player, ResourceLocation animationId, boolean punchyQueued) {
        if (ModList.get().isLoaded(ANIMATOR)) {
            OptionalEvents.guard(ANIMATOR, () -> animate(player, animationId));
        } else if (!punchyQueued) {
            player.swing(InteractionHand.MAIN_HAND);
        }
    }

    private static void animate(AbstractClientPlayer player, ResourceLocation animation) {
        Object playable = Reflection.callStatic(REGISTRY, "getAnimation", animation);
        if (playable == null) {
            return;
        }
        addLayer(player, Reflection.call(playable, "playAnimation"));
    }

    private static Object mirrored(Object gesture) {
        Object layer = Reflection.construct(MODIFIER_LAYER);
        Reflection.call(layer, "addModifierLast", Reflection.construct(MIRROR, true));
        Reflection.call(layer, "setAnimation", gesture);
        return layer;
    }

    private static void addLayer(AbstractClientPlayer player, Object gesture) {
        Object layers = Reflection.callStatic(ACCESS, "getPlayerAnimLayer", player);
        Reflection.call(layers, "removeLayer", LAYER_PRIORITY);
        Reflection.call(layers, "addAnimLayer", LAYER_PRIORITY, gesture);
    }
}
