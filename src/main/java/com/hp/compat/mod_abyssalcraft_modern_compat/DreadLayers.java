package com.hp.compat.mod_abyssalcraft_modern_compat;

final class DreadLayers {
    private final long[] seeds = new long[6];
    private final ThreadLocal<Tile> recent = new ThreadLocal<>();

    DreadLayers(long world) {
        for (int i = 0; i < seeds.length; i++) {
            long salt = i == 0 ? 1 : 999 + i;
            long base = salt;
            for (int k = 0; k < 3; k++) base = mix(base, salt);
            long seed = world;
            for (int k = 0; k < 3; k++) seed = mix(seed, base);
            seeds[i] = seed;
        }
    }

    private static long mix(long value, long salt) {
        return value * (value * 6364136223846793005L + 1442695040888963407L) + salt;
    }

    private long start(int layer, int x, int z) {
        return mix(mix(mix(mix(seeds[layer], x), z), x), z);
    }

    private static int majority(int a, int b, int c, int d, int pick) {
        if (b == c && c == d) return b;
        if ((a == b && c != d) || (a == c && b != d) || (a == d && b != c)) return a;
        if (a == b && a == c) return a;
        if ((b == c && a != d) || (b == d && a != c)) return b;
        if (c == d && a != b) return c;
        return switch (pick) { case 0 -> a; case 1 -> b; case 2 -> c; default -> d; };
    }

    // 每次从目标矩形反推父层范围。负坐标沿用算术右移，缩放边界由世界坐标决定。
    int[] sample(int x, int z, int width, int height, int layer) {
        int[] cells = new int[width * height];
        int stride = ((x + width - 1) >> 1) - (x >> 1) + 2;
        int rows = ((z + height - 1) >> 1) - (z >> 1) + 2;
        int[] parent = layer == 0 ? null : sample(x >> 1, z >> 1, stride, rows, layer - 1);
        for (int v = 0; v < height; v++) for (int u = 0; u < width; u++) {
            int qx = x + u, qz = z + v, i = u + v * width;
            if (parent == null) {
                cells[i] = (int) (start(0, qx, qz) >> 24) & 3;
                continue;
            }
            int p = (qx >> 1) - (x >> 1) + ((qz >> 1) - (z >> 1)) * stride;
            int a = parent[p], b = parent[p + 1], c = parent[p + stride], d = parent[p + stride + 1];
            long first = start(layer, qx & ~1, qz & ~1);
            long second = mix(first, seeds[layer]);
            if ((qx & 1) == 0) cells[i] = (qz & 1) == 0 || ((first >> 24) & 1) == 0 ? a : c;
            else if ((qz & 1) == 0) cells[i] = ((second >> 24) & 1) == 0 ? a : b;
            else cells[i] = majority(a, b, c, d, (int) (mix(second, seeds[layer]) >> 24) & 3);
        }
        return cells;
    }

    private record Tile(int x, int z, int[] cells) {}

    int biome(int qx, int qz) {
        int x = qx & ~15, z = qz & ~15;
        Tile tile = recent.get();
        if (tile == null || tile.x != x || tile.z != z) {
            tile = new Tile(x, z, sample(x, z, 16, 16, 5));
            recent.set(tile);
        }
        return tile.cells[(qx & 15) + 16 * (qz & 15)];
    }
}
