package td.map;

/**
 * Замок. Рисуется в своих координатах: ворота в точке 0 смотрят на запад, замок уходит на восток, ось ворот z = 0.
 * Второй замок получается зеркалом той же кистью.
 */
final class Castle {
    /** Камень замка: стены, подножие, двор, пояса и углы. slab и stairs: чем заканчиваются зубцы и ступени. */
    record Style(Mix wall, Mix base, Mix yard, String belt, String trim, String block, String slab, String stairs, Top top) {}

    /** Верх донжона: зубцы с башенками, деревянная галерея под шатром или купол. С куполом круглые и все башни. */
    enum Top { TURRETS, TIMBER, DOME }

    private static final Mix GROUND = new Mix(9, "gravel", 3, "andesite", 2, "cobblestone", 2, "dirt_path", 2, "coarse_dirt", 1);
    static final Style GREY = new Style(new Mix(7, "stone_bricks", 11, "cracked_stone_bricks", 1.1, "mossy_stone_bricks", 1.1, "andesite", 1.4, "polished_andesite", 0.7, "tuff_bricks", 1.4),
        new Mix(8, "deepslate_bricks", 5, "polished_deepslate", 2, "cobbled_deepslate", 2, "tuff_bricks", 2, "mossy_stone_bricks", 1), GROUND, "polished_andesite", "polished_deepslate", "stone_bricks", "stone_brick_slab", "stone_brick_stairs", Top.TURRETS);
    /** Светлый известняк. */
    static final Style LIME = new Style(new Mix(17, "smooth_sandstone", 9, "cut_sandstone", 2, "sandstone", 1.6, "end_stone_bricks", 1.2),
        new Mix(18, "stone_bricks", 5, "andesite", 2, "cobblestone", 2.4, "mossy_cobblestone", 1), GROUND, "chiseled_sandstone", "stone_bricks", "cut_sandstone", "smooth_sandstone_slab", "sandstone_stairs", Top.TIMBER);
    /** Серый булыжник городской стены. */
    static final Style TOWN = new Style(new Mix(27, "cobblestone", 5, "stone_bricks", 5, "andesite", 3, "mossy_cobblestone", 1.4, "stone", 1.6),
        new Mix(28, "cobblestone", 4, "mossy_cobblestone", 3, "andesite", 2), GROUND, "polished_andesite", "stone_bricks", "stone_bricks", "stone_brick_slab", "stone_brick_stairs", Top.TURRETS);
    /** Подводный дворец: призмарин и белый кварц. */
    static final Style CORAL = new Style(new Mix(37, "prismarine_bricks", 9, "prismarine", 2.4, "dark_prismarine", 0.8), new Mix(38, "dark_prismarine", 6, "prismarine_bricks", 2, "warped_planks", 1),
        new Mix(39, "smooth_quartz", 5, "calcite", 3, "polished_diorite", 2), "smooth_quartz", "dark_prismarine", "prismarine_bricks", "prismarine_brick_slab", "prismarine_brick_stairs", Top.DOME);
    /** Ледяной дворец: в стенах кое-где светятся фонари. */
    static final Style FROST = new Style(new Mix(47, "packed_ice", 9, "blue_ice", 2.4, "snow_block", 1.1, "sea_lantern", 0.09), new Mix(48, "blue_ice", 5, "packed_ice", 2, "light_blue_concrete", 1),
        new Mix(49, "snow_block", 6, "packed_ice", 2, "smooth_quartz", 2), "smooth_quartz", "blue_ice", "packed_ice", "smooth_quartz_slab", "smooth_quartz_stairs", Top.DOME);
    /** Глубина двора и половина его ширины. */
    static final int DEEP = 27, HALF = 14;

    private final Brush b;
    private final String color;
    private final Mix roof;
    private final Style st;

    Castle(Brush b, String color, Style st) {
        this.b = b;
        this.color = color;
        this.st = st;
        roof = new Mix(3, color + "_concrete", 7, color + "_terracotta", 3);
    }

