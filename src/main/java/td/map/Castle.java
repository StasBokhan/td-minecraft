package td.map;

/**
 * Замок. Рисуется в своих координатах: ворота в точке 0 смотрят на запад, замок уходит на восток, ось ворот z = 0.
 * Второй замок получается зеркалом той же кистью.
 */
final class Castle {
    private static final Mix WALL = new Mix(7, "stone_bricks", 11, "cracked_stone_bricks", 1.1, "mossy_stone_bricks", 1.1, "andesite", 1.4, "polished_andesite", 0.7, "tuff_bricks", 1.4);
    private static final Mix BASE = new Mix(8, "deepslate_bricks", 5, "polished_deepslate", 2, "cobbled_deepslate", 2, "tuff_bricks", 2, "mossy_stone_bricks", 1);
    private static final Mix YARD = new Mix(9, "gravel", 3, "andesite", 2, "cobblestone", 2, "dirt_path", 2, "coarse_dirt", 1);
    /** Глубина двора и половина его ширины. */
    static final int DEEP = 27, HALF = 14;

    private final Brush b;
    private final String color;
    private final Mix roof;

    Castle(Brush b, String color) {
        this.b = b;
        this.color = color;
        roof = new Mix(3, color + "_concrete", 7, color + "_terracotta", 3);
    }

