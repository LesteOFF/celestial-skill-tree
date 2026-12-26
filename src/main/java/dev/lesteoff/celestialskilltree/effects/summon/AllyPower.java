package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class AllyPower {
    private AllyPower() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Mob attacker && Allies.isAlly(attacker)) {
            event.setAmount((float) (event.getAmount() * Allies.power(attacker) * ShadowFury.damage(attacker)));
        }
    }
}
