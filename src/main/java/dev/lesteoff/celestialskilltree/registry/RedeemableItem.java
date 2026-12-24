package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.effects.BossRewards;
import dev.lesteoff.celestialskilltree.progression.LedgerService;
import dev.lesteoff.celestialskilltree.progression.RejectReason;
import dev.lesteoff.celestialskilltree.server.SkillService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.function.IntFunction;

abstract class RedeemableItem extends Item {
    RedeemableItem(Properties properties) {
        super(properties);
    }

    @Override
    public final InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer && !(BossRewards.isRealPlayer(player) && redeemBy(serverPlayer, stack))) {
            return InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    protected abstract boolean redeemBy(ServerPlayer player, ItemStack stack);

    static boolean grantPoints(ServerPlayer player, ItemStack stack, int items, int points, float pitch,
                               IntFunction<MutableComponent> message) {
        LedgerService.Result result = LedgerService.grant(ModAttachments.state(player), points, ServerConfig.POINT_LIMIT.get(), false);
        if (!result.ok()) {
            RejectReason reason = result.reason().filter(why -> why != RejectReason.OVER_LIMIT_NEEDS_OVERRIDE)
                    .orElse(RejectReason.POINT_LIMIT_REACHED);
            player.displayClientMessage(Component.translatable(reason.translationKey()).withStyle(ChatFormatting.RED), true);
            return false;
        }
        stack.consume(items, player);
        SkillEvents.post(new SkillEvents.PointsGranted(player, points, SkillEvents.GrantSource.ITEM));
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, pitch);
        player.displayClientMessage(message.apply(result.available()).withStyle(ChatFormatting.AQUA), true);
        SkillService.sendState(player);
        return true;
    }
}
