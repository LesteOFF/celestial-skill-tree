package dev.lesteoff.celestialskilltree.effects.summon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.registry.ModDataMaps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

public record AriseStaging(float touchHeight, float chestDepth, float chestSurface, float touchAside, float readyMargin,
                           float contactMargin, float headDrop, float bodyTilt, float hover, int soulTint, Vec3 qaObserver,
                           ResourceLocation touchSound, boolean kneel, boolean resists) {
    public static final ResourceLocation DEFAULT_TOUCH_SOUND = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "arise.touch");
    public static final float KNEEL_MAX_HEIGHT = 1.35f;
    public static final AriseStaging DEFAULT = new AriseStaging(0.72f, 0.38f, 0.31f, 0.19f, 1.45f, 0.38f, 50, 25, 0.3f, 0x8FC8FF,
            new Vec3(-5.1, 1.82, -2.8), DEFAULT_TOUCH_SOUND, false, false);
    private static final Codec<Integer> COLOR = Codec.STRING.comapFlatMap(AriseStaging::parseColor,
            color -> String.format("#%06X", color & 0xFFFFFF));
    private static final Codec<ResourceLocation> SOUND = Codec.STRING.comapFlatMap(AriseStaging::parseSound, ResourceLocation::toString);
    public static final Codec<AriseStaging> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.floatRange(0, 1.5f).optionalFieldOf("touch_height", DEFAULT.touchHeight).forGetter(AriseStaging::touchHeight),
            Codec.floatRange(0, 4).optionalFieldOf("chest_depth", DEFAULT.chestDepth).forGetter(AriseStaging::chestDepth),
            Codec.floatRange(0, 4).optionalFieldOf("chest_surface", DEFAULT.chestSurface).forGetter(AriseStaging::chestSurface),
            Codec.floatRange(-2, 2).optionalFieldOf("touch_aside", DEFAULT.touchAside).forGetter(AriseStaging::touchAside),
            Codec.floatRange(0, 8).optionalFieldOf("ready_margin", DEFAULT.readyMargin).forGetter(AriseStaging::readyMargin),
            Codec.floatRange(0, 4).optionalFieldOf("contact_margin", DEFAULT.contactMargin).forGetter(AriseStaging::contactMargin),
            Codec.floatRange(-90, 90).optionalFieldOf("head_drop", DEFAULT.headDrop).forGetter(AriseStaging::headDrop),
            Codec.floatRange(-90, 90).optionalFieldOf("body_tilt", DEFAULT.bodyTilt).forGetter(AriseStaging::bodyTilt),
            Codec.floatRange(0, 4).optionalFieldOf("hover", DEFAULT.hover).forGetter(AriseStaging::hover),
            COLOR.optionalFieldOf("soul_tint", DEFAULT.soulTint).forGetter(AriseStaging::soulTint),
            Vec3.CODEC.optionalFieldOf("qa_observer", DEFAULT.qaObserver).forGetter(AriseStaging::qaObserver),
            SOUND.optionalFieldOf("touch_sound", DEFAULT.touchSound).forGetter(AriseStaging::touchSound),
            Codec.BOOL.optionalFieldOf("kneel", DEFAULT.kneel).forGetter(AriseStaging::kneel),
            Codec.BOOL.optionalFieldOf("resists", DEFAULT.resists).forGetter(AriseStaging::resists)
    ).apply(instance, AriseStaging::new));

    public static AriseStaging of(String species) {
        return SoulSpecies.type(species).map(AriseStaging::of).orElse(DEFAULT);
    }

    public static AriseStaging of(EntityType<?> type) {
        AriseStaging configured = type.builtInRegistryHolder().getData(ModDataMaps.ARISE_STAGING);
        return configured != null ? configured : automatic(type.getWidth(), type.getHeight());
    }

    public static AriseStaging automatic(float width, float height) {
        float safeWidth = Math.max(0.4f, width);
        float safeHeight = Math.max(0.6f, height);
        boolean kneel = safeHeight <= KNEEL_MAX_HEIGHT;
        float chestY = kneel ? Mth.clamp(safeHeight * 0.55f, 0.35f, 0.85f) : Mth.clamp(safeHeight * 0.52f, 0.85f, 1.74f);
        float touchHeight = Mth.clamp(chestY / safeHeight, 0.25f, 0.85f);
        float bodyTilt = safeWidth >= 2.0f ? 6f : Mth.clamp(36f / safeHeight, 6f, 18f);
        float chestSurface = Mth.clamp(safeWidth * (safeWidth >= 2.0f ? 0.56f : 0.45f), 0.20f, 3.80f);
        float touchAside = Mth.clamp(safeWidth * 0.14f, chestY > 1.55f ? 0.30f : 0.08f, 0.35f);
        float shoulderY = kneel ? 0.92f : 1.38f;
        float dy = Math.min(Math.abs(chestY - shoulderY), 0.54f);
        float armHorizontal = (float) Math.sqrt(Math.max(0.04f, 0.586f * 0.586f - dy * dy));
        float surfaceBeyondBox = Math.max(0f, chestSurface - safeWidth * 0.5f);
        float minClearance = surfaceBeyondBox + (safeWidth >= 2.0f ? 0.46f : 0.34f);
        float contactMargin = Mth.clamp(chestSurface + armHorizontal - safeWidth * 0.5f, minClearance, 1.0f);
        float readyMargin = Mth.clamp(contactMargin + 0.55f + safeHeight * 0.12f, contactMargin + 0.55f, 2.60f);
        Vec3 observer = new Vec3(-(3.4 + safeHeight * 0.45), Math.max(1.5, safeHeight * 0.55), -(1.8 + safeHeight * 0.25));
        return new AriseStaging(touchHeight, 0, chestSurface, touchAside, readyMargin, contactMargin, 35, bodyTilt, 0,
                DEFAULT.soulTint, observer, DEFAULT_TOUCH_SOUND, kneel, false);
    }

    static DataResult<ResourceLocation> parseSound(String raw) {
        return parseSound(raw, id -> BuiltInRegistries.SOUND_EVENT.size() == 0 || BuiltInRegistries.SOUND_EVENT.containsKey(id));
    }

    static DataResult<ResourceLocation> parseSound(String raw, Predicate<ResourceLocation> known) {
        if (raw == null || raw.isBlank() || !raw.contains(":")) {
            return DataResult.error(() -> "Invalid touch_sound id " + raw);
        }
        DataResult<ResourceLocation> parsed = ResourceLocation.read(raw);
        if (parsed.isError()) {
            return parsed;
        }
        ResourceLocation id = parsed.getOrThrow();
        return known.test(id) ? DataResult.success(id) : DataResult.error(() -> "Unknown touch_sound " + id);
    }

    private static DataResult<Integer> parseColor(String hex) {
        try {
            return DataResult.success(Integer.parseInt(hex.replace("#", ""), 16) & 0xFFFFFF);
        } catch (NumberFormatException invalid) {
            return DataResult.error(() -> "Invalid soul_tint color " + hex);
        }
    }
}
