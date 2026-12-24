package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.screen.GuiText;
import dev.lesteoff.celestialskilltree.client.screen.StatsPanel;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.MiningEvents;
import dev.lesteoff.celestialskilltree.effects.WeaponClasses;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class TreeBonusTooltip {
    private TreeBonusTooltip() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        Player player = event.getEntity();
        if (player == null || !ClientSkillState.ready()) {
            return;
        }
        for (Holder<Attribute> attribute : bonusesFor(event.getItemStack())) {
            double amount = StatsPanel.value(player, attribute);
            if (amount != 0) {
                event.getToolTip().add(GuiText.of("item_bonus", StatsPanel.signedPercent(amount),
                        Component.translatable(attribute.value().getDescriptionId())).withStyle(ChatFormatting.DARK_AQUA));
            }
        }
    }

    private static List<Holder<Attribute>> bonusesFor(ItemStack stack) {
        List<Holder<Attribute>> bonuses = new ArrayList<>();
        if (WeaponClasses.isLight(stack)) {
            bonuses.add(ModAttributes.LIGHT_WEAPON_DAMAGE);
        }
        if (WeaponClasses.isHeavy(stack)) {
            bonuses.add(ModAttributes.HEAVY_WEAPON_DAMAGE);
        }
        boolean crossbow = stack.getItem() instanceof CrossbowItem || stack.is(ModTags.itemTag(ServerConfig.CROSSBOW_TAG.get()));
        if (crossbow || stack.getItem() instanceof ProjectileWeaponItem || stack.is(ModTags.BOWS)) {
            bonuses.add(ModAttributes.PROJECTILE_DAMAGE);
        }
        if (crossbow) {
            bonuses.add(ModAttributes.CROSSBOW_DAMAGE);
        }
        if (MiningEvents.isMiningTool(stack)) {
            bonuses.add(ModAttributes.MINING_SPEED);
            bonuses.add(ModAttributes.TOOL_PRESERVATION);
        }
        return bonuses;
    }
}
