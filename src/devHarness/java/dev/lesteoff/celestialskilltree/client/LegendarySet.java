package dev.lesteoff.celestialskilltree.client;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Random;

record LegendarySet(ServerLevel level, BlockPos origin, Random random) {
    LegendarySet(ServerLevel level, BlockPos origin) {
        this(level, origin, new Random(78));
    }

    void clear() {
        fill(-14, 0, -14, 14, 16, 24, "air");
        fill(-14, -4, -14, 14, -2, 24, "dirt");
        fill(-14, -1, -14, 14, -1, 24, "grass_block");
    }

    void ruins() {
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                if (x*x + z*z < 52 + random.nextInt(14)) {
                    block(x, -1, z, switch (random.nextInt(7)) {
                        case 0, 1 -> "mossy_stone_bricks";
                        case 2 -> "cracked_stone_bricks";
                        case 3 -> "cobblestone";
                        default -> "stone_bricks";
                    });
                }
            }
        }
        for (int side : new int[]{-1, 1}) {
            for (int z = -6; z <= 6; z += 3) {
                int x = side * (Math.abs(z) == 6 ? 4 : 6);
                int h = 1 + random.nextInt(4);
                fill(x, 0, z, x, h, z, "mossy_stone_bricks");
                block(x, h + 1, z, "chiseled_stone_bricks");
                block(x, h + 2, z, "lantern");
                block(x - side, 0, z, "campfire");
            }
            fill(side * 2, 0, 7, side * 2, 5, 7, "stone_bricks");
            block(side, 4, 7, "mossy_stone_bricks");
            block(side * 2, 2, 6, "lantern");
        }
        fill(-2, 5, 7, 2, 5, 7, "cracked_stone_bricks");
        fill(-1, 6, 7, 1, 6, 7, "stone_bricks");
    }

    void openCameraSide() {
        fill(-8, 0, -8, -3, 8, 8, "air");
    }

    void grove() {
        for (int z = -6; z <= 20; z++) {
            for (int x = -10; x <= 10; x++) {
                if (Math.abs(x - Math.sin(z * 0.5)) < 1.4 + random.nextDouble()) {
                    block(x, -1, z, random.nextBoolean() ? "dirt_path" : "coarse_dirt");
                } else if (random.nextInt(3) == 0) {
                    block(x, 0, z, random.nextBoolean() ? "pink_petals[flower_amount=4]" : "short_grass");
                }
            }
        }
        for (int z = -3; z <= 20; z += 5) {
            tree(-7 - random.nextInt(3), z);
            tree(7 + random.nextInt(3), z + 1);
        }
        tree(0, 20);
    }

    private void tree(int x, int z) {
        int h = 4 + random.nextInt(3);
        fill(x, 0, z, x, h, z, "cherry_log");
        for (int i = -4; i <= 4; i++) {
            for (int k = -4; k <= 4; k++) {
                for (int y = -1; y <= 2; y++) {
                    if (i*i + k*k + y*y*3 < 16 + random.nextInt(6)) {
                        block(x+i, h+y, z+k, "cherry_leaves[persistent=true]");
                    }
                }
            }
        }
    }

    void farm() {
        fill(-7, -1, -7, 7, -1, 7, "farmland[moisture=7]");
        fill(-7, 0, -7, 7, 0, 7, "wheat[age=5]");
        block(0, 0, 0, "air");
        block(0, 0, 1, "wheat[age=7]");
        for (int side : new int[]{-1, 1}) {
            fill(side*8, 0, -8, side*8, 0, 8, "oak_fence");
            fill(-8, 0, side*8, 8, 0, side*8, "oak_fence");
            fill(4*side, 0, 12, 4*side, 4, 17, "spruce_log");
            fill(5*side, 0, 9, 6*side, 1, 10, "hay_block");
            tree(10*side, 11);
            tree(12*side, -4);
        }
        fill(-4, 0, 12, 4, 4, 12, "oak_planks");
        for (int x = -4; x <= 4; x += 4) {
            fill(x, 0, 11, x, 4, 11, "stripped_spruce_log");
            block(x, 5, 11, "lantern");
        }
        for (int x = -5; x <= 5; x++) {
            int y = 9 - Math.abs(x);
            fill(x, y, 10, x, y, 18, "dark_oak_planks");
            fill(x, 5, 12, x, y-1, 12, "spruce_planks");
        }
        fill(-3, 1, 12, -2, 2, 12, "glass");
        fill(2, 1, 12, 3, 2, 12, "glass");
    }

    void meadow() {
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 14; z++) {
                if (random.nextInt(5) == 0) {
                    block(x, 0, z, random.nextInt(4) == 0 ? "dandelion" : "short_grass");
                }
            }
        }
        fill(-2, 0, -2, 2, 0, 4, "air");
        for (int side : new int[]{-1, 1}) {
            fill(side*9, 0, -10, side*9, 0, 14, "oak_fence");
            fill(6*side, 0, 11, 7*side, 1, 12, "hay_block");
        }
        tree(12, 6);
        tree(12, -6);
        fill(-9, 0, 14, 9, 0, 14, "oak_fence");
    }

    void archeryRange() {
        for (int z = -13; z <= 23; z++) {
            for (int x = -10; x <= 8; x++) {
                if (Math.abs(x) < 1.6 + random.nextDouble()) {
                    block(x, -1, z, random.nextBoolean() ? "dirt_path" : "coarse_dirt");
                } else if (random.nextInt(5) == 0) {
                    block(x, 0, z, random.nextInt(3) == 0 ? "pink_petals[flower_amount=4]" : "short_grass");
                }
            }
        }
        fill(8, 0, -13, 8, 0, 23, "oak_fence");
        for (int z = -8; z <= 22; z += 6) {
            tree(12 + random.nextInt(2), z);
        }
        fill(4, 0, 22, 6, 1, 23, "hay_block");
        fill(-6, 0, 22, -4, 1, 23, "hay_block");
    }

    static void field(ServerLevel level, BlockPos origin) {
        LegendarySet set = new LegendarySet(level, origin);
        set.fill(-7, 0, -7, 7, 0, 7, "air");
        set.fill(-7, -1, -7, 7, -1, 7, "farmland[moisture=7]");
        set.fill(-7, 0, -7, 7, 0, 7, "wheat[age=4]");
        set.block(0, 0, 0, "air");
        set.block(0, 0, 1, "wheat[age=7]");
    }

    void mine(boolean lit) {
        fill(-9, -3, -9, 9, 8, 9, "deepslate");
        for (int ore = 0; ore < 260; ore++) {
            block(random.nextInt(19) - 9, random.nextInt(9) - 2, random.nextInt(19) - 9, switch (random.nextInt(4)) {
                case 0 -> "deepslate_gold_ore";
                case 1 -> "deepslate_diamond_ore";
                case 2 -> "deepslate_iron_ore";
                default -> "tuff";
            });
        }
        fill(-7, 0, -7, 7, 5, 1, "air");
        fill(-2, 0, 2, 2, 2, 5, "stone");
        fill(-7, -1, -7, 7, -1, 1, "cobbled_deepslate");
        fill(3, 0, 1, 3, 4, 1, "stripped_spruce_log[axis=y]");
        block(4, 0, 0, "lantern");
        block(5, 0, -3, "lantern");
        if (lit) {
            fill(-5, 3, -4, 5, 3, 1, "light[level=15]");
        }
    }

    private void block(int x, int y, int z, String state) {
        fill(x, y, z, x, y, z, state);
    }

    private void fill(int x, int y, int z, int endX, int endY, int endZ, String state) {
        if (y > endY) {
            return;
        }
        var command = level.getServer().createCommandSourceStack().withSuppressedOutput();
        BlockPos a = origin.offset(x, y, z);
        BlockPos b = origin.offset(endX, endY, endZ);
        level.getServer().getCommands().performPrefixedCommand(command, "fill %d %d %d %d %d %d %s".formatted(
                a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ(), state));
    }
}
