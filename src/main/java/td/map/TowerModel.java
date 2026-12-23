package td.map;

import java.util.ArrayList;
import java.util.List;
import td.core.Tower;

/** Как выглядит башня на каждом уровне: блоки, подвижные части и те, кто на ней стоит. */
public final class TowerModel {
    /** Как двигается часть: стоит, кружится, поворачивается за целью, бьёт молотом. */
    public enum Motion { STILL, SPIN, AIM, HAMMER }

    /** Часть из уменьшенного блока. Координаты её середины от середины клетки, размеры в блоках, наклон в градусах. */
    public record Part(String block, double x, double y, double z, double sx, double sy, double sz, double tilt, Motion motion) {}

    /** Кто стоит на башне и где. */
    public record Guard(String who, double x, double y, double z) {}

    public final Stamp stamp;
    public final List<Part> parts = new ArrayList<>();
    public final List<Guard> guards = new ArrayList<>();
    /** Высота, с которой вылетает снаряд. */
    public double muzzle = 5;

    private TowerModel(int size, String color) {
        stamp = new Stamp(size, color);
    }

    /** Есть ли в слое хоть один блок. */
    public boolean solid(int y) {
        for (int z = 0; z < 5; z++) for (int x = 0; x < 5; x++) if (!stamp.v.get(x, y, z).equals("air")) return true;
        return false;
    }

    public static TowerModel of(Tower k, int lv, int path, String color) {
        TowerModel m = new TowerModel(k.size, color);
        switch (k) {
            case ARCHER -> m.archer(lv, path);
            case ARTILLERY -> m.artillery(lv, path);
            case MAGE -> m.mage(lv);
            case ICE -> m.ice(lv);
            case POISON -> m.poison(lv, path);
            case QUAKE -> m.quake(lv);
            case SORCERER -> m.sorcerer(lv, path);
            case ZEUS -> m.zeus(lv, path);
            case NECRO -> m.necro(lv, path);
            case TURRET -> m.turret(lv, path);
            case LEECH -> m.leech(lv);
        }
        m.stamp.v.connect();
        return m;
    }

    private TowerModel part(String block, double x, double y, double z, double sx, double sy, double sz, double tilt, Motion motion) {
        parts.add(new Part(block, x, y, z, sx, sy, sz, tilt, motion));
        return this;
    }

    private void guard(String who, double x, double y, double z) {
        guards.add(new Guard(who, x, y, z));
    }

    /** Стрелки по сторонам площадки: один стоит в середине, больше одного расходятся к краям. */
    private void archers(int n, double y) {
        double[][] at = n == 1 ? new double[][] {{0, 0}} : new double[][] {{0, -0.75}, {0, 0.75}, {-0.75, 0}, {0.75, 0}};
        for (int i = 0; i < n; i++) guard("archer", at[i][0], y, at[i][1]);
        muzzle = y + 1.4;
    }

    private void archer(int lv, int path) {
        Stamp s = stamp;
        if (lv == 1) {
            s.at(0, "oak_log", "oak_planks", "oak_planks").at(1, "oak_log", "-", "-").at(2, "oak_log", "oak_fence", "-");
            s.at(3, "stripped_oak_log", "oak_planks", "oak_planks").at(4, "oak_fence", "oak_fence", "-").at(5, "{c}_carpet", "-", "-");
            archers(1, 4);
        } else if (path == 1) {
            int h = lv + 3;
            String post = lv == 2 ? "spruce_log" : lv == 3 ? "stripped_spruce_log" : "polished_deepslate", wall = lv == 2 ? "spruce_planks" : "stone_bricks";
            s.at(0, "stone_bricks", "stone_bricks", "stone_bricks").up(1, h - 2, post, wall, "stone_bricks");
            s.at(h - 2, post, lv == 4 ? "iron_bars" : "spruce_fence", "stone_bricks");
            s.at(h - 1, lv == 2 ? "stripped_spruce_log" : "chiseled_stone_bricks", lv == 2 ? "spruce_planks" : "polished_andesite", "spruce_planks");
            s.at(h, "spruce_fence", "spruce_trapdoor[half=bottom,open=true]<", "-").at(h + 1, "spruce_fence", "-", "-").at(h + 2, "spruce_fence", "-", "-");
            String roof = lv == 4 ? "deepslate_tile" : "dark_oak";
            s.at(h + 3, roof + "_stairs<", roof + "_stairs<", "{c}_wool").at(h + 4, "-", "-", lv == 4 ? "gold_block" : "{c}_wool");
            s.at(h + 5, "-", "-", "{c}_banner[rotation=2]");
            archers(lv, h);
        } else {
            int h = lv + 3;
            String post = lv == 4 ? "polished_blackstone_bricks" : "nether_bricks", wall = lv == 2 ? "red_nether_bricks" : "nether_bricks";
            s.at(0, "polished_blackstone_bricks", "polished_blackstone_bricks", "polished_blackstone_bricks").up(1, h - 2, post, wall, "magma_block");
            s.at(2, post, "magma_block", "magma_block");
            if (lv > 2) s.at(h - 2, post, "nether_brick_fence", "magma_block");
            s.at(h - 1, "chiseled_nether_bricks", "red_nether_bricks", "nether_bricks");
            s.at(h, "netherrack", "crimson_trapdoor[half=bottom,open=true]<", "-").at(h + 1, "fire", "-", "-");
            archers(lv - 1, h);
        }
    }

