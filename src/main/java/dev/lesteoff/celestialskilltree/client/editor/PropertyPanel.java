package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.client.render.GraphRenderer;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.screen.SkillTexts;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EffectRecipes;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.editor.EffectSchema.Field;
import dev.lesteoff.celestialskilltree.editor.EffectSchema.Kind;
import dev.lesteoff.celestialskilltree.editor.EntrySchema;
import dev.lesteoff.celestialskilltree.editor.JsonPointer;
import dev.lesteoff.celestialskilltree.editor.LocalIssues;
import dev.lesteoff.celestialskilltree.editor.ReadableIds;
import dev.lesteoff.celestialskilltree.editor.SpecialEffects;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.NodeType;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.text.EffectPhrases;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

final class PropertyPanel {
    record Target(EntrySchema schema, String path, String pointer, String id) {
        String field(String name) {
            return pointer + "/" + name;
        }
    }

    private static final int MIN_WIDTH = 170;
    private static final int MAX_WIDTH = 240;
    private static final int NARROW = 600;
    private static final double SCREEN_SHARE = 0.30;
    private static final double NARROW_SHARE = 0.45;
    private static final int PAD = 8;
    private static final int ROW = 20;
    private static final int CONTROL = 16;
    private static final int LABEL = 52;
    private static final int LABEL_MAX = 96;
    private static final int TEXT_DROP = 4;
    private static final int NEST = 10;
    private static final int SMALL = 16;
    private static final int SCROLL_STEP = 24;
    private static final int HEADER = 46;
    private static final int BIG_ICON = 32;
    private static final int SENTENCE_LINES = 3;
    private static final int LINE = 10;
    private static final int CARD_INSET = 3;
    private static final int SCROLLBAR = 3;
    private static final int GUIDE = 0x30FFFFFF;
    private static final int DIVIDER = EditorGui.LINE;
    private static final int CARD_FILL = 0xFF1B1E24;
    private static final int CARD_LINE = EditorGui.FIELD_BORDER;
    private static final int SCROLL_TRACK = 0x00000000;
    private static final int SCROLL_THUMB = EditorGui.FIELD_BORDER_HOVER;
    private static final double TICKS_PER_SECOND = 20;
    private static final String TICKS = "_ticks";
    private static final String EFFECTS = "/effects";
    private static final String FIELD_KEY = "gui.celestialskilltree.editor.field.";
    private static final String NAME = "name";
    private static final String REQUIRES = "/requires";
    private static final String EXCLUSIVE = "exclusive_with";
    private static final Set<String> PERCENT_TYPES = Set.of("damage_modifier", "heal_percent", "execute", "missing_health_attack_speed",
            "target_streak", "dodge_stacks", "mark_target", "reflect_damage", "block_absorption", "recast_spell", "mana_shield", "leyline",
            "repair_held", "pet_inheritance_full", "twin_birth");
    private static final Set<String> PERCENT_CAPS = Set.of("store_damage", "target_streak", "reflect_damage", "block_absorption", "mana_shield");
    private static final int TAG_LIST_MAX_LENGTH = 32_767;
    private static final Field CLASS_POINTS_FIELD = new Field("class_points", Kind.INTEGER, 0, GraphParser.MAX_NODES, false, List.of(), true);
    private static final Field ALL_OF_FIELD = new Field("all_of", Kind.TEXT, 0, 0, false, List.of(), true);
    private static final Field ANY_OF_FIELD = new Field("any_of", Kind.TEXT, 0, 0, false, List.of(), true);
    private static final Map<String, Field> REQUIRE_FIELDS = Map.of("class_points", CLASS_POINTS_FIELD, "all_of", ALL_OF_FIELD, "any_of", ANY_OF_FIELD);
    private static final List<String> KIND_CHOICES = List.of("minor", "notable", "major", "keystone");
    private static final Map<String, String> KIND_FRAMES = Map.of("minor", "lesser", "notable", "notable", "major", "major", "keystone", "keystone");
    private static final Map<String, String> RULE_GROUPS = orderedMap("all_of", "learn", "any_of", "learn", "class_points", "learn",
            "exclusive_with", "learn", "hidden_until", "map", "size", "map", "shape", "map", "color", "map", "toggleable", "behaviour",
            "neighbour_multiplier", "behaviour");
    private static final Map<String, String> EFFECT_GROUPS = orderedMap("attribute", "always", "damage_modifier", "always",
            "conditional_attribute", "sometimes", "conditional_effect", "sometimes", "trigger", "sometimes", "seasoning", "colonist");
    private static final Map<String, String> RULE_ICONS = Map.of("all_of", "lock", "any_of", "lock", "class_points", "coins",
            "exclusive_with", "ban", "hidden_until", "eye", "size", "brush", "shape", "brush", "color", "brush", "toggleable", "power",
            "neighbour_multiplier", "star");
    private static final int KIND_GAP = 3;
    private static final int STEPPER_GAP = 6;
    private static final int UNIT_GAP = 5;
    private static final int CHIP_GAP = 3;
    private static final String DRAFT_PATH = "__group_effect__";
    private static final String DRAFT_POINTER = "/effect";
    private static final int NAME_GAP = 5;

    private record GroupEffectDraft(Set<String> targetIds, JsonObject root, Consumer<JsonObject> onApply, Runnable onCancel) {
    }

    private record Group(int size, List<ContextMenu.Item> actions) {
    }

    private record EffectCard(String nodeId, String path, String arrayPointer, int index, int count) {
    }

    interface Host {
        EditorDocument document();

        Font font();

        void apply(EditorOperation operation, boolean structural);

        void type(EditorOperation.SetField field);

        void openMenu(List<ContextMenu.Item> items, double mouseX, double mouseY);

        void pick(Component title, List<String> options, boolean optional, IconPreview.Painter painter, Function<String, String> label, int x,
                  int y, Consumer<String> onPick);

        void pickGuided(Component title, List<String> options, IconPreview.Painter painter, Function<String, String> label,
                        PickerPopup.Guide guide, int x, int y, Consumer<String> onPick);

        void pickIcon(String current, Optional<String> classId, boolean previewOnNode, int x, int y, Consumer<String> onPick);

        List<LocalIssues.Located> issues();

        void selectNode(String nodeId);

        List<SkillNodeDefinition> linkedNodes(String nodeId);

        void copyNodeId(String nodeId);

        void deleteNode(String nodeId);

        void pickSkillsOnMap(String nodeId, Supplier<Set<String>> chosen, Consumer<String> toggle);

        <T extends AbstractWidget> T add(T widget);

        void remove(AbstractWidget widget);

        void focusWidget(GuiEventListener widget);

        void setTooltipForNextRenderPass(List<FormattedCharSequence> tooltip);
    }

    private record TypingSpot(Component field, int occurrence, int cursor, boolean allSelected) {
    }

    private record Control(AbstractWidget main, AbstractWidget extra, int extraOffset) {
        static final Control NONE = new Control(null, null, 0);

        void place(int x, int y, boolean visible) {
            if (main == null) {
                return;
            }
            boolean text = main instanceof EditBox;
            main.setX(x + (text ? 4 : 0));
            main.setY(y + (text ? TEXT_DROP : 0));
            main.visible = visible;
            if (extra != null) {
                extra.setX(x + extraOffset);
                extra.setY(y);
                extra.visible = visible;
            }
        }
    }

    private interface Row {
        int height();

        void place(int x, int y, boolean visible);

