package dev.lesteoff.celestialskilltree.gametest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.lesteoff.celestialskilltree.graph.SkillConnection;
import dev.lesteoff.celestialskilltree.graph.SkillGraphSnapshot;
import dev.lesteoff.celestialskilltree.graph.SkillNodeDefinition;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

final class LayoutExport {
    static final Path TARGET = Path.of("..", "tree-variants", "layout.json");

    private LayoutExport() {
    }

    static JsonObject toJson(SkillGraphSnapshot graph) {
        JsonArray nodes = new JsonArray();
        for (SkillNodeDefinition node : graph.nodes().values()) {
            JsonObject json = new JsonObject();
            json.addProperty("id", node.id());
            json.addProperty("type", node.type().serializedName());
            json.addProperty("x", node.position().x());
            json.addProperty("y", node.position().y());
            json.addProperty("sector", node.sector());
            json.addProperty("blackHole", node.traits().amplifiesNeighbours());
            nodes.add(json);
        }
        JsonArray links = new JsonArray();
        for (SkillConnection connection : graph.connections()) {
            JsonObject json = new JsonObject();
            json.addProperty("a", connection.a());
            json.addProperty("b", connection.b());
            json.addProperty("style", connection.style());
            links.add(json);
        }
        JsonObject layout = new JsonObject();
        layout.add("nodes", nodes);
        layout.add("links", links);
        return layout;
    }

    static void write(SkillGraphSnapshot graph, Path target) throws IOException {
        Files.createDirectories(target.toAbsolutePath().getParent());
        Files.writeString(target, new GsonBuilder().create().toJson(toJson(graph)), StandardCharsets.UTF_8);
    }
}
