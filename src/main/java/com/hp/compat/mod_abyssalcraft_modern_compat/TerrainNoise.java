package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.Random;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

final class TerrainNoise {
    static final int WASTE = 1, DREAD = 2, OMOTHOL = 3, DARK = 4;
    static final long ISLAND_SEED = 1251393890L;
    private final int realm;
    volatile boolean amplified;
    final DreadLayers layers;
    private final Field land, islands;
    private final ThreadLocal<Grid> last = new ThreadLocal<>();

    TerrainNoise(long seed, int realm) {
        this.realm = realm;
        layers = realm == DREAD ? new DreadLayers(seed) : null;
        land = realm == OMOTHOL ? null : new Field(seed, false);
        islands = realm >= OMOTHOL ? new Field(ISLAND_SEED, true) : null;
    }

    private static final class Field {
        final ImprovedNoise[] low, high, blend, depth;
        final SimplexNoise[] surface = new SimplexNoise[4];
        final double[][] lowOffsets, highOffsets, mixOffsets;

        Field(long seed, boolean island) {
            var rng = new LegacyRandomSource(seed);
            low = bank(rng, 16);
            high = bank(rng, 16);
            blend = bank(rng, 8);
            lowOffsets = offsets(low, 684.412);
            highOffsets = offsets(high, 684.412);
            mixOffsets = offsets(blend, 684.412 / 160);
            if (!island) {
                for (int i = 0; i < surface.length; i++) surface[i] = new SimplexNoise(rng);
                bank(rng, 10);
            }
            depth = island ? null : bank(rng, 16);
        }

        private static ImprovedNoise[] bank(LegacyRandomSource rng, int count) {
            var noises = new ImprovedNoise[count];
            for (int i = 0; i < count; i++) noises[i] = new ImprovedNoise(rng);
            return noises;
        }

        private static double wrap(double x) {
            long integer = (long) Math.floor(x);
            return (integer % 16777216L) + (x - integer);
        }

        // 旧版同一纵向噪声格沿用首个高度的梯度，插值权重仍随当前高度变化。
        // 采样层固定为 33 层，提前计算每个倍频的梯度偏移，避免为每列重算。
        private static double[][] offsets(ImprovedNoise[] bank, double step) {
            var result = new double[33][bank.length];
            for (int i = 0; i < bank.length; i++, step *= 0.5) {
                int cell = -1;
                double first = 0;
                for (int y = 0; y <= 32; y++) {
                    int next = (int)Math.floor(y * step + bank[i].yo) & 255;
                    if (next != cell) {
                        first = y * step;
                        cell = next;
                    }
                    result[y][i] = y * step - first;
                }
            }
            return result;
        }

        private static double value(ImprovedNoise[] octaves, double x, double y, double z, double[] offsets) {
            double sum = 0, scale = 1;
            for (int i = 0; i < octaves.length; i++) {
                var octave = octaves[i];
                double skip = offsets == null ? 0 : offsets[i];
                double py = offsets == null ? -octave.yo : y * scale;
                sum += octave.noise(wrap(x * scale), py, wrap(z * scale), skip, skip) / scale;
                scale *= 0.5;
            }
            return sum;
        }

        double stone(int x, int y, int z, boolean floating) {
            double h = floating ? 1368.824 : 684.412;
            double t = (value(blend, x * (h / 80), y * (684.412 / 160), z * (h / 80), mixOffsets[y]) / 10 + 1) / 2;
            if (t <= 0) return value(low, x * h, y * 684.412, z * h, lowOffsets[y]) / 512;
            if (t >= 1) return value(high, x * h, y * 684.412, z * h, highOffsets[y]) / 512;
            double a = value(low, x * h, y * 684.412, z * h, lowOffsets[y]);
            double b = value(high, x * h, y * 684.412, z * h, highOffsets[y]);
            return lerp(a, b, t) / 512;
        }

        double relief(int x, int z) {
            double d = value(depth, 200.0 * x, 0, 200.0 * z, null) / 8000;
            d = (d < 0 ? -0.3 * d : d) * 3 - 2;
            return d < 0 ? Math.max(-1, d / 2) / 2.8 : Math.min(1, d) / 8;
        }

