package td.map;

import static td.map.Noise.hash;

/**
 * Жилые дома: каркас из брёвен, стены, окна со ставнями и цветами, крыльцо, крыша, труба и обстановка внутри.
 * Дом рисуется в своих координатах: x от 0 до w - 1, z от 0 до d - 1, фасад с дверью смотрит на юг (z = d), y = 0 это верх земли.
 */
final class House {
    /** Материалы. log: стойки, roof и edge: ступени крыши и её края (без "_stairs"), wood: доски, люки, двери. */
    record Look(String log, Mix fill, String roof, String edge, String wood, String trap, Mix base) {}

    static final Mix COBBLE = new Mix(901, "cobblestone", 6, "stone_bricks", 2, "mossy_cobblestone", 1.5, "andesite", 1.5), BRICK = new Mix(902, "stone_bricks", 6, "cracked_stone_bricks", 1, "mossy_stone_bricks", 1.4, "andesite", 1);
    static final Mix CREAM = new Mix(903, "smooth_sandstone", 9, "sandstone", 1), WHITE = new Mix(904, "calcite", 9, "diorite", 1), PINK = new Mix(905, "white_terracotta", 1),
        OCHRE = new Mix(906, "yellow_terracotta", 1), RED = new Mix(907, "bricks", 8, "granite", 1), MUD = new Mix(908, "packed_mud", 5, "mud_bricks", 2), GREY = new Mix(909, "stone_bricks", 5, "andesite", 2, "cobblestone", 1.4, "stone", 1.4);

    static final Look[] TOWN = {
        new Look("dark_oak_log", CREAM, "brick", "dark_oak", "dark_oak", "dark_oak", COBBLE),
        new Look("spruce_log", WHITE, "deepslate_tile", "spruce", "spruce", "spruce", BRICK),
        new Look("stripped_dark_oak_log", PINK, "dark_oak", "stone_brick", "oak", "dark_oak", COBBLE),
        new Look("oak_log", OCHRE, "brick", "spruce", "oak", "spruce", BRICK),
        new Look("stripped_spruce_log", CREAM, "spruce", "dark_oak", "spruce", "mangrove", COBBLE),
        new Look("dark_oak_log", RED, "deepslate_tile", "polished_andesite", "dark_oak", "warped", BRICK),
        new Look("stripped_oak_log", WHITE, "mud_brick", "dark_oak", "oak", "oak", COBBLE),
        new Look("mangrove_log", CREAM, "cinnabar_brick", "dark_oak", "spruce", "spruce", BRICK),
    };
    /** Бревенчатый дом под снегом. */
    static final Look CABIN = new Look("stripped_spruce_log", new Mix(910, "spruce_log[axis=x]", 1), "white_wool", "spruce", "spruce", "spruce", COBBLE);
    static final Look BARN = new Look("dark_oak_log", new Mix(911, "red_terracotta", 6, "red_concrete", 1), "dark_oak", "spruce", "spruce", "birch", COBBLE);

    private static final String[] POTS = {"potted_poppy", "potted_dandelion", "potted_cornflower", "potted_red_tulip", "potted_azure_bluet", "potted_pink_tulip", "potted_oxeye_daisy", "potted_allium"}, CANDLES = {"candle[candles=3,lit=true]", "red_candle[candles=2,lit=true]", "potted_spruce_sapling", "green_candle[candles=3,lit=true]"};

    private final Brush b;
    private final Look k;
    private final int w, d, floors, salt;
    /** Верх каждого этажа выше предыдущего на столько блоков. */
    private static final int STEP = 4;
    /** Щипец смотрит на улицу; второй этаж нависает; крыша поднимается по два блока на шаг. */
    private boolean gable = true, jetty, steep, festive;
    private int[] posts, sidePosts;

    House(Brush b, Look k, int w, int d, int floors, int salt) {
        this.b = b;
        this.k = k;
        this.w = w;
        this.d = d;
        this.floors = floors;
        this.salt = salt;
        posts = bays(w);
        sidePosts = bays(d);
    }

