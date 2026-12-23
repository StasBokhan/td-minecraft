package td.map;

import static td.map.Noise.hash;
import static td.map.Noise.mix;
import static td.map.Noise.smooth;

import java.util.ArrayList;
import java.util.List;
import td.core.Track;

/**
 * Карта «Долина»: две одинаковые дороги зеркально по бокам реки, замки бок о бок у моста, вокруг горы.
 * Первая дорога лежит в мире как есть: x карты = X мира, y карты = Z мира. Вторая отражена относительно оси AXIS.
 */
public final class Valley {
    /** Верхний блок земли: ходят по GROUND + 1. */
    public static final int GROUND = 63, AXIS = 58, WATER = 61;

    public final Track track = Track.VALLEY;
    public final Voxels v = new Voxels(-78, 44, -84, 272, 96, 214);
    private final Noise big = new Noise(5), ridge = new Noise(77), rough = new Noise(131), patch = new Noise(17);
    private final int[] heights = new int[v.w * v.d];

    private static final Mix ROAD = new Mix(1, "dirt_path", 14, "packed_mud", 2, "coarse_dirt", 2);
    private static final Mix ROAD_WORN = new Mix(1, "gravel", 5, "coarse_dirt", 3, "dirt_path", 3, "cobblestone", 0.6);
    private static final Mix CLIFF = new Mix(2, "stone", 8, "andesite", 4, "tuff", 2, "cobblestone", 1);
    private static final Mix LOWCLIFF = new Mix(3, "stone", 5, "andesite", 3, "mossy_cobblestone", 2, "moss_block", 1.5, "tuff", 1);
    /** Боковины уступов: сплошная земля выглядела бы голой. */
    private static final Mix STEP = new Mix(13, "moss_block", 6, "mossy_cobblestone", 1.4, "stone", 1.6, "andesite", 1, "rooted_dirt", 0.6);
    private static final Mix BED = new Mix(4, "sand", 4, "gravel", 3, "clay", 1, "dirt", 1);
    private static final Mix FLOWERS = new Mix(5, "poppy", 3, "dandelion", 3, "oxeye_daisy", 3, "cornflower", 3, "azure_bluet", 2, "allium", 2, "lily_of_the_valley", 1);
    private static final Mix GARDEN = new Mix(6, "wildflowers[flower_amount=3,facing=north]", 2, "pink_petals[flower_amount=4,facing=east]", 2, "short_grass", 6, "fern", 1, "leaf_litter[segment_amount=2,facing=north]", 1);

    /** Собирает карту целиком. Занимает доли секунды. */
    public static Valley build() {
        Valley m = new Valley();
        m.terrain();
        m.river();
        for (int team = 0; team < 2; team++) m.lane(team);
        m.bridge();
        m.forest();
        m.v.connect();
        return m;
    }

    // ---------- перевод координат карты в мир ----------

    public static double worldX(int team, double x) {
        return team == 0 ? x : AXIS * 2 - x;
    }

    public Brush brush(int team) {
        return team == 0 ? v : v.mirror(AXIS * 2);
    }

    /** Угол клетки в мире: наименьшие X и Z. */
    public static int[] corner(int team, Track.Spot s) {
        return new int[] {team == 0 ? s.x() : AXIS * 2 - s.x() - s.size(), s.y()};
    }

    /** Клетка под блоком мира на стороне команды, или -1. */
    public int spotAt(int team, int x, int z) {
        for (int i = 0; i < track.spots.size(); i++) {
            Track.Spot s = track.spots.get(i);
            int[] c = corner(team, s);
            if (x >= c[0] && z >= c[1] && x < c[0] + s.size() && z < c[1] + s.size()) return i;
        }
        return -1;
    }

    public int height(int x, int z) {
        return v.inside(x, GROUND, z) ? heights[(z - v.z0) * v.w + x - v.x0] : GROUND;
    }

    // ---------- рельеф ----------

    /** Середина и полуширина реки на этом Z. */
    private double riverX(double z) {
        double k = z < 0 ? smooth(-z / 30) : z > 40 ? smooth((z - 40) / 30) : 0;
        return AXIS + k * rough.at(3.3, z / 21) * 9;
    }

