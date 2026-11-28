package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.network.NetworkSetup;
import dev.lesteoff.celestialskilltree.network.Payloads;
import dev.lesteoff.celestialskilltree.server.Gestures;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.function.Function;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, CelestialSkillTree.MODID);

    public static final RegistryObject<Item> ORB_OF_RECONFIGURATION = item("orb_of_reconfiguration",
            OrbOfReconfiguration::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

    public static final RegistryObject<Item> STAR_FRAGMENT = item("star_fragment", StarFragmentItem::new,
            new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());

    public static final RegistryObject<Item> FALLEN_STAR = item("fallen_star", FallenStarItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    public static final RegistryObject<Item> LIVING_FRAGMENT = item("living_fragment", LivingFragmentItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());

    public static final RegistryObject<Item> STELLAR_AMMO = item("stellar_ammo", StellarAmmoItem::new,
            new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());

    private ModItems() {
    }

    private static RegistryObject<Item> item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        return ITEMS.register(name, () -> factory.apply(properties));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(ModItems::creativeTab);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ORB_OF_RECONFIGURATION);
            event.accept(STAR_FRAGMENT);
            event.accept(LIVING_FRAGMENT);
            event.accept(STELLAR_AMMO);
            event.accept(ModBlocks.STELLAR_CONDENSER_ITEM);
            event.accept(ModBlocks.COMMUNITY_BASIN_ITEM);
            event.accept(ModBlocks.TELESCOPE_ITEM);
        }
    }

    public static final class OrbOfReconfiguration extends Item {
        public OrbOfReconfiguration(Properties props) {
            super(props);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer serverPlayer) {
                NetworkSetup.sendToPlayer(serverPlayer, new Payloads.OpenScreen(true));
                Gestures.orbUsed(serverPlayer);
            }
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.celestialskilltree.orb_of_reconfiguration.tooltip"));
        }

        @Override
        public boolean isFoil(ItemStack stack) {
            return true;
        }
    }
}
