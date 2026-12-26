package dev.lesteoff.celestialskilltree.client.summon;

final class SmokeNoise {
    private SmokeNoise() {
    }

    static double cloud(double x, double y, double z) {
        return patch(x, y, z) * 0.55 + patch(x * 2.1 + 9, y * 2.1 + 4, z * 2.1 + 17) * 0.3
                + patch(x * 4.3 + 21, y * 4.3 + 13, z * 4.3 + 5) * 0.15;
    }

    private static double grain(int x, int y, int z) {
        int hash = x * 374761393 + y * 668265263 + z * 1274126177;
        hash = (hash ^ hash >>> 13) * 1103515245;
        return ((hash ^ hash >>> 16) & 0xFFFFFF) / (double) 0x1000000;
    }

    private static double patch(double x, double y, double z) {
        int left = (int) Math.floor(x);
        int low = (int) Math.floor(y);
        int near = (int) Math.floor(z);
        double across = soft(x - left);
        double up = soft(y - low);
        return mix(slice(left, low, near, across, up), slice(left, low, near + 1, across, up), soft(z - near));
    }

    private static double slice(int left, int low, int depth, double across, double up) {
        return mix(mix(grain(left, low, depth), grain(left + 1, low, depth), across),
                mix(grain(left, low + 1, depth), grain(left + 1, low + 1, depth), across), up);
    }

    private static double mix(double from, double to, double share) {
        return from + (to - from) * share;
    }

    private static double soft(double share) {
        return share * share * (3 - 2 * share);
    }
}