    /** Пушка на лафете: смотрит на цель. k увеличивает ствол. */
    private void cannon(double y, double k, String barrel, String trim) {
        part(barrel, 0, y, 0.5 * k, 0.62 * k, 0.62 * k, 1.7 * k, 0, Motion.AIM);
        part(barrel, 0, y, -0.45 * k, 0.8 * k, 0.8 * k, 0.6 * k, 0, Motion.AIM);
        part(trim, 0, y, 1.25 * k, 0.76 * k, 0.76 * k, 0.2 * k, 0, Motion.AIM);
        part(trim, 0, y, 0.1 * k, 0.7 * k, 0.7 * k, 0.16 * k, 0, Motion.AIM);
        part("black_concrete", 0, y, 1.33 * k, 0.4 * k, 0.4 * k, 0.1 * k, 0, Motion.AIM);
        for (int s = -1; s <= 1; s += 2) part("spruce_planks", s * 0.5 * k, y - 0.14, -0.05, 0.18, 0.95 * k, 0.95 * k, 0, Motion.AIM);
        muzzle = y + 0.2;
    }

    private void artillery(int lv, int path) {
        Stamp s = stamp;
        if (lv <= 2) {
            String b = lv == 1 ? "cobblestone" : "stone_bricks";
            s.at(0, b, b, b).at(1, lv == 1 ? "cobblestone" : "chiseled_stone_bricks", b, b);
            if (lv == 2) s.at(2, "stone_brick_wall", "stone_brick_slab", "polished_andesite");
            else s.at(2, "cobblestone_wall", "-", "cobblestone_slab");
            cannon(lv == 1 ? 3.0 : 3.45, lv == 1 ? 0.95 : 1.1, "polished_blackstone", "iron_block");
        } else if (path == 1) {
            s.at(0, "polished_deepslate", "deepslate_bricks", "deepslate_bricks").at(1, "polished_deepslate", "deepslate_tiles", "deepslate_bricks").at(2, "polished_deepslate", lv == 4 ? "iron_block" : "deepslate_bricks", "deepslate_bricks");
            if (lv == 4) s.at(3, "polished_deepslate", "deepslate_tiles", "deepslate_bricks");
            int h = lv;
            s.at(h, "deepslate_brick_wall", "deepslate_brick_slab", "polished_deepslate").at(h + 1, "lantern", "-", "-");
            cannon(h + 1.5, lv == 3 ? 1.3 : 1.5, "netherite_block", lv == 4 ? "gold_block" : "waxed_copper_block");
        } else {
            s.at(0, "stone_bricks", "stone_bricks", "stone_bricks").at(1, "stone_bricks", "tnt", "tnt").at(2, "chiseled_stone_bricks", "stone_bricks", "stone_bricks");
            if (lv == 4) s.at(3, "stone_brick_wall", "tnt", "tnt").at(4, "chiseled_stone_bricks", "stone_bricks", "stone_bricks");
            int h = lv == 3 ? 3 : 5;
            s.at(h, "red_concrete", "smooth_stone_slab", "dispenser[facing=up]").at(h + 1, "redstone_torch", "-", "-");
            part("tnt", 0, h + 1.8, 0, 0.75, 0.75, 0.75, 0, Motion.SPIN);
            muzzle = h + 1.5;
        }
    }

