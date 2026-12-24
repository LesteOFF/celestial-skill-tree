package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorDrafts;
import dev.lesteoff.celestialskilltree.network.Payloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.neoforged.fml.loading.FMLPaths;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class EditorState {
    private static final NodeClipboard CLIPBOARD = new NodeClipboard();
    private static final String LOCAL_WORLD = "local_world";
    private static EditorDocument document;
    private static EditorDrafts drafts;
    private static UUID pendingApply;
    private static int treeRevision;
    private static Payloads.EditorResult lastResult;
    private static int resultVersion;
    private static double servedShare;
    private static Runnable onChange = () -> { };

    private EditorState() {
    }

    public static void onOpen(Payloads.EditorOpen open) {
        Optional<Map<String, String>> files = EditorCodec.unpack(open.files(), EditorCodec.MAX_DOCUMENT_BYTES);
        if (files.isEmpty()) {
            return;
        }
        EditorDocument served = open.unsaved() ? EditorDocument.unsavedFromText(files.get()) : EditorDocument.fromText(files.get());
        if (document == null) {
            document = openWithDraft(served);
        } else {
            drafts.forget();
            document = served;
        }
        pendingApply = null;
        treeRevision = open.treeRevision();
        if (lastResult != null && !lastResult.ok()) {
            lastResult = null;
        }
        resultVersion = document.version();
        servedShare = (double) open.files().length / EditorCodec.MAX_PACKED_BYTES;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof StartChoiceScreen) {
            minecraft.setScreen(new EditorScreen());
        } else if (minecraft.screen instanceof EditorScreen screen) {
            screen.reloaded();
        }
        onChange.run();
    }

    private static EditorDocument openWithDraft(EditorDocument served) {
        Minecraft minecraft = Minecraft.getInstance();
        ServerData server = minecraft.getCurrentServer();
        drafts = new EditorDrafts(FMLPaths.GAMEDIR.get().resolve(CelestialSkillTree.MODID).resolve("drafts"),
                server == null ? LOCAL_WORLD : server.ip);
        EditorDrafts.Opened opened = drafts.open(served);
        if (opened.outcome() == EditorDrafts.Outcome.RESTORED) {
            minecraft.gui.getChat().addMessage(EditorGui.text("draft_restored"));
        } else if (opened.outcome() == EditorDrafts.Outcome.OUTDATED) {
            minecraft.gui.getChat().addMessage(EditorGui.text("draft_outdated", drafts.outdatedFile().toString()));
        }
        return opened.document();
    }

    static void saveDraft() {
        if (document != null) {
            drafts.save(document);
        }
    }

    static UUID beginApply() {
        saveDraft();
        pendingApply = UUID.randomUUID();
        return pendingApply;
    }

    static Optional<UUID> pendingApply() {
        return Optional.ofNullable(pendingApply);
    }

    public static void onChooseStart() {
        Minecraft.getInstance().setScreen(StartChoiceScreen.chooseStart());
    }

    public static void onConfirmSwitch() {
        Minecraft.getInstance().setScreen(StartChoiceScreen.confirmSwitch());
    }

    public static void onExit() {
        close();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof EditorScreen || minecraft.screen instanceof StartChoiceScreen) {
            minecraft.setScreen(null);
        }
    }

    public static boolean editing() {
        return document != null;
    }

    public static void onResult(Payloads.EditorResult result) {
        lastResult = result;
        resultVersion = document == null ? 0 : document.version();
        if (!result.ok() && result.requestId().equals(pendingApply)) {
            pendingApply = null;
        }
        onChange.run();
    }

    public static Optional<EditorDocument> document() {
        return Optional.ofNullable(document);
    }

    public static int treeRevision() {
        return treeRevision;
    }

    public static Optional<Payloads.EditorResult> lastResult() {
        return Optional.ofNullable(lastResult);
    }

    static Optional<Payloads.EditorResult> resultForTheseEdits() {
        return lastResult().filter(result -> document != null && document.version() == resultVersion);
    }

    static double servedShare() {
        return servedShare;
    }

    public static List<String> lastErrors() {
        return lastResult == null ? List.of() : lastResult.errors();
    }

    static NodeClipboard clipboard() {
        return CLIPBOARD;
    }

    static void listen(Runnable listener) {
        onChange = listener;
    }

    public static void close() {
        saveDraft();
        document = null;
        pendingApply = null;
        lastResult = null;
        CLIPBOARD.clear();
        Choices.forget();
        IconCatalog.forget();
        onChange = () -> { };
    }
}
