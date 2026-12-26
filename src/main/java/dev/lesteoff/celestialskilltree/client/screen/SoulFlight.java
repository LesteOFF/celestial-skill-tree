package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.summon.ScreenAnchor;
import dev.lesteoff.celestialskilltree.client.summon.SoulWheel;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class SoulFlight {
    private static final int FLIGHT_MILLIS = 900;
    private static final List<Flight> FLIGHTS = new ArrayList<>();

    private record Flight(Vec3 from, int rgb, long startedAt) {
        private double progress() {
            return Ink.since(startedAt, FLIGHT_MILLIS, 0);
        }
    }

    private SoulFlight() {
    }

    public static void start(Vec3 from, int rgb) {
        FLIGHTS.add(new Flight(from, rgb, Util.getMillis()));
    }

    public static void clear() {
        FLIGHTS.clear();
    }

    static void draw(GuiGraphics graphics, SummonLayout at) {
        if (FLIGHTS.removeIf(flight -> flight.progress() >= 1)) {
            SummonHud.splash();
            SoulWheel.landed();
        }
        Vec2 pool = new Vec2(at.poolX(), at.poolY());
        FLIGHTS.forEach(flight -> ScreenAnchor.clamped(flight.from).ifPresent(from ->
                SoulPool.drop(graphics, from, pool, at.small() ? 20 : 30, flight.progress(), at.small() ? 6 : 8, flight.rgb)));
    }
}
