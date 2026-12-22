package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class EquipmentEvents {
    private static final int CONDITIONAL_REFRESH_TICKS = 10;

    private EquipmentEvents() {
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (!onlyWearChanged(event.getFrom(), event.getTo()) && event.getEntity() instanceof ServerPlayer player) {
            BorrowedNodes.refreshIfChanged(player);
            EffectEngine.updateConditionals(player);
        }
    }

    private static boolean onlyWearChanged(ItemStack from, ItemStack to) {
        if (from.getItem() != to.getItem()) {
            return false;
        }
        ItemStack worn = from.copy();
        worn.setDamageValue(to.getDamageValue());
        return ItemStack.isSameItemSameTags(worn, to);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (player.tickCount % CONDITIONAL_REFRESH_TICKS == 0) {
            EffectEngine.updateConditionals(player);
            LegendaryEffects.syncPlayer(player);
        } else if (EffectEngine.build(player).hasSpecial("leyline")) {
            LegendaryEffects.tickLeyline(player);
        }
    }
}
