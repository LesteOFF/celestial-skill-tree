package dev.lesteoff.celestialskilltree.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.summon.ClientSouls;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SoulPortraits {
    enum Look {
        NATURAL, SUMMONED, SOUL, FLAT, HULL;

        private boolean colored() {
            return this == SUMMONED || this == SOUL;
        }
    }

    record Portrait(ResourceLocation texture, float width, float height) {
    }

    private record Box(String species, int width, int height) {
    }

    private record Request(Box box, boolean summoned) {
    }

    private record Painted(ResourceLocation texture, int color) {
    }

    private static final int MOST_ENTRIES = 64;
    private static final int ROOM = 2;
    private static final int SUPERSAMPLING = 2;
    private static final int LARGEST_CANVAS = 1024;
    private static final float FACING = 212;
    private static final float SEEN_FROM_ABOVE = -14;
    private static final Map<Box, Optional<Entry>> ENTRIES = new LinkedHashMap<>(MOST_ENTRIES, 0.75f, true);
    private static final Set<Request> PENDING = new LinkedHashSet<>();
    private static int textures;
    private static Level level;
    private static double guiScale;

    private static final class Entry {
        private final NativeImage natural;
        private final PortraitPixels.Crop crop;
        private final float width;
        private final float height;
        private final Map<Look, Painted> looks = new EnumMap<>(Look.class);

        private Entry(NativeImage natural, PortraitPixels.Crop crop, float width, float height) {
            this.natural = natural;
            this.crop = crop;
            this.width = width;
            this.height = height;
        }

        private void put(Look look, NativeImage image, int color) {
            Painted old = looks.remove(look);
            if (old != null) {
                Minecraft.getInstance().getTextureManager().release(old.texture());
            }
            DynamicTexture texture = new DynamicTexture(image);
            texture.setFilter(true, false);
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "soul_portrait/" + textures++);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            looks.put(look, new Painted(id, color));
        }

        private void close() {
            looks.values().forEach(painted -> Minecraft.getInstance().getTextureManager().release(painted.texture()));
            natural.close();
        }
    }

    private SoulPortraits() {
    }

    @SubscribeEvent
    public static void onReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> clear());
    }

    static Optional<Portrait> of(String species, Look look, int width, int height) {
        refresh();
        Box box = new Box(species, width, height);
        Optional<Entry> known = ENTRIES.get(box);
        if (known == null) {
            PENDING.add(new Request(box, false));
            return Optional.empty();
        }
        return known.flatMap(entry -> texture(box, entry, look).map(texture -> new Portrait(texture, entry.width, entry.height)));
    }

    static boolean failed(String species, int width, int height) {
        Optional<Entry> known = ENTRIES.get(new Box(species, width, height));
        return known != null && known.isEmpty();
    }

    private static Optional<ResourceLocation> texture(Box box, Entry entry, Look look) {
        int color = look.colored() ? ClientSouls.tint() : 0;
        Painted painted = entry.looks.get(look);
        if (painted == null || painted.color() != color) {
            switch (look) {
                case SUMMONED -> PENDING.add(new Request(box, true));
                case SOUL -> entry.put(look, PortraitPixels.soul(entry.natural, color), color);
                case FLAT -> entry.put(look, PortraitPixels.flat(entry.natural), color);
                case HULL -> entry.put(look, PortraitPixels.hull(entry.natural), color);
                case NATURAL -> entry.put(look, entry.natural.mappedCopy(pixel -> pixel), color);
            }
        }
        return Optional.ofNullable(entry.looks.get(look)).map(Painted::texture);
    }

    static void work(int budget) {
        refresh();
        Iterator<Request> requests = PENDING.iterator();
        for (int i = 0; i < budget && requests.hasNext(); i++) {
            Request request = requests.next();
            requests.remove();
            if (request.summoned()) {
                Optional.ofNullable(ENTRIES.get(request.box())).flatMap(entry -> entry).ifPresent(entry -> addSummoned(request.box(), entry));
            } else {
                ENTRIES.put(request.box(), natural(request.box()));
                forgetOldest();
            }
        }
    }

    private static Optional<Entry> natural(Box box) {
        try (NativeImage drawn = draw(box, false)) {
            return SoulLook.model(Minecraft.getInstance(), box.species()).flatMap(alive -> PortraitPixels.crop(drawn)).map(crop -> {
                float fit = Math.min(box.width() / (float) crop.width(), box.height() / (float) crop.height());
                float width = crop.width() * fit;
                float height = crop.height() * fit;
                return new Entry(shrunk(drawn, crop, width, height), crop, width, height);
            });
        }
    }

    private static void addSummoned(Box box, Entry entry) {
        try (NativeImage drawn = draw(box, true)) {
            entry.put(Look.SUMMONED, shrunk(drawn, entry.crop, entry.width, entry.height), ClientSouls.tint());
        }
    }

    private static NativeImage shrunk(NativeImage drawn, PortraitPixels.Crop crop, float width, float height) {
        return PortraitPixels.shrunk(drawn, crop, Math.max(1, (int) Math.round(width * guiScale)), Math.max(1, (int) Math.round(height * guiScale)));
    }

    private static NativeImage draw(Box box, boolean summoned) {
        int figure = (int) (Math.max(box.width(), box.height()) * guiScale * SUPERSAMPLING);
        int side = Math.min(LARGEST_CANVAS, figure * ROOM);
        Optional<LivingEntity> model = SoulLook.model(Minecraft.getInstance(), box.species());
        return Snapshot.of(side, graphics -> model.ifPresent(entity -> SoulLook.guarded(graphics, box.species(), () -> {
            Runnable standing = () -> SoulLook.standing(graphics, entity, side / 2f, side * 0.75f, side / (float) ROOM, FACING, SEEN_FROM_ABOVE);
            if (summoned) {
                ClientSouls.preview(entity.getId(), ClientSouls.color(), standing);
            } else {
                standing.run();
            }
        })));
    }

    private static void refresh() {
        Minecraft minecraft = Minecraft.getInstance();
        double scale = minecraft.getWindow().getGuiScale();
        if (minecraft.level != level || scale != guiScale) {
            clear();
            level = minecraft.level;
            guiScale = scale;
        }
    }

    private static void forgetOldest() {
        Iterator<Optional<Entry>> entries = ENTRIES.values().iterator();
        while (ENTRIES.size() > MOST_ENTRIES && entries.hasNext()) {
            entries.next().ifPresent(Entry::close);
            entries.remove();
        }
    }

    private static void clear() {
        ENTRIES.values().forEach(entry -> entry.ifPresent(Entry::close));
        ENTRIES.clear();
        PENDING.clear();
    }
}