        void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY);
    }

    private final Host host;
    private final List<Row> rows = new ArrayList<>();
    private final List<Integer> cardOf = new ArrayList<>();
    private final List<EffectCard> effectCards = new ArrayList<>();
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private final Set<String> expanded = new HashSet<>();
    private final Set<String> shownFields = new HashSet<>();
    private final Set<String> pendingRules = new HashSet<>();
    private IconButton previewButton;
    private String previewNodeId;
    private List<Target> targets = List.of();
    private List<Target> builtTargets = List.of();
    private GroupEffectDraft groupDraft;
    private Group group;
    private int card = -1;
    private EditBox nameBox;
    private int left;
    private int top;
    private int width = MIN_WIDTH;
    private int height;
    private int scroll;
    private boolean hidden;
    private List<LocalIssues.Located> indexedIssues;
    private Map<String, String> errors = Map.of();

    PropertyPanel(Host host) {
        this.host = host;
    }

    static int widthFor(int screenWidth) {
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, (int) (screenWidth * (screenWidth < NARROW ? NARROW_SHARE : SCREEN_SHARE))));
    }

    void show(List<Target> shown) {
        groupDraft = null;
        group = null;
        if (!sameEntries(shown, targets)) {
            scroll = 0;
        }
        targets = shown;
        rebuild();
    }

    private static boolean sameEntries(List<Target> shown, List<Target> before) {
        return shown.stream().map(Target::id).toList().equals(before.stream().map(Target::id).toList());
    }

    void showGroup(int size, List<ContextMenu.Item> actions) {
        if (group == null) {
            scroll = 0;
        }
        groupDraft = null;
        targets = List.of();
        group = new Group(size, actions);
        rebuild();
    }

    boolean showsGroup() {
        return group != null;
    }

    void showGroupEffect(Set<String> targetIds, JsonObject initialEffect, Consumer<JsonObject> onApply, Runnable onCancel) {
        group = null;
        targets = List.of();
        JsonObject root = new JsonObject();
        root.add("effect", initialEffect.deepCopy());
        groupDraft = new GroupEffectDraft(Set.copyOf(targetIds), root, onApply, onCancel);
        scroll = 0;
        rebuild();
    }

    boolean editsGroup(Set<String> ids) {
        return groupDraft != null && groupDraft.targetIds().equals(ids);
    }

    void hide() {
        groupDraft = null;
        group = null;
        targets = List.of();
        rebuild();
    }

    boolean isOpen() {
        return !hidden && (!targets.isEmpty() || groupDraft != null || group != null);
    }

    boolean isHidden() {
        return hidden;
    }

    void setHidden(boolean hidden) {
        this.hidden = hidden;
        place();
    }

    boolean showsField(String name) {
        return shownFields.contains(name);
    }

    boolean isEditingName() {
        return nameBox != null && nameBox.isFocused();
    }

    void focusName() {
        if (nameBox == null || !isOpen()) {
            return;
        }
        scroll = 0;
        place();
        host.focusWidget(nameBox);
        selectAll(nameBox);
    }

    private static void selectAll(EditBox box) {
        box.moveCursorToEnd(false);
        box.setHighlightPos(0);
    }

    void openFirstEffect() {
        if (!targets.isEmpty()) {
            Target target = targets.get(0);
            expanded.add(target.path() + target.pointer() + EFFECTS + "/0");
            rebuild();
        }
    }

    boolean click(double mouseX, double mouseY, int button) {
        if (!contains(mouseX, mouseY)) {
            return false;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && groupDraft == null) {
            int cardIndex = effectCardAt(mouseX, mouseY);
            if (cardIndex >= 0 && cardIndex < effectCards.size()) {
                openEffectMenu(effectCards.get(cardIndex), mouseX, mouseY);
                return true;
            }
        }
        return true;
    }

    private int effectCardAt(double mouseX, double mouseY) {
        int x0 = left + PAD - CARD_INSET;
        int x1 = left + PAD + inner() + CARD_INSET;
        if (mouseX < x0 || mouseX >= x1 || mouseY < top + PAD - 1 || mouseY >= top + height - PAD + 1) {
            return -1;
        }
        int y = top + PAD - scroll;
        for (int index = 0; index < rows.size(); index++) {
            int rowBottom = y + rows.get(index).height();
            int owner = cardOf.get(index);
            if (owner >= 0 && mouseY >= y && mouseY < rowBottom + 1) {
                return owner;
            }
            y = rowBottom;
        }
        return -1;
    }

    void bounds(int panelLeft, int panelTop, int panelWidth, int panelHeight) {
        boolean resized = panelWidth != width;
        left = panelLeft;
        top = panelTop;
        width = panelWidth;
        height = panelHeight;
        if (resized) {
            rebuild();
        } else {
            place();
        }
    }

    boolean contains(double mouseX, double mouseY) {
        return isOpen() && mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + height;
    }

    void scroll(double amount) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(amount) * SCROLL_STEP));
        place();
    }

    private int content() {
        return rows.stream().mapToInt(Row::height).sum() + 2 * PAD;
    }

    private int maxScroll() {
        return Math.max(0, content() - height);
    }

    private int labelWidth() {
        return Math.max(LABEL, Math.min(LABEL_MAX, inner() * 9 / 20));
    }

    private int inner() {
        return width - 2 * PAD - SCROLLBAR - 2;
    }

    void rebuild() {
        Optional<TypingSpot> spot = typingSpot().filter(unused -> targets.equals(builtTargets));
        builtTargets = targets;
        rebuildRows();
        spot.ifPresent(this::keepTypingAt);
    }

    private Optional<TypingSpot> typingSpot() {
        List<EditBox> boxes = textBoxes();
        return boxes.stream().filter(EditBox::isFocused).findFirst()
                .map(box -> new TypingSpot(box.getMessage(), sameField(boxes, box.getMessage()).indexOf(box), box.getCursorPosition(),
                        !box.getValue().isEmpty() && box.getHighlighted().equals(box.getValue())));
    }

    private void keepTypingAt(TypingSpot spot) {
        sameField(textBoxes(), spot.field()).stream().skip(spot.occurrence()).findFirst().ifPresent(box -> {
            host.focusWidget(box);
            if (spot.allSelected()) {
                selectAll(box);
            } else {
                box.moveCursorTo(spot.cursor(), false);
            }
        });
    }

    private List<EditBox> textBoxes() {
        return widgets.stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).toList();
    }

    private static List<EditBox> sameField(List<EditBox> boxes, Component field) {
        return boxes.stream().filter(box -> box.getMessage().equals(field)).toList();
    }

    private void rebuildRows() {
        widgets.forEach(host::remove);
        widgets.clear();
        previewButton = null;
        rows.clear();
        cardOf.clear();
        effectCards.clear();
        shownFields.clear();
        card = -1;
        nameBox = null;
        if (groupDraft != null || group != null) {
            if (groupDraft != null) {
                buildGroupEffect(groupDraft);
            } else {
                buildGroup(group);
            }
            scroll = Math.min(scroll, maxScroll());
            place();
            return;
        }
        EditorDocument document = host.document();
        boolean first = true;
        for (Target target : targets) {
            if (document.file(target.path()).flatMap(file -> JsonPointer.get(file, target.pointer())).isEmpty()) {
                continue;
            }
            row(first ? header(target) : sectionTitle(schemaName(target.schema())));
            first = false;
            fieldRows(target);
            if (target.schema().hasEffects()) {
                effectRows(target, target.path(), target.pointer() + EFFECTS);
            }
            if (target.schema() == EntrySchema.NODE) {
                nodeExtraRows(target);
            }
            row(spacer());
        }
        scroll = Math.min(scroll, maxScroll());
        place();
    }

    private void row(Row row) {
        rows.add(row);
        cardOf.add(card);
    }

    private void place() {
        int y = top + PAD - scroll;
        for (Row row : rows) {
            boolean visible = isOpen() && y >= top + PAD - 1 && y + row.height() <= top + height - PAD + 1;
            row.place(left + PAD, y, visible);
            y += row.height();
        }
    }

    void render(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!isOpen()) {
            return;
        }
        place();
        EditorGui.panel(graphics, left, top, width, height);
        graphics.enableScissor(left, top + PAD - 1, left + width, top + height - PAD + 1);
        renderCards(graphics);
        int y = top + PAD - scroll;
        for (Row row : rows) {
            if (y + row.height() > top && y < top + height) {
                row.render(graphics, host.font(), left + PAD, y, mouseX, mouseY);
            }
            y += row.height();
        }
        graphics.disableScissor();
        renderScrollbar(graphics);
    }

    private void renderCards(GuiGraphics graphics) {
        Map<Integer, int[]> spans = new HashMap<>();
        int y = top + PAD - scroll;
        for (int index = 0; index < rows.size(); index++) {
            int owner = cardOf.get(index);
            int rowBottom = y + rows.get(index).height();
            if (owner >= 0) {
                int[] span = {y, rowBottom};
                spans.merge(owner, span, (old, add) -> new int[] {Math.min(old[0], add[0]), Math.max(old[1], add[1])});
            }
            y = rowBottom;
        }
        int x0 = left + PAD - CARD_INSET;
        int x1 = left + PAD + inner() + CARD_INSET;
        spans.values().forEach(span -> {
            graphics.fill(x0, span[0], x1, span[1] + 1, CARD_FILL);
            graphics.renderOutline(x0, span[0], x1 - x0, span[1] + 1 - span[0], CARD_LINE);
        });
    }

    private void renderScrollbar(GuiGraphics graphics) {
        int total = content();
        if (total <= height) {
            return;
        }
        int trackTop = top + PAD;
        int trackHeight = height - 2 * PAD;
        int x = left + width - PAD / 2 - SCROLLBAR;
        int thumb = Math.max(12, trackHeight * height / total);
        int thumbTop = trackTop + (trackHeight - thumb) * scroll / Math.max(1, maxScroll());
        graphics.fill(x, trackTop, x + SCROLLBAR, trackTop + trackHeight, SCROLL_TRACK);
        graphics.fill(x, thumbTop, x + SCROLLBAR, thumbTop + thumb, SCROLL_THUMB);
    }

    private Row header(Target target) {
        String id = JsonPointer.string(host.document().file(target.path()).orElseGet(JsonObject::new), target.field("id"))
                .orElse(target.id());
        EditBox name = target.schema() == EntrySchema.NODE ? headerName(target) : null;
        return new Row() {
            public int height() {
                return HEADER;
            }

            public void place(int x, int y, boolean visible) {
                if (name != null) {
                    name.setX(x + BIG_ICON + 8);
                    name.setY(y + NAME_GAP);
                    name.visible = visible;
                }
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                String iconField = target.schema() == EntrySchema.IMAGE ? "texture" : "icon";
                boolean drawn = value(target.path(), target.field(iconField)).filter(JsonElement::isJsonPrimitive)
                        .map(icon -> IconPreview.draw(graphics, icon.getAsString(), x, y + 4, BIG_ICON)).orElse(false);
                if (!drawn) {
                    graphics.blitSprite(schemaIcon(target), x, y + 4, BIG_ICON, BIG_ICON);
                }
                int textX = x + BIG_ICON + 8;
                int room = inner() - BIG_ICON - 8;
                if (name != null) {
                    boolean error = issueAt(target.path(), target.field(NAME)).isPresent();
                    EditorGui.field(graphics, textX - 3, y + 1, room + 3, 15, error);
                } else {
                    String nameField = target.schema() == EntrySchema.IMAGE ? "text" : NAME;
                    String title = value(target.path(), target.field(nameField)).filter(JsonElement::isJsonPrimitive)
                            .map(element -> EditorGui.readable(element.getAsString()).getString())
                            .filter(text -> !text.isEmpty())
                            .orElseGet(() -> ReadableIds.of(id));
                    graphics.drawString(font, EditorGui.clip(font, title, room), textX, y + 6, Palette.TEXT, false);
                }
                graphics.drawString(font, EditorGui.clip(font, subtitle(target), room), textX, y + 19, EditorGui.MUTED, false);
                graphics.drawString(font, EditorGui.clip(font, id, room), textX, y + 31, Palette.textDim(), false);
            }
        };
    }

    private EditBox headerName(Target target) {
        Field field = fieldOf(target, NAME).orElseThrow();
        shownFields.add(NAME);
        String pointer = target.field(NAME);
        EditableText text = EditableText.of(stringAt(target, NAME));
        nameBox = textBox(field, inner() - BIG_ICON - 8 - 4);
        nameBox.setValue(text.shown());
        nameBox.moveCursorToStart(false);
        nameBox.setHint(label(NAME).copy().withStyle(style -> style.withColor(Palette.faint())));
        nameBox.setResponder(typed -> typeField(target.path(), pointer, typed(field, text.store(typed))));
        return add(nameBox);
    }

    private String subtitle(Target target) {
        if (target.schema() == EntrySchema.NODE) {
            String kind = value(target.path(), target.field("kind")).filter(JsonElement::isJsonPrimitive)
                    .map(element -> Labels.value(element.getAsString())).orElseGet(() -> schemaName(target.schema()).getString());
            String classLabel = value(target.path(), target.field("class")).filter(JsonElement::isJsonPrimitive)
                    .map(element -> Labels.of(Kind.CLASS, element.getAsString(), host.document()))
                    .orElseGet(() -> EditorGui.text("no_class").getString());
            return kind + " · " + classLabel;
        }
        return schemaName(target.schema()).getString();
    }

    private static Component schemaName(EntrySchema schema) {
        return EditorGui.text("schema." + schema.name().toLowerCase(Locale.ROOT));
    }

    private ResourceLocation schemaIcon(Target target) {
        if (target.schema() == EntrySchema.CLASS_ENTRY) {
            return EditorIcons.ui("class");
        }
        if (target.schema() == EntrySchema.IMAGE) {
            return EditorIcons.ui("appearance");
        }
        String kind = value(target.path(), target.field("kind")).filter(JsonElement::isJsonPrimitive)
                .map(JsonElement::getAsString).orElse("");
        return switch (kind) {
            case "root" -> EditorIcons.ui("hub");
            case "keystone" -> EditorIcons.ui("keystone");
            case "minor" -> EditorIcons.ui("minor");
            default -> EditorIcons.value(kind).orElse(EditorIcons.ui("notables"));
        };
    }

    private Row spacer() {
        return new Row() {
            public int height() {
                return 9;
            }

            public void place(int x, int y, boolean visible) {
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                graphics.fill(x, y + 4, x + inner(), y + 5, DIVIDER);
            }
        };
    }

    private Row gap() {
        return new Row() {
            public int height() {
                return 6;
            }

            public void place(int x, int y, boolean visible) {
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
            }
        };
    }

    private Row sectionTitle(Component title) {
        boolean divided = !rows.isEmpty();
        return new Row() {
            public int height() {
                return ROW + 2;
            }

            public void place(int x, int y, boolean visible) {
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                if (divided) {
                    graphics.fill(x, y + 1, x + inner(), y + 2, DIVIDER);
                }
                EditorGui.sectionLabel(graphics, font, title, x, y + 8);
            }
        };
    }

    private void fieldRows(Target target) {
        if (target.schema() == EntrySchema.NODE) {
            nodeRows(target);
            return;
        }
        List<Field> more = new ArrayList<>();
        for (Field field : target.schema().fields()) {
            if (field.kind() == Kind.READ_ONLY) {
                continue;
            }
            if (field.optional() && value(target.path(), target.field(field.name())).isEmpty()) {
                more.add(field);
            } else {
                row(fieldRow(target, target.path(), target.field(field.name()), field, 0));
            }
        }
        if (more.isEmpty()) {
            return;
        }
        String key = target.path() + target.pointer();
        boolean open = expanded.contains(key);
        Component label = open ? EditorGui.text("fewer_options") : EditorGui.text("more_options", more.size());
        row(buttonRow(add(new IconButton(0, 0, inner(), CONTROL, IconButton.Icon.NONE, label, pressed -> toggleExpanded(key))
                .style(IconButton.Style.LINK)), 0));
        if (open) {
            more.forEach(field -> row(fieldRow(target, target.path(), target.field(field.name()), field, 0)));
        }
    }

    private void nodeRows(Target target) {
        fieldOf(target, "text").ifPresent(field -> row(descriptionRow(target, field)));
        row(sectionTitle(EditorGui.text("section.kind")));
        row(kindRow(target));
        row(sectionTitle(EditorGui.text("section.cost")));
        row(steppersRow(target));
        row(sectionTitle(EditorGui.text("section.appearance")));
        for (String name : List.of("icon", "class")) {
            fieldOf(target, name).ifPresent(field -> row(fieldRow(target, target.path(), target.field(name), field, 0)));
        }
    }

    private static Optional<Field> fieldOf(Target target, String name) {
        return target.schema().fields().stream().filter(field -> field.name().equals(name)).findFirst();
    }

    private static Map<String, String> orderedMap(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            map.put(pairs[index], pairs[index + 1]);
        }
        return Collections.unmodifiableMap(map);
    }

    private String stringAt(Target target, String name) {
        return value(target.path(), target.field(name)).filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsString).orElse("");
    }

    private Row descriptionRow(Target target, Field field) {
        shownFields.add(field.name());
        String pointer = target.field(field.name());
        Optional<JsonElement> current = value(target.path(), pointer);
        String shown = current.filter(JsonElement::isJsonPrimitive).map(element -> shown(field, element)).orElse("");
        Control control = control(target, target.path(), pointer, field, current, shown, inner());
        if (control.main() instanceof EditBox box) {
            box.setHint(EditorGui.text("description_hint").withStyle(style -> style.withColor(Palette.faint())));
        }
        return new Row() {
            public int height() {
                return ROW;
            }

            public void place(int x, int y, boolean visible) {
                control.place(x, y + 2, visible);
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                EditorGui.field(graphics, x, y + 2, inner(), CONTROL, hasError(target.path(), pointer, field));
            }
        };
    }

    private Row kindRow(Target target) {
        String current = stringAt(target, "kind");
        Field kindField = fieldOf(target, "kind").orElseThrow();
        if (!KIND_CHOICES.contains(current)) {
            return fieldRow(target, target.path(), target.field("kind"), kindField, 0);
        }
        shownFields.add(kindField.name());
        int buttonWidth = (inner() - KIND_GAP) / 2;
        List<IconButton> buttons = KIND_CHOICES.stream().map(kind -> add(new IconButton(0, 0, buttonWidth, CONTROL, frameIcon(KIND_FRAMES.get(kind)),
                Component.literal(Labels.value(kind)), pressed -> setField(target.path(), target.field("kind"), new JsonPrimitive(kind))))
                .choose(kind.equals(current))).toList();
        return new Row() {
            public int height() {
                return 2 * (CONTROL + KIND_GAP) + 2;
            }

            public void place(int x, int y, boolean visible) {
                for (int index = 0; index < buttons.size(); index++) {
                    IconButton button = buttons.get(index);
                    button.setX(x + index % 2 * (buttonWidth + KIND_GAP));
                    button.setY(y + 2 + index / 2 * (CONTROL + KIND_GAP));
                    button.visible = visible;
                }
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
            }
        };
    }

    private static IconButton.Icon frameIcon(String shape) {
        return (graphics, x, y) -> {
            double half = EditorIcons.SIZE / 2.0;
            GraphRenderer.drawNodeFrame(graphics, GraphRenderer.frameTex(shape), x + half, y + half, half);
            return true;
        };
    }

    private Row steppersRow(Target target) {
        int half = (inner() - STEPPER_GAP) / 2;
        int defaultCost = HandTreeJson.KINDS.contains(stringAt(target, "kind")) ? NodeType.parse(stringAt(target, "kind")).defaultCost() : 0;
        List<Stepper> steppers = List.of(
                stepper(target, "cost", defaultCost, "unit.point", "unit.points"),
                stepper(target, "max_rank", SkillNodeDefinition.SINGLE_RANK, "unit.level", "unit.levels"));
        return new Row() {
            public int height() {
                return ROW;
            }

            public void place(int x, int y, boolean visible) {
                for (int index = 0; index < steppers.size(); index++) {
                    Stepper stepper = steppers.get(index);
                    int left = x + index * (half + STEPPER_GAP);
                    int current = stepperValue(target, stepper);
                    stepper.minus().setX(left);
                    stepper.minus().setY(y + 2);
                    stepper.minus().visible = visible;
                    stepper.minus().active = current > stepper.field().min();
                    stepper.box().setX(left + SMALL + 2);
                    stepper.box().setY(y + 2 + TEXT_DROP);
                    stepper.box().visible = visible;
                    stepper.plus().setX(left + half - SMALL);
                    stepper.plus().setY(y + 2);
                    stepper.plus().visible = visible;
                    stepper.plus().active = current < stepper.field().max();
                }
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                for (int index = 0; index < steppers.size(); index++) {
                    Stepper stepper = steppers.get(index);
                    int left = x + index * (half + STEPPER_GAP);
                    EditorGui.field(graphics, left, y + 2, half, CONTROL, hasError(target.path(), target.field(stepper.field().name()), stepper.field()));
                    int current = stepperValue(target, stepper);
                    String typed = stepper.box().getValue();
                    int numberWidth = font.width(typed.isEmpty() ? Integer.toString(current) : typed);
                    String unit = EditorGui.text(current == 1 ? stepper.one() : stepper.many()).getString();
                    if (numberWidth + UNIT_GAP + font.width(unit) <= stepper.box().getWidth()) {
                        graphics.drawString(font, unit, left + SMALL + 2 + numberWidth + UNIT_GAP, y + 2 + TEXT_DROP, EditorGui.DIM, false);
                    }
                }
            }
        };
    }

    private record Stepper(IconButton minus, EditBox box, IconButton plus, Field field, int fallback, String one, String many) {
    }

    private Stepper stepper(Target target, String name, int fallback, String one, String many) {
        shownFields.add(name);
        Field field = fieldOf(target, name).orElseThrow();
        String pointer = target.field(name);
        EditBox box = textBox(field, (inner() - STEPPER_GAP) / 2 - 2 * SMALL - 4);
        box.setValue(stringAt(target, name));
        box.moveCursorToStart(false);
        box.setHint(Component.literal(Integer.toString(fallback)).withStyle(style -> style.withColor(EditorGui.DIM)));
        box.setResponder(text -> typeField(target.path(), pointer, typed(field, text)));
        IconButton minus = add(IconButton.square(SMALL, EditorIcons.MINUS, EditorGui.text("less"),
                pressed -> step(target, field, fallback, -1)).style(IconButton.Style.GHOST));
        IconButton plus = add(IconButton.square(SMALL, EditorIcons.PLUS, EditorGui.text("more"),
                pressed -> step(target, field, fallback, 1)).style(IconButton.Style.GHOST));
        return new Stepper(minus, add(box), plus, field, fallback, one, many);
    }

    private int stepperValue(Target target, Stepper stepper) {
        return numberAt(target, stepper.field().name(), stepper.fallback());
    }

    private int numberAt(Target target, String name, int fallback) {
        return value(target.path(), target.field(name)).filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsJsonPrimitive)
                .filter(JsonPrimitive::isNumber).map(JsonPrimitive::getAsInt).orElse(fallback);
    }

    private void step(Target target, Field field, int fallback, int by) {
        int next = (int) Math.max(field.min(), Math.min(field.max(), numberAt(target, field.name(), fallback) + by));
        setField(target.path(), target.field(field.name()), next == fallback ? null : new JsonPrimitive(next));
    }

    private void toggleExpanded(String key) {
        if (!expanded.remove(key)) {
            expanded.add(key);
        }
        rebuild();
    }

    private void nodeExtraRows(Target target) {
        ruleRows(target);
        linkedRows(target);
        row(previewRow(target));
        row(footer(target));
    }

    private void ruleRows(Target target) {
        row(sectionTitle(EditorGui.text("section.rules")));
        List<String> available = new ArrayList<>();
        for (String rule : RULE_GROUPS.keySet()) {
            if (fieldOf(target, rule).isEmpty() && !REQUIRE_FIELDS.containsKey(rule)) {
                continue;
            }
            String pointer = rulePointer(target, rule);
            String key = ruleKey(target, rule);
            boolean set = value(target.path(), pointer).isPresent();
            if (!set && !pendingRules.contains(key)) {
                available.add(rule);
                continue;
            }
            boolean open = !set || expanded.contains(key);
            row(ruleRow(target, rule, pointer, key));
            if (open && rule.equals(EXCLUSIVE)) {
                exclusiveRows(target);
            } else if (open) {
                row(REQUIRE_FIELDS.containsKey(rule) ? requiresRow(target, REQUIRE_FIELDS.get(rule))
                        : fieldRow(target, target.path(), pointer, fieldOf(target, rule).orElseThrow(), NEST));
            }
        }
        if (!available.isEmpty()) {
            row(buttonRow(add(new IconButton(0, 0, inner(), CONTROL, IconButton.Icon.sprite(EditorIcons.PLUS), EditorGui.text("add_rule"),
                    pressed -> pickRule(target, available, pressed)).style(IconButton.Style.LINK)), 0));
        }
    }

    private void exclusiveRows(Target target) {
        shownFields.add(EXCLUSIVE);
        HandTree tree = currentTree();
        for (String partner : GroupActions.partnersOf(tree, target.id())) {
            row(partnerRow(partner, () -> host.apply(GroupActions.leaveExclusive(currentTree(), partner), true)));
        }
        row(buttonRow(add(new IconButton(0, 0, inner() - NEST, CONTROL, IconButton.Icon.sprite(EditorIcons.PLUS), EditorGui.text("choose_skill"),
                pressed -> pickPartner(target.id(), pressed)).style(IconButton.Style.LINK)), NEST));
    }

    private HandTree currentTree() {
        return host.document().tree().orElse(HandTree.EMPTY);
    }

    private void pickPartner(String nodeId, AbstractWidget anchor) {
        HandTree tree = currentTree();
        List<String> partners = GroupActions.partnersOf(tree, nodeId);
        Map<String, String> icons = new LinkedHashMap<>();
        tree.nodes().stream()
                .filter(node -> node.mirrorOf().isEmpty() && !NodeType.ROOT.serializedName().equals(node.kind()))
                .filter(node -> !node.id().equals(nodeId) && !partners.contains(node.id()))
                .forEach(node -> icons.put(node.id(), node.icon()));
        host.pick(EditorGui.text("rule.exclusive_with.title"), List.copyOf(icons.keySet()), false,
                (graphics, id, x, y) -> IconPreview.draw(graphics, icons.get(id), x, y, EditorIcons.SIZE), this::skillName,
                anchor.getX(), anchor.getY() + CONTROL, picked -> host.apply(GroupActions.joinExclusive(currentTree(), nodeId, picked), true));
    }

    private Row partnerRow(String partner, Runnable onRemove) {
        IconButton open = add(new IconButton(0, 0, inner() - NEST - SMALL - 2, CONTROL, IconButton.Icon.NONE, Component.literal(skillName(partner)),
                pressed -> host.selectNode(partner)));
        open.setTooltip(Tooltip.create(Component.literal(partner)));
        IconButton remove = add(IconButton.square(SMALL, EditorIcons.CLOSE, EditorGui.text("remove"), pressed -> onRemove.run())
                .style(IconButton.Style.GHOST));
        return new Row() {
            public int height() {
                return ROW;
            }

            public void place(int x, int y, boolean visible) {
                open.setX(x + NEST);
                open.setY(y + 2);
                open.visible = visible;
                remove.setX(x + inner() - SMALL);
                remove.setY(y + 2);
                remove.visible = visible;
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                guides(graphics, x, y, height(), NEST);
            }
        };
    }

    private static boolean paintRuleIcon(GuiGraphics graphics, String rule, int x, int y) {
        EditorIcons.draw(graphics, EditorIcons.line(RULE_ICONS.get(rule)), x, y);
        return true;
    }

    private static String rulePointer(Target target, String rule) {
        return REQUIRE_FIELDS.containsKey(rule) ? target.pointer() + REQUIRES + "/" + rule : target.field(rule);
    }

    private static String ruleKey(Target target, String rule) {
        return "rule " + target.id() + " " + rule;
    }

    private Optional<String> ruleIssue(Target target, String pointer) {
        Optional<String> own = issueAt(target.path(), pointer).or(() -> issueAtPrefix(target.path(), pointer + "/"));
        String requires = target.pointer() + REQUIRES;
        return pointer.startsWith(requires + "/") ? own.or(() -> issueAt(target.path(), requires)) : own;
    }

    private void pickRule(Target target, List<String> available, AbstractWidget anchor) {
        PickerPopup.Guide guide = new PickerPopup.Guide(rule -> EditorGui.text("rule." + rule + ".detail").getString(),
                rule -> EditorGui.text("rule_group." + RULE_GROUPS.get(rule)).getString());
        host.pickGuided(EditorGui.text("add_rule"), available, PropertyPanel::paintRuleIcon, rule -> EditorGui.text("rule." + rule + ".title").getString(),
                guide, anchor.getX(), anchor.getY() + CONTROL, rule -> {
                    String pointer = rulePointer(target, rule);
                    if (rule.equals("toggleable")) {
                        setField(target.path(), pointer, new JsonPrimitive(true));
                        return;
                    }
                    pendingRules.add(ruleKey(target, rule));
                    rebuild();
                });
    }

    private void removeRule(Target target, String pointer, String key) {
        pendingRules.remove(key);
        expanded.remove(key);
        if (value(target.path(), pointer).isEmpty()) {
            rebuild();
        } else if (pointer.equals(target.field(EXCLUSIVE))) {
            host.apply(GroupActions.leaveExclusive(currentTree(), target.id()), true);
        } else {
            setField(target.path(), pointer, null);
        }
    }

    private Row ruleRow(Target target, String rule, String pointer, String key) {
        IconButton toggle = add(new IconButton(0, 0, inner() - SMALL - 2, ROW, IconButton.Icon.NONE, Component.empty(),
                pressed -> toggleExpanded(key)).style(IconButton.Style.LINK));
        IconButton remove = add(IconButton.square(SMALL, EditorIcons.CLOSE, EditorGui.text("remove"),
                pressed -> removeRule(target, pointer, key)).style(IconButton.Style.GHOST));
        boolean set = value(target.path(), pointer).isPresent();
        return new Row() {
            private List<FormattedCharSequence> lines = List.of();
            private List<Integer> writtenFor = List.of();

            public int height() {
                return Math.max(ROW, lines.size() * LINE + 10);
            }

            private void writeSentence() {
                int textWidth = inner() - SMALL - 10;
                List<Integer> state = List.of(System.identityHashCode(host.document()), host.document().version(), textWidth);
                if (!state.equals(writtenFor)) {
                    lines = host.font().split(ruleSentence(target, rule, pointer), textWidth);
                    writtenFor = state;
                }
            }

            public void place(int x, int y, boolean visible) {
                writeSentence();
                toggle.setX(x);
                toggle.setY(y + 1);
                toggle.setHeight(height() - 2);
                toggle.visible = visible;
                remove.setX(x + inner() - SMALL - 2);
                remove.setY(y + 3);
                remove.visible = visible;
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                graphics.fill(x, y + 1, x + inner(), y + height() - 1, CARD_FILL);
                Optional<String> issue = ruleIssue(target, pointer);
                graphics.renderOutline(x, y + 1, inner(), height() - 2, issue.isPresent() ? EditorGui.ERROR : CARD_LINE);
                if (issue.isPresent() && mouseX >= x && mouseX < x + inner() && mouseY >= y && mouseY < y + height()) {
                    host.setTooltipForNextRenderPass(font.split(Component.literal(issue.get()), 200));
                }
                int lineY = y + 6;
                for (FormattedCharSequence line : lines) {
                    graphics.drawString(font, line, x + 5, lineY, set ? Palette.TEXT : EditorGui.MUTED, false);
                    lineY += LINE;
                }
            }
        };
    }

    private Component ruleSentence(Target target, String rule, String pointer) {
        Optional<JsonElement> current = value(target.path(), pointer);
        if (current.isEmpty()) {
            return EditorGui.text("rule." + rule + ".title");
        }
        JsonElement raw = current.get();
        String plain = raw.isJsonPrimitive() ? raw.getAsString() : raw.toString();
        return switch (rule) {
            case "toggleable" -> EditorGui.text(raw.isJsonPrimitive() && raw.getAsBoolean() ? "rule.toggleable" : "rule.toggleable.off");
            case "all_of", "any_of" -> EditorGui.text("rule." + rule, skillNames(raw));
            case EXCLUSIVE -> exclusiveSentence(target.id());
            case "shape" -> EditorGui.text("rule.shape", EditorGui.text("frame." + (HandTreeJson.SHAPES.contains(plain) ? plain : "legendary")));
            case "hidden_until" -> EditorGui.text("rule.hidden_until", ReadableIds.of(plain));
            default -> EditorGui.text("rule." + rule, plain);
        };
    }

    private Component exclusiveSentence(String nodeId) {
        List<String> partners = GroupActions.partnersOf(currentTree(), nodeId);
        return partners.isEmpty() ? EditorGui.text("rule.exclusive_with.title")
                : EditorGui.text("rule.exclusive_with", String.join(", ", partners.stream().map(this::skillName).toList()));
    }

    private String skillNames(JsonElement raw) {
        List<String> terms = new ArrayList<>();
        if (raw.isJsonArray()) {
            raw.getAsJsonArray().forEach(element -> terms.add(element.getAsString()));
        } else {
            for (String part : raw.getAsString().split(",")) {
                terms.add(part.trim());
            }
        }
        return String.join(", ", terms.stream().filter(term -> !term.isEmpty()).map(term -> term.startsWith("#") ? term : skillName(term)).toList());
    }

    private String skillName(String id) {
        EditorDocument document = host.document();
        return document.locateNode(id)
                .flatMap(location -> document.file(location.path())
                        .flatMap(file -> JsonPointer.string(file, "/nodes/" + location.index() + "/name")))
                .map(name -> EditorGui.readable(name).getString())
                .orElseGet(() -> ReadableIds.of(id));
    }

    private void linkedRows(Target target) {
        List<SkillNodeDefinition> linked = host.linkedNodes(target.id());
        if (linked.isEmpty()) {
            return;
        }
        row(sectionTitle(EditorGui.text("section.linked")));
        List<IconButton> chips = linked.stream().map(node -> {
            Component name = Component.literal(EditorGui.readable(node.nameKey()).getString());
            int chipWidth = Math.min(inner(), IconButton.labelledWidth(host.font(), name));
            IconButton chip = add(new IconButton(0, 0, chipWidth, CONTROL, (graphics, x, y) -> IconPreview.draw(graphics, node.icon(), x, y, EditorIcons.SIZE),
                    name, pressed -> host.selectNode(node.id())));
            chip.setTooltip(Tooltip.create(Component.literal(node.id())));
            return chip;
        }).toList();
        chipLines(chips).forEach(line -> row(chipLine(line)));
    }

    private List<List<IconButton>> chipLines(List<IconButton> chips) {
        List<List<IconButton>> lines = new ArrayList<>();
        int lineWidth = 0;
        for (IconButton chip : chips) {
            if (lines.isEmpty() || lineWidth + chip.getWidth() > inner()) {
                lines.add(new ArrayList<>());
                lineWidth = 0;
            }
            lines.getLast().add(chip);
            lineWidth += chip.getWidth() + CHIP_GAP;
        }
        return lines;
    }

    private Row chipLine(List<IconButton> chips) {
        return new Row() {
            public int height() {
                return CONTROL + CHIP_GAP;
            }

            public void place(int x, int y, boolean visible) {
                int chipX = x;
                for (IconButton chip : chips) {
                    chip.setX(chipX);
                    chip.setY(y + CHIP_GAP);
                    chip.visible = visible;
                    chipX += chip.getWidth() + CHIP_GAP;
                }
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
            }
        };
    }

    Optional<String> playerPreviewNode() {
        return previewButton != null && previewButton.visible && previewButton.isHovered() ? Optional.of(previewNodeId) : Optional.empty();
    }

    private Row previewRow(Target target) {
        previewNodeId = target.id();
        previewButton = add(new IconButton(0, 0, inner(), CONTROL, IconButton.Icon.sprite(EditorIcons.line("eye")), EditorGui.text("player_preview"),
                pressed -> { }).style(IconButton.Style.LINK));
        return buttonRow(previewButton, 0);
    }

    private Row footer(Target target) {
        IconButton copy = add(new IconButton(0, 0, IconButton.labelledWidth(host.font(), EditorGui.text("copy_id")), CONTROL,
                IconButton.Icon.sprite(EditorIcons.COPY), EditorGui.text("copy_id"), pressed -> host.copyNodeId(target.id()))
                .style(IconButton.Style.LINK));
        IconButton delete = add(new IconButton(0, 0, IconButton.labelledWidth(host.font(), EditorGui.text("action.delete")), CONTROL,
                IconButton.Icon.sprite(EditorIcons.TRASH), EditorGui.text("action.delete"), pressed -> host.deleteNode(target.id()))
                .style(IconButton.Style.DANGER));
        return new Row() {
            public int height() {
                return ROW + 8;
            }

            public void place(int x, int y, boolean visible) {
                copy.setX(x);
                copy.setY(y + 6);
                copy.visible = visible;
                delete.setX(x + inner() - delete.getWidth());
                delete.setY(y + 6);
                delete.visible = visible;
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                graphics.fill(x, y + 1, x + inner(), y + 2, DIVIDER);
            }
        };
    }

    private Row requiresRow(Target target, Field field) {
        if (field == CLASS_POINTS_FIELD) {
            return fieldRow(target, target.path(), target.pointer() + REQUIRES + "/" + field.name(), field, 0);
        }
        shownFields.add(field.name());
        String path = target.path();
        String pointer = target.pointer() + REQUIRES + "/" + field.name();
        Optional<JsonElement> current = value(path, pointer);
        String shown = String.join(", ", terms(current));
        Component label = label(field.name());
        int controlWidth = inner() - labelWidth();
        int boxWidth = controlWidth - SMALL - 2;
        EditBox box = textBox(field, boxWidth - 8);
        box.setMaxLength(TAG_LIST_MAX_LENGTH);
        box.setValue(shown);
        box.moveCursorToStart(false);
        box.setHint(EditorGui.text("none").withStyle(style -> style.withColor(Palette.faint())));
        box.setResponder(text -> host.type(new EditorOperation.SetField(path, pointer, termsArray(text))));
        add(box);
        IconButton onMap = add(IconButton.square(SMALL, EditorIcons.MOVE, EditorGui.text("choose_on_map"),
                pressed -> host.pickSkillsOnMap(target.id(), () -> Set.copyOf(terms(value(path, pointer))),
                        picked -> setField(path, pointer, toggled(terms(value(path, pointer)), picked)))));
        onMap.setTooltip(Tooltip.create(EditorGui.text("choose_on_map")));
        Control control = new Control(box, onMap, boxWidth + 2);
        return new Row() {
            public int height() {
                return ROW;
            }

            public void place(int x, int y, boolean visible) {
                control.place(x + labelWidth(), y + 2, visible);
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                Optional<String> issue = ruleIssue(target, pointer);
                boolean error = issue.isPresent();
                graphics.drawString(font, EditorGui.clip(font, label.getString(), labelWidth() - 4), x, y + 6,
                        error ? EditorGui.ERROR : Palette.textDim(), false);
                int controlX = x + labelWidth();
                EditorGui.field(graphics, controlX, y + 2, boxWidth, CONTROL, error);
                boolean overLabel = mouseX >= x && mouseX < controlX && mouseY >= y && mouseY < y + height();
                boolean overRow = mouseX >= x && mouseX < x + inner() && mouseY >= y && mouseY < y + height();
                if (error && overRow) {
                    host.setTooltipForNextRenderPass(font.split(Component.literal(issue.get()), 200));
                } else if (overLabel) {
                    Labels.hint(field.name()).ifPresent(hint -> host.setTooltipForNextRenderPass(font.split(hint, 200)));
                }
            }
        };
    }

    private static List<String> terms(Optional<JsonElement> current) {
        List<String> terms = new ArrayList<>();
        current.filter(JsonElement::isJsonArray).ifPresent(array -> array.getAsJsonArray().forEach(element -> {
            if (element.isJsonPrimitive()) {
                terms.add(element.getAsString());
            }
        }));
        return terms;
    }

    private static JsonElement toggled(List<String> terms, String picked) {
        if (!terms.remove(picked)) {
            terms.add(picked);
        }
        return termsArray(String.join(",", terms));
    }

    private static JsonElement termsArray(String text) {
        JsonArray array = new JsonArray();
        for (String part : text.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                array.add(trimmed);
            }
        }
        return array.isEmpty() ? null : array;
    }

    private Row fieldRow(Target target, String path, String pointer, Field field, int indent) {
        shownFields.add(field.name());
        Optional<JsonElement> current = value(path, pointer);
        String shown = current.filter(JsonElement::isJsonPrimitive).map(element -> shown(field, element)).orElse("");
        Component label = target != null && target.schema() == EntrySchema.NODE && field.name().equals("text") ? EditorGui.text("field.description") : label(field.name());
        int controlWidth = inner() - labelWidth() - indent;
        Control control = control(target, path, pointer, field, current, shown, controlWidth);
        return new Row() {
            public int height() {
                return ROW;
            }

            public void place(int x, int y, boolean visible) {
                control.place(x + indent + labelWidth(), y + 2, visible);
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                boolean error = hasError(path, pointer, field);
                guides(graphics, x, y, height(), indent);
                graphics.drawString(font, EditorGui.clip(font, label.getString(), labelWidth() - 4), x + indent, y + 6,
                        error ? EditorGui.ERROR : Palette.textDim(), false);
                int controlX = x + indent + labelWidth();
                if (control.main() instanceof EditBox box) {
                    int boxWidth = control.extra() == null ? controlWidth : control.extraOffset() - 2;
                    EditorGui.field(graphics, controlX, y + 2, boxWidth, CONTROL, error);
                    suffix(font, box, field, unitOf(path, pointer, field), error).ifPresent(text -> graphics.drawString(font, text,
                            controlX + boxWidth - font.width(text) - 4, y + 6, error ? EditorGui.ERROR : Palette.textDim(), false));
                }
                if (control.main() == null) {
                    graphics.drawString(font, EditorGui.clip(font, shown, controlWidth), controlX, y + 6, Palette.textDim(), false);
                }
                boolean overLabel = mouseX >= x + indent && mouseX < controlX && mouseY >= y && mouseY < y + height();
                boolean overRow = mouseX >= x && mouseX < x + inner() && mouseY >= y && mouseY < y + height();
                if (error && overRow) {
                    issueAt(path, pointer).ifPresent(issue -> host.setTooltipForNextRenderPass(font.split(Component.literal(issue), 200)));
                } else if (overLabel) {
                    Labels.hint(field.name()).ifPresent(hint -> host.setTooltipForNextRenderPass(font.split(hint, 200)));
                }
            }
        };
    }

    private Control control(Target target, String path, String pointer, Field field, Optional<JsonElement> current, String shown, int width) {
        if (field.kind() == Kind.READ_ONLY) {
            return Control.NONE;
        }
        if (field.kind() == Kind.BOOLEAN) {
            boolean on = current.filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsBoolean).orElse(false);
            IconButton.Icon icon = IconButton.Icon.sprite(on ? EditorIcons.CHECK : EditorIcons.CLOSE);
            return new Control(add(new IconButton(0, 0, width, CONTROL, icon, EditorGui.text(on ? "yes" : "no"),
                    button -> setField(path, pointer, new JsonPrimitive(!on)))), null, 0);
        }
        if (Choices.isPicked(field) && field.kind() != Kind.TEXT && field.kind() != Kind.COLOR) {
            IconPreview.Painter painter = IconPreview.of(field.kind(), host.document());
            Component label = shown.isEmpty() ? EditorGui.text(field.kind() == Kind.CLASS ? "no_class" : field.optional() ? "default" : "choose")
                    : Component.literal(Labels.of(field.kind(), shown, host.document()));
            IconButton button = add(new IconButton(0, 0, width, CONTROL, (graphics, x, y) -> !shown.isEmpty() && painter.paint(graphics, shown, x, y),
                    label, pressed -> openPicker(target, path, pointer, field, pressed)).quiet(shown.isEmpty()));
            if (!shown.isEmpty()) {
                button.setTooltip(Tooltip.create(Component.literal(shown)));
            }
            return new Control(button, null, 0);
        }
        boolean picked = Choices.isPicked(field);
        int boxWidth = picked ? width - SMALL - 2 : width;
        EditBox box = textBox(field, boxWidth - 8);
        Unit unit = unitOf(path, pointer, field);
        boolean prose = field.kind() == Kind.TEXT && field.choices().isEmpty();
        EditableText text = prose ? EditableText.of(shown) : new EditableText(shown, shown);
        box.setValue(unit.show(text.shown()));
        box.moveCursorToStart(false);
        if (field.optional()) {
            box.setHint(EditorGui.text(field.kind() == Kind.TEXT ? "optional" : "default").withStyle(style -> style.withColor(Palette.faint())));
        }
        box.setFormatter((visible, start) -> visible.isEmpty() ? FormattedCharSequence.EMPTY : readable(box, field)
                .map(readable -> FormattedCharSequence.forward(host.font().plainSubstrByWidth(readable, box.getInnerWidth()),
                        Style.EMPTY))
                .orElseGet(() -> FormattedCharSequence.forward(visible, Style.EMPTY)));
        box.setResponder(typed -> typeField(path, pointer, typed(field, unit.store(text.store(typed)))));
        add(box);
        if (!picked) {
            return new Control(box, null, 0);
        }
        IconButton.Icon moreIcon = field.kind() == Kind.COLOR
                ? (graphics, x, y) -> HexColor.swatch(graphics, box.getValue(), x, y)
                : IconButton.Icon.sprite(EditorIcons.SEARCH);
        IconButton more = add(new IconButton(0, 0, SMALL, SMALL, moreIcon, EditorGui.text("choose"),
                pressed -> openPicker(target, path, pointer, field, pressed)));
        return new Control(box, more, boxWidth + 2);
    }

    private EditBox textBox(Field field, int boxWidth) {
        EditBox box = new EditBox(host.font(), 0, 0, boxWidth, CONTROL - TEXT_DROP, Component.literal(field.name())) {
            @Override
            public void setFocused(boolean focused) {
                super.setFocused(focused);
                if (!focused) {
                    moveCursorToStart(false);
                }
            }
        };
        box.setBordered(false);
        box.setMaxLength(GraphParser.MAX_TEXT);
        return box;
    }

    private void openPicker(Target target, String path, String pointer, Field field, AbstractWidget anchor) {
        if (field.kind() == Kind.ICON) {
            openIconPicker(target, path, pointer, field, anchor);
            return;
        }
        EditorDocument document = host.document();
        if (field.kind() == Kind.ATTRIBUTE && !field.optional()) {
            Function<String, String> name = raw -> Labels.of(Kind.ATTRIBUTE, raw, document);
            host.pickGuided(label(field.name()), AttributeGroups.sorted(Choices.of(field, document), name), IconPreview.of(field.kind(), document),
                    name, new PickerPopup.Guide(Labels::attributeDetail, AttributeGroups::group), anchor.getX(), anchor.getY() + CONTROL,
                    picked -> setField(path, pointer, typed(field, picked)));
            return;
        }
        host.pick(label(field.name()), Choices.of(field, document), field.optional(), IconPreview.of(field.kind(), document),
                raw -> Labels.of(field.kind(), raw, document), anchor.getX(), anchor.getY() + CONTROL, picked -> {
                    if (target != null && target.schema() == EntrySchema.NODE && field.name().equals("class")) {
                        host.apply(new EditorOperation.SetNodeClass(target.id(), picked.isEmpty() ? Optional.empty() : Optional.of(picked)), true);
                        host.selectNode(target.id());
                        return;
                    }
                    setField(path, pointer, typed(field, picked));
                });
    }

    private void openIconPicker(Target target, String path, String pointer, Field field, AbstractWidget anchor) {
        String current = value(path, pointer).filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsString).orElse("");
        Optional<String> classId = target == null ? Optional.empty()
                : value(target.path(), target.field("class")).filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsString);
        boolean nodeIcon = target != null && target.schema() == EntrySchema.NODE && pointer.equals(target.field("icon"));
        host.pickIcon(current, classId, nodeIcon, anchor.getX(), anchor.getY() + CONTROL, picked -> setField(path, pointer, typed(field, picked)));
    }

    private static Optional<String> readable(EditBox box, Field field) {
        String raw = box.getValue();
        if (box.isFocused() || raw.isEmpty() || field.isNumeric()) {
            return Optional.empty();
        }
        if (field.choices().contains(raw)) {
            return Optional.of(Labels.value(raw));
        }
        return I18n.exists(raw) ? Optional.of(I18n.get(raw)) : Optional.empty();
    }

    private static Optional<String> suffix(Font font, EditBox box, Field field, Unit unit, boolean error) {
        String text = box.getValue().trim();
        String extra = null;
        if (field.isNumeric() && error && unit == Unit.NONE) {
            extra = bounds(field);
        } else if (!text.isEmpty() && unit != Unit.NONE) {
            extra = unit.symbol();
        }
        boolean fits = extra != null && font.width(text) + font.width(extra) + 12 <= box.getWidth();
        return fits ? Optional.of(extra) : Optional.empty();
    }

    private enum Unit {
        NONE(""), SECONDS("s"), PERCENT("%");

        private final String symbol;

        Unit(String symbol) {
            this.symbol = symbol;
        }

        String symbol() {
            return symbol;
        }

        String show(String raw) {
            return this == NONE ? raw : convert(raw, number -> this == SECONDS
                    ? number.divide(BigDecimal.valueOf(TICKS_PER_SECOND)) : number.movePointRight(2));
        }

        String store(String typed) {
            return this == NONE ? typed : convert(typed, number -> this == SECONDS
                    ? BigDecimal.valueOf(Math.round(number.doubleValue() * TICKS_PER_SECOND)) : number.movePointLeft(2));
        }

        private static String convert(String text, UnaryOperator<BigDecimal> change) {
            try {
                return change.apply(new BigDecimal(text.trim().replace(',', '.'))).stripTrailingZeros().toPlainString();
            } catch (NumberFormatException | ArithmeticException notANumber) {
                return text;
            }
        }
    }

    private Unit unitOf(String path, String pointer, Field field) {
        if (field.name().endsWith(TICKS)) {
            return Unit.SECONDS;
        }
        Optional<JsonElement> owner = value(path, pointer.substring(0, pointer.lastIndexOf('/')));
        if (field.name().equals("cap")) {
            String special = owner.map(PropertyPanel::typeOf).orElse("");
            return special.equals("break_streak") ? Unit.SECONDS : PERCENT_CAPS.contains(special) ? Unit.PERCENT : Unit.NONE;
        }
        if (!field.name().equals("amount")) {
            return Unit.NONE;
        }
        String operation = owner.filter(JsonElement::isJsonObject).map(element -> element.getAsJsonObject().get("operation"))
                .filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsString).orElse("");
        boolean percent = owner.map(PropertyPanel::typeOf).filter(PERCENT_TYPES::contains).isPresent() || operation.startsWith("add_multiplied");
        return percent ? Unit.PERCENT : Unit.NONE;
    }

    private static void guides(GuiGraphics graphics, int x, int y, int height, int indent) {
        for (int depth = NEST; depth <= indent; depth += NEST) {
            int guideX = x + depth - NEST / 2 - 1;
            graphics.fill(guideX, y, guideX + 1, y + height, GUIDE);
        }
    }

    private static JsonElement typed(Field field, String text) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (field.kind() == Kind.COLOR) {
            return HexColor.parse(trimmed).<JsonElement>map(JsonPrimitive::new).orElseGet(() -> new JsonPrimitive(trimmed));
        }
        if (field.isNumeric()) {
            try {
                double value = Double.parseDouble(trimmed.replace(',', '.'));
                if (!Double.isFinite(value)) {
                    return new JsonPrimitive(trimmed);
                }
                return field.kind() == Kind.INTEGER && value == Math.rint(value) ? new JsonPrimitive((long) value) : new JsonPrimitive(value);
            } catch (NumberFormatException notANumber) {
                return new JsonPrimitive(trimmed);
            }
        }
        return new JsonPrimitive(text);
    }

    private static String shown(Field field, JsonElement element) {
        boolean number = element.getAsJsonPrimitive().isNumber();
        return field.kind() == Kind.COLOR && number ? HexColor.format(element.getAsInt()) : element.getAsString();
    }

    private boolean hasError(String path, String pointer, Field field) {
        if (issueAt(path, pointer).isPresent()) {
            return true;
        }
        if (!field.isNumeric()) {
            return false;
        }
        Optional<JsonElement> value = value(path, pointer);
        if (value.isEmpty()) {
            return !field.optional();
        }
        JsonElement element = value.get();
        return !(element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber() && field.accepts(element.getAsDouble()));
    }

    private Optional<String> issueAt(String path, String pointer) {
        ensureErrorsIndexed();
        return Optional.ofNullable(errors.get(path + "#" + pointer));
    }

    private Optional<String> issueAtPrefix(String path, String prefix) {
        ensureErrorsIndexed();
        String keyPrefix = path + "#" + prefix;
        return errors.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(keyPrefix))
                .map(Map.Entry::getValue)
                .findFirst();
    }

    private void ensureErrorsIndexed() {
        List<LocalIssues.Located> issues = host.issues();
        if (issues != indexedIssues) {
            indexedIssues = issues;
            errors = new HashMap<>();
            issues.stream().filter(LocalIssues.Located::isError)
                    .forEach(located -> errors.putIfAbsent(located.path() + "#" + located.pointer(),
                            ReportLines.messageText(located.issue().message()).getString()));
        }
    }

    private static Component label(String field) {
        return Component.translatableWithFallback(FIELD_KEY + field, field);
    }

    private static String bounds(Field field) {
        if (field.min() == -field.max()) {
            return "±" + trim(field.max());
        }
        return (field.exclusiveMin() ? ">" : "") + trim(field.min()) + "–" + trim(field.max());
    }

    private static String trim(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }

    private Optional<JsonElement> value(String path, String pointer) {
        if (groupDraft != null && DRAFT_PATH.equals(path)) {
            return JsonPointer.get(groupDraft.root(), pointer);
        }
        return host.document().file(path).flatMap(file -> JsonPointer.get(file, pointer));
    }

    private void setField(String path, String pointer, JsonElement value) {
        if (groupDraft != null && DRAFT_PATH.equals(path)) {
            JsonPointer.set(groupDraft.root(), pointer, value);
            rebuild();
            return;
        }
        host.apply(new EditorOperation.SetField(path, pointer, value), true);
    }

    private void typeField(String path, String pointer, JsonElement value) {
        if (groupDraft != null && DRAFT_PATH.equals(path)) {
            JsonPointer.set(groupDraft.root(), pointer, value);
            return;
        }
        host.type(new EditorOperation.SetField(path, pointer, value));
    }

    private void buildGroup(Group shown) {
        row(sectionTitle(EditorGui.text("group.title", shown.size())));
        shown.actions().forEach(action -> row(buttonRow(add(new IconButton(0, 0, inner(), CONTROL, IconButton.Icon.sprite(action.icon()),
                action.label(), pressed -> action.action().run()).style(action.icon().equals(EditorIcons.TRASH)
                ? IconButton.Style.DANGER : IconButton.Style.SECONDARY)), 0)));
        row(note(EditorGui.text("group.one_of_them")));
    }

    private Row note(Component text) {
        List<FormattedCharSequence> lines = host.font().split(text, inner());
        return new Row() {
            public int height() {
                return lines.size() * LINE + 8;
            }

            public void place(int x, int y, boolean visible) {
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                int lineY = y + 6;
                for (FormattedCharSequence line : lines) {
                    graphics.drawString(font, line, x, lineY, EditorGui.MUTED, false);
                    lineY += LINE;
                }
            }
        };
    }

    private void buildGroupEffect(GroupEffectDraft draft) {
        row(sectionTitle(EditorGui.text("group.add_effect")));
        card = 0;
        row(effectSentenceRow(DRAFT_PATH, DRAFT_POINTER));
        String type = value(DRAFT_PATH, DRAFT_POINTER).map(PropertyPanel::typeOf).orElse("");
        row(typeRow(DRAFT_PATH, DRAFT_POINTER, EditorGui.text("effect.type"), EffectSchema.EFFECTS, type, false, 0));
        Optional.ofNullable(EffectSchema.EFFECTS.get(type)).ifPresent(fields -> fieldsWithNesting(DRAFT_PATH, DRAFT_POINTER, fields, 0));
        card = -1;
        row(gap());
        row(buttonRow(add(new IconButton(0, 0, inner(), CONTROL, IconButton.Icon.sprite(EditorIcons.CHECK),
                EditorGui.text("group.apply_effect_to_all", draft.targetIds().size()), pressed -> {
                    JsonObject result = value(DRAFT_PATH, DRAFT_POINTER)
                            .filter(JsonElement::isJsonObject)
                            .map(element -> element.getAsJsonObject().deepCopy())
                            .orElseGet(JsonObject::new);
                    groupDraft = null;
                    draft.onApply().accept(result);
                })), 0));
        row(buttonRow(add(new IconButton(0, 0, inner(), CONTROL, IconButton.Icon.sprite(EditorIcons.CLOSE),
                EditorGui.text("start.cancel"), pressed -> {
                    groupDraft = null;
                    draft.onCancel().run();
                }).quiet(true)), 0));
    }

    private Row effectSentenceRow(String path, String pointer) {
        EffectSentence sentence = new EffectSentence();
        return new Row() {
            private List<FormattedCharSequence> lines = List.of();
            private int color = Palette.textDim();

            public int height() {
                return Math.max(ROW, lines.size() * LINE + 8);
            }

            public void place(int x, int y, boolean visible) {
                Optional<SkillTexts.EffectLine> line = value(path, pointer).flatMap(sentence::of);
                Component text = line.<Component>map(SkillTexts.EffectLine::text).orElseGet(() -> EditorGui.text("effect.incomplete"));
                List<FormattedCharSequence> wrapped = host.font().split(text, inner() - 4);
                lines = wrapped.subList(0, Math.min(SENTENCE_LINES, wrapped.size()));
                color = line.map(found -> switch (found.tone()) {
                    case COST -> EditorGui.ERROR;
                    case GAIN -> Palette.GAIN;
                    case NEUTRAL -> Palette.TEXT;
                }).orElse(Palette.textDim());
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                int lineY = y + 6;
                for (FormattedCharSequence line : lines) {
                    graphics.drawString(font, line, x + 2, lineY, color, true);
                    lineY += LINE;
                }
            }
        };
    }

    private void effectRows(Target target, String path, String arrayPointer) {
        JsonElement effects = value(path, arrayPointer).orElseGet(JsonArray::new);
        int count = effects.isJsonArray() ? effects.getAsJsonArray().size() : 0;
        row(sectionTitle(EditorGui.text("section.effects")));
        for (int index = 0; index < count; index++) {
            String pointer = arrayPointer + "/" + index;
            String type = typeOf(effects.getAsJsonArray().get(index));
            effectCards.add(new EffectCard(target.id(), path, arrayPointer, index, count));
            card = effectCards.size() - 1;
            String key = path + pointer;
            boolean open = expanded.contains(key);
            row(effectTitle(path, pointer, arrayPointer, index, open, () -> toggleExpanded(key)));
            if (open) {
                row(typeRow(path, pointer, EditorGui.text("effect.type"), EffectSchema.EFFECTS, type, false, 0));
                Optional.ofNullable(EffectSchema.EFFECTS.get(type)).ifPresent(fields -> fieldsWithNesting(path, pointer, fields, 0));
            }
            card = -1;
            row(gap());
        }
        row(buttonRow(add(new IconButton(0, 0, inner(), CONTROL, IconButton.Icon.sprite(EditorIcons.PLUS), EditorGui.text("add_effect"),
                pressed -> pickAndAddEffect(target.id(), path, arrayPointer, pressed)).style(IconButton.Style.LINK)), 0));
    }

    private Row effectTitle(String path, String pointer, String arrayPointer, int index, boolean open, Runnable toggle) {
        EffectSentence sentence = new EffectSentence();
        IconButton expand = add(new IconButton(0, 0, inner() - SMALL - 2, ROW, IconButton.Icon.NONE, Component.empty(),
                pressed -> toggle.run()).style(IconButton.Style.LINK));
        IconButton remove = add(IconButton.square(SMALL, EditorIcons.TRASH, EditorGui.text("remove"),
                pressed -> removeEffect(path, arrayPointer, index)).style(IconButton.Style.GHOST));
        return new Row() {
            private List<FormattedCharSequence> lines = List.of();
            private int color = Palette.textDim();

            public int height() {
                return Math.max(ROW, lines.size() * LINE + 8);
            }

            public void place(int x, int y, boolean visible) {
                Optional<SkillTexts.EffectLine> line = value(path, pointer).flatMap(sentence::of);
                Component text = line.<Component>map(SkillTexts.EffectLine::text).orElseGet(() -> EditorGui.text("effect.incomplete"));
                List<FormattedCharSequence> wrapped = host.font().split(text, inner() - SMALL - EditorIcons.SMALL_SIZE - 8);
                lines = wrapped.subList(0, Math.min(SENTENCE_LINES, wrapped.size()));
                color = line.map(found -> switch (found.tone()) {
                    case COST -> EditorGui.ERROR;
                    case GAIN -> Palette.GAIN;
                    case NEUTRAL -> Palette.TEXT;
                }).orElse(Palette.textDim());
                expand.setX(x);
                expand.setY(y);
                expand.setHeight(height());
                expand.visible = visible;
                remove.setX(x + inner() - SMALL);
                remove.setY(y + 2);
                remove.visible = visible;
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                EditorIcons.draw(graphics, open ? EditorIcons.DOWN : EditorIcons.CHEVRON, x, y + 4, EditorIcons.SMALL_SIZE);
                int lineY = y + 6;
                for (FormattedCharSequence line : lines) {
                    graphics.drawString(font, line, x + EditorIcons.SMALL_SIZE + 4, lineY, color, false);
                    lineY += LINE;
                }
            }
        };
    }

    private void fieldsWithNesting(String path, String pointer, List<Field> fields, int indent) {
        for (Field field : fields) {
            String fieldPointer = pointer + "/" + field.name();
            if (!field.isNested()) {
                row(fieldRow(null, path, fieldPointer, field, indent));
                continue;
            }
            Map<String, List<Field>> types = field.kind() == Kind.ACTION ? EffectSchema.ACTIONS : EffectSchema.CONDITIONS;
            Optional<JsonElement> nested = value(path, fieldPointer);
            ResourceLocation icon = EditorIcons.field(field.name()).orElse(EditorIcons.PLUS);
            if (nested.isEmpty() && field.optional()) {
                row(buttonRow(add(new IconButton(0, 0, inner() - indent, CONTROL, IconButton.Icon.sprite(icon), EditorGui.text("add_" + field.name()),
                        pressed -> setField(path, fieldPointer, EffectSchema.typeOnly(types.keySet().iterator().next())))
                        .quiet(true)), indent));
                continue;
            }
            String type = nested.map(PropertyPanel::typeOf).orElse("");
            row(typeRow(path, fieldPointer, label(field.name()), types, type, field.optional(), indent));
            Optional.ofNullable(types.get(type)).ifPresent(nestedFields -> fieldsWithNesting(path, fieldPointer, nestedFields, indent + NEST));
        }
    }

    private Row typeRow(String path, String pointer, Component title, Map<String, List<Field>> types, String type,
                        boolean removable, int indent) {
        int width = inner() - labelWidth() - indent - (removable ? SMALL + 2 : 0);
        Component label = type.isEmpty() ? EditorGui.text("choose") : Component.literal(Labels.value(type));
        IconButton picker = add(new IconButton(0, 0, width, CONTROL, (graphics, x, y) -> paintEffectOption(graphics, type, x, y), label,
                pressed -> pickType(title, types, pressed, picked -> setField(path, pointer, retyped(path, pointer, types, picked)))));
        if (!type.isEmpty()) {
            picker.setTooltip(Tooltip.create(Component.literal(type)));
        }
        IconButton remove = removable ? add(IconButton.square(SMALL, EditorIcons.TRASH, EditorGui.text("remove"),
                pressed -> setField(path, pointer, null))) : null;
        return new Row() {
            public int height() {
                return ROW;
            }

            public void place(int x, int y, boolean visible) {
                picker.setX(x + indent + labelWidth());
                picker.setY(y + 2);
                picker.visible = visible;
                if (remove != null) {
                    remove.setX(x + inner() - SMALL);
                    remove.setY(y + 2);
                    remove.visible = visible;
                }
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                guides(graphics, x, y, height(), indent);
                graphics.drawString(font, EditorGui.clip(font, title.getString(), labelWidth() - 4), x + indent, y + 6, EditorGui.DIM, false);
            }
        };
    }

    private void pickType(Component title, Map<String, List<Field>> types, AbstractWidget anchor, Consumer<String> onPick) {
        if (types == EffectSchema.EFFECTS) {
            pickEffectOption(title, effectTypes(), anchor.getX(), anchor.getY() + CONTROL, onPick);
            return;
        }
        host.pick(title, List.copyOf(types.keySet()), false, IconPreview::value, Labels::value, anchor.getX(), anchor.getY() + CONTROL, onPick);
    }

    private JsonObject retyped(String path, String pointer, Map<String, List<Field>> types, String type) {
        JsonObject old = value(path, pointer).filter(JsonElement::isJsonObject).map(JsonElement::getAsJsonObject).orElseGet(JsonObject::new);
        return EffectSchema.retyped(old, types, type);
    }

    private static String typeOf(JsonElement element) {
        return JsonPointer.string(element, "type").orElse("");
    }

    private Row buttonRow(AbstractWidget button, int indent) {
        return new Row() {
            public int height() {
                return ROW;
            }

            public void place(int x, int y, boolean visible) {
                button.setX(x + indent);
                button.setY(y + 2);
                button.visible = visible;
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                guides(graphics, x, y, height(), indent);
            }
        };
    }

    private void pickAndAddEffect(String nodeId, String path, String arrayPointer, AbstractWidget anchor) {
        pickEffect(EditorGui.text("add_effect"), anchor.getX(), anchor.getY() + CONTROL,
                effect -> appendEffect(nodeId, path, arrayPointer, effect));
    }

    void pickEffect(Component title, int x, int y, Consumer<JsonObject> onPick) {
        List<String> options = new ArrayList<>(EffectRecipes.ids());
        options.addAll(effectTypes());
        pickEffectOption(title, options, x, y,
                picked -> onPick.accept(EffectRecipes.isRecipe(picked) ? EffectRecipes.effect(picked) : EffectSchema.defaultEffect(picked)));
    }

    private static List<String> effectTypes() {
        List<String> known = EffectSchema.types().stream().map(EffectSchema.Type::id).toList();
        List<String> ordered = new ArrayList<>(EFFECT_GROUPS.keySet());
        ordered.retainAll(known);
        known.stream().filter(type -> !ordered.contains(type)).forEach(ordered::add);
        return ordered;
    }

    private void pickEffectOption(Component title, List<String> options, int x, int y, Consumer<String> onPick) {
        PickerPopup.Guide guide = new PickerPopup.Guide(PropertyPanel::effectDetail,
                option -> EditorGui.text("effect_group." + effectGroup(option)).getString());
        host.pickGuided(title, options, PropertyPanel::paintEffectOption,
                option -> EditorGui.textOr(effectOptionKey(option), Labels.value(option)).getString(), guide, x, y, onPick);
    }

    private static String effectGroup(String option) {
        if (EffectRecipes.isRecipe(option)) {
            return "recipes";
        }
        return SpecialEffects.contains(option) ? "legendary" : EFFECT_GROUPS.getOrDefault(option, "other");
    }

    private static String effectDetail(String option) {
        if (SpecialEffects.contains(option)) {
            return new EffectSentence().of(EffectSchema.defaultEffect(option)).map(line -> line.text().getString()).orElse("");
        }
        return EditorGui.textOr(effectOptionKey(option) + ".detail", "").getString();
    }

    private static String effectOptionKey(String option) {
        return EffectRecipes.isRecipe(option) ? "effect_recipe." + EffectRecipes.name(option) : "effect_pick." + option;
    }

    private static boolean paintEffectOption(GuiGraphics graphics, String option, int x, int y) {
        if (EffectRecipes.isRecipe(option)) {
            return IconPreview.draw(graphics, EffectSchema.iconOf(EffectRecipes.effect(option)), x, y, EditorIcons.SIZE);
        }
        if (SpecialEffects.contains(option)) {
            return IconPreview.draw(graphics, EffectSchema.iconOf(EffectSchema.defaultEffect(option)), x, y, EditorIcons.SIZE);
        }
        return IconPreview.value(graphics, option, x, y);
    }

    private void appendEffect(String nodeId, String path, String arrayPointer, JsonObject effect) {
        int index = value(path, arrayPointer).filter(JsonElement::isJsonArray).map(element -> element.getAsJsonArray().size()).orElse(0);
        expanded.add(path + arrayPointer + "/" + index);
        if (nodeId != null) {
            host.apply(new EditorOperation.AppendNodeEffect(nodeId, effect), true);
            return;
        }
        JsonArray effects = value(path, arrayPointer).filter(JsonElement::isJsonArray).map(element -> element.getAsJsonArray().deepCopy())
                .orElseGet(JsonArray::new);
        effects.add(effect.deepCopy());
        host.apply(new EditorOperation.SetField(path, arrayPointer, effects), true);
    }

    private void openEffectMenu(EffectCard card, double mouseX, double mouseY) {
        List<ContextMenu.Item> items = new ArrayList<>();
        if (card.index() > 0) {
            items.add(new ContextMenu.Item(EditorIcons.UP, EditorGui.text("move_up"),
                    () -> moveEffect(card.nodeId(), card.path(), card.arrayPointer(), card.index(), -1)));
        }
        if (card.index() < card.count() - 1) {
            items.add(new ContextMenu.Item(EditorIcons.DOWN, EditorGui.text("move_down"),
                    () -> moveEffect(card.nodeId(), card.path(), card.arrayPointer(), card.index(), 1)));
        }
        items.add(new ContextMenu.Item(EditorIcons.field("icon").orElse(EditorIcons.PLUS),
                EditorGui.text("effect.use_as_icon"), () -> useEffectAsIcon(card)));
        items.add(new ContextMenu.Item(EditorIcons.COPY,
                EditorGui.text("effect.duplicate"), () -> duplicateEffect(card)));
        items.add(new ContextMenu.Item(EditorIcons.TRASH,
                EditorGui.text("effect.delete"), () -> removeEffect(card.path(), card.arrayPointer(), card.index())));
        host.openMenu(items, mouseX, mouseY);
    }

    private void useEffectAsIcon(EffectCard card) {
        value(card.path(), card.arrayPointer() + "/" + card.index())
                .filter(JsonElement::isJsonObject)
                .map(JsonElement::getAsJsonObject)
                .ifPresent(effectJson -> host.apply(
                        new EditorOperation.SetNodeField(card.nodeId(), "icon", new JsonPrimitive(EffectSchema.iconOf(effectJson))), true));
    }

    private void duplicateEffect(EffectCard card) {
        value(card.path(), card.arrayPointer()).filter(JsonElement::isJsonArray).map(element -> element.getAsJsonArray().deepCopy())
                .ifPresent(effects -> {
                    if (card.index() < 0 || card.index() >= effects.size()) {
                        return;
                    }
                    JsonElement copy = effects.get(card.index()).deepCopy();
                    List<JsonElement> items = new ArrayList<>(effects.size() + 1);
                    effects.forEach(items::add);
                    items.add(card.index() + 1, copy);
                    JsonArray updated = new JsonArray();
                    items.forEach(updated::add);
                    host.apply(new EditorOperation.SetField(card.path(), card.arrayPointer(), updated), true);
                });
    }

    private void removeEffect(String path, String arrayPointer, int index) {
        forgetExpandedEffects(path, arrayPointer);
        value(path, arrayPointer).filter(JsonElement::isJsonArray).map(element -> element.getAsJsonArray().deepCopy()).ifPresent(effects -> {
            if (index >= effects.size()) {
                return;
            }
            effects.remove(index);
            host.apply(new EditorOperation.SetField(path, arrayPointer, effects), true);
        });
    }

    private void forgetExpandedEffects(String path, String arrayPointer) {
        expanded.removeIf(key -> key.startsWith(path + arrayPointer + "/"));
    }

    private void moveEffect(String nodeId, String path, String arrayPointer, int index, int direction) {
        forgetExpandedEffects(path, arrayPointer);
        if (nodeId != null) {
            host.apply(new EditorOperation.MoveNodeEffect(nodeId, index, direction), true);
            return;
        }
        value(path, arrayPointer).filter(JsonElement::isJsonArray).map(element -> element.getAsJsonArray().deepCopy()).ifPresent(effects -> {
            int target = index + direction;
            if (target < 0 || target >= effects.size()) {
                return;
            }
            JsonElement moved = effects.get(index);
            effects.set(index, effects.get(target));
            effects.set(target, moved);
            host.apply(new EditorOperation.SetField(path, arrayPointer, effects), true);
        });
    }

    private <T extends AbstractWidget> T add(T widget) {
        widgets.add(widget);
        widget.visible = false;
        return host.add(widget);
    }
}
