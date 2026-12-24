package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class ModMobEffects {
    private static final int VINE_GREEN = 0x5E8C3A;
    private static final double FULL_STOP = -1;
    private static final List<Holder<Attribute>> STOPPED = List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED, Attributes.JUMP_STRENGTH);
    private static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, CelestialSkillTree.MODID);

    static {
        MOB_EFFECTS.register("rooted", ModMobEffects::rooted);
    }

    private ModMobEffects() {
    }

    public static void register(IEventBus modBus) {
        MOB_EFFECTS.register(modBus);
    }

    private static MobEffect rooted() {
        ResourceLocation modifier = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "effect.rooted");
        MobEffect effect = new Rooted();
        STOPPED.forEach(attribute -> effect.addAttributeModifier(attribute, modifier, FULL_STOP, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        return effect;
    }

    private static final class Rooted extends MobEffect {
        private Rooted() {
            super(MobEffectCategory.HARMFUL, VINE_GREEN);
        }
    }
}
