package dev.lesteoff.celestialskilltree.registry;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.config.ServerConfig;
import dev.lesteoff.celestialskilltree.progression.Difficulty;
import dev.lesteoff.celestialskilltree.progression.PlayerSkillState;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ModAttachments {
    public static final Capability<PlayerSkillData> SKILL_DATA = CapabilityManager.get(new CapabilityToken<>() {
    });
    private static final ResourceLocation KEY = new ResourceLocation(CelestialSkillTree.MODID, "skill_data");
    private static final Set<UUID> REPORTED_MISSING = ConcurrentHashMap.newKeySet();

    private ModAttachments() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ModAttachments::registerCapability);
        MinecraftForge.EVENT_BUS.addGenericListener(Entity.class, ModAttachments::attach);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ModAttachments::copyOnClone);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ModAttachments::releaseOriginal);
    }

    public static PlayerSkillData data(Player player) {
        return player.getCapability(SKILL_DATA).orElseGet(() -> {
            reportMissing(player);
            return new PlayerSkillData();
        });
    }

    private static void reportMissing(Player player) {
        if (player instanceof ServerPlayer && !player.isRemoved() && REPORTED_MISSING.add(player.getUUID())) {
            CelestialSkillTree.LOGGER.warn("The skill data of {} is unavailable, so an empty skill tree is used for now; "
                    + "another mod may have invalidated the player's capabilities", player.getScoreboardName());
        }
    }

    public static PlayerSkillState state(Player player) {
        return data(player).state();
    }

    public static void setState(Player player, PlayerSkillState state) {
        data(player).setState(state);
    }

    public static SkillCooldowns cooldowns(Player player) {
        return data(player).cooldowns();
    }

    public static Set<String> bossKills(Player player) {
        return data(player).bossKills();
    }

    public static Map<String, Long> stolenNodes(Player player) {
        return data(player).stolenNodes();
    }

    public static Difficulty difficulty(Player player) {
        return data(player).difficulty();
    }

    private static void registerCapability(RegisterCapabilitiesEvent event) {
        event.register(PlayerSkillData.class);
    }

    private static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            event.addCapability(KEY, new Provider());
        }
    }

    private static void copyOnClone(PlayerEvent.Clone event) {
        boolean keepsState = !event.isWasDeath() || ServerConfig.KEEP_ON_DEATH.get();
        event.getOriginal().reviveCaps();
        data(event.getEntity()).copyFrom(data(event.getOriginal()), keepsState);
    }

    private static void releaseOriginal(PlayerEvent.Clone event) {
        event.getOriginal().invalidateCaps();
    }

    private static final class Provider implements ICapabilitySerializable<CompoundTag> {
        private final PlayerSkillData data = new PlayerSkillData();
        private final LazyOptional<PlayerSkillData> optional = LazyOptional.of(() -> data);

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
            return SKILL_DATA.orEmpty(capability, optional);
        }

        @Override
        public CompoundTag serializeNBT() {
            return data.save();
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            data.load(tag);
        }
    }
}
