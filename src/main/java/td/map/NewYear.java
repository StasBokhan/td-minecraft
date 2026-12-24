package td.map;

import static td.map.Noise.hash;
import static td.map.Noise.mix;
import static td.map.Noise.smooth;

import java.time.LocalDate;
import java.util.List;
import td.core.Track;

/**
 * Карта «Новый год»: зимняя ночь на снежной горе с тремя террасами. Мобы вылезают из огромного подарка внизу,
 * пряничная дорога серпантином поднимается мимо деревни, катка и ярмарки к ледяному дворцу.
 * Посередине, между половинами, стоит одна на всех ёлка, за ней замёрзший водопад.
 */
public final class NewYear extends Realm {
    /** Ось симметрии, высота террас, ворота дворца, лёд озера. */
    private static final int AXIS = 130, LOW = 68, MID = 82, TOP = 96, GX = 91, GZ = 32, LAKE = 66;
    private static final int X0 = -48, Z0 = -56, D = 236;
    /** Середина ёлки и площади перед ней по Z. */
    private static final int TREE = 112, PLAZA = 160;

    /** Осевая линия дороги от подарка до ворот. */
    private static final double[][] LINE = {
        {10, 120}, {20.6, 120.1}, {31.1, 119.2}, {41.7, 120.6}, {52.3, 120.3}, {62.9, 119.2}, {73.4, 120.3}, {84, 120}, {92.42, 118.33}, {99.56, 113.56},
        {104.33, 106.42}, {106, 98}, {104.33, 89.58}, {99.56, 82.44}, {92.42, 77.67}, {84, 76}, {74, 75.8}, {64, 76.9}, {54, 75.4}, {44, 75.8}, {34, 76}, {25.58, 74.33},
        {18.44, 69.56}, {13.67, 62.42}, {12, 54}, {13.67, 45.58}, {18.44, 38.44}, {25.58, 33.67}, {34, 32}, {45.4, 32.1}, {56.8, 31.4}, {68.2, 32.4}, {79.6, 32.1},
        {91, 32},
    };
    /** Клетки: угол и сторона, по порядку от подарка к дворцу. */
    private static final int[][] SPOTS = {
        {17, 113, 3}, {17, 125, 3}, {24, 125, 5}, {26, 112, 3}, {32, 124, 3}, {37, 112, 3}, {42, 125, 3}, {43, 111, 5}, {51, 113, 3}, {52, 125, 3}, {61, 112, 3},
        {63, 124, 5}, {71, 113, 3}, {71, 125, 3}, {79, 113, 3}, {81, 125, 3}, {92, 123, 3}, {88, 108, 5}, {103, 117, 3}, {109, 106, 3}, {95, 99, 5}, {111, 94, 3},
        {107, 83, 3}, {92, 86, 5}, {99, 73, 3}, {86, 82, 3}, {88, 69, 3}, {79, 66, 5}, {78, 80, 3}, {73, 68, 3}, {70, 81, 3}, {64, 69, 3}, {56, 81, 5}, {55, 68, 3},
        {50, 80, 3}, {39, 66, 5}, {41, 81, 3}, {33, 68, 3}, {30, 80, 3}, {19, 77, 3}, {23, 63, 5}, {10, 70, 3}, {5, 58, 3}, {17, 50, 5}, {5, 46, 3}, {19, 44, 3},
        {10, 35, 3}, {19, 28, 3}, {25, 39, 5}, {31, 24, 3}, {33, 37, 3}, {41, 22, 5}, {42, 37, 3}, {49, 24, 3}, {52, 36, 3}, {59, 24, 3}, {58, 37, 5}, {66, 37, 3},
        {68, 25, 3},
    };

    public static final Track TRACK = Track.of("newyear", "Новый год", LINE, SPOTS);

    private final Noise big = new Noise(2001), rough = new Noise(2002), patch = new Noise(2003);
    /** Высота снега в столбце, верхний полный блок и сколько слоёв снега на нём. */
    private final float[] h = new float[w * D];
    private final short[] top = new short[w * D], layers = new short[w * D];

    private NewYear() {
        super("newyear", "Новый год", "Зимняя ночь на снежной горе: огромная ёлка, пряничная деревня, каток, ярмарка и ледяные дворцы под северным сиянием", "spruce_sapling", TRACK, AXIS, X0, 48, Z0, 136, D);
        floor = 52;
        south = 230;
        north = -90;
        ceiling = 235;
        time = 15500;
        dusk = 18000;
        look = new Point(GX - 6, TOP + 30, GZ + 7, 46, 31);
        rest = new Point(AXIS, LOW + 1, PLAZA + 9, 180, -18);
        sky = new Point(GX + 14, TOP + 46, GZ, 0, 0);
        guards = new Point[] {new Point(GX + 1.6, TOP + 16, GZ - 2.5, 90, 10), new Point(GX + 1.6, TOP + 16, GZ + 3.5, 90, 10)};
        terrain();
    }

    public static NewYear build() {
        NewYear m = new NewYear();
        for (int team = 0; team < 2; team++) m.lane(m.brush(team), team == 0 ? "blue" : "red");
        m.middle();
        m.v.connect();
        return m;
    }

    @Override
    public String biome(int x, int z) {
        return "td:newyear";
    }

    @Override
    public List<String> biomes() {
        return List.of("td:newyear");
    }

    @Override
    public double roadY(double s) {
        return LOW + 14 * smooth((s - 77) / 62) + 14 * smooth((s - 197) / 62);
    }

    @Override
    public int spotY(int spot) {
        Track.Spot s = track.spots.get(spot);
        return (int) Math.round(roadY(track.nearest(s.cx(), s.cy())[0]));
    }

    // ---------- земля ----------

    /** Земля вдали от дороги: на юге пологие холмы, на севере горы. Годится и за краем карты. */
    private double wild(int x, int z) {
        double n = big.fbm(x / 62.0, z / 62.0, 3), m = big.fbm(x / 36.0 + 90, z / 36.0 - 40, 3);
        double y = 67 + 30 * smooth((104 - z) / 108.0) + 60 * smooth((2 - z) / 66.0) * (0.72 + 0.62 * m) + 15 * smooth((-10 - x) / 48.0) + 34 * smooth((z - 215) / 120.0) + 7 * n;
        return Math.max(62, y);
    }

    /** Ровные места под постройки: их высота или NaN. */
    private static double zone(int x, int z) {
        if (x >= 89 && z >= 14 && z <= 47) return TOP; // дворец и мостик за ним
        if (Math.hypot(x + 0.5 - AXIS, z + 0.5 - TREE) < 18.5) return LOW; // ёлка
        if (x >= 112 && z >= 128 && z <= 176) return LOW; // площадь
        if (x >= -13 && x <= 11 && z >= 108 && z <= 132) return LOW; // подарок
        if (x >= -4 && x <= 72 && z >= 91 && z <= 110) return LOW; // деревня
        if (Math.hypot(x + 0.5 - 83, z + 0.5 - 98) < 12.6) return LOW; // каток
        if (x >= 48 && z >= 49 && z <= 65) return MID; // ярмарка
        if (Math.hypot(x + 0.5 - 34, z + 0.5 - 54) < 11.4) return 87; // стеклянный шар
        if (x >= 3 && x <= 86 && z >= -2 && z <= 21) return TOP; // мастерская
        return Double.NaN;
    }

    /** Меньше единицы: замёрзшее озеро. */
    private double lake(int x, int z) {
        return Math.hypot((x - 57) / 47.0, (z - 156) / 15.0) + 0.09 * patch.at(x / 7.0, z / 7.0);
    }