    void build() {
        b.box(1, 1, -HALF - 1, DEEP + 1, 14, HALF + 1, "air"); // холм не должен торчать во дворе
        b.box(1, -5, -HALF - 1, DEEP + 1, -1, HALF + 1, st.base);
        b.box(2, 0, -HALF, DEEP, 0, HALF, st.yard);
        walls();
        turret(3, -8, 4.3, 21, 11);
        turret(3, 8, 4.3, 21, 11);
        turret(DEEP - 1, -HALF + 1, 4.3, 17, 10);
        turret(DEEP - 1, HALF - 1, 4.3, 17, 10);
        turret(10, -HALF, 2.6, 13, 7);
        turret(10, HALF, 2.6, 13, 7);
        for (int z = -1; z <= 1; z += 2) {
            stairs(3, 8 * z, 21);
            stairs(DEEP - 1, (HALF - 1) * z, 17);
            door(7, 8 * z, 1, 0);
            b.box(4, 9, 12 * z, 4, 10, 12 * z, "air"); // выход на стену
            door(DEEP - 4, (HALF - 4) * z, -1, -z);
        }
        keep();
        gate();
        hall();
        yard();
        backGate();
    }

    private void walls() {
        for (int x = 3; x <= DEEP; x++) for (int s = -1; s <= 1; s += 2) wall(x, s * HALF, 0, -s);
        for (int z = -HALF; z <= HALF; z++) {
            wall(DEEP, z, -1, 0);
            if (Math.abs(z) > 4) wall(3, z, 1, 0);
        }
    }

    /** Столбик стены: зубцы сверху, боевой ход с внутренней стороны. */
    void wall(int x, int z, int ix, int iz) {
        for (int y = 0; y <= 9; y++) b.set(x, y, z, y <= 1 ? st.base.at(x, y, z) : y == 9 ? st.belt : st.wall.at(x, y, z));
        if (((x + z) & 1) == 0) {
            b.set(x, 10, z, st.block);
            b.set(x, 11, z, st.slab);
        } else b.set(x, 10, z, st.slab);
        for (int i = 1; i <= 2; i++) b.fill(x + ix * i, 8, z + iz * i, st.slab + "[type=top]");
        if ((x + z) % 4 == 0) b.set(x, 5, z, "iron_bars");
    }

    /** Круглая башня с цветной крышей-конусом. */
    void turret(int cx, int cz, double r, int h, int tall) {
        int n = (int) Math.ceil(r) + 1;
        for (int dz = -n; dz <= n; dz++) for (int dx = -n; dx <= n; dx++) {
            double q = Math.hypot(dx, dz);
            if (q > r + 1) continue;
            if (q <= r) for (int y = -3; y <= h; y++) {
                boolean edge = q > r - 1, floor = y <= 0 || y == h || y == 8 || y == 15;
                b.set(cx + dx, y, cz + dz, !edge && !floor ? "air" : y <= 1 ? st.base.at(cx + dx, y, cz + dz) : !edge ? "spruce_planks" : y == 8 || y == 15 ? st.belt : st.wall.at(cx + dx, y, cz + dz));
            }
            if (q > r - 0.6) { // выступающий пояс под крышей
                b.set(cx + dx, h, cz + dz, st.trim);
                b.set(cx + dx, h - 1, cz + dz, q > r ? st.slab + "[type=top]" : "chiseled_stone_bricks");
                b.set(cx + dx, h + 1, cz + dz, "deepslate_tiles");
            }
        }
        for (int i = 0; i < tall; i++) for (int dz = -n; dz <= n; dz++) for (int dx = -n; dx <= n; dx++)
            if (Math.hypot(dx, dz) <= Math.max(0.5, (r + 0.9) * (st.top == Top.DOME ? onion(i / (double) tall) : Math.pow(1 - i / (double) tall, 0.85)))) b.set(cx + dx, h + 1 + i, cz + dz, roof.at(cx + dx, i, cz + dz));
        b.set(cx, h + 1 + tall, cz, "gold_block");
        b.set(cx, h + 2 + tall, cz, "lightning_rod");
        int e = (int) Math.floor(r);
        for (int[] s : new int[][] {{e, 0}, {-e, 0}, {0, e}, {0, -e}}) for (int y : new int[] {5, 12, 18}) {
            if (y > h - 3) continue;
            b.set(cx + s[0], y, cz + s[1], "yellow_stained_glass");
            b.set(cx + s[0], y + 1, cz + s[1], "yellow_stained_glass");
            int ix = Integer.signum(s[0]), iz = Integer.signum(s[1]);
            b.set(cx + s[0] - ix, y, cz + s[1] - iz, "shroomlight"); // ночью окна горят
        }
    }

