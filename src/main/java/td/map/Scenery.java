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
        for (int s = -1; s <= 1; s += 2) for (int k = -4; k <= 7; k++) put(x, z, along, 0, s * 3, y + k, k <= 1 ? "polished_deepslate" : "red_concrete");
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
        Mix stone = new Mix(421, "stone_bricks", 4, "mossy_stone_bricks", 2, "andesite", 2);
        for (int dz = -6; dz <= 6; dz++) for (int dx = -6; dx <= 6; dx++) { // помост доходит до земли
            for (int k = 1; k <= 30; k++) b.set(x + dx, y + k, z + dz, "air");
            boolean out = Math.abs(dx) == 6 || Math.abs(dz) == 6;
            for (int k = out ? 0 : 1; k > -7; k--) {
                if (k < 0 && Blocks.solid(Blocks.name(b.get(x + dx, y + k, z + dz)))) break;
                b.set(x + dx, y + k, z + dz, k == 1 ? "polished_andesite" : stone.at(x + dx, k, z + dz));
            }
            boolean rail = Math.max(Math.abs(dx), Math.abs(dz)) == 5 && !(dz == 5 && Math.abs(dx) <= 1);
            if (rail) b.set(x + dx, y + 2, z + dz, Math.abs(dx) == 5 && Math.abs(dz) == 5 || dz == 5 && Math.abs(dx) == 2 ? "stripped_mangrove_log" : "mangrove_fence");
            if (dz == 6 && Math.abs(dx) <= 1) b.set(x + dx, y + 1, z + dz, "polished_andesite_stairs[facing=north]");
        }
        for (int s = -1; s <= 1; s += 2) b.set(x + s * 2, y + 3, z + 5, "lantern");
        int base = y + 2;
        for (int t = 0; t < 3; t++) {
            int r = 3 - (t == 2 ? 1 : 0), h = t == 0 ? 4 : 3;
            for (int k = 0; k < h; k++) for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) {
                boolean cx = Math.abs(dx) == r, cz = Math.abs(dz) == r;
                if (!cx && !cz) continue;
                boolean door = t == 0 && dz == r && Math.abs(dx) <= 1 && k < 3;
                b.set(x + dx, base + k, z + dz, door ? "air" : cx && cz ? "stripped_mangrove_log" : k == h - 1 ? "red_terracotta" : (dx == 0 || dz == 0) && k > 0 ? "yellow_stained_glass" : "white_terracotta");
            }
            if (t == 0) { // алтарь, колокол и подушки
                b.box(x - 1, base, z - 2, x + 1, base, z - 2, "polished_deepslate");
                b.set(x, base + 1, z - 2, "gold_block");
                for (int s = -1; s <= 1; s += 2) {
                    b.set(x + s, base + 1, z - 2, "potted_cherry_sapling");
                    b.set(x + s * 2, base, z - 1, "red_wool");
                    b.set(x + s * 2, base, z + 1, "red_wool");
                    b.set(x + s * 2, base + 2, z - 2, "lantern");
                    b.set(x + s * 2, base + 1, z - 2, "mangrove_fence");
                    b.set(x + s * 2, base, z - 2, "mangrove_fence");
                }
                for (int k = 0; k <= 4; k++) b.set(x, base, z + 3 - k, "red_carpet");
            }
            b.set(x, base + h - 1, z, "shroomlight");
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

    void snowman(int x, int y, int z) {
        b.set(x, y + 1, z, "snow_block");
        b.set(x, y + 2, z, "snow_block");
        b.set(x, y + 3, z, "carved_pumpkin[facing=south]");
    }

    // ---------- осень ----------

    /** Ветряная мельница на каменном основании: восьмигранная башня, балкон, крылья смотрят на север, дверь на восток. */
    void windmill(int x, int y, int z) {
        int hub = y + 17, plane = z - 7;
        for (int dz = -7; dz <= 7; dz++) for (int dx = -7; dx <= 7; dx++) {
            double q = Math.max(Math.max(Math.abs(dx), Math.abs(dz)), (Math.abs(dx) + Math.abs(dz)) * 0.74);
            if (q <= 6.4) for (int k = 1; k <= 8; k++) b.set(x + dx, y + k, z + dz, "air");
            for (int k = -5; k <= 15; k++) {
                double r = k <= 3 ? 5.2 : 4.7 - (k - 3) * 0.08;
                if (q > r || k < 0 && Blocks.solid(Blocks.name(b.get(x + dx, y + k, z + dz)))) continue;
                boolean edge = q > r - 1, rib = Math.abs(dx) == Math.abs(dz) || Math.abs(Math.abs(dx) - Math.abs(dz)) >= 4 && (dx == 0 || dz == 0);
                b.set(x + dx, y + k, z + dz, !edge ? k <= 0 || k == 5 || k == 10 || k == 15 ? "spruce_planks" : "air" : k <= 3 ? House.COBBLE.at(x + dx, k, z + dz) : k == 4 || k == 10 || k == 15 ? "stripped_dark_oak_log[axis=" + (Math.abs(dz) >= Math.abs(dx) ? "x" : "z") + "]" : rib ? "stripped_dark_oak_log" : House.WHITE.at(x + dx, k, z + dz));
            }
            // балкон на подпорках
            if (q > 4.7 && q <= 6.3) {
                b.set(x + dx, y + 5, z + dz, "spruce_slab[type=top]");
                if (q > 5.6) b.set(x + dx, y + 6, z + dz, "spruce_fence");
            }
            // шатёр: ряды гонта, каждый на блок уже
            for (int k = 0; k <= 5; k++) {
                double r = 5.4 - k * 0.95;
                if (q <= r) b.set(x + dx, y + 16 + k, z + dz, q > r - 1 && k < 5 ? hash(x + dx, k, z + dz, 442) < 0.2 ? "spruce_planks" : "dark_oak_planks" : k == 0 ? "spruce_planks" : "dark_oak_planks");
            }
        }
        b.set(x, y + 22, z, "dark_oak_fence");
        b.set(x, y + 23, z, "lightning_rod");
        for (int k : new int[] {7, 12}) for (int[] w : new int[][] {{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) for (int i = 0; i < 2; i++) { // окна
            boolean ew = w[0] != 0;
            int e = k == 7 ? 4 : 3, wx = x + Integer.signum(w[0]) * e, wz = z + Integer.signum(w[1]) * e;
            if (k == 12 && w[1] < 0) continue;
            b.set(wx, y + k + i, wz, "glass_pane");
        }
        for (int k : new int[] {3, 8, 13}) b.set(x, y + k, z + 1, "lantern[hanging=" + (k == 3) + "]");
        b.set(x, y + 4, z + 1, "spruce_planks");
        // дверь с крыльцом и выход на балкон
        for (int k = 1; k <= 2; k++) b.set(x + 5, y + k, z, "spruce_door[facing=west,half=" + (k == 1 ? "lower" : "upper") + "]");
        for (int s = -1; s <= 1; s++) b.set(x + 6, y + 3, z + s, "spruce_slab[type=top]");
        b.set(x + 6, y, z, "cobblestone");
        for (int k = 6; k <= 7; k++) b.set(x, y + k, z + 4, "spruce_door[facing=north,half=" + (k == 6 ? "lower" : "upper") + "]");
        // лестница внутри, жернов и мешки
        for (int k = 1; k <= 14; k++) b.set(x - 3, y + k, z, k <= 14 ? "ladder[facing=east]" : "air");
        b.set(x, y + 1, z, "smooth_stone");
        b.set(x, y + 2, z, "grindstone[face=floor,facing=east]");
        b.set(x + 1, y + 1, z + 3, "barrel[facing=up]");
        b.set(x, y + 1, z + 3, "barrel[facing=up]");
        b.set(x, y + 2, z + 3, "barrel[facing=south]");
        b.set(x - 1, y + 1, z - 3, "hay_block");
        b.set(x, y + 1, z - 3, "hay_block[axis=x]");
        b.set(x, y + 2, z - 3, "hay_block");
        // вал и четыре крыла: лонжерон, решётка и полотно с одной стороны
        for (int dz = plane; dz <= z; dz++) b.set(x, hub, dz, "stripped_dark_oak_log[axis=z]");
        for (int q = 0; q < 4; q++) for (int i = 1; i <= 9; i++) for (int j = 0; j <= 3; j++) {
            if (j > 0 && i < 3) continue;
            int u = q == 0 ? i : q == 1 ? -j : q == 2 ? -i : j, v = q == 0 ? j : q == 1 ? i : q == 2 ? -j : -i;
            b.set(x + u, hub + v, plane, j == 0 ? "stripped_dark_oak_log[axis=" + (q % 2 == 0 ? "x" : "y") + "]" : j == 3 || i == 3 || i == 9 || i == 6 ? "dark_oak_fence" : "white_wool");
        }
        b.set(x, hub, plane - 1, "gold_block");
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

    /** Беседка: восемь резных столбов, скамьи по кругу, медная крыша и очаг в середине. */
    void pavilion(int x, int y, int z) {
        for (int dz = -6; dz <= 6; dz++) for (int dx = -6; dx <= 6; dx++) {
            double q = Math.max(Math.max(Math.abs(dx), Math.abs(dz)), (Math.abs(dx) + Math.abs(dz)) * 0.72);
            if (q > 6) continue;
            for (int k = 1; k <= 9; k++) b.set(x + dx, y + k, z + dz, "air");
            boolean out = q > 5, ring = q > 4 && q <= 5;
            for (int k = out ? 0 : 1; k > -6; k--) {
                if (k < 0 && Blocks.solid(Blocks.name(b.get(x + dx, y + k, z + dz)))) break;
                b.set(x + dx, y + k, z + dz, k == 1 ? ring ? "polished_granite" : (dx + dz & 1) == 0 ? "mud_bricks" : "packed_mud" : House.COBBLE.at(x + dx, k, z + dz));
            }
            // крыша: каждый ряд на блок выше и уже
            for (int k = 0; k <= 5; k++) {
                double r = 6 - k * 1.05;
                if (q > r || q <= r - 2) continue;
                String m = hash(x + dx, k, z + dz, 462) < 0.3 ? "waxed_weathered_cut_copper" : "waxed_oxidized_cut_copper";
                b.set(x + dx, y + 7 + k, z + dz, k == 0 && q > 5 ? m + "_slab" : m);
            }
        }
        for (int i = 0; i < 8; i++) {
            int cx = x + new int[] {5, 5, 2, -2, -5, -5, -2, 2}[i], cz = z + new int[] {-2, 2, 5, 5, 2, -2, -5, -5}[i];
            for (int k = 2; k <= 6; k++) b.set(cx, y + k, cz, k == 2 ? "polished_granite" : k == 6 ? "dark_oak_log[axis=" + (Math.abs(cx - x) == 5 ? "z" : "x") + "]" : "stripped_dark_oak_log");
            if (i % 2 == 0) b.set(x + (cx - x) * 3 / 5, y + 6, z + (cz - z) * 3 / 5, "lantern[hanging=true]");
        }
        for (int i = -1; i <= 1; i++) { // балки между столбами и скамьи
            for (int s = -1; s <= 1; s += 2) {
                b.set(x + s * 5, y + 6, z + i, "dark_oak_log[axis=z]");
                b.set(x + i, y + 6, z + s * 5, "dark_oak_log[axis=x]");
                b.set(x + s * 4, y + 2, z + i, "dark_oak_stairs[facing=" + (s > 0 ? "east" : "west") + "]");
            }
            b.set(x + i, y + 2, z - 4, "dark_oak_stairs[facing=north]");
            for (int s = -1; s <= 1; s += 2) b.set(x + i, y + 1, z + s * 6, "mud_brick_stairs[facing=" + (s > 0 ? "north" : "south") + "]");
        }
        for (int[] c : new int[][] {{3, 4}, {4, 3}, {-3, 4}, {-4, 3}, {3, -4}, {4, -3}, {-3, -4}, {-4, -3}}) b.set(x + c[0], y + 6, z + c[1], "dark_oak_planks");
        b.set(x, y + 13, z, "gold_block");
        b.set(x, y + 14, z, "lightning_rod");
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) b.set(x + dx, y + 1, z + dz, dx == 0 && dz == 0 ? "netherrack" : "polished_granite");
        b.set(x, y + 2, z, "campfire[lit=true]");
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
