package dev.lesteoff.celestialskilltree.effects.summon;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnimationCatalogTest {
    public static class Clip {
        private final int duration;

        Clip(int duration) {
            this.duration = duration;
        }

        public int getDuration() {
            return duration;
        }
    }

    public interface Animated {
        Clip NO_ANIMATION = new Clip(0);
    }

    public static class Boss implements Animated {
        public static final Clip DEATH_ANIMATION = new Clip(200);
        public static final Clip PHASE_2 = new Clip(150);
        public static final Clip SWING_ATTACK = new Clip(30);
        public static final Clip EARTH_SLAM_ATTACK = new Clip(90);
        private Clip current = NO_ANIMATION;

        public void setAnimation(Clip clip) {
            current = clip;
        }

        public Clip getAnimation() {
            return current;
        }
    }

    public static class Plain {
        public static final Clip SWING_ATTACK = new Clip(30);
    }

    @Test
    void theLongestAttackThatIsNotDeathOrPhaseIsTheSignature() {
        assertEquals(Optional.of("EARTH_SLAM_ATTACK"), AnimationCatalog.signatureAttack(Boss.class));
    }

    @Test
    void aMobWithoutAnAnimationSetterHasNoSignature() {
        assertEquals(Optional.empty(), AnimationCatalog.signatureAttack(Plain.class));
    }

    @Test
    void constantsBecomeReadableNames() {
        assertEquals("Earth slam", AnimationCatalog.readable("EARTH_SLAM_ATTACK"));
        assertEquals("Stomp", AnimationCatalog.readable("STOMP_ATTACK_ANIMATION"));
        assertEquals("Supernova", AnimationCatalog.readable("SUPERNOVA_ABILITY"));
    }
}
