package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class MiningEvents {
    private static final double MIN_MINING_MULTIPLIER = 0.1;
    private static final float UNSUITED_TOOL_SPEED = 1f;
    private static final Map<UUID, PendingWear> PENDING_WEAR = new HashMap<>();

    private MiningEvents() {
    }

    private record PendingWear(ItemStack stack, int damageBefore, double roll) {
    }

    public static boolean isMiningTool(ItemStack stack) {
        return stack.is(ModTags.itemTag(ServerConfig.MINING_TOOL_TAG.get()));
    }

    private static boolean isEligibleMiningTool(ItemStack tool, BlockState state) {
        return isMiningTool(tool) && tool.isCorrectToolForDrops(state)
                && (state.requiresCorrectToolForDrops() || tool.getDestroySpeed(state) > UNSUITED_TOOL_SPEED);
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (isEligibleMiningTool(event.getEntity().getMainHandItem(), event.getState())) {
            double bonus = EffectEngine.attributeValue(event.getEntity(), ModAttributes.MINING_SPEED);
            if (bonus != 0) {
                event.setNewSpeed((float) (event.getNewSpeed() * Math.max(MIN_MINING_MULTIPLIER, 1.0 + bonus)));
            }
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!BossRewards.isRealPlayer(event.getPlayer())) {
            return;
        }
        ServerPlayer player = (ServerPlayer) event.getPlayer();
        ItemStack tool = player.getMainHandItem();
        if (!isEligibleMiningTool(tool, event.getState())) {
            return;
        }
        Triggers.fire(player, "on_block_break", null);
        LegendaryEffects.onBlockBroken(player);
        PendingWear previousBlock = PENDING_WEAR.remove(player.getUUID());
        if (previousBlock != null && !previousBlock.stack().isEmpty() && previousBlock.stack().getDamageValue() > previousBlock.damageBefore()) {
            settleWear(player, previousBlock);
        }
        if (EffectEngine.attributeValue(player, ModAttributes.TOOL_PRESERVATION) != 0 && tool.isDamageableItem()) {
            PENDING_WEAR.put(player.getUUID(), new PendingWear(tool, tool.getDamageValue(), player.getRandom().nextDouble()));
        }
    }

    private static void settleWear(ServerPlayer player, PendingWear wear) {
        double preservation = EffectEngine.attributeValue(player, ModAttributes.TOOL_PRESERVATION);
        if (preservation > 0 && wear.roll() < preservation) {
            wear.stack().setDamageValue(wear.damageBefore());
        } else if (preservation < 0 && wear.roll() < -preservation) {
            wear.stack().hurtAndBreak(1, player, item -> { });
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            PendingWear wear = PENDING_WEAR.remove(player.getUUID());
            if (wear != null && !wear.stack().isEmpty() && wear.stack().getDamageValue() > wear.damageBefore()) {
                settleWear(player, wear);
            }
        }
    }

    public static void forget(UUID id) {
        PENDING_WEAR.remove(id);
    }
}
