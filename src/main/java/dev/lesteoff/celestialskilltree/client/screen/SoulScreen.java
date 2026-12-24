package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.ClientRequests;
import dev.lesteoff.celestialskilltree.client.ClientSetup;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.effects.summon.AnimationAbilities;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulRules;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class SoulScreen extends Screen {
    private static final List<Integer> COLORS = List.of(0x4B3FBF, 0x2E6BD6, 0x2FA8C9, 0x2FB58A, 0x5FBF3F, 0xC9B43A,
            0xD9822B, 0xD6453D, 0xC23A8A, 0x8A3FD1, 0xE8E4F0, 0x3A3A48);
    private static final ResourceLocation RING = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "textures/gui/soul_ring.png");
    private static final int RING_TEXTURE = 128;
    private static final int LIST_WIDTH = 164;
    private static final int DETAIL_WIDTH = 220;
    private static final int GAP = 6;
    private static final int MAX_HEIGHT = 250;
    private static final int PAD = 8;
    private static final int LINE = 11;
    private static final int SEARCH_HEIGHT = 20;
    private static final int SEARCH_ICON = 16;
    private static final int MIN_STAGE_HEIGHT = 104;
    private static final int MAX_STAGE_HEIGHT = 150;
    private static final int STAGE_INSET = 6;
    private static final float FIGURE_SHARE = 0.6f;
    private static final int FEET_LIFT = 22;
    private static final int RING_WIDTH = 110;
    private static final int RING_HEIGHT = 24;
    private static final float RING_ALPHA = 0.85f;
    private static final int SWATCH = 13;
    private static final int SWATCH_GAP = 3;
    private static final int SECTION_GAP = 9;
    private static final int BUTTON_HEIGHT = 18;
    private static final int SHOWN_NODES = 3;
    private static final float FACING_VIEWER = 180f;
    private static final float SWAY_DEGREES = 35f;
    private static final float SWAY_RADIANS_PER_TICK = 0.05f;
    private static final String ELLIPSIS = "…";

    private final SoulList list = new SoulList();
    private EditBox search;
    private EditBox name;
    private String focused = "";
    private SoulBook shownBook;
    private String namedSoul = "";
    private int top;
    private int listLeft;
    private int detailLeft;
    private int panelHeight;
    private int stageHeight = MIN_STAGE_HEIGHT;

    public SoulScreen() {
        super(GuiText.of("souls.title"));
    }

    @Override
    protected void init() {
        panelHeight = Math.min(height - 2 * GAP, MAX_HEIGHT);
        listLeft = (width - LIST_WIDTH - GAP - DETAIL_WIDTH) / 2;
        detailLeft = listLeft + LIST_WIDTH + GAP;
        top = (height - panelHeight) / 2;
        String query = search == null ? "" : search.getValue();
        int searchLeft = listLeft + PAD + SEARCH_ICON + 3;
        search = new EditBox(font, searchLeft, top + PAD + 2, listLeft + LIST_WIDTH - PAD - searchLeft, font.lineHeight, GuiText.of("souls.search"));
        search.setBordered(false);
        search.setTextColor(Palette.TEXT);
        search.setHint(GuiText.of("souls.search_hint"));
        search.setValue(query);
        addRenderableWidget(search);
        list.place(listLeft + 3, top + PAD + SEARCH_HEIGHT, LIST_WIDTH - 6, panelHeight - SEARCH_HEIGHT - 2 * PAD);
        if (focused.isEmpty()) {
            focused = book().flatMap(SoulBook::selected).or(() -> book().flatMap(known -> known.souls().keySet().stream().findFirst())).orElse("");
        }
        addActions();
    }

    private void addActions() {
        String typed = name != null && focused.equals(namedSoul) ? name.getValue() : null;
        name = null;
        namedSoul = focused;
        shownBook = book().orElse(null);
        Optional<Soul> soul = focusedSoul();
        stageHeight = MIN_STAGE_HEIGHT;
        if (soul.isEmpty()) {
            return;
        }
        boolean nameable = rules().map(rules -> rules.canName(soul.get().level())).orElse(false);
        stageHeight = stageHeight(soul.get(), nameable);
        int bottom = top + panelHeight - PAD - BUTTON_HEIGHT;
        int half = (DETAIL_WIDTH - 3 * PAD) / 2;
        SkillButton choose = new SkillButton(detailLeft + PAD, bottom, half, BUTTON_HEIGHT,
                GuiText.of(chosen() ? "souls.chosen" : "souls.choose"), button -> send(new SoulPayloads.SelectSoul(focused)), SkillButton.PRIMARY);
        choose.active = !chosen() && SoulLook.valid(focused);
        addRenderableWidget(choose);
        if (soul.get().awaitingApproval()) {
            addRenderableWidget(new SkillButton(detailLeft + 2 * PAD + half, bottom, half, BUTTON_HEIGHT, GuiText.of("souls.approve"),
                    button -> send(new SoulPayloads.ApproveSoul(focused))));
        }
        int rowTop = bottom;
        if (nameable) {
            int nameTop = bottom - BUTTON_HEIGHT - PAD / 2;
            rowTop = nameTop;
            int fieldWidth = DETAIL_WIDTH - 3 * PAD - half / 2;
            name = new EditBox(font, detailLeft + PAD + 4, nameTop + (BUTTON_HEIGHT - font.lineHeight) / 2 + 1, fieldWidth - 8, font.lineHeight,
                    GuiText.of("souls.name_hint"));
            name.setBordered(false);
            name.setTextColor(Palette.TEXT);
            name.setMaxLength(SoulPayloads.NameSoul.MAX_LENGTH);
            name.setHint(GuiText.of("souls.name_hint"));
            name.setValue(typed != null ? typed : soul.get().name().orElse(""));
            addRenderableWidget(name);
            addRenderableWidget(new SkillButton(detailLeft + 2 * PAD + fieldWidth, nameTop, half / 2, BUTTON_HEIGHT, GuiText.of("souls.rename"),
                    button -> send(new SoulPayloads.NameSoul(focused, name.getValue()))));
        }
        List<String> attacks = attacks();
        if (!attacks.isEmpty()) {
            String picked = book().flatMap(known -> known.chosenAttack(focused)).filter(attacks::contains).orElse("");
            int buttonWidth = DETAIL_WIDTH - 2 * PAD;
            Component label = picked.isEmpty() ? GuiText.of("souls.attack_auto") : GuiText.of("souls.attack", fitted(picked, buttonWidth));
            addRenderableWidget(new SkillButton(detailLeft + PAD, rowTop - BUTTON_HEIGHT - PAD / 2, buttonWidth, BUTTON_HEIGHT, label,
                    button -> send(new SoulPayloads.ChooseAttack(focused, nextAttack(attacks, picked)))));
        }
    }

    private List<String> attacks() {
        return SoulLook.model(minecraft, focused).map(model -> AnimationAbilities.attacks(model.getClass())).orElse(List.of());
    }

    private String fitted(String attack, int buttonWidth) {
        String name = AnimationAbilities.readable(attack);
        int room = buttonWidth - 2 * PAD - font.width(GuiText.of("souls.attack", ""));
        return font.width(name) <= room ? name : font.plainSubstrByWidth(name, room - font.width(ELLIPSIS)) + ELLIPSIS;
    }

    private static String nextAttack(List<String> attacks, String picked) {
        int index = attacks.indexOf(picked);
        return index + 1 < attacks.size() ? attacks.get(index + 1) : "";
    }

    private int stageHeight(Soul soul, boolean nameable) {
        int noteLines = rules().map(rules -> notes(soul, rules)).orElse(List.of()).stream().mapToInt(this::lineCount).sum();
        int spareLine = 1;
        int textHeight = (noteLines + lineCount(nodes(soul)) + spareLine) * LINE;
        int swatchBlock = 2 * SECTION_GAP + swatchTop(0) + SWATCH;
        int actions = BUTTON_HEIGHT + PAD / 2 + (nameable ? BUTTON_HEIGHT + PAD / 2 : 0) + (attacks().isEmpty() ? 0 : BUTTON_HEIGHT + PAD / 2);
        return Math.clamp(panelHeight - 2 * PAD - swatchBlock - textHeight - actions, MIN_STAGE_HEIGHT, MAX_STAGE_HEIGHT);
    }

    private int lineCount(Component text) {
        return font.split(text, DETAIL_WIDTH - 2 * PAD).size();
    }

    @Override
    public void tick() {
        if (book().orElse(null) != shownBook) {
            rebuildWidgets();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Optional<SoulBook> book = book();
        Optional<SoulRules> rules = rules();
        if (book.isEmpty() || rules.isEmpty()) {
            return;
        }
        list.filter(book.get(), search.getValue());
        list.render(graphics, minecraft, book.get(), rules.get(), focused, mouseX, mouseY);
        int color = swatchAt(mouseX, mouseY).orElse(book.get().color());
        int stageBottom = stage(graphics, rules.get(), color, partialTick);
        int infoTop = swatches(graphics, book.get().color(), stageBottom + SECTION_GAP, mouseX, mouseY) + SECTION_GAP;
        if (book.get().souls().isEmpty()) {
            wrapped(graphics, GuiText.of("souls.empty", ClientSetup.RAISE_KEY.getTranslatedKeyMessage()), infoTop, Palette.textDim());
            return;
        }
        focusedSoul().ifPresent(soul -> wrapped(graphics, nodes(soul), notes(graphics, soul, rules.get(), infoTop), Palette.TEXT));
        if (chosen()) {
            summonHint(graphics);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
        HudSprites.glass(graphics, listLeft, top, LIST_WIDTH, panelHeight);
        HudSprites.glass(graphics, detailLeft, top, DETAIL_WIDTH, panelHeight);
        SummonHud.sprite(graphics, HudSprites.SEARCH, listLeft + PAD, top + PAD - 2, SEARCH_ICON, SEARCH_ICON);
        graphics.fill(listLeft + PAD, top + PAD + SEARCH_HEIGHT - 6, listLeft + LIST_WIDTH - PAD, top + PAD + SEARCH_HEIGHT - 5, Palette.faint());
        HudSprites.fillCardBackdrop(graphics, stageLeft(), top + PAD, stageWidth(), stageHeight);
        if (name != null && name.visible) {
            graphics.renderOutline(name.getX() - 4, name.getY() - 6, name.getWidth() + 8, BUTTON_HEIGHT, Palette.faint());
        }
    }

    private int stage(GuiGraphics graphics, SoulRules rules, int color, float partialTick) {
        int stageTop = top + PAD;
        int stageBottom = stageTop + stageHeight;
        int left = stageLeft() + STAGE_INSET;
        int right = stageLeft() + stageWidth() - STAGE_INSET;
        float centerX = stageLeft() + stageWidth() / 2f;
        int feet = stageBottom - FEET_LIFT;
        ring(graphics, color, centerX, feet);
        Optional<Soul> soul = focusedSoul();
        soul.flatMap(known -> SoulLook.model(minecraft, focused)).ifPresent(model -> {
            float time = minecraft.player == null ? 0 : minecraft.player.tickCount + partialTick;
            float facing = FACING_VIEWER + Mth.sin(time * SWAY_RADIANS_PER_TICK) * SWAY_DEGREES;
            graphics.enableScissor(stageLeft(), stageTop, stageLeft() + stageWidth(), stageBottom);
            ClientSouls.preview(model.getId(), color, () -> SoulLook.standing(graphics, model, centerX, feet, Math.round(stageHeight * FIGURE_SHARE), facing));
            graphics.disableScissor();
        });
        soul.ifPresent(known -> {
            graphics.drawString(font, SoulLook.name(focused, known), left, stageTop + STAGE_INSET, Palette.TEXT, true);
            graphics.drawString(font, SoulLook.grade(rules, known), left, stageTop + STAGE_INSET + LINE,
                    known.awaitingApproval() ? Palette.VIOLET : Palette.GOLD, true);
            Component level = GuiText.of("souls.level", known.level());
            graphics.drawString(font, level, right - font.width(level), stageTop + STAGE_INSET, Palette.textDim(), true);
            boolean maxed = known.level() >= rules.maxLevel();
            ProgressBar.drawTrack(graphics, left, right, stageBottom - STAGE_INSET - 3, maxed ? 1 : known.xp() / rules.xpToNext(known.level()));
        });
        return stageBottom;
    }

    private void ring(GuiGraphics graphics, int color, float centerX, int feet) {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(((color >> 16) & 0xFF) / 255f, ((color >> 8) & 0xFF) / 255f, (color & 0xFF) / 255f, RING_ALPHA);
        graphics.blit(RING, Math.round(centerX - RING_WIDTH / 2f), feet - RING_HEIGHT / 2, RING_WIDTH, RING_HEIGHT, 0, 0, RING_TEXTURE,
                RING_TEXTURE, RING_TEXTURE, RING_TEXTURE);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    private int swatches(GuiGraphics graphics, int current, int y, int mouseX, int mouseY) {
        Component label = GuiText.of("souls.color");
        graphics.drawString(font, label, detailLeft + PAD, y, Palette.HEADING, true);
        Component hint = GuiText.of("souls.color_hint");
        graphics.drawString(font, hint, detailLeft + DETAIL_WIDTH - PAD - font.width(hint), y, Palette.textDim(), true);
        int rowTop = swatchTop(y);
        for (int index = 0; index < COLORS.size(); index++) {
            int x = swatchLeft(index);
            int color = COLORS.get(index);
            graphics.fill(x - 1, rowTop - 1, x + SWATCH + 1, rowTop + SWATCH + 1, 0xFF120C18);
            graphics.fill(x, rowTop, x + SWATCH, rowTop + SWATCH, 0xFF000000 | color);
            graphics.fill(x, rowTop, x + SWATCH, rowTop + 1, 0x40FFFFFF);
            boolean hovered = mouseX >= x && mouseX < x + SWATCH && mouseY >= rowTop && mouseY < rowTop + SWATCH;
            if (color == current) {
                graphics.renderOutline(x - 3, rowTop - 3, SWATCH + 6, SWATCH + 6, Palette.GOLD);
            } else if (hovered) {
                graphics.renderOutline(x - 2, rowTop - 2, SWATCH + 4, SWATCH + 4, Palette.TEXT);
            }
        }
        return rowTop + SWATCH;
    }

    private int notes(GuiGraphics graphics, Soul soul, SoulRules rules, int y) {
        for (Component line : notes(soul, rules)) {
            y = wrapped(graphics, line, y, Palette.textDim());
        }
        return y;
    }

    private List<Component> notes(Soul soul, SoulRules rules) {
        List<Component> notes = new ArrayList<>();
        if (!SoulLook.valid(focused)) {
            notes.add(GuiText.of("souls.gone"));
        }
        long power = Math.round(rules.power(SoulLook.boss(focused), rules.gradeOf(soul.level())) * 100);
        if (power > 100) {
            notes.add(GuiText.of("souls.empowered", power));
        }
        if (SoulLook.boss(focused)) {
            notes.add(GuiText.of("souls.sealed", power));
            int cap = minecraft.player == null ? 0 : (int) minecraft.player.getAttributeValue(ModAttributes.SUMMON_CAP);
            if (cap < rules.bossSlots()) {
                notes.add(GuiText.of("souls.needs_slots", rules.bossSlots(), cap));
            }
        }
        long cooldown = ClientSouls.cooldownSeconds(focused);
        if (cooldown > 0) {
            notes.add(GuiText.of("souls.regenerating", cooldown));
        }
        if (soul.awaitingApproval()) {
            notes.add(GuiText.of("souls.awaiting"));
        }
        return notes;
    }

    private Component nodes(Soul soul) {
        if (soul.nodes().isEmpty()) {
            return GuiText.of("souls.no_nodes");
        }
        List<String> names = soul.nodes().stream().limit(SHOWN_NODES)
                .map(id -> ClientSkillState.graph().flatMap(graph -> graph.node(id))
                        .map(node -> SkillTexts.name(node).getString()).orElse(id))
                .toList();
        String more = soul.nodes().size() > SHOWN_NODES ? " +" + (soul.nodes().size() - SHOWN_NODES) : "";
        return GuiText.of("souls.nodes", String.join(", ", names) + more);
    }

    private void summonHint(GuiGraphics graphics) {
        if (focusedSoul().map(Soul::awaitingApproval).orElse(true)) {
            return;
        }
        int bottom = top + panelHeight - PAD - BUTTON_HEIGHT;
        int keyTop = bottom + (BUTTON_HEIGHT - KeyCaps.HEIGHT) / 2;
        int left = detailLeft + DETAIL_WIDTH / 2 + PAD;
        int keyWidth = KeyCaps.draw(graphics, font, KeyCaps.label(font, ClientSetup.SUMMON_KEY), left, keyTop, ClientSouls.cooldownSeconds(focused) == 0);
        graphics.drawString(font, GuiText.of("souls.summon_hint"), left + keyWidth + 4, keyTop + (KeyCaps.HEIGHT - font.lineHeight) / 2 + 1,
                Palette.textDim(), true);
    }

    private int wrapped(GuiGraphics graphics, Component text, int y, int color) {
        for (FormattedCharSequence line : font.split(text, DETAIL_WIDTH - 2 * PAD)) {
            graphics.drawString(font, line, detailLeft + PAD, y, color, true);
            y += LINE;
        }
        return y;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Optional<String> row = list.at(mouseX, mouseY);
        if (row.isPresent()) {
            focused = row.get();
            rebuildWidgets();
            return true;
        }
        Optional<Integer> swatch = swatchAt(mouseX, mouseY);
        if (swatch.isPresent()) {
            send(new SoulPayloads.SetSoulColor(swatch.get()));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        list.scroll(scrollY);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private Optional<Integer> swatchAt(double mouseX, double mouseY) {
        int rowTop = swatchTop(top + PAD + stageHeight + SECTION_GAP);
        for (int index = 0; index < COLORS.size(); index++) {
            int x = swatchLeft(index);
            if (mouseX >= x && mouseX < x + SWATCH && mouseY >= rowTop && mouseY < rowTop + SWATCH) {
                return Optional.of(COLORS.get(index));
            }
        }
        return Optional.empty();
    }

    private int swatchTop(int labelTop) {
        return labelTop + LINE + 3;
    }

    private int swatchLeft(int index) {
        int rowWidth = COLORS.size() * (SWATCH + SWATCH_GAP) - SWATCH_GAP;
        return detailLeft + (DETAIL_WIDTH - rowWidth) / 2 + index * (SWATCH + SWATCH_GAP);
    }

    private int stageLeft() {
        return detailLeft + PAD;
    }

    private int stageWidth() {
        return DETAIL_WIDTH - 2 * PAD;
    }

    private boolean chosen() {
        return book().flatMap(SoulBook::selected).filter(focused::equals).isPresent();
    }

    private void send(CustomPacketPayload request) {
        ClientRequests.send(request);
    }

    private Optional<Soul> focusedSoul() {
        return book().flatMap(known -> known.soul(focused));
    }

    private static Optional<SoulBook> book() {
        return ClientSouls.book();
    }

    private static Optional<SoulRules> rules() {
        return ClientSouls.rules();
    }
}
