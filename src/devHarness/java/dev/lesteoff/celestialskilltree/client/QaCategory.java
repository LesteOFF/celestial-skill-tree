package dev.lesteoff.celestialskilltree.client;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

enum QaCategory {
    TREE, ECLIPSE, SKY, SHOWCASE, ASTRAL, EDITOR, LEGENDARY, SKILLWORLD, CLASSES, HUD, SUMMONER, MARK, BOOK, SOULMOB, SOULFIGHT, ARISE, ARISE_FEATURES;

    private static final List<String> REQUESTED = Arrays.stream(System.getProperty("celestialskilltree.qa", "").split(","))
            .map(String::trim).filter(name -> !name.isEmpty()).map(name -> name.toUpperCase(Locale.ROOT)).toList();

    void include(Runnable addSteps) {
        if (REQUESTED.isEmpty() || REQUESTED.contains(name())) {
            addSteps.run();
        }
    }

    void includeInOwnFolder(QaScript qa, Runnable addSteps) {
        include(() -> {
            qa.saveInto(name().toLowerCase(Locale.ROOT));
            addSteps.run();
        });
    }

    boolean requestedByName() {
        return REQUESTED.contains(name());
    }

    static void checkRequested(QaScript qa) {
        List<String> known = Arrays.stream(values()).map(Enum::name).toList();
        REQUESTED.forEach(name -> qa.expect("the QA category " + name.toLowerCase(Locale.ROOT) + " exists (known: "
                + String.join(", ", known).toLowerCase(Locale.ROOT) + ")", known.contains(name)));
    }
}