    House side() {
        gable = false;
        return this;
    }

    House jetty() {
        jetty = floors > 1;
        return this;
    }

    House steep() {
        steep = true;
        return this;
    }

    /** К празднику: в окнах тёплый свет, вместо цветов свечи и ёлочки. */
    House festive() {
        festive = true;
        return this;
    }

    private static int[] bays(int n) {
        int c = Math.max(1, (int) Math.round((n - 1) / 4.0));
        int[] p = new int[c + 1];
        for (int i = 0; i <= c; i++) p[i] = (int) Math.round((n - 1) * i / (double) c);
        return p;
    }

    private static boolean in(int[] a, int v) {
        for (int i : a) if (i == v) return true;
        return false;
    }

    private double r(int a, int c, int e) {
        return hash(a, c, e, salt);
    }

    /** Полный блок из того же материала, что и ступени. */
    static String full(String s) {
        return switch (s) {
            case "brick" -> "bricks";
            case "deepslate_tile", "deepslate_brick", "stone_brick", "mud_brick", "cinnabar_brick", "tuff_brick", "polished_blackstone_brick", "nether_brick", "resin_brick", "prismarine_brick", "sulfur_brick" -> s + "s";
            case "polished_andesite", "cobblestone", "blackstone", "polished_deepslate", "dark_prismarine", "prismarine", "cobbled_deepslate" -> s;
            default -> s.endsWith("_concrete") || s.endsWith("_wool") ? s : s + "_planks";
        };
    }

    /** Верх стен: на этой высоте начинается крыша. */
    int top() {
        return floors * STEP;
    }

    void build() {
        base();
        for (int f = 0; f < floors; f++) floor(f);
        roof();
        door();
        chimney();
        for (int f = 0; f < floors; f++) furnish(f);
        yard();
    }

    /** Фундамент опускается до земли, даже если дом стоит на склоне. */
    private void base() {
        for (int z = -1; z <= d; z++) for (int x = -1; x <= w; x++) {
            boolean in = x >= 0 && z >= 0 && x < w && z < d;
            if (in) {
                for (int y = 0; y > -8; y--) {
                    String was = b.get(x, y, z);
                    boolean solid = !was.equals("air") && Blocks.solid(Blocks.name(was));
                    boolean rim = x == 0 || z == 0 || x == w - 1 || z == d - 1;
                    if (y < 0 && solid) break;
                    b.set(x, y, z, rim ? k.base.at(x, y, z) : y == 0 ? k.wood + "_planks" : "dirt");
                }
                for (int y = 1; y <= top() + (steep ? w + 4 : w / 2 + 3); y++) b.set(x, y, z, "air");
            } else { // земля вплотную к стенам не выше порога
                String turf = null;
                for (int y = 6; y >= 1; y--) {
                    String n = Blocks.name(b.get(x, y, z));
                    if (n.endsWith("_log") || n.endsWith("_leaves") || n.equals("air")) continue;
                    if (turf == null && Blocks.solid(n)) turf = b.get(x, y, z);
                    b.set(x, y, z, "air");
                }
                if (turf != null) b.set(x, 0, z, turf);
            }
        }
    }

    private int out(int f) {
        return jetty && f > 0 ? 1 : 0;
    }

