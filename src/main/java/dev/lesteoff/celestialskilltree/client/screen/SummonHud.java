package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.client.ClientSetup;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.client.summon.SoulWheel;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class SummonHud {
    private static final String TEXTS = "hud.celestialskilltree.summoner.";
    private static final int KEY_GAP = 4;
    private static final int NAME_ABOVE = 29;
    private static final int KEY_ABOVE = 18;
    private static final int WORDS_ABOVE = 15;
    private static final int RIPPLE_MILLIS = 700;
    private static final int SHAKE_MILLIS = 320;
    private static final int PRESS_MILLIS = 320;
    private static final int NEW_SOUL_MILLIS = 1700;
    private static final Glide OPEN = new Glide(0, 240);
    private static final Glide HELP = new Glide(0, 240);
    private static long splashedAt = Ink.LONG_AGO;

    private record Line(Optional<KeyMapping> key, KeyCaps.State state, Component words, int color) {
    }

    private SummonHud() {
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.screen != null || !ClientSetup.isSummoner(minecraft.player)
                || ClientSouls.book().isEmpty() || ClientSouls.rules().isEmpty()) {
            return;
        }
        SoulPortraits.work(1);
        MarkHud.render(graphics, minecraft);
        SummonLayout at = SummonLayout.of(graphics.guiWidth(), graphics.guiHeight());
        SoulWheel.current().ifPresentOrElse(species -> army(graphics, minecraft.font, at, species), () -> empty(graphics, minecraft.font, at));
    }

    static void splash() {
        splashedAt = Util.getMillis();
    }

    private static void army(GuiGraphics graphics, Font font, SummonLayout at, String species) {
        OPEN.send(SoulWheel.open() || SoulWheel.presenting() ? 1 : 0);
        HELP.send(SoulWheel.open() ? 1 : 0);
        double open = OPEN.value();
        double helped = HELP.value();
        if (AllyList.refresh(at.small())) {
            splash();
        }
        SoulRing.turnTo(species);
        Ink.faded(graphics, 1 - Ink.step(0, 0.5, helped), () -> AllyList.draw(graphics, font, at));
        Ink.faded(graphics, Ink.step(0.5, 1, helped), () -> help(graphics, font, at));
        pool(graphics, at, species, open);
        SoulRing.draw(graphics, at, open);
        words(graphics, font, at, species, open);
        AllyList.drops(graphics, at);
        SoulFlight.draw(graphics, at);
    }

    private static void empty(GuiGraphics graphics, Font font, SummonLayout at) {
        SoulPool.draw(graphics, at.closed(), at.poolX(), at.poolY(), at.closed().width(), at.closed().halfHeight(), ClientSouls.tint());
        SoulPool.fumes(graphics, at.poolX(), at.poolY(), at.closed().width(), 5, ClientSouls.tint());
        Ink.brush(graphics, at.textLeft() - 10, at.bottom() - 31, at.width() - at.textLeft() + 10, 28, 0.5, 1);
        graphics.drawString(font, Component.translatable(TEXTS + "no_soul"), at.textLeft(), at.bottom() - NAME_ABOVE, Ink.PALE, true);
        line(graphics, font, at, at.textLeft(), new Line(Optional.of(ClientSetup.SOULS_KEY), KeyCaps.State.READY, Component.translatable(TEXTS + "bestiary"), Ink.DIM));
    }

    private static void pool(GuiGraphics graphics, SummonLayout at, String species, double open) {
        int soul = ClientSouls.tint();
        double width = Mth.lerp(open, at.closed().width(), at.opened().width());
        double halfHeight = Mth.lerp(open, at.closed().halfHeight(), at.opened().halfHeight());
        double centerY = at.poolY() - open * (at.small() ? 2 : 3);
        double ripple = Math.min(Ink.since(splashedAt, RIPPLE_MILLIS, 0),
                ClientSouls.cooldownSeconds(species) > 0 ? 1 : ClientSouls.millisSinceReady(species) / RIPPLE_MILLIS);
        SoulPool.draw(graphics, open > 0.5 ? at.opened() : at.closed(), at.poolX(), centerY, width, halfHeight, soul);
        SoulPool.ripple(graphics, at.poolX(), centerY, width, halfHeight, ripple, soul);
        SoulPool.fumes(graphics, at.poolX(), centerY, width, at.small() ? 6 : 10, soul);
    }

    private static void words(GuiGraphics graphics, Font font, SummonLayout at, String species, double open) {
        int left = (int) Math.round(at.textLeft() + at.shift() * open);
        Ink.brush(graphics, left - 10, at.bottom() - 32, at.width() - left + 10, 30, 0.5, 1);
        Component name = ClientSouls.book().flatMap(book -> book.soul(species)).map(soul -> SoulLook.name(species, soul)).orElseGet(() -> SoulLook.name(species));
        double settled = SoulRing.settled();
        Ink.faded(graphics, 0.25 + settled * 0.75, () -> graphics.drawString(font, GuiText.fitted(font, name, at.right() - left),
                left + (int) Math.round((1 - settled) * 7 * SoulRing.direction()), at.bottom() - NAME_ABOVE, Ink.PALE, true));
        Ink.faded(graphics, Math.abs(open * 2 - 1), () -> line(graphics, font, at, left, lineFor(species, open > 0.5)));
    }

    private static Line lineFor(String species, boolean opened) {
        long wait = ClientSouls.cooldownSeconds(species);
        Optional<SoulWheel.Refusal> refusal = SoulWheel.refusal();
        Optional<KeyMapping> summonKey = opened ? Optional.empty() : Optional.of(ClientSetup.SUMMON_KEY);
        if (wait > 0) {
            return new Line(summonKey, KeyCaps.State.SPENT, Component.translatable(TEXTS + "returns", wait), refusal.isPresent() ? Ink.RED : Ink.WAITING);
        }
        KeyCaps.State pressed = SoulWheel.pressed() ? KeyCaps.State.DOWN : KeyCaps.State.READY;
        if (refusal.filter(known -> known.reason() == SoulWheel.Reason.NO_ROOM).isPresent()) {
            int cap = (int) Minecraft.getInstance().player.getAttributeValue(ModAttributes.SUMMON_CAP);
            return new Line(summonKey, pressed, Component.translatable(TEXTS + "no_room", cap), Ink.RED);
        }
        if (opened && SoulWheel.presenting() && Util.getMillis() - SoulWheel.presentedAt() < NEW_SOUL_MILLIS) {
            return new Line(Optional.empty(), KeyCaps.State.READY, Component.translatable(TEXTS + "new_soul"), Ink.PALE);
        }
        return opened ? new Line(Optional.of(ClientSetup.SOULS_KEY), KeyCaps.State.READY, Component.translatable(TEXTS + "bestiary"), Ink.DIM)
                : new Line(summonKey, pressed, Component.translatable(TEXTS + "summon"), Ink.DIM);
    }

    private static void line(GuiGraphics graphics, Font font, SummonLayout at, int left, Line line) {
        Optional<String> key = line.key().flatMap(known -> KeyCaps.label(font, known));
        if (line.key().isPresent() && key.isEmpty() && line.color() == Ink.DIM) {
            return;
        }
        int lead = key.map(label -> KeyCaps.draw(graphics, font, label, left, at.bottom() - KEY_ABOVE, line.state()) + KEY_GAP).orElse(0);
        double shake = SoulWheel.refusal().map(refusal -> Ink.since(refusal.at(), SHAKE_MILLIS, 0)).orElse(1.0);
        int sway = (int) Math.round(Math.sin(shake * Math.PI * 5) * 2 * (1 - shake));
        graphics.drawString(font, GuiText.fitted(font, line.words(), at.right() - left - lead), left + lead + sway, at.bottom() - WORDS_ABOVE, line.color(), true);
    }

    private static void help(GuiGraphics graphics, Font font, SummonLayout at) {
        List<SoulPayloads.AbilityState> abilities = ClientSouls.abilities();
        long rest = ClientSouls.secondsLeft(abilities.stream().mapToLong(SoulPayloads.AbilityState::readyAt).min().orElse(0) - ClientSouls.gameTime());
        String mode = ClientSouls.book().orElseThrow().mode().name().toLowerCase(Locale.ROOT);
        helpLine(graphics, font, at, 0, MouseIcon.Part.WHEEL, SoulWheel.turnedAt(), Component.translatable(TEXTS + "swap"), Ink.PALE);
        helpLine(graphics, font, at, 1, MouseIcon.Part.LEFT, SoulWheel.struckAt(),
                rest > 0 ? Component.translatable(TEXTS + "strike_wait", rest) : Component.translatable(TEXTS + "strike"),
                rest > 0 ? Ink.WAITING : abilities.isEmpty() ? Ink.DIM : Ink.PALE);
        helpLine(graphics, font, at, 2, MouseIcon.Part.RIGHT, SoulWheel.orderedAt(), Component.translatable(TEXTS + "order." + mode), Ink.PALE);
    }

    private static void helpLine(GuiGraphics graphics, Font font, SummonLayout at, int index, MouseIcon.Part part, long pressedAt, Component words, int color) {
        int left = at.helpLeft();
        int top = at.helpTop() + index * at.helpPitch();
        double struck = 1 - Ink.since(pressedAt, PRESS_MILLIS, 0);
        Ink.brush(graphics, left - 12, top - 1, at.width() - left + 12, 16, 0.55, 1);
        MouseIcon.draw(graphics, part, left, top, struck, ClientSouls.tint());
        int wordsLeft = left + MouseIcon.WIDTH + 5;
        graphics.drawString(font, GuiText.fitted(font, words, at.right() - wordsLeft), wordsLeft + (int) Math.round(struck * 2), top + 3, color, true);
    }

    static void sprite(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height) {
        RenderSystem.enableBlend();
        graphics.blitSprite(sprite, x, y, width, height);
        RenderSystem.disableBlend();
    }
}
