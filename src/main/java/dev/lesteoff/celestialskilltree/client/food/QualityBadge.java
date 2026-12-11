package dev.lesteoff.celestialskilltree.client.food;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.effects.food.FoodQuality;
import dev.lesteoff.celestialskilltree.effects.food.OwnQuality;
import dev.lesteoff.celestialskilltree.registry.ModDataComponents;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;

final class QualityBadge implements IItemDecorator {
    static final QualityBadge INSTANCE = new QualityBadge();
    private static final int SIZE = 7;
    private static final int RIGHT_EDGE = 16;
    private static final float ABOVE_ITEM = 200f;

    private QualityBadge() {
    }

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        CookedFood cooked = stack.get(ModDataComponents.COOKED);
        int stars = cooked == null ? 0 : OwnQuality.stars(cooked);
        if (stars <= 0) {
            return false;
        }
        ResourceLocation badge = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID,
                "textures/gui/food/quality_badge_" + Math.min(stars, FoodQuality.MAX_STARS) + ".png");
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, ABOVE_ITEM);
        graphics.blit(badge, x + RIGHT_EDGE - SIZE, y, 0, 0, SIZE, SIZE, SIZE, SIZE);
        graphics.pose().popPose();
        return false;
    }
}
