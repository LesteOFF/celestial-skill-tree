package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSpecies;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulRules;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class SoulLook {
    private static final Map<String, Optional<LivingEntity>> MODELS = new HashMap<>();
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
        return type(species).filter(SoulSpecies::isBoss).isPresent();
    }

    static Component name(String species, Soul soul) {
        return soul.name().<Component>map(Component::literal).orElseGet(() -> name(species));
    }

    static Component name(String species) {
        return type(species).map(EntityType::getDescription).orElse(Component.literal(species));
    }

    static String namespace(String species) {
        return Optional.ofNullable(ResourceLocation.tryParse(species)).map(ResourceLocation::getNamespace).orElse("");
    }

    static String origin(String species) {
        String namespace = namespace(species);
        return ModList.get().getModContainerById(namespace).map(mod -> mod.getModInfo().getDisplayName()).orElse(namespace);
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
        return MODELS.computeIfAbsent(species, key -> create(minecraft.level, key));
    }

    private static Optional<LivingEntity> create(Level level, String species) {
        try {
            return type(species).map(type -> type.create(level)).filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast);
        } catch (RuntimeException broken) {
            CelestialSkillTree.LOGGER.warn("{} is shown as a letter: its model cannot be created", species, broken);
            return Optional.empty();
        }
    }

    static void standing(GuiGraphics graphics, LivingEntity entity, float centerX, float feetY, float height, float yaw, float pitch) {
        float scale = height / Math.max(entity.getBbHeight(), entity.getBbWidth());
        entity.yBodyRot = entity.yBodyRotO = entity.yHeadRot = entity.yHeadRotO = yaw;
        InventoryScreen.renderEntityInInventory(graphics, centerX, feetY - entity.getBbHeight() * scale / 2, scale,
                new Vector3f(0, entity.getBbHeight() / 2f, 0), new Quaternionf().rotateZ(Mth.PI).rotateX(pitch * Mth.DEG_TO_RAD), null, entity);
    }

    static void clipped(GuiGraphics graphics, int left, int top, int right, int bottom, Runnable figure) {
        graphics.enableScissor(left, top, right, bottom);
        try {
            figure.run();
        } finally {
            graphics.disableScissor();
        }
    }

    static void guarded(GuiGraphics graphics, String species, Runnable figure) {
        Minecraft minecraft = Minecraft.getInstance();
        PoseStack.Pose pose = graphics.pose().last();
        GraphicsStatus quality = minecraft.options.graphicsMode().get();
        try {
            figure.run();
        } catch (RuntimeException broken) {
            CelestialSkillTree.LOGGER.warn("{} is shown as a letter: its model cannot be rendered", species, broken);
            MODELS.put(species, Optional.empty());
            while (graphics.pose().last() != pose) {
                graphics.pose().popPose();
            }
            minecraft.options.graphicsMode().set(quality);
            minecraft.getEntityRenderDispatcher().setRenderShadow(true);
            discardHalfDrawn(graphics);
            Lighting.setupFor3DItems();
        }
    }

    private static void discardHalfDrawn(GuiGraphics graphics) {
        try {
            graphics.flush();
        } catch (RuntimeException unfinished) {
            CelestialSkillTree.LOGGER.debug("Dropped a half drawn model", unfinished);
        }
    }

    static String letter(String species) {
        return name(species).getString().substring(0, 1).toUpperCase(Locale.ROOT);
    }

    static void initial(GuiGraphics graphics, Font font, String species, int centerX, int centerY) {
        graphics.drawCenteredString(font, letter(species), centerX, centerY - font.lineHeight / 2, Palette.faint());
    }
}
