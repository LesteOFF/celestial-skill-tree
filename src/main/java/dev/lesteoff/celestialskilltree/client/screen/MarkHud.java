package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.ClientSetup;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.client.summon.MarkPrompt;
import dev.lesteoff.celestialskilltree.client.summon.MarkWatch;
import dev.lesteoff.celestialskilltree.client.summon.ScreenAnchor;
import dev.lesteoff.celestialskilltree.progression.MarkPhase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.Optional;

final class MarkHud {
    private static final String TEXTS = "hud.celestialskilltree.summoner.mark.";
    private static final int BELOW_CROSSHAIR = 27;
    private static final int LINE_GAP = 17;
    private static final int ABOVE_HEAD = 21;
    private static final double BELOW_FEET = 20 / 640.0;
    private static final int TOP_ROOM = 8;
    private static final int BOTTOM_ROOM = 66;
    private static final int LEAD_GAP = 5;
    private static final double HINT_UNTIL = 0.34;
    private static final double HINT_FADE = 14;
    private static final double LOST_FADES_AFTER = 2;
    private static final double LOST_FADE_SECONDS = 0.5;

    private record Lines(int centerX, int above, int below) {
        static Lines around(GuiGraphics graphics, Optional<Entity> marked) {
            int width = graphics.guiWidth();
            int lowest = graphics.guiHeight() - BOTTOM_ROOM;
            return marked.filter(mob -> ScreenAnchor.of(at(mob, 0.5)).isPresent())
                    .flatMap(mob -> ScreenAnchor.project(at(mob, 1)).flatMap(head -> ScreenAnchor.project(at(mob, 0)).map(feet -> {
                        int below = Mth.clamp((int) (feet.y + BELOW_FEET * width), TOP_ROOM + LINE_GAP, lowest);
                        return new Lines((int) (head.x + feet.x) / 2, Mth.clamp((int) head.y - ABOVE_HEAD, TOP_ROOM, below - LINE_GAP), below);
                    })))
                    .orElseGet(() -> new Lines(width / 2, graphics.guiHeight() / 2 + BELOW_CROSSHAIR, graphics.guiHeight() / 2 + BELOW_CROSSHAIR + LINE_GAP));
        }

        private static Vec3 at(Entity mob, double height) {
            return ScreenAnchor.position(mob).add(0, mob.getBbHeight() * height, 0);
        }
    }

    private MarkHud() {
    }

    static void render(GuiGraphics graphics, Minecraft minecraft) {
        MarkWatch.view().ifPresentOrElse(
                view -> words(graphics, minecraft.font, view, Lines.around(graphics, Optional.ofNullable(minecraft.level.getEntity(view.entityId())))),
                () -> MarkPrompt.target().ifPresent(mob -> prompt(graphics, minecraft.font, Lines.around(graphics, Optional.of(mob)))));
    }

    private static void words(GuiGraphics graphics, Font font, MarkWatch.View view, Lines lines) {
        int color = color(view.phase());
        if (view.phase().active() && view.phase() != MarkPhase.FULL) {
            Ink.brushBoth(graphics, lines.centerX() - 24, lines.above() - 4, 48, 15, 0.66);
            graphics.drawCenteredString(font, (int) (view.progress() * 100) + "%", lines.centerX(), lines.above(), color);
        }
        double strength = switch (view.phase()) {
            case FILLING -> (HINT_UNTIL - view.progress()) * HINT_FADE;
            case LOST -> 1 - (view.phaseSeconds() - LOST_FADES_AFTER) / LOST_FADE_SECONDS;
            case TAKEN -> 0;
            default -> 1;
        };
        Ink.faded(graphics, strength, () -> hint(graphics, font, view.phase(), lines, color));
    }

    private static void hint(GuiGraphics graphics, Font font, MarkPhase phase, Lines lines, int color) {
        Component words = Component.translatable(TEXTS + phase.name().toLowerCase(Locale.ROOT));
        int lead = phase == MarkPhase.FULL ? MouseIcon.WIDTH + LEAD_GAP : 0;
        int left = backdrop(graphics, font.width(words) + lead, lines, 0.72);
        if (lead > 0) {
            MouseIcon.draw(graphics, MouseIcon.Part.LEFT, left, lines.below() - 3, 0, ClientSouls.tint());
        }
        graphics.drawString(font, words, left + lead, lines.below(), color, true);
    }

    private static void prompt(GuiGraphics graphics, Font font, Lines lines) {
        KeyCaps.label(font, ClientSetup.RAISE_KEY).ifPresent(key -> {
            Component words = Component.translatable(TEXTS + "prompt");
            int lead = KeyCaps.width(font, key) + LEAD_GAP;
            int left = backdrop(graphics, font.width(words) + lead, lines, 0.6);
            KeyCaps.draw(graphics, font, key, left, lines.below() - 3, ClientSetup.RAISE_KEY.isDown() ? KeyCaps.State.DOWN : KeyCaps.State.READY);
            graphics.drawString(font, words, left + lead, lines.below(), Ink.PALE, true);
        });
    }

    private static int backdrop(GuiGraphics graphics, int width, Lines lines, double strength) {
        int left = Mth.clamp(lines.centerX() - width / 2, 2, Math.max(2, graphics.guiWidth() - width - 2));
        Ink.brushBoth(graphics, left - 16, lines.below() - 5, width + 32, 18, strength);
        return left;
    }

    private static int color(MarkPhase phase) {
        return switch (phase) {
            case STUCK -> Ink.WAITING;
            case FAR, LOST -> Ink.RED;
            default -> Ink.PALE;
        };
    }
}