    void build() {
        b.box(1, -5, -HALF - 1, DEEP + 1, -1, HALF + 1, BASE);
        b.box(2, 0, -HALF, DEEP, 0, HALF, YARD);
        walls();
        turret(3, -8, 4.3, 21, 11);
        turret(3, 8, 4.3, 21, 11);
        turret(DEEP - 1, -HALF + 1, 4.3, 17, 10);
        turret(DEEP - 1, HALF - 1, 4.3, 17, 10);
        turret(10, -HALF, 2.6, 13, 7);
        turret(10, HALF, 2.6, 13, 7);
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
    private void wall(int x, int z, int ix, int iz) {
        for (int y = 0; y <= 9; y++) b.set(x, y, z, y <= 1 ? BASE.at(x, y, z) : y == 9 ? "polished_andesite" : WALL.at(x, y, z));
        if (((x + z) & 1) == 0) {
            b.set(x, 10, z, "stone_bricks");
            b.set(x, 11, z, "stone_brick_slab");
        } else b.set(x, 10, z, "stone_brick_slab");
        for (int i = 1; i <= 2; i++) b.fill(x + ix * i, 8, z + iz * i, "stone_brick_slab[type=top]");
        if ((x + z) % 4 == 0) b.set(x, 5, z, "iron_bars");
    }

    /** Круглая башня с цветной крышей-конусом. */
    private void turret(int cx, int cz, double r, int h, int tall) {
        int n = (int) Math.ceil(r) + 1;
        for (int dz = -n; dz <= n; dz++) for (int dx = -n; dx <= n; dx++) {
            double q = Math.hypot(dx, dz);
            if (q > r + 1) continue;
            if (q <= r) for (int y = -3; y <= h; y++) {
                boolean edge = q > r - 1, floor = y <= 0 || y == h || y == 8 || y == 15;
                b.set(cx + dx, y, cz + dz, !edge && !floor ? "air" : y <= 1 ? BASE.at(cx + dx, y, cz + dz) : !edge ? "spruce_planks" : y == 8 || y == 15 ? "polished_andesite" : WALL.at(cx + dx, y, cz + dz));
            }
            if (q > r - 0.6) { // выступающий пояс под крышей
                b.set(cx + dx, h, cz + dz, "polished_deepslate");
                b.set(cx + dx, h - 1, cz + dz, q > r ? "stone_brick_slab[type=top]" : "chiseled_stone_bricks");
                b.set(cx + dx, h + 1, cz + dz, "deepslate_tiles");
            }
        }
        for (int i = 0; i < tall; i++) for (int dz = -n; dz <= n; dz++) for (int dx = -n; dx <= n; dx++)
            if (Math.hypot(dx, dz) <= Math.max(0.5, (r + 0.9) * Math.pow(1 - i / (double) tall, 0.85))) b.set(cx + dx, h + 1 + i, cz + dz, roof.at(cx + dx, i, cz + dz));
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

    /** Ворота шириной с дорогу между двумя башнями, над ними герб и площадка стражей. */
    private void gate() {
        b.box(0, 8, -4, 5, 14, 4, WALL);
        b.box(0, 0, -4, 5, 7, 4, WALL);
        b.box(-1, 0, -2, 5, 0, 2, YARD);
        for (int x = 0; x <= 5; x++) for (int z = -2; z <= 2; z++) for (int y = 1; y <= (Math.abs(z) == 2 ? 5 : Math.abs(z) == 1 ? 6 : 7); y++) b.set(x, y, z, "air");
        for (int s = -1; s <= 1; s += 2) for (int y = 0; y <= 6; y++) b.set(-1, y, s * 3, y == 6 ? "polished_deepslate_slab" : "polished_deepslate");
        for (int z = -2; z <= 2; z++) for (int y = 1; y <= (Math.abs(z) == 2 ? 5 : Math.abs(z) == 1 ? 6 : 7); y++) {
            b.set(2, y, z, y == 3 ? "stripped_dark_oak_log[axis=z]" : z == 0 ? "dark_oak_log" : "dark_oak_planks");
            if (y >= 5) b.set(0, y, z, "iron_bars");
        }
        String[] shield = {" ggggg ", "gcccccg", "gcwwwcg", "gcwgwcg", "gccwccg", " gcccg ", "  ggg  "};
        for (int i = 0; i < shield.length; i++) for (int j = 0; j < 7; j++) {
            char k = shield[i].charAt(j);
            if (k != ' ') b.set(-1, 15 - i, j - 3, k == 'c' ? color + "_concrete" : k == 'w' ? "white_concrete" : "gold_block");
        }
        b.box(0, 15, -4, 5, 15, 4, "polished_andesite");
        for (int z = -4; z <= 4; z++) for (int x : new int[] {0, 5}) {
            b.set(x, 16, z, (z & 1) == 0 ? "stone_bricks" : "stone_brick_slab");
            if ((z & 1) == 0) b.set(x, 17, z, "stone_brick_slab");
        }
        // длинные знамёна на башнях у входа
        for (int s = -1; s <= 1; s += 2) {
            for (int y = 9; y <= 17; y++) for (int i = 0; i < 2; i++) b.set(-2, y, s * 8 + i - (s > 0 ? 1 : 0), y == 9 ? "gold_block" : y == 17 ? "dark_oak_planks" : (y + i) % 5 == 0 ? "white_wool" : color + "_wool");
            b.set(-2, 3, s * 5, "polished_andesite_slab[type=top]");
            b.set(-2, 4, s * 5, "lantern");
        }
    }

    /** Главная башня: четыре яруса, угловые башенки, высокая крыша и флаг. */
    private void keep() {
        int x0 = 12, x1 = 22, z0 = -5, z1 = 5, top = 27;
        b.box(x0 - 1, 0, z0 - 1, x1 + 1, 2, z1 + 1, BASE);
        b.box(x0, 3, z0, x1, top, z1, WALL);
        for (int y = 3; y <= top; y++) for (int x : new int[] {x0, x1}) for (int z : new int[] {z0, z1}) b.set(x, y, z, "polished_deepslate");
        for (int y : new int[] {9, 16, 23}) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) if (x == x0 || x == x1 || z == z0 || z == z1) b.set(x, y, z, "polished_andesite");
        for (int y : new int[] {5, 12, 19}) for (int i = -3; i <= 3; i += 3) for (int k = 0; k < 3; k++) {
            String glass = i == 0 ? color + "_stained_glass" : "yellow_stained_glass";
            window(x0, y + k, i, 1, 0, glass, k);
            window(x1, y + k, i, -1, 0, glass, k);
            window(17 + i, y + k, z0, 0, 1, glass, k);
            window(17 + i, y + k, z1, 0, -1, glass, k);
        }
        // смотровая площадка с зубцами
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
            boolean edge = x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1;
            b.set(x, top + 1, z, edge ? "polished_andesite" : "stone_bricks");
            if (edge) {
                b.set(x, top, z, "stone_brick_slab[type=top]");
                b.set(x, top + 2, z, ((x + z) & 1) == 0 ? "stone_bricks" : "stone_brick_slab");
            }
        }
        for (int x : new int[] {x0, x1}) for (int z : new int[] {z0, z1}) {
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) for (int y = top - 5; y <= top + 5; y++) b.set(x + dx, y, z + dz, y == top - 5 ? "polished_deepslate_slab[type=top]" : y == top + 5 ? "deepslate_tiles" : WALL.at(x + dx, y, z + dz));
            for (int i = 0; i < 6; i++) for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) if (Math.hypot(dx, dz) <= Math.max(0.5, 2.3 * (1 - i / 6.0))) b.set(x + dx, top + 6 + i, z + dz, roof.at(x + dx, i, z + dz));
            b.set(x, top + 12, z, "gold_block");
        }
        // шатёр в середине
        for (int i = 0; i < 12; i++) {
            double h = 4.2 * (1 - i / 12.0);
            for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx <= 4; dx++) if (Math.max(Math.abs(dx), Math.abs(dz)) <= h && Math.abs(dx) + Math.abs(dz) <= h * 1.6) b.set(17 + dx, top + 5 + i, dz, roof.at(17 + dx, i, dz));
        }
        for (int y = top + 2; y <= top + 4; y++) for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) if (Math.max(Math.abs(dx), Math.abs(dz)) == 3 && (Math.abs(dx) == 3 && Math.abs(dz) == 3 || y == top + 4)) b.set(17 + dx, y, dz, "dark_oak_log");
        for (int y = top + 17; y <= top + 27; y++) b.set(17, y, 0, "dark_oak_fence");
        b.set(17, top + 28, 0, "gold_block");
        for (int i = 1; i <= 8; i++) for (int j = 0; j < 5; j++) {
            if (i == 8 && j > 0 && j < 4 || i == 7 && j == 2) continue;
            b.set(17 - i, top + 22 + j, i / 3 % 2, j == 2 ? "white_wool" : color + "_wool");
        }
        // знамёна на фасаде
        for (int s = -1; s <= 1; s += 2) for (int y = 11; y <= 21; y++) b.set(x0 - 1, y, s * 2 - (s > 0 ? 0 : 0), y == 11 ? "gold_block" : y == 21 ? "dark_oak_planks" : color + "_wool");
    }

    private void window(int x, int y, int z, int ix, int iz, String glass, int k) {
        b.set(x, y, z, k == 2 ? "chiseled_stone_bricks" : glass);
        if (k == 0) b.set(x + ix, y, z + iz, "shroomlight");
    }

    /** Большой зал с двускатной крышей вдоль северной стены. */
    private void hall() {
        int x0 = 11, x1 = 23, z0 = -12, z1 = -8;
        b.box(x0, 1, z0, x1, 6, z1, WALL);
        for (int x = x0; x <= x1; x += 4) for (int y = 1; y <= 6; y++) b.set(x, y, z1, "dark_oak_log");
        for (int x = x0 + 2; x < x1; x += 4) {
            b.set(x, 3, z1, "yellow_stained_glass");
            b.set(x, 4, z1, "yellow_stained_glass");
            b.set(x, 3, z1 - 1, "shroomlight");
        }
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
        b.box(7, 1, 7, 9, 1, 9, "stone_bricks");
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
            b.set(x, 0, z, "stone_bricks");
            for (int y = 1; y <= (Math.abs(z) == 2 ? 4 : 5); y++) b.set(x, y, z, "air");
        }
        for (int s = -1; s <= 1; s += 2) for (int y = 1; y <= 5; y++) b.set(DEEP + 1, y, s * 3, "polished_deepslate");
        for (int z = -3; z <= 3; z++) b.set(DEEP + 1, 6, z, "polished_deepslate");
        b.set(DEEP + 1, 7, 0, "gold_block");
        for (int s = -1; s <= 1; s += 2) b.set(DEEP + 2, 5, s * 3, "lantern[hanging=true]");
        for (int s = -1; s <= 1; s += 2) b.set(DEEP + 2, 6, s * 3, "polished_deepslate_slab[type=top]");
    }
}
