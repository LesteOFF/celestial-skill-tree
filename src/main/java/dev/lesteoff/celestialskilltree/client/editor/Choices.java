package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EffectSchema;
import dev.lesteoff.celestialskilltree.editor.JsonPointer;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeConversion;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

final class Choices {
    static final String ICON_FOLDER = "textures/skill_icons";
    static final List<String> PALETTE = HandTreeConversion.CLASS_COLORS.stream().map(HexColor::format).toList();
    private static final Map<EffectSchema.Kind, List<String>> CACHE = new EnumMap<>(EffectSchema.Kind.class);

    private Choices() {
    }

    static List<String> of(EffectSchema.Field field, EditorDocument document) {
        return switch (field.kind()) {
            case CHOICE, TEXT -> field.choices();
            case CLASS -> sorted(classIds(document));
            case COLOR -> PALETTE;
            default -> CACHE.computeIfAbsent(field.kind(), Choices::listed);
        };
    }

    private static Stream<String> classIds(EditorDocument document) {
        return HandTreeOperations.tree(document)
                .map(tree -> tree.classes().stream().map(HandTree.HandClass::id))
                .orElseGet(() -> document.file(HandTreeJson.TREE_FILE)
                        .flatMap(tree -> JsonPointer.get(tree, "/classes"))
                        .filter(element -> element.isJsonArray())
                        .map(element -> {
                            List<String> ids = new ArrayList<>();
                            element.getAsJsonArray().forEach(entry -> JsonPointer.string(entry, "id").ifPresent(ids::add));
                            return ids.stream();
                        })
                        .orElseGet(Stream::empty));
    }

    static void forget() {
        CACHE.clear();
    }

    private static List<String> listed(EffectSchema.Kind kind) {
        return sorted(switch (kind) {
            case ATTRIBUTE -> ids(BuiltInRegistries.ATTRIBUTE.keySet());
            case MOB_EFFECT -> ids(BuiltInRegistries.MOB_EFFECT.keySet());
            case ENTITY -> ids(BuiltInRegistries.ENTITY_TYPE.keySet());
            case ITEM_TAG -> tags(BuiltInRegistries.ITEM.getTagNames().map(TagKey::location));
            case ENTITY_TAG -> tags(BuiltInRegistries.ENTITY_TYPE.getTagNames().map(TagKey::location));
            case BIOME_TAG -> biomeTags();
            case DIMENSION -> dimensions();
            case MOD -> ModList.get().getMods().stream().map(IModInfo::getModId);
            case ICON -> icons();
            default -> Stream.empty();
        });
    }

    static boolean isPicked(EffectSchema.Field field) {
        return switch (field.kind()) {
            case CHOICE, ATTRIBUTE, MOB_EFFECT, ENTITY, ITEM_TAG, ENTITY_TAG, BIOME_TAG, DIMENSION, CLASS, MOD, ICON, COLOR -> true;
            case TEXT -> !field.choices().isEmpty();
            default -> false;
        };
    }

    private static Stream<String> ids(Collection<ResourceLocation> ids) {
        return ids.stream().map(ResourceLocation::toString);
    }

    private static Stream<String> tags(Stream<ResourceLocation> tags) {
        return tags.map(ResourceLocation::toString);
    }

    private static Stream<String> biomeTags() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return Stream.empty();
        }
        Registry<?> biomes = minecraft.level.registryAccess().registryOrThrow(Registries.BIOME);
        return biomes.getTagNames().map(tag -> tag.location().toString());
    }

    private static Stream<String> dimensions() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.getConnection() == null ? Stream.empty()
                : minecraft.getConnection().levels().stream().map(level -> level.location().toString());
    }

    private static Stream<String> icons() {
        List<String> icons = new ArrayList<>();
        Minecraft.getInstance().getResourceManager().listResources(ICON_FOLDER, location -> location.getPath().endsWith(".png"))
                .keySet().forEach(location -> icons.add(location.toString()));
        BuiltInRegistries.ITEM.keySet().forEach(item -> icons.add(item.toString()));
        return icons.stream();
    }

    private static List<String> sorted(Stream<String> values) {
        return values.distinct().sorted().toList();
    }
}
