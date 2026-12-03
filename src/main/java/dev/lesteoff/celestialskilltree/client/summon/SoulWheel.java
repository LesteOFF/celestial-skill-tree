package dev.lesteoff.celestialskilltree.client.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import dev.lesteoff.celestialskilltree.client.ClientRequests;
import dev.lesteoff.celestialskilltree.effects.summon.SoulSpecies;
import dev.lesteoff.celestialskilltree.network.SoulPayloads;
import dev.lesteoff.celestialskilltree.progression.SoulBook;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;

import java.util.List;
import java.util.Optional;

@EventBusSubscriber(modid = CelestialSkillTree.MODID, value = Dist.CLIENT)
public final class SoulWheel {
    private static boolean held;
    private static boolean scrolled;
    private static Optional<String> pending = Optional.empty();

    private SoulWheel() {
    }

    public static void tick(KeyMapping summonKey, boolean summoner) {
        boolean tapped = false;
        while (summonKey.consumeClick()) {
            tapped = true;
        }
        if (!summoner) {
            held = false;
            return;
        }
        boolean down = summonKey.isDown();
        if (down && !held) {
            held = true;
            scrolled = false;
        } else if (!down && held) {
            held = false;
            if (!scrolled) {
                ClientRequests.send(new SoulPayloads.Summon());
            }
        } else if (!down && tapped) {
            ClientRequests.send(new SoulPayloads.Summon());
        }
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        if (!held || Minecraft.getInstance().screen != null || event.getScrollDeltaY() == 0) {
            return;
        }
        neighbor(event.getScrollDeltaY() > 0 ? -1 : 1).ifPresent(next -> {
            pending = Optional.of(next);
            scrolled = true;
            ClientRequests.send(new SoulPayloads.SelectSoul(next));
        });
        event.setCanceled(true);
    }

    public static boolean held() {
        return held;
    }

    public static Optional<String> neighbor(int step) {
        List<String> souls = souls();
        Optional<String> current = current().filter(souls::contains);
        if (souls.isEmpty() || current.isPresent() && souls.size() < 2) {
            return Optional.empty();
        }
        if (current.isEmpty()) {
            return Optional.of(step > 0 ? souls.getFirst() : souls.getLast());
        }
        return Optional.of(souls.get(Math.floorMod(souls.indexOf(current.get()) + step, souls.size())));
    }

    private static Optional<String> current() {
        Optional<String> selected = ClientSouls.book().flatMap(SoulBook::selected);
        if (pending.equals(selected)) {
            pending = Optional.empty();
        }
        return pending.or(() -> selected);
    }

    private static List<String> souls() {
        return ClientSouls.book().map(book -> book.souls().keySet().stream().filter(species -> SoulSpecies.type(species).isPresent()).toList())
                .orElse(List.of());
    }
}