    private void floor(int f) {
        int y0 = f * STEP, o = out(f);
        for (int z = 0; z < d + o; z++) for (int x = 0; x < w; x++) {
            boolean ex = x == 0 || x == w - 1, ez = z == 0 || z == d - 1 + o;
            if (f > 0) b.set(x, y0, z, ex || ez ? beam(ez) : k.wood + "_planks");
            if (!ex && !ez) continue;
            boolean post = ex && ez || ez && in(posts, x) || ex && (in(sidePosts, z) || z == d - 1 + o);
            for (int y = 1; y < STEP; y++) b.set(x, y0 + y, z, post ? k.log : f == 0 && y == 1 ? k.base.at(x, y, z) : wall(x, y0 + y, z, ez));
            b.set(x, y0 + STEP, z, beam(ez));
        }
        if (o > 0) for (int x = 0; x < w; x++) { // подпорки под нависающим этажом
            if (in(posts, x)) b.set(x, y0 - 1, d, k.wood + "_stairs[facing=north,half=top]");
        }
        for (int i = 0; i + 1 < posts.length; i++) {
            int a = posts[i] + 1, c = posts[i + 1] - 1, mid = (a + c) / 2;
            boolean door = f == 0 && i == doorBay();
            if (!door) window(a, c, y0, d - 1 + o, 0, 1);
            window(a, c, y0, 0, 0, -1);
        }
        for (int i = 0; i + 1 < sidePosts.length; i++) {
            window(sidePosts[i] + 1, sidePosts[i + 1] - 1, y0, 0, -1, 0);
            window(sidePosts[i] + 1, sidePosts[i + 1] - 1, y0, w - 1, 1, 0);
        }
    }

    private String wall(int x, int y, int z, boolean alongX) {
        String s = k.fill.at(x, y, z);
        return s.endsWith("[axis=x]") && !alongX ? s.replace("axis=x", "axis=z") : s;
    }

    private String beam(boolean alongX) {
        return k.log + "[axis=" + (alongX ? "x" : "z") + "]";
    }

    private int doorBay() {
        return (posts.length - 1) / 2;
    }

    /** Окно в пролёте от a до c. nx, nz: куда смотрит стена; at: её координата поперёк. */
    private void window(int a, int c, int y0, int at, int nx, int nz) {
        int n = c - a + 1, mid = (a + c) / 2;
        if (n < 1) return;
        String face = nz > 0 ? "south" : nz < 0 ? "north" : nx > 0 ? "east" : "west";
        int from = n % 2 == 1 ? mid : mid, to = n % 2 == 1 ? mid : mid + 1;
        for (int i = from; i <= to; i++) for (int y = 2; y <= 3; y++) put(i, y0 + y, at, nx, nz, 0, festive ? "yellow_stained_glass_pane" : "glass_pane");
        boolean outside = clear(from, y0 + 2, at, nx, nz);
        if (n >= 3 && outside) for (int y = 2; y <= 3; y++) {
            put(from - 1, y0 + y, at, nx, nz, 1, k.trap + "_trapdoor[facing=" + face + ",open=true]");
            put(to + 1, y0 + y, at, nx, nz, 1, k.trap + "_trapdoor[facing=" + face + ",open=true]");
        }
        if (outside && r(from, y0, at + nx * 7 + nz * 13) < 0.72) for (int i = from; i <= to; i++) {
            put(i, y0 + 1, at, nx, nz, 1, k.trap + "_trapdoor[facing=" + face + ",half=top]");
            String[] pots = festive ? CANDLES : POTS;
            put(i, y0 + 2, at, nx, nz, 1, pots[(int) (r(i, y0, at + 5) * pots.length)]);
        }
    }

    private boolean clear(int i, int y, int at, int nx, int nz) {
        int x = nz != 0 ? i : at + nx, z = nz != 0 ? at + nz : i;
        return b.get(x, y, z).equals("air");
    }

    private void put(int i, int y, int at, int nx, int nz, int off, String block) {
        if (nz != 0) set(i, y, at + nz * off, block, off > 0);
        else set(at + nx * off, y, i, block, off > 0);
    }

    private void set(int x, int y, int z, String block, boolean gentle) {
        if (gentle) b.fill(x, y, z, block);
        else b.set(x, y, z, block);
    }

    // ---------- крыша ----------

