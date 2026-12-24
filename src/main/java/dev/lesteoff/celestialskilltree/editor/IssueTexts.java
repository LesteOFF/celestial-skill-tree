package dev.lesteoff.celestialskilltree.editor;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

public final class IssueTexts {
    private static final String NUMBER = "(-?\\d+(?:\\.\\d+)?(?:E\\d+)?)";

    public record Text(String key, List<String> arguments) {
    }

    public record Rule(String key, Pattern pattern) {
        public int arguments() {
            return pattern.matcher("").groupCount();
        }
    }

    private static final List<Rule> RULES = List.of(
            rule("needs_root", "tree has no (?:root )?nodes"),
            rule("duplicate_link", "duplicate edge between '(.+)' and '(.+)'"),
            rule("duplicate_id", "duplicate (?:node id|class|sector|image|connection id).*"),
            rule("self_link", "self edge on .*|a link needs two different nodes"),
            rule("invalid_id", "invalid (?:node|namespaced) id '(.*)'"),
            rule("invalid_tag", "invalid tag '(.*)'"),
            rule("unknown_skill", "unknown (?:node|member|start_view node) '(.*)'"),
            rule("unknown_sector", "unknown (?:class|sector) '(.*)'"),
            rule("unknown_id", "unknown (?:attribute|mob effect) '(.*)'"),
            rule("unknown_choice", "(?:unknown|unsupported) \\w+ '(.*)' \\(use one of \\[(.*?)].*\\)"),
            rule("unknown_value", "unknown (?:shape|kind|link style|effect type|action|condition) '(.*)'"),
            rule("choose_one", "(?:use|must be) one of \\[(.*)]"),
            rule("direction", "must be 'dealt' or 'taken'"),
            rule("positive", "size must be positive|must be > 0"),
            rule("amount", ".+ amount must be within \\(0, (.+)]"),
            rule("between", "must be (?:a number )?within " + NUMBER + "\\.\\." + NUMBER),
            rule("finite", "must be finite.*"),
            rule("whole_from_zero", "must be an integer >= 0"),
            rule("whole", "must be an integer"),
            rule("whole_read", "must be a whole number: (.+) is read as (.+)"),
            rule("yes_no_read", "must be true or false: (.+) is read as (.+)"),
            rule("yes_no", "must be a boolean"),
            rule("number", "missing (?:integer|number)|invalid number|must be a number"),
            rule("text_missing", "missing string"),
            rule("text", "must be a string"),
            rule("length_range", "length must be 1\\.\\.(\\d+)"),
            rule("length_max", "length must be at most (\\d+)"),
            rule("color", "must be an RGB color .*"),
            rule("position", "(?:missing|must be) \\[x, y]"),
            rule("list", "(?:must be an|missing) array"),
            rule("block", "missing object|must be (?:an|a JSON) object"),
            rule("single_value", "must be a single value|must be a text or a number"),
            rule("too_many", "at most (\\d+) (?:nodes|links|points|effects|classes|groups|images)"),
            rule("seasoning_id", "seasoning id must match .*"),
            rule("missing_condition", "missing condition object"),
            rule("needs_value", "needs .+ id"),
            rule("not_registered", "the installed (\\S+) does not register the .+ '(.+)', so this entry is left out"),
            rule("effect_needs_mod", "the .+ '(.+)' is not registered: the mod '(.+)' is missing or does not have it, so this effect does nothing"),
            rule("mirror_of_mirror", "a mirror cannot copy another mirror"),
            rule("mirror_of_root", "a mirror cannot copy a root"),
            rule("points_without_sector", "classless node cannot require class points"),
            rule("unreachable", "not reachable from any root"),
            rule("only_exclusive", "only reachable through an exclusive choice"),
            rule("only_black_hole", "only reachable through a black hole, which would seal it"),
            rule("only_hidden", "only reachable through a hidden skill"),
            rule("root_exclusive", "roots cannot be exclusive"),
            rule("root_hidden", "roots cannot be hidden or amplify their neighbours"),
            rule("requires_itself", "node requires itself"),
            rule("never_satisfied", "requirements can never be satisfied .*"),
            rule("requires_rivals", "nobody can buy this skill: it needs skills that exclude each other: (.*)"),
            rule("overlaps", "visually overlaps '(.+)'"),
            rule("version", "unsupported version (.+) \\(supported: (.+)\\)"),
            rule("missing_file", "missing (tree\\.json)"),
            rule("unreadable", "unreadable JSON: (.*)"),
            rule("folder_unreadable", "could not read classes folder: (.*)"),
            rule("write_failed", "could not write the tree files: (.*)"),
            rule("class_file", "class file '(.+)' already belongs to another class"),
            rule("tree_too_big", "the tree is too large to send to players: (\\d+) KB of (\\d+) KB at most, the largest file is (.*)"),
            rule("unknown_field", "unknown field '(.+)' is ignored"),
            rule("unknown_field_guess", "unknown field '(.+)' is ignored, did you mean '(.+)'\\?"),
            rule("foreign_file", "this file cannot be written by the editor"));

    private IssueTexts() {
    }

    public static List<Rule> rules() {
        return RULES;
    }

    public static Optional<Text> of(String message) {
        for (Rule rule : RULES) {
            Matcher matcher = rule.pattern().matcher(message);
            if (matcher.matches()) {
                return Optional.of(new Text(rule.key(), IntStream.rangeClosed(1, matcher.groupCount()).mapToObj(matcher::group).toList()));
            }
        }
        return Optional.empty();
    }

    private static Rule rule(String key, String pattern) {
        return new Rule(key, Pattern.compile(pattern, Pattern.DOTALL));
    }
}
