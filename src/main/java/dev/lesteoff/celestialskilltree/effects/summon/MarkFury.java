package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.registry.ModSounds;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

import java.util.List;

final class MarkFury {
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(CelestialSkillTree.MODID, "mark_fury");
    private static final List<Holder<Attribute>> SPEEDS = List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED);
    private static final int OUTBURST = 20;

    private MarkFury() {
    }

    static void hasten(Mob mob, double bonus) {
        for (Holder<Attribute> speed : SPEEDS) {
            AttributeInstance instance = mob.getAttribute(speed);
            if (instance == null) {
                continue;
            }
            instance.removeModifier(MODIFIER);
            if (bonus > 0) {
                instance.addTransientModifier(new AttributeModifier(MODIFIER, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    static List<WrappedGoal> embolden(Mob mob) {
        GoalSelector goals = SoulSpecies.goalSelector(mob);
        List<WrappedGoal> fears = goals.getAvailableGoals().stream()
                .filter(wrapped -> wrapped.getGoal() instanceof AvoidEntityGoal<?> || wrapped.getGoal() instanceof PanicGoal).toList();
        fears.forEach(fear -> goals.removeGoal(fear.getGoal()));
        return fears;
    }

    static void frighten(Mob mob, List<WrappedGoal> fears) {
        GoalSelector goals = SoulSpecies.goalSelector(mob);
        fears.forEach(fear -> goals.addGoal(fear.getPriority(), fear.getGoal()));
    }

    static void outburst(Mob mob) {
        smoulder(mob, OUTBURST);
        mob.level().playSound(null, mob.blockPosition(), ModSounds.MARK_FURY.get(), SoundSource.HOSTILE, 1, 1);
    }

    static void smoulder(Mob mob, int flames) {
        if (mob.level() instanceof ServerLevel level) {
            double spread = mob.getBbWidth() / 2;
            level.sendParticles(flames > 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SOUL, mob.getX(), mob.getY(0.5), mob.getZ(),
                    Math.max(1, flames), spread, mob.getBbHeight() / 3, spread, 0.02);
        }
    }
}