    private void mage(int lv) {
        Stamp s = stamp;
        int h = lv + 3;
        s.at(0, "polished_blackstone_brick_stairs<", "polished_blackstone_bricks", "polished_blackstone_bricks");
        s.at(1, lv > 2 ? "polished_blackstone_brick_wall" : "-", "purpur_stairs<", "purpur_pillar");
        s.up(2, h - 1, "-", "-", "purpur_pillar");
        if (lv > 1) s.at(2, lv > 2 ? "candle[candles=3,lit=true]" : "-", lv > 2 ? "purpur_block" : "purpur_slab", "purpur_pillar");
        if (lv > 2) s.at(3, "-", "purpur_stairs<", "purpur_pillar");
        s.at(h - 1, "-", "purpur_stairs[half=top]<", "purpur_block");
        s.at(h, lv > 1 ? "purpur_slab" : "-", "purpur_slab", "crying_obsidian");
        if (lv == 4) s.at(h, "purpur_block", "purpur_block", "crying_obsidian").at(h + 1, "end_rod[facing=up]", "-", "-");
        double k = 0.62 + lv * 0.14;
        part("shroomlight", 0, h + 1.7, 0, k * 0.62, k * 0.62, k * 0.62, 45, Motion.SPIN);
        part("orange_stained_glass", 0, h + 1.7, 0, k, k, k, 45, Motion.SPIN);
        if (lv > 2) for (int i = 0; i < lv; i++) {
            double a = Math.PI * 2 * i / lv;
            part("magma_block", Math.cos(a) * 1.15, h + 1.6, Math.sin(a) * 1.15, 0.26, 0.26, 0.26, 45, Motion.SPIN);
        }
        muzzle = h + 1.7;
    }

    private void ice(int lv) {
        Stamp s = stamp;
        int h = lv + 3;
        s.at(0, "snow_block", "packed_ice", "packed_ice");
        for (int y = 1; y <= h; y++) s.put(1, y, 1, y > h - 2 ? "blue_ice" : "packed_ice");
        int[][] spire = {{1, 0, h - 2}, {0, 1, h - 3}, {2, 1, h - 1}, {1, 2, h - 3}, {0, 0, 1}, {2, 0, lv > 2 ? 3 : 1}, {0, 2, lv > 1 ? 2 : 1}, {2, 2, 1}};
        for (int[] p : spire) for (int y = 1; y <= Math.max(1, p[2]); y++) s.put(p[0], y, p[1], y == p[2] ? "ice" : (p[0] + p[1] + y) % 3 == 0 ? "blue_ice" : "packed_ice");
        s.put(0, 1, 0, "snow[layers=4]").put(2, 1, 2, "snow[layers=5]");
        double k = 0.45 + lv * 0.1;
        part("blue_ice", 0, h + 1.9, 0, k, k, k, 45, Motion.SPIN);
        part("light_blue_stained_glass", 0, h + 1.9, 0, k * 1.35, k * 1.35, k * 1.35, 45, Motion.SPIN);
        muzzle = h + 1.8;
    }

    private void poison(int lv, int path) {
        Stamp s = stamp;
        int h = lv < 3 ? lv + 1 : lv;
        String post = lv < 3 ? "mossy_cobblestone" : path == 1 ? "mossy_stone_bricks" : "green_terracotta";
        String glass = path == 2 ? "green_stained_glass" : "lime_stained_glass";
        s.at(0, post, "mossy_cobblestone", "mossy_cobblestone").up(1, h, post, glass, "slime_block");
        s.at(h + 1, "mossy_cobblestone_wall", "mossy_cobblestone_slab", path == 1 ? "verdant_froglight" : "slime_block");
        if (path == 2) s.at(h + 1, "green_concrete", "cobblestone_slab", "slime_block").at(h + 2, "green_stained_glass", "-", "-");
        if (path == 1) s.at(h + 2, lv == 4 ? "verdant_froglight" : "vine[north=true]", "-", "-");
        double y = h + 2.6;
        part("slime_block", 0, y, 0, 0.7, 0.7, 0.7, 30, Motion.SPIN);
        part("lime_concrete", 0, y, 0, 0.34, 0.34, 0.34, 30, Motion.SPIN);
        muzzle = y;
    }

