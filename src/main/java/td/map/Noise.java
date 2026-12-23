package td.map;

/** Плавный шум для рельефа. Одинаковые координаты всегда дают одинаковый результат. */
public final class Noise {
    private final int seed;

    public Noise(int seed) {
        this.seed = seed;
    }

    /** Случайное число 0..1 для точки. */
    public static double hash(int x, int y, int z, int seed) {
        int h = seed * 0x27d4eb2d + x * 0x1b873593 + y * 0x19d699a5 + z * 0x3243f6a9;
        h = (h ^ h >>> 15) * 0x2c1b3c6d;
        h = (h ^ h >>> 12) * 0x297a2d39;
        h ^= h >>> 15;
        return (h & 0xFFFFFFFFL) / 4294967296.0;
    }

    private double corner(int ix, int iz, double x, double z) {
        double a = hash(ix, 0, iz, seed) * Math.PI * 2;
        return Math.cos(a) * (x - ix) + Math.sin(a) * (z - iz);
    }

    /** Примерно от -1 до 1. */
    public double at(double x, double z) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = x - ix, fz = z - iz, u = fx * fx * fx * (fx * (fx * 6 - 15) + 10), v = fz * fz * fz * (fz * (fz * 6 - 15) + 10);
        double a = corner(ix, iz, x, z), b = corner(ix + 1, iz, x, z), c = corner(ix, iz + 1, x, z), d = corner(ix + 1, iz + 1, x, z);
        return ((a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v) * 1.5;
    }

    public double fbm(double x, double z, int octaves) {
        double s = 0, k = 1, n = 0;
        for (int i = 0; i < octaves; i++) {
            s += at(x + i * 17.3, z - i * 9.7) * k;
            n += k;
            k *= 0.5;
            x *= 2;
            z *= 2;
        }
        return s / n;
    }

    public static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    public static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
