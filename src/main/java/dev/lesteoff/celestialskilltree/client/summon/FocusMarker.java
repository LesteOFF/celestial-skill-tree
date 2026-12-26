package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class FocusMarker {
    private static final int EVERY_TICKS = 4;
    private static final double LIFT = 0.5;
    private static final double SPIN_PER_TICK = 0.15;

    private FocusMarker() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || Minecraft.getInstance().isPaused() || level.getGameTime() % EVERY_TICKS != 0) {
            return;
        }
        Entity target = level.getEntity(ClientSouls.focus().entityId());
        if (target == null || !target.isAlive()) {
            return;
        }
        int color = ClientSouls.book().map(SoulBook::color).orElse(0xFFFFFF);
        double radius = Math.max(0.4, target.getBbWidth() / 2);
        SoulStreams.vortex(level, target.position().add(0, target.getBbHeight() + LIFT, 0), radius, 0,
                level.getGameTime() * SPIN_PER_TICK, color);
    }
}
