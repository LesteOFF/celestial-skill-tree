package dev.lesteoff.celestialskilltree.client.food;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.food.CookedFoodTag;
import dev.lesteoff.celestialskilltree.effects.food.FoodQuality;
import dev.lesteoff.celestialskilltree.effects.food.OwnQuality;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.IItemDecorator;

final class QualityBadge implements IItemDecorator {
    static final QualityBadge INSTANCE = new QualityBadge();
    private static final int SIZE = 7;
    private static final int RIGHT_EDGE = 16;
    private static final float ABOVE_ITEM = 200f;

    private QualityBadge() {
    }

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        int stars = CookedFoodTag.read(stack).map(OwnQuality::stars).orElse(0);
        if (stars <= 0) {
            return false;
        }
        ResourceLocation badge = new ResourceLocation(CelestialSkillTree.MODID,
                "textures/gui/food/quality_badge_" + Math.min(stars, FoodQuality.MAX_STARS) + ".png");
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, ABOVE_ITEM);
        graphics.blit(badge, x + RIGHT_EDGE - SIZE, y, 0, 0, SIZE, SIZE, SIZE, SIZE);
        graphics.pose().popPose();
        return false;
    }
}
