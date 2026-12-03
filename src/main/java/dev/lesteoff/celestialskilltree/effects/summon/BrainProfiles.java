package dev.lesteoff.celestialskilltree.effects.summon;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class BrainProfiles extends SimpleJsonResourceReloadListener {
    private static final String FOLDER = CelestialSkillTree.MODID + "/brain_allies";
    private static final Codec<MemoryModuleType<?>> MEMORY = BuiltInRegistries.MEMORY_MODULE_TYPE.byNameCodec();
    private static Map<EntityType<?>, Profile> profiles = Map.of();

    public record Profile(EntityType<?> entity, Map<MemoryModuleType<?>, Long> keepFilled, List<MemoryModuleType<?>> targetMemories,
                          List<MemoryModuleType<?>> angerMemories, List<MemoryModuleType<?>> clearOnNewTarget, Optional<Ability> ability) {
        static final Codec<Profile> CODEC = RecordCodecBuilder.create(json -> json.group(
                BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("entity").forGetter(Profile::entity),
                Codec.unboundedMap(MEMORY, Codec.LONG).optionalFieldOf("keep_filled", Map.of()).forGetter(Profile::keepFilled),
                MEMORY.listOf().optionalFieldOf("target_memories", List.of()).forGetter(Profile::targetMemories),
                MEMORY.listOf().optionalFieldOf("anger_memories", List.of()).forGetter(Profile::angerMemories),
                MEMORY.listOf().optionalFieldOf("clear_on_new_target", List.of()).forGetter(Profile::clearOnNewTarget),
                Ability.CODEC.optionalFieldOf("ability").forGetter(Profile::ability)
        ).apply(json, Profile::new));

        static Profile plain(EntityType<?> entity) {
            return new Profile(entity, Map.of(), List.of(), List.of(), List.of(), Optional.empty());
        }
    }

    public record Ability(String name, Item icon, Optional<MemoryModuleType<?>> cooldownMemory, Optional<String> animation,
                          int cooldownSeconds, double range) {
        static final Codec<Ability> CODEC = RecordCodecBuilder.create(json -> json.group(
                Codec.STRING.fieldOf("name").forGetter(Ability::name),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("icon").forGetter(Ability::icon),
                MEMORY.optionalFieldOf("cooldown_memory").forGetter(Ability::cooldownMemory),
                Codec.STRING.optionalFieldOf("animation").forGetter(Ability::animation),
                Codec.INT.optionalFieldOf("cooldown_seconds", 15).forGetter(Ability::cooldownSeconds),
                Codec.DOUBLE.optionalFieldOf("range", 16.0).forGetter(Ability::range)
        ).apply(json, Ability::new));
    }

    private BrainProfiles() {
        super(new Gson(), FOLDER);
    }

    public static Profile of(EntityType<?> type) {
        return profiles.getOrDefault(type, Profile.plain(type));
    }

    @SubscribeEvent
    public static void register(AddReloadListenerEvent event) {
        event.addListener(new BrainProfiles());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        Map<EntityType<?>, Profile> loaded = new HashMap<>();
        files.entrySet().stream().filter(file -> ICondition.conditionsMatched(JsonOps.INSTANCE, file.getValue()))
                .forEach(file -> Profile.CODEC.parse(JsonOps.INSTANCE, file.getValue())
                .resultOrPartial(problem -> CelestialSkillTree.LOGGER.warn("Ignoring brain ally profile {}: {}", file.getKey(), problem))
                .ifPresent(profile -> loaded.put(profile.entity(), profile)));
        profiles = Map.copyOf(loaded);
    }
}
