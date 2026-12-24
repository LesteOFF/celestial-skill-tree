package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.effects.food.CookedFood;
import dev.lesteoff.celestialskilltree.effects.food.CookedFoodCodecs;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, CelestialSkillTree.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CookedFood>> COOKED = COMPONENTS.register("cooked",
            () -> DataComponentType.<CookedFood>builder().persistent(CookedFoodCodecs.CODEC)
                    .networkSynchronized(CookedFoodCodecs.STREAM_CODEC.cast())
                    .build());

    private ModDataComponents() {
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }
}
