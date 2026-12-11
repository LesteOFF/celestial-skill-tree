package dev.lesteoff.celestialskilltree.client.food;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.effects.food.CookedMeals;
import dev.lesteoff.celestialskilltree.effects.food.CookedTooltipModel;
import dev.lesteoff.celestialskilltree.effects.food.FoodQuality;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringUtil;
import net.minecraft.world.effect.MobEffect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class ClientCookedFoodTooltip implements ClientTooltipComponent {
    private static final int LINE = 10;
    private static final int ICON = 8;
    private static final int GAP = 2;
    private static final int SECTION_GAP = 4;
    private static final int SPACER = 3;
    private static final int TEXT_TOP = 0;
    private static final int ICON_TOP = -1;
    private static final float TICKS_PER_SECOND = 20f;
    private static final int ICON_SOURCE = 32;
    private static final ResourceLocation STAR_FULL = texture("textures/gui/food/star_full.png");
    private static final ResourceLocation STAR_EMPTY = texture("textures/gui/food/star_empty.png");
    private static final ResourceLocation HEART = ResourceLocation.withDefaultNamespace("hud/heart/full");
    private static final ResourceLocation HUNGER = ResourceLocation.withDefaultNamespace("hud/food_full");
    private static final String[] TIERS = {"", "homemade", "well_made", "masterwork"};
    private static final Map<String, Optional<ResourceLocation>> SEASONING_ICONS = new HashMap<>();

    private interface Piece {
        int width(Font font);

        void draw(Font font, GuiGraphics graphics, int x, int y);
    }

    private final List<List<Piece>> rows = new ArrayList<>();

    ClientCookedFoodTooltip(CookedFoodTooltip tooltip) {
        CookedTooltipModel model = tooltip.model();
        List<Piece> headline = new ArrayList<>();
        if (model.stars() > 0) {
            for (int star = 1; star <= FoodQuality.MAX_STARS; star++) {
                headline.add(icon(star <= model.stars() ? STAR_FULL : STAR_EMPTY, ICON));
            }
        }
        if (model.tierName()) {
            headline.add(text(Component.translatable("gui.celestialskilltree.food.tier." + TIERS[model.stars()]).withStyle(ChatFormatting.GOLD)));
        }
        if (model.hint()) {
            model.seasonings().forEach(seasoning -> seasoningIcon(seasoning).ifPresent(headline::add));
        }
        addRow(headline);
        if (model.hint()) {
            addRow(List.of(text(Component.translatable("gui.celestialskilltree.food.hint").withStyle(ChatFormatting.DARK_GRAY))));
            return;
        }
        if (model.eatLine()) {
            addRow(List.of(text(Component.translatable("gui.celestialskilltree.food.on_eat").withStyle(ChatFormatting.GRAY)),
                    sprite(HEART), text(Component.literal("+" + format(model.heal()))), sprite(HUNGER),
                    text(Component.literal("+" + model.food()))));
        }
        if (!model.seasonings().isEmpty()) {
            addRow(List.of(text(Component.translatable("gui.celestialskilltree.food.seasonings").withStyle(ChatFormatting.GRAY))));
            model.seasonings().forEach(seasoning -> addRow(seasoningRow(seasoning, model.stars())));
        }
    }

    private void addRow(List<Piece> row) {
        if (!row.isEmpty()) {
            rows.add(row);
        }
    }

    private static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, path);
    }

    private static String format(double amount) {
        return amount == Math.rint(amount) ? String.valueOf((int) amount) : String.valueOf(amount);
    }

    private static List<Piece> seasoningRow(CookedFood.Seasoning seasoning, int stars) {
        List<Piece> row = new ArrayList<>();
        seasoningIcon(seasoning).ifPresent(row::add);
        row.add(text(Component.translatable("seasoning.celestialskilltree." + seasoning.id()).withStyle(ChatFormatting.LIGHT_PURPLE)));
        effect(seasoning).ifPresent(holder -> {
            row.add(spacer());
            row.add(effectIcon(holder));
            row.add(text(Component.translatable(holder.value().getDescriptionId()).append(" ")
                    .append(Component.translatable("enchantment.level." + (seasoning.amplifier() + 1)))));
        });
        int ticks = CookedMeals.scaledDuration(seasoning, stars);
        row.add(spacer());
        row.add(text(Component.literal(StringUtil.formatTickDuration(ticks, TICKS_PER_SECOND)).withStyle(ChatFormatting.DARK_GRAY)));
        return row;
    }

    private static Optional<Holder.Reference<MobEffect>> effect(CookedFood.Seasoning seasoning) {
        ResourceLocation id = ResourceLocation.tryParse(seasoning.effect());
        return id == null ? Optional.empty() : BuiltInRegistries.MOB_EFFECT.getHolder(id);
    }

    private static Optional<Piece> seasoningIcon(CookedFood.Seasoning seasoning) {
        return SEASONING_ICONS.computeIfAbsent(seasoning.id(), id -> {
            ResourceLocation icon = texture("textures/skill_icons/colonist_" + id + ".png");
            return Minecraft.getInstance().getResourceManager().getResource(icon).isPresent() ? Optional.of(icon) : Optional.empty();
        }).map(icon -> icon(icon, ICON_SOURCE));
    }

    private static Piece text(Component text) {
        return new Piece() {
            public int width(Font font) {
                return font.width(text);
            }

            public void draw(Font font, GuiGraphics graphics, int x, int y) {
                graphics.drawString(font, text, x, y + TEXT_TOP, 0xFFFFFFFF);
            }
        };
    }

    private static Piece spacer() {
        return new Piece() {
            public int width(Font font) {
                return SPACER;
            }

            public void draw(Font font, GuiGraphics graphics, int x, int y) {
            }
        };
    }

    private static Piece icon(ResourceLocation texture, int textureSize) {
        return new Piece() {
            public int width(Font font) {
                return ICON;
            }

            public void draw(Font font, GuiGraphics graphics, int x, int y) {
                graphics.blit(texture, x, y + ICON_TOP, ICON, ICON, 0, 0, textureSize, textureSize, textureSize, textureSize);
            }
        };
    }

    private static Piece sprite(ResourceLocation sprite) {
        return new Piece() {
            public int width(Font font) {
                return ICON;
            }

            public void draw(Font font, GuiGraphics graphics, int x, int y) {
                graphics.blitSprite(sprite, x, y + ICON_TOP, ICON, ICON);
            }
        };
    }

    private static Piece effectIcon(Holder<MobEffect> effect) {
        return new Piece() {
            public int width(Font font) {
                return ICON;
            }

            public void draw(Font font, GuiGraphics graphics, int x, int y) {
                graphics.blit(x, y + ICON_TOP, 0, ICON, ICON, Minecraft.getInstance().getMobEffectTextures().get(effect));
            }
        };
    }

    @Override
    public int getHeight() {
        return rows.size() * LINE + SECTION_GAP;
    }

    @Override
    public int getWidth(Font font) {
        return rows.stream().mapToInt(row -> rowWidth(font, row)).max().orElse(0);
    }

    private static int rowWidth(Font font, List<Piece> row) {
        return row.stream().mapToInt(piece -> piece.width(font)).sum() + GAP * Math.max(0, row.size() - 1);
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        int top = y + SECTION_GAP / 2;
        for (List<Piece> row : rows) {
            int left = x;
            for (Piece piece : row) {
                piece.draw(font, graphics, left, top);
                left += piece.width(font) + GAP;
            }
            top += LINE;
        }
    }
}