    /** Лестница внутри башни до самого верха, фонари и припасы. */
    private void stairs(int cx, int cz, int h) {
        for (int y = 1; y <= h; y++) b.set(cx + 2, y, cz - 2, "ladder[facing=west]");
        for (int y : new int[] {7, 14}) b.set(cx, y, cz, "lantern[hanging=true]");
        b.set(cx - 2, 1, cz + 2, "barrel[facing=up]");
        b.set(cx - 2, 9, cz + 2, "barrel[facing=up]");
        b.set(cx - 2, 1, cz - 2, "hay_block");
        b.set(cx - 2, 9, cz - 2, "fletching_table");
    }

    /** Проём с дверью в стене башни. nx, nz: куда выходит. */
    private void door(int x, int z, int nx, int nz) {
        String f = nx > 0 ? "west" : nz > 0 ? "north" : nz < 0 ? "south" : "east";
        for (int y = 1; y <= 2; y++) b.set(x, y, z, "spruce_door[facing=" + f + ",half=" + (y == 1 ? "lower" : "upper") + "]");
        b.set(x, 3, z, "chiseled_stone_bricks");
    }

    /** Ворота шириной с дорогу между двумя башнями, над ними герб и площадка стражей. */
    private void gate() {
        b.box(0, 8, -4, 5, 14, 4, st.wall);
        b.box(0, 0, -4, 5, 7, 4, st.wall);
        b.box(-1, 0, -2, 5, 0, 2, st.yard);
        for (int x = 0; x <= 5; x++) for (int z = -2; z <= 2; z++) for (int y = 1; y <= (Math.abs(z) == 2 ? 5 : Math.abs(z) == 1 ? 6 : 7); y++) b.set(x, y, z, "air");
        for (int s = -1; s <= 1; s += 2) for (int y = 0; y <= 6; y++) b.set(-1, y, s * 3, y == 6 ? "polished_deepslate_slab" : st.trim);
        for (int z = -2; z <= 2; z++) for (int y = 1; y <= (Math.abs(z) == 2 ? 5 : Math.abs(z) == 1 ? 6 : 7); y++) {
            b.set(2, y, z, y == 3 ? "stripped_dark_oak_log[axis=z]" : z == 0 ? "dark_oak_log" : "dark_oak_planks");
            if (y >= 5) b.set(0, y, z, "iron_bars");
        }
        String[] shield = {" ggggg ", "gcccccg", "gcwwwcg", "gcwgwcg", "gccwccg", " gcccg ", "  ggg  "};
        for (int i = 0; i < shield.length; i++) for (int j = 0; j < 7; j++) {
            char k = shield[i].charAt(j);
            if (k != ' ') b.set(-1, 15 - i, j - 3, k == 'c' ? color + "_concrete" : k == 'w' ? "white_concrete" : "gold_block");
        }
        b.box(0, 15, -4, 5, 15, 4, st.belt);
        for (int z = -4; z <= 4; z++) for (int x : new int[] {0, 5}) {
            b.set(x, 16, z, (z & 1) == 0 ? st.block : st.slab);
            if ((z & 1) == 0) b.set(x, 17, z, st.slab);
        }
        // длинные знамёна на башнях у входа
        for (int s = -1; s <= 1; s += 2) {
            for (int y = 9; y <= 17; y++) for (int i = 0; i < 2; i++) b.set(-2, y, s * 8 + i - (s > 0 ? 1 : 0), y == 9 ? "gold_block" : y == 17 ? "dark_oak_planks" : (y + i) % 5 == 0 ? "white_wool" : color + "_wool");
            b.set(-2, 3, s * 5, st.slab + "[type=top]");
            b.set(-2, 4, s * 5, "lantern");
        }
    }

