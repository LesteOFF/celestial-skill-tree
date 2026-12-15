package dev.lesteoff.celestialskilltree.client.editor;

import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.client.render.Palette;
import dev.lesteoff.celestialskilltree.client.screen.HudSprites;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorDocument.Folder;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.EffectSchema.Kind;
import dev.lesteoff.celestialskilltree.editor.EntrySchema;
import dev.lesteoff.celestialskilltree.editor.EntryTemplates;
import dev.lesteoff.celestialskilltree.editor.JsonPointer;
import dev.lesteoff.celestialskilltree.editor.NodeSources.Source;
import dev.lesteoff.celestialskilltree.graph.ModRequirement;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

final class CatalogBrowser {
    private static final int MIN_WIDTH = 180;
    private static final int MAX_WIDTH = 230;
    private static final double SCREEN_SHARE = 0.27;
    private static final int PAD = 7;
    private static final int TAB_HEIGHT = 18;
    private static final int SEARCH_HEIGHT = 18;
    private static final int BUTTON_HEIGHT = 18;
    private static final int ENTRY = 26;
    private static final int MARK = 4;
    private static final List<Folder> TABS = List.of(Folder.CLASSES, Folder.THEMES, Folder.KEYSTONES, Folder.RULES);

    interface Host {
        EditorDocument document();

        Font font();

        void apply(EditorOperation operation, boolean structural);

        void select(List<Source> sources);

        void focusClass(String classId);

        String currentClass();

        <T extends AbstractWidget> T add(T widget);

        void remove(AbstractWidget widget);
    }

    private record Entry(String id, String name, String detail, String icon, boolean absent, boolean edited) {
    }

    private final Host host;
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private Folder tab = Folder.THEMES;
    private EditBox search;
    private List<Entry> entries = List.of();
    private String selected;
    private int scroll;
    private int version = -1;
    private boolean open;
    private int left;
    private int top;
    private int width = MIN_WIDTH;
    private int height;

    CatalogBrowser(Host host) {
        this.host = host;
    }

