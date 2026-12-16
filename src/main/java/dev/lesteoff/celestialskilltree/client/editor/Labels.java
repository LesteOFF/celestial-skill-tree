package dev.lesteoff.celestialskilltree.client.editor;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EffectSchema.Kind;
import dev.lesteoff.celestialskilltree.editor.JsonPointer;
import dev.lesteoff.celestialskilltree.editor.ReadableIds;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeAssembler;
import dev.lesteoff.celestialskilltree.handtree.HandTreeJson;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;

import java.util.Optional;

final class Labels {
    private static final String VALUE = "gui." + CelestialSkillTree.MODID + ".editor.value.";
    private static final String FIELD = "gui." + CelestialSkillTree.MODID + ".editor.field.";
    private static final String PNG = ".png";

    private Labels() {
    }

    static String of(Kind kind, String raw, EditorDocument document) {
        if (raw.isEmpty()) {
            return kind == Kind.CLASS ? EditorGui.text("no_class").getString() : raw;
        }
        return switch (kind) {
            case ATTRIBUTE -> registered(raw).map(BuiltInRegistries.ATTRIBUTE::get)
                    .map(attribute -> Component.translatable(attribute.getDescriptionId()).getString()).orElseGet(() -> ReadableIds.of(raw));
            case MOB_EFFECT -> registered(raw).map(BuiltInRegistries.MOB_EFFECT::get)
                    .map(effect -> effect.getDisplayName().getString()).orElseGet(() -> ReadableIds.of(raw));
            case ENTITY -> registered(raw).filter(BuiltInRegistries.ENTITY_TYPE::containsKey).map(BuiltInRegistries.ENTITY_TYPE::get)
                    .map(type -> type.getDescription().getString()).orElseGet(() -> ReadableIds.of(raw));
            case ICON -> icon(raw);
            case CLASS -> className(raw, document);
            case MOD -> ModList.get().getModContainerById(raw).map(mod -> mod.getModInfo().getDisplayName()).orElse(raw);
            case CHOICE, TEXT, ACTION, CONDITION -> value(raw);
            case COLOR -> raw;
            default -> ReadableIds.of(raw);
        };
    }

    private static String className(String classId, EditorDocument document) {
        if (HandTreeAssembler.NO_CLASS.equals(classId)) {
            return EditorGui.text("no_class").getString();
        }
        Optional<String> fromTree = HandTreeOperations.tree(document)
                .flatMap(tree -> tree.classes().stream().filter(c -> c.id().equals(classId)).findFirst())
                .map(HandTree.HandClass::name);
        if (fromTree.isPresent()) {
            return EditorGui.readable(fromTree.get()).getString();
        }
        return HandTreeOperations.locateClass(document.files(), classId)
                .flatMap(loc -> document.file(loc.path()).flatMap(file -> JsonPointer.string(file, "/classes/" + loc.index() + "/name")))
                .map(name -> EditorGui.readable(name).getString())
                .orElseGet(() -> ReadableIds.of(classId));
    }

    static String attributeDetail(String raw) {
        return registered(raw).map(BuiltInRegistries.ATTRIBUTE::get).map(attribute -> attribute.getDescriptionId() + ".desc")
                .filter(I18n::exists).map(I18n::get).orElse("");
    }

    static String value(String raw) {
        return Component.translatableWithFallback(VALUE + raw, ReadableIds.of(raw)).getString();
    }

    static Optional<Component> hint(String field) {
        String key = FIELD + field + ".hint";
        Component hint = Component.translatableWithFallback(key, "");
        return hint.getString().isEmpty() ? Optional.empty() : Optional.of(hint);
    }

    private static String icon(String raw) {
        if (raw.endsWith(PNG)) {
            return ReadableIds.of(raw);
        }
        return registered(raw).map(BuiltInRegistries.ITEM::get).filter(item -> item != Items.AIR || raw.endsWith(":air"))
                .map(item -> item.getDescription().getString()).orElseGet(() -> ReadableIds.of(raw));
    }

    private static Optional<ResourceLocation> registered(String raw) {
        return Optional.ofNullable(ResourceLocation.tryParse(raw));
    }
}
