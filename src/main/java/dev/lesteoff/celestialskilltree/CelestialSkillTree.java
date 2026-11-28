package dev.lesteoff.celestialskilltree;

import com.mojang.logging.LogUtils;
import dev.lesteoff.celestialskilltree.client.ConfiguredNotice;
import dev.lesteoff.celestialskilltree.compat.Integrations;
import dev.lesteoff.celestialskilltree.config.ClientConfig;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.network.NetworkSetup;
import dev.lesteoff.celestialskilltree.registry.ModAttachments;
import dev.lesteoff.celestialskilltree.registry.ModAttributes;
import dev.lesteoff.celestialskilltree.registry.ModBlocks;
import dev.lesteoff.celestialskilltree.registry.ModCriteria;
import dev.lesteoff.celestialskilltree.registry.ModEnchantments;
import dev.lesteoff.celestialskilltree.registry.ModEntities;
import dev.lesteoff.celestialskilltree.registry.ModItems;
import dev.lesteoff.celestialskilltree.registry.ModLootModifiers;
import dev.lesteoff.celestialskilltree.registry.ModSounds;
import dev.lesteoff.celestialskilltree.server.FluidXpWallet;
import dev.lesteoff.celestialskilltree.server.XpWallets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(CelestialSkillTree.MODID)
public final class CelestialSkillTree {
    public static final String MODID = "celestialskilltree";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CelestialSkillTree() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModAttributes.register(modBus);
        ModAttachments.register(modBus);
        ModBlocks.register(modBus);
        ModItems.register(modBus);
        ModEntities.register(modBus);
        ModSounds.register(modBus);
        ModEnchantments.register(modBus);
        ModLootModifiers.register(modBus);
        modBus.addListener(CelestialSkillTree::commonSetup);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ConfiguredNotice::register);
        XpWallets.register(new FluidXpWallet());
        Integrations.register();
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        NetworkSetup.register();
        event.enqueueWork(ModCriteria::register);
    }
}
