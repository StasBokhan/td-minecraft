package td.map;

import static td.map.Noise.hash;

import java.util.List;
import java.util.Map;
import td.core.Track;

/**
 * Карта «Киберпанк»: широкая эстакада петляет между крышами ночного города высоко над смогом.
 * Мобы выходят из кольца портала, в конце дороги башня корпорации. Вокруг небоскрёбы, и дальше за край карты город до горизонта.
 */
public final class Cyber extends Realm {
    /** Ось симметрии, уровень улиц, полотно эстакады, ворота башни. */
    private static final int AXIS = 130, GROUND = 50, DECK = 86, GX = 93, GZ = 60;
    private static final int X0 = -48, Z0 = -56, D = 232;
    /** Полуширина эстакады вместе с обочинами, на которых стоят башни. */
    private static final double WIDE = 9.6;

    /** Осевая линия дороги от портала до ворот. */
    private static final double[][] LINE = {
        {8.5, 114.5}, {8.5, 103.4}, {8.5, 92.3}, {8.5, 81.2}, {8.5, 70.1}, {8.5, 58.9}, {8.5, 47.8}, {8.5, 36.7}, {8.5, 25.6}, {8.5, 14.5}, {9.26, 10.67}, {11.43, 7.43},
        {14.67, 5.26}, {18.5, 4.5}, {34.5, 4.5}, {38.33, 5.26}, {41.57, 7.43}, {43.74, 10.67}, {44.5, 14.5}, {44.5, 25.9}, {44.5, 37.4}, {44.5, 48.8}, {44.5, 60.2},
        {44.5, 71.6}, {44.5, 83.1}, {44.5, 94.5}, {45.26, 98.33}, {47.43, 101.57}, {50.67, 103.74}, {54.5, 104.5}, {70.5, 104.5}, {74.33, 103.74}, {77.57, 101.57},
        {79.74, 98.33}, {80.5, 94.5}, {80.5, 82.5}, {80.5, 70.5}, {81.26, 66.67}, {83.43, 63.43}, {86.67, 61.26}, {90.5, 60.5}, {93, 60.5},
    };
    /** Клетки: угол и сторона, по порядку от портала к замку. */
    private static final int[][] SPOTS = {
        {1, 104, 3}, {13, 98, 5}, {1, 95, 3}, {13, 92, 3}, {13, 83, 3}, {-1, 80, 5}, {1, 74, 3}, {13, 74, 3}, {1, 65, 3}, {13, 58, 5}, {1, 56, 3}, {13, 52, 3},
        {1, 46, 3}, {13, 43, 3}, {-1, 36, 5}, {13, 33, 3}, {1, 30, 3}, {13, 20, 5}, {1, 21, 3}, {13, 14, 3}, {1, 11, 3}, {10, -2, 3}, {19, 9, 3}, {22, -6, 5},
        {30, -3, 3}, {43, 0, 3}, {33, 11, 5}, {49, 13, 3}, {37, 19, 3}, {49, 25, 5}, {37, 28, 3}, {49, 33, 3}, {37, 38, 3}, {49, 42, 3}, {35, 45, 5}, {49, 52, 3},
        {37, 53, 3}, {37, 62, 3}, {49, 65, 5}, {37, 72, 3}, {49, 73, 3}, {37, 81, 3}, {49, 87, 5}, {37, 91, 3}, {50, 95, 3}, {41, 104, 3}, {54, 109, 3}, {59, 95, 5},
        {63, 109, 3}, {67, 97, 3}, {75, 108, 3}, {82, 103, 5}, {73, 94, 3}, {85, 96, 3}, {85, 86, 3}, {71, 81, 5}, {85, 76, 3}, {73, 75, 3},
    };

    public static final Track TRACK = Track.of("cyber", "Киберпанк", LINE, SPOTS);

    private static final String[] NEON = {"cyan", "magenta", "yellow", "lime", "orange", "light_blue", "pink"};

    /** Здания половины карты: углы, верх, вид фасада, цвет неона. Между петлями дороги низкие, вокруг небоскрёбы. */
    private static final int[][] BLOCKS = {
        {20, 16, 33, 30, 83, 1, 1}, {20, 33, 33, 48, 80, 0, 0}, {21, 51, 33, 66, 84, 4, 4}, {20, 69, 33, 84, 79, 2, 5}, {20, 87, 33, 101, 83, 1, 3}, {20, 104, 33, 118, 81, 0, 6}, {20, 122, 33, 139, 112, 3, 1},
        {56, 77, 69, 92, 82, 0, 2}, {56, 59, 69, 74, 79, 1, 0}, {57, 41, 69, 56, 84, 2, 1}, {56, 22, 69, 38, 81, 4, 6}, {56, 4, 69, 19, 84, 0, 3}, {72, 30, 90, 47, 83, 1, 4}, {72, 8, 90, 27, 98, 3, 0},
        {93, 81, 108, 97, 82, 2, 6}, {93, 100, 111, 118, 80, 0, 1}, {111, 81, 118, 94, 78, 1, 2},
        {-21, -12, -4, 6, 150, 0, 0}, {-20, 10, -4, 27, 128, 3, 1}, {-22, 31, -4, 50, 166, 2, 5}, {-19, 54, -4, 72, 118, 1, 4}, {-22, 76, -4, 94, 142, 4, 3}, {-20, 98, -4, 116, 158, 0, 6}, {-21, 121, -4, 141, 126, 3, 2},
        {-44, -20, -26, 0, 118, 1, 2}, {-45, 5, -26, 25, 172, 2, 0}, {-44, 29, -26, 49, 134, 0, 1}, {-45, 54, -24, 72, 150, 4, 6}, {-44, 77, -26, 97, 112, 3, 4}, {-45, 101, -25, 122, 168, 2, 3}, {-44, 127, -25, 146, 130, 0, 5},
        {-18, -34, 0, -16, 136, 4, 1}, {4, -30, 22, -10, 160, 3, 0}, {26, -28, 44, -10, 122, 0, 6}, {48, -26, 66, -8, 148, 2, 2}, {70, -24, 90, -4, 170, 3, 1}, {94, -22, 112, -2, 132, 1, 3}, {115, -18, 127, 2, 112, 0, 0},
        {93, 4, 110, 22, 118, 4, 5}, {112, 8, 127, 24, 102, 2, 1}, {93, 25, 111, 40, 98, 0, 2}, {114, 27, 127, 40, 92, 1, 4},
        {-20, -54, 0, -38, 170, 0, 3}, {6, -54, 26, -36, 130, 2, 4}, {30, -54, 50, -34, 174, 3, 5}, {55, -54, 76, -32, 126, 1, 0}, {80, -54, 100, -30, 150, 0, 1}, {104, -54, 126, -28, 176, 2, 6},
        {-1, 129, 17, 146, 140, 2, 0}, {36, 118, 52, 136, 132, 3, 4}, {56, 118, 74, 136, 152, 0, 1}, {78, 118, 96, 138, 120, 4, 2}, {99, 124, 112, 141, 108, 1, 0},
        {-44, 150, -24, 172, 150, 3, 1}, {-20, 150, 0, 172, 120, 0, 2}, {4, 150, 26, 172, 172, 2, 3}, {30, 142, 50, 162, 110, 1, 6}, {54, 142, 76, 164, 166, 3, 0}, {80, 143, 100, 164, 140, 0, 4}, {104, 146, 126, 168, 160, 2, 1},
    };

