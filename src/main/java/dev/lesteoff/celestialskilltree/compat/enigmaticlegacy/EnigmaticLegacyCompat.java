package dev.lesteoff.celestialskilltree.compat.enigmaticlegacy;

import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.compat.OptionalEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.EffectEngine;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import dev.lesteoff.celestialskilltree.progression.RespecService;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.PersistedPlayerData;
import dev.lesteoff.celestialskilltree.registry.WornItems;
import dev.lesteoff.celestialskilltree.server.ComponentXpWallet;
import dev.lesteoff.celestialskilltree.server.SkillService;
import dev.lesteoff.celestialskilltree.server.XpWallets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Set;

public final class EnigmaticLegacyCompat {
    public static final String MOD_ID = "enigmaticlegacy";
    private static final ResourceLocation CURSED_RING = new ResourceLocation(MOD_ID, "cursed_ring");
    private static final Set<ResourceLocation> XP_SCROLLS = Set.of(new ResourceLocation(MOD_ID, "xp_scroll"));
    private static final String XP_STORED = "XPStored";
    private static final String RING_POINTS_KEY = "celestialskilltree_cursed_ring_points";
    private static final int CHECK_PERIOD_TICKS = 20;

    private EnigmaticLegacyCompat() {
    }

    public static void register() {
        XpWallets.register(new ComponentXpWallet(MOD_ID, XP_SCROLLS, XP_STORED, Math::toIntExact));
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, TickEvent.PlayerTickEvent.class,
                event -> OptionalEvents.guard(MOD_ID, () -> onPlayerTick(event)));
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && player.tickCount % CHECK_PERIOD_TICKS == 0) {
            settleRingPoints(player);
        }
    }

    private static void settleRingPoints(ServerPlayer player) {
        int lent = PersistedPlayerData.read(player).getInt(RING_POINTS_KEY);
        boolean wearsRing = WornItems.inExtraSlots(player).stream().anyMatch(stack -> isItem(stack, CURSED_RING));
        if (wearsRing == (lent > 0)) {
            return;
        }
        int nowLent = wearsRing ? lend(player) : takeBack(player, lent);
        if (nowLent == lent) {
            return;
        }
        PersistedPlayerData.update(player, persisted -> persisted.putInt(RING_POINTS_KEY, nowLent));
        SkillService.sendState(player);
    }

    private static int lend(ServerPlayer player) {
        int points = ServerConfig.CURSED_RING_POINTS.get();
        boolean lent = points > 0
                && LedgerService.grant(ModAttachments.state(player), points, ServerConfig.POINT_LIMIT.get(), false).ok();
        if (lent) {
            SkillEvents.post(new SkillEvents.PointsGranted(player, points, SkillEvents.GrantSource.INTEGRATION));
            player.sendSystemMessage(Component.translatable("message.celestialskilltree.cursed_ring.lent", points)
                    .withStyle(ChatFormatting.DARK_PURPLE));
        }
        return lent ? points : 0;
    }

    private static int takeBack(ServerPlayer player, int lent) {
        PlayerSkillState state = ModAttachments.state(player);
        if (state.availablePoints() < lent) {
            RespecService.Preview reset = RespecService.resetAll(state);
            EffectEngine.refresh(player);
            SkillEvents.post(new SkillEvents.BuildReset(player, reset.removed(), reset.refund()));
        }
        int taken = Math.min(lent, state.availablePoints());
        LedgerService.grant(state, -taken, ServerConfig.POINT_LIMIT.get(), true);
        SkillEvents.post(new SkillEvents.PointsGranted(player, -taken, SkillEvents.GrantSource.INTEGRATION));
        player.sendSystemMessage(Component.translatable("message.celestialskilltree.cursed_ring.taken", lent)
                .withStyle(ChatFormatting.DARK_PURPLE));
        return 0;
    }

    private static boolean isItem(ItemStack stack, ResourceLocation id) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id);
    }
}
