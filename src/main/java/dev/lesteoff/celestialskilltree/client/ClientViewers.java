package dev.lesteoff.celestialskilltree.client;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.RenderNameTagEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class ClientViewers {
    private static final Map<UUID, String> SECTOR_BY_VIEWER = new ConcurrentHashMap<>();

    private ClientViewers() {
    }

    public static void set(UUID player, boolean open, String sectorKey) {
        if (open) {
            SECTOR_BY_VIEWER.put(player, sectorKey);
        } else {
            SECTOR_BY_VIEWER.remove(player);
        }
    }

    public static void clear() {
        SECTOR_BY_VIEWER.clear();
    }

    @SubscribeEvent
    public static void onNameTag(RenderNameTagEvent event) {
        String sectorKey = SECTOR_BY_VIEWER.get(event.getEntity().getUUID());
        if (sectorKey != null) {
            Component stars = (sectorKey.isEmpty() ? Component.translatable("gui.celestialskilltree.viewing_stars")
                    : Component.translatable("gui.celestialskilltree.viewing_sector", Component.translatable(sectorKey)))
                    .withStyle(ChatFormatting.LIGHT_PURPLE);
            event.setContent(Component.empty().append(event.getContent()).append(" ").append(stars));
        }
    }
}