    private void roof() {
        int o = out(floors - 1), deep = d + o, span = gable ? w : deep, len = gable ? deep : w, half = (span + 1) / 2;
        for (int i = 0; i <= half; i++) {
            int a = i - 1, c = span - i, y = top() + (steep ? i * 2 : i);
            for (int t = -1; t <= len; t++) {
                String m = t == -1 || t == len ? k.edge : k.roof;
                if (a > c) continue;
                if (a == c) { // конёк
                    ridge(a, y, t, m);
                    continue;
                }
                slope(a, y, t, true, m);
                slope(c, y, t, false, m);
            }
            // щипцы: каркас и маленькое окно
            for (int s = 0; s < 2; s++) {
                int t = s == 0 ? 0 : len - 1;
                for (int q = a + 1; q < c; q++) for (int j = 0; j < (steep ? 2 : 1); j++) {
                    int yy = y + j, mid = (span - 1) / 2;
                    if (yy == top()) continue;
                    boolean post = q == mid && yy > top() + 3 || Math.abs(q - mid) == 2 && yy <= top() + 3 && span >= 9;
                    String block = q == mid && (yy == top() + 1 || yy == top() + 2) && span >= 7 ? "glass_pane" : yy == top() + 3 && span >= 9 ? k.log + "[axis=" + (gable ? "x" : "z") + "]" : post ? k.log : wall(q, yy, t, gable);
                    at(q, yy, t, block);
                }
            }
        }
        // чердак: пол и свет
        for (int z = 1; z < deep - 1; z++) for (int x = 1; x < w - 1; x++) b.set(x, top(), z, k.wood + "_planks");
        b.set(w / 2, top() + 1, deep / 2, "lantern");
    }

    private void at(int q, int y, int t, String block) {
        if (gable) b.set(q, y, t, block);
        else b.set(t, y, q, block);
    }

    private void slope(int q, int y, int t, boolean low, String m) {
        String f = gable ? low ? "east" : "west" : low ? "south" : "north";
        if (steep) {
            at(q, y, t, full(m));
            at(q, y + 1, t, m + "_stairs[facing=" + f + "]");
        } else at(q, y, t, m + "_stairs[facing=" + f + "]");
    }

    private void ridge(int q, int y, int t, String m) {
        at(q, y, t, full(m));
        at(q, y + 1, t, m + "_slab");
    }

    // ---------- дверь, труба, двор ----------

    private int doorX() {
        int i = doorBay();
        return (posts[i] + posts[i + 1]) / 2;
    }

    private void door() {
        int x = doorX(), z = d - 1;
        for (int y = 1; y <= 3; y++) for (int dx = -1; dx <= 1; dx++) if (!in(posts, x + dx)) b.set(x + dx, y, z, dx == 0 ? "air" : y == 1 ? k.base.at(x + dx, y, z) : wall(x + dx, y, z, true));
        b.set(x, 1, z, k.wood + "_door[facing=north,half=lower]");
        b.set(x, 2, z, k.wood + "_door[facing=north,half=upper]");
        b.set(x, 3, z, k.log + "[axis=x]");
        // крыльцо: ступени до земли и навес с фонарём
        for (int i = 0; i < 6 && open(x, -i, d + i); i++) for (int dx = -1; dx <= 1; dx++) {
            b.set(x + dx, -i, d + i, "stone_brick_stairs[facing=north]");
            for (int y = -i - 1; y > -i - 6 && open(x + dx, y, d + i); y--) b.set(x + dx, y, d + i, k.base.at(x + dx, y, d + i));
        }
        if (!jetty) {
            for (int dx = -1; dx <= 1; dx++) b.fill(x + dx, 3, d, dx == 0 ? k.wood + "_slab[type=top]" : k.wood + "_stairs[facing=" + (dx < 0 ? "east" : "west") + "]");
        }
        b.fill(x + 1, 2, d, "lantern[hanging=true]");
    }