    private double riverHalf(double z) {
        double w = 3.1 + 0.6 * rough.at(9.1, z / 6);
        if (z > 40) w += 13 * smooth((z - 40) / 14) * (1 - smooth((z - 66) / 16)); // озеро на юге
        if (z < -6 && z > -20) w += 3.5 * smooth((-z - 6) / 5); // заводь под водопадом
        return w;
    }

    private static final int FALL = -19, PLATEAU = 81;

    private double hill(int x, int z) {
        double dx = Math.max(Math.max(-3 - x, x - (AXIS * 2 + 2)), 0), dz = Math.max(Math.max(-4 - z, z - 38), 0), d = Math.hypot(dx, dz);
        double n = big.fbm(x / 52.0, z / 52.0, 4), r = 1 - Math.abs(ridge.fbm(x / 44.0, z / 44.0, 3)) * 1.7;
        double k = smooth((d - 2.5 - 4 * (rough.at(x / 15.0, z / 15.0) + 1)) / 36);
        double h = k * (15 + 15 * n + 17 * Math.max(0, r) * Math.max(0, r)) + rough.at(x / 7.0, z / 7.0) * Math.min(1.6, k * 6) + rough.at(x / 13.0 + 50, z / 13.0) * Math.min(3.4, k * 9);
        // скала над порталом на западе и на востоке
        double px = x < AXIS ? x : AXIS * 2 - 1 - x;
        if (px < -1) {
            double q = 1 - smooth((Math.hypot((px + 11) * 0.8, z - 5) - 8) / 11);
            h = Math.max(h, q * (12 + rough.at(x / 5.0, z / 5.0) * 2.4));
        }
        // плато, с которого падает водопад
        if (z < FALL + 2) {
            double c = Math.abs(x - riverX(z)), lip = FALL + rough.at(x / 6.0, 2.2) * 2.2, q = (1 - smooth((c - 12) / 16)) * smooth((lip - z) / 1.6 + 0.5);
            h = mix(h, PLATEAU - GROUND + rough.at(x / 9.0, z / 9.0) * 1.5, q);
        }
        // край острова опускается, чтобы горы не обрывались стеной
        double e = Math.min(Math.min(x - v.x0, v.x0 + v.w - 1 - x), Math.min(z - v.z0, v.z0 + v.d - 1 - z));
        return h * smooth((e + 4) / 22);
    }

    private void terrain() {
        for (int z = v.z0; z < v.z0 + v.d; z++) for (int x = v.x0; x < v.x0 + v.w; x++) heights[(z - v.z0) * v.w + x - v.x0] = GROUND + (int) Math.round(hill(x, z));
        for (int z = v.z0; z < v.z0 + v.d; z++) for (int x = v.x0; x < v.x0 + v.w; x++) {
            int h = height(x, z), slope = Math.max(Math.abs(height(x + 1, z) - height(x - 1, z)), Math.abs(height(x, z + 1) - height(x, z - 1)));
            boolean snow = h > 88 + 4 * patch.at(x / 9.0, z / 9.0), rock = slope >= 4 || slope == 3 && hash(x, h, z, 1) < 0.6 || h > 94 && slope > 1;
            Mix cliff = h < 76 ? LOWCLIFF : CLIFF;
            int px = x < AXIS ? x : AXIS * 2 - 1 - x, low = Math.min(Math.min(height(x - 1, z), height(x + 1, z)), Math.min(height(x, z - 1), height(x, z + 1)));
            if (px <= -3 && px >= -7 && z > -6 && z < 17 && h > GROUND + 1) rock = hash(x, h, z, 2) < (px > -5 ? 0.9 : 0.5); // скала вокруг портала
            for (int y = Math.max(v.y0, Math.min(h - 14, GROUND - 6)); y <= h; y++) {
                String b;
                if (y < h - 3) b = cliff.at(x, y, z);
                else if (rock || px <= -3 && px >= -4 && z > -6 && z < 17) b = y == h && !rock ? "moss_block" : cliff.at(x, y, z);
                else if (snow) b = y == h ? "snow_block" : "stone";
                else if (y == h) b = patch.fbm(x / 11.0, z / 11.0, 2) > 0.32 || slope >= 2 && hash(x, h, z, 3) < 0.6 ? "moss_block" : patch.at(x / 5.0 + 40, z / 5.0) > 0.6 ? "podzol" : "grass_block";
                else b = y > low ? STEP.at(x, y, z) : "dirt";
                v.set(x, y, z, b);
            }
            if (!rock && !snow) cover(x, h + 1, z, 0.2);
        }
    }

