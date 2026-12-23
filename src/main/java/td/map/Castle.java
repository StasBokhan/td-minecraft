package td.map;

/**
 * Замок. Рисуется в координатах первой дороги: ворота смотрят на запад, дорога упирается в них на x = 40, ось ворот z = 29.
 * Второй замок получается зеркалом той же кистью.
 */
final class Castle {
    static final int G = Valley.GROUND, X0 = 40, X1 = 53, Z0 = 22, Z1 = 35, MID = 29;

    private static final Mix WALL = new Mix(7, "stone_bricks", 10, "cracked_stone_bricks", 1.2, "mossy_stone_bricks", 1.4, "andesite", 1.6, "polished_andesite", 0.8, "tuff_bricks", 1.6);
    private static final Mix BASE = new Mix(8, "deepslate_bricks", 5, "polished_deepslate", 2, "cobbled_deepslate", 2, "tuff_bricks", 2, "mossy_stone_bricks", 1);
    private static final Mix YARD = new Mix(9, "gravel", 3, "andesite", 2, "cobblestone", 2, "dirt_path", 2, "coarse_dirt", 1);

    private final Brush b;
    private final String color;

    Castle(Brush b, String color) {
        this.b = b;
        this.color = color;
    }

    void build() {
        b.box(X0 - 1, G - 3, Z0 - 1, X1 + 1, G - 1, Z1 + 1, BASE);
        b.box(X0 + 1, G, Z0 + 1, X1, G, Z1 - 1, YARD);
        walls();
        // у ворот две стройные башни: шире нельзя, рядом клетки под башни игрока
        turret(X0 + 2, Z0 + 2, 2.4, 13, 0);
        turret(X0 + 2, Z1 - 2, 2.4, 13, 0);
        turret(X1 - 1, Z0 + 1, 3.2, 12, 1);
        turret(X1 - 1, Z1 - 1, 3.2, 12, 1);
        gate();
        keep();
        yard();
        backGate();
    }

    /** Задний проход к мосту. */
    private void backGate() {
        for (int x = X1 - 1; x <= X1 + 1; x++) {
            b.box(x, G + 1, MID - 1, x, G + 3, MID, "air");
            for (int z = MID - 2; z <= MID + 1; z++) b.set(x, G, z, "stone_bricks");
        }
        for (int y = 1; y <= 3; y++) for (int z : new int[] {MID - 2, MID + 1}) b.set(X1, G + y, z, "polished_deepslate");
        b.box(X1, G + 4, MID - 2, X1, G + 4, MID + 1, "polished_deepslate");
        b.set(X1, G + 3, MID - 1, "stone_brick_stairs[facing=north,half=top]");
        b.set(X1, G + 3, MID, "stone_brick_stairs[facing=south,half=top]");
    }

    private void walls() {
        for (int x = X0 + 3; x <= X1; x++) for (int z : new int[] {Z0, Z1}) column(x, z);
        for (int z = Z0; z <= Z1; z++) column(X1, z);
        // боевой ход изнутри
        for (int x = X0 + 4; x < X1; x++) for (int z : new int[] {Z0 + 1, Z1 - 1}) b.set(x, G + 6, z, "stone_brick_slab[type=top]");
        for (int z = Z0 + 1; z < Z1; z++) b.set(X1 - 1, G + 6, z, "stone_brick_slab[type=top]");
        // окна-бойницы
        for (int x = X0 + 6; x <= X1 - 4; x += 3) for (int z : new int[] {Z0, Z1}) b.set(x, G + 4, z, "iron_bars");
    }

    private void column(int x, int z) {
        for (int y = 0; y <= 7; y++) b.set(x, G + y, z, y <= 1 ? BASE.at(x, y, z) : WALL.at(x, y, z));
        if (((x + z) & 1) == 0) {
            b.set(x, G + 8, z, "stone_bricks");
            b.set(x, G + 9, z, "stone_brick_slab");
        } else b.set(x, G + 8, z, "stone_brick_slab");
    }

