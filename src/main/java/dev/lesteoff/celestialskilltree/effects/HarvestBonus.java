package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class HarvestBonus {
    private static final int AREA_HARVEST_REACH = 3;
    private static final Map<ServerPlayer, RipeCrops> RIPE_BEFORE_CLICK = new HashMap<>();

    private HarvestBonus() {
    }

    private record RipeCrops(ServerLevel level, Map<BlockPos, BlockState> crops) {
    }

    @SubscribeEvent
    public static void onHarvest(BlockDropsEvent event) {
        if (!isRipe(event.getState()) || !(event.getBreaker() instanceof ServerPlayer farmer) || !BossRewards.isRealPlayer(farmer)) {
            return;
        }
        RipeCrops clicked = RIPE_BEFORE_CLICK.get(farmer);
        if (clicked != null) {
            clicked.crops().remove(event.getPos());
        }
        List<ItemStack> drops = event.getDrops().stream().map(ItemEntity::getItem).toList();
        reward(farmer, drops, extra -> event.getDrops().add(dropAt(event.getLevel(), event.getPos(), extra)));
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
    public static void afterRightClickHarvests(ServerTickEvent.Post event) {
        if (RIPE_BEFORE_CLICK.isEmpty()) {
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
        reward(farmer, drops, extra -> Block.popResource(level, pos, extra));
    }

    private static void reward(ServerPlayer farmer, List<ItemStack> drops, Consumer<ItemStack> addExtra) {
        Triggers.fire(farmer, Triggers.ON_HARVEST, null);
        if (farmer.getRandom().nextDouble() < farmer.getAttributeValue(ModAttributes.HARVEST_BONUS)) {
            drops.stream().filter(drop -> drop.is(ModTags.BONUS_HARVEST)).findFirst()
                    .ifPresent(drop -> addExtra.accept(drop.copyWithCount(1)));
        }
    }

    private static boolean isRipe(BlockState state) {
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    private static boolean replanted(BlockState ripe, BlockState now) {
        return now.is(ripe.getBlock()) && !isRipe(now);
    }

    private static ItemEntity dropAt(ServerLevel level, BlockPos pos, ItemStack stack) {
        return new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
    }
}