    /** Трава и цветы пятнами. */
    private void cover(int x, int y, int z, double grass) {
        double q = hash(x, y, z, 21), f = patch.at(x / 8.0 + 9, z / 8.0 - 4);
        if (q < grass * 0.8) v.fill(x, y, z, hash(x, y, z, 22) < 0.12 ? "fern" : "short_grass");
        else if (f > 0.25 && q < grass * 0.8 + 0.13) v.fill(x, y, z, FLOWERS.pick((hash(x / 5, 1, z / 5, 23) + hash(x, y, z, 24) * 0.35) % 1));
        else if (f < -0.35 && q < grass * 0.8 + 0.04) v.fill(x, y, z, "bush");
        else if (q > 0.996) v.fill(x, y, z, "firefly_bush");
    }

    private void column(int x, int z, int top, String upper) {
        for (int y = top + 1; y < v.y0 + v.h; y++) {
            if (v.get(x, y, z).equals("air") && y > top + 40) break;
            v.set(x, y, z, "air");
        }
        for (int y = top - 3; y < top; y++) v.set(x, y, z, "dirt");
        v.set(x, top, z, upper);
        if (v.inside(x, top, z)) heights[(z - v.z0) * v.w + x - v.x0] = top;
    }

    private void river() {
        int upper = PLATEAU - 2;
        for (int z = v.z0 + 8; z < v.z0 + v.d - 20; z++) {
            double c = riverX(z), w = riverHalf(z);
            boolean high = z <= FALL;
            int water = high ? upper : WATER;
            for (int x = (int) Math.floor(c - w - 5); x <= c + w + 5; x++) {
                double q = Math.abs(x + 0.5 - c) / w;
                if (q > 1.9 || high && w > 0 && q > 1.6) continue;
                if (z > 80 && height(x, z) > GROUND + 9) continue;
                if (q <= 1) {
                    int deep = water - 1 - (int) Math.round((1 - q) * (z > 44 ? 4 : 2.4));
                    column(x, z, deep, BED.at(x, 0, z));
                    for (int y = deep + 1; y <= water; y++) v.set(x, y, z, "water");
                    if (deep < water - 1 && hash(x, 0, z, 41) < 0.3) v.set(x, deep + 1, z, "seagrass");
                    if (z > 40 && q > 0.5 && hash(x, 0, z, 42) < 0.06) v.set(x, water + 1, z, "lily_pad");
                } else if (q < 1.35 || height(x, z) < water + 1) {
                    int bank = Math.max(water, Math.min(height(x, z), high ? PLATEAU : GROUND));
                    if (height(x, z) > bank + 6) continue;
                    String top = hash(x, 1, z, 43) < 0.35 ? "gravel" : bank == water ? "sand" : "grass_block";
                    column(x, z, bank, top);
                    if (bank == water && !high && hash(x, 2, z, 44) < 0.22) for (int i = 1, n = 1 + (int) (hash(x, 3, z, 45) * 3); i <= n; i++) v.set(x, bank + i, z, "sugar_cane");
                    else if (top.equals("grass_block") && hash(x, 4, z, 46) < 0.35) v.set(x, bank + 1, z, "short_grass");
                }
            }
        }
        // водопад: стена падающей воды и камни по бокам
        double c = riverX(FALL + 1);
        for (int x = (int) Math.round(c - 3); x < Math.round(c + 3); x++) {
            for (int z = FALL + 1; z <= FALL + 3; z++) for (int y = WATER + 1; y <= PLATEAU + 6; y++) v.set(x, y, z, "air");
            for (int y = WATER + 1; y <= upper; y++) v.set(x, y, FALL + 1, "water[level=8]");
            for (int y = WATER - 2; y <= WATER; y++) for (int z = FALL + 1; z <= FALL + 4; z++) v.set(x, y, z, "water");
        }
        for (int s = -1; s <= 1; s += 2) {
            Plants.rock(v, c + s * 4.6, WATER + 1, FALL + 3, 2.6, 51 + s);
            Plants.rock(v, c + s * 5.4, PLATEAU, FALL, 2.4, 61 + s);
            Plants.rock(v, c + s * 7.5, WATER + 1, FALL + 7, 1.8, 71 + s);
        }
    }

    // ---------- дорога, клетки, замок ----------

