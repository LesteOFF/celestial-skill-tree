package dev.lesteoff.celestialskilltree.progression;

public record MarkRules(double fillSeconds, double bossFillSeconds, double drainSeconds, double graceSeconds, double range, double bossRange,
                        double speedPerStage, double damagePerStage, double maxFuryResistance) {
    public static final int STAGES = 3;
    private static final double TICKS_PER_SECOND = 20;

    public static int stage(double progress) {
        return progress >= 1 ? STAGES : (int) Math.floor(progress * STAGES);
    }

    public double fillPerTick(boolean boss, double speedBonus) {
        return (1 + speedBonus) / ((boss ? bossFillSeconds : fillSeconds) * TICKS_PER_SECOND);
    }

    public double drainPerTick() {
        return 1 / (drainSeconds * TICKS_PER_SECOND);
    }

    public long graceTicks(double extraSeconds) {
        return Math.round((graceSeconds + extraSeconds) * TICKS_PER_SECOND);
    }

    public double rangeOf(boolean boss) {
        return boss ? bossRange : range;
    }

    public double speedBonus(int stage, double resistance) {
        return speedPerStage * stage * felt(resistance);
    }

    public double damageBonus(int stage, double resistance) {
        return damagePerStage * Math.max(0, stage - 1) * felt(resistance);
    }

    private double felt(double resistance) {
        return 1 - Math.clamp(resistance, 0, maxFuryResistance);
    }
}
