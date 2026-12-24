package dev.lesteoff.celestialskilltree.generation;

import java.util.List;

public record StarDraw(List<StarBonus> bonuses) {
    public record StarBonus(String attribute, double percent) {
    }
}
