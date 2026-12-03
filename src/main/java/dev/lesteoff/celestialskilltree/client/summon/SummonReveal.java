package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.summon.Allies;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class SummonReveal {
    private static final float STREAM_END = 0.4f;
    private static final float FORM_END = 0.7f;
    private static final float THIN_WIDTH = 0.3f;
    private static final float TALL_HEIGHT = 1.4f;
    private static final float POP = 0.12f;
    private static final float FORM_DARKNESS = 0.75f;
    private static final double VORTEX_RADIUS = 1.2;
    private static final double VORTEX_SPIN = 0.6;

    public record Stage(boolean visible, float width, float height, float darkness, float opacity) {
        static final Stage HIDDEN = new Stage(false, 0, 0, 1, 0);
        static final Stage SETTLED = new Stage(true, 1, 1, 0, 1);
    }

    private SummonReveal() {
    }

    public static Stage stage(SoulPayloads.AllyLook look, float partialTick) {
        float progress = progress(look, partialTick);
        if (progress >= 1) {
            return Stage.SETTLED;
        }
        if (progress < STREAM_END) {
            return Stage.HIDDEN;
        }
        if (progress < FORM_END) {
            float form = (progress - STREAM_END) / (FORM_END - STREAM_END);
            return new Stage(true, Mth.lerp(form, THIN_WIDTH, 1), Mth.lerp(form, TALL_HEIGHT, 1), FORM_DARKNESS + (1 - FORM_DARKNESS) * (1 - form),
                    form);
        }
        float settle = (progress - FORM_END) / (1 - FORM_END);
        float pop = 1 + POP * Mth.sin(settle * Mth.PI);
        return new Stage(true, pop, pop, FORM_DARKNESS * (1 - settle), 1);
    }

    private static float progress(SoulPayloads.AllyLook look, float partialTick) {
        return Mth.clamp((ClientSouls.gameTime() + partialTick - look.summonedAt()) / Allies.REVEAL_TICKS, 0, 1);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || Minecraft.getInstance().isPaused()) {
            return;
        }
        for (SoulPayloads.AllyLook look : ClientSouls.allyLooks()) {
            float progress = progress(look, 0);
            Entity ally = level.getEntity(look.entityId());
            if (progress < 1 && ally != null) {
                emit(level, look, ally, progress);
            }
        }
    }

    private static void emit(ClientLevel level, SoulPayloads.AllyLook look, Entity ally, float progress) {
        Vec3 core = ally.position().add(0, ally.getBbHeight() / 2, 0);
        Entity owner = level.getEntity(look.ownerId());
        if (progress < STREAM_END && owner != null) {
            SoulStreams.stream(level, SoulStreams.hand(owner), core, progress / STREAM_END, look.color());
        }
        if (progress > STREAM_END / 2 && progress < FORM_END) {
            double closing = 1 - (progress - STREAM_END / 2) / (FORM_END - STREAM_END / 2);
            SoulStreams.vortex(level, ally.position(), VORTEX_RADIUS * closing, ally.getBbHeight(), progress * Mth.TWO_PI / VORTEX_SPIN,
                    look.color());
        }
    }
}
