package td.map;

import static td.map.Noise.hash;

/** Постройки и украшения островов. Координаты передают готовыми, y везде означает верхний блок земли. */
final class Scenery {
    private final Brush b;
    private final String color;

    Scenery(Brush b, String color) {
        this.b = b;
        this.color = color;
    }

    // ---------- тёмный остров ----------

    private static final Mix BONE = new Mix(401, "bone_block", 7, "calcite", 4, "diorite", 1.4, "mushroom_stem", 2);
    static final Mix BASALT = new Mix(402, "basalt", 6, "polished_basalt", 2, "smooth_basalt", 3, "blackstone", 2);

    /** Огромный череп: мобы выходят у него изо рта. Лицо в точке x смотрит на восток, рот шириной с дорогу. */
    void skull(int x, int y, int z) {
        for (int v = 0; v <= 21; v++) for (int w = -12; w <= 12; w++) for (int u = -21; u <= 3; u++) {
            double cran = Math.pow((u + 9.5) / 11, 2) + Math.pow((v - 11.5) / 9, 2) + Math.pow(w / 10.2, 2);
            double jaw = Math.pow((u + 5) / 8.5, 4) + Math.pow((v - 4.5) / 6.4, 4) + Math.pow(w / 6.6, 4), cheek = Math.pow((u + 3.5) / 5, 2) + Math.pow((v - 7.2) / 2.6, 2) + Math.pow(w / 9, 2);
            if (cran > 1 && jaw > 1 && cheek > 1) continue;
            if (v == 0) {
                b.set(x + u, y, z + w, Theme.DARK.road.at(u, 0, w));
                continue;
            }
            double eye = Math.pow((u - 0.5) / 5.5, 2) + Math.pow((v - 11.2) / 2.9, 2) + Math.pow((Math.abs(w) - 4.4) / 2.9, 2);
            boolean nose = u > -3 && v >= 7 && v <= 9 && Math.abs(w) <= (v == 7 ? 1 : v == 8 ? 1 : 0), mouth = Math.abs(w) <= 2 && v <= 6 || Math.abs(w) <= 1 && v == 7 && u < -1;
            if (mouth) b.set(x + u, y + v, z + w, u < -9 ? "black_concrete" : "air");
            else if (eye < 1) b.set(x + u, y + v, z + w, eye < 0.55 || u > -4 ? "air" : "shroomlight");
            else if (nose) b.set(x + u, y + v, z + w, "black_concrete");
            else b.set(x + u, y + v, z + w, v <= 6 && Math.abs(w) == 3 && u > -6 ? "bone_block" : BONE.at((x + u) / 2, v / 2, (z + w) / 2));
        }
        for (int s = -1; s <= 1; s += 2) for (int v = 10; v <= 12; v++) for (int k = 3; k <= 6; k++) b.set(x - 4, y + v, z + s * k, v == 11 && (k == 4 || k == 5) ? "shroomlight" : "red_nether_bricks"); // горящие глаза
        for (int w = -2; w <= 2; w++) { // зубы и портал
            if (w % 2 == 0) for (int v = 6; v >= 5; v--) b.set(x + 1, y + v, z + w, v == 5 ? "quartz_slab[type=top]" : "quartz_block");
            for (int v = 1; v <= 6; v++) b.set(x - 5, y + v, z + w, "nether_portal[axis=z]");
        }
        // рога
        for (int s = -1; s <= 1; s += 2) for (double t = 0; t <= 1; t += 0.03) {
            double a = t * 2.1, cx = x - 8 + Math.sin(a) * 6, cy = y + 16 + t * 10 + Math.sin(a) * 1.5, cz = z + s * (8 + Math.sin(a * 1.2) * 6), rad = 2 * (1 - t) + 0.4;
            for (int v = (int) Math.floor(cy - rad); v <= cy + rad; v++) for (int w = (int) Math.floor(cz - rad); w <= cz + rad; w++) for (int u = (int) Math.floor(cx - rad); u <= cx + rad; u++)
                if (Math.hypot(Math.hypot(u + 0.5 - cx, v + 0.5 - cy), w + 0.5 - cz) <= Math.max(0.6, rad)) b.set(u, v, w, t > 0.8 ? "bone_block" : t % 0.2 < 0.05 ? "gilded_blackstone" : "polished_blackstone");
        }
        // маяк цвета врага на макушке
        int top = y + 20;
        b.box(x - 11, top - 1, z - 1, x - 9, top - 1, z + 1, "iron_block");
        b.box(x - 11, top, z - 1, x - 9, top, z + 1, "polished_blackstone_bricks");
        b.set(x - 10, top, z, "beacon");
        b.set(x - 10, top + 1, z, color.equals("blue") ? "red_stained_glass" : "blue_stained_glass");
    }

