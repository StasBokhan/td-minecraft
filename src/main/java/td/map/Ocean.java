package td.map;

import static td.map.Noise.hash;
import static td.map.Noise.mix;
import static td.map.Noise.smooth;

import java.util.List;
import td.core.Track;

/**
 * Карта «Под водой»: сросшиеся стеклянные купола на дне океана. Мобы выходят из пасти удильщика, проломившего стекло у горячих источников,
 * дальше коралловый сад, заросли светящихся водорослей, храм и дворец. За стеклом рифы, затонувший корабль и светящийся левиафан.
 */
public final class Ocean extends Realm {
    /** Ось симметрии, ворота дворца, его двор, поверхность моря. */
    private static final int AXIS = 130, GX = 91, GZ = 92, YARD = 66, SURFACE = 147;
    private static final int X0 = -48, Z0 = -56, D = 232, Y0 = 44;

    /** Купола: середина x, z, радиус, высота пола. По порядку дороги: источники, кораллы, водоросли, храм, дворец. */
    private static final double[][] DOMES = {{10, 80, 37, 63}, {26, 22, 38, 64}, {78, 24, 38, 66}, {54, 73, 36, 65}, {106, 92, 43, 66}};
    private static final int VENTS = 0, CORAL = 1, KELP = 2, TEMPLE = 3, PALACE = 4;

    /** Осевая линия дороги от портала до ворот. */
    private static final double[][] LINE = {
        {10.5, 99.5}, {10.7, 88.7}, {9.5, 77.8}, {11.3, 67}, {10.8, 56.2}, {9.9, 45.3}, {10.5, 34.5}, {11.58, 27.7}, {14.7, 21.57}, {19.57, 16.7}, {25.7, 13.58},
        {32.5, 12.5}, {43.5, 12.8}, {54.5, 11.3}, {65.5, 13.1}, {76.5, 12.5}, {86.5, 15.18}, {93.82, 22.5}, {96.5, 32.5}, {93.82, 42.5}, {86.5, 49.82}, {76.5, 52.5},
        {67.5, 52.5}, {58.5, 52.5}, {48.5, 55.18}, {41.18, 62.5}, {38.5, 72.5}, {41.18, 82.5}, {48.5, 89.82}, {58.5, 92.5}, {69.3, 92.7}, {80.2, 91.9}, {91, 92.5},
    };
    /** Клетки: угол и сторона, по порядку от портала к замку. */
    private static final int[][] SPOTS = {
        {3, 90, 3}, {15, 90, 3}, {15, 82, 5}, {2, 81, 3}, {14, 76, 3}, {16, 68, 3}, {1, 63, 5}, {16, 57, 3}, {3, 57, 3}, {2, 48, 3}, {15, 43, 5}, {2, 37, 3},
        {15, 37, 3}, {3, 27, 3}, {16, 29, 3}, {19, 23, 3}, {8, 12, 5}, {16, 9, 3}, {27, 5, 3}, {30, 17, 5}, {38, 5, 3}, {38, 17, 3}, {49, 17, 3}, {49, 2, 5}, {57, 4, 3},
        {56, 17, 3}, {65, 5, 3}, {71, 18, 5}, {75, 5, 3}, {79, 18, 3}, {87, 8, 3}, {96, 15, 3}, {84, 25, 5}, {101, 27, 3}, {89, 33, 3}, {100, 39, 3}, {97, 46, 5},
        {86, 39, 3}, {91, 52, 3}, {80, 57, 3}, {74, 42, 5}, {69, 57, 3}, {68, 45, 3}, {58, 45, 3}, {54, 58, 5}, {47, 47, 3}, {48, 61, 3}, {30, 59, 5}, {44, 67, 3},
        {31, 67, 3}, {43, 73, 3}, {32, 79, 3}, {46, 79, 3}, {36, 90, 5}, {44, 94, 3}, {52, 84, 3}, {55, 97, 3}, {61, 83, 5}, {66, 97, 3}, {69, 85, 3},
    };

    public static final Track TRACK = Track.of("ocean", "Под водой", LINE, SPOTS);

    private final Noise big = new Noise(1205), rough = new Noise(1231), patch = new Noise(1217);
    private final float[] h = new float[w * D];
    private final short[] top = new short[w * D];
    /** К какому куполу ближе столбец и сколько блоков от него до стекла по полу (снаружи отрицательно). */
    private final byte[] zone = new byte[w * D];
    private final float[] room = new float[w * D];

    private Ocean() {
        super("ocean", "Под водой", "Стеклянные купола на дне океана: горячие источники, кораллы, светящиеся водоросли, храм и дворец, а за стеклом левиафан", "heart_of_the_sea", TRACK, AXIS, X0, Y0, Z0, 104, D);
        floor = 40;
        south = 180;
        north = -62;
        ceiling = 140;
        time = 6000;
        dusk = 13000;
        look = new Point(GX - 6, YARD + 22, GZ + 6, 76, 22);
        rest = new Point(AXIS, YARD + 9, 119, 180, 2);
        sky = new Point(GX + 14, YARD + 25, GZ, 0, 0);
        guards = new Point[] {new Point(GX + 1.6, YARD + 16, GZ - 2.5, 90, 10), new Point(GX + 1.6, YARD + 16, GZ + 3.5, 90, 10)};
        terrain();
    }

    public static Ocean build() {
        Ocean m = new Ocean();
        for (int team = 0; team < 2; team++) m.lane(m.brush(team), team == 0 ? "blue" : "red");
        m.plaza();
        m.v.connect();
        return m;
    }

    @Override
    public String biome(int x, int z) {
        return "td:ocean";
    }

    @Override
    public List<String> biomes() {
        return List.of("td:ocean");
    }

    @Override
    public double roadY(double s) {
        return 63 + smooth((s - 38) / 18) + 2 * smooth((s - 108) / 30) - smooth((s - 205) / 16) + smooth((s - 268) / 16);
    }

    @Override
    public int spotY(int spot) {
        Track.Spot s = track.spots.get(spot);
        return (int) Math.round(roadY(track.nearest(s.cx(), s.cy())[0]));
    }

    // ---------- дно ----------

    /** Высота дна вдали от куполов. */
    private double seabed(int x, int z) {
        if (x >= AXIS) x = AXIS * 2 - 1 - x;
        double ridge = 1 - Math.abs(big.fbm(x / 47.0 + 9, z / 47.0 - 5, 2)) * 2.6;
        return 57 + 7 * big.fbm(x / 31.0, z / 31.0, 3) + 13 * Math.pow(Math.max(0, ridge), 3);
    }

    @Override
    public void beyond(int x, int z, Column c) {
        int t = (int) Math.round(seabed(x, z));
        c.fill(Y0, t - 1, "stone");
        c.fill(t, t, SAND.at(x / 2, 0, z / 2));
        double q = hash(x, 0, z, 1241);
        int y = t + 1;
        if (q < 0.012) { // ламинария
            y += 5 + (int) (hash(x, 1, z, 1241) * 14);
            c.fill(t + 1, y - 1, "kelp_plant");
            c.fill(y, y, "kelp[age=25]");
            y++;
        } else if (q < 0.015) c.fill(y, y++, "sea_pickle[pickles=4,waterlogged=true]");
        else if (q < 0.12) c.fill(y, y++, "seagrass");
        c.fill(y, SURFACE, "water");
    }

    private static boolean castle(int x, int z) {
        return x >= GX && x <= GX + 28 && z >= GZ - 15 && z <= GZ + 15;
    }

