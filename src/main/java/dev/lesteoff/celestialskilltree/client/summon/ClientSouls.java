package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulRules;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

public final class ClientSouls {
    private static final long REVEALED_LONG_AGO = Long.MIN_VALUE / 2;
    private static final int NO_OWNER = -1;
    private static final Map<Integer, SoulPayloads.AllyLook> ALLY_LOOKS = new HashMap<>();
    private static final Map<String, CooldownSpan> COOLDOWNS = new HashMap<>();
    private static SoulBook book;
    private static SoulRules rules;
    private static int usedSlots;
    private static SoulPayloads.ExtractionPrompt prompt = SoulPayloads.ExtractionPrompt.NONE;
    private static SoulPayloads.AllyFocus focus = SoulPayloads.AllyFocus.NONE;
    private static SoulPayloads.AbilityBar abilities = SoulPayloads.AbilityBar.NONE;

    private ClientSouls() {
    }

    public static SoulPayloads.ExtractionPrompt prompt() {
        return prompt;
    }

    public static void onPrompt(SoulPayloads.ExtractionPrompt received) {
        prompt = received;
    }

    public static List<SoulPayloads.AbilityState> abilities() {
        return abilities.abilities();
    }

    public static void onAbilities(SoulPayloads.AbilityBar received) {
        abilities = received;
    }

    public static SoulPayloads.AllyFocus focus() {
        return focus;
    }

    public static void onFocus(SoulPayloads.AllyFocus received) {
        focus = received;
    }

    public static OptionalInt allyColor(int entityId) {
        SoulPayloads.AllyLook look = ALLY_LOOKS.get(entityId);
        return look == null ? OptionalInt.empty() : OptionalInt.of(look.color());
    }

    public static Optional<SoulPayloads.AllyLook> allyLook(int entityId) {
        return Optional.ofNullable(ALLY_LOOKS.get(entityId));
    }

    public static Collection<SoulPayloads.AllyLook> allyLooks() {
        return List.copyOf(ALLY_LOOKS.values());
    }

    public static void onAllyLook(SoulPayloads.AllyLook look) {
        ALLY_LOOKS.put(look.entityId(), look);
        SummonReveal.onAllyLook(look);
    }

    public static void forgetAlly(int entityId) {
        ALLY_LOOKS.remove(entityId);
    }

    public static Optional<SoulBook> book() {
        return Optional.ofNullable(book);
    }

    public static Optional<SoulRules> rules() {
        return Optional.ofNullable(rules);
    }

    public static int usedSlots() {
        return usedSlots;
    }

    public static void onSync(SoulPayloads.SoulSync sync) {
        book = sync.book();
        rules = sync.rules();
        usedSlots = sync.usedSlots();
        long now = gameTime();
        book.souls().forEach((species, soul) -> {
            CooldownSpan known = COOLDOWNS.get(species);
            if (soul.cooldownUntil() > now && (known == null || known.until() != soul.cooldownUntil())) {
                COOLDOWNS.put(species, new CooldownSpan(soul.cooldownUntil(), soul.cooldownUntil() - now));
            }
        });
    }

    public static double cooldownLeft(String species) {
        CooldownSpan span = COOLDOWNS.get(species);
        long left = span == null ? 0 : span.until() - gameTime();
        return left <= 0 ? 0 : Math.min(1, left / (double) span.length());
    }

    public static long cooldownSeconds(String species) {
        return secondsLeft(book().flatMap(known -> known.soul(species)).map(soul -> soul.cooldownUntil() - gameTime()).orElse(0L));
    }

    public static long secondsLeft(long ticks) {
        return ticks <= 0 ? 0 : (ticks + SharedConstants.TICKS_PER_SECOND - 1) / SharedConstants.TICKS_PER_SECOND;
    }

    public static long gameTime() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? 0 : minecraft.level.getGameTime();
    }

    private record CooldownSpan(long until, long length) {
    }

    public static void reset() {
        book = null;
        rules = null;
        usedSlots = 0;
        prompt = SoulPayloads.ExtractionPrompt.NONE;
        focus = SoulPayloads.AllyFocus.NONE;
        abilities = SoulPayloads.AbilityBar.NONE;
        ALLY_LOOKS.clear();
        COOLDOWNS.clear();
        SummonReveal.reset();
    }

    public static void preview(int entityId, int color, Runnable draw) {
        ALLY_LOOKS.put(entityId, new SoulPayloads.AllyLook(entityId, color, REVEALED_LONG_AGO, NO_OWNER, false));
        try {
            draw.run();
        } finally {
            ALLY_LOOKS.remove(entityId);
        }
    }
}
