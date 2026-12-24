package com.hp.compat.mod_abyssalcraft_modern_compat;

final class BlastShape {
    private final double horizontal;
    private final double vertical;

    BlastShape(int radius) {
        horizontal = 1.0 / (radius + 0.5);
        vertical = 1.0 / (radius * 0.6 + 0.5);
    }

    private static double square(double value) { return value * value; }

    // 0 为范围外，1 为内部，2 为外壳。三个正向邻点都落在椭球内时属于内部。
    int classify(int x, int y, int z) {
        double xx = square(x * horizontal), yy = square(y * vertical), zz = square(z * horizontal);
        if (xx + yy + zz > 1) return 0;
        return square((Math.abs(x) + 1) * horizontal) + yy + zz <= 1
                && xx + square((Math.abs(y) + 1) * vertical) + zz <= 1
                && xx + yy + square((Math.abs(z) + 1) * horizontal) <= 1 ? 1 : 2;
    }
}
