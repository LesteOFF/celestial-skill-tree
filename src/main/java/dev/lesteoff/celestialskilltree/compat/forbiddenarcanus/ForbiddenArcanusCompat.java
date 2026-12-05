package dev.lesteoff.celestialskilltree.compat.forbiddenarcanus;

import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.compat.Reflection;
import dev.lesteoff.celestialskilltree.registry.WornItems;
import dev.lesteoff.celestialskilltree.server.XpWallets;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class ForbiddenArcanusCompat {
    public static final String MOD_ID = "forbidden_arcanus";
    private static final ResourceLocation XPETRIFIED_ORB = new ResourceLocation(MOD_ID, "xpetrified_orb");
    private static final String ITEM_CONFIG = "com.stal111.forbidden_arcanus.core.config.ItemConfig";
    private static final String ORB_EXPERIENCE = "XPETRIFIED_ORB_EXPERIENCE_POINTS";

    private ForbiddenArcanusCompat() {
    }

    public static void register() {
        Reflection.requireTypes(ITEM_CONFIG);
        XpWallets.register(new OrbWallet());
    }

    private static final class OrbWallet implements XpWallets.Wallet {
        @Override
        public long stored(ServerPlayer player) {
            return OptionalEvents.guarded(MOD_ID, 0L, () -> orbs(player).stream().mapToLong(orb -> orbXp() * orb.getCount()).sum());
        }

        @Override
        public long take(ServerPlayer player, long amount) {
            return OptionalEvents.guarded(MOD_ID, 0L, () -> breakOrbs(player, amount));
        }

        private long breakOrbs(ServerPlayer player, long amount) {
            long released = 0;
            for (ItemStack orb : orbs(player)) {
                while (released < amount && !orb.isEmpty() && orbXp() > 0) {
                    released += orbXp();
                    orb.shrink(1);
                }
            }
            return released;
        }

        private List<ItemStack> orbs(ServerPlayer player) {
            return WornItems.carriedBy(player).stream()
                    .filter(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(XPETRIFIED_ORB)).toList();
        }

        private long orbXp() {
            return ((ForgeConfigSpec.IntValue) Reflection.staticField(ITEM_CONFIG, ORB_EXPERIENCE)).get();
        }
    }
}
