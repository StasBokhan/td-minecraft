package td.map;

import static td.map.Noise.hash;
import static td.map.Noise.mix;
import static td.map.Noise.smooth;

import java.util.List;
import td.core.Track;

/**
 * Карта «Средневековье»: два королевства на берегах пролива. Мобы выходят из пещеры под спящим драконом,
 * дорога обходит кругом город за стеной и приходит к замку. На юге гавань, на севере лес, на западе поля.
 */
public final class Medieval extends Realm {
    /** Ось симметрии, уровень моря, высота города и замкового двора, ворота замка. */
    private static final int AXIS = 130, SEA = 62, TOWN = 70, YARD = 74, GX = 58, GZ = 81;
    private static final int X0 = -48, Z0 = -56, D = 232;

    /** Осевая линия дороги от портала до ворот. */
    private static final double[][] LINE = {
        {7.5, 109.5}, {7.6, 97.9}, {6.7, 86.4}, {8.1, 74.8}, {7.8, 63.2}, {6.7, 51.6}, {7.8, 40.1}, {7.5, 28.5}, {8.72, 22.38}, {12.19, 17.19}, {17.38, 13.72},
        {23.5, 12.5}, {34.7, 12.7}, {45.8, 11.6}, {57, 13.2}, {68.2, 12.8}, {79.3, 12}, {90.5, 12.5}, {96.62, 13.72}, {101.81, 17.19}, {105.28, 22.38}, {106.5, 28.5},
        {106.3, 39.2}, {107.3, 49.9}, {105.9, 60.6}, {106.3, 71.3}, {106.5, 82}, {105.4, 87.55}, {102.25, 92.25}, {97.55, 95.4}, {92, 96.5}, {82.5, 96.5}, {73, 96.5},
        {67.45, 95.4}, {62.75, 92.25}, {59.6, 87.55}, {58.5, 82},
    };
    /** Клетки: угол и сторона, по порядку от портала к замку. */
    private static final int[][] SPOTS = {
        {12, 100, 3}, {0, 99, 3}, {12, 90, 5}, {-1, 91, 3}, {11, 84, 3}, {-1, 80, 3}, {13, 75, 3}, {-2, 69, 5}, {13, 65, 3}, {0, 63, 3}, {-1, 54, 3}, {12, 48, 5},
        {0, 43, 3}, {12, 42, 3}, {0, 35, 3}, {12, 32, 3}, {0, 24, 3}, {13, 24, 3}, {-1, 16, 5}, {7, 10, 3}, {18, 18, 3}, {19, 5, 3}, {26, 17, 5}, {29, 5, 3},
        {34, 17, 3}, {43, 16, 3}, {42, 2, 5}, {50, 5, 3}, {51, 17, 3}, {58, 6, 3}, {65, 18, 5}, {67, 5, 3}, {73, 17, 3}, {77, 4, 3}, {82, 17, 3}, {85, 2, 5},
        {90, 17, 3}, {93, 5, 3}, {105, 11, 3}, {96, 24, 5}, {111, 23, 3}, {99, 32, 3}, {111, 34, 3}, {112, 40, 5}, {99, 43, 3}, {112, 48, 3}, {99, 50, 3}, {111, 58, 3},
        {96, 59, 5}, {111, 66, 3}, {98, 67, 3}, {99, 76, 3}, {111, 80, 5}, {110, 88, 3}, {93, 85, 5}, {101, 99, 3}, {89, 101, 3}, {87, 89, 3}, {78, 89, 3}, {73, 101, 5},
    };

    public static final Track TRACK = Track.of("medieval", "Средневековье", LINE, SPOTS);

    private final Noise big = new Noise(905), rough = new Noise(931), patch = new Noise(917);
    /** Высота земли, расстояние от воды вглубь берега (в море отрицательное), насколько поднята гора. */
    private final float[] h = new float[w * D], shore = new float[w * D], rise = new float[w * D];
    private final short[] top = new short[w * D];

    private Medieval() {
        super("medieval", "Средневековье", "Два королевства у пролива: дракон над пещерой, город за стеной, собор, поля и гавань с кораблями", "dragon_head", TRACK, AXIS, X0, 48, Z0, 114, D);
        floor = 50;
        south = 195;
        north = -75;
        ceiling = 235;
        time = 10400;
        look = new Point(GX - 4, YARD + 31, GZ + 9, 82, 29);
        rest = new Point(AXIS, SEA + 10, 160, 180, 0);
        sky = new Point(GX + 0.5, YARD + 34, GZ - 16, 0, 0);
        guards = new Point[] {new Point(GX - 2.5, YARD + 16, GZ - 0.6, 0, 10), new Point(GX + 3.5, YARD + 16, GZ - 0.6, 0, 10)};
        terrain();
    }

    public static Medieval build() {
        Medieval m = new Medieval();
        for (int team = 0; team < 2; team++) m.lane(m.brush(team), team == 0 ? "blue" : "red");
        m.middle();
        m.v.connect();
        return m;
    }

    @Override
    public String biome(int x, int z) {
        return "td:medieval";
    }

    @Override
    public List<String> biomes() {
        return List.of("td:medieval");
    }

    /** До горизонта море. */
    @Override
    public void beyond(int x, int z, Column c) {
        c.fill(48, 53, "sand");
        c.fill(54, SEA, "water");
    }

    @Override
    public double roadY(double s) {
        return 66 + 2 * smooth((s - 70) / 60) + 6 * smooth((s - 225) / 75);
    }

    @Override
    public int spotY(int spot) {
        Track.Spot s = track.spots.get(spot);
        return (int) Math.round(roadY(track.nearest(s.cx(), s.cy())[0]));
    }

    // ---------- земля ----------

    /** Мягкий минимум: берега сходятся без углов. */
    private static double melt(double a, double b) {
        double k = 10, t = Math.max(0, k - Math.abs(a - b)) / k;
        return Math.min(a, b) - t * t * k / 4;
    }

    private static boolean castle(int x, int z) {
        return x >= 43 && x <= 73 && z >= 53 && z <= 81;
    }

    private static boolean town(int x, int z) {
        return x >= 20 && x <= 94 && z >= 24 && z <= 74 && !castle(x, z);
    }

    private static boolean quay(int x, int z) {
        return x >= 43 && x <= 97 && z >= 110 && z <= 117;
    }

