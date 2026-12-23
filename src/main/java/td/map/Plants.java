package td.map;

/** Деревья, кусты и камни. */
final class Plants {
    private Plants() {}

    /** Осенние кроны: каждая своего тёплого цвета с редкими листьями соседнего. */
    static final Mix ORANGE = new Mix(301, "orange_poplar_leaves[persistent=true]", 8, "yellow_poplar_leaves[persistent=true]", 1), RED = new Mix(302, "red_poplar_leaves[persistent=true]", 8, "orange_poplar_leaves[persistent=true]", 1.2),
        YELLOW = new Mix(303, "yellow_poplar_leaves[persistent=true]", 8, "orange_poplar_leaves[persistent=true]", 0.8), WART = new Mix(304, "nether_wart_block", 9, "shroomlight", 1),
        CROWN = new Mix(305, "oak_leaves[persistent=true]", 7, "azalea_leaves[persistent=true]", 3, "flowering_azalea_leaves[persistent=true]", 1.6);

    private static double r(int x, int y, int z, int s) {
        return Noise.hash(x, y, z, s);
    }

    private static void leaf(Brush b, int x, int y, int z, String leaves) {
        b.fill(x, y, z, leaves + "[persistent=true]");
    }

    /** Шар с рваным краем из смеси блоков. */
    static void ball(Brush b, double cx, double cy, double cz, double rx, double ry, Mix mix, int salt) {
        for (int y = (int) Math.floor(cy - ry); y <= cy + ry; y++) for (int z = (int) Math.floor(cz - rx); z <= cz + rx; z++) for (int x = (int) Math.floor(cx - rx); x <= cx + rx; x++) {
            double dx = (x + 0.5 - cx) / rx, dy = (y + 0.5 - cy) / ry, dz = (z + 0.5 - cz) / rx, q = dx * dx + dy * dy + dz * dz;
            if (q < 0.72 || q < 1.05 && r(x, y, z, salt) < 0.62) b.fill(x, y, z, mix.at(x, y, z));
        }
    }

    private static void blob(Brush b, double cx, double cy, double cz, double rx, double ry, String leaves, int salt) {
        ball(b, cx, cy, cz, rx, ry, new Mix(0, leaves + "[persistent=true]", 1), salt);
    }

    /** Ветка или корень: толстая линия между двумя точками. */
    static void limb(Brush b, double x0, double y0, double z0, double x1, double y1, double z1, double r0, double r1, String wood) {
        double len = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
        for (double t = 0; t <= 1; t += 0.4 / Math.max(1, len)) {
            double cx = Noise.mix(x0, x1, t), cy = Noise.mix(y0, y1, t), cz = Noise.mix(z0, z1, t), rad = Noise.mix(r0, r1, t);
            for (int y = (int) Math.floor(cy - rad); y <= cy + rad; y++) for (int z = (int) Math.floor(cz - rad); z <= cz + rad; z++) for (int x = (int) Math.floor(cx - rad); x <= cx + rad; x++)
                if (Math.pow(x + 0.5 - cx, 2) + Math.pow(y + 0.5 - cy, 2) + Math.pow(z + 0.5 - cz, 2) <= Math.max(0.3, rad * rad)) b.set(x, y, z, wood);
        }
    }

