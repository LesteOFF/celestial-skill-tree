package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class HusbandryEvents {
    private HusbandryEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFished(ItemFishedEvent event) {
        if (!event.isCanceled() && BossRewards.isRealPlayer(event.getEntity())) {
            Triggers.fire((ServerPlayer) event.getEntity(), Triggers.ON_FISH, null);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBabySpawn(BabyEntitySpawnEvent event) {
        if (event.isCanceled() || !BossRewards.isRealPlayer(event.getCausedByPlayer()) || event.getChild() == null) {
            return;
        }
        ServerPlayer breeder = (ServerPlayer) event.getCausedByPlayer();
        Triggers.fire(breeder, Triggers.ON_BREED, event.getChild());
        if (breeder.getRandom().nextDouble() < EffectEngine.attributeValue(breeder, ModAttributes.OFFSPRING_BONUS)) {
            addTwin(event);
        }
        if (LegendaryEffects.rollsTwinBirth(breeder)) {
            addTwin(event);
        }
    }

    private static void addTwin(BabyEntitySpawnEvent event) {
        if (event.getParentA() instanceof Animal mother && event.getParentB() instanceof Animal father
                && mother.level() instanceof ServerLevel level) {
            AgeableMob twin = mother.getBreedOffspring(level, father);
            if (twin != null) {
                twin.setAge(AgeableMob.BABY_START_AGE);
                twin.moveTo(mother.getX(), mother.getY(), mother.getZ(), 0.0F, 0.0F);
                level.addFreshEntityWithPassengers(twin);
            }
        }
    }
}
