package dev.lesteoff.celestialskilltree.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.data.SkillTreeManager;
import dev.lesteoff.celestialskilltree.editor.EditorCodec;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EditorOperation;
import dev.lesteoff.celestialskilltree.editor.TreeFolder;
import dev.lesteoff.celestialskilltree.graph.GraphParser;
import dev.lesteoff.celestialskilltree.graph.ValidationReport;
import dev.lesteoff.celestialskilltree.network.Payloads;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class EditorSessions {
    public static final int PERMISSION = 3;
    public static final String NO_PERMISSION = "editor.celestialskilltree.no_permission";
    public static final String NOT_HOLDER = "editor.celestialskilltree.not_holder";
    public static final String STALE = "editor.celestialskilltree.stale";
    public static final String TOO_BIG = "editor.celestialskilltree.too_big";
    public static final String UNREADABLE = "editor.celestialskilltree.unreadable";
    public static final String RATE_LIMITED = "editor.celestialskilltree.rate_limited";
    public static final String LOCKED = "message.celestialskilltree.editor.locked";
    public static final String MODE_ON = "message.celestialskilltree.editor.mode_on";
    public static final String MODE_OFF = "message.celestialskilltree.editor.mode_off";
    private static final String OPEN_KEY = "key.celestialskilltree.open";

    private record Holder(UUID id, String name) {
    }

    private static Holder holder;

    private EditorSessions() {
    }

    public static boolean canEdit(ServerPlayer player) {
        return player.hasPermissions(PERMISSION);
    }

    public static synchronized Optional<String> claim(ServerPlayer player) {
        if (holder != null && !holder.id().equals(player.getUUID()) && stillEditing(player.server, holder.id())) {
            return Optional.of(holder.name());
        }
        holder = new Holder(player.getUUID(), player.getGameProfile().getName());
        return Optional.empty();
    }

    private static boolean stillEditing(MinecraftServer server, UUID id) {
        ServerPlayer editor = server.getPlayerList().getPlayer(id);
        return editor != null && canEdit(editor);
    }

    public static synchronized void release(ServerPlayer player) {
        if (holds(player)) {
            holder = null;
        }
    }

    public static synchronized boolean holds(ServerPlayer player) {
        return holder != null && holder.id().equals(player.getUUID());
    }

    public static boolean toggle(ServerPlayer player) {
        if (!canEdit(player)) {
            return false;
        }
        if (holds(player)) {
            release(player);
            SkillService.send(player, new Payloads.EditorClose());
            player.sendSystemMessage(Component.translatable(MODE_OFF));
            return true;
        }
        Optional<String> editing = claim(player);
        if (editing.isPresent()) {
            player.sendSystemMessage(Component.translatable(LOCKED, editing.get()));
            return false;
        }
        sendDocument(player);
        player.sendSystemMessage(Component.translatable(MODE_ON, Component.keybind(OPEN_KEY)));
        return true;
    }

    public static void onApply(Payloads.EditorApply message, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            SkillService.send(player, apply(player, message));
        }
    }

    public static Payloads.EditorResult apply(ServerPlayer player, Payloads.EditorApply message) {
        Optional<String> refusal = refusal(player, message);
        if (refusal.isPresent()) {
            return refused(message.requestId(), refusal.get());
        }
        Optional<Map<String, String>> files = EditorCodec.unpack(message.changedFiles(), EditorCodec.MAX_CHANGED_BYTES);
        if (files.isEmpty()) {
            return refused(message.requestId(), TOO_BIG);
        }
        if (files.get().size() > GraphParser.MAX_NODES
                || files.get().values().stream().anyMatch(text -> text.getBytes(StandardCharsets.UTF_8).length > EditorCodec.MAX_FILE_BYTES)) {
            return refused(message.requestId(), TOO_BIG);
        }
        EditorDocument document = TreeFolder.currentDocument(player.server);
        for (Map.Entry<String, String> file : files.get().entrySet()) {
            Optional<JsonElement> json = parse(file.getValue());
            if (json.isEmpty() || !json.get().isJsonObject()) {
                return refused(message.requestId(), UNREADABLE);
            }
            document.apply(new EditorOperation.ReplaceFile(file.getKey(), json.get().getAsJsonObject()));
        }
        TreeFolder.Result result = TreeFolder.write(player.server, document);
        boolean ok = !result.report().hasErrors();
        if (ok) {
            CelestialSkillTree.LOGGER.info("[skill editor] {} applied {} file(s): {}", player.getGameProfile().getName(), result.written().size(),
                    result.written());
            result.reload().thenRun(() -> {
                if (holds(player)) {
                    sendDocument(player);
                }
            });
        }
        return Payloads.EditorResult.of(message.requestId(), ok, lines(result.report().errors()), lines(result.report().warnings()));
    }

    public static void forget(ServerPlayer player) {
        release(player);
    }

    private static Optional<String> refusal(ServerPlayer player, Payloads.EditorApply message) {
        if (!canEdit(player)) {
            return Optional.of(NO_PERMISSION);
        }
        if (!holds(player)) {
            return Optional.of(NOT_HOLDER);
        }
        if (!SkillRequests.withinRateLimit(player)) {
            return Optional.of(RATE_LIMITED);
        }
        if (message.expectedTreeRevision() != SkillTreeManager.revision()) {
            return Optional.of(STALE);
        }
        return Optional.empty();
    }

    private static void sendDocument(ServerPlayer player) {
        byte[] packed = EditorCodec.pack(TreeFolder.currentDocument(player.server).toText());
        if (packed.length > EditorCodec.MAX_PACKED_BYTES) {
            release(player);
            player.sendSystemMessage(Component.translatable(TOO_BIG));
            return;
        }
        SkillService.send(player, new Payloads.EditorOpen(packed, SkillTreeManager.revision()));
    }

    private static Optional<JsonElement> parse(String text) {
        try {
            return Optional.of(JsonParser.parseString(text));
        } catch (RuntimeException unreadable) {
            return Optional.empty();
        }
    }

    private static Payloads.EditorResult refused(UUID requestId, String reason) {
        return Payloads.EditorResult.of(requestId, false, List.of(reason), List.of());
    }

    private static List<String> lines(List<ValidationReport.Issue> issues) {
        return issues.stream().map(ValidationReport.Issue::toString).toList();
    }
}