        int thickness(int x, int z, Random rng) {
            double value = 0, amplitude = 0.55, scale = 1.0 / 16;
            for (var octave : surface) {
                value += octave.getValue(x * scale + octave.xo, z * scale + octave.yo) * amplitude;
                amplitude *= 2;
                scale *= 0.5;
            }
            return (int) (value / 3 + 3 + rng.nextDouble() * 0.25);
        }
    }

    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    static final class Grid {
        final int cx, cz;
        final double[] land, islands;
        final int[] soil = new int[256];
        Grid(int cx, int cz, int realm) {
            this.cx = cx;
            this.cz = cz;
            land = realm == OMOTHOL ? null : new double[25 * 33];
            islands = realm < OMOTHOL ? null : new double[9 * 33];
        }

        private static double density(double[] samples, int x, int y, int z, int shift) {
            int span = 1 << shift, dy = 5 - shift;
            int stride = ((16 >> shift) + 1) * 33;
            int p = (x >> shift) * stride + (z >> shift) * 33 + (y >> dy);
            double u = (double) (x & (span - 1)) / span, v = (double) (z & (span - 1)) / span;
            double w = (double) (y & ((1 << dy) - 1)) / (1 << dy);
            double a = lerp(samples[p], samples[p+1], w);
            double b = lerp(samples[p+33], samples[p+34], w);
            p += stride;
            double c = lerp(samples[p], samples[p+1], w);
            double d = lerp(samples[p+33], samples[p+34], w);
            return lerp(lerp(a, c, u), lerp(b, d, u), v);
        }

        boolean solid(int x, int y, int z) {
            if (land == null) return y < 128 && density(islands, x, y, z, 3) > 0;
            if (islands != null && y >= 30 && y < 158 && density(islands, x, y - 30, z, 3) > 0) return false;
            return (islands != null && y < 63) || density(land, x, y, z, 2) > 0;
        }
    }

    Grid grid(int cx, int cz) {
        var prev = last.get();
        if (prev != null && prev.cx == cx && prev.cz == cz) return prev;
        var out = new Grid(cx, cz, realm);
        if (land != null) {
            var biomes = layers == null ? null : layers.sample(cx * 4 - 2, cz * 4 - 2, 9, 9, 5);
            for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++)
                surfaceColumn(out.land, (x*5 + z)*33, cx*4+x, cz*4+z, biomes, x+2+(z+2)*9);
            if (realm != DARK) {
                var random = new Random(cx * 341873128712L + cz * 132897987541L);
                for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                    out.soil[x+z*16] = land.thickness(cx*16+x, cz*16+z, random);
            }
        }
        if (islands != null) {
            for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) for (int y = 0; y <= 32; y++) {
                double d = islands.stone(cx*2+x, y, cz*2+z, true) - 8;
                if (y > 1) d = lerp(d, -30, (y-1)/31.0F);
                if (y < 8) d = lerp(d, -30, (8-y)/7.0F);
                out.islands[(x*3+z)*33+y] = d;
            }
        }
        last.set(out);
        return out;
    }

    private void surfaceColumn(double[] dest, int offset, int x, int z, int[] biomes, int center) {
        float height = 0, variation = 0, total = 0;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            boolean mountain = biomes != null && biomes[center + dx + dz*9] == 3;
            float h = mountain ? 1.3F : 0.1F;
            float v = mountain ? .9F : .2F;
            if (amplified) {
                h = 1 + h * 2;
                v = 1 + v * 4;
            }
            float weight = 10F / (float) Math.sqrt(dx*dx + dz*dz + 0.2F) / (h + 2);
            if (mountain && biomes[center] != 3) weight *= 0.5F;
            height += h * weight;
            variation += v * weight;
            total += weight;
        }
        double slope = variation / total * 0.9F + 0.1F;
        double mid = 8.5 + ((height / total * 4 - 1) / 8 + land.relief(x, z) * 0.2) * 4.25;
        for (int y = 0; y <= 32; y++) {
            double fall = (y - mid) * 6 / slope;
            double d = land.stone(x, y, z, false) - (fall < 0 ? fall * 4 : fall);
            dest[offset+y] = y > 29 ? lerp(d, -10, (y-29)/3.0F) : d;
        }
    }
}
