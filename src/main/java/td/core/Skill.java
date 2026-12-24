package td.core;

/**
 * Способности меча и лука: заряжаются попаданиями, у каждого оружия выбрана одна.
 * Имена, число попаданий и цена как на CubeCraft (там платили очками в лобби), сила подобрана.
 */
public enum Skill {
    FROST("Мороз", true, 15, 0, Tag.FREEZE, d(8, 14, 20), d(5, 6, 7), d(2.5, 3.2, 4), "Замораживает всех вокруг тебя"),
    FLAME("Пламя", true, 20, 1000, Tag.INFERNO, d(5, 7, 9), d(5, 6, 7), d(6, 8, 10), "Поджигает всех вокруг тебя"),
    QUAKE("Дрожь земли", true, 20, 1000, Tag.QUAKE, d(40, 65, 95), d(5, 6.5, 8), d(1, 1, 1), "Бьёт и оглушает всех наземных вокруг тебя"),
    SPIKES("Шипы", true, 20, 1000, Tag.SWORD, d(15, 24, 34), d(4, 5, 6), d(5, 5, 5), "Из дороги растут шипы и ранят всех, кто по ним идёт"),
    GATLING("Пулемёт", false, 12, 0, Tag.BOW, d(3, 5, 7.5), d(0, 0, 0), d(5, 6, 7), "Лук сам строчит туда, куда ты смотришь"),
    BAZOOKA("Базука", false, 15, 1000, Tag.BOW, d(40, 65, 100), d(3.5, 4, 4.5), d(0, 0, 0), "Снаряд взрывается в толпе, в середине больнее всего"),
    SHULKER("Шалкер", false, 10, 1000, Tag.BOW, d(25, 40, 60), d(20, 20, 20), d(0, 0, 0), "Снаряды сами находят цель, летунов тоже"),
    SNIPER("Снайпер", false, 12, 1000, Tag.BOW, d(120, 200, 320), d(0, 0, 0), d(0, 0, 0), "Один точный выстрел через всю карту");

    public final String title, text;
    /** true: меч, false: лук. */
    public final boolean blade;
    /** Сколько раз надо попасть, чтобы зарядить, и цена в монетах. */
    public final int hits, cost;
    public final Tag tag;
    /** Урон, радиус в блоках и сколько секунд длится, по уровням оружия. */
    public final double[] power, radius, lasts;

    Skill(String title, boolean blade, int hits, int cost, Tag tag, double[] power, double[] radius, double[] lasts, String text) {
        this.title = title;
        this.blade = blade;
        this.hits = hits;
        this.cost = cost;
        this.tag = tag;
        this.power = power;
        this.radius = radius;
        this.lasts = lasts;
        this.text = text;
    }

    /** Сколько снарядов выпускает Шалкер. */
    public static int bullets(int bow) {
        return 4 + bow;
    }

    private static double[] d(double... v) {
        return v;
    }
}