    private void terrain() {
        boolean[] fix = new boolean[w * D];
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            double best = -1e9, in = -1e9;
            for (int i = 0; i < DOMES.length; i++) {
                double[] q = DOMES[i];
                double e = q[2] - Math.hypot(x + 0.5 - q[0], z + 0.5 - q[1]);
                if (e / q[2] > best) {
                    best = e / q[2];
                    zone[c] = (byte) i;
                }
                in = Math.max(in, e);
            }
            room[c] = (float) in;
            fix[c] = true;
            if (far[c] < CURB + 1) h[c] = (float) roadY(along[c]);
            else if (gap[c] < 1.6) h[c] = spotY(close[c]);
            else if (castle(x, z) || x > GX + 27 && z > 74 && z < 126) h[c] = YARD;
            else if (in < -7) h[c] = (float) seabed(x, z);
            else {
                h[c] = 63;
                fix[c] = false;
            }
        }
        relax(h, fix, 220);
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (!fix[c]) {
                double free = smooth((far[c] - 6) / 6) * smooth((gap[c] - 2) / 4), n = Math.max(0, big.fbm(x / 12.0 + 30, z / 12.0, 2) + 0.15);
                if (room[c] > 0) h[c] += free * (3.4 * n + 3.6 * smooth((6 - room[c]) / 5) * (0.5 + 0.7 * Math.abs(rough.at(x / 5.0, z / 5.0)) * 2));
                else h[c] += 2.5 * n;
            }
            top[c] = (short) Math.round(h[c]);
        }
    }

    private int ground(int x, int z) {
        int c = cell(x, z);
        return c < 0 ? 58 : top[c];
    }

    private static final Mix SAND = new Mix(1251, "sand", 8, "gravel", 1.4, "clay", 0.6), ROCK = new Mix(1252, "tuff", 4, "stone", 3, "andesite", 2, "deepslate", 2), SULFUR = new Mix(1253, "sulfur", 6, "sulfur_bricks", 0.4, "tuff", 1.6, "cinnabar", 0.8),
        BASALT = new Mix(1254, "smooth_basalt", 4, "basalt", 3, "tuff", 2, "blackstone", 2), MARBLE = new Mix(1255, "calcite", 6, "polished_diorite", 5, "smooth_quartz", 3), RIM = new Mix(1256, "dark_prismarine", 5, "prismarine_bricks", 3), TILES = new Mix(1257, "prismarine_bricks", 4, "calcite", 3, "polished_diorite", 2);

    private void land(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z), t = top[c], steep = 0;
            for (int[] n : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int e = cell(x + n[0], z + n[1]);
                if (e >= 0) steep = Math.max(steep, t - top[e]);
            }
            double a = patch.fbm(x / 9.0, z / 9.0, 2), e = patch.at(x / 6.0 + 50, z / 6.0);
            boolean wet = room[c] < 0;
            for (int y = Y0; y <= t; y++) {
                int depth = t - y;
                String m;
                if (depth > 3) m = "stone";
                else if (steep >= 3 || !wet && room[c] < 3 + e * 3) m = zone[c] == VENTS && !wet ? BASALT.at(x / 2, y / 2, z / 2) : rough.at(x / 5.0 + y * 0.31, z / 5.0) > 0.35 ? "prismarine" : ROCK.at(x / 2, y / 2, z / 2);
                else if (wet) m = SAND.at(x / 2, 0, z / 2);
                else m = switch (zone[c]) {
                    case VENTS -> Math.abs(e) < 0.035 && depth == 0 ? "magma_block" : a > 0.12 ? SULFUR.at(x, y, z) : a < -0.25 ? "gravel" : BASALT.at(x / 2, y / 2, z / 2);
                    case CORAL -> a > 0.34 ? "calcite" : a < -0.38 ? "gravel" : "sand";
                    case KELP -> a > 0.2 ? "warped_nylium" : a < -0.35 ? "mud" : "moss_block";
                    case TEMPLE -> a > 0.3 ? "smooth_sandstone" : a < -0.36 ? "prismarine" : "sand";
                    default -> a > 0.1 ? "warped_nylium" : a < -0.3 ? "sand" : "moss_block";
                };
                if (depth > 0 && (m.equals("warped_nylium") || m.equals("moss_block"))) m = "clay";
                b.set(x, y, z, m);
            }
        }
    }

    // ---------- купола ----------

    /** Расстояние до ближайшего купола с учётом чужой половины: внутри отрицательное. */
    private static double outside(double x, double y, double z) {
        double d = 1e9;
        for (double[] q : DOMES) for (int s = 0; s < 2; s++) d = Math.min(d, Math.hypot(Math.hypot(x - (s == 0 ? q[0] : AXIS * 2 - q[0]), y - q[3]), z - q[1]) - q[2]);
        return d;
    }

    /** Каркас из тёмного призмарина, между рёбрами невидимые панели: сквозь них видно море без сетки швов, а не пройти. Снаружи вода. */
    private void shell(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            for (int y = top[c] + 1; y <= SURFACE; y++) {
                double first = 1e9, second = 1e9;
                double[] dome = DOMES[0];
                double mid = 0;
                for (double[] q : DOMES) for (int s = 0; s < 2; s++) {
                    double qx = s == 0 ? q[0] : AXIS * 2 - q[0], d = Math.hypot(Math.hypot(x + 0.5 - qx, y + 0.5 - q[3]), z + 0.5 - q[1]) - q[2];
                    if (d < first) {
                        second = first;
                        first = d;
                        dome = q;
                        mid = qx;
                    } else if (d < second) second = d;
                }
                if (first < 0) continue;
                if (first >= 1.25) {
                    b.set(x, y, z, "water");
                    continue;
                }
                double dx = x + 0.5 - mid, dz = z + 0.5 - dome[1], az = Math.atan2(dz, dx) / Math.PI * 6, el = Math.asin(Math.max(-1, Math.min(1, (y + 0.5 - dome[3]) / (dome[2] + first)))), flat = Math.hypot(dx, dz);
                boolean rib = Math.abs(az - Math.rint(az)) * flat * Math.PI / 6 < 0.62 && el < 1.36, belt = false;
                for (double e : new double[] {0.42, 0.82, 1.18}) belt |= Math.abs(el - e) * dome[2] < 0.6;
                boolean seam = second < 2.1, cap = el > 1.4;
                b.set(x, y, z, rib && belt ? "sea_lantern" : rib || belt || seam || cap ? "dark_prismarine" : "barrier");
            }
        }
    }

    // ---------- половина карты ----------

    private void lane(Brush b, String color) {
        land(b);
        shell(b);
        marble(b);
        for (int i = 0; i < track.spots.size(); i++) pad(b, track.spots.get(i), spotY(i), "dark_prismarine", "sea_lantern", "prismarine_bricks", "smooth_quartz");
        unuse();
        useBox(GX - 2, GZ - 17, GX + 30, GZ + 17);
        new Castle(b.shift(GX, YARD, GZ), color, Castle.CORAL).build();
        vents(b);
        reef(b);
        jungle(b);
        temple(b, 58, 65, 72);
        palaceGarden(b, color);
        lamps(b);
        carpet(b);
        clear(b, 20, 14);
        angler(b);
        deep(b, color);
        lights(b);
    }

    /** Дорога из белого мрамора с призмариновой кромкой и огнями в ней. */
    private void marble(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (far[c] >= CURB || along[c] <= 0.1) continue;
            double y = roadY(along[c]);
            int full = (int) Math.floor(y + 0.25);
            boolean way = far[c] < ROAD, half = y - full >= 0.25;
            for (int k = 1; k <= 4; k++) b.set(x, full + k, z, "air");
            b.set(x, full, z, way ? MARBLE.at(x, 0, z) : Math.floorMod((int) along[c], 9) == 0 && !half ? "sea_lantern" : RIM.at(x, 0, z));
            if (half) b.set(x, full + 1, z, way ? "smooth_quartz_slab" : "dark_prismarine_slab");
        }
    }

    /** Невидимый свет под куполами: на такой глубине солнца нет. */
    private void lights(Brush b) {
        for (int z = Z0 + 2; z < Z0 + D; z += 7) for (int x = X0 + 2; x < AXIS; x += 7) {
            int c = cell(x, z), t = top[c];
            if (room[c] > 1) {
                for (int k = 4; k < room[c] * 1.6 + 8 && k < 30; k += 11) if (spotAt[c] == 0) b.fill(x, t + k + (x / 7 & 1), z, "light[level=" + (k == 4 ? 15 : 12) + "]");
            } else if (room[c] > -44) for (int k = 4; k <= 37; k += 11) if (b.get(x, t + k, z).equals("water")) b.set(x, t + k, z, "light[level=" + (k < 27 ? 15 : 12) + ",waterlogged=true]"); // чтобы рифы и рыбы были видны изнутри
        }
    }

    private void lamps(Brush b) {
        for (double at = 8, side = 1; at < track.length - 6; at += 1) {
            double[] p = track.smooth(at, side * 4.9);
            int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]), c = cell(x, z);
            if (gap[c] < 1.2 || far[c] < CURB + 0.6 || used[c]) continue;
            int y = top[c];
            b.set(x, y + 1, z, "dark_prismarine");
            b.set(x, y + 2, z, "prismarine_wall");
            b.set(x, y + 3, z, "prismarine_wall");
            b.set(x, y + 4, z, zone[c] == VENTS ? "ochre_froglight" : zone[c] == KELP ? "verdant_froglight" : zone[c] == CORAL ? "pearlescent_froglight" : "sea_lantern");
            b.set(x, y + 5, z, "dark_prismarine_slab");
            side = -side;
            at += 12;
        }
    }

    // ---------- портал: пасть удильщика ----------

    private static final Mix HIDE = new Mix(1261, "cyan_terracotta", 5, "warped_hyphae", 2, "dark_prismarine", 2, "blue_terracotta", 2), PALE = new Mix(1262, "prismarine", 3, "light_gray_terracotta", 2);

    /** Огромный глубоководный удильщик проломил купол: внутри его пасти портал, над дорогой качается приманка. */
    private void angler(Brush b) {
        double cx = 10.5, cy = 71, cz = 113;
        for (int y = 60; y <= 86; y++) for (int z = 98; z <= 142; z++) for (int x = -6; x <= 27; x++) {
            double dx = x + 0.5 - cx, dy = y + 0.5 - cy, dz = z + 0.5 - cz, back = Math.max(0, dz) / 26, front = Math.min(0, dz) / 13;
            double rx = 11.5 * Math.sqrt(Math.max(0, 1 - back * back)) * (1 - 0.25 * front * front), ry = 11 * Math.sqrt(Math.max(0, 1 - Math.pow(back, 1.6)));
            if (dz < -13 || dz > 26 || rx < 0.5 || ry < 0.5) continue;
            double q = Math.pow(dx / rx, 2) + Math.pow(dy / ry, 2);
            if (q > 1) continue;
            // пасть: раструб, сужающийся к глотке
            double open = 1 + Math.min(0, dz + 13) / 1.0, jaw = 1 - (dz + 13) / 22, mx = 3.4 + 4.4 * Math.max(0, jaw), my = 3.6 + 3.6 * Math.max(0, jaw);
            boolean mouth = dz < 4 && Math.pow(dx / mx, 2) + Math.pow((y + 0.5 - 68.2) / my, 2) < 1;
            if (y <= 63) {
                if (dz < 4 && y == 63) b.set(x, y, z, far[Math.max(0, cell(x, z))] < CURB && along[Math.max(0, cell(x, z))] > 0.1 ? b.get(x, y, z) : "red_terracotta");
                else if (y > top[Math.max(0, cell(x, z))]) b.set(x, y, z, PALE.at(x, y, z));
                continue;
            }
            if (mouth) b.set(x, y, z, "air");
            else b.set(x, y, z, dz < 3 && Math.pow(dx / (mx + 1.4), 2) + Math.pow((y + 0.5 - 68.2) / (my + 1.4), 2) < 1 ? "red_terracotta" : dy < -4 ? PALE.at(x, y, z) : HIDE.at(x / 2, y / 2, z / 2));
        }
        for (int x = 5; x <= 15; x++) for (int y = 64; y <= 75; y++) if (b.get(x, y, 104).equals("air") && Math.pow((x + 0.5 - cx) / 5.4, 2) + Math.pow((y + 0.5 - 68.2) / 6, 2) < 1.05) b.set(x, y, 104, "nether_portal[axis=x]");
        for (int i = -4; i <= 4; i++) { // зубы сверху и снизу, у краёв пасти
            int x = 10 + i * 2 - (i > 0 ? 0 : 0), a = Math.abs(i);
            if (a == 0) continue;
            int up = 75 - a * a / 4, len = a % 2 == 0 ? 3 : 2;
            for (int k = 0; k < len; k++) if (Math.abs(x + 0.5 - cx) > 2.6 || up - k > 71) b.set(x, up - k, 100, k == len - 1 ? "quartz_slab[type=top]" : "quartz_block");
            if (Math.abs(x + 0.5 - cx) > 3.7) for (int k = 0; k < len; k++) b.set(x, 64 + k, 100, k == len - 1 ? "quartz_slab" : "quartz_block");
        }
        for (int s = -1; s <= 1; s += 2) { // глаза, плавники, гребень
            for (int dy = -2; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) for (int dx = 0; dx <= 2; dx++) {
                double q = Math.hypot(Math.hypot(dx - 0.2, dy), dz);
                int x = (int) Math.floor(cx + s * (8.2 + dx));
                if (q < 2.4) b.set(x, 78 + dy, 105 + dz, q < 1.2 || dx == 2 ? "black_concrete" : "verdant_froglight");
            }
            for (int i = 0; i < 9; i++) for (int k = 0; k <= 6 - i / 2; k++) b.set((int) Math.floor(cx + s * (10.5 + i * 0.9)), 72 + k - i / 3, 116 + i / 2 + k / 2, (i + k) % 3 == 0 ? "warped_hyphae" : "cyan_stained_glass");
        }
        for (int i = 0; i < 16; i++) for (int k = 0; k < 5 - Math.abs(i - 7) / 2; k++) b.set(10, 81 + k - Math.max(0, i - 8) / 2, 106 + i, i % 3 == 0 ? "warped_hyphae" : "cyan_stained_glass");
        double lx = cx, ly = 82, lz = 103; // удочка с приманкой
        for (double t = 0; t <= 1; t += 0.03) {
            double yy = 82 + Math.sin(t * 2.4) * 9, zz = 103 - t * 13;
            b.set((int) lx, (int) yy, (int) zz, "warped_hyphae");
            ly = yy;
            lz = zz;
        }
        for (int k = 1; k <= 2; k++) b.set((int) lx, (int) ly - k, (int) lz, "iron_chain[axis=y]");
        Plants.ball(b, lx, ly - 4.5, lz + 0.5, 2.1, 2.1, new Mix(1263, "ochre_froglight", 1), 1264);
        // осколки стекла и лужи вокруг пролома
        for (int i = 0; i < 26; i++) {
            int x = (int) (cx + (hash(i, 1, 0, 1265) - 0.5) * 34), z = 96 + (int) (hash(i, 2, 0, 1265) * 12);
            int c = cell(x, z);
            if (c >= 0 && far[c] > CURB + 0.5 && gap[c] > 1 && room[c] > 1 && b.get(x, top[c] + 1, z).equals("air")) b.set(x, top[c] + 1, z, i % 3 == 0 ? "dark_prismarine_slab" : "glass_pane");
        }
    }

    // ---------- горячие источники ----------

    private void vents(Brush b) {
        int[][] at = {{-10, 84, 15, 4}, {-17, 74, 11, 3}, {-8, 70, 9, 3}, {-16, 92, 9, 3}, {27, 92, 12, 3}, {24, 74, 8, 2}, {31, 98, 8, 2}, {-14, 62, 13, 3}, {25, 46, 9, 2}};
        for (int i = 0; i < at.length; i++) {
            int x = at[i][0], z = at[i][1], high = at[i][2], r = at[i][3], y = ground(x, z);
            if (!apart(x, z, r + 0.6)) continue;
            use(x, z, r + 2);
            for (int k = -1; k <= high; k++) { // труба с раструбом внизу
                double q = 1.1 + r * Math.pow(1 - Math.max(0, k) / (double) high, 1.9), ox = Math.sin(k * 0.45 + i) * 0.5;
                for (int dz = -r - 2; dz <= r + 2; dz++) for (int dx = -r - 2; dx <= r + 2; dx++) {
                    double e = Math.hypot(dx - ox, dz) + rough.at((x + dx) / 2.0 + k * 0.3, (z + dz) / 2.0) * 0.7;
                    if (e <= q) b.set(x + dx, y + k, z + dz, e < 0.7 && k > 0 ? "magma_block" : Math.abs(rough.at((x + dx) / 3.0, (z + dz) / 3.0 + k * 0.35)) < 0.07 ? "magma_block" : k < high * 0.35 ? SULFUR.at(x + dx, y + k, z + dz) : BASALT.at(x + dx, y + k, z + dz));
                }
            }
            int mx = x + (int) Math.round(Math.sin(high * 0.45 + i) * 0.5);
            b.set(mx, y + high + 1, z, "campfire[lit=true,signal_fire=true]");
            for (int k = 0; k < 6; k++) { // серные иглы и трубчатые черви вокруг
                double a = k * 1.05 + i;
                int px = x + (int) Math.round(Math.cos(a) * (r + 2.4)), pz = z + (int) Math.round(Math.sin(a) * (r + 2.4)), py = ground(px, pz) + 1, c = cell(px, pz);
                if (c < 0 || room[c] < 1 || gap[c] < 0.5 || far[c] < CURB + 0.5) continue;
                if (k % 2 == 0) {
                    int n = 2 + (int) (hash(px, 0, pz, 1271) * 3);
                    for (int j = 0; j < n; j++) b.fill(px, py + j, pz, "sulfur_spike[thickness=" + (j == n - 1 ? "tip" : j == n - 2 ? "frustum" : j == 0 ? "base" : "middle") + ",vertical_direction=up]");
                } else {
                    int n = 2 + (int) (hash(px, 1, pz, 1271) * 3);
                    for (int j = 0; j < n; j++) b.fill(px, py + j, pz, j == n - 1 ? "red_wool" : "birch_fence");
                }
            }
        }
        Scenery s = new Scenery(b, "blue");
        s.pond(26, 63, 84, 3, "lava", new Mix(1272, "magma_block", 1), new Mix(1273, "sulfur", 3, "basalt", 2, "magma_block", 1), 1274);
        s.pond(-10, 63, 100, 3, "water", new Mix(1275, "sulfur_bricks", 1), new Mix(1276, "sulfur", 3, "sulfur_slab", 0.01), 1277);
        use(26, 84, 5);
        use(-10, 100, 5);
    }

    // ---------- кораллы ----------

    private static final String[] KIND = {"tube", "brain", "bubble", "fire", "horn"};

    /** Коралл: куст ветвей, шар или гроздь труб. wet: стоит ли он в воде. */
    private void coral(Brush b, int x, int y, int z, int kind, double size, boolean wet, int salt) {
        String k = KIND[kind], block = k + "_coral_block", w = ",waterlogged=" + wet;
        if (kind == 1) Plants.ball(wrap(b, wet), x + 0.5, y + size * 0.55, z + 0.5, size, size * 0.8, new Mix(0, block, 1), salt);
        else if (kind == 0) for (int i = 0; i < 4 + size * 2; i++) {
            double a = i * 2.4, r = Math.sqrt(i) * 0.75;
            int px = x + (int) Math.round(Math.cos(a) * r), pz = z + (int) Math.round(Math.sin(a) * r), n = (int) Math.round(size * 1.7 - r * 0.8 + hash(px, i, pz, salt) * 2);
            for (int j = -1; j < n; j++) b.set(px, y + j, pz, block);
            put(b, px, y + n, pz, k + "_coral[waterlogged=" + wet + "]", wet);
        } else {
            int n = kind == 2 ? 5 : 6;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n + hash(i, 0, 0, salt), len = size * (0.8 + hash(i, 1, 0, salt) * 0.5), up = size * (kind == 4 ? 1.5 : 1.1) * (0.7 + hash(i, 2, 0, salt) * 0.6);
                double ex = x + 0.5 + Math.cos(a) * len, ez = z + 0.5 + Math.sin(a) * len;
                Plants.limb(b, x + 0.5, y - 0.5, z + 0.5, ex, y + up, ez, kind == 2 ? 0.9 : 0.6, 0.45, block);
                if (kind == 2) Plants.ball(wrap(b, wet), ex, y + up, ez, 1.5, 1.4, new Mix(0, block, 1), salt + i);
                else Plants.limb(b, ex, y + up, ez, ex + Math.cos(a + 0.7) * len * 0.4, y + up * 1.45, ez + Math.sin(a + 0.7) * len * 0.4, 0.45, 0.4, block);
                put(b, (int) Math.floor(ex), y + (int) Math.ceil(up) + (kind == 2 ? 2 : 1), (int) Math.floor(ez), k + "_coral_fan[waterlogged=" + wet + "]", wet);
            }
        }
        for (int i = 0; i < size * 3; i++) { // мелочь у подножия
            double a = i * 2.1 + salt;
            int px = x + (int) Math.round(Math.cos(a) * (size + 1 + i % 2)), pz = z + (int) Math.round(Math.sin(a) * (size + 1 + i % 2)), c = cell(px, pz);
            if (c < 0 || far[c] < CURB + 0.4 || gap[c] < 0.5 || room[c] > 0 == wet) continue;
            String o = KIND[(kind + i) % 5];
            put(b, px, top[c] + 1, pz, i % 3 == 0 ? "sea_pickle[pickles=" + (1 + i % 4) + w + "]" : o + (i % 3 == 1 ? "_coral[" : "_coral_fan[") + w.substring(1) + "]", wet);
        }
    }

    /** Ставит, если место свободно: в куполе это воздух, снаружи вода. */
    private static void put(Brush b, int x, int y, int z, String block, boolean wet) {
        if (b.get(x, y, z).equals(wet ? "water" : "air")) b.set(x, y, z, block);
    }

    /** Кисть, для которой вода считается пустым местом. */
    private static Brush wrap(Brush b, boolean wet) {
        if (!wet) return b;
        return new Brush() {
            @Override
            public void set(int x, int y, int z, String block) {
                b.set(x, y, z, block);
            }

            @Override
            public String get(int x, int y, int z) {
                String g = b.get(x, y, z);
                return g.equals("water") ? "air" : g;
            }
        };
    }

    private void reef(Brush b) {
        Scenery s = new Scenery(b, "blue");
        s.pond(33, 64, 34, 6, "water", new Mix(1281, "sand", 2, "sea_lantern", 0.4, "tube_coral_block", 0.6, "horn_coral_block", 0.6), new Mix(1282, "calcite", 2, "sand", 2, "prismarine", 1), 1283);
        use(33, 34, 8);
        for (int i = 0; i < 14; i++) { // кораллы в пруду
            int x = 33 + (int) ((hash(i, 1, 0, 1284) - 0.5) * 9), z = 34 + (int) ((hash(i, 2, 0, 1284) - 0.5) * 9), y = 64;
            if (!b.get(x, y, z).equals("water")) continue;
            while (b.get(x, y - 1, z).equals("water")) y--;
            if (y < 64) b.set(x, y, z, KIND[i % 5] + (i % 2 == 0 ? "_coral" : "_coral_fan") + "[waterlogged=true]");
        }
        clam(b, 41, ground(41, 30), 30, 1);
        clam(b, 25, ground(25, 42), 42, -1);
        int[][] tall = {{26, 30, 4, 5}, {44, 38, 3, 4}, {-3, 26, 2, 4}, {52, 28, 1, 4}, {28, 50, 0, 4}, {-4, 40, 3, 4}, {40, 46, 2, 4}, {62, 32, 4, 4}};
        for (int i = 0; i < tall.length; i++) if (apart(tall[i][0], tall[i][1], tall[i][3] + 1.2)) {
            coral(b, tall[i][0], ground(tall[i][0], tall[i][1]) + 1, tall[i][1], tall[i][2], tall[i][3], false, 1285 + i);
            use(tall[i][0], tall[i][1], tall[i][3] + 2);
        }
        for (int i = 0; i < 700; i++) {
            int x = X0 + (int) (hash(i, 3, 0, 1284) * w), z = Z0 + (int) (hash(i, 4, 0, 1284) * D), c = cell(x, z);
            if (room[c] < 3 || zone[c] != CORAL && !(zone[c] == TEMPLE && i % 3 == 0) && !(zone[c] == PALACE && i % 4 == 0)) continue;
            double size = 1.4 + hash(i, 5, 0, 1284) * 2.2;
            if (!apart(x, z, size + 1.4)) continue;
            coral(b, x, top[c] + 1, z, (int) (hash(i, 6, 0, 1284) * 5), size, false, 1300 + i);
            use(x, z, size + 2.4);
        }
    }

    /** Гигантская раковина с жемчужиной. */
    private static void clam(Brush b, int x, int y, int z, int turn) {
        for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) {
            double q = Math.hypot(dx, dz * 0.9);
            if (q > 3.2) continue;
            b.set(x + dx, y + 1, z + dz, q > 2.4 ? "purple_terracotta" : "pink_terracotta");
            if (q > 2.4 && (dx + dz & 1) == 0) b.set(x + dx, y + 2, z + dz, "purple_terracotta");
            int lift = 2 + (int) Math.round((3 + dz * turn) * 0.8);
            b.set(x + dx, y + 1 + lift, z + dz, q > 2.4 ? "purple_terracotta" : (dx & 1) == 0 ? "magenta_terracotta" : "pink_terracotta");
        }
        b.set(x, y + 2, z, "pearlescent_froglight");
    }

    // ---------- водоросли ----------

    /** Стебель до самого купола: у подножия светящиеся коробочки, по всей длине листья. */
    private static void creeper(Brush b, int x, int y, int z, int high, int salt) {
        for (int k = 0; k < high; k++) {
            double a = k * 0.33 + salt;
            int px = x + (int) Math.round(Math.sin(a) * 0.9), pz = z + (int) Math.round(Math.cos(a * 0.8) * 0.9);
            b.fill(px, y + k, pz, k % 5 == 0 ? "stripped_warped_hyphae" : "green_concrete");
            int leaf = (k + salt) % 4;
            int dx = leaf == 0 ? 1 : leaf == 1 ? -1 : 0, dz = leaf == 2 ? 1 : leaf == 3 ? -1 : 0;
            for (int i = 1; i <= (k % 3 == 0 ? 2 : 1); i++) b.fill(px + dx * i, y + k + (i > 1 ? 1 : 0), pz + dz * i, "mangrove_leaves[persistent=true]");
            if (k > 1 && k < high * 0.45 && k % 3 == 1) b.fill(px - dx, y + k, pz - dz, k % 2 == 0 ? "ochre_froglight" : "verdant_froglight");
        }
    }

    private void jungle(Brush b) {
        for (int i = 0; i < 900; i++) {
            int x = X0 + (int) (hash(i, 1, 0, 1311) * w), z = Z0 + (int) (hash(i, 2, 0, 1311) * D), c = cell(x, z);
            if (room[c] < 4 || zone[c] != KELP || !apart(x, z, 2.6)) continue;
            double roof = Math.sqrt(Math.max(0, 38 * 38 - Math.pow(x + 0.5 - 78, 2) - Math.pow(z + 0.5 - 24, 2))) + 66;
            int high = (int) Math.min(roof - top[c] - 2, 12 + hash(i, 3, 0, 1311) * 22);
            if (hash(i, 4, 0, 1311) < 0.24) dripleaf(b, x, top[c] + 1, z, i);
            else creeper(b, x, top[c] + 1, z, high, i);
            use(x, z, 3.4);
        }
        // медузы под куполом
        int[][] at = {{76, 88, 33, 4}, {60, 84, 14, 3}, {92, 90, 44, 3}, {30, 86, 24, 3}, {14, 88, 52, 3}, {54, 88, 70, 4}, {38, 92, 84, 3}, {98, 97, 66, 4}};
        for (int i = 0; i < at.length; i++) jelly(b, at[i][0], at[i][1], at[i][2], at[i][3], new String[] {"pink", "purple", "light_blue", "magenta"}[i % 4], false);
    }

    private static void dripleaf(Brush b, int x, int y, int z, int salt) {
        for (int i = 0; i < 3; i++) {
            int px = x + (int) ((hash(i, 1, 0, salt) - 0.5) * 4), pz = z + (int) ((hash(i, 2, 0, salt) - 0.5) * 4), n = 1 + (int) (hash(i, 3, 0, salt) * 4);
            String f = new String[] {"north", "south", "east", "west"}[(int) (hash(i, 4, 0, salt) * 4)];
            if (!b.get(px, y, pz).equals("air") || b.get(px, y - 1, pz).equals("air")) continue;
            for (int k = 0; k <= n; k++) b.fill(px, y + k, pz, k == n ? "big_dripleaf[facing=" + f + "]" : "big_dripleaf_stem[facing=" + f + "]");
        }
    }

    /** Медуза: прозрачный колокол со светом внутри и нити. */
    private static void jelly(Brush b, int x, int y, int z, int r, String color, boolean wet) {
        Brush q = wrap(b, wet);
        for (int k = 0; k <= r; k++) for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) {
            double e = Math.hypot(Math.hypot(dx, dz), k * 1.15);
            if (e <= r + 0.2 && e > r - 1.05) q.fill(x + dx, y + k, z + dz, color + "_stained_glass");
            else if (e < 1.3) q.fill(x + dx, y + k, z + dz, "pearlescent_froglight");
        }
        for (int i = 0; i < r * 3; i++) {
            double a = i * Math.PI * 2 / (r * 3), d = i % 2 == 0 ? r - 0.6 : r * 0.4;
            int px = x + (int) Math.round(Math.cos(a) * d), pz = z + (int) Math.round(Math.sin(a) * d), n = 2 + (int) (hash(px, i, pz, 1321) * r * 1.6);
            for (int k = 1; k <= n; k++) q.fill(px, y - k, pz, i % 2 == 0 ? color + "_stained_glass_pane" : k == n ? "end_rod[facing=down]" : color + "_stained_glass_pane");
        }
    }

    // ---------- храм ----------

    /** Храм морского бога: ступени, белые колонны, треугольный фронтон, внутри трезубец над чашей. */
    private void temple(Brush b, int cx, int y0, int cz) {
        int hx = 7, hz = 8;
        use(cx, cz, 12);
        for (int k = 0; k < 3; k++) for (int dz = -hz - 2 + k; dz <= hz + 2 - k; dz++) for (int dx = -hx - 2 + k; dx <= hx + 2 - k; dx++) {
            int c = cell(cx + dx, cz + dz);
            if (far[c] < CURB + 0.5 || gap[c] < 1) continue;
            boolean ex = Math.abs(dx) == hx + 2 - k, ez = Math.abs(dz) == hz + 2 - k;
            for (int j = k == 0 ? -4 : 0; j <= 0; j++) b.set(cx + dx, y0 + 1 + k + j, cz + dz, ex && !ez || ez && !ex ? "quartz_stairs[facing=" + (ez ? dz > 0 ? "north" : "south" : dx > 0 ? "west" : "east") + "]" : k == 2 && (dx + dz & 1) == 0 ? "prismarine_bricks" : "smooth_quartz");
            for (int j = 1; j <= 14; j++) if (k == 2) b.set(cx + dx, y0 + 3 + j, cz + dz, "air");
        }
        int y = y0 + 3;
        for (int dz = -hz; dz <= hz; dz++) for (int dx = -hx; dx <= hx; dx++) {
            boolean ex = Math.abs(dx) == hx - 1, ez = Math.abs(dz) == hz - 1;
            boolean post = ex && Math.floorMod(dz + hz - 1, 3) == (hz - 1) % 3 % 3 - 0 - (hz - 1) % 3 + (hz - 1) % 3 || ez && Math.abs(dx) % 3 == 0;
            if ((ex || ez) && Math.abs(dx) <= hx - 1 && Math.abs(dz) <= hz - 1 && post) for (int k = 1; k <= 7; k++) b.set(cx + dx, y + k, cz + dz, k == 1 || k == 7 ? "chiseled_quartz_block" : "quartz_pillar");
            b.set(cx + dx, y + 8, cz + dz, Math.abs(dx) == hx || Math.abs(dz) == hz ? "dark_prismarine" : "smooth_quartz");
            if ((Math.abs(dx) == hx || Math.abs(dz) == hz) && (dx + dz) % 4 == 0) b.set(cx + dx, y + 8, cz + dz, "gold_block");
        }
        for (int k = 0; k <= hx; k++) for (int dz = -hz - 1; dz <= hz + 1; dz++) for (int s = -1; s <= 1; s += 2) { // крыша
            int dx = s * (hx + 1 - k);
            b.set(cx + dx, y + 9 + k / 2, cz + dz, k % 2 == 0 ? "dark_prismarine_slab" : "dark_prismarine");
            if (Math.abs(dz) == hz) for (int j = 9; j < 9 + k / 2; j++) b.set(cx + dx, y + j, cz + dz, "smooth_quartz");
        }
        for (int dz = -hz - 1; dz <= hz + 1; dz++) b.set(cx, y + 9 + hx / 2, cz + dz, "dark_prismarine");
        for (int s = -1; s <= 1; s += 2) {
            b.set(cx, y + 10, cz + s * hz, "sea_lantern");
            for (int dx = -1; dx <= 1; dx += 2) b.set(cx + dx, y + 9, cz + s * hz, "gold_block");
        }
        // чаша с водой и трезубец
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) if (Math.hypot(dx, dz) < 2.6) b.set(cx + dx, y + 1, cz + dz, Math.hypot(dx, dz) > 1.8 ? "smooth_quartz_slab" : "water");
        b.set(cx, y + 1, cz, "sea_lantern");
        for (int k = 2; k <= 5; k++) b.set(cx, y + k, cz, k == 5 ? "gold_block" : "waxed_oxidized_copper");
        for (int s = -1; s <= 1; s++) for (int k = 6; k <= 7; k++) b.set(cx + s, y + k - (s == 0 ? 0 : 1), cz, k == 7 && s != 0 ? "lightning_rod" : k == 7 ? "lightning_rod" : "gold_block");
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
            b.set(cx + sx * 4, y + 1, cz + sz * 5, "dark_prismarine");
            b.set(cx + sx * 4, y + 2, cz + sz * 5, "soul_lantern");
            b.set(cx + sx * 4, y + 7, cz + sz * 3, "sea_lantern");
        }
    }

    // ---------- двор дворца ----------

    private void palaceGarden(Brush b, String color) {
        for (int i = 0; i < 500; i++) {
            int x = 62 + (int) (hash(i, 1, 0, 1331) * 68), z = 52 + (int) (hash(i, 2, 0, 1331) * 82), c = cell(x, z);
            if (c < 0 || room[c] < 4 || zone[c] != PALACE || !apart(x, z, 2.8) || x > 116 && z > 74 && z < 126) continue;
            double k = hash(i, 3, 0, 1331);
            int y = top[c] + 1;
            if (k < 0.3) { // дерево из тёплых кораллов
                int n = 4 + (int) (hash(i, 4, 0, 1331) * 3);
                for (int j = 0; j < n; j++) b.set(x, y + j, z, "warped_stem");
                Plants.ball(b, x + 0.5, y + n, z + 0.5, 2.7, 1.9, new Mix(1332, color.equals("blue") ? "tube_coral_block" : "fire_coral_block", 7, "warped_wart_block", 3, "shroomlight", 0.5), 1333 + i);
            } else if (k < 0.5) creeper(b, x, y, z, 8 + (int) (hash(i, 5, 0, 1331) * 8), i);
            else if (k < 0.62) dripleaf(b, x, y, z, i);
            else continue;
            use(x, z, 4.2);
        }
        for (int s = -1; s <= 1; s += 2) { // статуи морских коней у ворот
            int x = GX - 4, z = GZ + s * 9, c = cell(x, z);
            if (gap[c] < 2 || far[c] < CURB + 1.6) continue;
            seahorse(b, x, top[c], z, color);
        }
    }

    /** Морской конёк на постаменте. */
    private static void seahorse(Brush b, int x, int y, int z, String color) {
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) b.set(x + dx, y + 1, z + dz, "smooth_quartz");
        int[][] body = {{0, 2}, {1, 2}, {1, 3}, {0, 4}, {0, 5}, {-1, 5}, {0, 6}, {-1, 6}, {0, 7}, {0, 8}, {-1, 8}, {-2, 8}, {0, 9}, {-1, 9}, {0, 10}};
        for (int[] q : body) b.set(x + q[0], y + q[1], z, "gold_block");
        for (int k = 5; k <= 9; k += 2) b.set(x + 1, y + k, z, color + "_concrete");
        b.set(x - 1, y + 9, z, "sea_lantern");
    }

    /** Мелкая растительность по полу куполов. */
    private void carpet(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z), y = top[c] + 1;
            double q = hash(x, 0, z, 1341);
            if (far[c] < CURB + 0.3 || gap[c] < 0.4) continue;
            String g = Blocks.name(b.get(x, y - 1, z));
            if (room[c] <= 0) {
                if (!b.get(x, y, z).equals("water")) continue;
                if (q < 0.16) b.set(x, y, z, "seagrass");
                else if (q < 0.17) b.set(x, y, z, "sea_pickle[pickles=3,waterlogged=true]");
                continue;
            }
            switch (g) {
                case "warped_nylium" -> {
                    if (q < 0.45) b.fill(x, y, z, q < 0.2 ? "nether_sprouts" : q < 0.42 ? "warped_roots" : "warped_fungus");
                }
                case "moss_block" -> {
                    if (q < 0.4) b.fill(x, y, z, q < 0.24 ? "short_grass" : q < 0.36 ? "fern" : "azalea");
                }
                case "sand", "calcite", "smooth_sandstone" -> {
                    if (q < 0.05) b.fill(x, y, z, KIND[(int) (q * 100)] + "_coral_fan[waterlogged=false]");
                    else if (q < 0.07) b.fill(x, y, z, "sea_pickle[pickles=" + (1 + (int) (hash(x, 1, z, 1341) * 4)) + ",waterlogged=false]");
                }
                case "sulfur" -> {
                    if (q < 0.05) b.fill(x, y, z, "sulfur_spike[thickness=tip,vertical_direction=up]");
                }
                default -> { }
            }
        }
    }

    // ---------- за стеклом ----------

    /** Рифы, лес ламинарии, затонувший корабль, подводная лодка, рёбра кита и левиафан над куполами. */
    private void deep(Brush b, String color) {
        for (int i = 0; i < 900; i++) {
            int x = X0 + 2 + (int) (hash(i, 1, 0, 1351) * (w - 2)), z = Z0 + 2 + (int) (hash(i, 2, 0, 1351) * (D - 4)), c = cell(x, z);
            if (room[c] > -5 || used[c]) continue;
            double k = hash(i, 3, 0, 1351);
            int y = top[c] + 1;
            if (k < 0.5 && room[c] > -34) {
                double size = 1.8 + hash(i, 4, 0, 1351) * 2.6;
                if (room[c] > -size - 4) continue;
                coral(b, x, y, z, (int) (hash(i, 5, 0, 1351) * 5), size, true, 1400 + i);
                use(x, z, size + 2);
            } else if (k < 0.85) { // куртина ламинарии
                for (int j = 0; j < 7; j++) {
                    int px = x + (int) ((hash(i, 6, j, 1351) - 0.5) * 7), pz = z + (int) ((hash(i, 7, j, 1351) - 0.5) * 7), e = cell(px, pz);
                    if (e < 0 || room[e] > -4) continue;
                    int n = 8 + (int) (hash(i, 8, j, 1351) * 22);
                    for (int q = 1; q <= n && b.get(px, top[e] + q, pz).equals("water"); q++) b.set(px, top[e] + q, pz, q == n ? "kelp[age=25]" : "kelp_plant");
                }
                use(x, z, 4);
            } else if (k < 0.93) Plants.rock(b, x, y + 0.5, z, 2 + hash(i, 9, 0, 1351) * 2.4, i);
            else for (int q = 1; q < 40 && b.get(x, y - 1 + q, z).equals("water"); q++) b.set(x, y - 1 + q, z, "bubble_column[drag=false]");
            if (k >= 0.93) b.set(x, y - 1, z, "soul_sand");
        }
        jelly(b, -30, 92, 40, 5, "purple", true);
        jelly(b, 60, 118, -28, 5, "light_blue", true);
        jelly(b, 4, 126, 130, 6, "pink", true);
        jelly(b, 104, 112, 6, 4, "magenta", true);
        jelly(b, -34, 104, 108, 4, "light_blue", true);
        wreck(b, -28, 14);
        submarine(b, 50, 84, 128, color);
        ribs(b, 100, -14);
        leviathan(b);
    }

    /** Затонувший парусник: корпус в дырах лежит на боку, мачта сломана. */
    private void wreck(Brush b, int x, int z) {
        int y = ground(x, z) + 2;
        for (int i = -13; i <= 13; i++) {
            double t = i / 13.8, half = 4.4 * Math.pow(Math.max(0, 1 - Math.pow(Math.abs(t), i > 0 ? 2.2 : 5)), 0.6);
            int lift = (int) Math.round(Math.pow(Math.abs(t), 3) * 3);
            for (int k = -3; k <= 3 + lift; k++) for (int j = -5; j <= 5; j++) {
                double r = half * (k <= -2 ? 0.45 + (k + 3) * 0.3 : 1), a = Math.abs(j);
                if (a > r + 0.15) continue;
                boolean side = a > r - 0.95 || k == -3 || k == 1 && hash(i, 1, j, 1361) < 0.6;
                double hole = rough.at(i / 3.0, k / 2.5 + (j > 0 ? 9 : 0));
                int px = x + j, py = y + k + (int) Math.round(j * 0.35 + i * 0.12), pz = z + i;
                if (side && hole < 0.28) b.set(px, py, pz, i % 4 == 0 ? "stripped_dark_oak_log" : k > 2 ? "dark_oak_planks" : hash(px, py, pz, 1362) < 0.2 ? "mossy_cobblestone" : "spruce_planks");
            }
        }
        for (int k = 0; k <= 12; k++) b.set(x + (int) Math.round(k * 0.4), y + k, z + 2, "stripped_spruce_log");
        for (int k = 0; k <= 9; k++) b.set(x + 5 + k / 2, y + 12 - k / 3, z + 2 + k / 2, "stripped_spruce_log");
        for (int j = -4; j <= 4; j++) b.set(x + 3 + j, y + 8 + (int) Math.round(j * 0.35), z + 2, "stripped_dark_oak_log[axis=x]");
        b.set(x, y, z - 6, "chest[facing=south,waterlogged=true]");
        b.set(x + 1, y + 1, z - 6, "gold_block");
        b.set(x, y + 1, z + 4, "sea_lantern");
        use(x, z, 16);
    }

    /** Исследовательская подводная лодка с прожекторами, нос на север. */
    private static void submarine(Brush b, int x, int y, int z, String color) {
        for (int i = -9; i <= 11; i++) for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) {
            double r = i < -4 ? 3.6 * Math.sqrt(Math.max(0, 1 - Math.pow((i + 4) / 5.2, 2))) : i > 4 ? 3.6 - (i - 4) * 0.42 : 3.6, q = Math.hypot(dx, dy);
            if (q > r || r < 0.6) continue;
            boolean edge = q > r - 1.05 || i == -9 || i == 11;
            b.set(x + dx, y + dy, z + i, !edge ? dy == -2 ? "iron_block" : "air" : i < -5 ? "light_blue_stained_glass" : i == 0 || i == 5 ? color + "_concrete" : Math.abs(dx) >= 3 && dy == 0 && i % 3 == 0 ? "sea_lantern" : "yellow_concrete");
        }
        for (int i = 0; i <= 3; i++) for (int k = 4; k <= 6; k++) for (int dx = -1; dx <= 1; dx++) b.set(x + dx, y + k, z + i, k == 6 ? "yellow_concrete" : i == 0 && k == 5 ? "sea_lantern" : "yellow_concrete");
        for (int k = 7; k <= 9; k++) b.set(x, y + k, z + 2, k == 9 ? "sea_lantern" : "iron_bars[waterlogged=true]");
        for (int s = -1; s <= 1; s += 2) { // рули, винт, прожекторы
            for (int i = 8; i <= 11; i++) for (int k = 2; k <= 4; k++) {
                b.set(x + s * k, y, z + i, "gray_concrete");
                b.set(x, y + s * k, z + i, "gray_concrete");
            }
            b.set(x + s * 3, y - 3, z - 6, "pearlescent_froglight");
            b.set(x + s, y + s, z + 12, "waxed_copper_block");
            b.set(x - s, y + s, z + 12, "waxed_copper_block");
        }
        b.set(x, y - 1, z - 2, "crafting_table");
        b.set(x, y, z + 1, "sea_lantern");
    }

    /** Рёбра древнего кита на дне. */
    private void ribs(Brush b, int x, int z) {
        for (int i = 0; i < 9; i++) {
            int px = x - 16 + i * 4;
            double r = 7.5 - Math.abs(i - 3.5) * 0.9;
            for (double a = 0; a <= Math.PI; a += 0.06) b.set(px, (int) Math.floor(ground(px, z) - 1 + Math.sin(a) * r * 1.35), (int) Math.floor(z + 0.5 + Math.cos(a) * r), "bone_block");
            for (int k = 0; k < 4; k++) b.set(px + k, (int) (ground(px, z) - 1 + r * 1.35), z, "bone_block[axis=x]");
        }
        use(x, z, 18);
    }

    /** Левиафан плывёт над куполами: прозрачное тело, внутри светится хребет. */
    private void leviathan(Brush b) {
        Brush q = wrap(b, true);
        for (double t = 0; t <= 1; t += 0.0035) {
            double x = -36 + t * 128, z = 58 + Math.sin(t * 7.5) * 30 - t * 20, y = 126 - Math.sin(t * 5 + 0.6) * 9, r = t < 0.1 ? 2 + t * 26 : t < 0.32 ? 4.6 : 4.6 * Math.pow(1 - (t - 0.32) / 0.68, 0.8) + 0.4;
            for (int dy = (int) -r - 1; dy <= r + 1; dy++) for (int dz = (int) -r - 1; dz <= r + 1; dz++) for (int dx = (int) -r - 1; dx <= r + 1; dx++) {
                double e = Math.hypot(Math.hypot(dx, dy * 1.2), dz);
                int px = (int) Math.floor(x + dx), py = (int) Math.floor(y + dy), pz = (int) Math.floor(z + dz);
                if (e > r || !b.get(px, py, pz).equals("water") && !b.get(px, py, pz).equals("light_blue_stained_glass")) continue;
                if (e < Math.max(0.7, r * 0.2)) b.set(px, py, pz, "pearlescent_froglight");
                else if (e > r - 1.1) b.set(px, py, pz, "light_blue_stained_glass");
            }
            int step = (int) (t * 1000);
            if (step % 28 == 0) for (int k = 1; k <= 3 + r * 0.6; k++) q.fill((int) x, (int) (y + r * 0.8 + k), (int) z, k < 3 ? "cyan_stained_glass" : "cyan_stained_glass_pane"); // гребень
            if (step % 40 == 0) for (int s = -1; s <= 1; s += 2) q.fill((int) x, (int) y, (int) Math.floor(z + s * (r - 0.4)), "sea_lantern");
        }
        for (int s = -1; s <= 1; s += 2) { // голова: челюсти, глаза, усы
            double hx = -38, hz = 58, hy = 126 - Math.sin(0.6) * 9;
            for (int i = 0; i < 10; i++) for (int k = 0; k < 2; k++) b.set((int) (hx - i * 0.8), (int) (hy + s * (0.6 + i * 0.35)), (int) hz - 1 + k, i % 3 == 2 ? "quartz_block" : "cyan_stained_glass");
            b.set((int) hx + 2, (int) hy + 2, (int) hz + s * 3, "verdant_froglight");
            b.set((int) hx + 1, (int) hy + 2, (int) hz + s * 3, "verdant_froglight");
            for (int i = 0; i < 12; i++) q.fill((int) (hx + i * 1.4), (int) (hy + 3 + Math.sin(i * 0.5) * 2), (int) (hz + s * (4 + i * 0.7)), "end_rod");
        }
    }

    // ---------- середина карты ----------

    /** Площадь между дворцами: мозаика, фонтан, терраса, с которой видны обе стороны. */
    private void plaza() {
        int cz = 96;
        for (int z = 75; z <= 125; z++) for (int x = GX + 28; x < AXIS * 2 - GX - 28; x++) {
            double ux = x + 0.5 - AXIS, q = Math.hypot(ux, z + 0.5 - cz);
            if (Math.min(Math.hypot(Math.abs(ux) - 12.5, z - GZ + 13), Math.hypot(Math.abs(ux) - 12.5, z - GZ - 13)) < 5.6) continue; // угловые башни дворцов
            String m = q < 10 && q > 8.6 ? "dark_prismarine" : q < 8.6 && Math.floorMod((int) Math.floor((Math.atan2(z + 0.5 - cz, ux) / Math.PI + 1) * 8), 2) == 0 ? "prismarine_bricks" : TILES.at(x, 0, z);
            v.set(x, YARD, z, m);
            for (int k = 1; k <= 12; k++) v.set(x, YARD + k, z, "air");
        }
        for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx < 4; dx++) { // фонтан с раковиной
            double q = Math.hypot(dx + 0.5, dz + 0.5 - 0.5);
            if (q < 4.3) v.set(AXIS + dx, YARD + 1, cz + dz, q > 3.3 ? "smooth_quartz" : "water");
            if (q < 1.6) for (int k = 1; k <= 4; k++) v.set(AXIS + dx, YARD + k, cz + dz, "quartz_pillar");
            if (q < 2.6) v.set(AXIS + dx, YARD + 5, cz + dz, q < 1.6 ? "water" : "smooth_quartz_slab[type=top]");
            if (q < 0.8) for (int k = 5; k <= 7; k++) v.set(AXIS + dx, YARD + k, cz + dz, k == 7 ? "pearlescent_froglight" : "gold_block");
        }
        // терраса на юге: здесь ждут начала
        for (int dz = 0; dz < 8; dz++) for (int dx = -8; dx < 8; dx++) {
            double u = dx + 0.5;
            int x = AXIS + dx, z = 115 + dz;
            boolean edge = Math.abs(u) > 7 || dz == 0;
            for (int k = 0; k <= 7; k++) v.set(x, YARD + k, z, k == 7 ? dx < 0 ? (dx + dz & 1) == 0 ? "prismarine_bricks" : "calcite" : (dx + dz & 1) == 0 ? "calcite" : "prismarine_bricks" : edge ? "dark_prismarine" : "prismarine_bricks");
            for (int k = 8; k <= 14; k++) v.set(x, YARD + k, z, "air");
            if (edge && !(dz == 0 && Math.abs(u) < 2)) v.set(x, YARD + 8, z, "prismarine_wall");
            if (dz == 0 && Math.abs(Math.abs(u) - 7.5) < 0.1 || dz == 7 && Math.abs(Math.abs(u) - 7.5) < 0.1) for (int k = 8; k <= 13; k++) v.set(x, YARD + k, z, k == 13 ? "sea_lantern" : "quartz_pillar");
        }
        for (int i = 0; i < 7; i++) for (int dx = -2; dx < 2; dx++) for (int k = 0; k <= 7 - i; k++) v.set(AXIS + dx, YARD + k, 114 - i, k == 7 - i ? "prismarine_brick_stairs[facing=south]" : "prismarine_bricks");
        for (int s = 0; s < 2; s++) { // знамёна команд и скамьи
            Brush b = brush(s);
            String color = s == 0 ? "blue" : "red";
            for (int k = 9; k <= 12; k++) for (int dz = 2; dz <= 5; dz++) b.set(AXIS - 8, YARD + k, 115 + dz, k == 12 ? "gold_block" : k == 9 && dz % 3 == 2 ? "air" : (dz == 3 || dz == 4) && k == 11 ? "white_wool" : color + "_wool");
            for (int z : new int[] {88, 104}) {
                b.set(AXIS - 7, YARD + 1, z, "quartz_stairs[facing=west]");
                b.set(AXIS - 7, YARD + 1, z + 1, "quartz_stairs[facing=west]");
            }
        }
        for (int z = 80; z <= 124; z += 8) for (int x : new int[] {AXIS - 6, AXIS + 5}) v.fill(x, YARD + 9, z, "light[level=14]");
        v.fill(AXIS, YARD + 11, 119, "light[level=14]");
    }
}