    private Cyber() {
        super("cyber", "Киберпанк", "Эстакада над смогом ночного мегаполиса: неон, рекламные экраны, летающие машины и башни корпораций", "pearlescent_froglight", TRACK, AXIS, X0, 48, Z0, 150, D);
        floor = 46;
        south = 200;
        north = -80;
        ceiling = 240;
        time = 11200;
        dusk = 12700;
        storm = true;
        look = new Point(GX - 5, DECK + 25, GZ - 6, 58, 24);
        rest = new Point(AXIS, PLAZA + 1, 107, 180, -2);
        sky = new Point(GX + 14, DECK + 44, GZ, 0, 0);
        guards = new Point[] {new Point(GX + 1.4, DECK + 17, GZ - 2.5, 90, 10), new Point(GX + 1.4, DECK + 17, GZ + 3.5, 90, 10)};
    }

    public static Cyber build() {
        Cyber m = new Cyber();
        for (int team = 0; team < 2; team++) m.lane(m.brush(team), team);
        m.plaza();
        m.v.connect();
        return m;
    }

    @Override
    public String biome(int x, int z) {
        return "td:cyber";
    }

    @Override
    public List<String> biomes() {
        return List.of("td:cyber");
    }

    @Override
    public double roadY(double s) {
        return DECK;
    }

    @Override
    public int spotY(int spot) {
        return DECK;
    }

    /** За краем карты кварталы до горизонта. */
    @Override
    public void beyond(int x, int z, Column c) {
        int gx = Math.floorDiv(x, 26), gz = Math.floorDiv(z, 26), lx = Math.floorMod(x, 26), lz = Math.floorMod(z, 26);
        c.fill(48, 49, "black_concrete");
        if (lx >= 18 || lz >= 18) {
            c.fill(GROUND, GROUND, (lx == 21 || lz == 21) && (lx + lz) % 6 < 3 ? "white_concrete" : "gray_concrete");
            return;
        }
        double tall = hash(gx, 1, gz, 1101);
        int top = GROUND + 22 + (int) (tall * tall * 118), style = (int) (hash(gx, 2, gz, 1101) * 5), n = (int) (hash(gx, 3, gz, 1101) * NEON.length);
        boolean ex = lx == 0 || lx == 17, ez = lz == 0 || lz == 17;
        if (!ex && !ez) {
            c.fill(GROUND, top, "black_concrete");
            if (lx == 8 && lz == 8 && tall > 0.6) c.fill(top + 1, top + 14, "iron_bars");
            return;
        }
        for (int y = GROUND; y <= top; y++) c.fill(y, y, facade(style, ex ? lz : lx, 18, y, NEON[n], gx * 31 + gz + (ex ? lx : 40 + lz)));
    }

    // ---------- половина карты ----------

    private void lane(Brush b, int team) {
        String color = team == 0 ? "blue" : "red";
        streets(b);
        for (int i = 0; i < BLOCKS.length; i++) {
            int[] q = BLOCKS[i];
            tower(b, q[0], q[1], q[2], q[3], q[4], q[5], NEON[q[6]], 1110 + i);
            if (q[4] > 86) crown(b, q, i);
        }
        deck(b);
        for (int i = 0; i < track.spots.size(); i++) pad(b, track.spots.get(i), DECK, NEON[i % 2] + "_concrete", "polished_deepslate", "polished_andesite", "smooth_stone");
        gate(b);
        headquarters(b, color);
        nightlife(b);
        roofs(b, team);
        adverts(b, team);
        unuse();
        furniture(b);
        traffic(b);
        clear(b, 20, 14);
    }

    // ---------- город ----------

