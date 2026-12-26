package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSpecies;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class MarkDissolve {
    private static final int GRID = 8;
    private static final double MILLIS = 1000;
    private static final double DARKENED_BY = 0.3;
    private static final double EATEN_FROM = 0.22;
    private static final double EATEN_BY = 0.95;
    private static final double GRAIN = 7.5;
    private static final double EMBER_BAND = 0.05;
    private static final int[] NIGHT = {0xFF030207, 0xFF0A0613, 0xFF140D24, 0xFF23193D};
    private static int entityId = -1;
    private static long startedAt;

    private MarkDissolve() {
    }

    static void begin(int markedId) {
        entityId = markedId;
        startedAt = Util.getMillis();
    }

    private static double progress() {
        return (Util.getMillis() - startedAt) / MILLIS;
    }

    public static boolean dissolves(Entity entity) {
        return entity.getId() == entityId && entity instanceof LivingEntity && !SoulSpecies.isBoss(entity.getType())
                && !entity.getType().is(ModTags.ARISE_CINEMATIC);
    }

    public static boolean render(EntityRenderer<Entity> renderer, Entity entity, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        if (!dissolves(entity) || !(entity instanceof LivingEntity dying)) {
            return false;
        }
        double progress = progress();
        if (progress >= 1) {
            return true;
        }
        int deathTime = dying.deathTime;
        int hurtTime = dying.hurtTime;
        dying.deathTime = 0;
        dying.hurtTime = 0;
        Vec3 feet = entity.getPosition(partialTick).subtract(Minecraft.getInstance().getEntityRenderDispatcher().camera.getPosition());
        try {
            renderer.render(entity, yaw, partialTick, pose, type -> eaten(type, buffers.getBuffer(type), feet, entity.getBbHeight(), progress), light);
        } finally {
            dying.deathTime = deathTime;
            dying.hurtTime = hurtTime;
        }
        return true;
    }

    private static VertexConsumer eaten(RenderType type, VertexConsumer target, Vec3 feet, float height, double progress) {
        boolean divisible = type.mode() == VertexFormat.Mode.QUADS && type.format().contains(VertexFormatElement.UV1)
                && type.format().contains(VertexFormatElement.NORMAL);
        return divisible ? new Eaten(target, feet, height, progress) : target;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || entityId < 0 || Minecraft.getInstance().isPaused()) {
            return;
        }
        Entity dying = level.getEntity(entityId);
        if (progress() > 1) {
            entityId = dying == null || dying.isAlive() ? -1 : entityId;
        } else if (dying != null && dissolves(dying)) {
            SoulStreams.gather(level, dying.getBoundingBox(), progress(), ClientSouls.tint());
        }
    }

    private static final class Eaten extends QuadGrid {
        private final VertexConsumer target;
        private final Vec3 feet;
        private final float height;
        private final double dark;
        private final double eaten;

        private Eaten(VertexConsumer target, Vec3 feet, float height, double progress) {
            this.target = target;
            this.feet = feet;
            this.height = height;
            this.dark = step(0, DARKENED_BY, progress);
            this.eaten = step(EATEN_FROM, EATEN_BY, progress);
        }

        @Override
        void paint() {
            for (int row = 0; row < GRID; row++) {
                for (int column = 0; column < GRID; column++) {
                    paint(row, column);
                }
            }
        }

        private void paint(int row, int column) {
            Corner middle = at((column + 0.5f) / GRID, (row + 0.5f) / GRID);
            double x = middle.x() - feet.x;
            double y = middle.y() - feet.y;
            double z = middle.z() - feet.z;
            double left = SmokeNoise.cloud(x * GRAIN, y * GRAIN, z * GRAIN) * 0.7 + Mth.clamp(1 - y / height, 0, 1) * 0.3 - eaten * 1.02;
            if (left < 0) {
                return;
            }
            boolean ember = eaten > 0 && left < EMBER_BAND;
            int shade = NIGHT[(int) Mth.clamp(SmokeNoise.cloud(x * 14, y * 13, z * 14) * 5 - 0.8, 0, NIGHT.length - 1)];
            int light = ember ? LightTexture.FULL_BRIGHT : middle.light();
            int color = ember ? 0xFF000000 | ClientSouls.tint() : FastColor.ARGB32.lerp((float) (dark * 0.94), middle.color(), shade);
            corner(row, column, color, light);
            corner(row, column + 1, color, light);
            corner(row + 1, column + 1, color, light);
            corner(row + 1, column, color, light);
        }

        private void corner(int row, int column, int color, int light) {
            at(column / (float) GRID, row / (float) GRID).painted(color, light).emit(target);
        }

        private static double step(double from, double to, double value) {
            double share = Mth.clamp((value - from) / (to - from), 0, 1);
            return share * share * (3 - 2 * share);
        }
    }
}