    /** Главная башня: четыре яруса, угловые башенки, высокая крыша и флаг. */
    private void keep() {
        int x0 = 12, x1 = 22, z0 = -5, z1 = 5, top = 27;
        b.box(x0 - 1, 0, z0 - 1, x1 + 1, 2, z1 + 1, st.base);
        b.box(x0, 3, z0, x1, top, z1, st.wall);
        b.box(x0 + 1, 3, z0 + 1, x1 - 1, top - 1, z1 - 1, "air");
        for (int y = 3; y <= top; y++) for (int x : new int[] {x0, x1}) for (int z : new int[] {z0, z1}) b.set(x, y, z, st.trim);
        for (int y : new int[] {9, 16, 23}) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) if (x == x0 || x == x1 || z == z0 || z == z1) b.set(x, y, z, st.belt);
        for (int y : new int[] {5, 12, 19}) for (int i = -3; i <= 3; i += 3) for (int k = 0; k < 3; k++) {
            String glass = i == 0 ? color + "_stained_glass" : "yellow_stained_glass";
            if (y > 5 || i != 0) window(x0, y + k, i, 1, 0, glass, k);
            window(x1, y + k, i, -1, 0, glass, k);
            window(17 + i, y + k, z0, 0, 1, glass, k);
            window(17 + i, y + k, z1, 0, -1, glass, k);
        }
        rooms(x0 + 1, x1 - 1, z0 + 1, z1 - 1);
        for (int s = -1; s <= 1; s += 2) for (int y = 11; y <= 21; y++) b.set(x0 - 1, y, s * 2, y == 11 ? "gold_block" : y == 21 ? "dark_oak_planks" : color + "_wool"); // знамёна на фасаде
        if (st.top == Top.TIMBER) {
            gallery(x0, x1, z0, z1, top);
            return;
        }
        if (st.top == Top.DOME) {
            dome(x0, x1, z0, z1, top);
            return;
        }
        // смотровая площадка с зубцами
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
            boolean edge = x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1;
            b.set(x, top + 1, z, edge ? st.belt : st.block);
            if (edge) {
                b.set(x, top, z, st.slab + "[type=top]");
                b.set(x, top + 2, z, ((x + z) & 1) == 0 ? st.block : st.slab);
            }
        }
        for (int x : new int[] {x0, x1}) for (int z : new int[] {z0, z1}) {
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) for (int y = top - 5; y <= top + 5; y++) b.set(x + dx, y, z + dz, y == top - 5 ? "polished_deepslate_slab[type=top]" : y == top + 5 ? "deepslate_tiles" : st.wall.at(x + dx, y, z + dz));
            for (int i = 0; i < 6; i++) for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) if (Math.hypot(dx, dz) <= Math.max(0.5, 2.3 * (1 - i / 6.0))) b.set(x + dx, top + 6 + i, z + dz, roof.at(x + dx, i, z + dz));
            b.set(x, top + 12, z, "gold_block");
        }
        // шатёр в середине
        for (int i = 0; i < 12; i++) {
            double h = 4.2 * (1 - i / 12.0);
            for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx <= 4; dx++) if (Math.max(Math.abs(dx), Math.abs(dz)) <= h && Math.abs(dx) + Math.abs(dz) <= h * 1.6) b.set(17 + dx, top + 5 + i, dz, roof.at(17 + dx, i, dz));
        }
        for (int y = top + 2; y <= top + 4; y++) for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) if (Math.max(Math.abs(dx), Math.abs(dz)) == 3 && (Math.abs(dx) == 3 && Math.abs(dz) == 3 || y == top + 4)) b.set(17 + dx, y, dz, "dark_oak_log");
        flag(17, top + 17, 0);
    }

    /** Флагшток с флагом команды. */
    void flag(int x, int y, int z) {
        for (int k = 0; k <= 10; k++) b.set(x, y + k, z, "dark_oak_fence");
        b.set(x, y + 11, z, "gold_block");
        for (int i = 1; i <= 8; i++) for (int j = 0; j < 5; j++) {
            if (i == 8 && j > 0 && j < 4 || i == 7 && j == 2) continue;
            b.set(x - i, y + 5 + j, z + i / 3 % 2, j == 2 ? "white_wool" : color + "_wool");
        }
    }

    /** Луковичный профиль: сначала чуть шире барабана, потом сходится в шпиль. */
    private static double onion(double t) {
        return t < 0.24 ? 1 + 0.5 * t : 1.12 * Math.pow(Math.max(0, (1 - t) / 0.76), 0.72);
    }

    /** Терраса с перилами и большой купол со светящимся поясом. */
    private void dome(int x0, int x1, int z0, int z1, int top) {
        int cx = (x0 + x1) / 2;
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
            boolean edge = x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1;
            b.set(x, top + 1, z, edge ? st.belt : st.block);
            if (edge) {
                b.set(x, top, z, st.slab + "[type=top]");
                b.set(x, top + 2, z, (x + z) % 4 == 0 ? st.belt : "prismarine_wall");
                if ((x == x0 - 1 || x == x1 + 1) && (z == z0 - 1 || z == z1 + 1)) b.set(x, top + 3, z, "sea_lantern");
            }
        }
        for (int i = -1; i <= 9; i++) for (int dz = -6; dz <= 6; dz++) for (int dx = -6; dx <= 6; dx++) {
            double q = Math.hypot(dx, dz), r = i < 0 ? 4.6 : 5 * onion(i / 10.0);
            if (q > Math.max(0.6, r)) continue;
            b.set(cx + dx, top + 3 + i, dz, i < 0 ? Math.floorMod(dx + dz, 3) == 0 && q > 3.6 ? "sea_lantern" : st.belt : q < r - 1.6 && i < 7 ? "air" : roof.at(cx + dx, i, dz));
        }
        b.set(cx, top + 13, 0, "gold_block");
        b.set(cx, top + 14, 0, "gold_block");
        b.set(cx, top + 15, 0, "end_rod");
    }

    /** Деревянная галерея, нависшая над стенами, и высокий шатёр цвета команды. */
    private void gallery(int x0, int x1, int z0, int z1, int top) {
        int cx = (x0 + x1) / 2, floor = top - 3;
        for (int x = x0 - 2; x <= x1 + 2; x++) for (int z = z0 - 2; z <= z1 + 2; z++) {
            boolean out = x < x0 || x > x1 || z < z0 || z > z1, edge = x == x0 - 2 || x == x1 + 2 || z == z0 - 2 || z == z1 + 2, ez = z == z0 - 2 || z == z1 + 2;
            if (!out) continue;
            int along = ez ? x - x0 + 2 : z - z0 + 2;
            boolean corner = ez && (x == x0 - 2 || x == x1 + 2), post = corner || along % 3 == 1;
            b.set(x, floor, z, edge ? "dark_oak_log[axis=" + (ez ? "x" : "z") + "]" : "dark_oak_planks");
            if (!edge) {
                if (along % 2 == 1) b.set(x, floor - 1, z, "dark_oak_stairs[facing=" + (z < z0 ? "south" : z > z1 ? "north" : x < x0 ? "east" : "west") + ",half=top]");
                continue;
            }
            for (int k = 1; k <= 4; k++) b.set(x, floor + k, z, k == 4 ? "dark_oak_log[axis=" + (ez ? "x" : "z") + "]" : post ? "stripped_dark_oak_log" : k == 1 ? "white_terracotta" : k == 2 ? "air" : "dark_oak_slab[type=top]");
        }
        for (int[] q : new int[][] {{cx, z0}, {cx, z1}, {x1, 0}}) for (int k = 2; k <= 3; k++) b.set(q[0], floor + k - 1, q[1], "air"); // выход из сокровищницы
        for (int k = 0; k <= 15; k++) {
            double half = 8.6 - k * 0.55;
            for (int dz = -9; dz <= 9; dz++) for (int dx = -9; dx <= 9; dx++) {
                double q = Math.max(Math.abs(dx), Math.abs(dz));
                if (q <= half) b.set(cx + dx, top + 2 + k, dz, k == 0 || q > half - 1.6 ? k == 0 ? "dark_oak_planks" : roof.at(cx + dx, k, dz) : "air");
            }
        }
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 2; k++) { // слуховые окна в шатре
            for (int[] q : new int[][] {{6 * s, 0}, {0, 6 * s}}) {
                b.set(cx + q[0], top + 5 + k, q[1], "yellow_stained_glass");
                b.set(cx + q[0] * 5 / 6, top + 5 + k, q[1] * 5 / 6, "shroomlight");
            }
        }
        b.set(cx, top + 18, 0, "gold_block");
        flag(cx, top + 19, 0);
    }

    private void window(int x, int y, int z, int ix, int iz, String glass, int k) {
        b.set(x, y, z, k == 2 ? "chiseled_stone_bricks" : glass);
        if (k == 0) b.set(x + ix, y, z + iz, "light[level=12]"); // ночью окна горят
    }

    /** Донжон внутри: тронный зал, библиотека, спальня и сокровищница под крышей. */
    private void rooms(int x0, int x1, int z0, int z1) {
        for (int y : new int[] {2, 9, 16, 23}) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
            b.set(x, y, z, y == 2 ? rim ? st.trim : (x + z & 1) == 0 ? st.belt : st.block : rim ? "dark_oak_planks" : "spruce_planks");
        }
        int mx = (x0 + x1) / 2;
        // крыльцо и вход
        for (int z = -1; z <= 1; z++) {
            b.set(x0 - 3, 1, z, st.stairs + "[facing=east]");
            b.set(x0 - 2, 2, z, st.stairs + "[facing=east]");
            for (int y = 3; y <= (z == 0 ? 6 : 5); y++) b.set(x0 - 1, y, z, "air");
        }
        for (int s = -1; s <= 1; s += 2) b.set(x0 - 2, 5, s * 2, "lantern");
        for (int s = -1; s <= 1; s += 2) b.set(x0 - 2, 4, s * 2, "polished_deepslate_wall");
        for (int s = -1; s <= 1; s += 2) b.set(x0 - 2, 3, s * 2, st.trim);
        // тронный зал: дорожка, трон на возвышении, столбы и люстра
        b.box(x0, 3, 0, x1 - 2, 3, 0, color + "_carpet");
        b.box(x1 - 1, 3, -2, x1, 3, 2, "polished_blackstone");
        b.set(x1 - 2, 3, 0, "polished_blackstone_stairs[facing=east]");
        b.set(x1, 4, 0, "quartz_stairs[facing=east]");
        b.set(x1, 5, 0, color + "_wool");
        b.set(x1, 6, 0, "gold_block");
        for (int s = -1; s <= 1; s += 2) {
            b.set(x1, 4, s, "gold_block");
            b.set(x1, 5, s, "lantern");
            for (int x : new int[] {x0 + 2, x1 - 2}) {
                for (int y = 3; y <= 8; y++) b.set(x, y, s * 3, y == 3 || y == 8 ? st.trim : "polished_deepslate_wall");
                b.set(x, 6, s * 2, color + "_wall_banner[facing=" + (s > 0 ? "north" : "south") + "]");
            }
            b.set(mx, 3, s * 4, "chest[facing=" + (s > 0 ? "north" : "south") + "]");
        }
        chandelier(mx, 8);
        // библиотека
        for (int x = x0; x <= x1; x++) for (int z : new int[] {z0, z1}) if (x % 4 != 1) b.box(x, 10, z, x, 12, z, "bookshelf");
        b.box(mx - 1, 10, 0, mx + 1, 10, 0, "dark_oak_slab[type=top]");
        for (int s = -1; s <= 1; s += 2) b.set(mx + s * 2, 10, 0, "dark_oak_stairs[facing=" + (s > 0 ? "east" : "west") + "]");
        b.set(mx, 11, 0, "candle[candles=3,lit=true]");
        b.set(x1 - 1, 10, 0, "lectern[facing=west]");
        b.set(x1, 10, -2, "enchanting_table");
        chandelier(mx, 15);
        // спальня
        b.box(mx - 2, 17, -2, mx + 2, 17, 2, color + "_carpet");
        for (int s = 0; s <= 1; s++) {
            b.set(x1, 17, s, color + "_bed[facing=east,part=head]");
            b.set(x1 - 1, 17, s, color + "_bed[facing=east,part=foot]");
        }
        for (int s : new int[] {-1, 2}) {
            b.set(x1, 17, s, "barrel[facing=up]");
            b.set(x1, 18, s, "lantern");
        }
        for (int z = z0; z <= z0 + 2; z++) b.set(x1 - 3, 17, z, "bookshelf");
        b.set(mx, 17, z1, "chest[facing=north]");
        b.set(mx + 1, 17, z1, "loom[facing=north]");
        chandelier(mx, 22);
        // сокровищница
        int[][] gold = {{0, 0, 2}, {1, 0, 1}, {0, 1, 1}, {-1, 0, 1}, {0, -1, 1}, {2, 0, 1}, {2, 1, 1}, {-1, 1, 0}, {-2, -1, 1}};
        for (int[] g : gold) for (int k = 0; k < Math.max(1, g[2]); k++) b.set(mx + g[0], 24 + k, g[1], g[2] == 0 ? "raw_gold_block" : k == 1 ? "emerald_block" : "gold_block");
        for (int s = -1; s <= 1; s += 2) {
            b.set(mx + s * 3, 24, z1, "chest[facing=north]");
            b.set(mx + s * 3, 24, 0, "lantern");
        }
        // лестница через все этажи до смотровой площадки
        for (int y = 3; y <= 28; y++) b.set(x0, y, z0, "ladder[facing=east]");
        b.set(x0, 29, z0, "air");
    }

    /** Люстра под потолком на высоте y. */
    private void chandelier(int x, int y) {
        b.set(x, y, 0, "iron_chain[axis=y]");
        b.set(x, y - 1, 0, "dark_oak_fence");
        for (int[] s : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            b.set(x + s[0], y - 1, s[1], "dark_oak_fence");
            b.set(x + s[0], y - 2, s[1], "lantern[hanging=true]");
        }
    }

    /** Большой зал с двускатной крышей вдоль северной стены. */
    private void hall() {
        int x0 = 11, x1 = 23, z0 = -12, z1 = -8;
        b.box(x0, 1, z0, x1, 6, z1, st.wall);
        b.box(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, "spruce_planks");
        b.box(x0 + 1, 1, z0 + 1, x1 - 1, 6, z1 - 1, "air");
        for (int x = x0; x <= x1; x += 4) for (int y = 1; y <= 6; y++) b.set(x, y, z1, "dark_oak_log");
        for (int x = x0 + 2; x < x1; x += 4) {
            b.set(x, 3, z1, "yellow_stained_glass");
            b.set(x, 4, z1, "yellow_stained_glass");
            b.set(x, 6, z1 - 2, "lantern[hanging=true]");
        }
        for (int x = x0 + 4; x <= x1 - 3; x++) { // пиршественный стол
            b.set(x, 1, -11, "dark_oak_stairs[facing=north]");
            b.set(x, 1, -10, "dark_oak_slab[type=top]");
            if (x % 3 == 0) b.set(x, 2, -10, x % 2 == 0 ? "candle[candles=3,lit=true]" : "cake");
        }
        b.set(x1 - 1, 1, -11, "smoker[facing=south,lit=true]");
        b.set(x1 - 1, 1, -10, "cauldron");
        b.set(x0 + 1, 1, -11, "barrel[facing=up]");
        b.set(x0 + 1, 2, -11, "barrel[facing=south]");
        b.set(x0 + 2, 1, -11, "barrel[facing=south]");
        for (int i = 0; i <= 3; i++) for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1 + i; z <= z1 + 1 - i; z++) b.set(x, 7 + i, z, roof.at(x, i, z));
        }
        for (int x = x0 - 1; x <= x1 + 1; x++) b.set(x, 11, -10, "polished_deepslate_slab");
        b.set(x0 + 6, 1, z1, "dark_oak_door[facing=north,half=lower]");
        b.set(x0 + 6, 2, z1, "dark_oak_door[facing=north,half=upper]");
    }

    private void yard() {
        // торговые навесы, колодец, сено
        for (int k = 0; k < 2; k++) {
            int x = 13 + k * 6;
            for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 3; dz++) b.set(x + dx, 4, 9 + dz, dx % 2 == 0 ? "white_wool" : k == 0 ? color + "_wool" : "yellow_wool");
            for (int dx : new int[] {0, 3}) for (int y = 1; y <= 3; y++) b.set(x + dx, y, 9, "spruce_fence");
            b.set(x + 1, 1, 10, "barrel[facing=up]");
            b.set(x + 2, 1, 10, k == 0 ? "smithing_table" : "cartography_table");
            b.set(x, 1, 11, "hay_block");
        }
        b.box(7, 1, 7, 9, 1, 9, st.block);
        b.set(8, 1, 8, "water");
        for (int x : new int[] {7, 9}) for (int y = 2; y <= 3; y++) b.set(x, y, 8, "spruce_fence");
        for (int x = 7; x <= 9; x++) for (int z = 7; z <= 9; z++) b.set(x, 4, z, x == 8 ? "dark_oak_planks" : "dark_oak_slab");
        for (int z : new int[] {-4, 4}) b.set(7, 1, z, "lantern");
        b.set(8, 1, -8, "anvil[facing=north]");
        b.set(8, 1, -10, "hay_block[axis=x]");
        b.set(8, 2, -10, "hay_block");
        b.set(9, 1, -10, "hay_block");
    }

    /** Задний проход к мосту. */
    private void backGate() {
        for (int x = DEEP - 2; x <= DEEP + 1; x++) for (int z = -2; z <= 2; z++) {
            b.set(x, 0, z, st.block);
            for (int y = 1; y <= (Math.abs(z) == 2 ? 4 : 5); y++) b.set(x, y, z, "air");
        }
        for (int s = -1; s <= 1; s += 2) for (int y = 1; y <= 5; y++) b.set(DEEP + 1, y, s * 3, st.trim);
        for (int z = -3; z <= 3; z++) b.set(DEEP + 1, 6, z, st.trim);
        b.set(DEEP + 1, 7, 0, "gold_block");
        for (int s = -1; s <= 1; s += 2) b.set(DEEP + 2, 5, s * 3, "lantern[hanging=true]");
        for (int s = -1; s <= 1; s += 2) b.set(DEEP + 2, 6, s * 3, "polished_deepslate_slab[type=top]");
    }
}
