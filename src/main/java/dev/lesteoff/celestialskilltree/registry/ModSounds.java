package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, CelestialSkillTree.MODID);

    public static final RegistryObject<SoundEvent> STAR_FALLING = sound("entity.falling_star.falling");
    public static final RegistryObject<SoundEvent> STAR_IMPACT = sound("entity.falling_star.impact");
    public static final RegistryObject<SoundEvent> ECLIPSE_START = sound("event.eclipse.start");
    public static final RegistryObject<SoundEvent> STAR_SHOWER_START = sound("event.star_shower.start");
    public static final RegistryObject<SoundEvent> TREE_OPEN = sound("ui.tree_open");
    public static final RegistryObject<SoundEvent> NODE_MARK = sound("ui.node_mark");
    public static final RegistryObject<SoundEvent> POINT_BUY = sound("ui.point_buy");
    public static final RegistryObject<SoundEvent> CONFIRM = sound("ui.confirm");
    public static final RegistryObject<SoundEvent> KEYSTONE = sound("ui.keystone");

    private ModSounds() {
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        ResourceLocation id = new ResourceLocation(CelestialSkillTree.MODID, name);
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }
}
