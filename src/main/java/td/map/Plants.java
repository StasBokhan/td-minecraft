package td.map;

/** Деревья, кусты и камни. */
final class Plants {
    private Plants() {}

    private static double r(int x, int y, int z, int s) {
        return Noise.hash(x, y, z, s);
    }

    private static void leaf(Brush b, int x, int y, int z, String leaves) {
        b.fill(x, y, z, leaves + "[persistent=true]");
    }

    /** Шар из листьев с рваным краем. */
    private static void blob(Brush b, double cx, double cy, double cz, double rx, double ry, String leaves, int salt) {
        for (int y = (int) Math.floor(cy - ry); y <= cy + ry; y++) for (int z = (int) Math.floor(cz - rx); z <= cz + rx; z++) for (int x = (int) Math.floor(cx - rx); x <= cx + rx; x++) {
            double dx = (x + 0.5 - cx) / rx, dy = (y + 0.5 - cy) / ry, dz = (z + 0.5 - cz) / rx, q = dx * dx + dy * dy + dz * dz;
            if (q < 0.72 || q < 1.05 && r(x, y, z, salt) < 0.62) leaf(b, x, y, z, leaves);
        }
    }

    static void oak(Brush b, int x, int y, int z, int salt) {
        int h = 4 + (int) (r(x, 1, z, salt) * 3);
        for (int i = 0; i < h; i++) b.set(x, y + i, z, "oak_log");
        blob(b, x + 0.5, y + h, z + 0.5, 2.6 + r(x, 2, z, salt) * 0.7, 2.3, "oak_leaves", salt + 1);
        if (r(x, 3, z, salt) < 0.5) blob(b, x + 0.5 + (r(x, 4, z, salt) - 0.5) * 3, y + h + 1.2, z + 0.5 + (r(x, 5, z, salt) - 0.5) * 3, 2, 1.7, "oak_leaves", salt + 2);
    }

    /** Большой раскидистый дуб. */
    static void bigOak(Brush b, int x, int y, int z, int salt) {
        int h = 7 + (int) (r(x, 1, z, salt) * 3);
        for (int i = -1; i < h; i++) {
            b.set(x, y + i, z, "oak_log");
            b.set(x + 1, y + i, z, "oak_log");
            b.set(x, y + i, z + 1, "oak_log");
            b.set(x + 1, y + i, z + 1, "oak_log");
        }
        int[][] roots = {{-1, 0}, {2, 1}, {0, 2}, {1, -1}};
        for (int[] q : roots) b.set(x + q[0], y, z + q[1], "oak_wood");
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + r(x, i, z, salt + 3), len = 2.5 + r(x, i, z, salt + 4) * 2;
            double ey = y + h - 1.5 + r(x, i, z, salt + 5) * 3, ex = x + 1 + Math.cos(a) * len, ez = z + 1 + Math.sin(a) * len;
            for (double t = 0; t <= 1; t += 0.2) b.set((int) Math.floor(Noise.mix(x + 1, ex, t)), (int) Math.floor(Noise.mix(y + h - 3, ey, t)), (int) Math.floor(Noise.mix(z + 1, ez, t)), "oak_wood");
            blob(b, ex, ey + 0.8, ez, 2.7, 2, "oak_leaves", salt + 10 + i);
        }
        blob(b, x + 1, y + h + 1.5, z + 1, 3.4, 2.6, "oak_leaves", salt + 20);
    }

    static void birch(Brush b, int x, int y, int z, int salt) {
        int h = 6 + (int) (r(x, 1, z, salt) * 4);
        for (int i = 0; i < h; i++) b.set(x, y + i, z, "birch_log");
        blob(b, x + 0.5, y + h - 0.6, z + 0.5, 2.1, 2.9, "birch_leaves", salt + 1);
    }

    static void spruce(Brush b, int x, int y, int z, int salt) {
        int h = 8 + (int) (r(x, 1, z, salt) * 7);
        for (int i = 0; i < h; i++) b.set(x, y + i, z, "spruce_log");
        leaf(b, x, y + h, z, "spruce_leaves");
        leaf(b, x, y + h + 1, z, "spruce_leaves");
        for (int i = 2; i < h; i++) {
            double t = (h - i) / (double) h, rad = (i % 2 == 0 ? 0.55 : 1) * (0.7 + t * 3.1);
            for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx <= 4; dx++) {
                double q = Math.hypot(dx, dz);
                if (q <= rad && !(q > rad - 0.5 && r(x + dx, y + i, z + dz, salt + 1) < 0.25)) leaf(b, x + dx, y + i, z + dz, "spruce_leaves");
            }
        }
    }

    static void cherry(Brush b, int x, int y, int z, int salt) {
        int h = 5 + (int) (r(x, 1, z, salt) * 2);
        for (int i = 0; i < h; i++) b.set(x, y + i, z, "cherry_log");
        int sx = r(x, 2, z, salt) < 0.5 ? -1 : 1;
        b.set(x + sx, y + h - 2, z, "cherry_log[axis=x]");
        b.set(x + sx * 2, y + h - 1, z, "cherry_log");
        blob(b, x + 0.5 + sx * 2, y + h + 1, z + 0.5, 3.1, 1.9, "cherry_leaves", salt + 1);
        blob(b, x + 0.5 - sx, y + h + 1.6, z + 0.5, 2.9, 1.9, "cherry_leaves", salt + 2);
    }

    static final Mix STONE = new Mix(31, "stone", 5, "andesite", 3, "cobblestone", 1, "mossy_cobblestone", 1.3);

    static void rock(Brush b, double cx, double cy, double cz, double rad, int salt) {
        for (int y = (int) (cy - rad); y <= cy + rad; y++) for (int z = (int) Math.floor(cz - rad); z <= cz + rad; z++) for (int x = (int) Math.floor(cx - rad); x <= cx + rad; x++) {
            double q = Math.hypot(Math.hypot(x + 0.5 - cx, (y + 0.5 - cy) * 1.3), z + 0.5 - cz) / rad;
            if (q < 0.75 + r(x, y, z, salt) * 0.35) b.set(x, y, z, STONE.at(x, y, z));
        }
    }
}
