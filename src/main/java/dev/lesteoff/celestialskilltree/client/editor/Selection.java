package dev.lesteoff.celestialskilltree.client.editor;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

final class Selection {
    private final LinkedHashSet<String> ids = new LinkedHashSet<>();
    private String primary;

    void set(String id) {
        ids.clear();
        primary = null;
        if (id != null && !id.isEmpty()) {
            ids.add(id);
            primary = id;
        }
    }

    void toggle(String id) {
        if (id == null || id.isEmpty()) {
            return;
        }
        if (ids.remove(id)) {
            primary = lastId();
        } else {
            ids.add(id);
            primary = id;
        }
    }

    void addAll(Collection<String> more) {
        if (more == null || more.isEmpty()) {
            return;
        }
        for (String id : more) {
            if (id != null && !id.isEmpty()) {
                ids.add(id);
                primary = id;
            }
        }
    }

    void toggleAll(Collection<String> batch) {
        if (batch == null) {
            return;
        }
        for (String id : batch) {
            toggle(id);
        }
    }

    void clear() {
        ids.clear();
        primary = null;
    }

    Set<String> ids() {
        return Collections.unmodifiableSet(ids);
    }

    Optional<String> primary() {
        return Optional.ofNullable(primary);
    }

    boolean contains(String id) {
        return ids.contains(id);
    }

    boolean isEmpty() {
        return ids.isEmpty();
    }

    int size() {
        return ids.size();
    }

    void retainValid(Set<String> validIds) {
        ids.retainAll(validIds);
        if (primary != null && !ids.contains(primary)) {
            primary = lastId();
        }
    }

    private String lastId() {
        String last = null;
        for (String id : ids) {
            last = id;
        }
        return last;
    }
}
