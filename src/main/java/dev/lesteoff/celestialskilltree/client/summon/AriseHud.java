package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class AriseHud {
    public static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "arise_cinematic");
    private static final int BLACK = 0xFF000000;
    private static final float BAR_SHARE = 0.11f;
    private static final float BARS_IN = 0.7f;

    private AriseHud() {
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        AriseScene.local().ifPresentOrElse(
                scene -> drawBars(graphics, ariseBars(scene, scene.seconds(partialTick))),
                () -> SummonReveal.intro().ifPresent(intro -> drawBars(graphics, intro.barsShown(intro.seconds(partialTick)))));
    }

    @SubscribeEvent
    public static void hideOtherLayers(RenderGuiLayerEvent.Pre event) {
        if (AriseScene.cinematicActive() && !LAYER.equals(event.getName())) {
            event.setCanceled(true);
        }
    }

    private static double ariseBars(AriseScene.Scene scene, float time) {
        return time < BARS_IN ? CubicBezier.PICO_SUAVE.ease(time / BARS_IN)
                : 1 - CubicBezier.PICO_SUAVE.ease(time, scene.exitAt(), scene.endAt());
    }

    private static void drawBars(GuiGraphics graphics, double shown) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int bar = (int) Math.round(height * BAR_SHARE * shown);
        graphics.fill(0, 0, width, bar, BLACK);
        graphics.fill(0, height - bar, width, height, BLACK);
    }
}
