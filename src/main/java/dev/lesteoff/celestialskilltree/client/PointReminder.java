package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class PointReminder {
    private static final int NEVER = -1;
    private static int remindedAtPurchase = NEVER;

    private PointReminder() {
    }

    static void tick(Minecraft minecraft) {
        if (minecraft.player == null || minecraft.screen != null || !ClientSkillState.ready() || !ClientConfig.POINT_REMINDER.get()) {
            return;
        }
        PlayerSkillState state = ClientSkillState.state().orElseThrow();
        if (state.purchasedPoints() == remindedAtPurchase || !canBuyPoint(state, ClientSkillState.economy(), ClientSkillState.xpBalance())) {
            return;
        }
        remindedAtPurchase = state.purchasedPoints();
        minecraft.player.displayClientMessage(Component.translatable("message.celestialskilltree.point_reminder",
                ClientSetup.OPEN_KEY.getTranslatedKeyMessage()).withStyle(ChatFormatting.AQUA), true);
    }

    static boolean canBuyPoint(PlayerSkillState state, Payloads.Economy economy, long xpBalance) {
        return economy.xpPurchaseEnabled() && state.totalPoints() < economy.pointLimit() && xpBalance >= economy.nextPointCost();
    }

    static void forget() {
        remindedAtPurchase = NEVER;
    }
}
