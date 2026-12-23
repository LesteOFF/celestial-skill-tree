package dev.lesteoff.celestialskilltree.server;

import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.progression.FallenStarService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.registry.FallenStarItem;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.List;
import java.util.Optional;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class FallenStars {
    public enum Mode { OFF, PVP_ONLY, ALWAYS }

    private static final String LOST_IN_THE_VOID = CelestialSkillTree.MODID + ".lost_star";

    private FallenStars() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && applies(ServerConfig.DROP_STAR_ON_DEATH.get(), player, event.getSource())) {
            drop(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        CompoundTag kept = event.getEntity().getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (event.getEntity() instanceof ServerPlayer player && kept.contains(LOST_IN_THE_VOID)) {
            player.getInventory().placeItemBackInInventory(
                    ItemStack.parseOptional(player.registryAccess(), kept.getCompound(LOST_IN_THE_VOID)));
            kept.remove(LOST_IN_THE_VOID);
        }
    }

    static boolean applies(Mode mode, ServerPlayer victim, DamageSource source) {
        boolean killedByOtherPlayer = source.getEntity() instanceof Player && source.getEntity() != victim;
        return mode == Mode.ALWAYS || (mode == Mode.PVP_ONLY && killedByOtherPlayer);
    }

    public static Optional<ItemEntity> drop(ServerPlayer player) {
        PlayerSkillState state = ModAttachments.state(player);
        return SkillTreeManager.graph()
                .flatMap(graph -> FallenStarService.newestDroppable(state, graph))
                .filter(allocation -> SkillEvents.allows(new SkillEvents.FallenStarDropping(player, allocation.nodeId())))
                .flatMap(allocation -> {
                    FallenStarService.drop(state, allocation);
                    SkillEvents.post(new SkillEvents.NodesLost(player, List.of(allocation.nodeId())));
                    return leaveBehind(player, FallenStarItem.of(player, allocation));
                });
    }

    private static Optional<ItemEntity> leaveBehind(ServerPlayer player, ItemStack fallen) {
        if (player.getY() < player.level().getMinBuildHeight()) {
            keepUntilRespawn(player, fallen);
            return Optional.empty();
        }
        ItemEntity star = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), fallen);
        star.setGlowingTag(true);
        star.setUnlimitedLifetime();
        player.level().addFreshEntity(star);
        return Optional.of(star);
    }

    private static void keepUntilRespawn(ServerPlayer player, ItemStack fallen) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.put(LOST_IN_THE_VOID, fallen.save(player.registryAccess()));
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }
}
