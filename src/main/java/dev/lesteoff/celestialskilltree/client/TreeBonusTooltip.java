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
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class TreeBonusTooltip {
    private TreeBonusTooltip() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        Player player = event.getEntity();
        if (player == null || !ClientSkillState.ready()) {
            return;
        }
        for (Attribute attribute : bonusesFor(event.getItemStack())) {
            double amount = StatsPanel.value(player, attribute);
            if (amount != 0) {
                event.getToolTip().add(GuiText.of("item_bonus", StatsPanel.signedPercent(amount),
                        Component.translatable(attribute.getDescriptionId())).withStyle(ChatFormatting.DARK_AQUA));
            }
        }
    }

    private static List<Attribute> bonusesFor(ItemStack stack) {
        List<Attribute> bonuses = new ArrayList<>();
        if (WeaponClasses.isLight(stack)) {
            bonuses.add(ModAttributes.LIGHT_WEAPON_DAMAGE.get());
        }
        if (WeaponClasses.isHeavy(stack)) {
            bonuses.add(ModAttributes.HEAVY_WEAPON_DAMAGE.get());
        }
        boolean crossbow = stack.getItem() instanceof CrossbowItem || stack.is(ModTags.itemTag(ServerConfig.CROSSBOW_TAG.get()));
        if (crossbow || stack.getItem() instanceof ProjectileWeaponItem || stack.is(ModTags.BOWS)) {
            bonuses.add(ModAttributes.PROJECTILE_DAMAGE.get());
        }
        if (crossbow) {
            bonuses.add(ModAttributes.CROSSBOW_DAMAGE.get());
        }
        if (MiningEvents.isMiningTool(stack)) {
            bonuses.add(ModAttributes.MINING_SPEED.get());
            bonuses.add(ModAttributes.TOOL_PRESERVATION.get());
        }
        return bonuses;
    }
}
