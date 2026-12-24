package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulRules;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class SoulLook {
    static final int SEAL = 26;
    static final int SEAL_INSET = 3;
    private static final float BUST_SHARE = 0.55f;
    private static final float MAX_BUST_SCALE = 36f;
    private static final float BUST_FACING = 200f;
    private static final int BUST_HEADROOM = 2;
    private static final int SHADE = 0xB4000000;
    private static final Map<String, LivingEntity> MODELS = new HashMap<>();
    private static Level modelLevel;

    private SoulLook() {
    }

    static Optional<EntityType<?>> type(String species) {
        return EntityType.byString(species);
    }

    static boolean valid(String species) {
        return type(species).isPresent();
    }

    static boolean boss(String species) {
        return type(species).filter(type -> type.is(ModTags.BOSSES)).isPresent();
    }

    static Component name(String species, Soul soul) {
        return soul.name().<Component>map(Component::literal)
                .orElseGet(() -> type(species).map(EntityType::getDescription).orElse(Component.literal(species)));
    }

    static Component grade(SoulRules rules, Soul soul) {
        return Component.translatable("hud.celestialskilltree.summoner.grade." + rules.gradeOf(soul.level()));
    }

    static Optional<LivingEntity> model(Minecraft minecraft, String species) {
        if (modelLevel != minecraft.level) {
            MODELS.clear();
            modelLevel = minecraft.level;
        }
        if (minecraft.level == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(MODELS.computeIfAbsent(species, key -> type(key).map(type -> type.create(minecraft.level))
                .filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast).orElse(null)));
    }

    static void seal(GuiGraphics graphics, Minecraft minecraft, Optional<String> species, double shade, int left, int top) {
        int inner = SEAL - 2 * SEAL_INSET;
        sealed(graphics, shade, 0, left, top, () -> species.ifPresent(known -> model(minecraft, known)
                .ifPresentOrElse(entity -> bust(graphics, entity, left + SEAL_INSET, top + SEAL_INSET, inner),
                        () -> initial(graphics, minecraft.font, known, left, top))));
    }

    static void sealed(GuiGraphics graphics, double shade, float overlayLayer, int left, int top, Runnable inside) {
        RenderSystem.enableBlend();
        graphics.blitSprite(HudSprites.SEAL_INSIDE, left, top, SEAL, SEAL);
        int innerLeft = left + SEAL_INSET;
        int innerTop = top + SEAL_INSET;
        int inner = SEAL - 2 * SEAL_INSET;
        inside.run();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, overlayLayer);
        if (shade > 0) {
            graphics.fill(innerLeft, innerTop, innerLeft + inner, innerTop + (int) Math.ceil(inner * shade), SHADE);
        }
        RenderSystem.enableBlend();
        graphics.blitSprite(HudSprites.SEAL_FRAME, left, top, SEAL, SEAL);
        RenderSystem.disableBlend();
        graphics.pose().popPose();
    }

    static void standing(GuiGraphics graphics, LivingEntity entity, float centerX, float feetY, float height, float yaw) {
        float scale = height / Math.max(entity.getBbHeight(), entity.getBbWidth());
        entity.yBodyRot = entity.yBodyRotO = entity.yHeadRot = entity.yHeadRotO = yaw;
        InventoryScreen.renderEntityInInventory(graphics, centerX, feetY - entity.getBbHeight() * scale / 2, scale,
                new Vector3f(0, entity.getBbHeight() / 2f, 0), new Quaternionf().rotateZ(Mth.PI), null, entity);
    }

    private static void bust(GuiGraphics graphics, LivingEntity entity, int left, int top, int size) {
        float scale = Math.min(MAX_BUST_SCALE, size / (BUST_SHARE * Math.max(entity.getBbHeight(), entity.getBbWidth())));
        float center = top + BUST_HEADROOM + entity.getBbHeight() * scale / 2;
        entity.yBodyRot = entity.yBodyRotO = entity.yHeadRot = entity.yHeadRotO = BUST_FACING;
        graphics.enableScissor(left, top, left + size, top + size);
        InventoryScreen.renderEntityInInventory(graphics, left + size / 2f, center, scale, new Vector3f(0, entity.getBbHeight() / 2f, 0),
                new Quaternionf().rotateZ(Mth.PI), null, entity);
        graphics.disableScissor();
    }

    private static void initial(GuiGraphics graphics, Font font, String species, int left, int top) {
        String initial = type(species).map(type -> type.getDescription().getString()).orElse(species)
                .substring(0, 1).toUpperCase(Locale.ROOT);
        graphics.drawCenteredString(font, initial, left + SEAL / 2, top + (SEAL - font.lineHeight) / 2 + 1, Palette.faint());
    }
}
