package dev.lesteoff.celestialskilltree.server;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.api.SkillEvents;
import dev.lesteoff.celestialskilltree.compat.astralsorcery.AstralSorceryCompat;
import dev.lesteoff.celestialskilltree.compat.nomansland.NoMansLandCompat;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.data.WorldSkillData;
import dev.lesteoff.celestialskilltree.progression.SkyEvent;
import dev.lesteoff.celestialskilltree.progression.SkyEventSchedule;
import dev.lesteoff.celestialskilltree.progression.WorldClock;
import dev.lesteoff.celestialskilltree.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Stream;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class SkyEvents {
    private static final int CHECK_INTERVAL_TICKS = 20;
    private static final String MESSAGE_PREFIX = "message.celestialskilltree.";
    private static volatile SkyEvent current = SkyEvent.NONE;

    private SkyEvents() {
    }

    public static SkyEvent current() {
        return current;
    }

    public static boolean isEclipse() {
        return current == SkyEvent.ECLIPSE;
    }

    public static boolean darkensDay() {
        return isEclipse() && ServerConfig.ECLIPSE_MONSTERS_SPAWN.get();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % CHECK_INTERVAL_TICKS == 0) {
            update(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        current = evaluate(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        current = SkyEvent.NONE;
    }

    @SubscribeEvent
    public static void onSleep(CanPlayerSleepEvent event) {
        if (isEclipse() && event.getLevel().dimension() == Level.OVERWORLD) {
            event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
            event.getEntity().displayClientMessage(Component.translatable(MESSAGE_PREFIX + "eclipse_no_sleep"), true);
        }
    }

    public static void force(MinecraftServer server, SkyEvent forced) {
        WorldSkillData data = WorldSkillData.of(server);
        long dayTime = server.overworld().getDayTime();
        data.forceEvent(forced, SkyEventSchedule.forcedEnd(forced, data.skyDay(dayTime), dayTime));
        if (forced == SkyEvent.NONE) {
            data.setEclipseDay(SkyEventSchedule.UNSCHEDULED);
            data.setShowerDay(SkyEventSchedule.UNSCHEDULED);
        }
        update(server);
    }

    public static void greet(ServerPlayer player) {
        if (current != SkyEvent.NONE) {
            player.sendSystemMessage(styled(current, "_started"));
        }
    }

    public static Optional<Component> forecast(MinecraftServer server) {
        WorldSkillData data = WorldSkillData.of(server);
        ServerLevel overworld = server.overworld();
        long today = data.skyDay(overworld.getDayTime());
        List<Component> events = Stream.concat(
                forecast(SkyEvent.ECLIPSE, ServerConfig.ECLIPSE_ENABLED.get(), eclipseDay(data, overworld, today), today),
                forecast(SkyEvent.STAR_SHOWER, ServerConfig.STAR_SHOWER_ENABLED.get(), showerDay(data, overworld, today), today)).toList();
        return events.isEmpty() ? Optional.empty()
                : Optional.of(Component.translatable(MESSAGE_PREFIX + "forecast", ComponentUtils.formatList(events, Component.literal(" · ")))
                        .withStyle(ChatFormatting.AQUA));
    }

    private static Stream<Component> forecast(SkyEvent event, boolean enabled, long scheduledDay, long today) {
        OptionalLong days = enabled ? SkyEventSchedule.daysUntil(scheduledDay, today) : OptionalLong.empty();
        return days.stream().mapToObj(left -> Component.translatable(
                MESSAGE_PREFIX + "forecast." + event.id() + (left == 1 ? ".tomorrow" : ""), left));
    }

    private static void update(MinecraftServer server) {
        setCurrent(server, evaluate(server));
        if (isEclipse()) {
            NoMansLandCompat.endSunDogs(server.overworld());
        }
    }

    private static SkyEvent evaluate(MinecraftServer server) {
        WorldSkillData data = WorldSkillData.of(server);
        ServerLevel overworld = server.overworld();
        long today = data.skyDay(overworld.getDayTime());
        data.endForcedEventAt(WorldClock.moment(today, overworld.getDayTime()));
        boolean eclipses = ServerConfig.ECLIPSE_ENABLED.get();
        boolean showers = ServerConfig.STAR_SHOWER_ENABLED.get();
        if (eclipses && SkyEventSchedule.needsScheduling(data.eclipseDay(), today)) {
            data.setEclipseDay(nextDay(overworld, today, ServerConfig.ECLIPSE_AVERAGE_DAYS.get()));
        }
        if (showers && SkyEventSchedule.needsScheduling(data.showerDay(), today)) {
            data.setShowerDay(nextDay(overworld, today, ServerConfig.STAR_SHOWER_AVERAGE_DAYS.get()));
        }
        SkyEvent natural = SkyEventSchedule.current(eclipses ? eclipseDay(data, overworld, today) : SkyEventSchedule.UNSCHEDULED,
                showers ? showerDay(data, overworld, today) : SkyEventSchedule.UNSCHEDULED, today, overworld.getDayTime());
        return data.forcedEvent() == SkyEvent.NONE ? natural : data.forcedEvent();
    }

    private static long eclipseDay(WorldSkillData data, ServerLevel overworld, long today) {
        if (!ServerConfig.ECLIPSE_FOLLOWS_ASTRAL_SORCERY.get() || !AstralSorceryCompat.isLoaded()) {
            return data.eclipseDay();
        }
        return AstralSorceryCompat.isSolarEclipseDay(overworld) ? today : SkyEventSchedule.UNSCHEDULED;
    }

    private static long showerDay(WorldSkillData data, ServerLevel overworld, long today) {
        if (!ServerConfig.STAR_SHOWER_FOLLOWS_ASTRAL_SORCERY.get() || !AstralSorceryCompat.isLoaded()) {
            return data.showerDay();
        }
        return AstralSorceryCompat.isLunarEclipseDay(overworld) ? today : SkyEventSchedule.UNSCHEDULED;
    }

    private static long nextDay(ServerLevel overworld, long today, int averageDays) {
        return SkyEventSchedule.nextAfter(today, averageDays, overworld.getRandom().nextDouble());
    }

    private static void setCurrent(MinecraftServer server, SkyEvent now) {
        SkyEvent before = current;
        if (now == before) {
            return;
        }
        current = now;
        if (before != SkyEvent.NONE) {
            server.getPlayerList().broadcastSystemMessage(styled(before, "_ended"), false);
        }
        if (now != SkyEvent.NONE) {
            server.getPlayerList().broadcastSystemMessage(styled(now, "_started"), false);
            server.getPlayerList().getPlayers().forEach(player -> player.playNotifySound(startSound(now), SoundSource.AMBIENT, 1f, 1f));
        }
        server.getPlayerList().getPlayers().forEach(SkillService::sendState);
        SkillEvents.post(new SkillEvents.SkyEventChanged(server, before, now));
    }

    private static Component styled(SkyEvent event, String suffix) {
        ChatFormatting color = event == SkyEvent.ECLIPSE ? ChatFormatting.DARK_PURPLE : ChatFormatting.GOLD;
        return Component.translatable(MESSAGE_PREFIX + event.id() + suffix).withStyle(color);
    }

    private static SoundEvent startSound(SkyEvent event) {
        return event == SkyEvent.ECLIPSE ? ModSounds.ECLIPSE_START.get() : ModSounds.STAR_SHOWER_START.get();
    }
}
