package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.lesteoff.celestialskilltree.client.ClientRequests;
import dev.lesteoff.celestialskilltree.client.ClientSetup;
import dev.lesteoff.celestialskilltree.client.ClientSkillState;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import dev.lesteoff.celestialskilltree.effects.summon.AnimationAbilities;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.MarkRules;
import dev.lesteoff.celestialskilltree.progression.Soul;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import dev.lesteoff.celestialskilltree.progression.SoulRules;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class SoulScreen extends Screen {
    private static final List<Integer> COLORS = List.of(0x4B3FBF, 0x2E6BD6, 0x2FA8C9, 0x2FB58A, 0x5FBF3F, 0xC9B43A,
            0xD9822B, 0xD6453D, 0xC23A8A, 0x8A3FD1, 0xE8E4F0, 0x3A3A48);
    private static final int WIDEST_BOOK = 520;
    private static final int TALLEST_BOOK = 312;
    private static final int SIDE_MARGIN = 24;
    private static final int TOP_MARGIN = 16;
    private static final int PAGE_PAD = 34;
    private static final int LEFT_PAD = 18;
    private static final int RIGHT_PAD = 16;
    private static final int TOP_PAD = 16;
    private static final int BOTTOM_PAD = 22;
    private static final int SEARCH_TOP = 21;
    private static final int LENS_ROOM = 15;
    private static final int TABS_TOP = 39;
    private static final int TAB_HEIGHT = 14;
    private static final int TILE_GAP = 3;
    private static final int TILE_INSET = 3;
    private static final int PORTRAIT_HEIGHT = 36;
    private static final int ARROW_WIDTH = 14;
    private static final int ARROW_HEIGHT = 13;
    private static final int FOOT = 25;
    private static final int TILE_CHOSEN = 0xFFD9C792;
    private static final int TILE_LIT = 0xFFE1D2A6;
    private static final int MISSING_TILE = 0x9E8F7A55;
    private static final int MISSING_PICTURE = 0xFF6F5B3B;
    private static final int PICTURE_BACK = 0xFFE0D2A8;
    private static final int NORMAL_BACK = 0xFFF3EAD0;
    private static final int SUMMONED_BACK = 0xFF2B2140;
    private static final int SEAM = 0xFFFFF7DE;
    private static final int SUMMONED_INK = 0xFFCFC4FF;
    private static final int GLOW_BANDS = 5;
    private static final float ABOVE_FIGURE = 250;
    private static final double FIGURE_SHARE = 0.76;
    private static final double FLOOR_SHARE = 0.9;
    private static final double FACING = 212;
    private static final double SWAY = 18;
    private static final float SEEN_FROM_ABOVE = -14;
    private static final int TALL_PAGE = 230;
    private static final int TALL_PICTURE = 104;
    private static final int SHORT_PICTURE = 62;
    private static final int TITLE_HEIGHT = 19;
    private static final int GRADE_GAP = 8;
    private static final int PICTURE_GAP = 6;
    private static final int FACT_GAP = 2;
    private static final int GAUGE_ROOM = 10;
    private static final int BUTTON_HEIGHT = 15;
    private static final int BUTTON_ROW = 18;
    private static final int BUTTON_GAP = 4;
    private static final int SWATCH_STEP = 15;
    private static final int SWATCHES_TOP = 12;
    private static final int SHOWN_NODES = 3;
    private static final int NAME_FIELD_TOP = 2;
    private static final int TILE_ORDER = 1;
    private static final int ARROW_ORDER = 2;
    private static final int SHEET_ORDER = 3;
    private static final String UNKNOWN = "???";

    private record Fact(Component text, int color) {
    }

    private final List<AbstractWidget> tiles = new ArrayList<>();
    private final List<AbstractWidget> sheet = new ArrayList<>();
    private final List<PaperButton> swatches = new ArrayList<>();
    private List<SoulEntry> entries = List.of();
    private List<String> shownBestiary = List.of();
    private SoulBook shownBook;
    private SoulFilter filter = SoulFilter.ALL;
    private PaperField search;
    private PaperField name;
    private PaperButton previous;
    private PaperButton next;
    private SheetRoom room = new SheetRoom(SHORT_PICTURE, false, false);
    private String focused = "";
    private boolean renaming;
    private boolean sheetChanged;
    private int factLines;
    private int page;
    private int pages;
    private int bookLeft;
    private int bookTop;
    private int bookWidth;
    private int bookHeight;
    private int left;
    private int right;
    private int top;
    private int bottom;
    private int pageWidth;

    public SoulScreen() {
        super(GuiText.of("souls.title"));
    }

    @Override
    protected void init() {
        placeBook();
        tiles.clear();
        sheet.clear();
        String query = search == null ? "" : search.getValue();
        search = new PaperField(font, left, top + SEARCH_TOP, pageWidth, LENS_ROOM, GuiText.of("souls.search"), GuiText.of("souls.search_hint"));
        search.setValue(query);
        search.setResponder(typed -> showFirstPage());
        addRenderableWidget(search);
        addFilters();
        previous = arrow(left, PaperStyle.Icon.LEFT, "souls.previous_page", -1);
        next = arrow(left + pageWidth - ARROW_WIDTH, PaperStyle.Icon.RIGHT, "souls.next_page", 1);
        String typed = name == null ? "" : name.getValue();
        name = null;
        if (renaming) {
            openNameField(typed);
        }
        readBook();
    }

    private void placeBook() {
        bookWidth = Math.min(width - SIDE_MARGIN, WIDEST_BOOK) / 2 * 2;
        bookHeight = Math.min(height - TOP_MARGIN, TALLEST_BOOK);
        bookLeft = (width - bookWidth) / 2;
        bookTop = (height - bookHeight) / 2;
        pageWidth = bookWidth / 2 - PAGE_PAD;
        left = bookLeft + LEFT_PAD;
        right = bookLeft + bookWidth / 2 + RIGHT_PAD;
        top = bookTop + TOP_PAD;
        bottom = bookTop + bookHeight - BOTTOM_PAD;
    }

    private void addFilters() {
        SoulFilter[] filters = SoulFilter.values();
        for (int i = 0; i < filters.length; i++) {
            SoulFilter each = filters[i];
            int from = left + i * pageWidth / filters.length;
            addRenderableWidget(new PaperButton(from, top + TABS_TOP, pageWidth / filters.length - 2, TAB_HEIGHT, each.label(),
                    (graphics, button, lit) -> PaperStyle.tab(graphics, button, lit, filter == each), () -> {
                filter = each;
                showFirstPage();
            }));
        }
    }

    private PaperButton arrow(int x, PaperStyle.Icon icon, String label, int step) {
        PaperButton arrow = new PaperButton(x, bookTop + bookHeight - FOOT, ARROW_WIDTH, ARROW_HEIGHT, GuiText.of(label),
                (graphics, button, lit) -> PaperStyle.arrow(graphics, button, lit, icon), () -> turnPage(step));
        arrow.setTabOrderGroup(ARROW_ORDER);
        return addRenderableWidget(arrow);
    }

    private void readBook() {
        shownBook = book().orElse(null);
        shownBestiary = ClientSouls.bestiary();
        entries = book().map(known -> SoulEntry.all(known, shownBestiary)).orElse(List.of());
        if (focused.isEmpty()) {
            focused = book().flatMap(SoulBook::selected).or(() -> entries.stream().findFirst().map(SoulEntry::species)).orElse("");
        }
        arrangeTiles();
        arrangeSheet();
    }

    private void showFirstPage() {
        page = 0;
        arrangeTiles();
    }

    private void turnPage(int step) {
        page += step;
        arrangeTiles();
    }

    private void arrangeTiles() {
        String needle = GuiText.fold(search.getValue()).trim();
        List<SoulEntry> found = entries.stream().filter(entry -> entry.matches(filter, needle)).toList();
        int rows = SoulPages.rows(bookHeight);
        int perPage = rows * SoulPages.COLUMNS;
        pages = SoulPages.pageCount(found.size(), rows);
        page = Math.clamp(page, 0, pages - 1);
        previous.visible = page > 0;
        next.visible = page < pages - 1;
        List<SoulEntry> shown = found.stream().skip((long) page * perPage).limit(perPage).toList();
        List<PaperButton> fresh = new ArrayList<>();
        for (int i = 0; i < shown.size(); i++) {
            fresh.add(tile(shown.get(i), i % SoulPages.COLUMNS, i / SoulPages.COLUMNS));
        }
        replace(tiles, fresh, TILE_ORDER);
    }

    private PaperButton tile(SoulEntry entry, int column, int row) {
        int step = pageWidth / SoulPages.COLUMNS;
        Component state = entry.soul().flatMap(soul -> rules().map(rules -> SoulLook.grade(rules, soul))).orElseGet(() -> origin(entry.species()));
        return new PaperButton(left + column * step, bookTop + SoulPages.GRID_TOP + row * SoulPages.TILE, step - TILE_GAP, SoulPages.TILE - TILE_GAP,
                Component.empty().append(entry.name()).append(", ").append(state), (graphics, button, lit) -> drawTile(graphics, button, lit, entry),
                () -> focusOn(entry.species()));
    }

    private void focusOn(String species) {
        focused = species;
        renaming = false;
        arrangeSheet();
    }

    private void replace(List<AbstractWidget> shown, List<PaperButton> fresh, int order) {
        GuiEventListener held = getFocused();
        Optional<AbstractWidget> before = shown.stream().filter(widget -> widget == held).findFirst();
        before.ifPresent(widget -> setFocused(null));
        shown.forEach(this::removeWidget);
        shown.clear();
        fresh.forEach(widget -> {
            widget.setTabOrderGroup(order);
            shown.add(addRenderableWidget(widget));
        });
        before.flatMap(old -> shown.stream().filter(widget -> widget.getX() == old.getX() && widget.getY() == old.getY()).findFirst())
                .ifPresent(this::setFocused);
    }

    private void arrangeSheet() {
        sheetChanged = false;
        if (!renaming) {
            closeNameField();
        }
        swatches.clear();
        List<PaperButton> fresh = new ArrayList<>();
        Optional<Soul> soul = focusedSoul();
        List<String> attacks = soul.isEmpty() ? List.of() : attacks();
        factLines = wrappedLines();
        room = SheetRoom.of(actionsTop() - PICTURE_GAP - pictureTop() - factsHeight(), bottom - top < TALL_PAGE ? SHORT_PICTURE : TALL_PICTURE,
                soul.isPresent(), !attacks.isEmpty());
        soul.ifPresent(known -> addSoulButtons(fresh, known, attacks));
        replace(sheet, fresh, SHEET_ORDER);
        if (renaming && name == null) {
            openNameField(focusedSoul().flatMap(Soul::name).orElse(""));
        }
    }

    private void addSoulButtons(List<PaperButton> fresh, Soul soul, List<String> attacks) {
        int next = pictureTop() + room.picture() + PICTURE_GAP + factsHeight();
        if (room.attack()) {
            fresh.add(attackButton(attacks, next));
            next += BUTTON_ROW;
        }
        if (room.colors()) {
            addSwatches(next + SWATCHES_TOP);
            fresh.addAll(swatches);
        }
        if (soul.awaitingApproval()) {
            fresh.add(new PaperButton(right, actionsTop(), pageWidth, BUTTON_HEIGHT, fitting(pageWidth, GuiText.of("souls.approve"), GuiText.of("souls.approve_short")),
                    PaperStyle::strong, () -> ClientRequests.send(new SoulPayloads.ApproveSoul(focused))));
        }
        boolean nameable = rules().filter(rules -> rules.canName(soul.level())).isPresent();
        int half = (pageWidth - BUTTON_GAP) / 2;
        PaperButton choose = new PaperButton(right, bottom - BUTTON_HEIGHT, nameable ? half : pageWidth, BUTTON_HEIGHT,
                GuiText.of(chosen() ? "souls.chosen" : "souls.choose"), PaperStyle::strong, () -> ClientRequests.send(new SoulPayloads.SelectSoul(focused)));
        choose.active = !chosen() && SoulLook.valid(focused);
        fresh.add(choose);
        if (nameable) {
            fresh.add(new PaperButton(right + half + BUTTON_GAP, bottom - BUTTON_HEIGHT, half, BUTTON_HEIGHT,
                    GuiText.of(renaming ? "souls.rename_done" : "souls.rename"), PaperStyle::plain, this::toggleNaming));
        }
    }

    private PaperButton attackButton(List<String> attacks, int y) {
        String picked = book().flatMap(known -> known.chosenAttack(focused)).filter(attacks::contains).orElse("");
        String readable = AnimationAbilities.readable(picked);
        Component label = picked.isEmpty() ? GuiText.of("souls.attack_auto")
                : fitting(pageWidth, GuiText.of("souls.attack", readable), GuiText.of("souls.attack_short", readable));
        return new PaperButton(right, y, pageWidth, BUTTON_HEIGHT, label, PaperStyle::plain,
                () -> ClientRequests.send(new SoulPayloads.ChooseAttack(focused, nextAttack(attacks, picked))));
    }

    private void addSwatches(int y) {
        int step = Math.min(SWATCH_STEP, (pageWidth + 2) / COLORS.size());
        for (int i = 0; i < COLORS.size(); i++) {
            int color = COLORS.get(i);
            swatches.add(new PaperButton(right + i * step, y, step - 2, step - 2, GuiText.of("souls.color_number", i + 1, COLORS.size()),
                    (graphics, button, lit) -> drawSwatch(graphics, button, lit, color), () -> ClientRequests.send(new SoulPayloads.SetSoulColor(color))));
        }
    }

    private void toggleNaming() {
        if (sheetChanged) {
            return;
        }
        if (renaming) {
            ClientRequests.send(new SoulPayloads.NameSoul(focused, name.getValue()));
        }
        renaming = !renaming;
        sheetChanged = true;
    }

    private void openNameField(String typed) {
        name = new PaperField(font, right, top + NAME_FIELD_TOP, pageWidth, 0, GuiText.of("souls.name_hint"), GuiText.of("souls.name_hint"));
        name.setMaxLength(SoulPayloads.NameSoul.MAX_LENGTH);
        name.setValue(typed);
        name.setTabOrderGroup(SHEET_ORDER);
        addRenderableWidget(name);
        setFocused(name);
    }

    private void closeNameField() {
        if (name == null) {
            return;
        }
        if (getFocused() == name) {
            setFocused(null);
        }
        removeWidget(name);
        name = null;
    }

    private Component fitting(int width, Component whole, Component shorter) {
        return font.width(whole) <= width - BUTTON_GAP ? whole : shorter;
    }

    private List<String> attacks() {
        return SoulLook.model(minecraft, focused).map(model -> AnimationAbilities.attacks(model.getClass())).orElse(List.of());
    }

    private static String nextAttack(List<String> attacks, String picked) {
        int index = attacks.indexOf(picked);
        return index + 1 < attacks.size() ? attacks.get(index + 1) : "";
    }

    @Override
    public void tick() {
        if (book().orElse(null) != shownBook || ClientSouls.bestiary() != shownBestiary) {
            readBook();
        } else if (sheetChanged || wrappedLines() != factLines) {
            arrangeSheet();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        SoulPortraits.work(2);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (book().isEmpty() || rules().isEmpty()) {
            return;
        }
        drawList(graphics, book().get());
        if (focused.isEmpty()) {
            lines(graphics, new Fact(GuiText.of("souls.empty", ClientSetup.RAISE_KEY.getTranslatedKeyMessage()), PaperStyle.INK), top);
            return;
        }
        drawSheet(graphics, book().get(), rules().get());
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        PaperStyle.book(graphics, bookLeft, bookTop, bookWidth, bookHeight);
    }

    private void drawList(GuiGraphics graphics, SoulBook book) {
        PaperStyle.title(graphics, font, title, left, top, pageWidth);
        PaperStyle.textEndingAt(graphics, font, GuiText.of("souls.total", book.souls().size(), entries.size()), left + pageWidth, top + 6, PaperStyle.DIM);
        PaperStyle.Icon.LENS.draw(graphics, left + 4, top + SEARCH_TOP + 3, PaperStyle.DIM);
        int center = left + pageWidth / 2;
        if (tiles.isEmpty()) {
            PaperStyle.centered(graphics, font, GuiText.of("souls.none_found"), center, bookTop + SoulPages.GRID_TOP + 30, pageWidth, PaperStyle.DIM);
        }
        Optional<String> pointed = tiles.stream().filter(AbstractWidget::isHoveredOrFocused).findFirst().map(tile -> tile.getMessage().getString());
        PaperStyle.centered(graphics, font, pointed.<Component>map(Component::literal).orElseGet(() -> GuiText.of("souls.page", page + 1, pages)), center,
                bookTop + bookHeight - FOOT + 3, pageWidth - 2 * ARROW_WIDTH, pointed.isPresent() ? PaperStyle.INK : PaperStyle.DIM);
    }

    private void drawTile(GuiGraphics graphics, PaperButton tile, boolean lit, SoulEntry entry) {
        if (entry.species().equals(focused) || lit) {
            graphics.fill(tile.getX(), tile.getY(), tile.getRight(), tile.getBottom(), entry.species().equals(focused) ? TILE_CHOSEN : TILE_LIT);
        }
        PortraitPainter.Box box = new PortraitPainter.Box(tile.getWidth() - 2 * TILE_INSET, PORTRAIT_HEIGHT);
        portrait(graphics, entry.species(), box, tile.getX() + tile.getWidth() / 2, tile.getY() + TILE_INSET,
                entry.missing() ? SoulPortraits.Look.FLAT : SoulPortraits.Look.NATURAL, entry.missing() ? MISSING_TILE : Ink.PALE);
        if (book().flatMap(SoulBook::selected).filter(entry.species()::equals).isPresent()) {
            PaperStyle.Icon.STAR.draw(graphics, tile.getRight() - 9, tile.getY() + 2, PaperStyle.ACCENT);
        }
        if (entry.soul().filter(Soul::awaitingApproval).isPresent()) {
            graphics.drawString(font, "!", tile.getX() + 4, tile.getY() + 2, PaperStyle.ACCENT, false);
        }
    }

    private void portrait(GuiGraphics graphics, String species, PortraitPainter.Box box, int center, int y, SoulPortraits.Look look, int color) {
        PortraitPainter.Figure.standing(species, box, center, y + box.height(), 1)
                .ifPresent(figure -> PortraitPainter.layer(graphics, figure, look, color, PortraitPainter.Cut.NONE));
        if (SoulPortraits.failed(species, box.width(), box.height())) {
            letter(graphics, species, center, y + box.height() / 2);
        }
    }

    private void letter(GuiGraphics graphics, String species, int center, int middle) {
        PaperStyle.centered(graphics, font, Component.literal(SoulLook.letter(species)), center, middle - font.lineHeight / 2, pageWidth, PaperStyle.DIM);
    }

    private void drawSwatch(GuiGraphics graphics, PaperButton swatch, boolean lit, int color) {
        int size = swatch.getWidth();
        graphics.fill(swatch.getX(), swatch.getY(), swatch.getRight(), swatch.getBottom(), 0xFF000000 | ClientSouls.tint(color));
        if (color == ClientSouls.color()) {
            graphics.renderOutline(swatch.getX() - 1, swatch.getY() - 1, size + 2, size + 2, PaperStyle.INK);
            graphics.renderOutline(swatch.getX(), swatch.getY(), size, size, PaperStyle.PAPER);
        } else if (lit) {
            graphics.renderOutline(swatch.getX(), swatch.getY(), size, size, PaperStyle.INK);
        }
    }

    private void drawSheet(GuiGraphics graphics, SoulBook book, SoulRules rules) {
        Optional<Soul> soul = focusedSoul();
        if (name == null) {
            PaperStyle.title(graphics, font, soul.map(known -> SoulLook.name(focused, known)).orElseGet(() -> SoulLook.name(focused)), right, top, pageWidth);
        }
        int below = top + TITLE_HEIGHT;
        if (soul.isPresent()) {
            Component grade = SoulLook.grade(rules, soul.get());
            Component level = GuiText.of("souls.level", soul.get().level());
            boolean beside = gradeFits(grade, level);
            PaperStyle.text(graphics, font, grade, right, below, PaperStyle.ACCENT);
            PaperStyle.text(graphics, font, level, beside ? right + font.width(grade) + GRADE_GAP : right, beside ? below : below + PaperStyle.LINE, PaperStyle.DIM);
        } else {
            graphics.drawString(font, GuiText.fitted(font, origin(focused), pageWidth), right, below, PaperStyle.DIM, false);
        }
        drawPicture(graphics, soul.isPresent());
        int y = drawGauge(graphics, book, rules, soul, pictureTop() + room.picture() + PICTURE_GAP);
        for (Fact fact : facts()) {
            y = lines(graphics, fact, y);
        }
        if (room.colors()) {
            drawColorWords(graphics, swatches.getFirst().getY() - SWATCHES_TOP);
        }
    }

    private void drawPicture(GuiGraphics graphics, boolean owned) {
        int y = pictureTop();
        int tall = room.picture();
        graphics.fill(right, y, right + pageWidth, y + tall, PICTURE_BACK);
        if (owned) {
            splitPicture(graphics, right + 1, y + 1, pageWidth - 2, tall - 2);
        } else {
            portrait(graphics, focused, new PortraitPainter.Box(pageWidth - 12, tall - 11), right + pageWidth / 2, y + 5, SoulPortraits.Look.FLAT, MISSING_PICTURE);
        }
        PaperStyle.frame(graphics, right, y, pageWidth, tall);
    }

    private void splitPicture(GuiGraphics graphics, int x, int y, int wide, int tall) {
        int color = swatches.stream().filter(AbstractWidget::isHoveredOrFocused).findFirst().map(swatch -> COLORS.get(swatches.indexOf(swatch))).orElseGet(ClientSouls::color);
        int seam = x + wide / 2;
        graphics.fill(x, y, seam, y + tall, NORMAL_BACK);
        graphics.fill(seam, y, x + wide, y + tall, SUMMONED_BACK);
        for (int band = 0; band < GLOW_BANDS; band++) {
            graphics.fill(seam, y, seam + 10 + band * 12, y + tall, Ink.faint(ClientSouls.tint(color), 0.12));
        }
        SoulLook.model(minecraft, focused).ifPresentOrElse(model -> SoulLook.guarded(graphics, focused, () -> {
            Runnable standing = () -> standing(graphics, model, seam, y, tall);
            SoulLook.clipped(graphics, x, y, seam, y + tall, standing);
            SoulLook.clipped(graphics, seam, y, x + wide, y + tall, () -> ClientSouls.preview(model.getId(), color, standing));
        }), () -> letter(graphics, focused, x + wide / 4, y + tall / 2));
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, ABOVE_FIGURE);
        graphics.fill(seam, y, seam + 1, y + tall, SEAM);
        PaperStyle.text(graphics, font, GuiText.of("souls.half_normal"), x + 5, y + tall - 11, PaperStyle.DIM);
        PaperStyle.textEndingAt(graphics, font, GuiText.of("souls.half_summoned"), x + wide - 5, y + tall - 11, SUMMONED_INK);
        graphics.pose().popPose();
    }

    private static void standing(GuiGraphics graphics, LivingEntity model, int center, int y, int tall) {
        double facing = FACING + Math.sin(Ink.clock() / 1000.0) * SWAY;
        SoulLook.standing(graphics, model, center, y + (float) (tall * FLOOR_SHARE), (float) (tall * FIGURE_SHARE), (float) facing, SEEN_FROM_ABOVE);
    }

    private int drawGauge(GuiGraphics graphics, SoulBook book, SoulRules rules, Optional<Soul> soul, int y) {
        if (soul.isPresent()) {
            boolean maxed = soul.get().level() >= rules.maxLevel();
            PaperStyle.gauge(graphics, right, y, pageWidth, maxed ? 1 : soul.get().xp() / rules.xpToNext(soul.get().level()), PaperStyle.EXPERIENCE);
            return y + GAUGE_ROOM;
        }
        double best = book.bestMark(focused);
        PaperStyle.text(graphics, font, GuiText.of("souls.best_mark"), right, y, PaperStyle.INK);
        PaperStyle.textEndingAt(graphics, font, Component.literal((int) (best * 100) + "%"), right + pageWidth, y, PaperStyle.ACCENT);
        PaperStyle.gauge(graphics, right, y + PaperStyle.LINE, pageWidth, best, PaperStyle.FURY);
        return y + PaperStyle.LINE + GAUGE_ROOM;
    }

    private int lines(GuiGraphics graphics, Fact fact, int y) {
        List<FormattedCharSequence> wrapped = font.split(fact.text(), pageWidth);
        if (y + wrapped.size() * PaperStyle.LINE > actionsTop()) {
            return y;
        }
        for (FormattedCharSequence line : wrapped) {
            graphics.drawString(font, line, right, y, fact.color(), false);
            y += PaperStyle.LINE;
        }
        return y + FACT_GAP;
    }

    private void drawColorWords(GuiGraphics graphics, int y) {
        Component label = GuiText.of("souls.color");
        Component hint = GuiText.of("souls.color_hint");
        PaperStyle.text(graphics, font, label, right, y, PaperStyle.INK);
        if (gradeFits(label, hint)) {
            PaperStyle.textEndingAt(graphics, font, hint, right + pageWidth, y, PaperStyle.DIM);
        }
    }

    private boolean gradeFits(Component first, Component second) {
        return font.width(first) + GRADE_GAP + font.width(second) <= pageWidth;
    }

    private int pictureTop() {
        boolean twoLines = focusedSoul().flatMap(soul -> rules().map(rules -> !gradeFits(SoulLook.grade(rules, soul), GuiText.of("souls.level", soul.level())))).orElse(false);
        return top + TITLE_HEIGHT + (twoLines ? 2 * PaperStyle.LINE : PaperStyle.LINE) + 1;
    }

    private int actionsTop() {
        if (focusedSoul().isEmpty()) {
            return bottom;
        }
        return bottom - BUTTON_HEIGHT - (focusedSoul().filter(Soul::awaitingApproval).isPresent() ? BUTTON_ROW : 0);
    }

    private int factsHeight() {
        int gauge = focusedSoul().isPresent() ? GAUGE_ROOM : GAUGE_ROOM + PaperStyle.LINE;
        return gauge + wrappedLines() * PaperStyle.LINE + facts().size() * FACT_GAP;
    }

    private int wrappedLines() {
        return facts().stream().mapToInt(fact -> font.split(fact.text(), pageWidth).size()).sum();
    }

    private List<Fact> facts() {
        if (focused.isEmpty() || book().isEmpty() || rules().isEmpty()) {
            return List.of();
        }
        return focusedSoul().map(soul -> ownedFacts(soul, rules().get())).orElseGet(() -> missingFacts(book().get().bestMark(focused)));
    }

    private List<Fact> missingFacts(double best) {
        List<Fact> facts = new ArrayList<>();
        int reached = MarkRules.stage(best);
        for (int stage = 1; stage <= MarkRules.STAGES; stage++) {
            boolean seen = stage <= reached;
            facts.add(new Fact(GuiText.of("souls.fury", stage, seen ? GuiText.of("souls.fury." + stage) : UNKNOWN), seen ? PaperStyle.INK : PaperStyle.DIM));
        }
        facts.add(new Fact(GuiText.of("souls.how_to_get", ClientSetup.RAISE_KEY.getTranslatedKeyMessage()), PaperStyle.DIM));
        return facts;
    }

    private List<Fact> ownedFacts(Soul soul, SoulRules rules) {
        List<Component> notes = new ArrayList<>();
        if (!SoulLook.valid(focused)) {
            notes.add(GuiText.of("souls.gone"));
        }
        boolean boss = SoulLook.boss(focused);
        int cap = minecraft.player == null ? 0 : (int) minecraft.player.getAttributeValue(ModAttributes.SUMMON_CAP);
        if (boss && cap < rules.bossSlots()) {
            notes.add(GuiText.of("souls.needs_slots", rules.bossSlots(), cap));
        }
        long cooldown = ClientSouls.cooldownSeconds(focused);
        if (cooldown > 0) {
            notes.add(GuiText.of("souls.regenerating", cooldown));
        }
        if (soul.awaitingApproval()) {
            notes.add(GuiText.of("souls.awaiting"));
        }
        long power = Math.round(rules.power(boss, rules.gradeOf(soul.level())) * 100);
        if (power > 100) {
            notes.add(GuiText.of("souls.empowered", power));
        }
        if (boss) {
            notes.add(GuiText.of("souls.sealed", power));
        }
        List<Fact> facts = new ArrayList<>(notes.stream().map(note -> new Fact(note, PaperStyle.ACCENT)).toList());
        facts.add(new Fact(nodes(soul), PaperStyle.INK));
        return facts;
    }

    private static Component nodes(Soul soul) {
        if (soul.nodes().isEmpty()) {
            return GuiText.of("souls.no_nodes");
        }
        List<String> names = soul.nodes().stream().limit(SHOWN_NODES)
                .map(id -> ClientSkillState.graph().flatMap(graph -> graph.node(id)).map(node -> SkillTexts.name(node).getString()).orElse(id)).toList();
        String more = soul.nodes().size() > SHOWN_NODES ? " +" + (soul.nodes().size() - SHOWN_NODES) : "";
        return GuiText.of("souls.nodes", String.join(", ", names) + more);
    }

    private static Component origin(String species) {
        return GuiText.of("souls.missing", SoulLook.origin(species));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (name != null && getFocused() == name && (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER)) {
            toggleNaming();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        turnPage(-(int) Math.signum(scrollY));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean chosen() {
        return book().flatMap(SoulBook::selected).filter(focused::equals).isPresent();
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