    private void terrain() {
        boolean[] fix = new boolean[w * D];
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            double q = zone(x, z);
            fix[c] = true;
            if (far[c] < CURB + 1) h[c] = (float) roadY(along[c]);
            else if (gap[c] < 1.6) h[c] = spotY(close[c]);
            else if (x < X0 + 3 || z < Z0 + 3 || z > Z0 + D - 4) h[c] = (float) wild(x, z);
            else if (lake(x, z) < 1) h[c] = LAKE;
            else if (!Double.isNaN(q)) h[c] = (float) q;
            else {
                h[c] = (float) wild(x, z);
                fix[c] = false;
            }
        }
        relax(h, fix, 240);
        float[] away = away(fix);
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (!fix[c]) {
                double free = smooth((away[c] - 1) / 9.0);
                h[c] += free * (3.4 * big.fbm(x / 17.0, z / 17.0 + 30, 3) + 9 * smooth((-6 - z) / 14.0) * rough.fbm(x / 13.0, z / 13.0, 3));
            }
            top[c] = (short) Math.floor(h[c] + 0.06);
            layers[c] = (short) Math.max(0, Math.min(7, Math.round((h[c] - top[c]) * 8)));
        }
    }

    /** Сколько блоков от столбца до ближайшего закреплённого. */
    private float[] away(boolean[] fix) {
        float[] a = new float[w * D];
        for (int i = 0; i < a.length; i++) a[i] = fix[i] ? 0 : 1e6f;
        for (int r = 0; r < 2; r++) for (int i = 0; i < a.length; i++) {
            int c = r == 0 ? i : a.length - 1 - i, x = c % w, z = c / w, s = r == 0 ? -1 : 1;
            if (x + s >= 0 && x + s < w) a[c] = Math.min(a[c], a[c + s] + 1);
            if (z + s < 0 || z + s >= D) continue;
            a[c] = Math.min(a[c], a[c + s * w] + 1);
            if (x > 0) a[c] = Math.min(a[c], a[c + s * w - 1] + 1.41f);
            if (x < w - 1) a[c] = Math.min(a[c], a[c + s * w + 1] + 1.41f);
        }
        return a;
    }

    private int ground(int x, int z) {
        int c = cell(x, z);
        return c < 0 ? LOW : top[c];
    }

    private static final Mix ROCK = new Mix(2011, "stone", 6, "andesite", 4, "tuff", 3, "cobbled_deepslate", 1.4, "calcite", 1), SOIL = new Mix(2012, "dirt", 5, "coarse_dirt", 1, "stone", 1),
        ICE = new Mix(2013, "packed_ice", 7, "blue_ice", 2.4, "snow_block", 0.8), FROZEN = new Mix(2014, "packed_ice", 8, "blue_ice", 1),
        LANE = new Mix(2015, "packed_mud", 9, "mud_bricks", 1.6, "terracotta", 1.3), PATH = new Mix(2016, "snow_block", 5, "cobblestone", 3, "andesite", 2.4, "stone_bricks", 1.6);

    private void land(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z), t = top[c], steep = 0;
            for (int[] n : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int e = cell(x + n[0], z + n[1]);
                if (e >= 0) steep = Math.max(steep, t - top[e]);
            }
            boolean ice = h[c] == LAKE && lake(x, z) < 1;
            for (int y = 48; y <= t; y++) {
                int depth = t - y;
                double vein = rough.at(x / 6.0 + y * 0.23, z / 6.0 - y * 0.19);
                String m;
                if (ice) m = depth > 2 ? "stone" : depth > 0 ? "blue_ice" : patch.at(x / 5.0, z / 5.0) > 0.42 ? "snow_block" : Math.abs(rough.at(x / 9.0, z / 9.0)) < 0.03 ? "white_concrete" : FROZEN.at(x / 2, 0, z / 2);
                else if (depth == 0) m = "snow_block";
                else if (steep >= 3 && depth <= steep) m = vein > 0.5 ? "packed_ice" : vein < -0.42 ? "snow_block" : ROCK.at(Math.floorDiv(x, 2), Math.floorDiv(y, 2), Math.floorDiv(z, 2));
                else m = depth < 2 ? "snow_block" : depth < 4 ? SOIL.at(x, y, z) : "stone";
                b.set(x, y, z, m);
            }
            if (layers[c] > 0 && !ice) b.set(x, t + 1, z, "snow[layers=" + layers[c] + "]");
        }
    }

    /** За краем карты те же холмы и горы, а на них ели: каждая сложена из столбиков. */
    @Override
    public void beyond(int x, int z, Column c) {
        int m = x < AXIS ? x : AXIS * 2 - 1 - x;
        double y = wild(m, z) + 0.06;
        int t = (int) Math.floor(y), n = (int) Math.min(7, Math.round((y - t) * 8));
        c.fill(48, t - 2, "stone");
        c.fill(t - 1, t, "snow_block");
        if (n > 0) c.fill(t + 1, t + 1, "snow[layers=" + n + "]");
        int gx = Math.floorDiv(m, 7), gz = Math.floorDiv(z, 7);
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            int kx = gx + i, kz = gz + j;
            if (hash(kx, 1, kz, 2021) > 0.62) continue;
            double tx = kx * 7 + 1 + hash(kx, 2, kz, 2021) * 5, tz = kz * 7 + 1 + hash(kx, 3, kz, 2021) * 5, high = 9 + hash(kx, 4, kz, 2021) * 7, r = high * 0.29, q = Math.hypot(m + 0.5 - tx, z + 0.5 - tz);
            if (q > r) continue;
            int foot = (int) Math.floor(wild((int) Math.floor(tx), (int) Math.floor(tz)));
            if (foot > 136 || Math.abs(foot - t) > 5) continue;
            int up = foot + 3 + (int) ((high - 2) * (1 - q / r));
            if (q < 0.75) c.fill(t + 1, up - 1, "spruce_log");
            c.fill(Math.max(t + 1, foot + 3 + (int) (q * 0.4)), up, "spruce_leaves[persistent=true]");
            c.fill(up + 1, up + 1, "snow[layers=" + (1 + (int) (hash(x, 5, z, 2021) * 2.4)) + "]");
            return;
        }
    }

    // ---------- половина карты ----------

    private void lane(Brush b, String color) {
        land(b);
        road(b);
        for (int i = 0; i < track.spots.size(); i++) wrapped(b, i);
        unuse();
        useBox(GX - 2, 14, AXIS, 49);
        useBox(-14, 107, 12, 133);
        falls(b);
        new Castle(b.shift(GX, TOP, GZ), color, Castle.FROST).build();
        box(b, color.equals("blue") ? "red" : "blue");
        village(b);
        rink(b);
        market(b, color);
        globe(b);
        estate(b, color);
        lakeside(b, color);
        slide(b);
        lamps(b);
        forest(b);
        frost(b);
        clear(b, 20, 14);
    }

    /** Пряничная дорога, вместо бордюра полосатая карамель. */
    private void road(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (far[c] >= CURB || along[c] <= 0.1) continue;
            double y = roadY(along[c]);
            int full = (int) Math.floor(y + 0.25), s = (int) Math.floor(along[c]);
            String m, half;
            if (far[c] >= ROAD) {
                m = (Math.floorDiv(s, 3) & 1) == 0 ? "red_concrete" : "white_concrete";
                half = m + "_slab";
            } else {
                m = LANE.at(x, 0, z);
                half = "mud_brick_slab";
            }
            for (int k = 1; k <= 4; k++) b.set(x, full + k, z, "air");
            b.set(x, full, z, m);
            if (y - full >= 0.25) b.set(x, full + 1, z, half);
        }
    }

    private static final String[][] WRAP = {{"red_concrete", "white_concrete"}, {"green_concrete", "yellow_concrete"}, {"light_blue_concrete", "white_concrete"}, {"purple_concrete", "yellow_concrete"}};

    /** Клетка под башню: подарок, вид сверху. */
    private void wrapped(Brush b, int i) {
        Track.Spot s = track.spots.get(i);
        String[] c = WRAP[i % WRAP.length];
        int n = s.size(), y = spotY(i);
        for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) b.set(s.x() + x, y, s.y() + z, x == n / 2 && z == n / 2 ? "gold_block" : x == n / 2 || z == n / 2 ? c[1] : c[0]);
    }

    /** Мелкие штуки ставим, только если место никем не занято. */
    private boolean open(int x, int z, double margin) {
        return apart(x, z, margin) && lake(x, z) > 1.05;
    }

    /** Расчищенная дорожка между точками. */
    private void path(Brush b, double[][] p, double r) {
        for (int i = 0; i + 1 < p.length; i++) for (double t = 0, n = Math.hypot(p[i + 1][0] - p[i][0], p[i + 1][1] - p[i][1]); t <= n; t += 0.5) {
            double px = mix(p[i][0], p[i + 1][0], t / n), pz = mix(p[i][1], p[i + 1][1], t / n);
            for (int z = (int) Math.floor(pz - r - 1); z <= pz + r + 1; z++) for (int x = (int) Math.floor(px - r - 1); x <= px + r + 1; x++) {
                int c = cell(x, z);
                if (c < 0 || far[c] < CURB || gap[c] < 0.5 || Math.hypot(x + 0.5 - px, z + 0.5 - pz) > r + hash(x, 0, z, 2031) * 0.7) continue;
                if (!b.get(x, top[c], z).equals("snow_block")) continue;
                b.set(x, top[c], z, PATH.at(x, 1, z));
                if (b.get(x, top[c] + 1, z).startsWith("snow[")) b.set(x, top[c] + 1, z, "air");
                used[c] = true;
            }
        }
    }

    // ---------- подарки, снеговики, карамель ----------

    /** Подарок с лентой крест-накрест и бантом. y: земля под ним. */
    private static void gift(Brush b, int x, int y, int z, int w, int high, String wrap, String ribbon) {
        for (int k = 1; k <= high; k++) for (int dz = 0; dz < w; dz++) for (int dx = 0; dx < w; dx++) {
            boolean band = dx == w / 2 || dz == w / 2, side = dx == 0 || dz == 0 || dx == w - 1 || dz == w - 1;
            if (side || k == high) b.set(x + dx, y + k, z + dz, band && w > 2 ? ribbon : wrap);
        }
        int cx = x + w / 2, cz = z + w / 2, t = y + high + 1;
        if (w < 3) return;
        b.set(cx, t, cz, ribbon);
        for (int s = -1; s <= 1; s += 2) b.set(cx + s, t, cz, ribbon + "_stairs[facing=" + (s < 0 ? "east" : "west") + "]");
        if (w > 4) for (int s = -1; s <= 1; s += 2) {
            b.set(cx + s, t, cz, ribbon);
            b.set(cx + s * 2, t, cz, ribbon + "_stairs[facing=" + (s < 0 ? "east" : "west") + "]");
            b.set(cx + s, t + 1, cz, ribbon + "_slab");
        }
    }

    private static final String[][] PAPER = {{"red_wool", "yellow_wool"}, {"green_wool", "red_wool"}, {"light_blue_wool", "white_wool"}, {"purple_wool", "yellow_wool"}, {"orange_wool", "white_wool"}, {"white_wool", "red_wool"}, {"lime_wool", "purple_wool"}, {"magenta_wool", "white_wool"}};

    /** Кучка подарков разного размера вокруг точки. */
    private void gifts(Brush b, int x, int y, int z, int n, double spread, int salt) {
        for (int i = 0; i < n; i++) {
            double a = i * 2.4 + hash(i, 1, 0, salt) * 0.8, d = spread * (0.45 + 0.55 * hash(i, 2, 0, salt));
            int w = hash(i, 3, 0, salt) < 0.45 ? 3 : hash(i, 3, 0, salt) < 0.8 ? 2 : 4, gx = (int) Math.floor(x + Math.cos(a) * d) - w / 2, gz = (int) Math.floor(z + Math.sin(a) * d) - w / 2;
            boolean free = true;
            for (int dz = 0; dz < w; dz++) for (int dx = 0; dx < w; dx++) free &= soft(b, gx + dx, y + 1, gz + dz) && !soft(b, gx + dx, y, gz + dz);
            if (!free) continue;
            String[] c = PAPER[(int) (hash(i, 4, 0, salt) * PAPER.length)];
            gift(b, gx, y, gz, w, w == 4 ? 3 : 2 + (int) (hash(i, 5, 0, salt) * 2), c[0], c[1]);
        }
    }

    private static boolean soft(Brush b, int x, int y, int z) {
        String n = b.get(x, y, z);
        return n.equals("air") || n.startsWith("snow[");
    }

    /** Снеговик в рост дома. dx, dz: куда смотрит. */
    private static void snowman(Brush b, int x, int y, int z, int dx, int dz, String scarf) {
        ball(b, x + 0.5, y + 2.4, z + 0.5, 2.7, "snow_block");
        ball(b, x + 0.5, y + 6.1, z + 0.5, 2.05, "snow_block");
        ball(b, x + 0.5, y + 8.9, z + 0.5, 1.6, "snow_block");
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) if (Math.hypot(i, j) < 2.3 && Math.hypot(i, j) > 1) b.set(x + i, y + 7, z + j, scarf + "_wool");
        b.set(x + dx * 2 + dz, y + 6, z + dz * 2 + dx, scarf + "_wool");
        b.set(x + dx * 2 + dz, y + 5, z + dz * 2 + dx, scarf + "_wool");
        for (int s = -1; s <= 1; s += 2) {
            b.set(x + dx + dz * s, y + 9, z + dz + dx * s, "black_concrete");
            for (int k = 2; k <= 4; k++) b.set(x + dz * s * k, y + 5 + k / 2, z + dx * s * k, "spruce_fence");
        }
        b.set(x + dx * 2, y + 8, z + dz * 2, "orange_terracotta");
        for (int k : new int[] {2, 4}) b.set(x + dx * (k == 2 ? 3 : 2), y + k, z + dz * (k == 2 ? 3 : 2), "black_concrete");
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) { // цилиндр
            if (Math.hypot(i, j) < 2.4) b.set(x + i, y + 10, z + j, "black_concrete_slab");
            if (Math.abs(i) < 2 && Math.abs(j) < 2) for (int k = 10; k <= 12; k++) b.set(x + i, y + k, z + j, k == 10 ? scarf + "_concrete" : "black_concrete");
        }
    }

    private static void ball(Brush b, double cx, double cy, double cz, double r, String block) {
        for (int y = (int) Math.floor(cy - r); y <= cy + r; y++) for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) for (int x = (int) Math.floor(cx - r); x <= cx + r; x++)
            if (Math.hypot(Math.hypot(x + 0.5 - cx, y + 0.5 - cy), z + 0.5 - cz) <= r) b.set(x, y, z, block);
    }

    /** Карамельная трость с фонарём. dx, dz: куда загнута. */
    private static void cane(Brush b, int x, int y, int z, int dx, int dz) {
        for (int k = 1; k <= 5; k++) b.set(x, y + k, z, k % 2 == 1 ? "red_concrete" : "white_concrete");
        b.set(x, y + 6, z, "white_concrete_slab");
        b.set(x + dx, y + 6, z + dz, "red_concrete");
        b.set(x + dx * 2, y + 6, z + dz * 2, "white_concrete");
        b.set(x + dx * 2, y + 5, z + dz * 2, "red_concrete_slab[type=top]");
        b.set(x + dx, y + 5, z + dz, "lantern[hanging=true]");
    }

    private static final String[] BULBS = {"ochre_froglight", "pearlescent_froglight", "shroomlight", "verdant_froglight", "sea_lantern"};

    /** Наряженная ёлка высотой high: ярусы, снег на лапах, огни и звезда. */
    private static void fir(Brush b, int x, int y, int z, int high, boolean lights, int salt) {
        for (int k = 1; k < high; k++) b.set(x, y + k, z, "spruce_log");
        int m = (int) (high * 0.36) + 1;
        for (int k = 2; k <= high; k++) {
            double u = (k - 2.0) / (high - 1), saw = 1 - (k - 2) % 3 / 3.0, r = high * 0.36 * (1 - u) * (0.72 + 0.34 * saw) + 0.35;
            for (int dz = -m; dz <= m; dz++) for (int dx = -m; dx <= m; dx++) {
                double q = Math.hypot(dx, dz);
                if (q > r || q > r - 0.6 && hash(x + dx, y + k, z + dz, salt) < 0.2) continue;
                boolean edge = q > r - 0.95;
                if (lights && edge && hash(x + dx, y + k, z + dz, salt + 1) < 0.1) b.set(x + dx, y + k, z + dz, BULBS[(int) (hash(x + dx, k, z + dz, salt + 2) * 5)]);
                else b.fill(x + dx, y + k, z + dz, "spruce_leaves[persistent=true]");
            }
        }
        if (lights) {
            b.set(x, y + high + 1, z, "ochre_froglight");
            b.set(x, y + high + 2, z, "end_rod");
        }
    }

    // ---------- подарок, из которого лезут мобы ----------

    /** Огромная коробка с лентой: в передней стенке дыра, внутри портал. color: цвет врага. */
    private void box(Brush b, String color) {
        int x0 = -9, x1 = 9, z0 = 111, z1 = 129, y1 = LOW + 17, cz = 120;
        for (int y = LOW + 1; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            boolean ex = x == x0 || x == x1, ez = z == z0 || z == z1;
            int u = ex ? z - z0 : x - x0, k = y - LOW;
            if (!ex && !ez) {
                b.set(x, y, z, y == y1 || x < 3 ? "black_concrete" : "air");
                continue;
            }
            boolean band = Math.abs(u - 9) <= 1, dot = (u + k / 4 % 2 * 2) % 4 == 1 && k % 4 == 2;
            b.set(x, y, z, band ? "yellow_concrete" : dot ? "white_concrete" : color + "_concrete");
        }
        for (int k = 1; k <= 9; k++) for (int z = cz - 5; z <= cz + 4; z++) { // дыра с рваными краями
            double q = Math.hypot((z + 0.5 - cz) / 4.2, Math.max(0, k - 3) / 5.6) + (hash(0, k, z, 2041) - 0.5) * 0.16;
            if (q < 1) b.set(x1, LOW + k, z, "air");
            else if (q < 1.3 && k > 1) b.set(x1 + 1, LOW + k, z, hash(1, k, z, 2041) < 0.5 ? color + "_wool" : "white_wool");
        }
        for (int z = cz - 5; z <= cz + 4; z++) for (int k = 0; k <= 10; k++) {
            if (k == 0) for (int x = 3; x <= x1; x++) b.set(x, LOW, z, "black_concrete");
            else b.set(5, LOW + k, z, z == cz - 5 || z == cz + 4 || k == 10 ? "crying_obsidian" : "nether_portal[axis=z]");
        }
        for (int k = 1; k <= 10; k++) for (int x = 3; x < x1; x++) for (int s = 0; s < 2; s++) b.set(x, LOW + k, s == 0 ? cz - 6 : cz + 5, "black_concrete");
        // крышка с лентами
        for (int k = 1; k <= 4; k++) for (int z = z0 - 1; z <= z1 + 1; z++) for (int x = x0 - 1; x <= x1 + 1; x++) {
            boolean side = x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1, band = Math.abs(x) <= 1 || Math.abs(z - cz) <= 1;
            if (side || k == 4) b.set(x, y1 + k, z, band ? "yellow_concrete" : k == 1 && side ? "white_concrete" : color + "_wool");
        }
        // бант: четыре петли и узел
        int t = y1 + 4;
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2, ux = Math.cos(a), uz = Math.sin(a);
            for (double q = 0; q < Math.PI * 2; q += 0.05) for (double s = -1.1; s <= 1.1; s += 0.5) {
                double r = 4.4 - 4.4 * Math.cos(q), up = 3 * Math.sin(q) + r * 0.42;
                b.set((int) Math.floor(0.5 + ux * r - uz * s), (int) Math.floor(t + 2.2 + up), (int) Math.floor(cz + 0.5 + uz * r + ux * s), Math.abs(s) > 1 ? "gold_block" : "yellow_concrete");
            }
        }
        ball(b, 0.5, t + 2.5, cz + 0.5, 2.2, "gold_block");
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 9; i++) for (int j = -1; j <= 1; j++) b.set(s * (2 + i), t + 1, cz + j + (int) Math.round(Math.sin(i * 0.8) * 1.4), "yellow_concrete"); // концы ленты
        // подарки поменьше рядом
        gift(b, 3, LOW, 101, 7, 6, "green_concrete", "yellow_concrete");
        gift(b, -6, LOW, 102, 6, 9, "white_concrete", "red_concrete");
        gift(b, 4, LOW, 134, 6, 5, "purple_concrete", "yellow_concrete");
        gift(b, -5, LOW, 133, 7, 8, "light_blue_concrete", "white_concrete");
        gift(b, 12, LOW, 135, 4, 3, "orange_concrete", "white_concrete");
        useBox(-8, 99, 17, 142);
        for (int[] q : new int[][] {{14, 9, 112}, {14, 9, 128}, {14, 16, 120}, {0, 9, 107}, {0, 9, 133}, {-13, 10, 113}, {-13, 10, 127}, {0, 26, 113}, {0, 26, 127}}) b.fill(q[0], LOW + q[1], q[2], "light[level=14]");
        useBox(-25, 109, -8, 131);
        bear(b, -19, ground(-15, 119), 120);
    }

    /** Плюшевый мишка сидит у подарка и смотрит на восток. */
    private static void bear(Brush b, int x, int y, int z) {
        ball(b, x + 0.5, y + 4, z + 0.5, 4.3, "brown_wool");
        ball(b, x + 3, y + 4, z + 0.5, 2.9, "white_terracotta");
        ball(b, x + 1, y + 10.4, z + 0.5, 3.5, "brown_wool");
        ball(b, x + 4, y + 9.6, z + 0.5, 1.7, "white_terracotta");
        b.set(x + 5, y + 10, z, "black_concrete");
        for (int s = -1; s <= 1; s += 2) {
            ball(b, x + 0.6, y + 13.4, z + 0.5 + s * 2.8, 1.5, "brown_wool");
            b.set(x + 4, y + 11, z + s * 2, "black_concrete");
            Plants.limb(b, x + 1, y + 6.6, z + 0.5 + s * 3.4, x + 5.4, y + 3.8, z + 0.5 + s * 5, 1.6, 1.4, "brown_wool");
            Plants.limb(b, x + 2, y + 1.6, z + 0.5 + s * 3, x + 7.4, y + 1.7, z + 0.5 + s * 4.2, 1.8, 1.7, "brown_wool");
            ball(b, x + 9, y + 2, z + 0.5 + s * 4.3, 1.2, "white_terracotta");
        }
        for (int i = -2; i <= 2; i++) b.set(x + 4, y + 7 + (Math.abs(i) == 2 ? 1 : Math.abs(i) == 1 ? 0 : 0), z + i, i == 0 ? "gold_block" : "red_wool");
    }

    // ---------- замёрзший водопад ----------

    /** Река стекает с горы между дворцами, замерзает на обрыве и лентой тянется к ёлке. */
    private void falls(Brush b) {
        for (int z = -44; z <= 95; z++) for (int x = 114; x < AXIS; x++) {
            double wide = (z < 14 ? 5.5 : z < 48 ? 4 : z < 63 ? 8.5 : 3.6) + 1.5 * rough.at(z / 7.0, 3), q = AXIS - x - 0.5;
            if (q > wide || far[cell(x, z)] < CURB + 1 || gap[cell(x, z)] < 2) continue;
            int c = cell(x, z), t = top[c], steep = 1;
            for (int[] n : new int[][] {{0, 1}, {-1, 0}}) if (cell(x + n[0], z + n[1]) >= 0) steep = Math.max(steep, t - top[cell(x + n[0], z + n[1])]);
            for (int k = 0; k <= steep; k++) b.set(x, t - k, z, FROZEN.at(x, (t - k) / 3, z / 2));
            b.set(x, t + 1, z, q > wide - 1.2 && hash(x, 0, z, 2051) < 0.6 ? "snow_block" : "air");
            used[c] = true;
        }
        for (int x = 120; x < AXIS; x++) for (int k = 0; k <= 5; k++) { // ледяные трубы: чем дальше от обрыва, тем короче
            double edge = Math.max(0, (AXIS - x - 0.5) - 6.5);
            int up = (int) Math.round(TOP + 0.6 - k * k * 0.42 - hash(x, 1, k, 2051) * (k == 0 ? 0 : 4.5) - edge * edge * 1.6);
            for (int y = MID + 1; y <= up; y++) {
                double r = hash(x, k, 2, 2051);
                b.set(x, y, 48 + k, hash(x, y / 3, k, 2052) < 0.05 ? "sea_lantern" : r < 0.42 ? "packed_ice" : r < 0.66 ? "blue_ice" : r < 0.86 ? "light_blue_stained_glass" : "snow_block");
            }
        }
        for (int x = GX + 29; x < AXIS; x++) for (int z = GZ - 2; z <= GZ + 2; z++) { // мостик от задних ворот к соседям
            double k = Math.max(0, Math.sin(Math.PI * (x + 0.5 - GX - 29) / (2.0 * (AXIS - GX - 29)))) * 2.4;
            int y = TOP + (int) Math.floor(k);
            boolean half = k - Math.floor(k) >= 0.5;
            b.set(x, y, z, "spruce_planks");
            b.set(x, y + 1, z, half ? "spruce_slab" : "air");
            if (Math.abs(z - GZ) == 2) {
                b.set(x, y + 1, z, half ? "spruce_planks" : "spruce_fence");
                if (half) b.set(x, y + 2, z, "spruce_fence");
                if (x % 4 == 1) b.set(x, y + (half ? 3 : 2), z, "lantern");
            }
        }
    }

    // ---------- деревня, каток, ярмарка ----------

    private static House.Look ginger(String candy, String wood, int salt) {
        return new House.Look("quartz_pillar", new Mix(salt, "packed_mud", 8, "brown_terracotta", 1.2, "terracotta", 1.6), "white_wool", candy + "_concrete", wood, wood, new Mix(salt + 1, candy + "_concrete", 1, "white_concrete", 1));
    }

    private static final House.Look[] GINGER = {ginger("red", "cherry", 2061), ginger("lime", "birch", 2063), ginger("light_blue", "cherry", 2065), ginger("pink", "birch", 2067), ginger("orange", "cherry", 2069), ginger("purple", "birch", 2071)};

    /** Пряничные домики с глазурью вместо снега вдоль нижней дороги. */
    private void village(Brush b) {
        int[][] row = {{-2, 93, 8, 8, 1}, {9, 92, 8, 9, 2}, {20, 93, 9, 8, 1}, {43, 93, 8, 8, 2}, {54, 92, 8, 9, 1}, {64, 93, 7, 8, 2}};
        for (int i = 0; i < row.length; i++) {
            int[] q = row[i];
            House o = house(b, GINGER[i], q[0], LOW, q[1], q[2], q[3], q[4], 0, 2080 + i).festive();
            if (i % 2 == 0) o.steep();
            o.build();
            useBox(q[0] - 2, q[1] - 2, q[0] + q[2] + 1, q[1] + q[3] + 2);
        }
        path(b, new double[][] {{-2, 105}, {24, 105.5}, {48, 105}, {72, 105.5}}, 1.9);
        path(b, new double[][] {{35, 104}, {35, 114}}, 1.6);
        fir(b, 35, LOW, 97, 15, true, 2091);
        gifts(b, 35, LOW, 97, 9, 5.5, 2092);
        use(35, 97, 7);
        snowman(b, 31, LOW, 89, 0, 1, "red");
        for (int x : new int[] {6, 17, 29, 41, 52, 62}) cane(b, x, LOW, 103, 1, 0);
    }

    /** Точка на снежинке радиуса r: прямые лучи с галочками и косые с веточками. */
    private static boolean flake(int x, int y, int r) {
        int a = Math.abs(x), b = Math.abs(y), hi = Math.max(a, b), lo = Math.min(a, b), d = (r + 1) / 2;
        if (lo == 0) return hi <= r;
        if (a == b) return a <= r * 0.72;
        if (lo <= Math.max(2, r / 4) && (hi - lo == r / 3 || hi - lo == r * 2 / 3) && hi <= r) return true;
        return lo == d && hi > d && hi <= d + 2;
    }

    /** Каток: лёд со снежинкой, бортик с фонарями, ёлка в середине. */
    private void rink(Brush b) {
        int cx = 83, cz = 98;
        for (int dz = -13; dz <= 13; dz++) for (int dx = -13; dx <= 13; dx++) {
            double q = Math.hypot(dx, dz);
            int c = cell(cx + dx, cz + dz);
            if (q > 12.3 || far[c] < CURB + 0.5 || gap[c] < 1) continue;
            used[c] = true;
            for (int k = 1; k <= 3; k++) b.set(cx + dx, LOW + k, cz + dz, "air");
            if (q <= 10.4) b.set(cx + dx, LOW, cz + dz, flake(dx, dz, 10) ? "blue_ice" : q > 9.4 ? "light_blue_concrete" : "packed_ice");
            else {
                b.set(cx + dx, LOW, cz + dz, "spruce_planks");
                if (q > 11.4 || dz > 9 && Math.abs(dx) < 3) continue;
                b.set(cx + dx, LOW + 1, cz + dz, "spruce_fence");
                if (Math.floorMod((int) Math.round(Math.atan2(dz, dx) * 10.9 / 1.0), 6) == 0) b.set(cx + dx, LOW + 2, cz + dz, "lantern");
            }
        }
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) if (Math.hypot(dx, dz) < 2.5) b.set(cx + dx, LOW + 1, cz + dz, "red_concrete_slab");
        fir(b, cx, LOW, cz, 11, true, 2095);
    }

    /** Лоток с полосатой крышей: прилавок смотрит на юг. */
    private static void stall(Brush b, String cloth, int salt) {
        for (int x = 0; x < 5; x++) for (int z = 0; z < 4; z++) {
            b.set(x, 0, z, "spruce_planks");
            for (int k = 1; k <= 5; k++) b.set(x, k, z, "air");
            String m = x % 2 == 0 ? cloth + "_wool" : "white_wool";
            b.set(x, z < 2 ? 5 : 4, z, z == 0 ? m : z == 1 ? m + "_slab" : z == 2 ? m : m + "_slab");
            if (z == 0) for (int k = 1; k <= 4; k++) b.set(x, k, z, k == 2 && x % 2 == 1 ? "spruce_shelf[facing=south]" : "spruce_planks");
        }
        for (int x = 0; x < 5; x += 4) for (int k = 1; k <= 3; k++) b.set(x, k, 3, k == 1 ? "stripped_spruce_log" : "spruce_fence");
        for (int x = 1; x < 4; x++) {
            b.set(x, 1, 3, "barrel[facing=south]");
            double r = hash(x, 1, 3, salt);
            b.set(x, 2, 3, r < 0.2 ? "cake" : r < 0.4 ? "red_candle[candles=3,lit=true]" : r < 0.55 ? "potted_spruce_sapling" : r < 0.7 ? "green_candle[candles=4,lit=true]" : r < 0.85 ? "decorated_pot[facing=south]" : "white_candle[candles=2,lit=true]");
        }
        b.set(2, 3, 2, "lantern[hanging=true]");
    }

    /** Ярмарка на средней террасе: два ряда лотков, гирлянды над улицей, карусель и кафе. */
    private void market(Brush b, String color) {
        String[] cloth = {"red", "green", "blue", "orange", "purple", "yellow", "cyan", "magenta"};
        for (int i = 0; i < 4; i++) {
            int x = 52 + i * 8;
            stall(b.shift(x, MID, 50), cloth[i], 2100 + i);
            stall(b.shift(x + 4, MID, 63).spin(2), cloth[4 + i], 2110 + i);
        }
        useBox(50, 48, 84, 65);
        path(b, new double[][] {{50, 56.5}, {88, 56.5}}, 2.6);
        path(b, new double[][] {{101, 57}, {117, 57}}, 1.8);
        for (int x = 51; x <= 83; x += 8) for (int z : new int[] {54, 59}) { // столбы и гирлянды поперёк улицы
            for (int k = 1; k <= 7; k++) b.set(x, MID + k, z, k == 1 ? "stripped_spruce_log" : "spruce_fence");
            b.set(x, MID + 8, z, "snow[layers=2]");
        }
        for (int x = 51; x <= 83; x += 8) for (int z = 55; z <= 58; z++) {
            b.set(x, MID + 7, z, "iron_chain[axis=z]");
            b.set(x, MID + 6, z, z % 2 == 0 ? "copper_lantern[hanging=true]" : "lantern[hanging=true]");
        }
        for (int x = 52; x < 83; x++) if ((x - 51) % 8 != 0) for (int z : new int[] {54, 59}) {
            b.set(x, MID + 7, z, "iron_chain[axis=x]");
            if (x % 2 == 0) b.set(x, MID + 6, z, new String[] {"lantern[hanging=true]", "soul_lantern[hanging=true]", "copper_lantern[hanging=true]"}[Math.floorMod(x / 2 + z, 3)]);
        }
        carousel(b, 94, MID, 57);
        house(b, House.CABIN, 104, MID, 50, 9, 8, 2, 1, 2120).festive().build();
        useBox(102, 48, 114, 59);
        use(94, 57, 8);
        fir(b, 117, MID, 62, 10, true, 2121);
        snowman(b, 47, MID, 58, 1, 0, color);
        use(47, 58, 4);
    }

    /** Карусель с белыми лошадками под полосатым шатром. */
    private static void carousel(Brush b, int cx, int y, int cz) {
        for (int dz = -8; dz <= 8; dz++) for (int dx = -8; dx <= 8; dx++) {
            double q = Math.hypot(dx, dz);
            int part = Math.floorMod((int) Math.floor((Math.atan2(dz, dx) / Math.PI + 1) * 8), 16);
            String m = part % 2 == 0 ? "red_concrete" : "white_concrete";
            if (q <= 7.3) {
                for (int k = 1; k <= 13; k++) b.set(cx + dx, y + k, cz + dz, "air");
                b.set(cx + dx, y + 1, cz + dz, q > 6.4 ? "smooth_quartz_slab" : q > 5.6 ? "gold_block" : part % 2 == 0 ? "light_blue_concrete" : "white_concrete");
            }
            for (int k = 0; k <= 4; k++) {
                double r = 7.4 - k * 1.75;
                if (q > r || q < r - 2.4) continue;
                b.set(cx + dx, y + 8 + k, cz + dz, m);
                if (k == 0 && q > r - 1) b.set(cx + dx, y + 7, cz + dz, part % 4 == 0 ? "ochre_froglight" : "yellow_concrete_slab[type=top]");
            }
            if (q < 1.6) for (int k = 2; k <= 9; k++) b.set(cx + dx, y + k, cz + dz, k % 3 == 0 ? "gold_block" : "white_concrete");
        }
        b.set(cx, y + 13, cz, "gold_block");
        b.set(cx, y + 14, cz, "end_rod");
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + 0.39;
            int x = (int) Math.round(cx + Math.cos(a) * 4.6), z = (int) Math.round(cz + Math.sin(a) * 4.6), up = i % 2;
            for (int k = 2; k <= 7; k++) b.set(x, y + k, z, "end_rod");
            int ux = (int) Math.round(-Math.sin(a)), uz = (int) Math.round(Math.cos(a));
            if (ux != 0 && uz != 0) uz = 0;
            b.set(x, y + 3 + up, z, "white_wool");
            b.set(x - ux, y + 3 + up, z - uz, "white_wool");
            b.set(x + ux, y + 4 + up, z + uz, "white_wool");
            b.set(x, y + 4 + up, z, new String[] {"red_carpet", "blue_carpet", "yellow_carpet", "green_carpet"}[i % 4]);
        }
    }

    /** Стеклянный шар на резной подставке, внутри домик, ёлки и снег. */
    private void globe(Brush b) {
        int cx = 34, y = 87, cz = 54;
        for (int dz = -11; dz <= 11; dz++) for (int dx = -11; dx <= 11; dx++) {
            double q = Math.hypot(dx, dz);
            if (q > 10.6) continue;
            use(cx + dx, cz + dz, 0.5);
            for (int k = 1; k <= 23; k++) b.set(cx + dx, y + k, cz + dz, "air");
            for (int k = 0; k <= 3; k++) if (q <= (k == 0 ? 10.4 : k == 1 ? 9.6 : 8.6)) b.set(cx + dx, y + k, cz + dz, k == 2 && q > 7.8 ? (dx + dz & 1) == 0 ? "gold_block" : "red_concrete" : k == 3 ? "snow_block" : "dark_oak_planks");
            for (int k = 3; k <= 23; k++) {
                double r = Math.hypot(q, k - 12.5);
                if (r > 10 || r <= 9.05) continue;
                double a = Math.atan2(dz, dx) / Math.PI * 6, off = Math.abs(a - Math.round(a)) * Math.PI / 6 * q; // стекло только полосами: иначе внутри ничего не видно
                if (k < 4) b.set(cx + dx, y + k, cz + dz, "gold_block");
                else if (off < 0.6 || k > 21) b.set(cx + dx, y + k, cz + dz, "white_stained_glass");
            }
            if (q < 8 && hash(dx, 1, dz, 2131) < 0.7) b.set(cx + dx, y + 4, cz + dz, "snow[layers=" + (1 + (int) (hash(dx, 2, dz, 2131) * 3 + q * 0.3)) + "]");
        }
        Brush q = b.shift(cx - 3, y + 3, cz - 3);
        for (int x = 0; x < 6; x++) for (int z = 0; z < 5; z++) for (int k = 1; k <= 3; k++) {
            boolean ex = x == 0 || x == 5, ez = z == 0 || z == 4;
            q.set(x, k, z, ex && ez ? "spruce_log" : ex || ez ? k == 2 && (x == 2 || x == 3 || z == 2) ? "yellow_stained_glass" : "spruce_planks" : k == 2 ? "shroomlight" : "air");
        }
        for (int k = 0; k <= 3; k++) for (int x = -1; x <= 6; x++) {
            if (k < 3) for (int s = 0; s < 2; s++) q.set(x, 4 + k, s == 0 ? -1 + k : 5 - k, "white_wool_stairs[facing=" + (s == 0 ? "south" : "north") + "]");
            else q.set(x, 6, 2, "white_wool");
        }
        for (int x = 0; x < 6; x += 5) for (int k = 4; k <= 5; k++) for (int z = k - 3; z <= 7 - k; z++) q.set(x, k, z, "spruce_planks");
        q.set(2, 1, 4, "spruce_door[facing=north,half=lower]");
        q.set(2, 2, 4, "spruce_door[facing=north,half=upper]");
        q.set(4, 6, 1, "bricks");
        q.set(4, 7, 1, "bricks");
        fir(b, cx + 5, y + 3, cz + 2, 7, true, 2132);
        fir(b, cx - 5, y + 3, cz + 1, 8, false, 2133);
        fir(b, cx + 1, y + 3, cz - 6, 7, false, 2134);
        b.set(cx - 1, y + 4, cz + 5, "snow_block");
        b.set(cx - 1, y + 5, cz + 5, "snow_block");
        b.set(cx - 1, y + 6, cz + 5, "black_concrete_slab");
    }

    // ---------- верхняя терраса ----------

    /** Мастерская Деда Мороза, склад подарков, сани с тройкой и поезд. */
    private void estate(Brush b, String color) {
        house(b, House.CABIN, 36, TOP, 3, 19, 11, 2, 0, 2141).festive().build();
        useBox(34, 1, 56, 16);
        House.Look barn = new House.Look("dark_oak_log", new Mix(2142, "red_terracotta", 6, "red_concrete", 1), "white_wool", "spruce", "spruce", "birch", House.COBBLE);
        house(b, barn, 62, TOP, 4, 11, 9, 1, 0, 2143).festive().steep().build();
        useBox(60, 2, 75, 15);
        gifts(b, 58, TOP, 11, 8, 4.5, 2144);
        gifts(b, 78, TOP, 8, 10, 5, 2145);
        use(78, 8, 6);
        for (int x = 6; x <= 84; x++) if (apart(x, 17, 0.5)) { // железная дорога
            for (int z = 16; z <= 18; z++) b.set(x, TOP, z, "gravel");
            b.set(x, TOP + 1, 17, "rail[shape=east_west]");
            for (int z = 15; z <= 19; z++) if (cell(x, z) >= 0) used[cell(x, z)] = true;
        }
        train(b, 30, TOP, 17, color);
        sleigh(b, 17, TOP, 8);
        useBox(3, 3, 31, 15);
        snowman(b, 30, TOP, 11, 0, 1, "green");
        fir(b, 80, TOP, 13, 12, true, 2146);
        use(80, 13, 4);
        // домики на склоне с огнями в окнах
        for (int[] q : new int[][] {{12, -22}, {52, -27}, {84, -20}, {-28, 14}, {-33, 62}, {104, -26}}) {
            int y = ground(q[0] + 3, q[1] + 6);
            house(b, House.CABIN, q[0], y, q[1], 7, 7, 1, 0, 2150 + q[0]).festive().build();
            useBox(q[0] - 2, q[1] - 2, q[0] + 8, q[1] + 10);
        }
    }

    /** Поезд: паровоз и четыре вагона с подарками, едет на восток. */
    private static void train(Brush b, int x, int y, int z, String color) {
        int e = x + 34;
        for (int i = 0; i < 9; i++) for (int s = -1; s <= 1; s++) b.set(e + i, y + 1, z + s, s == 0 ? "black_concrete" : i % 3 == 1 ? "polished_deepslate" : "blackstone_slab[type=top]");
        for (int i = 0; i < 6; i++) for (int k = 2; k <= 4; k++) for (int s = -1; s <= 1; s++) if (k != 4 || s == 0) b.set(e + 3 + i, y + k, z + s, k == 3 && i == 5 ? s == 0 ? "ochre_froglight" : "gold_block" : i == 2 || i == 5 ? "gold_block" : color + "_concrete");
        for (int i = 0; i < 3; i++) for (int k = 2; k <= 5; k++) for (int s = -1; s <= 1; s++) b.set(e + i, y + k, z + s, k == 5 ? "black_concrete" : k == 4 && i == 1 && s != 0 ? "yellow_stained_glass" : i == 1 && s == 0 ? "shroomlight" : color + "_concrete");
        for (int k = 5; k <= 7; k++) b.set(e + 7, y + k, z, k == 7 ? "campfire[lit=true]" : "black_concrete");
        b.set(e + 5, y + 5, z, "gold_block");
        for (int s = -1; s <= 1; s++) b.set(e + 9, y + 1, z + s, "red_concrete_stairs[facing=west]");
        String[][] load = {{"red_wool", "yellow_wool"}, {"lime_wool", "white_wool"}, {"light_blue_wool", "white_wool"}, {"orange_wool", "purple_wool"}};
        for (int v = 0; v < 4; v++) {
            int o = e - 8 - v * 8;
            for (int i = 0; i < 7; i++) for (int s = -1; s <= 1; s++) {
                b.set(o + i, y + 1, z + s, s == 0 ? "black_concrete" : i == 1 || i == 5 ? "polished_deepslate" : "blackstone_slab[type=top]");
                b.set(o + i, y + 2, z + s, i == 0 || i == 6 || s != 0 ? new String[] {"green_concrete", "yellow_concrete", "purple_concrete", "orange_concrete"}[v] : "spruce_planks");
                if (i > 0 && i < 6) b.set(o + i, y + 3, z + s, hash(o + i, 3, s, 2161) < 0.7 ? load[(i / 2 + v) % 4][Math.abs(s) % 2] : "air");
                if (i > 1 && i < 5 && s == 0) b.set(o + i, y + 4, z, load[(i + v) % 4][0]);
            }
            b.set(o + 7, y + 1, z, "iron_chain[axis=x]");
        }
    }

    /** Сани Деда Мороза и тройка белых коней, все смотрят на запад. */
    private static void sleigh(Brush b, int x, int y, int z) {
        for (int i = -1; i <= 8; i++) for (int s = -1; s <= 1; s += 2) b.set(x + i, y + 1 + (i == -1 ? 1 : 0), z + s * 2, "gold_block");
        for (int i = 0; i <= 7; i++) for (int s = -2; s <= 2; s++) {
            b.set(x + i, y + 2, z + s, "red_concrete");
            boolean wall = Math.abs(s) == 2 || i == 7 || i == 0;
            if (wall) b.set(x + i, y + 3, z + s, "red_concrete");
            if (wall && (i > 4 || i == 0)) b.set(x + i, y + 4, z + s, i == 0 ? "gold_block" : "red_concrete");
            if (i == 7) b.set(x + i, y + 5, z + s, "gold_block");
            if (i == 2 && Math.abs(s) < 2) b.set(x + i, y + 3, z + s, "white_wool");
            if (i == 3 && Math.abs(s) < 2) for (int k = 3; k <= 4; k++) b.set(x + i, y + k, z + s, "white_wool");
        }
        ball(b, x + 5.5, y + 5, z + 0.5, 1.9, "brown_wool");
        for (int i = 0; i < 6; i++) b.set(x + 4 + i % 3, y + 7 - i / 3, z - 1 + (int) (hash(i, 1, 1, 2171) * 3), PAPER[i % PAPER.length][0]);
        for (int s = -1; s <= 1; s++) horse(b, x - 8 - (s == 0 ? 2 : 0), y, z + s * 3);
        for (int i = 1; i <= 4; i++) for (int s = -1; s <= 1; s += 2) b.set(x - i, y + 3, z + s, "iron_chain[axis=x]");
    }

    /** Белый конь в два блока шириной, голова на запад. */
    private static void horse(Brush b, int x, int y, int z) {
        String[] side = {"..W....", "WWWG...", "WWWG...", "..WG...", "..WWRWWG", "..WWRWWG", "..W..W..", "..G..G.."}; // сверху вниз: уши, морда, шея, спина, ноги
        for (int k = 0; k < side.length; k++) for (int i = 0; i < side[k].length(); i++) for (int s = 0; s < 2; s++) {
            char c = side[k].charAt(i);
            if (c != '.') b.set(x - 2 + i, y + 8 - k, z - s, c == 'W' ? "white_concrete" : c == 'R' ? "red_wool" : "light_gray_wool");
        }
    }

    // ---------- озеро и ледяная горка ----------

    /** Ледяной городок на озере: арка, светящиеся снежинки, башня и лунки рыбаков. */
    private void lakeside(Brush b, String color) {
        int[][] star = {{28, 158, 7}, {57, 164, 9}, {88, 157, 7}};
        for (int[] q : star) { // снежинки стоят лицом к дороге
            int cy = LAKE + q[2] + 3;
            for (int dy = -q[2] - 1; dy <= q[2] + 1; dy++) for (int dx = -q[2] - 1; dx <= q[2] + 1; dx++) if (flake(dy, dx, q[2])) for (int k = 0; k < 2; k++) b.set(q[0] + dx, cy + dy, q[1] + k, (Math.abs(dx) + Math.abs(dy)) % 3 == 0 ? "sea_lantern" : k == 0 ? "light_blue_stained_glass" : "packed_ice");
            for (int dz = -2; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) for (int k = 1; k <= 3 - Math.max(Math.abs(dx) / 2, Math.abs(dz * 2 - 1) / 3); k++) b.set(q[0] + dx, LAKE + k, q[1] + dz, "snow_block");
        }
        for (int s = -1; s <= 1; s += 2) for (int k = 1; k <= 9; k++) for (int dz = 0; dz < 2; dz++) for (int dx = 0; dx < 2; dx++) b.set(44 + s * 5 + dx, LAKE + k, 144 + dz, k % 4 == 0 ? "sea_lantern" : "blue_ice");
        for (int dx = -5; dx <= 6; dx++) for (int dz = 0; dz < 2; dz++) for (int k = 0; k < 3; k++) if (k < 2 || dx % 2 == 0) b.set(44 + dx, LAKE + 10 + k + (Math.abs(dx * 2 - 1) < 7 ? 1 : 0), 144 + dz, k == 1 && dx % 3 == 0 ? "sea_lantern" : "packed_ice");
        useBox(38, 131, 52, 146);
        path(b, new double[][] {{45, 130}, {45, 143}}, 1.8);
        for (int[] q : new int[][] {{72, 160}, {40, 156}}) { // ледяные башенки
            int tall = q[0] == 72 ? 13 : 9;
            for (int k = 1; k <= tall; k++) for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) {
                double r = k == tall ? 3.4 : 2.7;
                if (Math.hypot(dx, dz) <= r && (Math.hypot(dx, dz) > r - 1.1 || k == tall)) b.set(q[0] + dx, LAKE + k, q[1] + dz, k % 5 == 3 && (dx == 0 || dz == 0) ? "yellow_stained_glass" : FROZEN.at(dx, k / 2, dz));
            }
            for (int k = 3; k < tall; k += 5) b.set(q[0], LAKE + k, q[1], "shroomlight");
            for (int k = 0; k < 7; k++) for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) if (Math.hypot(dx, dz) <= 3.2 * (1 - k / 7.0) + 0.3) b.set(q[0] + dx, LAKE + tall + 1 + k, q[1] + dz, color + "_concrete");
            b.set(q[0], LAKE + tall + 8, q[1], "gold_block");
        }
        for (int[] q : new int[][] {{18, 150}, {22, 153}, {17, 156}}) { // лунка, стул и удочка
            b.set(q[0], LAKE, q[1], "water");
            b.set(q[0] + 2, LAKE + 1, q[1], "spruce_stairs[facing=east]");
            b.set(q[0] + 1, LAKE + 1, q[1] + 1, "barrel[facing=up]");
            b.set(q[0] - 1, LAKE + 1, q[1] - 1, "lantern");
        }
        house(b, House.CABIN, 101, ground(104, 150), 146, 6, 6, 1, 1, 2181).festive().build();
        useBox(99, 144, 109, 154);
        for (int[] q : new int[][] {{30, 141}, {66, 141}, {92, 143}}) {
            int y = ground(q[0], q[1]);
            fir(b, q[0], y, q[1], 12, true, 2182 + q[0]);
            gifts(b, q[0], y, q[1], 6, 4.5, 2190 + q[0]);
            use(q[0], q[1], 5);
        }
        snowman(b, 80, ground(80, 138), 138, 0, -1, color);
        use(80, 138, 4);
    }

    /** Ледяная горка с западного холма вниз к деревне. */
    private void slide(Brush b) {
        double[][] p = {{-20, 50}, {-26, 62}, {-22, 74}, {-14, 82}, {-13, 92}, {-20, 100}, {-24, 108}, {-22, 116}};
        double from = Math.min(105, ground(-20, 50) + 7), to = LOW + 2;
        int n = 400;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n * (p.length - 1), f = t - Math.floor(t);
            int k = (int) Math.min(p.length - 2, Math.floor(t));
            if (i == n) f = 1;
            double[] a = p[Math.max(0, k - 1)], c = p[k], e = p[k + 1], g = p[Math.min(p.length - 1, k + 2)];
            double x = curve(a[0], c[0], e[0], g[0], f), z = curve(a[1], c[1], e[1], g[1], f), u = i / (double) n, y = mix(from, to, 1 - Math.pow(1 - u, 1.25));
            int iy = (int) Math.floor(y);
            for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) {
                int ix = (int) Math.floor(x + dx), iz = (int) Math.floor(z + dz), cc = cell(ix, iz);
                double q = Math.hypot(ix + 0.5 - x, iz + 0.5 - z);
                if (q > 2.7 || cc < 0) continue;
                used[cc] = true;
                if (q < 1.7) {
                    b.set(ix, iy, iz, "blue_ice");
                    for (int j = 1; j <= 3; j++) b.set(ix, iy + j, iz, "air");
                } else if (!b.get(ix, iy, iz).equals("blue_ice")) {
                    b.set(ix, iy, iz, "snow_block");
                    b.set(ix, iy + 1, iz, i / 12 % 2 == 0 ? "light_blue_concrete" : "white_concrete");
                }
                for (int j = iy - 1; j > iy - 16 && soft(b, ix, j, iz); j--) b.set(ix, j, iz, q < 1.7 ? "packed_ice" : "snow_block");
            }
        }
        // башенка, с которой съезжают
        int tx = -19, tz = 46, ty = (int) from;
        for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) {
            boolean post = Math.abs(dx) == 3 && Math.abs(dz) == 3, rim = Math.abs(dx) == 3 || Math.abs(dz) == 3;
            for (int y = ty; y > ty - 24 && (y == ty || soft(b, tx + dx, y, tz + dz)); y--) if (post || y == ty) b.set(tx + dx, y, tz + dz, post ? "spruce_log" : "spruce_planks");
            for (int k = 1; k <= 5; k++) b.set(tx + dx, ty + k, tz + dz, post ? "spruce_log" : k == 1 && rim && dz < 3 ? "spruce_fence" : "air");
            for (int k = 0; k <= 4; k++) if (Math.max(Math.abs(dx), Math.abs(dz)) <= 3.9 - k) b.set(tx + dx, ty + 6 + k, tz + dz, k % 2 == 0 ? "red_wool" : "white_wool");
            use(tx + dx, tz + dz, 1);
        }
        b.set(tx, ty + 5, tz, "lantern[hanging=true]");
    }

    private static double curve(double a, double b, double c, double d, double t) {
        return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    // ---------- фонари, лес, снег ----------

    /** Карамельные фонари по обе стороны дороги, крючком вдоль неё. */
    private void lamps(Brush b) {
        int side = 1;
        for (double s = 13; s < track.length - 6; s += 6.2) {
            side = -side;
            for (double d = 4.5; d < 6; d += 0.5) {
                double[] p = track.smooth(s, d * side), q = track.smooth(s + 2, d * side);
                int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]);
                boolean along = Math.abs(q[0] - p[0]) > Math.abs(q[1] - p[1]);
                int dx = along ? (int) Math.signum(q[0] - p[0]) : 0, dz = along ? 0 : (int) Math.signum(q[1] - p[1]);
                if (!apart(x, z, 0.9) || !apart(x + dx, z + dz, 0.6) || !apart(x + dx * 2, z + dz * 2, 0.6)) continue;
                cane(b, x, ground(x, z), z, dx, dz);
                use(x, z, 2.5);
                break;
            }
        }
    }

    private void forest(Brush b) {
        for (int z = Z0 + 4; z < Z0 + D - 4; z++) for (int x = X0 + 4; x < AXIS - 5; x++) {
            int c = cell(x, z);
            double r = hash(x, 1, z, 2201), wood = patch.fbm(x / 21.0, z / 21.0 + 60, 2);
            boolean wild = x < -4 || z < 0 || z > 134;
            if (r > (wild ? 0.085 + 0.09 * wood : 0.03) || !open(x, z, 3.4) || Math.abs(top[Math.min(w * D - 1, c + 1)] - top[c]) > 2) continue;
            if (z > 128 && x > 106 || x > 112 && z > 60 && z < 98) continue; // площадь и вид на водопад
            if (wild) Plants.spruce(b, x, top[c] + 1, z, 2202);
            else fir(b, x, top[c], z, 6 + (int) (hash(x, 2, z, 2201) * 4), hash(x, 3, z, 2201) < 0.4, 2203);
            use(x, z, wild ? 2.7 : 3);
        }
        for (int z = Z0 + 2; z < Z0 + D - 2; z++) for (int x = X0 + 2; x < AXIS - 2; x++) if (hash(x, 4, z, 2201) < 0.0035 && open(x, z, 1.6)) Plants.rock(b, x, ground(x, z), z, 1 + hash(x, 5, z, 2201), 2204);
    }

    /** Снегопад: всё, на что смотрит небо, присыпано. */
    private void frost(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (far[c] >= CURB && spotAt[c] == 0) frost(b, x, z);
        }
    }

    private void frost(Brush b, int x, int z) {
        int y = v.y0 + v.h - 2;
        while (y > v.y0 && b.get(x, y, z).equals("air")) y--;
        String n = Blocks.name(b.get(x, y, z));
        boolean leaf = n.endsWith("_leaves");
        if (!leaf && (!Blocks.solid(n) || n.startsWith("snow") || n.contains("ice") || n.contains("light") || n.contains("lamp") || n.contains("glass") || n.contains("wool") || n.contains("concrete") || n.contains("gold") || n.contains("fence") || n.contains("wall") || n.contains("bars") || n.equals("gravel"))) return;
        if (hash(x, 6, z, 2211) < (leaf ? 0.86 : 0.5)) b.set(x, y + 1, z, "snow[layers=" + (1 + (int) (hash(x, 7, z, 2211) * 2.3)) + "]");
    }

    // ---------- посередине: ёлка и площадь ----------

    private void middle() {
        plaza();
        tree();
        year(LocalDate.now().plusMonths(6).getYear());
        for (int z = TREE - 19; z <= TREE + 19; z++) for (int x = AXIS - 19; x < AXIS + 19; x++) frost(v, x, z);
        for (int t = 0; t < 2; t++) clear(brush(t), 20, 14);
    }

    /** Радиус ёлки на высоте k под углом a: девять ярусов, лапы чуть вразнобой. */
    private static double girth(double k, double a) {
        double u = Math.max(0, Math.min(1, (k - 4) / 58.0)), tier = 9.5 * Math.pow(u, 0.86), saw = 1 - (tier - Math.floor(tier));
        return (15.6 * Math.pow(1 - u, 0.96) * (0.74 + 0.34 * saw) + 0.6) * (1 + 0.05 * Math.cos(a * 9 + Math.floor(tier) * 1.9));
    }

    private void tree() {
        int y0 = LOW;
        double cx = AXIS, cz = TREE;
        for (int k = 1; k <= 9; k++) for (int z = TREE - 4; z < TREE + 4; z++) for (int x = AXIS - 4; x < AXIS + 4; x++) if (Math.hypot(x + 0.5 - cx, z + 0.5 - cz) < 3.4 - k * 0.09) v.set(x, y0 + k, z, "spruce_wood");
        for (int k = 4; k <= 62; k++) for (int z = TREE - 18; z < TREE + 18; z++) for (int x = AXIS - 18; x < AXIS + 18; x++) {
            double dx = x + 0.5 - cx, dz = z + 0.5 - cz, q = Math.hypot(dx, dz), r = girth(k, Math.atan2(dz, dx));
            if (q > r || q < r - 4.5 && k > 6) continue;
            if (q > r - 0.7 && hash(x, k, z, 2221) < 0.16) continue;
            v.set(x, y0 + k, z, q > r - 1.8 ? "spruce_leaves[persistent=true]" : "green_wool");
        }
        // две гирлянды навстречу друг другу
        for (int g = 0; g < 2; g++) {
            int n = 5200, step = 0;
            String last = "";
            for (int i = 0; i <= n; i++) {
                double t = i / (double) n, k = 5 + 54 * Math.pow(t, 0.88), a = (g == 0 ? 1 : -1) * t * Math.PI * 2 * (g == 0 ? 7 : 5) + g;
                double r = girth(k, a) - 0.2;
                int x = (int) Math.floor(cx + Math.cos(a) * r), y = y0 + (int) Math.floor(k), z = (int) Math.floor(cz + Math.sin(a) * r);
                String at = x + " " + y + " " + z;
                if (at.equals(last)) continue;
                last = at;
                step++;
                v.set(x, y, z, step % 4 == 0 ? BULBS[step / 4 % BULBS.length] : g == 0 ? "gold_block" : "spruce_leaves[persistent=true]");
            }
        }
        // шары под краями ярусов
        String[] paint = {"red", "blue", "yellow", "magenta", "light_blue", "orange", "white", "purple"};
        for (int i = 0; i < 74; i++) {
            double u = Math.pow(i / 74.0, 1.12), a = i * 2.39996, tier = Math.floor(9.5 * Math.pow(u, 0.86)) + 0.02, k = 4 + 58 * Math.pow(tier / 9.5, 1 / 0.86);
            if (k > 54) continue;
            double r = girth(k + 0.3, a) + 0.1, size = 1.75 - 0.75 * u;
            double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r, y = y0 + k - 0.4;
            ball(v, x, y, z, size, paint[i % paint.length] + "_concrete");
            v.set((int) Math.floor(x), (int) Math.floor(y + size + 0.2), (int) Math.floor(z), "gold_block");
            v.fill((int) Math.floor(x + Math.cos(a) * (size + 1)), (int) Math.floor(y), (int) Math.floor(z + Math.sin(a) * (size + 1)), "light[level=12]");
        }
        star(y0 + 67);
        for (int t = 0; t < 2; t++) { // подарки под ёлкой
            Brush b = brush(t);
            int[][] g = {{117, 124, 5, 4}, {111, 119, 4, 6}, {122, 128, 4, 3}, {113, 102, 5, 5}, {120, 95, 4, 4}, {126, 126, 3, 3}, {108, 112, 3, 3}};
            for (int i = 0; i < g.length; i++) gift(b, g[i][0], LOW, g[i][1], g[i][2], g[i][3], WRAP[i % 4][0], WRAP[i % 4][1]);
        }
    }

    /** Пятиконечная звезда на макушке, к середине толще. */
    private void star(int cy) {
        double out = 7, in = 3, s36 = Math.sin(Math.PI / 5), c36 = Math.cos(Math.PI / 5);
        for (int dy = -7; dy <= 7; dy++) for (int dx = -8; dx < 8; dx++) {
            double x = dx + 0.5, q = Math.hypot(x, dy), a = Math.atan2(x, dy), k = Math.PI * 2 / 5, f = Math.abs(a - k * Math.round(a / k));
            double edge = out * in * s36 / (Math.cos(f) * in * s36 - Math.sin(f) * (in * c36 - out));
            if (q > edge) continue;
            int deep = 1 + (int) Math.round(1.6 * (1 - q / out));
            for (int dz = -deep; dz < deep; dz++) v.set(AXIS + dx, cy + dy, TREE + dz, q > edge - 1.1 ? "gold_block" : "ochre_froglight");
        }
    }

    private void plaza() {
        for (int z = PLAZA - 15; z <= PLAZA + 15; z++) for (int x = AXIS - 15; x < AXIS + 15; x++) {
            double dx = x + 0.5 - AXIS, dz = z - PLAZA, q = Math.hypot(dx, dz);
            if (q > 13.6) continue;
            int part = Math.floorMod((int) Math.floor((Math.atan2(dz, dx) / Math.PI + 1) * 24), 2);
            v.set(x, LOW, z, q > 12.4 ? part == 0 ? "red_concrete" : "white_concrete" : flake(z - PLAZA, x < AXIS ? x + 1 - AXIS : x - AXIS, 11) ? "light_blue_concrete" : (x + z & 1) == 0 ? "smooth_quartz" : "calcite");
        }
        for (int z = 131; z < PLAZA - 13; z++) for (int x = AXIS - 3; x < AXIS + 3; x++) v.set(x, LOW, z, PATH.at(x, 1, z));
        for (int t = 0; t < 2; t++) {
            Brush b = brush(t);
            stall(b.shift(115, LOW, 163).spin(3), t == 0 ? "blue" : "red", 2231);
            stall(b.shift(116, LOW, 152).spin(3), "green", 2232);
            for (int i = 0; i < 5; i++) { // карамельные фонари и скамейки по кругу
                double a = Math.PI * (0.5 + (i + 0.5) / 5);
                int x = (int) Math.floor(AXIS + Math.cos(a) * 14.6), z = (int) Math.floor(PLAZA + Math.sin(a) * 14.6);
                if (i == 1 || i == 3) cane(b, x, LOW, z, 0, i < 2 ? -1 : 1);
            }
            for (int[] q : new int[][] {{124, 170}, {121, 168}}) b.set(q[0], LOW + 1, q[1], "spruce_stairs[facing=south]");
            fir(b, 113, LOW, 141, 12, true, 2233);
            gifts(b, 113, LOW, 141, 7, 4.6, 2234);
            snowman(b, 122, LOW, 175, 0, -1, t == 0 ? "blue" : "red");
        }
        for (int s = -1; s <= 1; s++) for (int k = -1; k <= 1; k++) v.set(AXIS - 1 + s, LOW, PLAZA + 11 + k, "stone_bricks"); // костёр
        v.set(AXIS - 1, LOW + 1, PLAZA + 11, "campfire[lit=true]");
    }

    private static final String[] DIGITS = {"01110100011001110101110011000101110", "00100011000010000100001000010001110", "01110100010000100010001000100011111", "11111000100010000010000011000101110", "00010001100101010010111110001000010",
        "11111100001111000001000011000101110", "00110010001000011110100011000101110", "11111000010001000100010000100001000", "01110100011000101110100011000101110", "01110100011000101111000010001001100"};

    /** Светящийся год перед ёлкой, читается с площади. */
    private void year(int year) {
        String t = Integer.toString(year);
        int n = t.length() * 6 + 3, x0 = AXIS - n / 2, y0 = LOW + 10, z = 134;
        for (int x = 0; x < n; x++) for (int k = 1; k <= 11; k++) { // щит в золотой раме
            boolean rim = x == 0 || x == n - 1 || k == 1 || k == 11;
            v.set(x0 + x, LOW + k, z - 1, rim ? "gold_block" : "red_concrete");
            if (rim && (x + k) % 3 == 0) v.set(x0 + x, LOW + k, z, "ochre_froglight");
        }
        for (int i = 0; i < t.length(); i++) for (int k = 0; k < 35; k++) if (DIGITS[t.charAt(i) - '0'].charAt(k) == '1') v.set(x0 + 2 + i * 6 + k % 5, y0 - 1 - k / 5, z, "pearlescent_froglight");
    }
}
