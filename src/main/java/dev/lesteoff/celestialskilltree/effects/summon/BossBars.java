package dev.lesteoff.celestialskilltree.effects.summon;

import dev.lesteoff.celestialskilltree.CelestialSkillTree;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.Mob;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

final class BossBars {
    private static final ClassValue<List<Field>> FIELDS = new ClassValue<>() {
        @Override
        protected List<Field> computeValue(Class<?> type) {
            return barFields(type);
        }
    };

    private BossBars() {
    }

    static void hide(Mob ally) {
        for (Field field : FIELDS.get(ally.getClass())) {
            try {
                if (field.get(ally) instanceof ServerBossEvent bar && bar.isVisible()) {
                    bar.setVisible(false);
                    bar.removeAllPlayers();
                }
            } catch (IllegalAccessException exception) {
                CelestialSkillTree.LOGGER.debug("Could not hide the boss bar of {}", ally.getType(), exception);
            }
        }
    }

    private static List<Field> barFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Mob.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && mayHoldABar(field.getType()) && field.trySetAccessible()) {
                    fields.add(field);
                }
            }
        }
        return List.copyOf(fields);
    }

    private static boolean mayHoldABar(Class<?> type) {
        return ServerBossEvent.class.isAssignableFrom(type) || type.isAssignableFrom(ServerBossEvent.class);
    }
}