    private void terrain() {
        boolean[] fix = new boolean[w * D];
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            double n = big.fbm(x / 23.0, z / 23.0, 3) * 8, south = mix(mix(170, 118, smooth((x - 30) / 12.0)), 126, smooth((x - 98) / 6.0));
            double q = melt(melt(x + 42 + n, z + 49 + n), melt(119.6 - x + n * 0.18, south - z + n * (x < 36 ? 0.7 : 0.1)));
            q = Math.max(q, Math.max(Math.min(6, 11 - far[c]), Math.min(4, 3.5 - gap[c]))); // у дороги всегда суша
            if (quay(x, z)) q = 6;
            shore[c] = (float) q;
            fix[c] = true;
            if (far[c] < CURB + 1) h[c] = (float) roadY(along[c]);
            else if (gap[c] < 1.6) h[c] = spotY(close[c]);
            else if (castle(x, z)) h[c] = YARD;
            else if (town(x, z)) h[c] = TOWN;
            else if (quay(x, z)) h[c] = SEA + 2;
            else if (q <= 0) h[c] = (float) (SEA - 1 - Math.min(7, -q * 0.5));
            else if (q < 1.3) h[c] = SEA + 0.8f;
            else {
                h[c] = SEA + 4;
                fix[c] = false;
            }
        }
        relax(h, fix, 260);
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (shore[c] > 0) {
                boolean flat = town(x, z) || castle(x, z) || quay(x, z);
                double free = flat ? 0 : smooth((far[c] - 7) / 11) * smooth((gap[c] - 2.5) / 7) * smooth((shore[c] - 1.5) / 8);
                if (x > 12 && x < 100 && z > 14 && z < 84) free = 0; // внутри кольца дороги ровно
                double hills = Math.max(0, big.fbm(x / 26.0 + 40, z / 26.0, 3) + 0.3);
                h[c] += free * (2.6 * hills + 17 * hills * smooth((-4 - z) / 16.0) + 7 * (1 - smooth(Math.hypot(x + 25, z - 44) / 17)));
                double r = Math.hypot((x - 4) / 1.2, z - 134) / 30 + rough.fbm(x / 10.0, z / 10.0, 2) * 0.16;
                if (r < 1) { // гора дракона: над пещерой отвесная скала, наверху площадка
                    double peak = (37 * smooth((1 - r) / 0.56) + 3 * Math.max(0, rough.at(x / 4.0, z / 4.0 + 7))) * smooth((far[c] - 3.2) / 4) * smooth(shore[c] / 5);
                    rise[c] = (float) Math.max(0, peak);
                    h[c] += rise[c];
                }
            }
            top[c] = (short) Math.round(h[c]);
        }
    }

    private int ground(int x, int z) {
        int c = cell(x, z);
        return c < 0 ? SEA : top[c];
    }

    private static final Mix ROCK = new Mix(941, "stone", 6, "andesite", 4, "tuff", 2, "cobblestone", 1.2), DARK = new Mix(942, "blackstone", 4, "basalt", 3, "deepslate", 3, "tuff", 2), SOIL = new Mix(943, "dirt", 6, "coarse_dirt", 1),
        BED = new Mix(944, "sand", 5, "gravel", 3, "clay", 1), BEACH = new Mix(945, "sand", 8, "gravel", 1), COBBLES = new Mix(946, "cobblestone", 5, "stone", 3, "andesite", 3, "gravel", 1.6, "stone_bricks", 1.4),
        LANE = new Mix(947, "dirt_path", 14, "gravel", 1, "coarse_dirt", 0.8, "packed_mud", 0.6), VERGE = new Mix(948, "cobblestone", 3, "mossy_cobblestone", 3, "andesite", 2, "stone", 1);

    private void land(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z), t = top[c], steep = 0;
            for (int[] n : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int e = cell(x + n[0], z + n[1]);
                if (e >= 0) steep = Math.max(steep, t - top[e]);
            }
            double a = patch.fbm(x / 9.0, z / 9.0, 2), cave = Math.hypot(x - 7.5, z - 113);
            boolean rock = steep >= 3 || rise[c] > 3 + a * 3, scorched = rise[c] > 2 && cave < 13 + a * 5;
            for (int y = 48; y <= t; y++) {
                int depth = t - y;
                String m;
                if (scorched && depth < 14) m = Math.abs(rough.at(x / 4.0 + y * 0.2, z / 4.0)) < 0.05 ? "magma_block" : DARK.at(x / 2, y / 2, z / 2);
                else if (t < SEA) m = depth < 3 ? BED.at(x / 2, 0, z / 2) : "stone";
                else if (rock) m = depth == 0 && steep < 2 && a > -0.1 ? "grass_block" : rough.at(x / 5.0 + y * 0.31, z / 5.0 - y * 0.23) > 0.42 ? "mossy_cobblestone" : ROCK.at(Math.floorDiv(x, 2), Math.floorDiv(y, 2), Math.floorDiv(z, 2));
                else if (t <= SEA + 1 && shore[c] < 5 + a * 4) m = depth < 3 ? BEACH.at(x, 0, z) : "stone";
                else m = depth == 0 ? a > 0.42 && z < 0 ? "podzol" : "grass_block" : depth < 3 ? SOIL.at(x, y, z) : "stone";
                b.set(x, y, z, m);
            }
            for (int y = t + 1; y <= SEA; y++) b.set(x, y, z, "water");
        }
    }

    // ---------- половина карты ----------

    private void lane(Brush b, String color) {
        land(b);
        cave(b);
        pave(b, LANE, VERGE, "cobblestone_slab", "cobblestone_slab");
        for (int i = 0; i < track.spots.size(); i++) pad(b, track.spots.get(i), spotY(i), "chiseled_stone_bricks", "stone_bricks", "stone_bricks", "polished_andesite");
        unuse();
        useBox(20, 22, 95, 83);
        useBox(42, 106, 98, 126);
        new Castle(b.shift(GX, YARD, GZ).spin(3), color, Castle.LIME).build();
        town(b, color);
        harbour(b, color);
        farms(b, color);
        trail(b, new double[][] {{107, 63.5}, {115, 63.5}}, 2.6);
        trail(b, new double[][] {{58, 99}, {56, 104}, {60, 111}}, 1.7);
        trail(b, new double[][] {{9, 61}, {21, 61}}, 1.7);
        trail(b, new double[][] {{93, 47}, {105, 47}}, 1.7);
        forest(b);
        lamps(b, color);
        meadow(b);
        clear(b, 20, 14);
        dragon(b);
    }

    /** Тропа от точки к точке по земле, как она есть. */
    private void trail(Brush b, double[][] p, double r) {
        for (int i = 0; i + 1 < p.length; i++) for (double t = 0, n = Math.hypot(p[i + 1][0] - p[i][0], p[i + 1][1] - p[i][1]); t <= n; t += 0.5) {
            double px = mix(p[i][0], p[i + 1][0], t / n), pz = mix(p[i][1], p[i + 1][1], t / n);
            for (int z = (int) (pz - r - 1); z <= pz + r + 1; z++) for (int x = (int) Math.floor(px - r - 1); x <= px + r + 1; x++) {
                int c = cell(x, z);
                if (c < 0 || far[c] < CURB || gap[c] < 0.5 || shore[c] < 0.5 || Math.hypot(x + 0.5 - px, z + 0.5 - pz) > r + hash(x, 0, z, 951) * 0.6) continue;
                String g = Blocks.name(b.get(x, top[c], z));
                if (g.equals("grass_block") || g.equals("sand") || g.equals("podzol")) b.set(x, top[c], z, LANE.at(x, 1, z));
                used[c] = true;
            }
        }
    }

    // ---------- дракон и его пещера ----------

    private void cave(Brush b) {
        for (int z = 111; z <= 130; z++) for (int y = 66; y <= 78; y++) for (int x = -1; x <= 16; x++) {
            double deep = z - 111, rx = 4.9 + Math.sin(deep * 0.5) * 0.8 + (deep > 6 ? 1.6 : 0), ry = 8.6 - deep * 0.13, q = Math.pow((x + 0.5 - 7.5) / rx, 2) + Math.pow((y - 66.5) / ry, 2);
            if (y == 66) {
                if (q < 1.2 && z > 111) b.set(x, y, z, DARK.at(x, y, z));
            } else if (q < 1 && z < 129) b.set(x, y, z, "air");
            else if (q < 1.7 && !b.get(x, y, z).equals("air")) b.set(x, y, z, Math.abs(rough.at(x / 3.0 + y * 0.4, z / 3.0)) < 0.09 ? "magma_block" : DARK.at(x, y, z));
        }
        // портал в раме из обсидиана
        for (int x = 4; x <= 10; x++) for (int y = 67; y <= 73; y++) {
            boolean frame = x == 4 || x == 10 || y == 73;
            b.set(x, y, 112, frame ? hash(x, y, 0, 961) < 0.35 ? "crying_obsidian" : "obsidian" : "nether_portal[axis=x]");
        }
        for (int x = 0; x <= 15; x++) for (int z = 111; z <= 125; z++) { // зубья над входом
            int y = 66;
            while (y < 80 && b.get(x, y + 1, z).equals("air")) y++;
            if (y > 71 && y < 79 && hash(x, 1, z, 962) < 0.4) {
                b.set(x, y, z, "pointed_dripstone[thickness=" + (hash(x, 2, z, 962) < 0.5 ? "frustum" : "tip") + ",vertical_direction=down]");
                if (b.get(x, y, z).contains("frustum")) b.fill(x, y - 1, z, "pointed_dripstone[thickness=tip,vertical_direction=down]");
            }
        }
        // сокровища в глубине
        for (int z = 116; z <= 127; z++) for (int x = 0; x <= 15; x++) {
            double q = Math.hypot((x - 7.5) / 5.5, (z - 122.5) / 5);
            int n = (int) Math.round((1 - q) * 3.4 + hash(x, 3, z, 963));
            for (int k = 1; k <= n; k++) if (b.get(x, 66 + k, z).equals("air")) b.set(x, 66 + k, z, hash(x, k, z, 964) < 0.12 ? "raw_gold_block" : hash(x, k, z, 965) < 0.05 ? "emerald_block" : "gold_block");
        }
        b.fill(4, 68, 117, "chest[facing=north]");
        for (int[] q : new int[][] {{2, 116}, {13, 116}}) {
            b.set(q[0], 67, q[1], "polished_blackstone");
            b.set(q[0], 68, q[1], "lantern");
        }
        for (int s = -1; s <= 1; s += 2) { // жаровни у входа
            int x = 7 + s * 6, y = ground(x, 108);
            for (int k = 1; k <= 2; k++) b.set(x, y + k, 108, "polished_blackstone_brick_wall");
            b.set(x, y + 3, 108, "campfire[lit=true]");
        }
    }

    private static final Mix SCALE = new Mix(971, "red_nether_bricks", 5, "nether_wart_block", 3, "crimson_hyphae", 1.6), BELLY = new Mix(972, "orange_terracotta", 4, "red_terracotta", 2, "yellow_terracotta", 0.8);

    /** Красный дракон лежит на вершине, свесив голову над входом в пещеру. */
    private void dragon(Brush b) {
        double[][] p = { // от кончика хвоста до головы: x, y, z, толщина
            {35, 73, 146, 0.4}, {30, 78, 153, 0.9}, {21, 88, 157, 1.5}, {11, 100, 152, 2.3}, {6, 109, 144, 3.6}, {3, 112.5, 135, 4.7}, {2, 114.5, 127, 4.3}, {2, 118.5, 120, 2.9}, {4, 122.5, 114, 2.3}, {7, 121.5, 107, 2.1}, {8, 116.5, 102, 2}};
        int spike = 0;
        for (int i = 0; i + 1 < p.length; i++) for (double t = 0; t < 1; t += 0.05) {
            double[] q = new double[4];
            for (int k = 0; k < 4; k++) { // плавная кривая через точки
                double a = p[Math.max(0, i - 1)][k], c = p[i][k], e = p[i + 1][k], f = p[Math.min(p.length - 1, i + 2)][k];
                q[k] = 0.5 * (2 * c + (e - a) * t + (2 * a - 5 * c + 4 * e - f) * t * t + (3 * c - a - 3 * e + f) * t * t * t);
            }
            double r = Math.max(0.7, q[3]);
            for (int y = (int) Math.floor(q[1] - r); y <= q[1] + r; y++) for (int z = (int) Math.floor(q[2] - r); z <= q[2] + r; z++) for (int x = (int) Math.floor(q[0] - r); x <= q[0] + r; x++)
                if (Math.hypot(Math.hypot(x + 0.5 - q[0], y + 0.5 - q[1]), z + 0.5 - q[2]) <= r) b.set(x, y, z, y + 0.5 < q[1] - r * 0.45 ? BELLY.at(x, y, z) : SCALE.at(x / 2, y / 2, z / 2));
            if (++spike % 9 == 0) for (int k = 0; k <= (r > 2 ? 2 : 1); k++) b.set((int) Math.floor(q[0]), (int) Math.floor(q[1] + r + k), (int) Math.floor(q[2]), k == 0 ? "black_concrete" : "polished_blackstone_wall");
        }
        // лапы с когтями
        for (double[] q : new double[][] {{-2, 111, 127, -7, 107, 123, -8, 101, 119}, {6, 111, 127, 11, 107, 123, 12, 101, 118}, {-1, 110, 138, -8, 108, 137, -10, 101, 133}, {9, 110, 139, 15, 108, 137, 17, 100, 133}}) {
            Plants.limb(b, q[0], q[1], q[2], q[3], q[4], q[5], 2.4, 1.6, "red_nether_bricks");
            Plants.limb(b, q[3], q[4], q[5], q[6], q[7], q[8], 1.5, 1.1, "red_nether_bricks");
            for (int k = -1; k <= 1; k++) b.set((int) Math.floor(q[6] + k * 1.6), (int) q[7] - 1, (int) Math.floor(q[8]) - 2, "bone_block");
        }
        // крылья: кости и перепонка
        for (int s = -1; s <= 1; s += 2) {
            double[] sh = {2 + s * 3, 116, 126}, el = {2 + s * 15, 128, 132}, wr = {2 + s * 25, 135, 127}, body = {3 + s * 4, 112, 141};
            double[][] tip = {{2 + s * 41, 131, 133}, {2 + s * 39, 122, 145}, {2 + s * 29, 116, 152}, {2 + s * 16, 113, 151}};
            web(b, wr, tip[0], tip[1]);
            web(b, wr, tip[1], tip[2]);
            web(b, wr, tip[2], el);
            web(b, el, tip[2], tip[3]);
            web(b, el, tip[3], body);
            web(b, el, body, sh);
            bone(b, sh, el, 1.5, 1.1);
            bone(b, el, wr, 1.1, 0.8);
            for (double[] f : tip) bone(b, f == tip[3] ? el : wr, f, 0.7, 0.4);
            b.set((int) Math.floor(wr[0]), (int) wr[1] + 1, (int) wr[2], "bone_block");
            b.set((int) Math.floor(wr[0]), (int) wr[1] + 2, (int) wr[2], "end_rod");
        }
        head(b, 8, 114, 98);
    }

    private static void bone(Brush b, double[] a, double[] c, double r0, double r1) {
        Plants.limb(b, a[0], a[1], a[2], c[0], c[1], c[2], r0, r1, "crimson_hyphae");
    }

    /** Перепонка: треугольник между тремя точками. */
    private static void web(Brush b, double[] a, double[] c, double[] e) {
        double n = Math.max(Math.hypot(Math.hypot(c[0] - a[0], c[1] - a[1]), c[2] - a[2]), Math.hypot(Math.hypot(e[0] - a[0], e[1] - a[1]), e[2] - a[2])) * 1.7;
        for (int i = 0; i <= n; i++) for (int j = 0; i + j <= n; j++) {
            double u = i / n, w = j / n, sag = 6 * u * w * (1 - u - w) * 4; // между костями провисает
            int x = (int) Math.floor(a[0] + (c[0] - a[0]) * u + (e[0] - a[0]) * w), y = (int) Math.floor(a[1] + (c[1] - a[1]) * u + (e[1] - a[1]) * w - sag), z = (int) Math.floor(a[2] + (c[2] - a[2]) * u + (e[2] - a[2]) * w);
            b.set(x, y, z, hash(x / 2, y / 2, z / 2, 973) < 0.3 ? "red_terracotta" : "red_wool");
        }
    }

    /** Голова смотрит на север и вниз, пасть приоткрыта, внутри жар. */
    private void head(Brush b, int x, int y, int z) {
        for (int dz = -4; dz <= 4; dz++) for (int dy = -3; dy <= 3; dy++) for (int dx = -3; dx <= 3; dx++)
            if (Math.pow(dx / 3.0, 2) + Math.pow(dy / 2.6, 2) + Math.pow(dz / 3.8, 2) <= 1) b.set(x + dx, y + dy, z + dz, dy < -1 ? BELLY.at(x + dx, dy, z + dz) : SCALE.at((x + dx) / 2, (y + dy) / 2, dz / 2));
        for (int i = 1; i <= 6; i++) { // морда: верхняя челюсть прямо, нижняя вниз
            int half = i < 5 ? 2 : 1, dz = -2 - i, up = y - i / 4;
            for (int dx = -half; dx <= half; dx++) {
                b.set(x + dx, up, z + dz, "red_nether_bricks");
                if (i < 5 || Math.abs(dx) == half) b.set(x + dx, up + 1, z + dz, i < 6 ? "red_nether_bricks" : "air");
                int low = y - 2 - i / 2;
                b.set(x + dx, low, z + dz, "nether_wart_block");
                if (Math.abs(dx) == half && i > 1) {
                    b.set(x + dx, up - 1, z + dz, i % 2 == 0 ? "bone_block" : "air");
                    b.set(x + dx, low + 1, z + dz, i % 2 == 1 ? "bone_block" : "air");
                }
            }
            if (i < 3) b.set(x, y - 1, z + dz, "shroomlight");
            else b.set(x, y - 2 - i / 2 + 1, z + dz, i < 6 ? "red_carpet" : "air");
        }
        for (int s = -1; s <= 1; s += 2) {
            b.set(x + s * 2, y + 1, z - 3, "ochre_froglight");
            b.set(x + s * 3, y + 1, z - 2, "black_concrete");
            b.set(x + s, y + 2, z - 3, "black_concrete");
            b.set(x + s, y + 1, z - 8, "black_concrete");
            Plants.limb(b, x + 0.5 + s * 1.8, y + 2.5, z + 1, x + 0.5 + s * 3.6, y + 5.5, z + 6, 0.9, 0.6, "bone_block");
            Plants.limb(b, x + 0.5 + s * 3.6, y + 5.5, z + 6, x + 0.5 + s * 4.2, y + 9, z + 9, 0.6, 0.4, "bone_block");
            Plants.limb(b, x + 0.5 + s * 2.6, y, z + 2, x + 0.5 + s * 5.5, y + 0.5, z + 5.5, 0.7, 0.4, "red_nether_bricks");
        }
    }

    // ---------- город ----------

    private void town(Brush b, String color) {
        for (int z = 26; z <= 72; z++) for (int x = 22; x <= 92; x++) if (town(x, z)) { // мостовые, а между ними дворы
            boolean street = z >= 45 && z <= 48 || x >= 31 && x <= 33 && z >= 28 || x >= 82 && x <= 84 && z >= 28 || x >= 44 && x <= 72 && z >= 44 || z >= 60 && z <= 62 && x < 32;
            b.set(x, TOWN, z, street ? COBBLES.at(x, 0, z) : patch.at(x / 5.0, z / 5.0) > 0.1 ? "coarse_dirt" : "grass_block");
        }
        Castle t = new Castle(b.shift(0, TOWN, 0), color, Castle.TOWN);
        for (int x = 21; x <= 93; x++) rampart(b, t, x, 25, 0, 1);
        for (int z = 25; z <= 73; z++) {
            rampart(b, t, 21, z, 1, 0);
            rampart(b, t, 93, z, -1, 0);
        }
        for (int x = 21; x <= 42; x++) rampart(b, t, x, 73, 0, -1);
        for (int x = 74; x <= 93; x++) rampart(b, t, x, 73, 0, -1);
        for (int[] q : new int[][] {{21, 25}, {93, 25}, {21, 73}, {93, 73}}) tower(b, t, q[0], q[1], 3.6, 13, 8);
        for (int[] q : new int[][] {{45, 25}, {69, 25}, {21, 42}, {93, 61}}) tower(b, t, q[0], q[1], 2.7, 11, 6);
        gate(b, t, 21, 59, 1);
        gate(b, t, 93, 45, -1);
        // дома: угол, ширина фасада, глубина, этажей, куда дверь
        int[][] row = {{24, 28, 8, 7, 2, 3}, {24, 37, 7, 7, 3, 3}, {24, 50, 8, 7, 2, 3}, {24, 64, 8, 6, 2, 3}, {35, 28, 7, 7, 1, 1}, {35, 37, 7, 7, 2, 0}, {35, 50, 7, 7, 3, 1}, {35, 58, 6, 7, 1, 1}, {35, 65, 7, 7, 2, 1},
            {44, 37, 7, 7, 3, 0}, {66, 37, 7, 7, 2, 0}, {74, 37, 7, 7, 3, 0}, {74, 28, 7, 7, 2, 3}, {85, 28, 8, 7, 3, 1}, {85, 37, 7, 7, 1, 1}, {85, 50, 8, 7, 2, 1}, {85, 59, 7, 7, 3, 1}, {86, 67, 5, 6, 1, 1}, {76, 50, 7, 6, 2, 3}, {76, 58, 7, 6, 1, 3}, {76, 66, 7, 6, 2, 3}};
        for (int i = 0; i < row.length; i++) {
            int[] q = row[i];
            House o = house(b, House.TOWN[(i * 5 + 1) % House.TOWN.length], q[0], TOWN, q[1], q[2], q[3], q[4], q[5], 980 + i);
            if (q[4] > 1 && i % 3 != 0) o.jetty();
            if (i % 4 == 1 || q[4] == 1) o.steep();
            if (i % 5 == 3) o.side();
            o.build();
        }
        cathedral(b, 58, TOWN, 42);
        market(b, color);
        for (int[] q : new int[][] {{46, 31}, {48, 29}, {69, 31}, {70, 29}, {29, 48}}) Plants.oak(b, q[0], TOWN + 1, q[1], 990);
    }

    private void rampart(Brush b, Castle t, int x, int z, int ix, int iz) {
        for (int k = -1; k > -9 && !Blocks.solid(Blocks.name(b.get(x, TOWN + k, z))); k--) b.set(x, TOWN + k, z, Castle.TOWN.base().at(x, k, z));
        t.wall(x, z, ix, iz);
        for (int k = 0; k <= 7; k++) b.set(x + ix, TOWN + k, z + iz, Castle.TOWN.wall().at(x, k, z + 3));
    }

    private void tower(Brush b, Castle t, int x, int z, double r, int high, int roof) {
        for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx <= 4; dx++) if (Math.hypot(dx, dz) <= r) for (int k = -1; k > -9 && !Blocks.solid(Blocks.name(b.get(x + dx, TOWN + k, z + dz))); k--) b.set(x + dx, TOWN + k, z + dz, Castle.TOWN.base().at(x + dx, k, z + dz));
        t.turret(x, z, r, high, roof);
    }

    /** Городские ворота в стене вдоль оси Z: проём в четыре блока от z, внутрь города по ix. */
    private void gate(Brush b, Castle t, int x, int z, int ix) {
        tower(b, t, x, z - 3, 2.7, 12, 6);
        tower(b, t, x, z + 6, 2.7, 12, 6);
        for (int dz = 0; dz < 4; dz++) for (int k = -2; k <= 3; k++) {
            int y = dz == 0 || dz == 3 ? 4 : 5;
            b.set(x + ix * k, TOWN, z + dz, COBBLES.at(x + k, 0, z + dz));
            for (int j = 1; j <= y; j++) b.set(x + ix * k, TOWN + j, z + dz, "air");
            if (k == 0) for (int j = 4; j <= y; j++) b.set(x, TOWN + j, z + dz, "iron_bars");
            if (k == -1) b.set(x - ix, TOWN + 6, z + dz, "dark_oak_slab[type=top]");
        }
        for (int s = 0; s < 2; s++) b.set(x - ix * 2, TOWN + 5, z + s * 3, "lantern[hanging=true]");
        for (int s = 0; s < 2; s++) b.set(x - ix * 2, TOWN + 6, z + s * 3, "dark_oak_slab[type=top]");
    }

    private static final Mix ASHLAR = new Mix(981, "calcite", 6, "diorite", 2, "polished_diorite", 4);
    private static final String[] GLASS = {"blue", "light_blue", "purple", "magenta", "orange", "yellow", "red"};

    /** Собор: две башни с медными шпилями, витражи, внутри скамьи и алтарь. Фасад на юг в плоскости z1. */
    private void cathedral(Brush b, int cx, int y, int z1) {
        int z0 = z1 - 15;
        b.box(cx - 5, y, z0, cx + 5, y, z1, "polished_andesite");
        for (int z = z0; z <= z1; z++) for (int dx = -5; dx <= 5; dx++) {
            boolean wall = Math.abs(dx) == 5 || z == z0 || z == z1;
            for (int k = 1; k <= 11; k++) b.set(cx + dx, y + k, z, wall ? k == 11 ? "polished_diorite" : ASHLAR.at(cx + dx, k, z) : "air");
            if (!wall) b.set(cx + dx, y, z, dx == 0 ? "polished_deepslate" : (dx + z & 1) == 0 ? "polished_diorite" : "polished_andesite");
        }
        for (int k = 0; k <= 6; k++) for (int z = z0 - 1; z <= z1; z++) { // двускатная крыша
            for (int s = -1; s <= 1; s += 2) if (k < 6) b.set(cx + s * (6 - k), y + 12 + k, z, "deepslate_tile_stairs[facing=" + (s < 0 ? "east" : "west") + "]");
            if (k == 6) b.set(cx, y + 18, z, z % 3 == 0 ? "polished_deepslate_wall" : "deepslate_tile_slab");
            if (z == z0 || z == z1) for (int dx = -5 + k; dx <= 5 - k; dx++) b.set(cx + dx, y + 12 + k, z, ASHLAR.at(cx + dx, k, z));
        }
        for (int i = 0; i < 4; i++) { // витражи и контрфорсы
            int z = z1 - 6 - i * 3;
            for (int s = -1; s <= 1; s += 2) {
                for (int k = 3; k <= 8; k++) b.set(cx + s * 5, y + k, z, GLASS[(i * 2 + k / 2 + (s + 1)) % GLASS.length] + "_stained_glass");
                b.set(cx + s * 5, y + 9, z, "chiseled_stone_bricks");
                for (int k = -1; k <= 8; k++) b.set(cx + s * 6, y + k, z - 1, k == 8 ? "polished_diorite_stairs[facing=" + (s < 0 ? "east" : "west") + "]" : ASHLAR.at(cx + s, k, z));
            }
            b.set(cx, y + 11, z, "iron_chain[axis=y]");
            b.set(cx, y + 10, z, "iron_chain[axis=y]");
            b.set(cx, y + 9, z, "lantern[hanging=true]");
            for (int dx : new int[] {-3, -2, 2, 3}) for (int j = 0; j < 2 && z - j * 2 > z0 + 5; j++) b.set(cx + dx, y + 1, z - j * 2, "dark_oak_stairs[facing=south]");
        }
        for (int z = z0 + 3; z <= z1 - 1; z++) b.set(cx, y + 1, z, "red_carpet");
        b.box(cx - 3, y + 1, z0 + 1, cx + 3, y + 1, z0 + 2, "polished_diorite");
        b.box(cx - 1, y + 2, z0 + 1, cx + 1, y + 2, z0 + 1, "gold_block");
        for (int s = -1; s <= 1; s += 2) {
            b.set(cx + s, y + 3, z0 + 1, "candle[candles=3,lit=true]");
            b.set(cx + s * 3, y + 2, z0 + 1, "lantern");
        }
        for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) if (Math.hypot(dx, dy) < 2.4) { // розы на фасаде и над алтарём
            String g = dx == 0 && dy == 0 ? "yellow_stained_glass" : GLASS[(int) Math.floor((Math.atan2(dy, dx) / Math.PI + 1) * 3.49) % 7] + "_stained_glass";
            b.set(cx + dx, y + 9 + dy, z1, g);
            b.set(cx + dx, y + 8 + dy, z0, g);
        }
        for (int dx = -1; dx <= 1; dx++) for (int k = 1; k <= (dx == 0 ? 4 : 3); k++) b.set(cx + dx, y + k, z1, k <= 2 && dx != 0 ? "dark_oak_door[facing=north,half=" + (k == 1 ? "lower" : "upper") + ",hinge=" + (dx < 0 ? "left" : "right") + "]" : k <= 2 ? "air" : "chiseled_stone_bricks");
        for (int s = -1; s <= 1; s += 2) { // башни
            int tx = cx + s * 5, tz = z1 - 1;
            for (int k = -1; k <= 21; k++) for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                boolean ex = Math.abs(dx) == 2, ez = Math.abs(dz) == 2, bell = k >= 16 && k <= 19;
                if (!ex && !ez) b.set(tx + dx, y + k, tz + dz, k == 15 || k == 21 || k <= 0 ? "polished_andesite" : "air");
                else b.set(tx + dx, y + k, tz + dz, ex && ez ? "polished_diorite" : bell ? k == 19 ? "polished_diorite_slab[type=top]" : "air" : k == 7 || k == 15 || k == 21 || k == 20 ? "polished_diorite" : ASHLAR.at(tx + dx, k, tz + dz));
            }
            b.set(tx, y + 20, tz, "iron_chain[axis=y]");
            b.set(tx, y + 19, tz, "bell[attachment=ceiling]");
            for (int k : new int[] {4, 11}) {
                b.set(tx, y + k, tz + 2, "blue_stained_glass");
                b.set(tx, y + k + 1, tz + 2, "light_blue_stained_glass");
                b.set(tx + s * 2, y + k, tz, "purple_stained_glass");
                b.set(tx + s * 2, y + k + 1, tz, "magenta_stained_glass");
            }
            for (int k = 0; k <= 12; k++) {
                double r = 2.9 - k * 0.225;
                for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) if (Math.max(Math.max(Math.abs(dx), Math.abs(dz)), (Math.abs(dx) + Math.abs(dz)) * 0.75) <= Math.max(0.4, r)) b.set(tx + dx, y + 22 + k, tz + dz, hash(tx + dx, k, tz + dz, 982) < 0.25 ? "waxed_weathered_cut_copper" : "waxed_oxidized_cut_copper");
            }
            b.set(tx, y + 35, tz, "gold_block");
            b.set(tx, y + 36, tz, "lightning_rod");
        }
        b.box(cx - 2, y, z1 + 1, cx + 2, y, z1 + 2, "polished_andesite");
    }

    /** Рыночная площадь: лестница к задним воротам замка, прилавки, колодец. */
    private void market(Brush b, String color) {
        for (int i = 0; i < 4; i++) for (int x = GX - 2; x <= GX + 2; x++) {
            for (int k = 1; k < i + 1; k++) b.set(x, TOWN + k, 49 + i, "stone_bricks");
            b.set(x, TOWN + i + 1, 49 + i, "stone_brick_stairs[facing=south]");
        }
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 4; i++) {
            for (int k = 1; k <= i + 1; k++) b.set(GX + s * 3, TOWN + k, 49 + i, "stone_bricks");
            b.set(GX + s * 3, TOWN + i + 2, 49 + i, i == 0 ? "lantern" : "stone_brick_wall");
        }
        String[] cloth = {color, "yellow", "white", "orange", "lime"};
        int[][] at = {{45, 49}, {50, 49}, {63, 49}, {68, 49}, {46, 44}, {67, 44}};
        String[] goods = {"pumpkin", "melon", "hay_block", "barrel[facing=up]", "composter", "dried_kelp_block", "bookshelf"};
        for (int i = 0; i < at.length; i++) {
            int x = at[i][0], z = at[i][1];
            for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 3; dz++) b.set(x + dx, TOWN + 4 - (dz == 0 ? 0 : 0), z + dz, (dx & 1) == 0 ? "white_wool_slab" : cloth[i % cloth.length] + "_wool_slab");
            for (int dx : new int[] {0, 3}) for (int dz : new int[] {0, 2}) for (int k = 1; k <= 3; k++) b.set(x + dx, TOWN + k, z + dz, "spruce_fence");
            for (int dx = 1; dx <= 2; dx++) {
                b.set(x + dx, TOWN + 1, z + 2, goods[(i * 2 + dx) % goods.length]);
                b.set(x + dx, TOWN + 1, z, "spruce_slab[type=top]");
            }
            b.set(x + 1, TOWN + 2, z, i % 2 == 0 ? "cake" : "flower_pot");
        }
        for (int s = -1; s <= 1; s += 2) { // колодцы
            int x = GX + s * 9 + (s < 0 ? 0 : 0), z = 46;
            b.box(x - 1, TOWN + 1, z - 1, x + 1, TOWN + 1, z + 1, "cobblestone");
            b.set(x, TOWN + 1, z, "water");
            for (int e = -1; e <= 1; e += 2) for (int k = 2; k <= 3; k++) b.set(x + e, TOWN + k, z, "spruce_fence");
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) b.set(x + dx, TOWN + 4, z + dz, dx == 0 ? "spruce_planks" : "spruce_slab");
            b.set(x, TOWN + 3, z, "iron_chain[axis=y]");
        }
    }

    // ---------- гавань ----------

    private void harbour(Brush b, String color) {
        for (int z = 110; z <= 117; z++) for (int x = 43; x <= 97; x++) b.set(x, SEA + 2, z, COBBLES.at(x, 2, z));
        for (int x = 43; x <= 97; x++) { // причальная стенка
            for (int y = 54; y <= SEA + 2; y++) b.set(x, y, 118, y == SEA + 2 ? "polished_andesite" : Castle.TOWN.base().at(x, y, 118));
            if (x % 6 == 0) {
                b.set(x, SEA + 3, 118, "stripped_spruce_log");
                if (x % 12 == 0) b.set(x, SEA + 4, 118, "lantern");
            }
        }
        for (int px : new int[] {50, 66, 82}) for (int z = 118; z <= 137; z++) for (int dx = 0; dx < 4; dx++) { // деревянные пирсы
            b.set(px + dx, SEA + 2, z, "spruce_slab[type=" + (z == 118 ? "double" : "top") + "]");
            for (int k = 1; k <= 3; k++) b.set(px + dx, SEA + 2 + k, z, "air");
            if (z % 5 == 2 && (dx == 0 || dx == 3)) {
                for (int y = 53; y <= SEA + 3; y++) b.set(px + dx, y, z, "stripped_spruce_log");
                if (dx == 0) b.set(px, SEA + 4, z, "lantern");
            }
        }
        for (int[] q : new int[][] {{51, 121}, {52, 126}, {68, 133}, {67, 123}, {83, 129}, {84, 121}}) {
            b.set(q[0], SEA + 3, q[1], "barrel[facing=up]");
            b.set(q[0] + 1, SEA + 3, q[1] + 1, hash(q[0], 0, q[1], 1001) < 0.5 ? "chest[facing=south]" : "hay_block");
        }
        ship(b, 60, SEA, 131, color, "oak");
        ship(b, 76, SEA, 134, color, "spruce");
        house(b, House.BARN, 45, SEA + 2, 109, 9, 6, 2, 0, 1002).side().build();
        house(b, House.TOWN[6], 71, SEA + 2, 109, 7, 6, 2, 0, 1003).build();
        house(b, House.TOWN[1], 87, SEA + 2, 109, 9, 6, 1, 0, 1004).side().steep().build();
        crane(b, 63, SEA + 2, 116);
        lighthouse(b, 106, ground(106, 116), 116);
        for (int i = 0; i < 9; i++) { // груз на набережной
            int x = 56 + (int) (hash(i, 1, 0, 1005) * 14), z = 112 + (int) (hash(i, 2, 0, 1005) * 4);
            b.fill(x, SEA + 3, z, i % 3 == 0 ? "barrel[facing=up]" : i % 3 == 1 ? "chest[facing=south]" : "hay_block");
            if (i % 4 == 0) b.fill(x, SEA + 4, z, "barrel[facing=up]");
        }
    }

    /** Подъёмный кран: столб, стрела и груз на цепи. */
    private static void crane(Brush b, int x, int y, int z) {
        for (int k = 1; k <= 9; k++) b.set(x, y + k, z, "stripped_dark_oak_log");
        for (int i = -3; i <= 7; i++) b.set(x, y + 10, z + i, "stripped_dark_oak_log[axis=z]");
        for (int i = 1; i <= 3; i++) {
            b.set(x, y + 10 - i, z + 4 - i, "dark_oak_stairs[facing=north,half=top]");
            b.set(x, y + 10 - i, z - 3, "cobblestone");
        }
        for (int k = 5; k <= 9; k++) b.set(x, y + k, z + 7, "iron_chain[axis=y]");
        b.set(x, y + 4, z + 7, "barrel[facing=up]");
        for (int s = -1; s <= 1; s += 2) b.set(x + s, y + 1, z, "dark_oak_stairs[facing=" + (s < 0 ? "east" : "west") + "]");
    }

    private static void lighthouse(Brush b, int x, int y, int z) {
        for (int k = -4; k <= 26; k++) {
            double r = k <= 1 ? 4.6 : 3.8 - k * 0.055;
            for (int dz = -5; dz <= 5; dz++) for (int dx = -5; dx <= 5; dx++) {
                double q = Math.hypot(dx, dz);
                if (q > r) continue;
                boolean edge = q > r - 1.05;
                b.set(x + dx, y + k, z + dz, k <= 1 ? House.COBBLE.at(x + dx, k, z + dz) : !edge ? k % 8 == 2 ? "spruce_planks" : "air" : (k - 2) / 5 % 2 == 0 ? "calcite" : "red_terracotta");
            }
        }
        for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx <= 4; dx++) { // балкон, фонарь и купол
            double q = Math.hypot(dx, dz);
            if (q <= 4) b.set(x + dx, y + 27, z + dz, "polished_andesite");
            if (q > 3 && q <= 4) b.set(x + dx, y + 28, z + dz, "spruce_fence");
            if (q <= 2.3) for (int k = 28; k <= 30; k++) b.set(x + dx, y + k, z + dz, q > 1.5 ? "yellow_stained_glass" : k == 29 ? "shroomlight" : "ochre_froglight");
            for (int k = 0; k < 4; k++) if (q <= 3 - k * 0.8) b.set(x + dx, y + 31 + k, z + dz, "waxed_oxidized_cut_copper");
        }
        b.set(x, y + 35, z, "lightning_rod");
        for (int k = 2; k <= 27; k++) b.set(x - 2, y + k, z, "ladder[facing=east]");
        for (int k : new int[] {3, 11, 19}) { // этажи смотрителя
            b.set(x + 1, y + k, z + 1, "barrel[facing=up]");
            b.set(x + 1, y + k + 1, z + 1, "lantern");
            b.set(x + 1, y + k, z - 1, k == 11 ? "red_bed[facing=west,part=foot]" : "bookshelf");
            if (k == 11) b.set(x, y + k, z - 1, "red_bed[facing=west,part=head]");
        }
        for (int k = 2; k <= 3; k++) b.set(x, y + k, z - 3, "spruce_door[facing=south,half=" + (k == 2 ? "lower" : "upper") + "]");
        b.set(x, y + 1, z - 5, "stone_brick_stairs[facing=south]");
        for (int k : new int[] {11, 19}) b.set(x, y + k, z + 3, "glass_pane");
    }

    /** Торговый корабль: нос на юг, y это уровень воды. */
    private static void ship(Brush b, int x, int y, int z, String color, String wood) {
        for (int i = -11; i <= 12; i++) {
            double t = i / 12.3, half = 3.7 * Math.pow(Math.max(0, 1 - Math.pow(Math.abs(t), i > 0 ? 2.3 : 5)), 0.62);
            int lift = (int) Math.round(Math.pow(Math.abs(t), 3) * 2.4);
            for (int k = -2; k <= 2 + lift; k++) for (int j = -4; j <= 4; j++) {
                double r = half * (k == -2 ? 0.5 : k == -1 ? 0.8 : 1), a = Math.abs(j);
                if (a > r + 0.15) continue;
                boolean side = a > r - 0.95 || k == -2;
                b.set(x + j, y + k, z + i, side ? k == 1 ? "stripped_dark_oak_log[axis=z]" : k == 2 + lift ? "dark_oak_planks" : wood + "_planks" : k == 1 ? "spruce_planks" : "air");
            }
            for (int k = 3 + lift; k <= 6; k++) for (int j = -4; j <= 4; j++) b.set(x + j, y + k, z + i, "air");
        }
        // кормовая надстройка с каютой и носовая площадка
        for (int i = -11; i <= -6; i++) for (int j = -3; j <= 3; j++) {
            boolean edge = Math.abs(j) == 3 || i == -11 || i == -6;
            for (int k = 2; k <= 4; k++) b.set(x + j, y + k, z + i, edge ? k == 3 && (j == 0 || i % 2 != 0) && i != -6 ? "glass_pane" : wood + "_planks" : "air");
            b.set(x + j, y + 5, z + i, "spruce_planks");
            if (edge) b.set(x + j, y + 6, z + i, "dark_oak_fence");
        }
        for (int k = 2; k <= 3; k++) b.set(x, y + k, z - 6, "spruce_door[facing=north,half=" + (k == 2 ? "lower" : "upper") + "]");
        for (int k = 2; k <= 5; k++) b.set(x + 2, y + k, z - 5, "ladder[facing=south]");
        b.set(x + 2, y + 6, z - 6, "air");
        b.set(x, y + 4, z - 9, "lantern[hanging=true]");
        for (int s = -1; s <= 1; s += 2) b.set(x + s * 3, y + 7, z - 11, "lantern");
        for (int i = 7; i <= 10; i++) for (int j = -3; j <= 3; j++) if (Math.abs(j) <= 3.7 * Math.pow(1 - Math.pow(i / 12.3, 2.3), 0.62)) b.set(x + j, y + 3, z + i, "spruce_slab[type=top]");
        for (int i = 12; i <= 16; i++) b.set(x, y + 4 + (i - 12) / 2, z + i, "stripped_spruce_log[axis=z]");
        // мачты, реи и паруса
        mast(b, x, y + 2, z + 1, 19, 5, 10, color);
        mast(b, x, y + 2, z - 5, 13, 3, 6, color);
        b.set(x + 1, y + 2, z + 4, "barrel[facing=up]");
        b.set(x - 1, y + 2, z + 5, "barrel[facing=up]");
        b.set(x - 2, y + 2, z - 1, "chest[facing=east]");
    }

    private static void mast(Brush b, int x, int y, int z, int high, int half, int sail, String color) {
        for (int k = 0; k <= high; k++) b.set(x, y + k, z, k < high - 2 ? "stripped_spruce_log" : "spruce_fence");
        int yard = high - 4;
        for (int j = -half - 1; j <= half + 1; j++) b.set(x + j, y + yard, z + 1, "stripped_dark_oak_log[axis=x]");
        for (int k = 1; k <= sail; k++) for (int j = -half; j <= half; j++) {
            int belly = 1 + (int) Math.round(1.9 * Math.sin(Math.PI * k / (sail + 1.0)) * (1 - Math.pow(j / (half + 1.5), 2)));
            b.set(x + j, y + yard - k, z + belly, Math.abs(j) == half - 1 || k == sail / 2 ? color + "_wool" : "white_wool");
        }
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) if (dx != 0 || dz != 0) b.set(x + dx, y + yard + 1, z + dz, half > 4 ? "spruce_trapdoor[half=top]" : "air");
        for (int i = 1; i <= 4; i++) b.set(x, y + high - (i > 2 ? 0 : 0), z - i, color + "_wool");
        for (int i = 1; i <= 2; i++) b.set(x, y + high - 1, z - i, color + "_wool");
    }

    // ---------- поля и лес ----------

    private void farms(Brush b, String color) {
        Scenery s = new Scenery(b, color);
        s.windmill(-25, ground(-25, 44), 44);
        use(-25, 44, 8);
        useBox(-35, 36, -15, 38);
        home(b, House.BARN, -20, 66, 9, 8, 1, 3, 1011).steep().build();
        home(b, House.TOWN[4], -34, 76, 7, 7, 1, 3, 1012).steep().build();
        home(b, House.TOWN[0], -18, 14, 7, 8, 2, 0, 1013).build();
        home(b, House.TOWN[3], 24, 100, 8, 7, 1, 1, 1014).side().build();
        home(b, House.TOWN[2], 34, -22, 8, 7, 1, 0, 1015).steep().build();
        // поля: угол, размер, что растёт
        int[][] f = {{-36, 56, 12, 9, 0}, {-22, 78, 12, 13, 1}, {-37, 88, 11, 13, 0}, {-22, 95, 13, 10, 2}, {-38, 16, 13, 12, 3}, {-21, 27, 11, 8, 0}, {-36, 0, 14, 11, 1}, {-16, 0, 10, 10, 4}, {18, 86, 12, 11, 3}, {34, 86, 13, 11, 4}, {32, 98, 11, 9, 0}};
        for (int i = 0; i < f.length; i++) field(b, f[i][0], f[i][1], f[i][2], f[i][3], f[i][4], 1020 + i);
    }

    /** Дом на земле, как она есть под его серединой. */
    private House home(Brush b, House.Look k, int x, int z, int width, int deep, int floors, int turn, int salt) {
        boolean across = turn % 2 == 1;
        int fx = across ? deep : width, fz = across ? width : deep;
        useBox(x - 2, z - 2, x + fx + 1, z + fz + 1);
        return house(b, k, x, ground(x + fx / 2, z + fz / 2), z, width, deep, floors, turn, salt);
    }

    /** Поле повторяет рельеф: грядки, межи с водой, по краю изгородь. kind: пшеница, овощи, сено, виноградник, тыквы. */
    private void field(Brush b, int fx, int fz, int fw, int fd, int kind, int salt) {
        for (int z = fz; z < fz + fd; z++) for (int x = fx; x < fx + fw; x++) {
            int c = cell(x, z);
            if (!apart(x, z, 1.6) || shore[c] < 4) continue;
            int y = top[c];
            boolean edge = x == fx || z == fz || x == fx + fw - 1 || z == fz + fd - 1;
            used[c] = true;
            if (edge) {
                boolean way = x == fx + fw / 2;
                b.set(x, y, z, way ? "dirt_path" : "grass_block");
                if (!way) b.fill(x, y + 1, z, kind == 3 ? "cobblestone_wall" : "oak_fence");
                continue;
            }
            int row = x - fx;
            switch (kind) {
                case 0 -> {
                    b.set(x, y, z, "farmland[moisture=7]");
                    b.set(x, y + 1, z, "wheat[age=" + (hash(x, 0, z, salt) < 0.12 ? 6 : 7) + "]");
                }
                case 1 -> {
                    b.set(x, y, z, row % 4 == 0 ? "coarse_dirt" : "farmland[moisture=7]");
                    if (row % 4 != 0) b.set(x, y + 1, z, row / 4 % 3 == 0 ? "carrots[age=7]" : row / 4 % 3 == 1 ? "potatoes[age=7]" : "beetroots[age=3]");
                }
                case 2 -> {
                    b.set(x, y, z, hash(x, 0, z, salt) < 0.3 ? "coarse_dirt" : "dirt_path");
                    if (row % 4 == 2 && (z - fz) % 4 == 2) {
                        b.set(x, y + 1, z, "hay_block[axis=x]");
                        if (hash(x, 1, z, salt) < 0.4) b.set(x, y + 2, z, "hay_block");
                    }
                }
                case 3 -> {
                    b.set(x, y, z, row % 3 == 1 ? "rooted_dirt" : "grass_block");
                    if (row % 3 == 1) {
                        b.set(x, y + 1, z, (z - fz) % 3 == 1 ? "oak_fence" : "azalea_leaves[persistent=true]");
                        b.set(x, y + 2, z, hash(x, 1, z, salt) < 0.3 ? "flowering_azalea_leaves[persistent=true]" : "azalea_leaves[persistent=true]");
                    }
                }
                default -> {
                    b.set(x, y, z, row % 3 == 0 ? "farmland[moisture=7]" : "coarse_dirt");
                    if (row % 3 == 0) b.set(x, y + 1, z, "pumpkin_stem[age=7]");
                    else if (hash(x, 0, z, salt) < 0.34) b.set(x, y + 1, z, hash(x, 1, z, salt) < 0.2 ? "carved_pumpkin[facing=south]" : "pumpkin");
                }
            }
        }
    }

    private void forest(Brush b) {
        for (int i = 0; i < 2600; i++) {
            int x = X0 + (int) (hash(i, 1, 0, 1031) * w), z = Z0 + (int) (hash(i, 2, 0, 1031) * D), c = cell(x, z);
            if (!apart(x, z, 3.2) || shore[c] < 3 || rise[c] > 12 || top[c] <= SEA) continue;
            boolean wood = z < 0;
            double k = hash(i, 3, 0, 1031), dense = patch.at(x / 14.0, z / 14.0 + 30);
            if (!wood && (k > 0.16 || dense < 0)) continue;
            int y = top[c] + 1;
            String g = Blocks.name(b.get(x, y - 1, z));
            if (!g.equals("grass_block") && !g.equals("podzol")) continue;
            if (wood && k < 0.55) Plants.spruce(b, x, y, z, i);
            else if (k < (wood ? 0.7 : 0.05)) Plants.birch(b, x, y, z, i);
            else Plants.oak(b, x, y, z, i);
            use(x, z, wood ? 3.3 : 5);
        }
        for (int i = 0; i < 60; i++) { // валуны
            int x = X0 + (int) (hash(i, 4, 0, 1031) * w), z = Z0 + (int) (hash(i, 5, 0, 1031) * D), c = cell(x, z);
            if (apart(x, z, 3) && shore[c] > 1 && rise[c] < 3) Plants.rock(b, x, top[c] + 0.4, z, 1.2 + hash(i, 6, 0, 1031) * 1.4, i);
        }
    }

    private void lamps(Brush b, String color) {
        for (double at = 7, side = 1; at < track.length - 6; at += 1) {
            double[] p = track.smooth(at, side * 4.9);
            int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]), c = cell(x, z);
            if (gap[c] < 1.2 || far[c] < CURB + 0.6) continue;
            int y = top[c], in = Math.abs(p[2]) > 0.7 ? 0 : (int) Math.signum(track.at(at)[0] - x), iz = in != 0 ? 0 : (int) Math.signum(track.at(at)[1] - z);
            for (int k = 1; k <= 4; k++) b.set(x, y + k, z, k == 1 ? "cobblestone_wall" : "spruce_fence");
            b.set(x + in, y + 4, z + iz, "spruce_fence");
            b.set(x + in, y + 3, z + iz, "lantern[hanging=true]");
            b.set(x, y + 5, z, "spruce_slab");
            if ((int) (at / 10) % 3 == 0) b.fill(x - in, y + 3, z - iz, color + "_wall_banner[facing=" + (in != 0 ? in > 0 ? "west" : "east" : iz > 0 ? "north" : "south") + "]");
            side = -side;
            at += 11;
        }
    }

    private static final Mix FLOWERS = new Mix(1041, "poppy", 4, "dandelion", 3, "oxeye_daisy", 3, "cornflower", 3, "azure_bluet", 2, "allium", 1);

    private void meadow(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z), y = top[c] + 1;
            if (far[c] < CURB + 0.3 || gap[c] < 0.4) continue;
            String g = Blocks.name(b.get(x, y - 1, z));
            double q = hash(x, 0, z, 1042), f = patch.at(x / 8.0 + 9, z / 8.0 - 4);
            if (y - 1 < SEA - 1) {
                if (q < 0.1 && y < SEA) b.set(x, y, z, "seagrass");
                continue;
            }
            if (!g.equals("grass_block") && !g.equals("podzol")) continue;
            if (g.equals("podzol")) {
                if (q < 0.3) b.fill(x, y, z, q < 0.1 ? "fern" : q < 0.13 ? "brown_mushroom" : "leaf_litter[segment_amount=3]");
            } else if (f > 0.18 && q < 0.3) b.fill(x, y, z, FLOWERS.pick((hash(x / 6, 1, z / 6, 1043) + hash(x, 2, z, 1043) * 0.3) % 1));
            else if (q < 0.3) b.fill(x, y, z, "short_grass");
            else if (q > 0.99) b.fill(x, y, z, "bush");
        }
    }

    // ---------- середина карты ----------

    /** Каменный мост через пролив и турнирный остров в бухте, где ждут начала. */
    private void middle() {
        Mix stone = new Mix(1051, "stone_bricks", 6, "andesite", 2, "mossy_stone_bricks", 2, "cobblestone", 1);
        double base = roadY(track.nearest(106.5, 63)[0]);
        for (int x = 115; x < 2 * AXIS - 115; x++) for (int z = 59; z <= 67; z++) {
            double t = 1 - Math.abs(x + 0.5 - AXIS) / 15, y = base + 3.2 * Math.sin(Math.PI / 2 * Math.max(0, t));
            int full = (int) Math.floor(y + 0.25);
            boolean edge = z == 59 || z == 67, half = y - full >= 0.25;
            double u = Math.min(Math.abs(x + 0.5 - 124.5), Math.abs(x + 0.5 - 135.5)) / 4.6;
            int low = u < 1 ? (int) Math.round(SEA + 1 + 5.4 * Math.sqrt(1 - u * u)) : 50;
            for (int k = Math.min(low, full - 1); k <= full; k++) v.set(x, k, z, k == full && !edge ? COBBLES.at(x, 5, z) : stone.at(x, k, z));
            for (int k = 1; k <= 4; k++) v.set(x, full + k, z, "air");
            if (half) v.set(x, full + 1, z, edge ? "stone_brick_slab" : "cobblestone_slab");
            if (edge) {
                boolean post = Math.floorMod(x - 115, 6) == 0 || Math.floorMod(2 * AXIS - 116 - x, 6) == 0;
                v.set(x, full + 1, z, "stone_bricks");
                v.set(x, full + 2, z, post ? "stone_bricks" : "stone_brick_wall");
                if (post) v.set(x, full + 3, z, "lantern");
            }
        }
        arena();
    }

    private void arena() {
        int cz = 143, y = SEA + 3;
        Noise n = new Noise(1061);
        for (int dz = -24; dz <= 31; dz++) for (int dx = -17; dx < 17; dx++) {
            double ux = dx + 0.5, q = Math.hypot(ux / 15.0, dz / (dz > 0 ? 29.0 : 21.0)), edge = (1 - q) * 14 + n.at(Math.abs(ux) / 5.0, dz / 5.0) * 1.6;
            int x = AXIS + dx, z = cz + dz;
            if (edge < -6) continue;
            int t = (int) Math.round(Math.min(y, SEA - 1 + edge * 1.1));
            for (int k = 50; k <= t; k++) v.set(x, k, z, k == t && t >= SEA + 1 ? edge > 3 ? "grass_block" : "sand" : t - k < 3 ? edge > 3 ? "dirt" : "sand" : "stone");
            for (int k = t + 1; k <= y + 3; k++) v.set(x, k, z, k <= SEA ? "water" : "air");
            if (t != y) continue;
            // ристалище: песок, барьер посередине, ограда
            boolean field = Math.abs(ux) < 6 && Math.abs(dz) <= 11, fence = Math.abs(ux) > 5 && Math.abs(ux) < 7 && Math.abs(dz) <= 12 || Math.abs(ux) < 7 && Math.abs(dz) == 12;
            if (field) v.set(x, y, z, hash(x, 0, z, 1062) < 0.75 ? "sand" : "smooth_sandstone");
            if (field && Math.abs(dz) <= 7 && Math.abs(ux) < 1) v.set(x, y + 1, z, dz % 7 == 0 ? "stripped_oak_log" : (dx < 0 ? "blue" : "red") + "_wool_slab");
            if (fence && !(Math.abs(ux) < 2 && Math.abs(dz) == 12)) v.set(x, y + 1, z, "oak_fence");
            else if (!field && hash(x, 1, z, 1062) < 0.3) v.set(x, y + 1, z, hash(x, 2, z, 1062) < 0.25 ? FLOWERS.at(x, 3, z) : "short_grass");
        }
        // помост под навесом: отсюда видны оба замка
        for (int dx = -5; dx < 5; dx++) for (int dz = 0; dz < 7; dz++) {
            int x = AXIS + dx, z = cz + 14 + dz;
            boolean ex = dx == -5 || dx == 4, ez = dz == 0 || dz == 6, stair = dz == 6 && Math.abs(dx + 0.5) < 1.6;
            for (int k = 1; k <= 5; k++) v.set(x, y + k, z, ex || ez ? k == 5 ? "stripped_dark_oak_log[axis=" + (ez ? "x" : "z") + "]" : k == 1 ? "cobblestone" : ex && ez ? "stripped_dark_oak_log" : "spruce_planks" : k == 5 ? "spruce_planks" : "spruce_planks");
            for (int k = 6; k <= 12; k++) v.set(x, y + k, z, "air");
            if (ex && ez) for (int k = 6; k <= 10; k++) v.set(x, y + k, z, "dark_oak_fence");
            else if (ex || ez && !stair) v.set(x, y + 6, z, "dark_oak_fence");
            if (dz > 0) v.set(x, y + 11, z, dx < 0 ? (dx + dz & 1) == 0 ? "blue_wool_slab" : "white_wool_slab" : (dx + dz & 1) == 0 ? "white_wool_slab" : "red_wool_slab");
            if (!ex && !ez && Math.abs(dx + 0.5) < 2) v.set(x, y + 6, z, dx < 0 ? "blue_carpet" : "red_carpet");
        }
        for (int i = 1; i <= 5; i++) for (int dx = -2; dx < 2; dx++) for (int k = 1; k <= 6 - i; k++) v.set(AXIS + dx, y + k, cz + 20 + i, k == 6 - i ? "spruce_stairs[facing=north]" : "spruce_planks");
        for (int s = -1; s <= 1; s += 2) v.set(AXIS + (s < 0 ? -5 : 4), y + 11, cz + 14, "lantern");
        for (int s = -1; s <= 1; s += 2) { // шатры команд и трибуны
            String color = s < 0 ? "blue" : "red";
            tent(AXIS + s * 9 - (s > 0 ? 1 : 0), y, cz + 13, color);
            tent(AXIS + s * 5 - (s > 0 ? 1 : 0), y, cz - 15, color);
            for (int dz = -6; dz <= 6; dz++) for (int i = 0; i < 3; i++) {
                int x = AXIS + s * (8 + i) - (s > 0 ? 1 : 0);
                for (int k = 1; k <= i; k++) v.set(x, y + k, cz + dz, "spruce_planks");
                v.set(x, y + 1 + i, cz + dz, "spruce_stairs[facing=" + (s < 0 ? "west" : "east") + "]");
                if (i == 2 && Math.abs(dz) % 6 == 0) for (int k = 2; k <= 6; k++) v.set(x + s, y + k - 1, cz + dz, "spruce_fence");
                if (i < 3) v.set(x + (i == 2 ? s : 0), y + 6, cz + dz, (dz & 1) == 0 ? "white_wool_slab" : color + "_wool_slab");
            }
            for (int e : new int[] {-12, 12}) { // флаги по углам
                int x = AXIS + s * 7 - (s > 0 ? 1 : 0);
                for (int k = 1; k <= 7; k++) v.set(x, y + k, cz + e, k == 1 ? "stripped_oak_log" : "oak_fence");
                for (int i = 1; i <= 3; i++) for (int k = 5; k <= 6; k++) v.set(x + s * i, y + k, cz + e, color + "_wool");
                v.set(x, y + 8, cz + e, "lantern");
            }
        }
    }

    /** Полосатый шатёр с вымпелом. */
    private void tent(int x, int y, int z, String color) {
        for (int k = 1; k <= 7; k++) for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) {
            double q = Math.hypot(dx, dz), r = k <= 3 ? 3.2 : 3.6 - (k - 3) * 0.85;
            if (q > r || q < r - 1.15 && k < 7) continue;
            if (k <= 2 && Math.abs(dx) <= 0 && dz < 0) continue;
            v.set(x + dx, y + k, z + dz, (int) Math.floor((Math.atan2(dz, dx) / Math.PI + 1) * 6) % 2 == 0 ? color + "_wool" : "white_wool");
        }
        for (int k = 8; k <= 9; k++) v.set(x, y + k, z, "oak_fence");
        v.set(x + 1, y + 9, z, color + "_wool");
        v.set(x, y + 1, z, "lantern");
    }
}