    /** Гряда острых шипов вокруг точки. */
    void spikes(int x, int y, int z, int n, double spread, double tall, Mix mix, int salt) {
        for (int i = 0; i < n; i++) {
            double a = i * 2.4 + hash(i, 1, 0, salt), d = spread * Math.sqrt(i / (double) n), h = tall * (1 - 0.6 * d / Math.max(1, spread)) * (0.75 + hash(i, 2, 0, salt) * 0.5);
            Plants.spike(b, x + 0.5 + Math.cos(a) * d, y, z + 0.5 + Math.sin(a) * d, 0.9 + h / 9, h, (hash(i, 3, 0, salt) - 0.5) * 1.6, mix);
        }
    }

    /** Озерцо: вода или лава вровень с землёй, вокруг берег. */
    void pond(int x, int y, int z, double r, String fluid, Mix bed, Mix rim, int salt) {
        Noise n = new Noise(salt);
        int m = (int) r + 4;
        for (int dz = -m; dz <= m; dz++) for (int dx = -m; dx <= m; dx++) {
            double d = Math.hypot(dx, dz) + n.at((x + dx) / 4.0, (z + dz) / 4.0) * 1.7;
            if (d > r + 1.6 || b.get(x + dx, y - 2, z + dz).equals("air")) continue;
            for (int k = 1; k <= 3; k++) b.set(x + dx, y + k, z + dz, "air");
            if (d > r) {
                b.set(x + dx, y, z + dz, rim.at(x + dx, y, z + dz));
                continue;
            }
            int deep = d < r * 0.55 ? 3 : d < r * 0.85 ? 2 : 1;
            for (int k = 0; k <= deep; k++) b.set(x + dx, y - k, z + dz, k == deep ? bed.at(x + dx, k, z + dz) : fluid);
        }
    }

    /** Поток с края острова: лента шириной width уходит вниз и внизу распадается на струи. dx, dz: куда падает. */
    void fall(int x, int y, int z, int dx, int dz, int width, int reach, int bottom, String fluid) {
        for (int i = 0; i < width; i++) {
            int fx = x + (dx == 0 ? i : 0), fz = z + (dz == 0 ? i : 0), k = 0;
            while (k < reach && !b.get(fx + dx * k, y - 1, fz + dz * k).equals("air")) { // русло до самого обрыва
                b.set(fx + dx * k, y, fz + dz * k, fluid);
                for (int u = 1; u <= 3; u++) b.set(fx + dx * k, y + u, fz + dz * k, "air");
                k++;
            }
            int end = bottom + (int) (hash(fx, 0, fz, 411) * 14);
            for (int v = y; v >= end; v--) b.set(fx + dx * k, v, fz + dz * k, fluid + "[level=8]");
        }
    }

    // ---------- остров сакуры ----------

    /** Красные ворота. along: проход вдоль оси X. */
    void torii(int x, int y, int z, boolean along) {
        for (int s = -1; s <= 1; s += 2) for (int k = 0; k <= 7; k++) put(x, z, along, 0, s * 3, y + k, k == 0 ? "polished_deepslate" : "red_concrete");
        for (int i = -4; i <= 4; i++) put(x, z, along, 0, i, y + 6, "red_concrete");
        for (int i = -5; i <= 5; i++) {
            put(x, z, along, 0, i, y + 8, Math.abs(i) == 5 ? "red_concrete" : "red_terracotta");
            put(x, z, along, 0, i, y + 9, Math.abs(i) == 5 ? "polished_deepslate" : "polished_deepslate_slab");
        }
        put(x, z, along, 0, 0, y + 7, "gold_block");
    }

    private void put(int x, int z, boolean along, int f, int side, int y, String block) {
        b.set(along ? x + f : x + side, y, along ? z + side : z + f, block);
    }

