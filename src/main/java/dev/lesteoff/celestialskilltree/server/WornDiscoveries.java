package dev.lesteoff.celestialskilltree.server;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.progression.DiscoveryService;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.WornItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class WornDiscoveries {
    public static final String KEY_PREFIX = CelestialSkillTree.MODID + ":worn/";
    private static final int CHECK_PERIOD_TICKS = 40;

    private WornDiscoveries() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && player.tickCount % CHECK_PERIOD_TICKS == 0) {
            SkillTreeManager.graph().ifPresent(graph -> revealWorn(player, DiscoveryService.keys(graph)));
        }
    }

    private static void revealWorn(ServerPlayer player, Set<String> keys) {
        Set<String> known = ModAttachments.state(player).discoveries();
        List<String> pending = keys.stream().filter(key -> key.startsWith(KEY_PREFIX) && !known.contains(key)).toList();
        if (pending.isEmpty()) {
            return;
        }
        Set<String> worn = wornKeys(player);
        pending.stream().filter(worn::contains).forEach(key -> Discoveries.reveal(player, key));
    }

    private static Set<String> wornKeys(ServerPlayer player) {
        List<ItemStack> stacks = new ArrayList<>(WornItems.inExtraSlots(player));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            stacks.add(player.getItemBySlot(slot));
        }
        return stacks.stream().filter(stack -> !stack.isEmpty()).map(WornDiscoveries::keyOf).collect(Collectors.toSet());
    }

    private static String keyOf(ItemStack stack) {
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return KEY_PREFIX + item.getNamespace() + "/" + item.getPath();
    }
}
