package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.editor.TreeFolder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

final class QaSavedTree {
    private QaSavedTree() {
    }

    static void setAside() {
        Path tree = TreeFolder.folder();
        try {
            if (Files.exists(tree) && !Files.exists(held())) {
                Files.move(tree, held());
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    static void restore() {
        if (!Files.exists(held())) {
            return;
        }
        try {
            delete(TreeFolder.folder());
            Files.move(held(), TreeFolder.folder());
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static Path held() {
        return TreeFolder.folder().resolveSibling("tree.qa-hold");
    }

    private static void delete(Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(folder)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