    private void quake(int lv) {
        Stamp s = stamp;
        int h = lv + 3;
        String b = lv < 3 ? "tuff_bricks" : "deepslate_bricks", w = lv < 3 ? "tuff_brick_wall" : "deepslate_brick_wall", t = lv < 3 ? "polished_tuff" : "polished_deepslate";
        s.at(0, t, b, "chiseled_tuff").up(1, h - 1, w, "-", "-");
        if (lv > 1) s.at(1, t, "-", "-");
        s.at(h, t, b, b).at(h + 1, lv == 4 ? "gold_block" : t + "_slab", "-", lv > 2 ? t : t + "_slab");
        s.at(h - 1, w, "-", "iron_chain[axis=y]");
        double k = 0.95 + lv * 0.14;
        part("iron_block", 0, h - 1.4, 0, k, 0.55, k, 0, Motion.HAMMER);
        part(lv > 2 ? "netherite_block" : "chiseled_tuff_bricks", 0, h - 1.95, 0, k * 1.25, 0.55, k * 1.25, 0, Motion.HAMMER);
        muzzle = 1;
    }

    private void sorcerer(int lv, int path) {
        Stamp s = stamp;
        int h = lv + 2;
        String log = path == 1 ? "crimson_stem" : path == 2 ? "warped_stem" : "dark_oak_log", plank = path == 1 ? "crimson_planks" : path == 2 ? "warped_planks" : "dark_oak_planks";
        String roof = path == 1 ? "crimson_stairs" : path == 2 ? "warped_stairs" : "purple", cap = path == 1 ? "crimson_planks" : path == 2 ? "warped_planks" : "dark_oak_planks";
        if (roof.equals("purple")) roof = "dark_oak_stairs";
        s.at(0, "cobbled_deepslate", "cobbled_deepslate", "cobbled_deepslate").up(1, h - 1, log, plank, "shroomlight");
        s.at(Math.max(1, h - 2), log, lv > 2 ? "shroomlight" : "purple_stained_glass", "shroomlight");
        s.at(h, plank, plank, plank).at(h + 1, "dark_oak_fence", "dark_oak_trapdoor[half=bottom,open=true]<", "-").at(h + 2, "dark_oak_fence", "-", "-").at(h + 3, "dark_oak_fence", "-", "-");
        s.at(h + 4, roof + "<", roof + "<", cap).at(h + 5, "-", roof + "<", cap).at(h + 6, "-", "-", cap).at(h + 7, "-", "-", lv > 2 ? "soul_lantern" : "dark_oak_fence");
        guard("evoker", 0, h + 1, 0);
        if (path == 1) part("tnt", 0.95, h + 1.35, 0.95, 0.45, 0.45, 0.45, 0, Motion.STILL);
        muzzle = h + 2.4;
    }

    private void zeus(int lv, int path) {
        Stamp s = stamp;
        int h = lv + 3;
        s.at(0, "smooth_quartz", "smooth_quartz_stairs<", "smooth_quartz").at(1, "quartz_pillar", "-", "gold_block");
        s.up(1, h - 1, "quartz_pillar", "-", "-").at(1, "quartz_pillar", "-", lv > 1 ? "gold_block" : "chiseled_quartz_block");
        s.at(h, "chiseled_quartz_block", "smooth_quartz", "smooth_quartz").at(h + 1, path == 2 ? "gold_block" : "smooth_quartz_slab", "smooth_quartz_slab", lv > 2 ? "gold_block" : "smooth_quartz");
        if (path != 2) {
            s.at(h + 2, "-", "-", lv > 2 ? "waxed_copper_block" : "lightning_rod[facing=up]");
            if (lv > 2) s.at(h + 3, "-", "-", "waxed_copper_block").at(h + 4, "-", "-", "lightning_rod[facing=up]").at(h + 2, "lightning_rod[facing=up]", "-", "-");
        } else guard("zeus", 0, h + 2, 0);
        double k = 0.5 + lv * 0.08;
        part("sea_lantern", 0, 2.9 + (lv - 1) * 0.4, 0, k * 0.7, k * 0.7, k * 0.7, 45, Motion.SPIN);
        part("light_blue_stained_glass", 0, 2.9 + (lv - 1) * 0.4, 0, k * 1.15, k * 1.15, k * 1.15, 45, Motion.SPIN);
        muzzle = path == 2 ? h + 3.6 : h + (lv > 2 ? 5 : 3);
    }