    static void oak(Brush b, int x, int y, int z, int salt) {
        int h = 4 + (int) (r(x, 1, z, salt) * 3);
        for (int i = 0; i < h; i++) b.set(x, y + i, z, "oak_log");
        blob(b, x + 0.5, y + h, z + 0.5, 2.6 + r(x, 2, z, salt) * 0.7, 2.3, "oak_leaves", salt + 1);
        if (r(x, 3, z, salt) < 0.5) blob(b, x + 0.5 + (r(x, 4, z, salt) - 0.5) * 3, y + h + 1.2, z + 0.5 + (r(x, 5, z, salt) - 0.5) * 3, 2, 1.7, "oak_leaves", salt + 2);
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

    /** Старая сакура с кроной шире дома. */
    static void bigCherry(Brush b, int x, int y, int z) {
        double cx = x + 0.5, cz = z + 0.5;
        limb(b, cx, y - 1, cz, cx + 1.4, y + 5, cz - 0.6, 1.9, 1.3, "cherry_wood");
        limb(b, cx + 1.4, y + 5, cz - 0.6, cx + 0.4, y + 9.5, cz + 0.4, 1.3, 0.9, "cherry_wood");
        for (int i = 0; i < 6; i++) { // корни и ветки по кругу
            double a = i * Math.PI / 3 + 0.4, len = 4.6 + r(i, 1, 0, 311) * 1.4;
            limb(b, cx, y + 0.4, cz, cx + Math.cos(a) * 3.2, y - 0.6, cz + Math.sin(a) * 3.2, 0.9, 0.5, "cherry_wood");
            double ex = cx + 0.8 + Math.cos(a) * len, ey = y + 9 + r(i, 2, 0, 311) * 3, ez = cz + Math.sin(a) * len;
            limb(b, cx + 0.9, y + 6 + i % 2 * 1.6, cz, ex, ey, ez, 0.8, 0.5, "cherry_wood");
            blob(b, ex, ey + 1, ez, 3.7, 2.4, "cherry_leaves", 312 + i);
            for (int k = 0; k < 5; k++) { // свисающие ветви
                int hx = (int) Math.floor(ex + (r(i, 3, k, 311) - 0.5) * 6), hz = (int) Math.floor(ez + (r(i, 4, k, 311) - 0.5) * 6);
                for (int j = 0, n = 1 + (int) (r(i, 5, k, 311) * 4); j < n; j++) leaf(b, hx, (int) ey - 1 - j, hz, "cherry_leaves");
            }
        }
        blob(b, cx + 0.6, y + 13, cz, 5, 2.9, "cherry_leaves", 320);
    }

    /** Осеннее дерево: крона одного тёплого цвета. */
    static void maple(Brush b, int x, int y, int z, int salt) {
        Mix crown = r(x, 6, z, 330) < 0.4 ? ORANGE : r(x, 6, z, 330) < 0.72 ? RED : YELLOW;
        int h = 5 + (int) (r(x, 1, z, salt) * 4);
        for (int i = 0; i < h; i++) b.set(x, y + i, z, "poplar_log");
        ball(b, x + 0.5, y + h + 0.4, z + 0.5, 3 + r(x, 2, z, salt) * 0.7, 2.7, crown, salt + 1);
        ball(b, x + 0.5 + (r(x, 4, z, salt) - 0.5) * 3, y + h + 2, z + 0.5 + (r(x, 5, z, salt) - 0.5) * 3, 2.2, 1.9, crown, salt + 2);
    }

    /** Багровый гриб тёмного острова. */
    static void fungus(Brush b, int x, int y, int z, int salt) {
        int h = 5 + (int) (r(x, 1, z, salt) * 4);
        for (int i = 0; i < h; i++) b.set(x, y + i, z, "crimson_stem");
        ball(b, x + 0.5, y + h, z + 0.5, 2.9, 1.8, WART, salt);
        ball(b, x + 0.5, y + h + 1.4, z + 0.5, 1.9, 1.4, WART, salt + 1);
        for (int i = 0; i < 6; i++) {
            int hx = x + (int) Math.round((r(x, i, z, salt + 2) - 0.5) * 5), hz = z + (int) Math.round((r(x, i, z, salt + 3) - 0.5) * 5), hy = y + h - 1;
            while (hy > y + h - 3 && !b.get(hx, hy, hz).equals("air")) hy--;
            if (b.get(hx, hy + 1, hz).equals("nether_wart_block")) for (int j = 0, n = 1 + (int) (r(x, i, z, salt + 4) * 3); j < n; j++) b.fill(hx, hy - j, hz, j == n - 1 ? "weeping_vines" : "weeping_vines_plant");
        }
    }

    static final Mix STONE = new Mix(31, "stone", 5, "andesite", 3, "cobblestone", 1, "mossy_cobblestone", 1.3);

    static void rock(Brush b, double cx, double cy, double cz, double rad, int salt) {
        for (int y = (int) (cy - rad); y <= cy + rad; y++) for (int z = (int) Math.floor(cz - rad); z <= cz + rad; z++) for (int x = (int) Math.floor(cx - rad); x <= cx + rad; x++) {
            double q = Math.hypot(Math.hypot(x + 0.5 - cx, (y + 0.5 - cy) * 1.3), z + 0.5 - cz) / rad;
            if (q < 0.75 + r(x, y, z, salt) * 0.35) b.set(x, y, z, STONE.at(x, y, z));
        }
    }

    /** Острый шип: базальт или лёд. */
    static void spike(Brush b, double cx, int y, double cz, double rad, double h, double lean, Mix mix) {
        for (int k = -2; k <= h; k++) {
            double t = Math.max(0, k / h), rr = rad * Math.pow(1 - t, 0.8), ox = cx + lean * t * t * h * 0.25;
            for (int z = (int) Math.floor(cz - rr); z <= cz + rr; z++) for (int x = (int) Math.floor(ox - rr); x <= ox + rr; x++)
                if (Math.hypot(x + 0.5 - ox, z + 0.5 - cz) <= Math.max(0.55, rr)) b.set(x, y + k, z, mix.at(x, y + k, z));
        }
    }
}
