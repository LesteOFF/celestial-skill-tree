package dev.lesteoff.celestialskilltree.client.editor;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.editor.EditorDocument;
import dev.lesteoff.celestialskilltree.editor.EffectSchema.Kind;
import dev.lesteoff.celestialskilltree.editor.JsonPointer;
import dev.lesteoff.celestialskilltree.handtree.HandTree;
import dev.lesteoff.celestialskilltree.handtree.HandTreeOperations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

final class IconPreview {
    private static final int ITEM_SIZE = 16;

    interface Painter {
        Painter NONE = (graphics, raw, x, y) -> false;

        boolean paint(GuiGraphics graphics, String raw, int x, int y);
    }

    private IconPreview() {
    }

    static Painter of(Kind kind, EditorDocument document) {
        return switch (kind) {
            case ICON -> (graphics, raw, x, y) -> draw(graphics, raw, x, y, EditorIcons.SIZE);
            case MOB_EFFECT -> IconPreview::mobEffect;
            case ENTITY -> IconPreview::spawnEgg;
            case CLASS -> (graphics, raw, x, y) -> classIcon(document, raw)
                    .map(icon -> draw(graphics, icon, x, y, EditorIcons.SIZE)).orElse(false);
            case CHOICE, TEXT, ACTION, CONDITION -> IconPreview::value;
            case COLOR -> HexColor::swatch;
            case ATTRIBUTE -> AttributeIcons.painter(document);
            default -> Painter.NONE;
        };
    }

    private static java.util.Optional<String> classIcon(EditorDocument document, String classId) {
        java.util.Optional<String> fromTree = HandTreeOperations.tree(document)
                .flatMap(tree -> tree.classes().stream().filter(c -> c.id().equals(classId)).findFirst())
                .map(HandTree.HandClass::icon);
        if (fromTree.isPresent()) {
            return fromTree;
        }
        return HandTreeOperations.locateClass(document.files(), classId)
                .flatMap(loc -> document.file(loc.path()).flatMap(file -> JsonPointer.string(file, "/classes/" + loc.index() + "/icon")));
    }

    static boolean value(GuiGraphics graphics, String raw, int x, int y) {
        return EditorIcons.value(raw).map(sprite -> {
            EditorIcons.draw(graphics, sprite, x, y);
            return true;
        }).orElse(false);
    }

    static boolean draw(GuiGraphics graphics, String icon, int x, int y, int size) {
        ResourceLocation id = ResourceLocation.tryParse(icon);
        if (id == null) {
            return false;
        }
        if (id.getPath().endsWith(".png")) {
            RenderSystem.enableBlend();
            graphics.blit(id, x, y, 0, 0, size, size, size, size);
            RenderSystem.disableBlend();
            return true;
        }
        return item(graphics, new ItemStack(BuiltInRegistries.ITEM.get(id)), x, y, size);
    }

    private static boolean item(GuiGraphics graphics, ItemStack stack, int x, int y, int size) {
        if (stack.is(Items.AIR)) {
            return false;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(size / (float) ITEM_SIZE, size / (float) ITEM_SIZE, 1);
        graphics.renderItem(stack, 0, 0);
        graphics.pose().popPose();
        return true;
    }

    private static boolean mobEffect(GuiGraphics graphics, String raw, int x, int y) {
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) {
            return false;
        }
        return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceKey.create(Registries.MOB_EFFECT, id)).map(effect -> {
            RenderSystem.enableBlend();
            graphics.blit(x, y, 0, EditorIcons.SIZE, EditorIcons.SIZE, Minecraft.getInstance().getMobEffectTextures().get(effect));
            RenderSystem.disableBlend();
            return true;
        }).orElse(false);
    }

    private static boolean spawnEgg(GuiGraphics graphics, String raw, int x, int y) {
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
            return false;
        }
        SpawnEggItem egg = SpawnEggItem.byId(BuiltInRegistries.ENTITY_TYPE.get(id));
        return egg != null && item(graphics, new ItemStack(egg), x, y, EditorIcons.SIZE);
    }
}
