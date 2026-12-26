package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulRules;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import dev.lesteoff.celestialskilltree.server.ClassRequests;
import dev.lesteoff.celestialskilltree.server.SkillRequests;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

public final class SoulRequests {
    private static final int FORMATTING_MARK = '§';

    private SoulRequests() {
    }

    public static void onSummon(SoulPayloads.Summon message, IPayloadContext context) {
        sender(context).ifPresent(Allies::summon);
    }

    public static void onOrder(SoulPayloads.Order message, IPayloadContext context) {
        sender(context).ifPresent(AllyOrders::order);
    }

    public static void onCycleMode(SoulPayloads.CycleMode message, IPayloadContext context) {
        sender(context).ifPresent(AllyOrders::cycleMode);
    }

    public static void onAbility(SoulPayloads.UseAbility message, IPayloadContext context) {
        sender(context).ifPresent(AllyAbilities::command);
    }

    public static void onChooseAttack(SoulPayloads.ChooseAttack message, IPayloadContext context) {
        sender(context).ifPresent(player -> AllyAbilities.choose(player, message.species(), message.attack()));
    }

    public static void onRaise(SoulPayloads.Raise message, IPayloadContext context) {
        sender(context).ifPresent(SoulMarks::mark);
    }

    public static void onSelect(SoulPayloads.SelectSoul message, IPayloadContext context) {
        sender(context).ifPresent(player -> select(player, message.species()));
    }

    public static void onColor(SoulPayloads.SetSoulColor message, IPayloadContext context) {
        sender(context).ifPresent(player -> color(player, message.rgb()));
    }

    public static void onName(SoulPayloads.NameSoul message, IPayloadContext context) {
        sender(context).ifPresent(player -> name(player, message.species(), message.name()));
    }

    public static void onApprove(SoulPayloads.ApproveSoul message, IPayloadContext context) {
        sender(context).ifPresent(player -> approve(player, message.species()));
    }

    public static void select(ServerPlayer player, String species) {
        boolean serves = SoulSpecies.type(species).filter(type -> SoulSpecies.eligible(player.serverLevel(), type)).isPresent();
        if (serves) {
            ModAttachments.souls(player).select(species);
            SoulSyncs.send(player);
        }
    }

    public static void color(ServerPlayer player, int rgb) {
        SoulBook book = ModAttachments.souls(player);
        book.color(rgb);
        Allies.of(player).forEach(ally -> PacketDistributor.sendToPlayersTrackingEntity(ally, Allies.look(ally, player)));
        SoulSyncs.send(player);
    }

    public static void name(ServerPlayer player, String species, String requested) {
        SoulBook book = ModAttachments.souls(player);
        SoulRules rules = ServerConfig.soulRules();
        boolean knighted = book.soul(species).filter(soul -> rules.canName(soul.level())).isPresent();
        if (!knighted) {
            return;
        }
        String name = cleaned(requested);
        book.rename(species, name);
        Allies.of(player).stream().filter(ally -> Allies.markOf(ally).species().equals(species)).forEach(ally -> label(ally, name));
        SoulSyncs.send(player);
    }

    public static void approve(ServerPlayer player, String species) {
        SoulBook book = ModAttachments.souls(player);
        SoulRules rules = ServerConfig.soulRules();
        Optional<ItemStack> fragment = player.getInventory().items.stream().filter(stack -> stack.is(ModItems.STAR_FRAGMENT.get())).findFirst();
        if (fragment.isEmpty() || !book.approve(species, rules)) {
            return;
        }
        fragment.get().shrink(1);
        book.soul(species).ifPresent(soul -> SoulProgress.drawNode(player, species, rules.gradeOf(soul.level())));
        SoulSyncs.send(player);
    }

    private static String cleaned(String requested) {
        StringBuilder kept = new StringBuilder();
        requested.codePoints().filter(point -> point != FORMATTING_MARK && !Character.isISOControl(point)).forEach(kept::appendCodePoint);
        String trimmed = kept.toString().trim();
        return trimmed.codePointCount(0, trimmed.length()) <= SoulPayloads.NameSoul.MAX_LENGTH ? trimmed
                : trimmed.substring(0, trimmed.offsetByCodePoints(0, SoulPayloads.NameSoul.MAX_LENGTH));
    }

    private static void label(Mob ally, String name) {
        ally.setCustomName(name.isEmpty() ? null : Component.literal(name));
        ally.setCustomNameVisible(!name.isEmpty());
    }

    private static Optional<ServerPlayer> sender(IPayloadContext context) {
        return context.player() instanceof ServerPlayer player && ClassRequests.isSummoner(player) && SkillRequests.withinRateLimit(player)
                ? Optional.of(player) : Optional.empty();
    }
}
