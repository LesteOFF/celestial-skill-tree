package dev.lesteoff.celestialskilltree.client.screen;

import dev.lesteoff.celestialskilltree.client.render.CubicBezier;
import net.minecraft.Util;
import net.minecraft.util.Mth;

final class Glide {
    private final double millis;
    private double from;
    private double to;
    private long sentAt = Ink.LONG_AGO;

    Glide(double value, double millis) {
        this.millis = millis;
        jump(value);
    }

    double value() {
        return Mth.lerp(CubicBezier.FREIO_LONGO.ease(Ink.since(sentAt, millis, 0)), from, to);
    }

    double target() {
        return to;
    }

    double direction() {
        return Math.signum(to - from);
    }

    long sentAt() {
        return sentAt;
    }

    void send(double target) {
        if (target != to) {
            from = value();
            to = target;
            sentAt = Util.getMillis();
        }
    }

    void jump(double value) {
        from = value;
        to = value;
    }
}