    private boolean onRoad(double x, double y, double wide) {
        double[][] p = track.points;
        for (int i = 0; i < p.length - 1; i++) {
            double x0 = Math.min(p[i][0], p[i + 1][0]), x1 = Math.max(p[i][0], p[i + 1][0]), y0 = Math.min(p[i][1], p[i + 1][1]), y1 = Math.max(p[i][1], p[i + 1][1]);
            double r = track.road / 2.0 + wide;
            if (x > x0 - r && x < x1 + r && y > y0 - r && y < y1 + r) return true;
        }
        return false;
    }

    private void lane(int team) {
        Brush b = brush(team);
        boolean[][] busy = new boolean[60][44];
        // ровная лужайка
        for (int y = -3; y <= 36; y++) for (int x = -2; x <= 53; x++) {
            for (int k = GROUND + 1; k < GROUND + 34; k++) b.set(x, k, y, "air");
            b.set(x, GROUND, y, "grass_block");
            for (int k = GROUND - 3; k < GROUND; k++) b.set(x, k, y, "dirt");
        }
        for (int y = 0; y < 34; y++) for (int x = 1; x < 42; x++) if (onRoad(x + 0.5, y + 0.5, 0)) {
            b.set(x, GROUND, y, paving(x, team, y));
            busy[x + 2][y + 3] = true;
        }
        for (int y = 3; y < 7; y++) for (int x = 42; x < 45; x++) road(b, busy, team, x, y);
        for (int y = 3; y < 19; y++) for (int x = 41; x < 45; x++) road(b, busy, team, x, y);
        int parity = 0;
        Track.Spot before = null;
        for (Track.Spot s : track.spots) {
            boolean next = before != null && before.size() == s.size() && (before.y() == s.y() && s.x() == before.x() + s.size() || before.x() == s.x() && s.y() == before.y() + s.size());
            parity = next ? 1 - parity : (s.x() / 3 + s.y() / 3) & 1;
            before = s;
            pad(b, s, parity == 1);
            for (int y = 0; y < s.size(); y++) for (int x = 0; x < s.size(); x++) busy[s.x() + x + 2][s.y() + y + 3] = true;
        }
        for (int y = -2; y <= 35; y++) for (int x = -1; x <= 48; x++) {
            if (busy[x + 2][y + 3] || x >= 38 && y >= 20) continue;
            double q = hash(x, team, y, 81);
            if (q < 0.32) b.fill(x, GROUND + 1, y, GARDEN.pick(hash(x, 5, y, 82)));
            else if (q < 0.40) b.fill(x, GROUND + 1, y, FLOWERS.pick((hash(x / 4, 1, y / 4, 83) + hash(x, 2, y, 84) * 0.3) % 1));
            else if (q < 0.415) b.fill(x, GROUND + 1, y, "flowering_azalea");
        }
        edge(b, busy);
        portal(b, team);
        new Castle(b, team == 0 ? "blue" : "red").build();
        lamps(b, busy);
    }

    /** Дорога в основном земляная, гравий лежит пятнами. */
    private String paving(int x, int salt, int y) {
        return (patch.at(x / 4.5 + salt * 31, y / 4.5) > 0.22 ? ROAD_WORN : ROAD).at(x, salt, y);
    }

    private void road(Brush b, boolean[][] busy, int team, int x, int y) {
        b.set(x, GROUND, y, paving(x, team, y));
        busy[x + 2][y + 3] = true;
    }