    /** Круглая башня с цветной крышей. over: насколько крыша нависает над стеной. */
    private void turret(int cx, int cz, double r, int h, int over) {
        int n = (int) Math.ceil(r) + over;
        for (int dz = -n; dz <= n; dz++) for (int dx = -n; dx <= n; dx++) {
            double q = Math.hypot(dx, dz);
            if (q > r) continue;
            boolean edge = q > r - 0.95;
            for (int y = 0; y <= h; y++) {
                boolean floor = y == 0 || y == 7 || y == h;
                b.set(cx + dx, G + y, cz + dz, !edge && !floor ? "air" : y <= 1 ? BASE.at(cx + dx, y, cz + dz) : y == h ? "deepslate_tiles" : WALL.at(cx + dx, y, cz + dz));
            }
        }
        for (int dz = -n; dz <= n; dz++) for (int dx = -n; dx <= n; dx++) {
            double q = Math.hypot(dx, dz);
            if (over > 0 && q <= r + over && q > r) b.set(cx + dx, G + h, cz + dz, "polished_andesite_slab[type=top]");
            if (over > 0 && q <= r + over) b.set(cx + dx, G + h + 1, cz + dz, "deepslate_tiles");
        }
        int e = (int) Math.floor(r);
        for (int[] s : new int[][] {{e, 0}, {-e, 0}, {0, e}, {0, -e}}) {
            b.set(cx + s[0], G + h - 3, cz + s[1], color + "_stained_glass");
            b.set(cx + s[0], G + h - 2, cz + s[1], color + "_stained_glass");
            b.set(cx + s[0], G + 5, cz + s[1], "iron_bars");
        }
        // крыша-конус
        int y0 = G + h + 1 + over, tall = over > 0 ? 8 : 7;
        for (int i = 0; i < tall; i++) for (int dz = -n; dz <= n; dz++) for (int dx = -n; dx <= n; dx++) {
            double q = Math.hypot(dx, dz), rad = (r + over + 0.1) * Math.pow(1 - i / (double) tall, 0.9);
            if (q > Math.max(0.5, rad)) continue;
            b.set(cx + dx, y0 + i, cz + dz, Noise.hash(cx + dx, i, cz + dz, 3) < 0.28 ? color + "_terracotta" : color + "_concrete");
        }
        b.set(cx, y0 + tall, cz, "gold_block");
        b.set(cx, y0 + tall + 1, cz, "lightning_rod");
        b.set(cx, G + h - 1, cz, "lantern[hanging=true]");
    }

    private void gate() {
        // проход 4 блока в ширину между двумя башнями, над ним стена с гербом
        b.box(X0, G + 6, MID - 2, X0 + 3, G + 11, MID + 1, WALL);
        b.box(X0, G + 1, MID - 2, X0 + 3, G + 5, MID + 1, "air");
        b.box(X0 - 1, G, MID - 2, X0 + 3, G, MID + 1, YARD);
        for (int x = X0; x <= X0 + 3; x++) {
            b.set(x, G + 5, MID - 2, "stone_brick_stairs[facing=north,half=top]");
            b.set(x, G + 5, MID + 1, "stone_brick_stairs[facing=south,half=top]");
        }
        // створки ворот и поднятая решётка
        for (int z = MID - 2; z <= MID + 1; z++) {
            for (int y = 1; y <= 5; y++) b.set(X0 + 2, G + y, z, y == 3 ? "stripped_dark_oak_log[axis=z]" : "dark_oak_planks");
            b.set(X0 + 1, G + 4, z, "iron_bars");
            if (z > MID - 2 && z < MID + 1) b.set(X0 + 1, G + 5, z, "iron_bars");
        }
        // герб над воротами
        String[] shield = {"dggd", "gccg", "gwwg", "gccg", "dggd"};
        for (int i = 0; i < 5; i++) for (int j = 0; j < 4; j++) {
            char k = shield[i].charAt(j);
            b.set(X0, G + 11 - i, MID - 2 + j, k == 'c' ? color + "_concrete" : k == 'w' ? "white_concrete" : k == 'g' ? "gold_block" : "polished_deepslate");
        }
        // площадка стражей с зубцами
        for (int x = X0; x <= X0 + 3; x++) for (int z = MID - 2; z <= MID + 1; z++) b.set(x, G + 12, z, "polished_andesite");
        for (int z = MID - 2; z <= MID + 1; z++) {
            b.set(X0, G + 13, z, (z & 1) == 0 ? "stone_brick_wall" : "stone_brick_slab");
            b.set(X0 - 1, G + 12, z, "stone_brick_slab[type=top]");
        }
        // знамёна и фонари на башнях у входа
        for (int z : new int[] {MID - 5, MID + 4}) {
            b.set(X0 - 1, G + 9, z, color + "_wall_banner[facing=west]");
            b.set(X0 - 1, G + 3, z, "polished_andesite_slab[type=top]");
            b.set(X0 - 1, G + 4, z, "lantern");
        }
    }

