package dev.lesteoff.celestialskilltree.server;

import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.registry.WornItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;
import java.util.function.LongFunction;

public final class ComponentXpWallet implements XpWallets.Wallet {
    private final String integration;
    private final Set<ResourceLocation> items;
    private final String nbtKey;
    private final LongFunction<Number> boxing;

    public ComponentXpWallet(String integration, Set<ResourceLocation> items, String nbtKey, LongFunction<Number> boxing) {
        this.integration = integration;
        this.items = items;
        this.nbtKey = nbtKey;
        this.boxing = boxing;
    }

    @Override
    public long stored(ServerPlayer player) {
        return OptionalEvents.guarded(integration, 0L, () -> holders(player).stream().mapToLong(this::storedIn).sum());
    }

    @Override
    public long take(ServerPlayer player, long amount) {
        return OptionalEvents.guarded(integration, 0L, () -> takeFrom(holders(player), amount));
    }

    private long takeFrom(List<ItemStack> holders, long amount) {
        long missing = amount;
        for (ItemStack holder : holders) {
            long stored = storedIn(holder);
            long paid = Math.min(missing, stored);
            store(holder, stored - paid);
            missing -= paid;
        }
        return amount - missing;
    }

    private List<ItemStack> holders(ServerPlayer player) {
        return WornItems.carriedBy(player).stream()
                .filter(stack -> items.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()))).toList();
    }

    private long storedIn(ItemStack holder) {
        CompoundTag tag = holder.getTag();
        return tag == null ? 0 : Math.max(0, tag.getLong(nbtKey));
    }

    private void store(ItemStack holder, long value) {
        Number boxed = boxing.apply(value);
        if (boxed instanceof Integer whole) {
            holder.getOrCreateTag().putInt(nbtKey, whole);
        } else {
            holder.getOrCreateTag().putLong(nbtKey, boxed.longValue());
        }
    }
}
