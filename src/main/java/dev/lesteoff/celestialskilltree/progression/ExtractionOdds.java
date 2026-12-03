package dev.lesteoff.celestialskilltree.progression;

public record ExtractionOdds(double base, double perStrength, double perSecond, double floor, double bossFloor, double ceiling) {
    public static double strength(double mobMaxHealth, double ordinaryHealth, double doublings) {
        return mobMaxHealth / (ordinaryHealth * Math.pow(2, doublings));
    }

    public double chance(double strength, double secondsSinceDeath, double bonus, boolean boss) {
        double raw = base - perStrength * Math.max(0, strength - 1) - perSecond * secondsSinceDeath + bonus;
        return Math.clamp(raw, boss ? bossFloor : floor, ceiling);
    }
}
