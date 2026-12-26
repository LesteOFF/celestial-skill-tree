package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.entity.FallingStar;
import dev.lesteoff.celestialskilltree.entity.SoulSigil;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private static final String FALLING_STAR_NAME = "falling_star";
    private static final int FALLING_STAR_TRACKING_CHUNKS = 16;
    private static final int FALLING_STAR_UPDATE_TICKS = 20;
    private static final String SOUL_SIGIL_NAME = "soul_sigil";
    private static final int SOUL_SIGIL_TRACKING_CHUNKS = 8;
    private static final int SOUL_SIGIL_UPDATE_TICKS = 20;

    public static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, CelestialSkillTree.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<FallingStar>> FALLING_STAR = TYPES.register(FALLING_STAR_NAME,
            () -> EntityType.Builder.<FallingStar>of(FallingStar::new, MobCategory.MISC).sized(0.5f, 0.5f)
                    .clientTrackingRange(FALLING_STAR_TRACKING_CHUNKS).updateInterval(FALLING_STAR_UPDATE_TICKS).fireImmune().build(FALLING_STAR_NAME));

    public static final DeferredHolder<EntityType<?>, EntityType<SoulSigil>> SOUL_SIGIL = TYPES.register(SOUL_SIGIL_NAME,
            () -> EntityType.Builder.<SoulSigil>of(SoulSigil::new, MobCategory.MISC).sized(2.5f, 0.1f).noSave().noSummon()
                    .clientTrackingRange(SOUL_SIGIL_TRACKING_CHUNKS).updateInterval(SOUL_SIGIL_UPDATE_TICKS).fireImmune().build(SOUL_SIGIL_NAME));

    private ModEntities() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
