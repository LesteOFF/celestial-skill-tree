package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.network.Payloads;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class EditorState {
    private static final NodeClipboard CLIPBOARD = new NodeClipboard();
    private static EditorDocument document;
    private static int treeRevision;
    private static Payloads.EditorResult lastResult;
    private static Runnable onChange = () -> { };

    private EditorState() {
    }

    public static void onOpen(Payloads.EditorOpen open) {
        Optional<Map<String, String>> files = EditorCodec.unpack(open.files(), EditorCodec.MAX_DOCUMENT_BYTES);
        if (files.isEmpty()) {
            return;
        }
        document = open.unsaved() ? EditorDocument.unsavedFromText(files.get()) : EditorDocument.fromText(files.get());
        treeRevision = open.treeRevision();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof StartChoiceScreen) {
            minecraft.setScreen(new EditorScreen());
        } else if (minecraft.screen instanceof EditorScreen screen) {
            screen.reloaded();
        }
        onChange.run();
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
        document = null;
        lastResult = null;
        CLIPBOARD.clear();
        Choices.forget();
        IconCatalog.forget();
        onChange = () -> { };
    }
}