    /** Трёхъярусная пагода. */
    void pagoda(int x, int y, int z) {
        b.box(x - 5, y, z - 5, x + 5, y, z + 5, new Mix(421, "stone_bricks", 4, "mossy_stone_bricks", 2, "andesite", 2));
        b.box(x - 4, y + 1, z - 4, x + 4, y + 1, z + 4, "polished_andesite");
        int base = y + 2;
        for (int t = 0; t < 3; t++) {
            int r = 3 - (t == 2 ? 1 : 0), h = t == 0 ? 4 : 3;
            for (int k = 0; k < h; k++) for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) {
                boolean cx = Math.abs(dx) == r, cz = Math.abs(dz) == r;
                if (!cx && !cz) continue;
                boolean door = t == 0 && dz == r && Math.abs(dx) <= 1 && k < 3;
                b.set(x + dx, base + k, z + dz, door ? "air" : cx && cz ? "stripped_mangrove_log" : k == h - 1 ? "red_terracotta" : (dx == 0 || dz == 0) && k > 0 ? "yellow_stained_glass" : "white_terracotta");
            }
            b.set(x, base + 1, z, "shroomlight");
            // крыша с загнутыми углами
            int y1 = base + h, o = r + 2;
            for (int k = 0; k < 3; k++) for (int dz = -o + k; dz <= o - k; dz++) for (int dx = -o + k; dx <= o - k; dx++) {
                boolean edge = Math.abs(dx) == o - k || Math.abs(dz) == o - k, corner = Math.abs(dx) == o - k && Math.abs(dz) == o - k;
                if (edge) b.set(x + dx, y1 + k, z + dz, corner ? "dark_prismarine" : "dark_prismarine_stairs[facing=" + (Math.abs(dz) == o - k ? dz < 0 ? "south" : "north" : dx < 0 ? "east" : "west") + "]");
                else if (k == 2 || k == 0) b.set(x + dx, y1 + k, z + dz, "dark_prismarine");
                if (corner && k == 0) {
                    b.set(x + dx, y1 + 1, z + dz, "dark_prismarine_slab");
                    b.set(x + dx, y1 - 1, z + dz, "lantern[hanging=true]");
                }
            }
            base = y1 + 2;
        }
        b.set(x, base + 1, z, "gold_block");
        for (int k = 2; k <= 5; k++) b.set(x, base + k, z, k % 2 == 0 ? "gold_block" : "lightning_rod");
    }

    // ---------- снежный остров ----------

    static final Mix ICE = new Mix(431, "packed_ice", 6, "blue_ice", 3, "snow_block", 1);

    /** Бревенчатый дом с заснеженной крышей. */
    void cabin(int x, int y, int z) {
        b.box(x - 4, y, z - 3, x + 4, y, z + 3, "cobblestone");
        for (int k = 1; k <= 4; k++) for (int dz = -3; dz <= 3; dz++) for (int dx = -4; dx <= 4; dx++) {
            boolean ex = Math.abs(dx) == 4, ez = Math.abs(dz) == 3;
            b.set(x + dx, y + k, z + dz, !ex && !ez ? "air" : ex && ez ? "stripped_spruce_log" : k <= 1 ? "cobblestone" : "spruce_log[axis=" + (ez ? "x" : "z") + "]");
        }
        for (int dx : new int[] {-2, 2}) for (int s = -1; s <= 1; s += 2) {
            b.set(x + dx, y + 2, z + s * 3, "yellow_stained_glass");
            b.set(x + dx, y + 3, z + s * 3, "yellow_stained_glass");
            b.set(x + dx, y + 2, z + s * 2, "shroomlight");
        }
        b.set(x, y + 1, z + 3, "spruce_door[facing=north,half=lower]");
        b.set(x, y + 2, z + 3, "spruce_door[facing=north,half=upper]");
        for (int i = 0; i <= 4; i++) for (int dx = -5; dx <= 5; dx++) for (int s = -1; s <= 1; s += 2) {
            int dz = s * (4 - i);
            b.set(x + dx, y + 4 + i, z + dz, i == 4 ? "spruce_planks" : "spruce_stairs[facing=" + (s < 0 ? "south" : "north") + "]");
            if (i < 4 && Math.abs(dx) == 4) for (int k = Math.abs(dz) - 1; k >= 0; k--) b.set(x + dx, y + 4 + i, z + s * k, "spruce_planks");
            if (i > 0) b.fill(x + dx, y + 5 + i, z + dz, "snow[layers=2]");
        }
        for (int k = 1; k <= 10; k++) b.set(x + 3, y + k, z - 2, k == 10 ? "campfire[lit=true]" : "cobblestone");
        b.set(x + 2, y + 1, z + 4, "barrel[facing=up]");
        for (int i = 0; i < 3; i++) b.set(x - 4 + i, y + 1, z + 4, "spruce_log[axis=x]");
        b.set(x - 3, y + 2, z + 4, "spruce_log[axis=x]");
    }

    void snowman(int x, int y, int z) {
        b.set(x, y + 1, z, "snow_block");
        b.set(x, y + 2, z, "snow_block");
        b.set(x, y + 3, z, "carved_pumpkin[facing=south]");
    }

    // ---------- осень ----------

    /** Ветряная мельница: белая башня, крылья смотрят на восток. */
    void windmill(int x, int y, int z) {
        for (int k = 0; k <= 15; k++) {
            double r = 4.4 - k * 0.11;
            for (int dz = -5; dz <= 5; dz++) for (int dx = -5; dx <= 5; dx++) {
                double q = Math.hypot(dx, dz);
                if (q > r) continue;
                boolean edge = q > r - 1.05;
                b.set(x + dx, y + k, z + dz, k == 0 ? "cobblestone" : !edge ? k % 5 == 0 ? "spruce_planks" : "air" : k <= 2 ? "cobblestone" : k % 5 == 0 ? "stripped_spruce_log" : hash(x + dx, k, z + dz, 441) < 0.12 ? "calcite" : "white_terracotta");
            }
        }
        for (int k = 0; k < 6; k++) { // купол
            double r = 4.4 * Math.sqrt(1 - Math.pow(k / 6.0, 2));
            for (int dz = -5; dz <= 5; dz++) for (int dx = -5; dx <= 5; dx++) if (Math.hypot(dx, dz) <= r) b.set(x + dx, y + 16 + k, z + dz, hash(dx, k, dz, 442) < 0.3 ? "spruce_planks" : "dark_oak_planks");
        }
        for (int[] w : new int[][] {{4, 7, 0}, {0, 7, 4}, {0, 7, -4}, {4, 12, 0}}) {
            b.set(x + (w[0] == 4 ? 3 : 0), y + w[1], z + (w[2] == 0 ? 0 : w[2] > 0 ? 3 : -3), "yellow_stained_glass");
            b.set(x + (w[0] == 4 ? 2 : 0), y + w[1], z + (w[2] == 0 ? 0 : w[2] > 0 ? 2 : -2), "shroomlight");
        }
        b.set(x, y + 1, z + 4, "spruce_door[facing=north,half=lower]");
        b.set(x, y + 2, z + 4, "spruce_door[facing=north,half=upper]");
        // крылья крест-накрест
        int hub = y + 16, fx = x + 6;
        for (int dx = 3; dx <= 6; dx++) b.set(x + dx, hub, z, "stripped_dark_oak_log[axis=x]");
        for (int i = 1; i <= 11; i++) for (int q = 0; q < 4; q++) {
            double a = Math.PI / 2 * q + 0.42;
            int cy = (int) Math.round(Math.sin(a) * i), cz = (int) Math.round(Math.cos(a) * i);
            b.set(fx, hub + cy, z + cz, "dark_oak_fence");
            if (i > 2) for (int k = 1; k <= 2; k++) b.set(fx, hub + (int) Math.round(Math.sin(a) * i + Math.cos(a) * k), z + (int) Math.round(Math.cos(a) * i - Math.sin(a) * k), i % 4 == 3 ? "white_terracotta" : "white_wool");
        }
        b.set(fx, hub, z, "stripped_dark_oak_log[axis=x]");
        b.set(fx + 1, hub, z, "gold_block");
    }

    /** Поле: грядки пшеницы и тыкв за забором. */
    void field(int x0, int y, int z0, int w, int d) {
        for (int z = z0; z < z0 + d; z++) for (int x = x0; x < x0 + w; x++) {
            for (int k = 1; k <= 3; k++) b.set(x, y + k, z, "air");
            boolean edge = x == x0 || z == z0 || x == x0 + w - 1 || z == z0 + d - 1;
            if (edge) {
                b.set(x, y, z, "coarse_dirt");
                if (!(z == z0 && x == x0 + w / 2)) b.set(x, y + 1, z, "oak_fence");
                continue;
            }
            int row = x - x0;
            b.set(x, y, z, row % 4 == 0 ? "water" : "farmland[moisture=7]");
            if (row % 4 != 0) {
                if (x < x0 + w * 0.6) b.set(x, y + 1, z, "wheat[age=7]");
                else if (hash(x, 0, z, 451) < 0.42) b.set(x, y + 1, z, hash(x, 1, z, 451) < 0.25 ? "carved_pumpkin[facing=west]" : "pumpkin");
            }
        }
    }

    /** Развалины: круг старых колонн с перемычками и костёр посередине. */
    void ruin(int x, int y, int z, double r) {
        Mix stone = new Mix(461, "stone_bricks", 4, "mossy_stone_bricks", 4, "cracked_stone_bricks", 3, "mossy_cobblestone", 1);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + 0.2;
            int cx = x + (int) Math.round(Math.cos(a) * r), cz = z + (int) Math.round(Math.sin(a) * r), h = i % 3 == 0 ? 2 + (int) (hash(i, 0, 0, 462) * 2) : 6;
            for (int k = 0; k <= h; k++) b.set(cx, y + k, cz, k == 1 ? "chiseled_stone_bricks" : stone.at(cx, k, cz));
            if (h == 6 && i % 3 == 1) {
                double a2 = (i + 1) * Math.PI / 4 + 0.2;
                for (double t = 0; t <= 1; t += 0.1) b.set((int) Math.round(Noise.mix(cx, x + Math.cos(a2) * r, t)), y + 7, (int) Math.round(Noise.mix(cz, z + Math.sin(a2) * r, t)), stone.at(cx, i, (int) (t * 10)));
            }
        }
        b.set(x, y + 1, z, "campfire[lit=true]");
        for (int[] s : new int[][] {{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) b.set(x + s[0], y + 1, z + s[1], "stripped_oak_log[axis=" + (s[0] == 0 ? "x" : "z") + "]");
    }

    // ---------- остров замка ----------

    /** Домик с двускатной крышей. Дверь на север, к дороге. */
    void cottage(int x, int y, int z, String roof, String frame, int salt) {
        b.box(x - 3, y, z - 3, x + 3, y, z + 2, "cobblestone");
        for (int k = 1; k <= 4; k++) for (int dz = -3; dz <= 2; dz++) for (int dx = -3; dx <= 3; dx++) {
            boolean ex = Math.abs(dx) == 3, ez = dz == -3 || dz == 2;
            b.set(x + dx, y + k, z + dz, !ex && !ez ? "air" : ex && ez ? frame + "_log" : k == 4 ? "stripped_" + frame + "_log[axis=" + (ez ? "x" : "z") + "]" : k == 1 ? "cobblestone" : hash(x + dx, k, z + dz, salt) < 0.2 ? "calcite" : "white_terracotta");
        }
        for (int dx : new int[] {-2, 2}) {
            b.set(x + dx, y + 2, z - 3, "yellow_stained_glass");
            b.set(x + dx, y + 2, z - 2, "shroomlight");
            b.set(x + dx, y + 1, z - 4, "flowering_azalea");
        }
        b.set(x - 3, y + 2, z, "yellow_stained_glass");
        b.set(x + 3, y + 2, z, "yellow_stained_glass");
        b.set(x, y + 1, z - 3, frame + "_door[facing=south,half=lower]");
        b.set(x, y + 2, z - 3, frame + "_door[facing=south,half=upper]");
        b.set(x, y, z - 4, "dirt_path");
        for (int i = 0; i <= 3; i++) for (int dx = -4; dx <= 4; dx++) {
            b.set(x + dx, y + 4 + i, z - 4 + i, roof + "_stairs[facing=south]");
            b.set(x + dx, y + 4 + i, z + 3 - i, roof + "_stairs[facing=north]");
            if (Math.abs(dx) == 3) for (int dz = -3 + i; dz <= 2 - i; dz++) b.set(x + dx, y + 4 + i, z + dz, i == 1 && (dz == 0 || dz == -1) ? "yellow_stained_glass" : frame + "_planks");
        }
        for (int k = 1; k <= 9; k++) b.set(x + 2, y + k, z + 1, k == 9 ? "campfire[lit=true]" : "bricks");
    }

    // ---------- по всей карте ----------

    /** Фонарь у дороги в духе острова. */
    void lamp(Theme t, int x, int y, int z, int turn) {
        switch (t) {
            case DARK -> {
                b.set(x, y + 1, z, "polished_blackstone_bricks");
                b.set(x, y + 2, z, "polished_blackstone_brick_wall");
                b.set(x, y + 3, z, "polished_blackstone_brick_wall");
                b.set(x, y + 4, z, "soul_lantern");
            }
            case CHERRY -> {
                b.set(x, y + 1, z, "mossy_stone_bricks");
                b.set(x, y + 2, z, "stone_brick_wall");
                b.set(x, y + 3, z, "shroomlight");
                b.set(x, y + 4, z, "stone_brick_slab");
                for (String f : new String[] {"north", "south", "east", "west"}) b.fill(x + (f.equals("east") ? 1 : f.equals("west") ? -1 : 0), y + 3, z + (f.equals("south") ? 1 : f.equals("north") ? -1 : 0), "cherry_trapdoor[facing=" + f + ",open=true]");
            }
            case SNOW -> {
                for (int k = 1; k <= 4; k++) b.set(x, y + k, z, k == 1 ? "stripped_spruce_log" : "spruce_fence");
                b.set(x + turn, y + 4, z, "spruce_fence");
                b.set(x + turn, y + 3, z, "lantern[hanging=true]");
                b.set(x, y + 5, z, "snow[layers=2]");
            }
            case AUTUMN -> {
                for (int k = 1; k <= 4; k++) b.set(x, y + k, z, k == 1 ? "stripped_dark_oak_log" : "dark_oak_fence");
                b.set(x + turn, y + 4, z, "dark_oak_fence");
                b.set(x + turn, y + 3, z, "lantern[hanging=true]");
                b.fill(x - turn, y + 1, z, hash(x, 0, z, 471) < 0.5 ? "jack_o_lantern[facing=north]" : "pumpkin");
            }
            case CASTLE -> {
                for (int k = 1; k <= 5; k++) b.set(x, y + k, z, k == 1 ? "chiseled_deepslate" : k == 5 ? "polished_deepslate" : "polished_deepslate_wall");
                b.set(x, y + 6, z, "lantern");
                b.set(x + 1, y + 5, z, color + "_wall_banner[facing=east]");
                b.set(x - 1, y + 5, z, color + "_wall_banner[facing=west]");
            }
        }
    }

    /** Воздушный шар: полосатый купол и корзина. */
    void balloon(int x, int y, int z, double r) {
        for (int k = (int) -r - 4; k <= r; k++) {
            double rad = k >= 0 ? Math.sqrt(Math.max(0, r * r - k * k)) : r * Math.pow(Math.max(0, 1 + k / (r + 5)), 0.62);
            for (int dz = (int) -r - 1; dz <= r + 1; dz++) for (int dx = (int) -r - 1; dx <= r + 1; dx++) {
                double q = Math.hypot(dx, dz);
                if (q > rad || q < rad - 1.6 && k < r - 2) continue;
                int part = Math.floorMod((int) Math.floor(Math.atan2(dz, dx) / Math.PI * 6 + 0.5), 12);
                b.set(x + dx, y + k, z + dz, k == 0 || k == 1 ? "yellow_wool" : part % 2 == 0 ? color + "_wool" : "white_wool");
            }
        }
        int low = y - (int) r - 9;
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
            b.set(x + dx, low, z + dz, "stripped_spruce_log");
            if (dx != 0 || dz != 0) b.set(x + dx, low + 1, z + dz, "spruce_planks");
            if (dx != 0 && dz != 0) for (int k = 2; k <= 5; k++) b.set(x + dx, low + k, z + dz, "spruce_fence");
        }
        b.set(x, low + 5, z, "shroomlight");
    }
}
