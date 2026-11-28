package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class HarvestBonus {
    private HarvestBonus() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHarvest(BlockEvent.BreakEvent event) {
        BlockState state = event.getState();
        boolean ripeCrop = state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
        if (!ripeCrop || !BossRewards.isRealPlayer(event.getPlayer()) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer player = (ServerPlayer) event.getPlayer();
        if (player.isCreative() || player.getRandom().nextDouble() >= player.getAttributeValue(ModAttributes.HARVEST_BONUS.get())) {
            return;
        }
        BlockPos pos = event.getPos();
        Block.getDrops(state, level, pos, level.getBlockEntity(pos), player, player.getMainHandItem()).stream()
                .filter(drop -> drop.is(ModTags.BONUS_HARVEST)).findFirst()
                .ifPresent(drop -> Block.popResource(level, pos, drop.copyWithCount(1)));
    }
}
