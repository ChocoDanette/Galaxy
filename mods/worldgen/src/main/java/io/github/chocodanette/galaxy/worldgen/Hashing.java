package io.github.chocodanette.galaxy.worldgen;

/**
 * Small, fast number mixing used by generation. The same inputs always give the same
 * output on every computer and Java version, so the server and every chunk agree on
 * where each planet is and what it's made of.
 */
final class Hashing {
    private Hashing() {
    }

    /** Scrambles a number thoroughly (the SplitMix64 finisher). */
    static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    static long mix(long seed, long a, long b) {
        return mix(mix(mix(seed) ^ a) ^ b);
    }

    static long mix(long seed, long a, long b, long c) {
        return mix(mix(mix(mix(seed) ^ a) ^ b) ^ c);
    }

    /** A number from 0 (included) to 1 (excluded) for a block position. */
    static double unit(long seed, int x, int y, int z) {
        return (mix(seed, x, y, z) >>> 11) * 0x1.0p-53;
    }

    /**
     * Smooth noise from -1 to 1: neighbouring points give close values, so it makes gentle
     * hills instead of random spikes.
     */
    static double smoothNoise(long seed, double x, double y, double z) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        int z0 = (int) Math.floor(z);
        double fx = fade(x - x0);
        double fy = fade(y - y0);
        double fz = fade(z - z0);
        // Neighbouring blocks mostly fall in the same lattice cell, so the eight corner values
        // are kept from the last call with this seed (per thread): same result, far less hashing.
        double[] c = CORNERS.get().corners(seed, x0, y0, z0);
        double x00 = lerp(fx, c[0], c[1]);
        double x10 = lerp(fx, c[2], c[3]);
        double x01 = lerp(fx, c[4], c[5]);
        double x11 = lerp(fx, c[6], c[7]);
        double value = lerp(fz, lerp(fy, x00, x10), lerp(fy, x01, x11));
        return value * 2.0 - 1.0;
    }

    private static final ThreadLocal<CornerCache> CORNERS = ThreadLocal.withInitial(CornerCache::new);

    /**
     * The corner values of the last few lattice cells {@link #smoothNoise} used on one thread,
     * one cell per seed (generation mixes a handful of noises: hills, caves, seabeds...).
     */
    private static final class CornerCache {
        private static final int SIZE = 8;
        private final long[] seeds = new long[SIZE];
        private final int[] cells = new int[SIZE * 3];
        private final boolean[] used = new boolean[SIZE];
        private final double[][] values = new double[SIZE][8];
        private int next;

        double[] corners(long seed, int x0, int y0, int z0) {
            int slot = -1;
            for (int i = 0; i < SIZE; i++) {
                if (used[i] && seeds[i] == seed) {
                    slot = i;
                    break;
                }
            }
            if (slot < 0) {
                slot = next;
                next = (next + 1) % SIZE;
                used[slot] = true;
                seeds[slot] = seed;
            } else if (cells[slot * 3] == x0 && cells[slot * 3 + 1] == y0 && cells[slot * 3 + 2] == z0) {
                return values[slot];
            }
            cells[slot * 3] = x0;
            cells[slot * 3 + 1] = y0;
            cells[slot * 3 + 2] = z0;
            double[] c = values[slot];
            c[0] = unit(seed, x0, y0, z0);
            c[1] = unit(seed, x0 + 1, y0, z0);
            c[2] = unit(seed, x0, y0 + 1, z0);
            c[3] = unit(seed, x0 + 1, y0 + 1, z0);
            c[4] = unit(seed, x0, y0, z0 + 1);
            c[5] = unit(seed, x0 + 1, y0, z0 + 1);
            c[6] = unit(seed, x0, y0 + 1, z0 + 1);
            c[7] = unit(seed, x0 + 1, y0 + 1, z0 + 1);
            return c;
        }
    }

    private static double fade(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }
}
