package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.client.ClientSetup;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.client.summon.SoulWheel;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulRules;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class SummonHud {
    private static final int MARGIN = 4;
    private static final int SEAL = SoulLook.SEAL;
    private static final int COLUMN_GAP = 6;
    private static final int ICON = 9;
    private static final int ICON_GAP = 2;
    private static final int SECTION_GAP = 8;
    private static final int CHIP_GAP = 4;
    private static final int ATTEMPT = 7;
    private static final int ATTEMPT_GAP = 2;
    private static final int KEY_HEIGHT = KeyCaps.HEIGHT;
    private static final int RAISE_LIFT = 5;
    private static final int TIMER_DROP = 2;
    private static final int SEAL_GAP = 4;
    private static final int ITEM = 16;
    private static final float ITEM_LAYER = 200;
    private static final int MAX_ABILITIES = 4;
    private static final int WHEEL_GAP = 8;
    private static final String SEPARATOR = "·";
    private static long promptExpiresAt;
    private static long promptLength = 1;

    private SummonHud() {
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.screen != null || !ClientSetup.isSummoner(minecraft.player)) {
            return;
        }
        Optional<SoulBook> book = ClientSouls.book();
        Optional<SoulRules> rules = ClientSouls.rules();
        if (book.isEmpty() || rules.isEmpty()) {
            return;
        }
        Font font = minecraft.font;
        int sealLeft = MARGIN;
        int sealTop = graphics.guiHeight() - MARGIN - SEAL;
        Optional<String> selected = book.get().selected().filter(species -> book.get().soul(species).isPresent());
        seal(graphics, minecraft, selected, sealLeft, sealTop);
        int textLeft = sealLeft + SEAL + COLUMN_GAP;
        soulLine(graphics, font, book.get(), rules.get(), selected, textLeft, sealTop + 2);
        armyLine(graphics, font, minecraft, book.get(), textLeft, sealTop + SEAL - KEY_HEIGHT - 1);
        int stackTop = sealTop;
        List<SoulPayloads.AbilityState> abilities = ClientSouls.abilities();
        if (!abilities.isEmpty()) {
            stackTop -= SEAL + SEAL_GAP;
            abilities(graphics, font, abilities, sealLeft, stackTop);
        }
        SoulPayloads.ExtractionPrompt prompt = ClientSouls.prompt();
        long ticksLeft = prompt.expiresAt() - ClientSouls.gameTime();
        if (prompt.open() && ticksLeft > 0) {
            raise(graphics, font, prompt, ticksLeft, sealLeft, stackTop - RAISE_LIFT - KEY_HEIGHT);
        }
    }

    private static void seal(GuiGraphics graphics, Minecraft minecraft, Optional<String> selected, int left, int top) {
        SoulLook.seal(graphics, minecraft, selected, selected.map(ClientSouls::cooldownLeft).orElse(0.0), left, top);
        Font font = minecraft.font;
        long seconds = selected.map(ClientSouls::cooldownSeconds).orElse(0L);
        if (seconds > 0) {
            String label = seconds + "s";
            graphics.drawString(font, label, left + (SEAL - font.width(label)) / 2 + 1, top + (SEAL - font.lineHeight) / 2 + 1, Palette.TEXT, true);
        }
        String summon = KeyCaps.label(font, ClientSetup.SUMMON_KEY);
        KeyCaps.draw(graphics, font, summon, left + SEAL - KeyCaps.width(font, summon) + 2, top + SEAL - KEY_HEIGHT + 2,
                selected.isPresent() && seconds == 0);
    }

    private static void abilities(GuiGraphics graphics, Font font, List<SoulPayloads.AbilityState> abilities, int left, int top) {
        List<SoulPayloads.AbilityState> shown = abilities.subList(0, Math.min(abilities.size(), MAX_ABILITIES));
        int x = left;
        for (SoulPayloads.AbilityState ability : shown) {
            abilitySeal(graphics, font, ability, x, top);
            x += SEAL + SEAL_GAP;
        }
        int textLeft = x - SEAL_GAP + COLUMN_GAP;
        int textTop = top + (SEAL - font.lineHeight) / 2 + 1;
        for (int index = 0; index < shown.size(); index++) {
            if (index > 0) {
                graphics.drawString(font, SEPARATOR, textLeft, textTop, Palette.faint(), true);
                textLeft += font.width(SEPARATOR) + CHIP_GAP;
            }
            Component name = Component.translatable(shown.get(index).name());
            graphics.drawString(font, name, textLeft, textTop, Palette.TEXT, true);
            textLeft += font.width(name) + CHIP_GAP;
            if (shown.get(index).held()) {
                Component held = Component.translatable("hud.celestialskilltree.summoner.ability.mode.held");
                graphics.drawString(font, held, textLeft, textTop, Palette.textDim(), true);
                textLeft += font.width(held) + CHIP_GAP;
            }
        }
    }

    private static void abilitySeal(GuiGraphics graphics, Font font, SoulPayloads.AbilityState ability, int left, int top) {
        long ticksLeft = Math.max(0, ability.readyAt() - ClientSouls.gameTime());
        double shade = Math.min(1, ticksLeft / (double) Math.max(1, ability.cooldownTicks()));
        ItemStack icon = Optional.ofNullable(ResourceLocation.tryParse(ability.icon())).flatMap(BuiltInRegistries.ITEM::getOptional)
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
        SoulLook.sealed(graphics, shade, ITEM_LAYER, left, top, () -> graphics.renderItem(icon, left + (SEAL - ITEM) / 2, top + (SEAL - ITEM) / 2));
        long seconds = ClientSouls.secondsLeft(ticksLeft);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, ITEM_LAYER);
        if (seconds > 0) {
            String label = seconds + "s";
            graphics.drawString(font, label, left + (SEAL - font.width(label)) / 2 + 1, top + (SEAL - font.lineHeight) / 2 + 1, Palette.TEXT, true);
        }
        String key = KeyCaps.label(font, ClientSetup.ABILITY_KEY);
        KeyCaps.draw(graphics, font, key, left + SEAL - KeyCaps.width(font, key) + 2, top + SEAL - KEY_HEIGHT + 2, seconds == 0);
        graphics.pose().popPose();
    }

    private static void soulLine(GuiGraphics graphics, Font font, SoulBook book, SoulRules rules, Optional<String> selected, int left, int top) {
        int textTop = top + (KEY_HEIGHT - font.lineHeight) / 2 + 1;
        boolean wheel = SoulWheel.held() && selected.isPresent();
        int x = wheel ? neighbor(graphics, font, book, -1, left, textTop) : left;
        if (selected.isPresent()) {
            Soul soul = book.soul(selected.get()).orElseThrow();
            Component name = SoulLook.name(selected.get(), soul);
            graphics.drawString(font, name, x, textTop, Palette.TEXT, true);
            x += font.width(name) + CHIP_GAP;
            Component grade = SoulLook.grade(rules, soul);
            graphics.drawString(font, grade, x, textTop, soul.awaitingApproval() ? Palette.VIOLET : Palette.GOLD, true);
            x += font.width(grade) + CHIP_GAP;
        } else {
            Component none = Component.translatable("hud.celestialskilltree.summoner.no_soul");
            graphics.drawString(font, none, x, textTop, Palette.textDim(), true);
            x += font.width(none) + CHIP_GAP;
        }
        if (wheel) {
            neighbor(graphics, font, book, 1, x + WHEEL_GAP - CHIP_GAP, textTop);
        } else {
            KeyCaps.draw(graphics, font, KeyCaps.label(font, ClientSetup.SOULS_KEY), x, top, true);
        }
    }

    private static int neighbor(GuiGraphics graphics, Font font, SoulBook book, int step, int left, int textTop) {
        return SoulWheel.neighbor(step).flatMap(species -> book.soul(species).map(soul -> SoulLook.name(species, soul))).map(name -> {
            graphics.drawString(font, name, left, textTop, Palette.textDim(), true);
            return left + font.width(name) + WHEEL_GAP;
        }).orElse(left);
    }

    private static void armyLine(GuiGraphics graphics, Font font, Minecraft minecraft, SoulBook book, int left, int top) {
        int textTop = top + (KEY_HEIGHT - font.lineHeight) / 2 + 1;
        int iconTop = top + (KEY_HEIGHT - ICON) / 2;
        int x = left;
        sprite(graphics, HudSprites.ALLY, x, iconTop, ICON, ICON);
        x += ICON + ICON_GAP;
        int cap = (int) minecraft.player.getAttributeValue(ModAttributes.SUMMON_CAP);
        Component count = Component.translatable("hud.celestialskilltree.summoner.allies", ClientSouls.usedSlots(), cap);
        graphics.drawString(font, count, x, textTop, Palette.TEXT, true);
        x += font.width(count) + SECTION_GAP;
        String mode = book.mode().name().toLowerCase(Locale.ROOT);
        sprite(graphics, HudSprites.summoner("mode_" + mode), x, iconTop, ICON, ICON);
        x += ICON + ICON_GAP;
        Component modeName = Component.translatable("hud.celestialskilltree.summoner.mode." + mode);
        graphics.drawString(font, modeName, x, textTop, Palette.TEXT, true);
        x += font.width(modeName) + CHIP_GAP;
        if (minecraft.player.isShiftKeyDown()) {
            x += KeyCaps.draw(graphics, font, KeyCaps.label(font, minecraft.options.keyShift), x, top, true) + ICON_GAP;
        }
        KeyCaps.draw(graphics, font, KeyCaps.label(font, ClientSetup.ORDER_KEY), x, top, true);
    }

    private static void raise(GuiGraphics graphics, Font font, SoulPayloads.ExtractionPrompt prompt, long ticksLeft, int left, int top) {
        if (prompt.expiresAt() != promptExpiresAt) {
            promptExpiresAt = prompt.expiresAt();
            promptLength = Math.max(1, ticksLeft);
        }
        int x = left + KeyCaps.draw(graphics, font, KeyCaps.label(font, ClientSetup.RAISE_KEY), left, top, true) + CHIP_GAP;
        Component call = Component.translatable("hud.celestialskilltree.summoner.raise");
        graphics.drawString(font, call, x, top + (KEY_HEIGHT - font.lineHeight) / 2 + 1, Palette.VIOLET, true);
        x += font.width(call) + SECTION_GAP;
        int attemptsTop = top + (KEY_HEIGHT - ATTEMPT) / 2 - 1;
        for (int attempt = 0; attempt < prompt.attemptsMax(); attempt++) {
            ResourceLocation sprite = attempt < prompt.attemptsLeft() ? HudSprites.ATTEMPT_FULL : HudSprites.ATTEMPT_EMPTY;
            sprite(graphics, sprite, x + attempt * (ATTEMPT + ATTEMPT_GAP), attemptsTop, ATTEMPT, ATTEMPT);
        }
        int trackWidth = prompt.attemptsMax() * (ATTEMPT + ATTEMPT_GAP) - ATTEMPT_GAP;
        int timerTop = attemptsTop + ATTEMPT + TIMER_DROP;
        int remaining = Math.round(trackWidth * Math.min(1f, ticksLeft / (float) promptLength));
        graphics.fill(x, timerTop, x + trackWidth, timerTop + 1, Palette.faint());
        graphics.fill(x, timerTop, x + remaining, timerTop + 1, Palette.VIOLET);
    }

    static void sprite(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height) {
        RenderSystem.enableBlend();
        graphics.blitSprite(sprite, x, y, width, height);
        RenderSystem.disableBlend();
    }
}
