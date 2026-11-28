package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Supplier;

public final class ModEnchantments {
    public static final DeferredRegister<Enchantment> ENCHANTMENTS = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS,
            CelestialSkillTree.MODID);

    public static final RegistryObject<Enchantment> ASTRAL = ENCHANTMENTS.register("astral", AstralEnchantment::new);

    private static final AstralBonus CRIT_CHANCE_BONUS = new AstralBonus("crit_chance", ModAttributes.CRIT_CHANCE, 0.02);
    private static final AstralBonus POTION_DURATION_BONUS = new AstralBonus("potion_duration", ModAttributes.POTION_DURATION, 0.05);

    private ModEnchantments() {
    }

    public static void register(IEventBus modBus) {
        ENCHANTMENTS.register(modBus);
        MinecraftForge.EVENT_BUS.addListener(ModEnchantments::onEquipmentChange);
    }

    public static int astralLevel(LivingEntity entity) {
        return EnchantmentHelper.getItemEnchantmentLevel(ASTRAL.get(), entity.getMainHandItem());
    }

    private static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getSlot() == EquipmentSlot.MAINHAND) {
            int level = EnchantmentHelper.getItemEnchantmentLevel(ASTRAL.get(), event.getTo());
            CRIT_CHANCE_BONUS.apply(event.getEntity(), level);
            POTION_DURATION_BONUS.apply(event.getEntity(), level);
        }
    }

    private record AstralBonus(String name, Supplier<Attribute> attribute, double perLevel) {
        void apply(LivingEntity entity, int level) {
            AttributeInstance instance = entity.getAttribute(attribute.get());
            if (instance == null) {
                return;
            }
            UUID id = UUID.nameUUIDFromBytes((CelestialSkillTree.MODID + ":enchantment.astral." + name).getBytes(StandardCharsets.UTF_8));
            instance.removeModifier(id);
            if (level > 0) {
                instance.addTransientModifier(new AttributeModifier(id, "enchantment.astral." + name, perLevel * level,
                        AttributeModifier.Operation.ADDITION));
            }
        }
    }

    public static final class AstralEnchantment extends Enchantment {
        private static final int MAX_LEVEL = 3;
        private static final int COST_PER_LEVEL = 9;

        public AstralEnchantment() {
            super(Rarity.RARE, EnchantmentCategory.WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
        }

        @Override
        public int getMaxLevel() {
            return MAX_LEVEL;
        }

        @Override
        public int getMinCost(int level) {
            return 15 + COST_PER_LEVEL * (level - 1);
        }

        @Override
        public int getMaxCost(int level) {
            return 65 + COST_PER_LEVEL * (level - 1);
        }

        @Override
        public boolean canEnchant(ItemStack stack) {
            return isWeapon(stack);
        }

        @Override
        public boolean canApplyAtEnchantingTable(ItemStack stack) {
            return isWeapon(stack);
        }

        private static boolean isWeapon(ItemStack stack) {
            return stack.getItem() instanceof AxeItem || EnchantmentCategory.WEAPON.canEnchant(stack.getItem());
        }
    }
}
