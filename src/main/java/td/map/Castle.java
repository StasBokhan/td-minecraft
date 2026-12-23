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
        b.box(X0, G, Z0, X1, G, Z1, YARD);
        walls();
        for (int[] c : new int[][] {{X0 + 1, Z0 + 1}, {X0 + 1, Z1 - 1}, {X1 - 1, Z0 + 1}, {X1 - 1, Z1 - 1}}) turret(c[0], c[1]);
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
        for (int x = X0; x <= X1; x++) for (int z : new int[] {Z0, Z1}) column(x, z);
        for (int z = Z0; z <= Z1; z++) for (int x : new int[] {X0, X1}) column(x, z);
        // боевой ход изнутри
        for (int x = X0 + 1; x < X1; x++) for (int z : new int[] {Z0 + 1, Z1 - 1}) b.set(x, G + 6, z, "stone_brick_slab[type=top]");
        for (int z = Z0 + 1; z < Z1; z++) for (int x : new int[] {X0 + 1, X1 - 1}) b.set(x, G + 6, z, "stone_brick_slab[type=top]");
        // окна-бойницы
        for (int x = X0 + 4; x <= X1 - 4; x += 3) for (int z : new int[] {Z0, Z1}) b.set(x, G + 4, z, "iron_bars");
    }

    private void column(int x, int z) {
        for (int y = 0; y <= 7; y++) b.set(x, G + y, z, y <= 1 ? BASE.at(x, y, z) : WALL.at(x, y, z));
        if (((x + z) & 1) == 0) {
            b.set(x, G + 8, z, "stone_bricks");
            b.set(x, G + 9, z, "stone_brick_slab");
        } else b.set(x, G + 8, z, "stone_brick_slab");
    }

    /** Угловая круглая башня с цветной крышей. */
    private void turret(int cx, int cz) {
        for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) {
            double q = Math.hypot(dx, dz);
            if (q > 3.2) continue;
            boolean edge = q > 2.3;
            for (int y = 0; y <= 12; y++) {
                if (!edge && y != 0 && y != 7 && y != 12) {
                    b.set(cx + dx, G + y, cz + dz, "air");
                    continue;
                }
                b.set(cx + dx, G + y, cz + dz, y <= 1 ? BASE.at(cx + dx, y, cz + dz) : WALL.at(cx + dx, y, cz + dz));
            }
        }
        // пояс и окна
        for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx <= 4; dx++) {
            double q = Math.hypot(dx, dz);
            if (q <= 4.2 && q > 3.2) b.set(cx + dx, G + 12, cz + dz, "polished_andesite_slab[type=top]");
            if (q <= 4.2) b.set(cx + dx, G + 13, cz + dz, "deepslate_tiles");
        }
        for (int[] s : new int[][] {{3, 0}, {-3, 0}, {0, 3}, {0, -3}}) {
            b.set(cx + s[0], G + 9, cz + s[1], color + "_stained_glass");
            b.set(cx + s[0], G + 10, cz + s[1], color + "_stained_glass");
            b.set(cx + s[0], G + 5, cz + s[1], "iron_bars");
        }
        // крыша-конус
        double[] rad = {4.3, 3.6, 3.1, 2.5, 2.1, 1.5, 1.1, 0.6};
        for (int i = 0; i < rad.length; i++) for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx <= 4; dx++) {
            double q = Math.hypot(dx, dz);
            if (q > rad[i]) continue;
            boolean stripe = Noise.hash(cx + dx, i, cz + dz, 3) < 0.28;
            b.set(cx + dx, G + 14 + i, cz + dz, stripe ? color + "_terracotta" : color + "_concrete");
        }
        b.set(cx, G + 22, cz, "gold_block");
        b.set(cx, G + 23, cz, "lightning_rod");
        b.set(cx, G + 11, cz, "lantern[hanging=true]");
    }

    private void gate() {
        // надвратная башня выступает вперёд
        b.box(X0 - 1, G, MID - 5, X0 + 2, G + 1, MID + 4, BASE);
        b.box(X0 - 1, G + 2, MID - 5, X0 + 2, G + 10, MID + 4, WALL);
        // проход 4 блока в ширину с аркой
        b.box(X0 - 1, G + 1, MID - 2, X0 + 2, G + 5, MID + 1, "air");
        b.box(X0 - 1, G, MID - 2, X0 + 2, G, MID + 1, YARD);
        for (int x = X0 - 1; x <= X0 + 2; x++) {
            b.set(x, G + 5, MID - 2, "stone_brick_stairs[facing=north,half=top]");
            b.set(x, G + 5, MID + 1, "stone_brick_stairs[facing=south,half=top]");
        }
        // створки ворот и решётка
        for (int z = MID - 2; z <= MID + 1; z++) {
            for (int y = 1; y <= 4; y++) b.set(X0 + 1, G + y, z, (z + y) % 2 == 0 ? "dark_oak_planks" : "stripped_dark_oak_log[axis=y]");
            b.set(X0 + 1, G + 5, z, "dark_oak_planks");
            b.set(X0, G + 5, z, z == MID - 2 || z == MID + 1 ? "stone_brick_stairs[facing=" + (z < MID ? "north" : "south") + ",half=top]" : "iron_bars");
            b.set(X0, G + 4, z, "iron_bars");
        }
        // щит и знамёна над воротами
        String[] shield = {"dggd", "gccg", "gwwg", "gccg", "dggd"};
        for (int i = 0; i < 5; i++) for (int j = 0; j < 4; j++) {
            char k = shield[i].charAt(j);
            if (i == 4 && (j == 0 || j == 3)) continue;
            b.set(X0 - 1, G + 10 - i, MID - 2 + j, k == 'c' ? color + "_concrete" : k == 'w' ? "white_concrete" : k == 'g' ? "gold_block" : "polished_deepslate");
        }
        for (int z : new int[] {MID - 4, MID + 3}) {
            b.set(X0 - 2, G + 8, z, color + "_wall_banner[facing=west]");
            b.set(X0 - 2, G + 5, z, "lantern");
            b.set(X0 - 2, G + 4, z, "polished_andesite_slab[type=top]");
        }
        // площадка стражей с зубцами
        for (int x = X0 - 2; x <= X0 + 3; x++) for (int z = MID - 6; z <= MID + 5; z++) {
            boolean edge = x == X0 - 2 || x == X0 + 3 || z == MID - 6 || z == MID + 5;
            b.set(x, G + 11, z, edge ? "polished_andesite" : "stone_bricks");
            if (edge) b.set(x, G + 12, z, ((x + z) & 1) == 0 ? "stone_brick_wall" : "stone_brick_slab");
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
