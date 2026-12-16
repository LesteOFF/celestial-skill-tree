package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

public final class EditorDocument {
    public static final String NAMESPACE = "celestialskilltree";
    public static final String JSON = ".json";

    private record Step(Map<String, Optional<JsonObject>> before, Map<String, Optional<JsonObject>> after) {
    }

    private final Map<String, JsonObject> original;
    private final Map<String, JsonObject> current;
    private final boolean unsaved;
    private final Deque<Step> undo = new ArrayDeque<>();
    private final Deque<Step> redo = new ArrayDeque<>();
    private EditorOperation.SetField typing;
    private int version;
    private int countedVersion = -1;
    private int changedCount;

    public EditorDocument(Map<String, JsonObject> files) {
        this(files, files, false);
    }

    public EditorDocument(Map<String, JsonObject> original, Map<String, JsonObject> current) {
        this(original, current, false);
    }

    private EditorDocument(Map<String, JsonObject> original, Map<String, JsonObject> current, boolean unsaved) {
        this.original = copy(original);
        this.current = copy(current);
        this.unsaved = unsaved;
    }

    public static EditorDocument unsaved(Map<String, JsonObject> files) {
        return new EditorDocument(files, files, true);
    }

    public static EditorDocument fromText(Map<String, String> files) {
        return new EditorDocument(parseText(files));
    }

    public static EditorDocument unsavedFromText(Map<String, String> files) {
        return unsaved(parseText(files));
    }

    private static Map<String, JsonObject> parseText(Map<String, String> files) {
        Map<String, JsonObject> parsed = new TreeMap<>();
        files.forEach((path, text) -> parsed.put(path, JsonParser.parseString(text).getAsJsonObject()));
        return parsed;
    }

    public static Map<String, String> toText(Map<String, JsonObject> files) {
        Map<String, String> text = new TreeMap<>();
        files.forEach((path, json) -> text.put(path, json.toString()));
        return text;
    }

    public Map<String, String> toText() {
        return toText(current);
    }

    public Map<String, JsonObject> files() {
        return Collections.unmodifiableMap(copy(current));
    }

    public Optional<JsonObject> file(String path) {
        return Optional.ofNullable(current.get(path));
    }

    public void apply(EditorOperation operation) {
        change(operation, snapshotAll());
        typing = null;
    }

    public void type(EditorOperation.SetField field) {
        boolean sameField = typing != null && field.path().equals(typing.path()) && field.pointer().equals(typing.pointer());
        Map<String, Optional<JsonObject>> before = snapshotAll();
        if (sameField) {
            undo.pop().before().forEach(before::put);
        }
        change(field, before);
        typing = field;
    }

    private void change(EditorOperation operation, Map<String, Optional<JsonObject>> beforeAll) {
        operation.applyTo(current);
        Map<String, Optional<JsonObject>> before = new HashMap<>();
        Map<String, Optional<JsonObject>> after = new HashMap<>();
        Set<String> allKeys = new TreeSet<>(beforeAll.keySet());
        allKeys.addAll(current.keySet());
        for (String path : allKeys) {
            Optional<JsonObject> prev = beforeAll.getOrDefault(path, Optional.empty());
            Optional<JsonObject> next = Optional.ofNullable(current.get(path));
            if (!Objects.equals(prev, next)) {
                before.put(path, prev);
                after.put(path, next.map(JsonObject::deepCopy));
            }
        }
        undo.push(new Step(before, after));
        redo.clear();
        version++;
    }

    public void endTyping() {
        typing = null;
    }

    public int version() {
        return version;
    }

    public void revertAll() {
        current.clear();
        current.putAll(copy(original));
        undo.clear();
        redo.clear();
        typing = null;
        version++;
    }

    public boolean undo() {
        return move(undo, redo, Step::before);
    }

    public boolean redo() {
        return move(redo, undo, Step::after);
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public boolean isDirty() {
        return changedCount() > 0;
    }

    public int changedCount() {
        if (countedVersion != version) {
            changedCount = changedFiles().size() + removedFiles().size();
            countedVersion = version;
        }
        return changedCount;
    }

    public Set<String> removedFiles() {
        Set<String> removed = new TreeSet<>();
        for (String path : original.keySet()) {
            if (!current.containsKey(path)) {
                removed.add(path);
            }
        }
        return Collections.unmodifiableSet(removed);
    }

    public boolean changed(String path, String pointer) {
        Optional<JsonElement> before = Optional.ofNullable(original.get(path)).flatMap(file -> JsonPointer.get(file, pointer));
        Optional<JsonElement> after = file(path).flatMap(file -> JsonPointer.get(file, pointer));
        return !before.equals(after);
    }

    public Map<String, JsonObject> changedFiles() {
        if (unsaved) {
            return copy(current);
        }
        Map<String, JsonObject> changed = new TreeMap<>();
        current.forEach((path, file) -> {
            JsonObject before = original.get(path);
            if (!Objects.equals(before, file)) {
                changed.put(path, file.deepCopy());
            }
        });
        return changed;
    }

    private boolean move(Deque<Step> from, Deque<Step> to, Function<Step, Map<String, Optional<JsonObject>>> side) {
        if (from.isEmpty()) {
            return false;
        }
        typing = null;
        Step step = from.pop();
        side.apply(step).forEach((path, file) -> file.ifPresentOrElse(json -> current.put(path, json.deepCopy()), () -> current.remove(path)));
        to.push(step);
        version++;
        return true;
    }

    private Map<String, Optional<JsonObject>> snapshotAll() {
        Map<String, Optional<JsonObject>> files = new HashMap<>();
        current.forEach((path, file) -> files.put(path, Optional.of(file.deepCopy())));
        return files;
    }

    private static Map<String, JsonObject> copy(Map<String, JsonObject> files) {
        Map<String, JsonObject> copy = new TreeMap<>();
        files.forEach((path, file) -> copy.put(path, file.deepCopy()));
        return copy;
    }
}