    private void chimney() {
        int x = r(1, 1, 1) < 0.5 ? 1 : w - 2, z = 1, high = top() + (steep ? (Math.min(w, d) + 3) : Math.min(w, d) / 2 + 3);
        if (!gable) z = 2;
        for (int y = 1; y <= high; y++) b.set(x, y, z, "bricks");
        b.set(x, 1, z, "smoker[facing=south,lit=true]");
        b.set(x, high + 1, z, "campfire[lit=true,signal_fire=false]");
        for (String f : new String[] {"north", "south", "east", "west"}) b.fill(x + (f.equals("east") ? 1 : f.equals("west") ? -1 : 0), high + 1, z + (f.equals("south") ? 1 : f.equals("north") ? -1 : 0), k.trap + "_trapdoor[facing=" + f + ",open=true]");
    }

    /** Стол, кровать, полки: чтобы за окном и внутри было на что смотреть. */
    private void furnish(int f) {
        int y = f * STEP + 1, x1 = w - 2, z1 = d - 2;
        int cx = w / 2, cz = d / 2;
        b.set(cx, y + 2, cz, "lantern[hanging=true]");
        b.set(cx, y + 3 - 1, cz, "lantern[hanging=true]");
        if (f == 0) {
            b.set(cx, y, cz, k.wood + "_fence");
            b.set(cx, y + 1, cz, "white_carpet");
            b.fill(cx - 1, y, cz, k.wood + "_stairs[facing=west]");
            b.fill(cx + 1, y, cz, k.wood + "_stairs[facing=east]");
            b.fill(1, y, z1, "barrel[facing=up]");
            b.fill(1, y + 1, z1, "potted_fern");
            b.fill(x1, y, z1, "crafting_table");
            b.fill(x1, y, 1, "bookshelf");
            b.fill(x1, y + 1, 1, "bookshelf");
            b.fill(1, y, 1, "bookshelf");
            b.fill(1, y + 1, 1, "bookshelf");
        } else {
            String c = new String[] {"red", "blue", "green", "white", "yellow", "brown"}[(int) (r(f, 2, 2) * 6)];
            b.fill(1, y, 2, c + "_bed[facing=north,part=foot]");
            b.fill(1, y, 1, c + "_bed[facing=north,part=head]");
            b.fill(2, y, 1, "chest[facing=south]");
            for (int x = 2; x < x1; x++) for (int z = 3; z < z1; z++) b.fill(x, y, z, c + "_carpet");
            b.fill(x1, y, z1, "bookshelf");
            b.fill(x1, y + 1, z1, "bookshelf");
        }
        if (floors > 1) { // лестница наверх вдоль стены
            int lx = x1, lz = 2;
            for (int yy = f == 0 ? 1 : f * STEP; yy <= Math.min(floors - 1, f + 1) * STEP; yy++) b.set(lx, yy, lz, "ladder[facing=west]");
        }
    }

    private void yard() {
        double q = r(3, 3, 3);
        int x = doorX();
        if (q < 0.35 && x + 3 < w) {
            stand(w - 1, d, "barrel[facing=up]");
            stand(w - 2, d, "barrel[facing=up]");
            put2(w - 1, d, "barrel[facing=south]");
        } else if (q < 0.6) {
            stand(0, d, k.wood.equals("oak") ? "oak_log[axis=x]" : "spruce_log[axis=x]");
            stand(1, d, k.wood.equals("oak") ? "oak_log[axis=x]" : "spruce_log[axis=x]");
        } else if (q < 0.8) stand(0, d, festive ? "spruce_leaves[persistent=true]" : "flowering_azalea");
        if (r(4, 4, 4) < 0.5) stand(w - 1, d, festive ? "spruce_leaves[persistent=true]" : "flowering_azalea");
    }

    private boolean open(int x, int y, int z) {
        return !Blocks.solid(Blocks.name(b.get(x, y, z)));
    }

    private int ground(int x, int z) {
        int y = 2;
        while (y > -8 && open(x, y, z)) y--;
        return y;
    }

    private void stand(int x, int z, String block) {
        b.fill(x, ground(x, z) + 1, z, block);
    }

    private void put2(int x, int z, String block) {
        b.fill(x, ground(x, z) + 1, z, block);
    }
}
