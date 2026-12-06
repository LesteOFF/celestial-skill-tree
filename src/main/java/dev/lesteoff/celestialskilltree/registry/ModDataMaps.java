package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.summon.AriseStaging;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

public final class ModDataMaps {
    public static final DataMapType<EntityType<?>, AriseStaging> ARISE_STAGING = DataMapType.builder(
                    ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "arise_staging"), Registries.ENTITY_TYPE, AriseStaging.CODEC)
            .synced(AriseStaging.CODEC, false).build();

    private ModDataMaps() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterDataMapTypesEvent event) -> event.register(ARISE_STAGING));
    }
}
