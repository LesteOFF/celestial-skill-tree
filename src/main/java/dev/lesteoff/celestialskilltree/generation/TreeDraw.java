package dev.lesteoff.celestialskilltree.generation;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public record TreeDraw(List<ClassDraw> classes, Optional<String> shortcutClass, Optional<StarDraw> star,
                       Map<String, SpecializationDraw> specializations) {
    public TreeDraw(List<ClassDraw> classes, Optional<String> shortcutClass, Optional<StarDraw> star) {
        this(classes, shortcutClass, star, Map.of());
    }

    public static final TreeDraw EMPTY = new TreeDraw(List.of());
    public static final String TRUNK_SKILL = "trunk";

    public TreeDraw(List<ClassDraw> classes) {
        this(classes, Optional.empty(), Optional.empty());
    }

    public enum Role {
        NOTABLE("notable"),
        GATE("gate"),
        MINOR("minor");

        private final String prefix;

        Role(String prefix) {
            this.prefix = prefix;
        }
    }

    public record Placement(Role role, Optional<String> theme, Optional<String> notable) {
        private static final String ROLE_END = ":";
        private static final String NOTABLE_START = "|";

        public static Placement notable(String theme, String notable) {
            return new Placement(Role.NOTABLE, Optional.of(theme), Optional.of(notable));
        }

        public static Placement gate(String theme, String notable) {
            return new Placement(Role.GATE, Optional.of(theme), Optional.of(notable));
        }

        public static Placement generatedGate() {
            return new Placement(Role.GATE, Optional.empty(), Optional.empty());
        }

        public static Placement minor(String skill) {
            return new Placement(Role.MINOR, Optional.of(skill), Optional.empty());
        }

        public static Placement minor(String skill, int copy) {
            return new Placement(Role.MINOR, Optional.of(skill), Optional.of(String.valueOf(copy)));
        }

        public Optional<String> copy() {
            return role == Role.MINOR ? notable : Optional.empty();
        }

        public boolean isGenerated() {
            return role == Role.GATE && theme.isEmpty();
        }

        public String write() {
            String body = theme.map(id -> ROLE_END + id + notable.map(name -> NOTABLE_START + name).orElse("")).orElse("");
            return role.prefix + body;
        }

        public static Optional<Placement> read(String text) {
            for (Role role : Role.values()) {
                if (text.equals(role.prefix) && role == Role.GATE) {
                    return Optional.of(generatedGate());
                }
                if (text.startsWith(role.prefix + ROLE_END)) {
                    String body = text.substring(role.prefix.length() + ROLE_END.length());
                    int split = body.indexOf(NOTABLE_START);
                    return Optional.of(split < 0 ? new Placement(role, Optional.of(body), Optional.empty())
                            : new Placement(role, Optional.of(body.substring(0, split)), Optional.of(body.substring(split + 1))));
                }
            }
            return Optional.empty();
        }
    }

    public record ClassDraw(String classId, Map<String, Placement> placements, List<String> keystones, List<String> legendaries) {
        public ClassDraw(String classId, Map<String, Placement> placements, List<String> keystones) {
            this(classId, placements, keystones, List.of());
        }
    }

    public Optional<ClassDraw> of(String classId) {
        return classes.stream().filter(drawn -> drawn.classId().equals(classId)).findFirst();
    }
}
