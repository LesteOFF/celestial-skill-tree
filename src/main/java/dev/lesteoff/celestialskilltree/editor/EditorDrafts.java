package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.Gson;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class EditorDrafts {
    private static final Gson GSON = new Gson();

    private record Draft(Map<String, String> original, Map<String, String> current) {
    }

    public enum Outcome { NONE, RESTORED, OUTDATED }

    public record Opened(EditorDocument document, Outcome outcome) {
    }

    private final Path file;
    private int savedVersion;

    public EditorDrafts(Path folder, String place) {
        file = folder.resolve(place.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.-]", "_") + EditorDocument.JSON);
    }

    public void save(EditorDocument document) {
        if (document.version() == savedVersion) {
            return;
        }
        if (!document.hasEdits()) {
            forget();
            savedVersion = document.version();
            return;
        }
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(temporary, GSON.toJson(new Draft(document.originalText(), document.toText())), StandardCharsets.UTF_8);
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            savedVersion = document.version();
        } catch (IOException failure) {
            CelestialSkillTree.LOGGER.warn("[skill editor] could not save the draft {}: {}", file, failure.getMessage());
        }
    }

    public void forget() {
        savedVersion = 0;
        try {
            Files.deleteIfExists(file);
        } catch (IOException failure) {
            CelestialSkillTree.LOGGER.warn("[skill editor] could not delete the draft {}: {}", file, failure.getMessage());
        }
    }

    public Opened open(EditorDocument served) {
        savedVersion = 0;
        if (!Files.isRegularFile(file)) {
            return new Opened(served, Outcome.NONE);
        }
        Optional<EditorDocument> resumed = read().filter(draft -> draft.original().equals(served.originalText())).flatMap(draft -> resume(served, draft));
        if (resumed.isPresent()) {
            return new Opened(resumed.get(), Outcome.RESTORED);
        }
        if (read().filter(draft -> draft.current().equals(served.originalText())).isPresent()) {
            forget();
            return new Opened(served, Outcome.NONE);
        }
        setAside();
        return new Opened(served, Outcome.OUTDATED);
    }

    public Path outdatedFile() {
        return file.resolveSibling(file.getFileName() + ".old");
    }

    private Optional<Draft> read() {
        try {
            return Optional.ofNullable(GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Draft.class))
                    .filter(draft -> draft.original() != null && draft.current() != null);
        } catch (IOException | RuntimeException unreadable) {
            CelestialSkillTree.LOGGER.warn("[skill editor] unreadable draft {}: {}", file, unreadable.getMessage());
            return Optional.empty();
        }
    }

    private static Optional<EditorDocument> resume(EditorDocument served, Draft draft) {
        try {
            return Optional.of(served.resumedFrom(draft.current()));
        } catch (RuntimeException unreadable) {
            return Optional.empty();
        }
    }

    private void setAside() {
        try {
            Files.move(file, outdatedFile(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException failure) {
            CelestialSkillTree.LOGGER.warn("[skill editor] could not set the draft {} aside: {}", file, failure.getMessage());
        }
    }
}