    private void necro(int lv, int path) {
        Stamp s = stamp;
        s.at(0, "polished_deepslate", "deepslate_tiles", "deepslate_tiles", "soul_soil", "soul_soil", "soul_soil");
        s.up(1, 2 + lv / 2, "bone_block", "deepslate_tiles", "deepslate_tiles", "deepslate_tiles", "deepslate_tiles", "deepslate_tiles");
        int h = 3 + lv / 2;
        s.at(1, "bone_block", "deepslate_tiles", "soul_fire", "deepslate_tiles", "soul_soil", "soul_soil");
        s.at(h, "bone_block", "deepslate_tile_slab", "deepslate_tile_slab", "soul_sand", "soul_sand", "chiseled_deepslate");
        s.at(h + 1, "bone_block", "-", "-", "-", "-", "-").at(h + 2, lv > 1 ? "bone_block" : "soul_lantern", "-", "-", "-", "-", "-");
        if (lv > 1) s.at(h + 3, "soul_lantern", "-", "-", "-", "-", "-");
        guard(path == 1 ? "shulker" : path == 2 ? "snowman" : "golem", 0, h + 1, 0);
        muzzle = h + 2.5;
    }

    private void turret(int lv, int path) {
        Stamp s = stamp;
        int h = 2 + lv;
        String wall = path == 2 ? "tuff_bricks" : "stone_bricks", post = path == 1 ? "polished_deepslate" : path == 2 ? "waxed_cut_copper" : "polished_andesite", w = path == 2 ? "tuff_brick" : "stone_brick";
        s.at(0, post, wall, wall, wall, wall, wall).up(1, h - 1, post, wall, wall, wall, wall, wall);
        s.at(2, post, "iron_bars", wall, wall, wall, wall);
        s.at(h, post, post, post, wall, wall, wall);
        s.at(h + 1, wall, w + "_slab", w + "_wall", "-", "-", post).at(h + 2, "lantern", "-", "-", "-", "-", "-");
        double y = h + 2.55, k = 1 + lv * 0.12;
        String gun = path == 2 ? "waxed_copper_block" : "netherite_block";
        int n = path == 1 ? lv + 2 : 2;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, r = 0.24 * k;
            part(gun, Math.cos(a) * r, y + Math.sin(a) * r, 0.9 * k, 0.22 * k, 0.22 * k, 2 * k, 0, Motion.AIM);
        }
        part("iron_block", 0, y, 0.05, 0.85 * k, 0.85 * k, 0.9 * k, 0, Motion.AIM);
        part("gold_block", 0, y, 1.55 * k, 0.72 * k, 0.72 * k, 0.14 * k, 0, Motion.AIM);
        for (int i = -1; i <= 1; i += 2) part("polished_andesite", i * 0.62 * k, y - 0.15, 0, 0.2, 1.1 * k, 0.6 * k, 0, Motion.AIM);
        muzzle = y + 0.2;
    }

    private void leech(int lv) {
        Stamp s = stamp;
        s.at(0, "red_nether_bricks", "nether_wart_block", "red_nether_bricks", "nether_wart_block", "crimson_nylium", "crimson_nylium");
        int h = 3 + lv;
        for (int y = 1; y <= h; y++) {
            int in = y < h - 2 ? 0 : y - (h - 2);
            for (int[] c : new int[][] {{0, 0}, {4, 0}, {0, 4}, {4, 4}}) {
                int x = c[0] == 0 ? Math.min(1, in) : 4 - Math.min(1, in), z = c[1] == 0 ? Math.min(1, in) : 4 - Math.min(1, in);
                s.put(x, y, z, y > h - 2 ? "crying_obsidian" : (y & 1) == 0 ? "nether_wart_block" : "red_nether_bricks");
            }
        }
        s.at(1, "red_nether_bricks", "red_nether_brick_slab", "red_nether_brick_stairs<", "nether_wart_block", "nether_wart_block", "shroomlight");
        s.at(2, "-", "-", "-", "-", "red_nether_brick_stairs<", "redstone_block");
        if (lv > 1) s.at(3, "-", "-", "-", "-", "-", "redstone_block");
        guard("crystal", 0, lv > 1 ? 4 : 3, 0);
        muzzle = (lv > 1 ? 4 : 3) + 1;
    }
}
