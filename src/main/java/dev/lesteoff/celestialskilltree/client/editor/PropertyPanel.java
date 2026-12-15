package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.screen.HudSprites;
import dev.lesteoff.celestialskilltree.client.screen.SkillTexts;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.editor.EffectSchema.Field;
import dev.lesteoff.celestialskilltree.editor.EffectSchema.Kind;
import dev.lesteoff.celestialskilltree.editor.EntrySchema;
import dev.lesteoff.celestialskilltree.editor.EntryTemplates;
import dev.lesteoff.celestialskilltree.editor.JsonPointer;
import dev.lesteoff.celestialskilltree.editor.LocalIssues;
import dev.lesteoff.celestialskilltree.editor.NodeSources;
import dev.lesteoff.celestialskilltree.editor.NodeSources.Source;
import dev.lesteoff.celestialskilltree.editor.ReadableIds;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.text.EffectPhrases;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

final class PropertyPanel {
    private static final int MIN_WIDTH = 190;
    private static final int MAX_WIDTH = 290;
    private static final int NARROW = 600;
    private static final double SCREEN_SHARE = 0.38;
    private static final double NARROW_SHARE = 0.45;
    private static final int PAD = 8;
    private static final int ROW = 20;
    private static final int CONTROL = 16;
    private static final int LABEL = 92;
    private static final int TEXT_DROP = 4;
    private static final int LABEL_TEXT = EditorIcons.SIZE + 4;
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
    private static final int DIVIDER = 0x40FFFFFF;
    private static final int CARD_FILL = 0x1E6EC8DC;
    private static final int CARD_LINE = 0x606EC8DC;
    private static final int SCROLL_TRACK = 0x30FFFFFF;
    private static final int SCROLL_THUMB = 0xA06EC8DC;
    private static final double TICKS_PER_SECOND = 20;
    private static final String TICKS = "_ticks";
    private static final String EFFECTS = NodeSources.EFFECTS;
    private static final String FIELD_KEY = "gui.celestialskilltree.editor.field.";

    interface Host {
        EditorDocument document();

        Font font();

        void apply(EditorOperation operation, boolean structural);

        void type(EditorOperation.SetField field);

        void pick(Component title, List<String> options, boolean optional, IconPreview.Painter painter, Function<String, String> label, int x,
                  int y, Consumer<String> onPick);

        List<LocalIssues.Located> issues();

        void select(List<Source> sources);

        <T extends AbstractWidget> T add(T widget);

        void remove(AbstractWidget widget);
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
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private final Set<String> expanded = new HashSet<>();
    private List<Source> sources = List.of();
    private int card = -1;
    private int left;
    private int top;
    private int width = MIN_WIDTH;
    private int height;
    private int scroll;
    private List<LocalIssues.Located> indexedIssues;
    private Map<String, String> errors = Map.of();

    PropertyPanel(Host host) {
        this.host = host;
    }

