package dev.lesteoff.celestialskilltree.client.summon;

import com.mojang.blaze3d.platform.InputConstants;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.ClientRequests;
import dev.lesteoff.celestialskilltree.client.ClientSetup;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSpecies;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class SoulWheel {
    public enum Reason { RECHARGING, NO_ROOM }

    public record Refusal(Reason reason, long at) {
    }

    private static final long LONG_AGO = Long.MIN_VALUE / 2;
    private static final long REFUSAL_MILLIS = 1500;
    private static final SoulHold HOLD = new SoulHold();
    private static final NewSouls NEW_SOULS = new NewSouls();
    private static long presentedAt = LONG_AGO;
    private static final SoulChoice CHOICE = new SoulChoice();
    private static Optional<Refusal> refusal = Optional.empty();
    private static long struckAt = LONG_AGO;
    private static long furyAt = LONG_AGO;
    private static long orderedAt = LONG_AGO;
    private static long turnedAt = LONG_AGO;

    private SoulWheel() {
    }

    public static void tick(KeyMapping summonKey, boolean summoner) {
        boolean tapped = false;
        while (summonKey.consumeClick()) {
            tapped = true;
        }
        if (!summoner || souls().isEmpty()) {
            cancel();
            return;
        }
        long now = Util.getMillis();
        boolean down = summonKey.isDown();
        if (!HOLD.down() && (down || tapped)) {
            press(now);
        }
        if (!HOLD.down()) {
            NEW_SOULS.next(now, AriseScene.active()).ifPresent(species -> {
                CHOICE.choose(species, now);
                presentedAt = now;
            });
        }
        if (!down && HOLD.release()) {
            current().ifPresent(species -> summon(species, now));
        }
        HOLD.tick(now);
        if (HOLD.open()) {
            letGoOfTheMouse();
        }
        sendChoice(now, !HOLD.down());
    }

    private static void press(long now) {
        HOLD.press(now);
        presentedAt = LONG_AGO;
    }

    private static void sendChoice(long now, boolean atOnce) {
        CHOICE.due(now, atOnce).ifPresent(species -> ClientRequests.send(new SoulPayloads.SelectSoul(species)));
    }

    private static void summon(String species, long now) {
        Optional<Reason> reason = obstacle(species);
        refusal = reason.map(known -> new Refusal(known, now));
        if (reason.isEmpty()) {
            if (!Optional.of(species).equals(selected())) {
                CHOICE.choose(species, now);
            }
            sendChoice(now, true);
            ClientRequests.send(new SoulPayloads.Summon());
        }
    }

    private static Optional<Reason> obstacle(String species) {
        if (ClientSouls.cooldownSeconds(species) > 0) {
            return Optional.of(Reason.RECHARGING);
        }
        boolean boss = SoulSpecies.type(species).filter(SoulSpecies::isBoss).isPresent();
        int cap = (int) Minecraft.getInstance().player.getAttributeValue(ModAttributes.SUMMON_CAP);
        return ClientSouls.rules().filter(rules -> rules.slotsFor(boss) > cap).map(rules -> Reason.NO_ROOM);
    }

    private static void letGoOfTheMouse() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.options.keyAttack.setDown(false);
        if (!minecraft.player.isUsingItem()) {
            minecraft.options.keyUse.setDown(false);
        }
    }

    private static boolean holding() {
        if (Minecraft.getInstance().screen != null) {
            return false;
        }
        if (!HOLD.down() && ClientSetup.SUMMON_KEY.isDown() && ClientSetup.isSummoner(Minecraft.getInstance().player) && !souls().isEmpty()) {
            press(Util.getMillis());
        }
        return HOLD.down();
    }

    private static void interact() {
        if (!HOLD.open()) {
            letGoOfTheMouse();
        }
        HOLD.interact();
    }

    @SubscribeEvent
    public static void click(InputEvent.MouseButton.Pre event) {
        boolean command = event.getButton() == InputConstants.MOUSE_BUTTON_LEFT || event.getButton() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (!command || event.getAction() != InputConstants.PRESS || !holding()) {
            return;
        }
        interact();
        if (event.getButton() == InputConstants.MOUSE_BUTTON_LEFT) {
            struckAt = Util.getMillis();
            if (ClientSouls.abilities().stream().anyMatch(ability -> ability.readyAt() <= ClientSouls.gameTime())) {
                furyAt = struckAt;
            }
            ClientRequests.send(new SoulPayloads.UseAbility());
        } else {
            orderedAt = Util.getMillis();
            ClientRequests.send(new SoulPayloads.CycleMode());
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        if (event.getScrollDeltaY() == 0 || !holding()) {
            return;
        }
        interact();
        neighbor(event.getScrollDeltaY() > 0 ? -1 : 1).ifPresent(next -> {
            turnedAt = Util.getMillis();
            CHOICE.choose(next, turnedAt);
        });
        event.setCanceled(true);
    }

    public static void cancel() {
        HOLD.cancel();
        presentedAt = LONG_AGO;
    }

    static void learned(Set<String> before, Set<String> after) {
        NEW_SOULS.learned(before, after, Util.getMillis());
    }

    public static void landed() {
        NEW_SOULS.landed();
    }

    static void reset() {
        cancel();
        NEW_SOULS.clear();
        CHOICE.clear();
        refusal = Optional.empty();
    }

    public static boolean presenting() {
        return Util.getMillis() - presentedAt < NewSouls.SHOWN_MILLIS;
    }

    public static long presentedAt() {
        return presentedAt;
    }

    public static boolean pressed() {
        return HOLD.down();
    }

    public static boolean open() {
        return HOLD.open();
    }

    public static Optional<Refusal> refusal() {
        return refusal.filter(known -> Util.getMillis() - known.at() < REFUSAL_MILLIS);
    }

    public static long struckAt() {
        return struckAt;
    }

    public static long furyAt() {
        return furyAt;
    }

    public static long orderedAt() {
        return orderedAt;
    }

    public static long turnedAt() {
        return turnedAt;
    }

    public static Optional<String> neighbor(int step) {
        List<String> souls = souls();
        return souls.size() < 2 ? Optional.empty()
                : current().map(species -> souls.get(Math.floorMod(souls.indexOf(species) + step, souls.size())));
    }

    public static Optional<String> current() {
        List<String> souls = souls();
        return CHOICE.current(selected()).filter(souls::contains).or(() -> souls.stream().findFirst());
    }

    private static Optional<String> selected() {
        return ClientSouls.book().flatMap(SoulBook::selected);
    }

    public static List<String> souls() {
        return ClientSouls.book().map(book -> book.souls().keySet().stream().filter(species -> SoulSpecies.type(species).isPresent()).toList())
                .orElse(List.of());
    }
}
