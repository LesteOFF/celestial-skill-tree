package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.block.TelescopeBlock;
import dev.lesteoff.celestialskilltree.block.XpBasinBlock;
import dev.lesteoff.celestialskilltree.block.XpBasinBlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, CelestialSkillTree.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,
            CelestialSkillTree.MODID);

    public static final RegistryObject<XpBasinBlock> STELLAR_CONDENSER = BLOCKS.register("stellar_condenser",
            () -> new XpBasinBlock(basinProperties(MapColor.COLOR_PURPLE)));
    public static final RegistryObject<XpBasinBlock> COMMUNITY_BASIN = BLOCKS.register("community_basin",
            () -> new XpBasinBlock(basinProperties(MapColor.COLOR_CYAN)));
    public static final RegistryObject<TelescopeBlock> TELESCOPE = BLOCKS.register("telescope", () -> new TelescopeBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2f).sound(SoundType.COPPER).noOcclusion()));
    public static final RegistryObject<BlockItem> TELESCOPE_ITEM = blockItem("telescope", TELESCOPE);
    public static final RegistryObject<BlockItem> STELLAR_CONDENSER_ITEM = blockItem("stellar_condenser", STELLAR_CONDENSER);
    public static final RegistryObject<BlockItem> COMMUNITY_BASIN_ITEM = blockItem("community_basin", COMMUNITY_BASIN);

    public static final RegistryObject<BlockEntityType<XpBasinBlockEntity>> XP_BASIN_ENTITY = BLOCK_ENTITIES.register(
            "xp_basin", () -> BlockEntityType.Builder.of(XpBasinBlockEntity::new, STELLAR_CONDENSER.get(), COMMUNITY_BASIN.get()).build(null));

    private ModBlocks() {
    }

    private static BlockBehaviour.Properties basinProperties(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(3.5f, 6f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST)
                .noOcclusion();
    }

    private static RegistryObject<BlockItem> blockItem(String name, Supplier<? extends Block> block) {
        return ModItems.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
