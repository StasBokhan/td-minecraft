package td.map;

/** Из чего сделан остров: верх, почва, скала, дорога и бордюр. */
enum Theme {
    /** Тёмный остров с порталом. */
    DARK("pale_garden",
        new Mix(202, "blackstone", 4, "basalt", 3, "netherrack", 1),
        new Mix(203, "blackstone", 5, "basalt", 4, "smooth_basalt", 3, "deepslate", 2),
        new Mix(204, "polished_blackstone_bricks", 12, "cracked_polished_blackstone_bricks", 2.5, "polished_blackstone", 1.5),
        new Mix(205, "polished_basalt", 3, "chiseled_polished_blackstone", 1)) {
        @Override
        String top(double a, double b, int x, int z) {
            if (Math.abs(b) < 0.035) return "magma_block"; // трещины с лавой
            return a > 0.22 ? "crimson_nylium" : a < -0.35 ? "basalt" : a < -0.12 ? "smooth_basalt" : "blackstone";
        }
    },
    /** Цветущая сакура. */
    CHERRY("cherry_grove",
        new Mix(212, "dirt", 5, "rooted_dirt", 1),
        new Mix(213, "stone", 6, "andesite", 4, "tuff", 2, "calcite", 1.2),
        new Mix(214, "dirt_path", 14, "packed_mud", 1.6, "coarse_dirt", 1),
        new Mix(215, "mossy_stone_bricks", 3, "stone_bricks", 3, "andesite", 2, "mossy_cobblestone", 1)) {
        @Override
        String top(double a, double b, int x, int z) {
            return a > 0.36 ? "moss_block" : "grass_block";
        }
    },
    /** Снег и лёд. */
    SNOW("snowy_slopes",
        new Mix(222, "snow_block", 3, "stone", 1),
        new Mix(223, "stone", 5, "andesite", 2, "diorite", 3, "calcite", 2),
        new Mix(224, "stone_bricks", 10, "andesite", 2, "cracked_stone_bricks", 1.4, "polished_andesite", 1.4),
        new Mix(225, "polished_diorite", 3, "diorite", 1.4, "calcite", 1.2)) {
        @Override
        String top(double a, double b, int x, int z) {
            return "snow_block";
        }

        @Override
        String rock(int x, int y, int z, double n) {
            return n > 0.2 ? n > 0.45 ? "blue_ice" : "packed_ice" : super.rock(x, y, z, n);
        }
    },
    /** Золотая осень. */
    AUTUMN("wooded_badlands",
        new Mix(232, "dirt", 4, "coarse_dirt", 2, "rooted_dirt", 1),
        new Mix(233, "granite", 3, "stone", 2),
        new Mix(234, "packed_mud", 9, "dirt_path", 4, "mud_bricks", 3),
        new Mix(235, "granite", 2, "polished_granite", 3, "cobblestone", 1.2, "mossy_cobblestone", 0.8)) {
        private static final String[] BANDS = {"terracotta", "terracotta", "orange_terracotta", "brown_terracotta", "terracotta", "yellow_terracotta", "white_terracotta", "orange_terracotta", "red_terracotta", "brown_terracotta", "granite"};

        @Override
        String top(double a, double b, int x, int z) {
            return a > 0.25 ? "podzol" : a < -0.42 ? "coarse_dirt" : "grass_block";
        }

        /** Полосатые обрывы, как в каньоне. */
        @Override
        String rock(int x, int y, int z, double n) {
            return BANDS[Math.floorMod((int) Math.floor(y + n * 2.4), BANDS.length)];
        }
    },
    /** Зелёный остров с замком. */
    CASTLE("flower_forest",
        new Mix(242, "dirt", 5, "coarse_dirt", 1),
        new Mix(243, "stone", 7, "andesite", 4, "cobblestone", 1.2, "tuff", 1.4),
        new Mix(244, "stone_bricks", 9, "polished_andesite", 4, "andesite", 2, "cracked_stone_bricks", 1),
        new Mix(245, "polished_deepslate", 2, "deepslate_bricks", 3, "deepslate_tiles", 1)) {
        @Override
        String top(double a, double b, int x, int z) {
            return a > 0.46 ? "moss_block" : "grass_block";
        }
    };

    final String biome;
    final Mix soil, road, curb;
    private final Mix rock;

    Theme(String biome, Mix soil, Mix rock, Mix road, Mix curb) {
        this.biome = biome;
        this.soil = soil;
        this.rock = rock;
        this.road = road;
        this.curb = curb;
    }

    /** Верхний блок: a и b плавный шум от -1 до 1, из-за него материалы лежат пятнами, а не крапинками. */
    abstract String top(double a, double b, int x, int z);

    /** Скала сбоку и снизу. Берётся кусками по два блока: так камень не рябит. */
    String rock(int x, int y, int z, double n) {
        if (n > 0.42 && this != DARK) return "moss_block";
        return rock.at(Math.floorDiv(x, 2), Math.floorDiv(y, 2), Math.floorDiv(z, 2));
    }
}
