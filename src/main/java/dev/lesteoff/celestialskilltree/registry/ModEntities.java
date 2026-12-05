package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    private static final String FALLING_STAR_NAME = "falling_star";
    private static final int FALLING_STAR_TRACKING_CHUNKS = 16;
    private static final int FALLING_STAR_UPDATE_TICKS = 20;

    public static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, CelestialSkillTree.MODID);

    public static final RegistryObject<EntityType<FallingStar>> FALLING_STAR = TYPES.register(FALLING_STAR_NAME,
            () -> EntityType.Builder.<FallingStar>of(FallingStar::new, MobCategory.MISC).sized(0.5f, 0.5f)
                    .clientTrackingRange(FALLING_STAR_TRACKING_CHUNKS).updateInterval(FALLING_STAR_UPDATE_TICKS).fireImmune().build(FALLING_STAR_NAME));

    private ModEntities() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
