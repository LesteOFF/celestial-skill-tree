package dev.lesteoff.celestialskilltree.effects;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID)
public final class BackportedAttributes {
    private static final double VANILLA_SAFE_FALL_DISTANCE = 3.0;
    private static final double VANILLA_SUBMERGED_MINING_SPEED = 0.2;
    private static final float DEPTH_STRIDER_MAX_LEVEL = 3.0F;

    private BackportedAttributes() {
    }

    public static double value(LivingEntity entity, RegistryObject<Attribute> attribute) {
        AttributeInstance instance = entity.getAttribute(attribute.get());
        return instance == null ? attribute.get().getDefaultValue() : instance.getValue();
    }

    public static float depthStriderWithWaterEfficiency(LivingEntity entity, float depthStrider) {
        return depthStrider + DEPTH_STRIDER_MAX_LEVEL * (float) value(entity, ModAttributes.WATER_MOVEMENT_EFFICIENCY);
    }

    public static boolean keepsAir(LivingEntity entity, double oxygenBonus) {
        double totalBonus = oxygenBonus + EnchantmentHelper.getRespiration(entity);
        return entity.getRandom().nextDouble() >= 1.0 / (totalBonus + 1.0);
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        LivingEntity entity = event.getEntity();
        double extraSafeDistance = value(entity, ModAttributes.SAFE_FALL_DISTANCE) - VANILLA_SAFE_FALL_DISTANCE;
        event.setDistance((float) Math.max(0.0, event.getDistance() - extraSafeDistance));
        event.setDamageMultiplier(event.getDamageMultiplier() * (float) value(entity, ModAttributes.FALL_DAMAGE_MULTIPLIER));
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        double speed = event.getNewSpeed() * value(player, ModAttributes.BLOCK_BREAK_SPEED);
        if (player.isEyeInFluidType(ForgeMod.WATER_TYPE.get()) && !EnchantmentHelper.hasAquaAffinity(player)) {
            speed *= value(player, ModAttributes.SUBMERGED_MINING_SPEED) / VANILLA_SUBMERGED_MINING_SPEED;
        }
        event.setNewSpeed((float) speed);
    }
}
