package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lesteoff.celestialskilltree.generation.CatalogParser;
import dev.lesteoff.celestialskilltree.generation.CatalogSources;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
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
    public static final String LAYOUT = NAMESPACE + "/skill_layout/main.json";
    public static final String RULES = NAMESPACE + "/skill_rules/main.json";

    public enum Folder {
        CLASSES("skill_classes"), THEMES("skill_themes"), KEYSTONES("skill_keystones"), RULES("skill_rules"), LAYOUT("skill_layout");

        public static final List<Folder> CATALOG = List.of(CLASSES, THEMES, KEYSTONES, RULES);

        private final String directory;

        Folder(String directory) {
            this.directory = directory;
        }

        public String directory() {
            return directory;
        }

        public String path(String id) {
            int colon = id.indexOf(':');
            return id.substring(0, colon) + "/" + directory + "/" + id.substring(colon + 1) + JSON;
        }

        public static Optional<Folder> of(String path) {
            String[] parts = path.split("/", 3);
            if (parts.length < 3 || !path.endsWith(JSON)) {
                return Optional.empty();
            }
            for (Folder folder : values()) {
                if (folder.directory.equals(parts[1])) {
                    return Optional.of(folder);
                }
            }
            return Optional.empty();
        }

        public static String id(String path) {
            String[] parts = path.split("/", 3);
            return parts[0] + ":" + parts[2].substring(0, parts[2].length() - JSON.length());
        }
    }

    private record Step(Map<String, Optional<JsonObject>> before, Map<String, Optional<JsonObject>> after) {
    }

    private final Map<String, JsonObject> original;
    private final Map<String, JsonObject> current;
    private final Deque<Step> undo = new ArrayDeque<>();
    private final Deque<Step> redo = new ArrayDeque<>();
    private EditorOperation.SetField typing;
    private int version;
    private int countedVersion = -1;
    private int changedCount;

    public EditorDocument(Map<String, JsonObject> files) {
        this.original = copy(files);
        this.current = copy(files);
    }

    public static EditorDocument fromText(Map<String, String> files) {
        Map<String, JsonObject> parsed = new TreeMap<>();
        files.forEach((path, text) -> parsed.put(path, JsonParser.parseString(text).getAsJsonObject()));
        return new EditorDocument(parsed);
    }

    public static Map<String, String> toText(Map<String, JsonObject> files) {
        Map<String, String> text = new TreeMap<>();
        files.forEach((path, json) -> text.put(path, json.toString()));
        return text;
    }

    public Map<String, String> toText() {
        return toText(current);
    }

    public static boolean isDisabled(JsonElement file) {
        return file != null && CatalogParser.isDisabled(file);
    }

    public static JsonObject disabledFile() {
        JsonObject file = new JsonObject();
        file.addProperty(CatalogParser.DISABLED, true);
        return file;
    }

    public Map<String, JsonObject> files() {
        return Collections.unmodifiableMap(copy(current));
    }

    public Optional<JsonObject> file(String path) {
        return Optional.ofNullable(current.get(path));
    }

    public Optional<JsonObject> entry(Folder folder, String id) {
        return file(folder.path(id)).filter(file -> !isDisabled(file));
    }

    public void apply(EditorOperation operation) {
        change(operation, snapshot(operation.paths()));
        typing = null;
    }

    public void type(EditorOperation.SetField field) {
        boolean sameField = typing != null && field.path().equals(typing.path()) && field.pointer().equals(typing.pointer());
        change(field, sameField ? undo.pop().before() : snapshot(field.paths()));
        typing = field;
    }

    private void change(EditorOperation operation, Map<String, Optional<JsonObject>> before) {
        operation.applyTo(current);
        undo.push(new Step(before, snapshot(operation.paths())));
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
            changedCount = changedFiles().size();
            countedVersion = version;
        }
        return changedCount;
    }

    public boolean changed(String path, String pointer) {
        Optional<JsonElement> before = Optional.ofNullable(original.get(path)).flatMap(file -> JsonPointer.get(file, pointer));
        Optional<JsonElement> after = file(path).flatMap(file -> JsonPointer.get(file, pointer));
        return !before.equals(after);
    }

    public Map<String, JsonObject> changedFiles() {
        Map<String, JsonObject> changed = new TreeMap<>();
        current.forEach((path, file) -> {
            JsonObject before = original.get(path);
            boolean disabledNewFile = before == null && isDisabled(file);
            if (!Objects.equals(before, file) && !disabledNewFile) {
                changed.put(path, file.deepCopy());
            }
        });
        return changed;
    }

    public CatalogSources toSources() {
        Map<Folder, Map<String, JsonElement>> byFolder = new EnumMap<>(Folder.class);
        Folder.CATALOG.forEach(folder -> byFolder.put(folder, new TreeMap<>()));
        current.forEach((path, file) -> Folder.of(path).filter(byFolder::containsKey).filter(folder -> !isDisabled(file))
                .ifPresent(folder -> byFolder.get(folder).put(Folder.id(path), file.deepCopy())));
        Optional<JsonElement> rules = file(RULES).filter(file -> !isDisabled(file)).map(JsonObject::deepCopy);
        return new CatalogSources(byFolder.get(Folder.CLASSES), byFolder.get(Folder.THEMES), byFolder.get(Folder.KEYSTONES), rules);
    }

    public Set<String> ids(Folder folder) {
        Set<String> ids = new TreeSet<>();
        current.forEach((path, file) -> Folder.of(path).filter(folder::equals).filter(found -> !isDisabled(file))
                .ifPresent(found -> ids.add(Folder.id(path))));
        return ids;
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

    private Map<String, Optional<JsonObject>> snapshot(Set<String> paths) {
        Map<String, Optional<JsonObject>> files = new HashMap<>();
        paths.forEach(path -> files.put(path, Optional.ofNullable(current.get(path)).map(JsonObject::deepCopy)));
        return files;
    }

    private static Map<String, JsonObject> copy(Map<String, JsonObject> files) {
        Map<String, JsonObject> copy = new TreeMap<>();
        files.forEach((path, file) -> copy.put(path, file.deepCopy()));
        return copy;
    }
}
