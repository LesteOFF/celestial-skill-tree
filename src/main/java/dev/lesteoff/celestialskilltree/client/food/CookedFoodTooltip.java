package dev.lesteoff.celestialskilltree.client.food;

import dev.lesteoff.celestialskilltree.effects.food.CookedTooltipModel;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record CookedFoodTooltip(CookedTooltipModel model) implements TooltipComponent {
}
