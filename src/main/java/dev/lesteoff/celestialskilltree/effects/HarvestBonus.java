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
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.TickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class HarvestBonus {
    private static final int AREA_HARVEST_REACH = 3;
    private static final Map<ServerPlayer, RipeCrops> RIPE_BEFORE_CLICK = new HashMap<>();

    private HarvestBonus() {
    }

    private record RipeCrops(ServerLevel level, Map<BlockPos, BlockState> crops) {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHarvest(BlockEvent.BreakEvent event) {
        if (!isRipe(event.getState()) || !(event.getPlayer() instanceof ServerPlayer farmer) || !BossRewards.isRealPlayer(farmer)
                || farmer.isCreative() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        RipeCrops clicked = RIPE_BEFORE_CLICK.get(farmer);
        if (clicked != null) {
            clicked.crops().remove(event.getPos());
        }
        BlockPos pos = event.getPos();
        reward(farmer, Block.getDrops(event.getState(), level, pos, null, farmer, farmer.getMainHandItem()), level, pos);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeRightClickHarvest(PlayerInteractEvent.RightClickBlock event) {
        BlockPos clicked = event.getPos();
        if (!(event.getLevel() instanceof ServerLevel level) || !BossRewards.isRealPlayer(event.getEntity())
                || !isRipe(level.getBlockState(clicked)) && !isRipe(level.getBlockState(clicked.above()))) {
            return;
        }
        Map<BlockPos, BlockState> crops = RIPE_BEFORE_CLICK
                .computeIfAbsent((ServerPlayer) event.getEntity(), farmer -> new RipeCrops(level, new HashMap<>())).crops();
        BlockPos reach = new BlockPos(AREA_HARVEST_REACH, 0, AREA_HARVEST_REACH);
        for (BlockPos pos : BlockPos.betweenClosed(clicked.subtract(reach), clicked.offset(reach).above())) {
            BlockState state = level.getBlockState(pos);
            if (isRipe(state)) {
                crops.putIfAbsent(pos.immutable(), state);
            }
        }
    }

    @SubscribeEvent
    public static void afterRightClickHarvests(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RIPE_BEFORE_CLICK.isEmpty()) {
            return;
        }
        Map<ServerPlayer, RipeCrops> clicks = Map.copyOf(RIPE_BEFORE_CLICK);
        RIPE_BEFORE_CLICK.clear();
        clicks.forEach((farmer, before) -> before.crops().entrySet().stream()
                .filter(crop -> replanted(crop.getValue(), before.level().getBlockState(crop.getKey())))
                .toList()
                .forEach(crop -> rewardReplanted(farmer, before.level(), crop.getKey(), crop.getValue())));
    }

    private static void rewardReplanted(ServerPlayer farmer, ServerLevel level, BlockPos pos, BlockState ripe) {
        List<ItemStack> drops = Block.getDrops(ripe, level, pos, null, farmer, farmer.getMainHandItem());
        reward(farmer, drops, level, pos);
    }

    private static void reward(ServerPlayer farmer, List<ItemStack> drops, ServerLevel level, BlockPos pos) {
        Triggers.fire(farmer, Triggers.ON_HARVEST, null);
        if (farmer.getRandom().nextDouble() < farmer.getAttributeValue(ModAttributes.HARVEST_BONUS.get())) {
            drops.stream().filter(drop -> drop.is(ModTags.BONUS_HARVEST)).findFirst()
                    .ifPresent(drop -> Block.popResource(level, pos, drop.copyWithCount(1)));
        }
    }

    private static boolean isRipe(BlockState state) {
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    private static boolean replanted(BlockState ripe, BlockState now) {
        return now.is(ripe.getBlock()) && !isRipe(now);
    }
}