    /** Главная башня: с неё удобно смотреть на дорогу. */
    private void keep() {
        int x0 = 45, x1 = 51, z0 = 26, z1 = 31, top = 19;
        b.box(x0, G, z0, x1, G + 1, z1, BASE);
        b.box(x0, G + 2, z0, x1, G + top, z1, WALL);
        for (int y = 2; y <= top; y++) for (int[] c : new int[][] {{x0, z0}, {x0, z1}, {x1, z0}, {x1, z1}}) b.set(c[0], G + y, c[1], "polished_deepslate");
        for (int y : new int[] {8, 14}) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) if (x == x0 || x == x1 || z == z0 || z == z1) b.set(x, G + y, z, "polished_andesite");
        for (int y : new int[] {5, 11, 16}) for (int i = 0; i < 2; i++) {
            b.set(x0, G + y + i, MID - 1, color + "_stained_glass");
            b.set(x0, G + y + i, MID, color + "_stained_glass");
            b.set(48, G + y + i, z0, color + "_stained_glass");
            b.set(48, G + y + i, z1, color + "_stained_glass");
        }
        // длинные знамёна на стене
        for (int z : new int[] {z0 + 1, z1 - 1}) for (int y = 9; y <= 13; y++) b.set(x0 - 1, G + y, z, y == 9 ? color + "_carpet" : color + "_wool");
        for (int z : new int[] {z0 + 1, z1 - 1}) b.set(x0 - 1, G + 9, z, color + "_wool");
        // смотровая площадка
        for (int x = x0 - 2; x <= x1 + 2; x++) for (int z = z0 - 2; z <= z1 + 2; z++) {
            boolean edge = x == x0 - 2 || x == x1 + 2 || z == z0 - 2 || z == z1 + 2, corner = (x == x0 - 2 || x == x1 + 2) && (z == z0 - 2 || z == z1 + 2);
            if (corner) continue;
            b.set(x, G + top + 1, z, edge ? "polished_andesite" : ((x + z) & 1) == 0 ? "polished_andesite" : "stone_bricks");
            if (edge) b.set(x, G + top, z, "stone_brick_slab[type=top]");
            if (edge) b.set(x, G + top + 2, z, ((x + z) & 1) == 0 ? "stone_bricks" : "stone_brick_slab");
        }
        for (int[] c : new int[][] {{x0 - 1, z0 - 1}, {x0 - 1, z1 + 1}, {x1 + 1, z0 - 1}, {x1 + 1, z1 + 1}}) {
            b.set(c[0], G + top + 2, c[1], "polished_deepslate");
            b.set(c[0], G + top + 3, c[1], "polished_deepslate");
            b.set(c[0], G + top + 4, c[1], "lantern");
        }
        // флаг
        for (int y = top + 2; y <= top + 13; y++) b.set(x1 - 1, G + y, MID, y == top + 2 ? "polished_deepslate" : "dark_oak_fence");
        b.set(x1 - 1, G + top + 14, MID, "gold_block");
        for (int i = 1; i <= 6; i++) for (int j = 0; j < 4; j++) {
            int wave = i >= 5 ? 1 : i >= 3 ? 0 : 0;
            if (i == 6 && (j == 1 || j == 2)) continue;
            b.set(x1 - 1 - i, G + top + 9 + j, MID + wave, j == 1 || j == 2 ? i % 6 < 5 && i > 1 ? color + "_wool" : color + "_wool" : color + "_concrete");
        }
    }

    private void yard() {
        // лавка под навесом, бочки, сено
        for (int x = 47; x <= 50; x++) for (int z = 23; z <= 24; z++) b.set(x, G + 4, z, x % 2 == 0 ? "white_wool" : color + "_wool");
        for (int x : new int[] {47, 50}) for (int y = 1; y <= 3; y++) b.set(x, G + y, 24, "spruce_fence");
        b.set(48, G + 1, 24, "barrel[facing=up]");
        b.set(49, G + 1, 24, "smithing_table");
        b.set(44, G + 1, 33, "hay_block");
        b.set(45, G + 1, 33, "hay_block[axis=x]");
        b.set(44, G + 2, 33, "hay_block");
        b.set(47, G + 1, 33, "barrel[facing=up]");
        b.set(48, G + 1, 33, "barrel[facing=north]");
        b.set(43, G + 1, 25, "anvil[facing=north]");
        b.set(43, G + 1, 32, "lantern");
        b.set(43, G + 1, 26, "lantern");
    }
}