    /** Клетка под башню: светлая или тёмная, как поле в шашках. */
    private void pad(Brush b, Track.Spot s, boolean dark) {
        int n = s.size();
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            boolean corner = (x == 0 || x == n - 1) && (y == 0 || y == n - 1), mid = x == n / 2 && y == n / 2, ring = x == 0 || y == 0 || x == n - 1 || y == n - 1;
            String k = dark ? "green_terracotta" : "grass_block";
            if (n == 5 && ring) k = corner ? "mossy_stone_bricks" : "green_terracotta";
            else if (n == 5) k = mid ? "chiseled_stone_bricks" : "grass_block";
            else if (mid) k = dark ? "mossy_cobblestone" : "cobblestone";
            b.set(s.x() + x, GROUND, s.y() + y, k);
        }
    }

    /** Низкая каменная ограда по краю лужайки. */
    private void edge(Brush b, boolean[][] busy) {
        for (int x = 0; x <= 38; x++) for (int y : new int[] {-2, 35}) post(b, x, y, x % 9 == 4);
        for (int y = 10; y <= 34; y++) post(b, -1, y, y % 9 == 4);
        for (int x = 39; x <= 48; x++) post(b, x, -2, x % 9 == 4);
        for (int y = -1; y <= 18; y++) post(b, 49, y, y % 9 == 4);
    }

    private void post(Brush b, int x, int y, boolean lamp) {
        boolean moss = hash(x, 3, y, 91) < 0.45;
        b.set(x, GROUND, y, moss ? "mossy_cobblestone" : "cobblestone");
        b.set(x, GROUND + 1, y, (moss ? "mossy_" : "") + "cobblestone_wall");
        if (lamp) {
            b.set(x, GROUND + 1, y, "chiseled_stone_bricks");
            b.set(x, GROUND + 2, y, "lantern");
        }
    }

    /** Фонари на поворотах, где нет клеток. */
    private void lamps(Brush b, boolean[][] busy) {
        int[][] at = {{40, 8}, {40, 14}, {7, 14}, {7, 19}, {3, 14}, {3, 31}, {7, 31}, {36, 26}, {36, 31}, {24, 20 + 2}};
        for (int[] p : at) {
            if (busy[p[0] + 2][p[1] + 3]) continue;
            b.set(p[0], GROUND, p[1], "stone_bricks");
            b.set(p[0], GROUND + 1, p[1], "stone_brick_wall");
            b.set(p[0], GROUND + 2, p[1], "dark_oak_fence");
            b.set(p[0], GROUND + 3, p[1], "dark_oak_fence");
            b.set(p[0], GROUND + 4, p[1], "lantern");
        }
    }

    /** Откуда выходят мобы: тоннель в скале с порталом, над ним маяк цвета врага. */
    private void portal(Brush b, int team) {
        Mix frame = new Mix(12, "blackstone", 4, "polished_blackstone_bricks", 4, "cracked_polished_blackstone_bricks", 2, "crying_obsidian", 1.3, "gilded_blackstone", 0.5);
        for (int x = -9; x <= 0; x++) for (int y = 0; y <= 9; y++) for (int k = 0; k <= 8; k++) {
            boolean hole = y >= 3 && y <= 6 && k >= 1 && k <= 5 || (y == 4 || y == 5) && k == 6;
            if (k == 0) {
                if (y >= 3 && y <= 6) b.set(x, GROUND, y, x < -3 ? "blackstone" : paving(x, team, y));
                continue;
            }
            if (hole) b.set(x, GROUND + k, y, x == -4 ? "nether_portal[axis=z]" : x < -4 ? "black_concrete" : "air");
            else if (y >= 1 && y <= 8 && k <= 7 && !(k == 7 && (y == 1 || y == 8)) || !b.get(x, GROUND + k, y).equals("air")) b.set(x, GROUND + k, y, frame.at(x, k, y));
        }
        // клыки и огни по бокам входа
        for (int y : new int[] {1, 8}) {
            for (int k = 1; k <= 4; k++) b.set(1, GROUND + k, y, k == 4 ? "polished_blackstone_wall" : "polished_blackstone_bricks");
            b.set(1, GROUND + 5, y, "soul_lantern");
        }
        for (int y = 3; y <= 6; y++) b.set(1, GROUND + 7, y, y == 3 || y == 6 ? "polished_blackstone_brick_slab" : "polished_blackstone_bricks");
        b.set(1, GROUND + 6, 3, "polished_blackstone_brick_stairs[facing=north,half=top]");
        b.set(1, GROUND + 6, 6, "polished_blackstone_brick_stairs[facing=south,half=top]");
        // маяк на вершине скалы
        int bx = -8, bz = 5, top = GROUND;
        for (int y = v.y0 + v.h - 1; y > GROUND; y--) if (!b.get(bx, y, bz).equals("air")) {
            top = y;
            break;
        }
        b.box(bx - 1, top - 1, bz - 1, bx + 1, top - 1, bz + 1, "iron_block");
        b.box(bx - 1, top, bz - 1, bx + 1, top, bz + 1, "polished_blackstone_bricks");
        b.set(bx, top, bz, "beacon");
        b.set(bx, top + 1, bz, team == 0 ? "red_stained_glass" : "blue_stained_glass");
    }

    /** Мост через реку между замками. На нём все собираются перед матчем. */
    private void bridge() {
        for (int x = 54; x <= 61; x++) for (int z = 26; z <= 31; z++) {
            double q = Math.abs(x + 0.5 - AXIS);
            int y = GROUND + (q < 2 ? 1 : 0);
            boolean rail = z == 26 || z == 31;
            v.set(x, y, z, rail ? "stone_bricks" : x == 54 || x == 61 || q < 1 ? "stripped_dark_oak_log[axis=z]" : "spruce_planks");
            if (q < 2) v.set(x, GROUND, z, "stone_bricks");
            else if (q < 3 && !rail) v.set(x, y + 1, z, "spruce_slab");
            if (rail) {
                v.set(x, y + 1, z, "stone_brick_wall");
                if (q > 3 || q < 1) v.set(x, y + 2, z, "lantern");
            }
        }
        for (int x = 55; x <= 60; x++) for (int z : new int[] {26, 31}) v.set(x, GROUND - 1, z, x == 55 || x == 60 ? "stone_bricks" : "stone_brick_slab[type=top]");
        // дорожка от моста к лужайкам
        for (int team = 0; team < 2; team++) {
            Brush b = brush(team);
            for (int z = 18; z <= 24; z++) for (int x = 54; x <= 56; x++) if (!Blocks.name(b.get(x, GROUND, z)).equals("water")) b.set(x, GROUND, z, paving(x, 3, z));
        }
    }

    // ---------- лес ----------

    private void forest() {
        List<int[]> put = new ArrayList<>();
        for (int i = 0; i < 5200; i++) {
            int x = v.x0 + 5 + (int) (hash(i, 1, 0, 101) * (v.w - 10)), z = v.z0 + 5 + (int) (hash(i, 2, 0, 101) * (v.d - 10));
            if (x > -7 && x < AXIS * 2 + 6 && z > -8 && z < 47) continue;
            int h = height(x, z);
            String g = Blocks.name(v.get(x, h, z));
            if (!g.equals("grass_block") && !g.equals("moss_block") && !g.equals("coarse_dirt") && !g.equals("snow_block")) continue;
            if (Math.abs(height(x + 1, z) - height(x - 1, z)) > 3 || Math.abs(height(x, z + 1) - height(x, z - 1)) > 3) continue;
            double wood = patch.fbm(x / 26.0 + 3, z / 26.0, 2);
            if (hash(i, 3, 0, 101) > 0.42 + wood * 1.1) continue;
            double gap = h > 80 ? 3.6 : 4.4;
            boolean close = false;
            for (int[] p : put) if (Math.hypot(p[0] - x, p[1] - z) < gap) {
                close = true;
                break;
            }
            if (close) continue;
            put.add(new int[] {x, z});
            double k = hash(i, 4, 0, 101);
            if (h > 78 || h > 70 && k < 0.6) Plants.spruce(v, x, h + 1, z, i);
            else if (k < 0.12) Plants.bigOak(v, x, h + 1, z, i);
            else if (k < 0.34) Plants.birch(v, x, h + 1, z, i);
            else if (k < 0.44 && wood > 0) Plants.cherry(v, x, h + 1, z, i);
            else Plants.oak(v, x, h + 1, z, i);
        }
        for (int i = 0; i < 90; i++) {
            int x = v.x0 + 8 + (int) (hash(i, 1, 0, 111) * (v.w - 16)), z = v.z0 + 8 + (int) (hash(i, 2, 0, 111) * (v.d - 16));
            if (x > -6 && x < AXIS * 2 + 5 && z > -7 && z < 40) continue;
            Plants.rock(v, x, height(x, z) + 0.4, z, 1 + hash(i, 3, 0, 111) * 2, i + 200);
        }
        // пара деревьев на берегу у замков
        Plants.cherry(v, 50, height(50, -8) + 1, -8, 301);
        Plants.cherry(v, AXIS * 2 - 1 - 50, height(AXIS * 2 - 1 - 50, -8) + 1, -8, 302);
        Plants.birch(v, 52, GROUND + 1, 6, 303);
        Plants.birch(v, AXIS * 2 - 1 - 52, GROUND + 1, 6, 304);
        Plants.birch(v, 52, GROUND + 1, 14, 305);
        Plants.birch(v, AXIS * 2 - 1 - 52, GROUND + 1, 14, 306);
    }
}