    static int widthFor(int screenWidth) {
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, (int) (screenWidth * SCREEN_SHARE)));
    }

    int width() {
        return width;
    }

    boolean isOpen() {
        return open;
    }

    void toggle() {
        open = !open;
        rebuild();
    }

    boolean contains(double mouseX, double mouseY) {
        return open && mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + height;
    }

    void bounds(int panelLeft, int panelTop, int panelWidth, int panelHeight) {
        left = panelLeft;
        top = panelTop;
        width = panelWidth;
        height = panelHeight;
        rebuild();
    }

    static ResourceLocation tabIcon(Folder folder) {
        return switch (folder) {
            case CLASSES -> EditorIcons.ui("class");
            case THEMES -> EditorIcons.ui("theme");
            case KEYSTONES -> EditorIcons.ui("keystone");
            case RULES, LAYOUT -> EditorIcons.ui("rules");
        };
    }

    void rebuild() {
        String query = search == null ? "" : search.getValue();
        widgets.forEach(host::remove);
        widgets.clear();
        if (!open) {
            return;
        }
        if (selected != null && host.document().entry(tab, selected).isEmpty()) {
            selected = null;
        }
        int tabWidth = (width - 2 * PAD - 2) / 2;
        for (int index = 0; index < TABS.size(); index++) {
            Folder folder = TABS.get(index);
            add(new IconButton(left + PAD + (index % 2) * (tabWidth + 2), top + PAD + (index / 2) * (TAB_HEIGHT + 2), tabWidth, TAB_HEIGHT,
                    IconButton.Icon.sprite(tabIcon(folder)), EditorGui.text("tab." + folder.directory()), pressed -> choose(folder)))
                    .choose(folder == tab);
        }
        int searchLeft = left + PAD + EditorIcons.SIZE + 6;
        search = add(new EditBox(host.font(), searchLeft, searchTop() + 5, left + width - PAD - 4 - searchLeft, SEARCH_HEIGHT - 6,
                EditorGui.text("search_hint")));
        search.setBordered(false);
        search.setHint(EditorGui.text("search_hint"));
        search.setValue(query);
        search.setResponder(text -> {
            scroll = 0;
            refresh();
        });
        search.visible = tab != Folder.RULES;
        if (tab != Folder.RULES) {
            int buttonsY = top + height - PAD - BUTTON_HEIGHT;
            int third = (width - 2 * PAD - 4) / 3;
            add(new IconButton(left + PAD, buttonsY, third, BUTTON_HEIGHT, IconButton.Icon.sprite(HudSprites.EDITOR_ADD), EditorGui.text("new"),
                    pressed -> create())).compact();
            add(new IconButton(left + PAD + third + 2, buttonsY, third, BUTTON_HEIGHT, IconButton.Icon.sprite(EditorIcons.ui("duplicate")),
                    EditorGui.text("duplicate"), pressed -> duplicate()).compact()).active = selected != null;
            add(new IconButton(left + PAD + 2 * (third + 2), buttonsY, third, BUTTON_HEIGHT, IconButton.Icon.sprite(HudSprites.EDITOR_DELETE),
                    EditorGui.text("delete"), pressed -> delete()).compact()).active = selected != null;
            widgets.subList(widgets.size() - 3, widgets.size()).forEach(button -> button.setTooltip(Tooltip.create(button.getMessage())));
        }
        refresh();
    }

    private void choose(Folder folder) {
        tab = folder;
        selected = null;
        scroll = 0;
        if (folder == Folder.RULES) {
            host.select(List.of(new Source(EntrySchema.RULES, EditorDocument.RULES, "")));
        }
        rebuild();
    }

    private void refresh() {
        EditorDocument document = host.document();
        version = document.version();
        String query = search == null ? "" : search.getValue().toLowerCase(Locale.ROOT);
        Set<String> changed = document.changedFiles().keySet();
        entries = tab == Folder.RULES ? List.of() : document.ids(tab).stream()
                .map(id -> entry(document, id, document.entry(tab, id).orElseGet(JsonObject::new), changed.contains(tab.path(id))))
                .filter(entry -> entry.id().contains(query) || entry.name().toLowerCase(Locale.ROOT).contains(query)
                        || entry.detail().toLowerCase(Locale.ROOT).contains(query)).toList();
        scroll = Math.min(scroll, Math.max(0, entries.size() - visibleRows()));
    }

    private Entry entry(EditorDocument document, String id, JsonObject json, boolean edited) {
        String name = JsonPointer.string(json, "name").map(text -> EditorGui.readable(text).getString()).orElse(id);
        boolean absent = !ModRequirement.isMet(json, ModList.get()::isLoaded);
        String home = JsonPointer.string(json, "class").map(classId -> Labels.of(Kind.CLASS, classId, document)).orElse(id);
        return new Entry(id, name, absent ? absence(json) : home, JsonPointer.string(json, "icon").orElse(""), absent, edited);
    }

    private static String absence(JsonObject json) {
        for (String field : List.of(ModRequirement.FIELD, ModRequirement.ANY_FIELD)) {
            Optional<String> mod = JsonPointer.string(json, field).or(() -> JsonPointer.string(json, field + "/0"));
            if (mod.isPresent()) {
                return EditorGui.text("absent_mod", mod.get()).getString();
            }
        }
        return EditorGui.text("absent_unless", JsonPointer.string(json, ModRequirement.UNLESS_FIELD)
                .or(() -> JsonPointer.string(json, ModRequirement.UNLESS_FIELD + "/0")).orElse("?")).getString();
    }

    void render(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!open) {
            return;
        }
        if (version != host.document().version()) {
            refresh();
        }
        EditorGui.panel(graphics, left, top, width, height);
        Font font = host.font();
        if (tab == Folder.RULES) {
            graphics.drawWordWrap(font, EditorGui.text("rules_hint"), left + PAD, searchTop(), width - 2 * PAD, Palette.textDim());
            return;
        }
        EditorGui.field(graphics, left + PAD, searchTop(), width - 2 * PAD, SEARCH_HEIGHT, false);
        EditorIcons.draw(graphics, HudSprites.EDITOR_SEARCH, left + PAD + 2, searchTop() + 1);
        int rows = visibleRows();
        for (int row = 0; row < rows && scroll + row < entries.size(); row++) {
            renderEntry(graphics, font, entries.get(scroll + row), listTop() + row * ENTRY, mouseX, mouseY);
        }
        if (entries.isEmpty()) {
            graphics.drawString(font, EditorGui.text("no_match"), left + PAD + 2, listTop() + 4, Palette.textDim(), false);
        }
    }

    private void renderEntry(GuiGraphics graphics, Font font, Entry entry, int y, int mouseX, int mouseY) {
        boolean hovered = mouseX >= left + PAD && mouseX < left + width - PAD && mouseY >= y && mouseY < y + ENTRY;
        if (entry.id().equals(selected)) {
            graphics.fill(left + PAD, y, left + width - PAD, y + ENTRY - 1, EditorGui.SELECTED_ROW);
        } else if (hovered) {
            graphics.fill(left + PAD, y, left + width - PAD, y + ENTRY - 1, EditorGui.HOVER_ROW);
        }
        int iconX = left + PAD + 3;
        int iconY = y + (ENTRY - EditorIcons.SIZE) / 2;
        if (entry.icon().isEmpty() || !IconPreview.draw(graphics, entry.icon(), iconX, iconY, EditorIcons.SIZE)) {
            EditorIcons.draw(graphics, tabIcon(tab), iconX, iconY);
        }
        int textX = iconX + EditorIcons.SIZE + 6;
        int room = left + width - PAD - 4 - textX - (entry.edited() ? MARK + 4 : 0);
        graphics.drawString(font, font.plainSubstrByWidth(entry.name(), room), textX, y + 4, entry.absent() ? Palette.FAINT : Palette.TEXT, false);
        graphics.drawString(font, font.plainSubstrByWidth(entry.detail(), room), textX, y + 14, entry.absent() ? Palette.FAINT : Palette.textDim(),
                false);
        if (entry.edited()) {
            int markX = left + width - PAD - 4 - MARK;
            graphics.fill(markX, y + 6, markX + MARK, y + 6 + MARK, Palette.GOLD);
        }
        if (hovered) {
            graphics.renderTooltip(font, Component.literal(entry.id()), mouseX, mouseY);
        }
    }

    private int tabsBottom() {
        return top + PAD + 2 * (TAB_HEIGHT + 2) - 2;
    }

    private int searchTop() {
        return tabsBottom() + 5;
    }

    private int listTop() {
        return searchTop() + SEARCH_HEIGHT + 5;
    }

    private int visibleRows() {
        return Math.max(0, (top + height - PAD - BUTTON_HEIGHT - 4 - listTop()) / ENTRY);
    }

    boolean click(double mouseX, double mouseY) {
        if (!contains(mouseX, mouseY) || tab == Folder.RULES) {
            return contains(mouseX, mouseY);
        }
        int row = (int) Math.floor((mouseY - listTop()) / ENTRY);
        if (mouseY >= listTop() && row < visibleRows() && scroll + row < entries.size()) {
            selected = entries.get(scroll + row).id();
            host.select(sourcesOf(tab, selected));
            classOf(selected).ifPresent(host::focusClass);
            rebuild();
        }
        return true;
    }

    void scroll(double amount) {
        scroll = Math.max(0, Math.min(Math.max(0, entries.size() - visibleRows()), scroll - (int) Math.signum(amount)));
    }

    private Optional<String> classOf(String id) {
        if (tab == Folder.CLASSES) {
            return Optional.of(id);
        }
        return host.document().entry(tab, id).flatMap(json -> JsonPointer.string(json, "class"));
    }

    static List<Source> sourcesOf(Folder folder, String id) {
        String path = folder.path(id);
        return switch (folder) {
            case CLASSES -> List.of(new Source(EntrySchema.CLASS, path, ""), new Source(EntrySchema.HUB, path, "/hub"),
                    new Source(EntrySchema.TRUNK, path, "/trunk"), new Source(EntrySchema.GATE, path, "/gate"));
            case THEMES -> List.of(new Source(EntrySchema.THEME, path, ""), new Source(EntrySchema.MINOR, path, "/minor"));
            case KEYSTONES -> List.of(new Source(EntrySchema.KEYSTONE, path, ""));
            case RULES, LAYOUT -> List.of(new Source(EntrySchema.RULES, EditorDocument.RULES, ""));
        };
    }

    private void create() {
        EditorDocument document = host.document();
        EditorOperation.AddEntry added = switch (tab) {
            case CLASSES -> EntryTemplates.newClass(document);
            case KEYSTONES -> EntryTemplates.newKeystone(document, host.currentClass());
            default -> EntryTemplates.newTheme(document, host.currentClass());
        };
        host.apply(added, true);
        selectAfterChange(added.id());
    }

    private void duplicate() {
        if (selected != null && host.document().entry(tab, selected).isPresent()) {
            EditorOperation.AddEntry copy = EntryTemplates.duplicate(host.document(), tab, selected);
            host.apply(copy, true);
            selectAfterChange(copy.id());
        }
    }

    private void delete() {
        if (selected != null && host.document().entry(tab, selected).isPresent()) {
            host.apply(new EditorOperation.RemoveEntry(tab, selected), true);
            selected = null;
            host.select(List.of());
            rebuild();
        }
    }

    private void selectAfterChange(String id) {
        selected = id;
        if (search != null) {
            search.setValue("");
        }
        host.select(sourcesOf(tab, id));
        rebuild();
    }

    private <T extends AbstractWidget> T add(T widget) {
        widgets.add(widget);
        return host.add(widget);
    }
}