    private void streets(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            b.set(x, 48, z, "black_concrete");
            b.set(x, 49, z, "black_concrete");
            boolean line = far[c] < 0.7 && Math.floorMod((int) along[c], 8) < 4 || far[c] > 6 && far[c] < 6.8;
            b.set(x, GROUND, z, line ? "white_concrete" : far[c] < 7 ? "gray_concrete" : (x + z & 1) == 0 ? "smooth_stone" : "polished_andesite");
        }
    }

    /** Уличные фонари и свет витрин: вниз тоже можно слететь. */
    private void nightlife(Brush b) {
        for (int z = Z0 + 4; z < Z0 + D - 4; z += 9) for (int x = X0 + 4; x < AXIS - 2; x += 9) {
            if (!b.get(x, GROUND + 1, z).equals("air")) continue;
            boolean lamp = hash(x, 0, z, 1105) < 0.45 && far[cell(x, z)] > 4;
            if (lamp) {
                for (int k = 1; k <= 4; k++) b.set(x, GROUND + k, z, "polished_deepslate_wall");
                b.set(x, GROUND + 5, z, hash(x, 1, z, 1105) < 0.5 ? "pearlescent_froglight" : "ochre_froglight");
            } else {
                b.set(x, GROUND + 6, z, "light[level=13]");
                String n = NEON[(int) (hash(x, 2, z, 1105) * NEON.length)] + "_concrete";
                for (int k = 0; k < 3; k++) if (b.get(x + k, GROUND + 1, z).equals("air")) b.set(x + k, GROUND, z, n);
            }
        }
    }

    /** Рисунок стены: u место вдоль стены шириной n. Этажи по четыре блока. */
    private static String facade(int style, int u, int n, int y, String neon, int salt) {
        int f = Math.floorDiv(y - GROUND, 4), r = Math.floorMod(y - GROUND, 4);
        double lit = hash(f, u / 4, style, salt);
        boolean corner = u == 0 || u == n - 1;
        switch (style) {
            case 0 -> { // конторы: крупные окна между столбами
                if (corner) return neon + "_concrete";
                if (r == 0) return "gray_concrete";
                if (u % 4 == 0) return "light_gray_concrete";
                return lit < 0.05 ? "pearlescent_froglight" : lit < 0.2 ? "white_concrete" : lit < 0.32 ? "light_blue_concrete" : lit < 0.4 ? "yellow_concrete" : lit < 0.7 ? "cyan_terracotta" : "black_concrete";
            }
            case 1 -> { // старый жилой дом: маленькие окна
                if (r == 0 && f % 3 == 0) return "polished_deepslate";
                if (u % 3 == 1 && (r == 1 || r == 2) && !corner) return lit < 0.06 ? "ochre_froglight" : lit < 0.36 ? "yellow_concrete" : lit < 0.5 ? "orange_concrete" : "black_concrete";
                return "deepslate_tiles";
            }
            case 2 -> { // светлые пояса, иногда этаж горит целиком
                boolean whole = hash(f, 0, 0, salt) < 0.17;
                if (corner) return "light_gray_concrete";
                if (r == 0) return whole ? neon + "_concrete" : "light_gray_concrete";
                return whole ? u % 5 == 2 ? "sea_lantern" : "white_concrete" : lit < 0.12 ? "light_blue_concrete" : "blue_terracotta";
            }
            case 3 -> { // стекло: цвет плавно меняется с высотой, наискось бежит неон
                if (corner || Math.floorMod(u + y, 24) == 0) return neon + "_concrete";
                if (r == 0) return "black_concrete";
                int up = (y - GROUND) / 26;
                return lit < 0.04 ? "verdant_froglight" : lit < 0.16 ? "light_blue_concrete" : up < 1 ? "blue_terracotta" : up < 2 ? "blue_concrete" : up < 3 ? "purple_concrete" : "magenta_terracotta";
            }
            default -> { // промзона: кирпич и трубы
                if (u % 7 == 3) return "waxed_oxidized_copper";
                if (u % 7 == 4) return "waxed_weathered_copper";
                if (r == 0) return "polished_blackstone";
                return u % 7 == 1 && r == 2 ? lit < 0.4 ? "orange_concrete" : "black_concrete" : "polished_blackstone_bricks";
            }
        }
    }

    private void tower(Brush b, int xa, int za, int xb, int zb, int top, int style, String neon, int salt) {
        for (int y = GROUND + 1; y <= top; y++) for (int z = za; z <= zb; z++) for (int x = xa; x <= xb; x++) {
            boolean ex = x == xa || x == xb, ez = z == za || z == zb;
            b.set(x, y, z, y == top ? "gray_concrete" : ex ? facade(style, z - za, zb - za + 1, y, neon, salt + (x == xa ? 0 : 1)) : ez ? facade(style, x - xa, xb - xa + 1, y, neon, salt + (z == za ? 2 : 3)) : "black_concrete");
        }
        for (int z = za; z <= zb; z++) for (int x = xa; x <= xb; x++) if (x == xa || x == xb || z == za || z == zb) b.set(x, top + 1, z, "polished_deepslate_slab");
        if (style == 0 || style == 3) for (int y = GROUND + 14; y < top; y += 9) for (int x : new int[] {xa - 1, xb + 1}) for (int z : new int[] {za - 1, zb + 1}) b.fill(x, y, z, "light[level=13]"); // подсветка неоновых рёбер
        for (int x = xa + 2; x < xb; x += 4) for (int z : new int[] {za - 1, zb + 1}) b.fill(x, GROUND + 3, z, "light[level=11]"); // витрины внизу
    }

    /** Верх небоскрёба: уступ, мачта с красным огнём. */
    private void crown(Brush b, int[] q, int i) {
        int xa = q[0] + 4, xb = q[2] - 4, za = q[1] + 4, zb = q[3] - 4, top = q[4], cx = (xa + xb) / 2, cz = (za + zb) / 2, up = 4 + (int) (hash(i, 1, 0, 1121) * 7);
        String neon = NEON[q[6]] + "_concrete";
        for (int y = top + 1; y <= top + up; y++) for (int z = za; z <= zb; z++) for (int x = xa; x <= xb; x++) {
            boolean e = x == xa || x == xb || z == za || z == zb;
            b.set(x, y, z, e && (y == top + up || y == top + 1) ? neon : e && (x + z) % 3 == 0 ? "gray_concrete" : "black_concrete");
        }
        for (int x : new int[] {xa - 1, xb + 1}) for (int z : new int[] {za - 1, zb + 1}) b.fill(x, top + up, z, "light[level=14]");
        int mast = 6 + (int) (hash(i, 2, 0, 1121) * 9);
        for (int k = 1; k <= mast; k++) b.set(cx, top + up + k, cz, k < 3 ? "iron_block" : "iron_bars");
        b.set(cx, top + up + mast + 1, cz, "red_concrete");
        b.set(cx, top + up + mast + 2, cz, "light[level=15]");
    }

    // ---------- эстакада ----------

    private void deck(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < GX; x++) {
            int c = cell(x, z);
            double f = far[c], s = along[c];
            if (f > WIDE) continue;
            boolean edge = f > WIDE - 0.95, start = s <= 0.1 && f > ROAD;
            String neon = side(x + 0.5, z + 0.5, s) > 0 ? "cyan_concrete" : "magenta_concrete", t;
            if (f < ROAD) t = f < 0.6 && Math.floorMod((int) s, 8) < 4 ? "yellow_concrete" : hash(x, 0, z, 1131) < 0.14 ? "black_concrete" : "gray_concrete";
            else if (f < CURB) t = start ? "polished_blackstone" : Math.floorMod((int) s, 7) == 0 ? "sea_lantern" : "white_concrete";
            else if (edge) t = neon;
            else t = Math.floorMod((int) s, 16) == 0 ? neon : (x & 3) == 0 || (z & 3) == 0 ? "polished_deepslate" : "deepslate_tiles";
            b.set(x, DECK, z, t);
            b.set(x, DECK - 1, z, edge ? "black_concrete" : "gray_concrete");
            if (edge) b.set(x, DECK - 2, z, neon);
            if (f < 3) for (int k = 2; k <= 4; k++) b.set(x, DECK - k, z, k == 4 ? "light_gray_concrete" : "gray_concrete");
            for (int k = 1; k <= 6; k++) b.set(x, DECK + k, z, "air");
            if (edge && gap[c] > 1) b.set(x, DECK + 1, z, "light_gray_stained_glass_pane");
        }
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < GX; x++) { // свет вдоль кромки снизу и сверху
            int c = cell(x, z);
            if (far[c] > WIDE + 0.2 && far[c] <= WIDE + 1.2 && Math.floorMod(x * 3 + z * 5, 7) == 0) b.fill(x, DECK - 1, z, "light[level=14]");
            else if (far[c] > 7.4 && far[c] < 8.4 && gap[c] > 1 && Math.floorMod(x * 5 + z * 3, 11) == 0) b.fill(x, DECK + 3, z, "light[level=13]");
            else if (far[c] < 1 && Math.floorMod((int) along[c], 6) == 0) b.fill(x, DECK + 5, z, "light[level=12]");
        }
        for (double s = 8; s < track.length - 12; s += 23) { // опоры
            double[] p = track.at(s);
            int px = (int) Math.floor(p[0]), pz = (int) Math.floor(p[1]);
            for (int y = GROUND + 1; y < DECK - 4; y++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) b.set(px + dx, y, pz + dz, y % 9 == 0 ? "cyan_concrete" : dx != 0 && dz != 0 ? "light_gray_concrete" : "gray_concrete");
            for (double o = -8; o <= 8; o += 0.5) for (int k = 2; k <= (Math.abs(o) < 5 ? 5 : 4); k++) for (int w = 0; w < 2; w++) b.fill((int) Math.floor(p[0] - p[3] * o + p[2] * w), DECK - k, (int) Math.floor(p[1] + p[2] * o + p[3] * w), "light_gray_concrete");
        }
    }

    /** С какой стороны дороги точка: больше нуля справа по ходу. */
    private double side(double x, double z, double s) {
        double[] p = track.at(s);
        return p[2] * (z - p[1]) - p[3] * (x - p[0]);
    }

    /** Портал: кольцо на краю эстакады, из него тянутся кабели. */
    private void gate(Brush b) {
        double cx = 8.5, cy = DECK + 6.5;
        for (int y = DECK - 3; y <= DECK + 16; y++) for (int x = -2; x <= 18; x++) for (int z = 116; z <= 119; z++) {
            double dx = x + 0.5 - cx, dy = y + 0.5 - cy, q = Math.hypot(dx, dy), a = Math.atan2(dy, dx);
            if (q > 9.4) continue;
            boolean mid = z == 117 || z == 118;
            if (q < 6.4) {
                if (y > DECK) b.set(x, y, z, z == 117 ? "nether_portal[axis=x]" : "air");
            } else if (q < 7.3) b.set(x, y, z, "magenta_concrete");
            else if (q < 8.5) b.set(x, y, z, Math.floorMod((int) Math.floor(a / Math.PI * 12), 3) == 0 ? "cyan_concrete" : mid ? "gray_concrete" : "polished_deepslate");
            else if (mid) b.set(x, y, z, Math.floorMod((int) Math.floor(a / Math.PI * 12), 3) == 1 ? "iron_block" : "black_concrete");
        }
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            int x = (int) Math.floor(cx + Math.cos(a) * 5.6), y = (int) Math.floor(cy + Math.sin(a) * 5.6);
            if (y > DECK) b.set(x, y, 115, "light[level=14]");
        }
        for (int s = -1; s <= 1; s += 2) { // мачты и кабели по бокам
            int x = 8 + s * 10;
            for (int y = GROUND + 1; y <= DECK + 20; y++) for (int dz = 0; dz < 2; dz++) b.set(x, y, 117 + dz, y > DECK && y % 5 == 0 ? "magenta_concrete" : "polished_blackstone");
            b.set(x, DECK + 21, 117, "end_rod");
            for (int k = 0; k < 4; k++) {
                double sag = k * 1.5;
                for (double t = 0; t <= 1; t += 0.08) b.fill((int) Math.floor(x - s * t * 2), (int) Math.floor(DECK + 18 - k * 4 - Math.sin(t * Math.PI) * (1 + sag * 0.3)), 118, "iron_chain[axis=x]");
            }
        }
    }

    // ---------- башня корпорации ----------

    private void headquarters(Brush b, String color) {
        String neon = color + "_concrete";
        int xa = GX, xb = 126, za = 43, zb = 78, roof = DECK + 15;
        for (int y = GROUND + 1; y <= roof; y++) for (int z = za; z <= zb; z++) for (int x = xa; x <= xb; x++) { // подиум
            boolean ex = x == xa || x == xb, ez = z == za || z == zb, e = ex || ez;
            int u = ex ? z - za : x - xa, n = ex ? zb - za : xb - xa, r = y - DECK;
            String m;
            if (!e) m = y == roof ? "polished_deepslate" : "black_concrete";
            else if (u == 0 || u == n || r == 1 || r == 14) m = neon;
            else if (r == 0 || r == 15 || r == 7) m = "light_gray_concrete";
            else if (u % 6 == 0) m = "gray_concrete";
            else if (r > 0) {
                double lit = hash(u / 6, r / 3, ex ? x : 2 + z, 1141);
                m = r % 7 == 6 || r % 7 == 2 ? "black_concrete" : u % 6 == 3 ? "gray_concrete" : lit < 0.1 ? "sea_lantern" : lit < 0.42 ? "light_blue_concrete" : lit < 0.6 ? "white_concrete" : "blue_terracotta";
            } else m = r % 9 == 0 ? neon : "gray_concrete";
            b.set(x, y, z, m);
        }
        lobby(b, color);
        // ворота шириной с дорогу: рама, силовое поле, эмблема
        for (int y = DECK + 1; y <= DECK + 8; y++) for (int z = GZ - 4; z <= GZ + 4; z++) {
            int o = Math.abs(z - GZ), k = y - DECK;
            boolean hole = o <= 2 && k <= 7 - (o == 2 ? 1 : 0);
            for (int x = xa; x <= xa + 4; x++) b.set(x, y, z, hole ? x == xa + 4 ? color + "_stained_glass" : "air" : x == xa ? o == 4 || k == 8 ? "white_concrete" : neon : "polished_deepslate");
            if (hole && o < 2 && k % 3 == 1) b.set(xa + 3, y, z, "light[level=14]");
            if (!hole && x(o, k)) b.set(xa - 1, y, z, "light[level=13]");
        }
        for (int x = xa; x <= xa + 4; x++) for (int z = GZ - 2; z <= GZ + 2; z++) b.set(x, DECK, z, z == GZ ? "yellow_concrete" : "gray_concrete");
        String[] shield = {" ggggg ", "gcccccg", "gcwwwcg", "gcwgwcg", "gccwccg", " gcccg ", "  ggg  "};
        for (int i = 0; i < 7; i++) for (int j = 0; j < 7; j++) {
            char k = shield[i].charAt(j);
            if (k != ' ') b.set(xa - 1, DECK + 16 - i, GZ - 3 + j, k == 'c' ? neon : k == 'w' ? "white_concrete" : "gold_block");
        }
        for (int s = -1; s <= 1; s += 2) for (int k : new int[] {11, 15}) b.set(xa - 2, DECK + k, GZ + s * 4, "light[level=15]");
        for (int s = -1; s <= 1; s += 2) { // боковые входы
            for (int y = DECK + 1; y <= DECK + 3; y++) for (int z = GZ + s * 9; z != GZ + s * 11; z += s) for (int x = xa; x <= xa + 5; x++) b.set(x, y, z, "air");
            for (int z = GZ + s * 9; z != GZ + s * 11; z += s) b.set(xa, DECK + 4, z, "white_concrete");
        }
        for (int z = za; z <= zb; z += 4) for (int y : new int[] {DECK + 3, DECK + 10}) b.fill(xa - 1, y, z, "light[level=12]");
        for (int x = xa + 3; x <= xb; x += 6) for (int z : new int[] {za - 1, zb + 1}) for (int y : new int[] {DECK + 3, DECK + 11}) b.fill(x, y, z, "light[level=12]");
        // сама башня: три уступа, светящиеся рёбра
        int[][] tier = {{99, 48, 121, 73, 30}, {102, 51, 118, 70, 26}, {105, 54, 115, 67, 18}};
        int y0 = roof;
        for (int t = 0; t < 3; t++) {
            int[] q = tier[t];
            for (int y = y0 + 1; y <= y0 + q[4]; y++) for (int z = q[1]; z <= q[3]; z++) for (int x = q[0]; x <= q[2]; x++) {
                boolean ex = x == q[0] || x == q[2], ez = z == q[1] || z == q[3];
                int u = ex ? z - q[1] : x - q[0], n = ex ? q[3] - q[1] : q[2] - q[0], r = y - y0;
                double lit = hash(u / 3, r / 4, t * 2 + (ex ? 1 : 0), 1142);
                b.set(x, y, z, y == y0 + q[4] ? ex || ez ? neon : "polished_deepslate" : !ex && !ez ? "black_concrete" : u == 0 || u == n || u == n / 2 || u == n / 2 + 1 && n % 2 == 1 ? neon : r % 4 == 0 ? "gray_concrete" : u % 3 == 0 ? "black_concrete" : lit < 0.05 ? "sea_lantern" : lit < 0.25 ? "white_concrete" : lit < 0.4 ? "light_blue_concrete" : "blue_terracotta");
            }
            for (int y = y0 + 5; y < y0 + q[4]; y += 8) { // свет у рёбер и посередине граней
                for (int x : new int[] {q[0] - 1, q[2] + 1}) for (int z : new int[] {q[1] - 1, q[3] + 1}) b.fill(x, y, z, "light[level=14]");
                for (int x : new int[] {q[0] - 1, q[2] + 1}) b.fill(x, y, (q[1] + q[3]) / 2, "light[level=14]");
                for (int z : new int[] {q[1] - 1, q[3] + 1}) b.fill((q[0] + q[2]) / 2, y, z, "light[level=14]");
            }
            y0 += q[4];
        }
        int cx = 110, cz = GZ;
        for (int i = 0; i < 4; i++) { // плавники на макушке
            int sx = i < 2 ? -1 : 1, sz = i % 2 == 0 ? -1 : 1;
            for (int k = 1; k <= 12; k++) b.set(cx + sx * Math.max(1, 5 - k / 3), y0 + k, cz + sz * Math.max(1, 6 - k / 3), k % 4 == 0 ? neon : "light_gray_concrete");
        }
        for (int k = 1; k <= 20; k++) b.set(cx, y0 + k, cz, k < 14 ? "iron_block" : "iron_bars");
        b.set(cx, y0 + 21, cz, neon);
        b.set(cx, y0 + 22, cz, "light[level=15]");
        // крыша подиума: сад, перила, посадочная площадка
        for (int z = za; z <= zb; z++) for (int x = xa; x <= xb; x++) if (x == xa || x == xb || z == za || z == zb) b.set(x, roof + 1, z, "light_gray_stained_glass_pane");
        for (int[] q : new int[][] {{95, 46}, {95, 75}, {124, 46}, {124, 75}}) planter(b, q[0], roof, q[1], q[0] + q[1]);
    }

    private static boolean x(int o, int k) {
        return o == 3 && k % 3 == 2 || o == 0 && k == 8;
    }

    /** Холл за воротами: стойка, колонны, лифты и дерево под потолком в двенадцать блоков. */
    private void lobby(Brush b, String color) {
        int xa = 98, xb = 121, za = 47, zb = 74, y0 = DECK;
        for (int y = y0; y <= y0 + 12; y++) for (int z = za; z <= zb; z++) for (int x = xa; x <= xb; x++) {
            boolean e = x == xa || x == xb || z == za || z == zb;
            b.set(x, y, z, y == y0 ? (x + z) % 6 == 0 ? "light_gray_concrete" : "polished_deepslate" : y == y0 + 12 ? (x % 5 == 0 && z % 5 == 0) ? "sea_lantern" : "gray_concrete" : e ? y == y0 + 1 || y == y0 + 11 ? color + "_concrete" : (x + z) % 5 == 0 ? "light_gray_concrete" : "gray_concrete" : "air");
        }
        for (int x : new int[] {103, 116}) for (int z : new int[] {52, 69}) for (int y = y0 + 1; y < y0 + 12; y++) {
            b.box(x, y, z, x + 1, y, z + 1, y % 4 == 0 ? color + "_concrete" : "light_gray_concrete");
            if (y % 4 == 0) b.fill(x - 1, y, z - 1, "light[level=13]");
        }
        b.box(107, y0 + 1, 57, 108, y0 + 1, 63, "polished_blackstone"); // стойка
        b.box(107, y0 + 2, 57, 107, y0 + 2, 63, color + "_carpet");
        for (int z = 58; z <= 62; z += 2) b.set(108, y0 + 2, z, "lectern[facing=west]");
        for (int s = -1; s <= 1; s += 2) { // диваны, лифты
            for (int i = 0; i < 4; i++) b.set(103 + i, y0 + 1, GZ + s * 11, "gray_wool_stairs[facing=" + (s > 0 ? "south" : "north") + "]");
            b.set(102, y0 + 1, GZ + s * 11, "potted_bamboo");
            for (int k = 1; k <= 3; k++) for (int i = 0; i < 2; i++) b.set(xb, y0 + k, GZ + s * (5 + i), "iron_block");
            b.set(xb - 1, y0 + 2, GZ + s * 4, "stone_button[face=wall,facing=west]");
            b.set(xb, y0 + 4, GZ + s * 5, "sea_lantern");
        }
        for (int z = za + 2; z < zb; z += 5) for (int x = xa + 2; x < xb; x += 5) b.fill(x, y0 + 4, z, "light[level=14]");
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 5; i++) for (int k = 0; k < 4; k++) b.set(xa + 7 + i, y0 + 3 + k, s < 0 ? za : zb, i == 0 || i == 4 || k == 0 || k == 3 ? "white_concrete" : (i + k) % 2 == 0 ? "cyan_concrete" : "light_blue_concrete"); // экраны на стенах
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) b.set(114 + dx, y0 + 1, GZ + dz, Math.abs(dx) == 2 || Math.abs(dz) == 2 ? "polished_blackstone" : "moss_block");
        for (int k = 2; k <= 6; k++) b.set(114, y0 + k, GZ, "cherry_log");
        Plants.ball(b, 114.5, y0 + 7.5, GZ + 0.5, 3.4, 2.2, new Mix(1143, "cherry_leaves[persistent=true]", 1), 1144);
    }

    // ---------- крыши, реклама, мебель ----------

    private void planter(Brush b, int x, int y, int z, int salt) {
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) b.set(x + dx, y + 1, z + dz, dx == 0 && dz == 0 ? "dirt" : "polished_blackstone_slab");
        for (int k = 2; k <= 4; k++) b.set(x, y + k, z, "cherry_log");
        Plants.ball(b, x + 0.5, y + 5.4, z + 0.5, 2.2, 1.7, new Mix(1151, "cherry_leaves[persistent=true]", 1), salt);
        b.fill(x + 1, y + 2, z + 1, "light[level=12]");
    }

    /** Низкие крыши между петлями дороги: сад, площадка для аэротакси, бассейн, баки и вентиляция. */
    private void roofs(Brush b, int team) {
        for (int i = 0; i < 17; i++) {
            int[] q = BLOCKS[i];
            if (q[4] > 86) continue;
            int y = q[4], xa = q[0] + 1, xb = q[2] - 1, za = q[1] + 1, zb = q[3] - 1, cx = (xa + xb) / 2, cz = (za + zb) / 2;
            switch (i % 5) {
                case 0 -> { // сад
                    for (int z = za; z <= zb; z++) for (int x = xa; x <= xb; x++) b.set(x, y, z, x == cx || z == cz ? "smooth_stone" : "moss_block");
                    for (int[] t : new int[][] {{xa + 2, za + 2}, {xb - 2, zb - 2}, {xb - 2, za + 2}}) if (y < 83) planter(b, t[0], y, t[1], i + t[0]);
                    for (int z = za; z <= zb; z++) for (int x = xa; x <= xb; x++) if (hash(x, i, z, 1161) < 0.2) b.fill(x, y + 1, z, hash(x, i, z, 1162) < 0.4 ? "pink_petals[flower_amount=4]" : "short_grass");
                    b.set(cx, y + 1, cz, "sea_lantern");
                }
                case 1 -> { // площадка аэротакси
                    for (int z = za; z <= zb; z++) for (int x = xa; x <= xb; x++) {
                        double d = Math.hypot(x - cx, z - cz);
                        b.set(x, y, z, d > 4.4 && d < 5.5 ? "yellow_concrete" : d <= 4.4 && (Math.abs(x - cx) == 2 && Math.abs(z - cz) <= 2 || z == cz && Math.abs(x - cx) < 2) ? "white_concrete" : "gray_concrete");
                    }
                    for (int[] t : new int[][] {{xa, za}, {xb, za}, {xa, zb}, {xb, zb}}) b.set(t[0], y + 1, t[1], "sea_lantern");
                    car(b, cx - 2, y + 1, cz - 1, true, "yellow");
                }
                case 2 -> { // вентиляция и бак
                    for (int k = 0; k < 3; k++) {
                        int x = xa + 1 + k * 4, z = za + 2;
                        b.box(x, y + 1, z, x + 2, y + 1, z + 2, "smooth_stone");
                        b.box(x, y + 2, z, x + 2, y + 2, z + 2, "iron_trapdoor[half=bottom]");
                    }
                    for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) for (int k = 1; k <= 6; k++) {
                        double d = Math.hypot(dx, dz);
                        if (k <= 2 ? Math.abs(dx) == 1 && Math.abs(dz) == 1 : d < 2.4) b.set(xb - 3 + dx, y + k, zb - 3 + dz, k <= 2 ? "iron_bars" : k == 6 ? "waxed_oxidized_cut_copper_slab" : k == 4 ? "waxed_weathered_copper" : "waxed_oxidized_copper");
                    }
                    for (int z = za + 6; z <= zb; z++) b.set(xa + 2, y + 1, z, "waxed_oxidized_copper");
                    b.fill(xa + 6, y + 3, za + 6, "light[level=11]");
                }
                case 3 -> { // бассейн с подсветкой
                    for (int z = za + 3; z <= zb - 3; z++) for (int x = xa + 2; x <= xb - 3; x++) {
                        boolean e = x == xa + 2 || x == xb - 3 || z == za + 3 || z == zb - 3;
                        b.set(x, y, z, e ? "smooth_quartz" : "water");
                        b.set(x, y - 1, z, (x + z) % 4 == 0 ? "sea_lantern" : "cyan_concrete");
                        if (e) b.set(x, y + 1, z, "smooth_quartz_slab");
                    }
                    for (int z = za + 4; z <= zb - 4; z += 3) {
                        b.set(xb - 1, y + 1, z, "white_wool_stairs[facing=east]");
                        b.set(xb - 1, y + 1, z + 1, "magenta_carpet");
                    }
                }
                default -> { // теплица и столики
                    for (int z = za + 2; z <= za + 8; z++) for (int x = xa + 1; x <= xb - 1; x++) {
                        boolean e = x == xa + 1 || x == xb - 1 || z == za + 2 || z == za + 8;
                        b.set(x, y, z, "moss_block");
                        for (int k = 1; k <= 3; k++) b.set(x, y + k, z, e ? (x + z) % 4 == 0 ? "light_gray_concrete" : "glass" : "air");
                        b.set(x, y + 4, z, (x + z) % 5 == 0 ? "sea_lantern" : "glass");
                        if (!e) b.set(x, y + 1, z, hash(x, i, z, 1163) < 0.3 ? "flowering_azalea" : hash(x, i, z, 1163) < 0.7 ? "fern" : "air");
                    }
                    for (int x = xa + 2; x < xb; x += 4) {
                        b.set(x, y + 1, zb - 1, "iron_bars");
                        b.set(x, y + 2, zb - 1, "white_carpet");
                        b.set(x + 1, y + 1, zb - 1, "gray_wool_stairs[facing=east]");
                    }
                    b.fill(cx, y + 3, zb - 2, "light[level=12]");
                }
            }
        }
        // слова на крышах: читаются с дороги
        word(b, team, "ЛАПША", 22, 84, 30, 'n', "orange");
        word(b, team, "НЕОН", 33, 81, 34, 'e', "magenta");
        word(b, team, "ОТЕЛЬ", 20, 80, 70, 'w', "light_blue");
        word(b, team, "ТАКСИ", 33, 84, 88, 'e', "yellow");
        word(b, team, "КИНО", 56, 80, 61, 'w', "pink");
        word(b, team, "РАМЕН", 56, 83, 79, 'w', "orange");
        word(b, team, "БАР 24/7", 56, 82, 24, 'w', "lime");
        word(b, team, "АПТЕКА", 90, 84, 32, 'e', "lime");
        word(b, team, "ШАУРМА", 69, 83, 78, 'e', "yellow");
    }

    private static final Map<Character, String> FONT = Map.ofEntries(Map.entry('А', ".##.#..######..##..#"), Map.entry('Б', "#####...###.#..####."), Map.entry('Е', "####..##.#..###"), Map.entry('И', "#..##..##.####.##..#"), Map.entry('К', "#..##.#.##..#.#.#..#"),
        Map.entry('Л', ".###.#.#.#.#.#.##..#"), Map.entry('М', "#...###.###.#.##...##...#"), Map.entry('Н', "#..##..######..##..#"), Map.entry('О', ".##.#..##..##..#.##."), Map.entry('П', "#####..##..##..##..#"), Map.entry('Р', "###.#..####.#...#..."),
        Map.entry('С', ".####...#...#....###"), Map.entry('Т', "###.#..#..#..#."), Map.entry('У', "#..##..#.###...####."), Map.entry('Ш', "#.#.##.#.##.#.##.#.######"), Map.entry('Ь', "#...#...###.#..####."), Map.entry(' ', ".........."),
        Map.entry('2', "###..#####..###"), Map.entry('4', "#.##.####..#..#"), Map.entry('7', "###..#.#..#..#."), Map.entry('/', "..#..#.#.#..#.."), Map.entry('Г', "####..#..#..#.."), Map.entry('Д', ".##..##..##.#####..#"));

    /** Вывеска: пять блоков в высоту, буквы неоновые на чёрном. at: куда смотрит. Отражённой стороне буквы рисуются задом наперёд, чтобы читались. */
    private static void word(Brush b, int team, String text, int x, int y, int z, char at, String neon) {
        int len = -1;
        for (char k : text.toCharArray()) len += FONT.get(k).length() / 5 + 1;
        boolean[][] on = new boolean[5][len];
        int u = 0;
        for (char k : text.toCharArray()) {
            String g = FONT.get(k);
            int w = g.length() / 5;
            for (int i = 0; i < g.length(); i++) on[i / w][u + i % w] = g.charAt(i) == '#';
            u += w + 1;
        }
        for (int i = -1; i <= len; i++) for (int r = -1; r <= 5; r++) {
            boolean rim = i < 0 || i == len || r < 0 || r == 5, lit = !rim && on[4 - r][team == 0 ? i : len - 1 - i], back = !rim && on[4 - r][team == 0 ? len - 1 - i : i];
            sign(b, x, y + 1 + r, z, at, i, len, 0, rim ? "gray_concrete" : lit ? neon + "_concrete" : "black_concrete");
            sign(b, x, y + 1 + r, z, at, i, len, -1, rim ? "gray_concrete" : back ? neon + "_concrete" : "black_concrete");
            if (i % 5 == 2 && (r == 2 || r == 4)) for (int out = -2; out <= 1; out += 3) sign(b, x, y + 1 + r, z, at, i, len, out, "light[level=15]");
            if (r == -1 && i % 6 == 0) for (int k = 1; k <= 2; k++) sign(b, x, y + 1 - k, z, at, i, len, 0, "iron_bars");
        }
    }

    /** Блок плоской вывески: i вдоль неё слева направо для смотрящего, out на сколько вынесен вперёд. */
    private static void sign(Brush b, int x, int y, int z, char at, int i, int len, int out, String block) {
        int px = at == 's' ? x + i : at == 'n' ? x + len - 1 - i : at == 'e' ? x + out : x - out, pz = at == 'w' ? z + i : at == 'e' ? z + len - 1 - i : at == 's' ? z + out : z - out;
        if (block.startsWith("light[")) b.fill(px, y, pz, block);
        else b.set(px, y, pz, block);
    }

    private static final Map<Character, String> INK = Map.of('m', "magenta", 'c', "cyan", 'y', "yellow", 'w', "white", 'p', "pink", 'o', "orange", 'r', "red", 'g', "lime", 'b', "light_blue", 'v', "purple");
    private static final String[][] ART = {
        {"................", "..m..........m..", "..mm........mm..", "..mpm......mpm..", "..mppmmmmmmppm..", "..mmmmmmmmmmmm..", "..mccmmmmmmccm..", "..mcwmmmmmmcwm..", "..mmmmmmmmmmmm..", "..mmmmmppmmmmm..", "..wmwmmmmmmwmw..", "...mmmwmmwmmm...", "....mmmwwmmm....", "......mmmm......", "................"},
        {"................", "....w...w...w...", "...w...w...w....", "....w...w...w...", "..........o..o..", ".........o..o...", "..yyyyyyoyyoyy..", ".ryywyyyyyywyyr.", ".rrrrrrrrrrrrrr.", ".rrwrrwrrwrrwrr.", "..rrrrrrrrrrrr..", "...rrrrrrrrrr...", "....rrrrrrrr....", ".....wwwwww.....", "................"},
        {"................", ".....cccccc.....", "...cc......cc...", "..c...mmmm...c..", ".c...mmwwmm...c.", "c....mw..wm....c", "c....mw..wm....c", ".c...mmwwmm...c.", "..c...mmmm...c..", "...cc......cc...", ".....cccccc.....", "................", "..c.c.cc.c.cc...", "................", "................"},
        {"................", ".......y........", "......yyy.......", "...bbbbbbbbbb...", "..bbbbbbbbbbbb..", "..bwwwbbbbwwwb..", "..bw.wbbbbw.wb..", "..bwwwbbbbwwwb..", "..bbbbbbbbbbbb..", "..bbggggggggbb..", "..bb.g.gg.g.bb..", "...bbbbbbbbbb...", ".....bb..bb.....", "................", "................"},
        {"................", "...gg......gg...", "..ggggg..ggggg..", ".gggwggggggwggg.", ".gggggggggggggg.", ".gggggggggggggg.", "..gggggggggggg..", "...gggggggggg...", "....gggggggg....", ".....gggggg.....", "......gggg......", ".......gg.......", "................", "................", "................"},
    };

    /** Экран во всю стену: картинка 16 на 15, каждый пиксель это zoom блоков. */
    private static void screen(Brush b, int art, int x, int y, int z, char at, int zoom) {
        String[] p = ART[art];
        int len = 16 * zoom;
        for (int i = -1; i <= len; i++) for (int r = -1; r <= 15 * zoom; r++) {
            boolean rim = i == -1 || i == len || r == -1 || r == 15 * zoom;
            char k = rim ? '.' : p[14 - r / zoom].charAt(i / zoom);
            sign(b, x, y + r, z, at, i, len, 0, rim ? "light_gray_concrete" : k == '.' ? "black_concrete" : INK.get(k) + "_concrete");
            if (i % 6 == 3 && Math.floorMod(r, 6) == 3) sign(b, x, y + r, z, at, i, len, 1, "light[level=15]");
        }
    }

    private void adverts(Brush b, int team) {
        screen(b, 0, -3, 104, 34, 'e', 1);
        screen(b, 1, -3, 98, 78, 'e', 1);
        screen(b, 2, -3, 112, 99, 'e', 1);
        screen(b, 3, 27, 96, -9, 's', 1);
        screen(b, 4, 5, 110, -9, 's', 1);
        screen(b, 0, 49, 104, -7, 's', 1);
        screen(b, 1, 57, 100, 117, 'n', 1);
        screen(b, 2, 36, 102, 117, 'n', 1);
        screen(b, 3, 78, 98, 117, 'n', 1);
        screen(b, 4, 92, 100, 23, 'w', 1);
        String[] words = {"НЕОН", "ЛАПША", "ОТЕЛЬ", "КИНО", "БАР"};
        int[][] at = {{-3, 140, 12, 'e'}, {-3, 134, 56, 'e'}, {71, 136, -3, 's'}, {36, 128, 117, 'n'}, {92, 116, 5, 'w'}};
        for (int i = 0; i < at.length; i++) tall(b, team, words[i], at[i][0], at[i][1] - 22, at[i][2], (char) at[i][3], NEON[(i * 3 + 1) % NEON.length]);
    }

    /** Вертикальная вывеска: буквы друг под другом. */
    private static void tall(Brush b, int team, String text, int x, int y, int z, char at, String neon) {
        for (int k = 0; k < text.length(); k++) {
            String g = FONT.get(text.charAt(k));
            int w = g.length() / 5, top = y + (text.length() - k) * 6;
            for (int i = -1; i <= 5; i++) for (int r = 0; r < 6; r++) {
                int u = team == 0 ? i : 4 - i, o = (5 - w) / 2;
                boolean lit = r < 5 && u >= o && u < o + w && g.charAt((4 - r) * w + u - o) == '#';
                sign(b, x, top - 6 + r, z, at, i, 5, 0, lit ? neon + "_concrete" : i == -1 || i == 5 ? "gray_concrete" : "black_concrete");
                if (i == 2 && r % 3 == 1) sign(b, x, top - 6 + r, z, at, i, 5, 1, "light[level=15]");
            }
        }
    }

    /** Обочины: фонари, деревья в кадках, автоматы с напитками, скамейки. */
    private void furniture(Brush b) {
        for (double at = 9, side = 1; at < track.length - 10; at += 1) {
            double[] p = track.smooth(at, side * 8);
            int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]), c = cell(x, z), k = (int) (hash((int) at, 1, 0, 1171) * 4);
            if (gap[c] < 2.4 || far[c] < 6.2 || far[c] > 8.3 || used[c]) continue;
            if (k < 2) planter(b, x, DECK, z, 1172 + (int) at);
            else if (k == 2) { // автоматы
                for (int i = 0; i < 2; i++) for (int y = 1; y <= 2; y++) b.set(x + (Math.abs(p[2]) > 0.7 ? i : 0), DECK + y, z + (Math.abs(p[2]) > 0.7 ? 0 : i), y == 2 ? "sea_lantern" : i == 0 ? "red_concrete" : "light_blue_concrete");
            } else {
                b.set(x, DECK + 1, z, "polished_blackstone_slab");
                b.set(x, DECK + 2, z, "end_rod");
            }
            use(x, z, 2);
            side = -side;
            at += 6;
        }
        for (double at = 13, side = -1; at < track.length - 8; at += 1) { // изогнутые фонари у самой дороги
            double[] p = track.smooth(at, side * 4.6);
            int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]), c = cell(x, z);
            if (gap[c] < 1.2 || far[c] < CURB + 0.4 || used[c]) continue;
            for (int k = 1; k <= 5; k++) b.set(x, DECK + k, z, "polished_deepslate_wall");
            b.set(x, DECK + 6, z, (int) at % 2 == 0 ? "pearlescent_froglight" : "sea_lantern");
            b.set(x, DECK + 7, z, "polished_deepslate_slab");
            side = -side;
            at += 15;
        }
    }

    /** Аэромобиль. along: вдоль оси X. */
    private static void car(Brush b, int x, int y, int z, boolean along, String color) {
        for (int i = 0; i < 5; i++) for (int j = 0; j < 3; j++) {
            boolean end = i == 0 || i == 4, mid = i >= 1 && i <= 3;
            int px = along ? x + i : x + j, pz = along ? z + j : z + i;
            b.set(px, y, pz, end && j == 1 ? i == 0 ? "pearlescent_froglight" : "red_concrete" : color + "_concrete");
            if (mid) b.set(px, y + 1, pz, i == 1 || i == 3 ? "black_stained_glass" : color + "_concrete_slab");
            if (end && j != 1) b.fill(px, y - 1, pz, "light[level=9]");
        }
    }

    /** Потоки аэромобилей между домами. */
    private void traffic(Brush b) {
        String[] paint = {"white", "red", "light_blue", "black", "orange", "lime", "purple"};
        int[][] lane = {{26, 100, 0, 0}, {63, 104, 0, 7}, {-24, 112, 0, 3}, {112, 108, 0, 11}, {0, 98, 1, -8}, {40, 118, 1, -31}, {0, 122, 1, 114}, {30, 96, 1, 140}, {91, 128, 0, 5}};
        for (int i = 0; i < lane.length; i++) for (int k = 0; k < 7; k++) {
            int[] q = lane[i];
            boolean along = q[2] == 1;
            int s = -40 + k * 31 + (int) (hash(i, k, 0, 1181) * 14), x = along ? s : q[0], z = along ? q[3] : s, y = q[1] + (int) (hash(i, k, 1, 1181) * 5);
            boolean free = x > X0 && x < AXIS - 8 && z > Z0 && z < Z0 + D - 6;
            for (int dy = -1; dy <= 1 && free; dy++) for (int dz = -1; dz <= 5 && free; dz++) for (int dx = -1; dx <= 5 && free; dx++) free = b.get(x + dx, y + dy, z + dz).equals("air");
            if (free) car(b, x, y, z, along, paint[(i * 3 + k) % paint.length]);
        }
    }

    // ---------- середина карты ----------

    /** Высота посадочной площадки, где ждут начала. */
    private static final int PLAZA = DECK + 13;

    private void plaza() {
        int cz = 112;
        for (int dz = -15; dz <= 15; dz++) for (int dx = -15; dx < 15; dx++) {
            double ux = dx + 0.5, q = Math.hypot(ux, dz);
            int x = AXIS + dx, z = cz + dz;
            String team = dx < 0 ? "blue" : "red";
            if (q <= 13.5) {
                boolean ring = q > 12.4, line = q > 8 && q < 9, cross = Math.abs(ux) < 4 && Math.abs(dz) <= 4 && (Math.abs(ux) > 2.4 || Math.abs(dz) < 1);
                v.set(x, PLAZA, z, ring ? team + "_concrete" : line ? "yellow_concrete" : cross ? "white_concrete" : Math.floorMod((int) q, 4) == 3 ? "polished_deepslate" : "deepslate_tiles");
                v.set(x, PLAZA - 1, z, ring ? "black_concrete" : "gray_concrete");
                if (ring) {
                    v.set(x, PLAZA + 1, z, "light_gray_stained_glass_pane");
                    v.set(x, PLAZA - 2, z, team + "_concrete");
                }
                int thick = (int) Math.round((12.5 - q) * 0.55);
                for (int k = 2; k <= thick; k++) v.set(x, PLAZA - k, z, k == thick ? "light_gray_concrete" : "gray_concrete");
            } else if (q < 14.6 && Math.floorMod(dx * 3 + dz * 5, 7) == 0) v.fill(x, PLAZA - 1, z, "light[level=14]");
            if (q < 3.2) for (int y = GROUND + 1; y < PLAZA - 6; y++) v.set(x, y, z, y % 10 == 0 ? team + "_concrete" : q > 2.2 ? "gray_concrete" : "black_concrete");
        }
        for (int s = 0; s < 2; s++) { // по бокам одинаково: табло команды, автоматы, скамьи, такси
            Brush b = brush(s);
            String team = s == 0 ? "blue" : "red";
            for (int k = 1; k <= 7; k++) for (int dz = 0; dz < 5; dz++) b.set(AXIS - 10, PLAZA + k, cz - 2 + dz, k == 1 || k == 7 || dz == 0 || dz == 4 ? "light_gray_concrete" : (k + dz) % 2 == 0 ? team + "_concrete" : "white_concrete");
            for (int k = 3; k <= 6; k += 3) b.fill(AXIS - 9, PLAZA + k, cz, "light[level=14]");
            planter(b, AXIS - 8, PLAZA, cz + 7, 1191);
            planter(b, AXIS - 4, PLAZA, cz + 10, 1192);
            for (int i = 0; i < 3; i++) b.set(AXIS - 9 + i, PLAZA + 1, cz - 7 + (i > 0 ? 0 : 0), "gray_wool_stairs[facing=south]");
            for (int i = 0; i < 2; i++) for (int k = 1; k <= 2; k++) b.set(AXIS - 9, PLAZA + k, cz + 4 + i, k == 2 ? "sea_lantern" : i == 0 ? "lime_concrete" : "orange_concrete");
        }
        for (int z = 90; z <= 134; z += 11) for (int x : new int[] {AXIS - 14, AXIS + 13}) v.fill(x, PLAZA + 4, z, "light[level=10]");
    }
}
