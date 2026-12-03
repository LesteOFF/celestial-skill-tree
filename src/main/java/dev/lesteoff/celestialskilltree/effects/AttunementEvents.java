package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.progression.Difficulty;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModTags;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

@EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class AttunementEvents {
    private static double healthFloor = 1;
    private static double damageFloor = 1;

    private AttunementEvents() {
    }

    public static Attunement of(ServerPlayer player) {
        if (!ServerConfig.ATTUNEMENT_ENABLED.get()) {
            return Attunement.of(0, 0, ServerConfig.attunement());
        }
        Difficulty difficulty = player.getData(ModAttachments.DIFFICULTY);
        return Attunement.of(difficulty.health().doublings(healthFloor), difficulty.damage().doublings(damageFloor),
                ServerConfig.attunement());
    }

    public static double healthDoublings(ServerPlayer player) {
        return ServerConfig.ATTUNEMENT_ENABLED.get() ? player.getData(ModAttachments.DIFFICULTY).health().doublings(healthFloor) : 0;
    }

    public static CompiledBuild.Tuning tuning(ServerPlayer player) {
        return ServerConfig.ATTUNEMENT_ENABLED.get() ? of(player)::attune : CompiledBuild.Tuning.NONE;
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        healthFloor = installedRatio(Attributes.MAX_HEALTH);
        damageFloor = installedRatio(Attributes.ATTACK_DAMAGE);
        CelestialSkillTree.LOGGER.info("Attunement floor from the installed monsters: health x{}, damage x{}", healthFloor, damageFloor);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        LivingEntity fallen = event.getEntity();
        boolean killedByPlayer = !fallen.level().isClientSide() && fallen instanceof Enemy
                && BossRewards.isRealPlayer(event.getSource().getEntity()) && !event.getSource().is(ModTags.MACHINE_DAMAGE);
        if (killedByPlayer) {
            observe((ServerPlayer) event.getSource().getEntity(), fallen, fallen.getMaxHealth(), Difficulty::health);
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (BossRewards.isRealPlayer(event.getEntity()) && attacker instanceof Enemy) {
            observe((ServerPlayer) event.getEntity(), attacker, event.getAmount(), Difficulty::damage);
        }
    }

    private static void observe(ServerPlayer player, Entity monster, double value, Function<Difficulty, Difficulty.Track> track) {
        if (player.isCreative()) {
            return;
        }
        Attunement before = of(player);
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(monster.getType()).toString();
        track.apply(player.getData(ModAttachments.DIFFICULTY)).record(type, value);
        if (!of(player).equals(before)) {
            EffectEngine.refresh(player);
        }
    }

    @SuppressWarnings("unchecked")
    private static double installedRatio(Holder<Attribute> attribute) {
        List<Double> vanilla = new ArrayList<>();
        List<Double> installed = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (type.getCategory() != MobCategory.MONSTER || !DefaultAttributes.hasSupplier(type)) {
                continue;
            }
            AttributeSupplier defaults = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
            if (defaults.hasAttribute(attribute)) {
                double value = defaults.getBaseValue(attribute);
                installed.add(value);
                if (BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
                    vanilla.add(value);
                }
            }
        }
        return Difficulty.typicalRatio(vanilla, installed);
    }
}