    static int widthFor(int screenWidth) {
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, (int) (screenWidth * (screenWidth < NARROW ? NARROW_SHARE : SCREEN_SHARE))));
    }

    void show(List<Source> shown) {
        if (!shown.equals(sources)) {
            scroll = 0;
        }
        sources = shown;
        rebuild();
    }

    void hide() {
        sources = List.of();
        rebuild();
    }

    boolean isOpen() {
        return !sources.isEmpty();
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

    private int inner() {
        return width - 2 * PAD - SCROLLBAR - 2;
    }

    void rebuild() {
        widgets.forEach(host::remove);
        widgets.clear();
        rows.clear();
        cardOf.clear();
        card = -1;
        EditorDocument document = host.document();
        boolean first = true;
        for (Source source : sources) {
            if (document.file(source.path()).flatMap(file -> JsonPointer.get(file, source.pointer())).isEmpty()
                    && source.schema() != EntrySchema.GATE) {
                continue;
            }
            row(first ? header(source) : sectionTitle(schemaIcon(source.schema()), schemaName(source.schema()), 0));
            first = false;
            fieldRows(source);
            if (source.schema() == EntrySchema.THEME) {
                notableRows(source);
            }
            if (source.schema().hasEffects()) {
                effectRows(source.path(), source.pointer() + EFFECTS);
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

    private Row header(Source source) {
        String id = JsonPointer.string(host.document().file(source.path()).orElseGet(JsonObject::new), source.field("id"))
                .orElseGet(() -> EditorDocument.Folder.id(source.path()));
        return new Row() {
            public int height() {
                return HEADER;
            }

            public void place(int x, int y, boolean visible) {
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                boolean drawn = value(source.path(), source.field("icon")).filter(JsonElement::isJsonPrimitive)
                        .map(icon -> IconPreview.draw(graphics, icon.getAsString(), x, y + 4, BIG_ICON)).orElse(false);
                if (!drawn) {
                    graphics.blitSprite(schemaIcon(source.schema()), x, y + 4, BIG_ICON, BIG_ICON);
                }
                int textX = x + BIG_ICON + 8;
                int room = inner() - BIG_ICON - 8;
                String name = value(source.path(), source.field("name")).filter(JsonElement::isJsonPrimitive)
                        .map(element -> EditorGui.readable(element.getAsString()).getString()).orElseGet(() -> ReadableIds.of(id));
                graphics.drawString(font, font.plainSubstrByWidth(name, room), textX, y + 6, Palette.TEXT, true);
                graphics.drawString(font, font.plainSubstrByWidth(subtitle(source), room), textX, y + 18, Palette.HEADING, false);
                graphics.drawString(font, font.plainSubstrByWidth(id, room), textX, y + 30, Palette.textDim(), false);
            }
        };
    }

    private String subtitle(Source source) {
        String kind = schemaName(source.schema()).getString();
        return value(source.path(), source.field("class")).filter(JsonElement::isJsonPrimitive)
                .map(element -> kind + " · " + Labels.of(Kind.CLASS, element.getAsString(), host.document())).orElse(kind);
    }

    private static Component schemaName(EntrySchema schema) {
        return EditorGui.text("schema." + schema.name().toLowerCase(Locale.ROOT));
    }

    static ResourceLocation schemaIcon(EntrySchema schema) {
        return switch (schema) {
            case CLASS -> EditorIcons.ui("class");
            case HUB -> EditorIcons.ui("hub");
            case TRUNK -> EditorIcons.ui("trunk");
            case GATE -> EditorIcons.ui("gate");
            case THEME -> EditorIcons.ui("theme");
            case MINOR -> EditorIcons.ui("minor");
            case NOTABLE -> EditorIcons.value("notable").orElse(EditorIcons.ui("notables"));
            case KEYSTONE -> EditorIcons.ui("keystone");
            case LOOSE -> EditorIcons.ui("loose");
            case RULES -> EditorIcons.ui("rules");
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

    private Row sectionTitle(ResourceLocation icon, Component title, int indent) {
        return new Row() {
            public int height() {
                return ROW + 2;
            }

            public void place(int x, int y, boolean visible) {
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                guides(graphics, x, y, height(), indent);
                EditorIcons.draw(graphics, icon, x + indent, y + 3);
                graphics.drawString(font, title, x + indent + LABEL_TEXT, y + 7, Palette.GOLD, true);
            }
        };
    }

    private void fieldRows(Source source) {
        List<Field> more = new ArrayList<>();
        for (Field field : source.schema().fields()) {
            if (field.kind() == Kind.READ_ONLY) {
                continue;
            }
            if (field.optional() && value(source.path(), source.field(field.name())).isEmpty()) {
                more.add(field);
            } else {
                row(fieldRow(source.path(), source.field(field.name()), field, 0));
            }
        }
        if (more.isEmpty()) {
            return;
        }
        String key = source.path() + source.pointer();
        boolean open = expanded.contains(key);
        Component label = open ? EditorGui.text("fewer_options") : EditorGui.text("more_options", more.size());
        row(buttonRow(add(new IconButton(0, 0, inner(), CONTROL, IconButton.Icon.sprite(EditorIcons.ui("more")), label, pressed -> {
            if (!expanded.remove(key)) {
                expanded.add(key);
            }
            rebuild();
        }).quiet(true)), 0));
        if (open) {
            more.forEach(field -> row(fieldRow(source.path(), source.field(field.name()), field, 0)));
        }
    }

    private Row fieldRow(String path, String pointer, Field field, int indent) {
        Optional<JsonElement> current = value(path, pointer);
        String shown = current.filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsString).orElse("");
        Component label = label(field.name());
        int controlWidth = inner() - LABEL - indent;
        Control control = control(path, pointer, field, current, shown, controlWidth);
        Optional<ResourceLocation> icon = EditorIcons.field(field.name());
        return new Row() {
            public int height() {
                return ROW;
            }

            public void place(int x, int y, boolean visible) {
                control.place(x + indent + LABEL, y + 2, visible);
            }

            public void render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
                boolean error = hasError(path, pointer, field);
                guides(graphics, x, y, height(), indent);
                icon.ifPresent(sprite -> EditorIcons.draw(graphics, sprite, x + indent, y + 2));
                graphics.drawString(font, font.plainSubstrByWidth(label.getString(), LABEL - LABEL_TEXT - 4), x + indent + LABEL_TEXT, y + 6,
                        error ? EditorGui.ERROR : Palette.textDim(), false);
                int controlX = x + indent + LABEL;
                if (control.main() instanceof EditBox box) {
                    int boxWidth = control.extra() == null ? controlWidth : control.extraOffset() - 2;
                    EditorGui.field(graphics, controlX, y + 2, boxWidth, CONTROL, error);
                    suffix(font, box, field, error).ifPresent(text -> graphics.drawString(font, text,
                            controlX + boxWidth - font.width(text) - 4, y + 6, error ? EditorGui.ERROR : Palette.textDim(), false));
                }
                if (control.main() == null) {
                    graphics.drawString(font, font.plainSubstrByWidth(shown, controlWidth), controlX, y + 6, Palette.textDim(), false);
                }
                boolean overLabel = mouseX >= x + indent && mouseX < controlX && mouseY >= y && mouseY < y + height();
                boolean overRow = mouseX >= x && mouseX < x + inner() && mouseY >= y && mouseY < y + height();
                if (error && overRow) {
                    issueAt(path, pointer).ifPresent(issue -> graphics.renderTooltip(font, font.split(Component.literal(issue), 200),
                            mouseX, mouseY));
                } else if (overLabel) {
                    Labels.hint(field.name()).ifPresent(hint -> graphics.renderTooltip(font, font.split(hint, 200), mouseX, mouseY));
                }
            }
        };
    }

    private Control control(String path, String pointer, Field field, Optional<JsonElement> current, String shown, int width) {
        if (field.kind() == Kind.READ_ONLY) {
            return Control.NONE;
        }
        if (field.kind() == Kind.BOOLEAN) {
            boolean on = current.filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsBoolean).orElse(false);
            IconButton.Icon icon = IconButton.Icon.sprite(on ? HudSprites.EDITOR_APPLY : HudSprites.EDITOR_DISCARD);
            return new Control(add(new IconButton(0, 0, width, CONTROL, icon, EditorGui.text(on ? "yes" : "no"),
                    button -> host.apply(new EditorOperation.SetField(path, pointer, new JsonPrimitive(!on)), true))), null, 0);
        }
        if (Choices.isPicked(field) && field.kind() != Kind.TEXT) {
            IconPreview.Painter painter = IconPreview.of(field.kind(), host.document());
            Component label = shown.isEmpty() ? EditorGui.text(field.optional() ? "default" : "choose")
                    : Component.literal(Labels.of(field.kind(), shown, host.document()));
            IconButton button = add(new IconButton(0, 0, width, CONTROL, (graphics, x, y) -> !shown.isEmpty() && painter.paint(graphics, shown, x, y),
                    label, pressed -> openPicker(path, pointer, field, pressed)).quiet(shown.isEmpty()));
            if (!shown.isEmpty()) {
                button.setTooltip(Tooltip.create(Component.literal(shown)));
            }
            return new Control(button, null, 0);
        }
        boolean picked = Choices.isPicked(field);
        int boxWidth = picked ? width - SMALL - 2 : width;
        EditBox box = textBox(field, boxWidth - 8);
        box.setValue(shown);
        box.moveCursorToStart(false);
        if (field.optional()) {
            box.setHint(EditorGui.text("default").withStyle(style -> style.withColor(Palette.FAINT)));
        }
        box.setFormatter((visible, start) -> visible.isEmpty() ? FormattedCharSequence.EMPTY : readable(box, field)
                .map(text -> FormattedCharSequence.forward(host.font().plainSubstrByWidth(text, box.getInnerWidth()),
                        Style.EMPTY.withColor(Palette.HEADING)))
                .orElseGet(() -> FormattedCharSequence.forward(visible, Style.EMPTY)));
        box.setResponder(text -> host.type(new EditorOperation.SetField(path, pointer, typed(field, text))));
        add(box);
        if (!picked) {
            return new Control(box, null, 0);
        }
        IconButton more = add(IconButton.square(SMALL, HudSprites.EDITOR_SEARCH, EditorGui.text("choose"),
                pressed -> openPicker(path, pointer, field, pressed)));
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

    private void openPicker(String path, String pointer, Field field, AbstractWidget anchor) {
        EditorDocument document = host.document();
        host.pick(label(field.name()), Choices.of(field, document), field.optional(), IconPreview.of(field.kind(), document),
                raw -> Labels.of(field.kind(), raw, document), anchor.getX(), anchor.getY() + CONTROL,
                picked -> host.apply(new EditorOperation.SetField(path, pointer, picked.isEmpty() ? null : new JsonPrimitive(picked)), true));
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

    private static Optional<String> suffix(Font font, EditBox box, Field field, boolean error) {
        String text = box.getValue().trim();
        String extra = null;
        if (field.isNumeric() && error) {
            extra = bounds(field);
        } else if (text.isEmpty() || box.isFocused()) {
            return Optional.empty();
        } else if (field.name().endsWith(TICKS)) {
            extra = seconds(text);
        }
        boolean fits = extra != null && font.width(text) + font.width(extra) + 12 <= box.getWidth();
        return fits ? Optional.of(extra) : Optional.empty();
    }

    private static String seconds(String ticks) {
        try {
            return EditorGui.text("seconds", trim(Double.parseDouble(ticks) / TICKS_PER_SECOND)).getString();
        } catch (NumberFormatException notANumber) {
            return null;
        }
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
        if (field.isNumeric()) {
            try {
                double value = Double.parseDouble(trimmed);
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
        List<LocalIssues.Located> issues = host.issues();
        if (issues != indexedIssues) {
            indexedIssues = issues;
            errors = new HashMap<>();
            issues.stream().filter(LocalIssues.Located::isError)
                    .forEach(located -> errors.putIfAbsent(located.path() + "#" + located.pointer(), located.issue().message()));
        }
        return Optional.ofNullable(errors.get(path + "#" + pointer));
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
        return host.document().file(path).flatMap(file -> JsonPointer.get(file, pointer));
    }

    private void notableRows(Source theme) {
        JsonElement notables = value(theme.path(), "/notables").orElseGet(JsonArray::new);
        int count = notables.isJsonArray() ? notables.getAsJsonArray().size() : 0;
        row(sectionTitle(EditorIcons.ui("notables"), EditorGui.text("notables_count", count), 0));
        String themeId = EditorDocument.Folder.id(theme.path());
        IconPreview.Painter icons = IconPreview.of(Kind.ICON, host.document());
        for (int index = 0; index < count; index++) {
            JsonElement notable = notables.getAsJsonArray().get(index);
            String name = JsonPointer.string(notable, "name").map(text -> EditorGui.readable(text).getString()).orElse("?");
            String icon = JsonPointer.string(notable, "icon").orElse("");
            Source source = new Source(EntrySchema.NOTABLE, theme.path(), "/notables/" + index);
            row(buttonRow(add(new IconButton(0, 0, inner(), CONTROL, (graphics, x, y) -> !icon.isEmpty() && icons.paint(graphics, icon, x, y),
                    Component.literal(name), pressed -> host.select(List.of(source)))), 0));
        }
        row(buttonRow(add(new IconButton(0, 0, inner(), CONTROL, IconButton.Icon.sprite(HudSprites.EDITOR_ADD), EditorGui.text("add_notable"),
                pressed -> host.apply(EntryTemplates.newNotable(host.document(), themeId), true)).quiet(true)), 0));
    }

    private void effectRows(String path, String arrayPointer) {
        JsonElement effects = value(path, arrayPointer).orElseGet(JsonArray::new);
        int count = effects.isJsonArray() ? effects.getAsJsonArray().size() : 0;
        row(sectionTitle(EditorIcons.ui("effects"), EditorGui.text("effects_count", count), 0));
        for (int index = 0; index < count; index++) {
            String pointer = arrayPointer + "/" + index;
            String type = typeOf(effects.getAsJsonArray().get(index));
            card = index;
            row(effectTitle(path, pointer, index, arrayPointer, count));
            row(typeRow(path, pointer, EditorGui.text("effect.type"), EditorIcons.ui("effects"), EffectSchema.EFFECTS, type, false, 0));
            Optional.ofNullable(EffectSchema.EFFECTS.get(type)).ifPresent(fields -> fieldsWithNesting(path, pointer, fields, 0));
            card = -1;
            row(gap());
        }
        row(buttonRow(add(new IconButton(0, 0, inner(), CONTROL, IconButton.Icon.sprite(HudSprites.EDITOR_ADD), EditorGui.text("add_effect"),
                pressed -> addEffect(path, arrayPointer)).quiet(true)), 0));
    }

    private Row effectTitle(String path, String pointer, int index, String arrayPointer, int count) {
        EffectSentence sentence = new EffectSentence();
        int buttons = 3 * (SMALL + 2);
        IconButton up = add(IconButton.square(SMALL, HudSprites.EDITOR_UP, EditorGui.text("move_up"), pressed -> moveEffect(path, arrayPointer, index, -1)));
        IconButton down = add(IconButton.square(SMALL, HudSprites.EDITOR_DOWN, EditorGui.text("move_down"),
                pressed -> moveEffect(path, arrayPointer, index, 1)));
        IconButton remove = add(IconButton.square(SMALL, HudSprites.EDITOR_DELETE, EditorGui.text("remove"),
                pressed -> removeEffect(path, arrayPointer, index)));
        up.active = index > 0;
        down.active = index < count - 1;
        return new Row() {
            private List<FormattedCharSequence> lines = List.of();
            private int color = Palette.textDim();

            public int height() {
                return Math.max(ROW, lines.size() * LINE + 8);
            }

            public void place(int x, int y, boolean visible) {
                Optional<SkillTexts.EffectLine> line = value(path, pointer).flatMap(sentence::of);
                Component text = line.<Component>map(SkillTexts.EffectLine::text).orElseGet(() -> EditorGui.text("effect.incomplete"));
                List<FormattedCharSequence> wrapped = host.font().split(text, inner() - buttons - 4);
                lines = wrapped.subList(0, Math.min(SENTENCE_LINES, wrapped.size()));
                color = line.map(found -> switch (found.tone()) {
                    case COST -> EditorGui.ERROR;
                    case GAIN -> Palette.GAIN;
                    case NEUTRAL -> Palette.TEXT;
                }).orElse(Palette.textDim());
                int buttonX = x + inner() - buttons + 2;
                for (AbstractWidget button : List.of(up, down, remove)) {
                    button.setX(buttonX);
                    button.setY(y + 2);
                    button.visible = visible;
                    buttonX += SMALL + 2;
                }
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

    private void fieldsWithNesting(String path, String pointer, List<Field> fields, int indent) {
        for (Field field : fields) {
            String fieldPointer = pointer + "/" + field.name();
            if (!field.isNested()) {
                row(fieldRow(path, fieldPointer, field, indent));
                continue;
            }
            Map<String, List<Field>> types = field.kind() == Kind.ACTION ? EffectSchema.ACTIONS : EffectSchema.CONDITIONS;
            Optional<JsonElement> nested = value(path, fieldPointer);
            ResourceLocation icon = EditorIcons.field(field.name()).orElse(EditorIcons.ui("more"));
            if (nested.isEmpty() && field.optional()) {
                row(buttonRow(add(new IconButton(0, 0, inner() - indent, CONTROL, IconButton.Icon.sprite(icon), EditorGui.text("add_" + field.name()),
                        pressed -> host.apply(new EditorOperation.SetField(path, fieldPointer, typeOnly(types.keySet().iterator().next())), true))
                        .quiet(true)), indent));
                continue;
            }
            String type = nested.map(PropertyPanel::typeOf).orElse("");
            row(typeRow(path, fieldPointer, label(field.name()), icon, types, type, field.optional(), indent));
            Optional.ofNullable(types.get(type)).ifPresent(nestedFields -> fieldsWithNesting(path, fieldPointer, nestedFields, indent + NEST));
        }
    }

    private Row typeRow(String path, String pointer, Component title, ResourceLocation icon, Map<String, List<Field>> types, String type,
                        boolean removable, int indent) {
        int width = inner() - LABEL - indent - (removable ? SMALL + 2 : 0);
        Component label = type.isEmpty() ? EditorGui.text("choose") : Component.literal(Labels.value(type));
        IconButton picker = add(new IconButton(0, 0, width, CONTROL, (graphics, x, y) -> IconPreview.value(graphics, type, x, y), label,
                pressed -> host.pick(title, List.copyOf(types.keySet()), false, IconPreview::value, Labels::value, pressed.getX(),
                        pressed.getY() + CONTROL, picked -> host.apply(new EditorOperation.SetField(path, pointer, withType(path, pointer, picked)), true))));
        if (!type.isEmpty()) {
            picker.setTooltip(Tooltip.create(Component.literal(type)));
        }
        IconButton remove = removable ? add(IconButton.square(SMALL, HudSprites.EDITOR_DELETE, EditorGui.text("remove"),
                pressed -> host.apply(new EditorOperation.SetField(path, pointer, null), true))) : null;
        return new Row() {
            public int height() {
                return ROW;
            }

            public void place(int x, int y, boolean visible) {
                picker.setX(x + indent + LABEL);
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
                EditorIcons.draw(graphics, icon, x + indent, y + 2);
                graphics.drawString(font, font.plainSubstrByWidth(title.getString(), LABEL - LABEL_TEXT - 4), x + indent + LABEL_TEXT, y + 6,
                        Palette.GOLD, false);
            }
        };
    }

    private JsonObject withType(String path, String pointer, String type) {
        JsonObject replaced = typeOnly(type);
        value(path, pointer).filter(JsonElement::isJsonObject).map(JsonElement::getAsJsonObject).ifPresent(old -> {
            for (String kept : List.of("condition", "cooldown_ticks")) {
                if (old.has(kept)) {
                    replaced.add(kept, old.get(kept).deepCopy());
                }
            }
        });
        return replaced;
    }

    private static JsonObject typeOnly(String type) {
        JsonObject object = new JsonObject();
        object.addProperty("type", type);
        return object;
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

    private void addEffect(String path, String arrayPointer) {
        JsonArray effects = value(path, arrayPointer).filter(JsonElement::isJsonArray).map(element -> element.getAsJsonArray().deepCopy())
                .orElseGet(JsonArray::new);
        effects.add(EntryTemplates.effect());
        host.apply(new EditorOperation.SetField(path, arrayPointer, effects), true);
    }

    private void removeEffect(String path, String arrayPointer, int index) {
        value(path, arrayPointer).filter(JsonElement::isJsonArray).map(element -> element.getAsJsonArray().deepCopy()).ifPresent(effects -> {
            effects.remove(index);
            host.apply(new EditorOperation.SetField(path, arrayPointer, effects), true);
        });
    }

    private void moveEffect(String path, String arrayPointer, int index, int direction) {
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
