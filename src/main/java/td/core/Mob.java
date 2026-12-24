package td.core;

import static td.core.Tag.*;

/**
 * Мобы, которых отправляют врагу. Массивы идут по уровням I–V.
 * Цифры из фанатских таблиц режима Tower Defence на CubeCraft: гайд remio (2019) и база Shotgun (2020).
 */
public enum Mob {
    ZOMBIE("Зомби", a(0, 88, 153, 268, 469), a(15, 18, 22, 26, 31), a(7, 9, 10, 13, 15),
        d(40, 56, 78, 110, 154), d(1, 1, 1, 1.5, 2), d(1.6, 1.6, 1.6, 1.6, 1.6),
        "Самый слабый и дешёвый. Нужен для первой волны, чтобы набрать опыт."),
    SPIDER("Паук", a(100, 175, 306, 536, 938), a(25, 30, 36, 43, 52), a(15, 16, 18, 19, 22),
        d(80, 112, 157, 222, 307), d(1, 1, 1.5, 1, 1.5), d(1.6, 2, 2.5, 2.5, 2),
        "Лучший фарм опыта за монету. С IV уровня невидим: его берут только Маг и Лёд."),
    PIGMAN("Свинозомби", a(150, 263, 459, 804, 1407), a(100, 120, 144, 173, 207), a(22, 24, 25, 25, 27),
        d(150, 210, 297, 412, 576), d(1, 1, 1, 1, 1.5), d(2, 2, 2, 2, 2),
        "Быстрый таран для раннего раша. Огонь и молнии его не берут, а Яд убивает."),
    SKELETON("Скелет", a(200, 350, 613, 1072, 1876), a(120, 144, 173, 207, 249), a(30, 33, 36, 40, 43),
        d(350, 490, 686, 960, 1345), d(1, 1, 1, 2, 2.5), d(1.6, 1.6, 1.6, 1.6, 1.6),
        "Со II уровня верхом: мины не достают, а потеряв скакуна, он встаёт и идёт дальше."),
    CREEPER("Крипер", a(300, 525, 919, 1608, 2814), a(300, 360, 432, 518, 622), a(45, 49, 54, 60, 66),
        d(450, 630, 882, 1235, 1729), d(1, 1, 1, 1.8, 2.5), d(1.3, 1.3, 1.3, 1.3, 1.3),
        "Медленный мини-танк. Со II уровня сам восстанавливает здоровье."),
    SILVERFISH("Чешуйница", a(150, 263, 459, 804, 1407), a(80, 96, 115, 138, 166), a(18, 19, 19, 21, 22),
        d(180, 252, 353, 494, 691), d(1, 1, 1, 1.5, 2), d(1.6, 1.6, 1.6, 1.6, 1.6),
        "Дешёвая авиация. Наземные башни её не видят."),
    BLAZE("Ифрит", a(500, 875, 1531, 2680, 4689), a(500, 600, 720, 864, 1037), a(105, 111, 115, 121, 127),
        d(410, 574, 804, 1125, 1575), d(1, 1, 1, 1.5, 2), d(1.6, 1.6, 1.6, 1.6, 1.6),
        "Главная воздушная сила. Останавливают Лучники, Турель, Зевс и Пиявка."),
    WITCH("Ведьма", a(250, 438, 766, 1340, 2345), a(150, 165, 182, 200, 220), a(37, 39, 42, 43, 45),
        d(300, 420, 588, 823, 1152), d(1, 1, 1, 1.5, 2), d(1.6, 1.6, 1.6, 1.6, 1.6),
        "Лечит соседей по волне. За её смерть враг получает много монет, поэтому одну её не шли."),
    SLIME("Слизень", a(1000, 1750, 3063, 5359, 9379), a(1500, 1800, 2160, 2592, 3110), a(150, 157, 165, 174, 183),
        d(800, 880, 968, 1065, 1171), d(1, 1.5, 2, 2.5, 3), d(0.8, 0.8, 0.8, 0.8, 0.8),
        "Лучший танк. Делится пополам столько раз, какой у него уровень."),
    GIANT("Гигант", a(3000, 5250, 9188, 16078, 28137), a(5000, 5750, 6613, 7604, 8745), a(300, 306, 312, 318, 324),
        d(3000, 4200, 5880, 8232, 11525), d(10, 20, 30, 40, 50), d(0.8, 0.8, 0.8, 0.8, 0.8),
        "Огромный запас здоровья и страшный удар. Зовёт зомби, Землетряс его не держит."),
    /** Босс Армагеддона. Отправить его нельзя. */
    WITHER("Иссушитель", a(0, 0, 0, 0, 0), a(0, 0, 0, 0, 0), a(0, 0, 0, 0, 0),
        d(5000, 5000, 5000, 5000, 5000), d(0, 0, 0, 0, 0), d(0.4, 0.4, 0.4, 0.4, 0.4),
        "Идёт к замку, ломает башни по дороге и сносит замок одним ударом.");

    /** Все, кого можно отправить, в порядке меню. */
    public static final Mob[] SENDABLE = {ZOMBIE, SPIDER, PIGMAN, SKELETON, CREEPER, SILVERFISH, BLAZE, WITCH, SLIME, GIANT};

    public final String title;
    public final String text;
    /** Цена открытия уровня в опыте. */
    public final int[] exp;
    /** Цена одного моба в монетах. */
    public final int[] cost;
    /** Опыт хозяину, когда моб погибает на дороге врага. */
    public final int[] xp;
    public final double[] hp;
    /** Урон замку за удар. */
    public final double[] dmg;
    /** Блоков в секунду. */
    public final double[] speed;
    /** Уровень скелета, с которого он верхом; уровень, с которого моб сам лечится; 0 = нет. */
    public final int mount, regen;
    public final boolean fly, split;
    private final int[] can = new int[6];

    Mob(String title, int[] exp, int[] cost, int[] xp, double[] hp, double[] dmg, double[] speed, String text) {
        this.title = title;
        this.text = text;
        this.exp = exp;
        this.cost = cost;
        this.xp = xp;
        this.hp = hp;
        this.dmg = dmg;
        this.speed = speed;
        String id = name();
        fly = id.equals("SILVERFISH") || id.equals("BLAZE");
        split = id.equals("SLIME");
        mount = id.equals("SKELETON") ? 2 : 0;
        regen = id.equals("CREEPER") ? 2 : id.equals("GIANT") ? 1 : 0;
    }

    static {
        for (Mob m : values()) java.util.Arrays.fill(m.can, -1);
        SPIDER.only(4, MAGE, ICE, FREEZE, INFERNO, BOW, SWORD);
        PIGMAN.immune(1, MAGE, ZEUS, INFERNO, STORM);
        SKELETON.immune(2, MINE);
        SKELETON.immune(4, MAGE, ZEUS, INFERNO, STORM);
        SILVERFISH.immune(1, BOOM, MINE, QUAKE, SORC, POISON, GOLEM, INFERNO, STORM);
        SILVERFISH.immune(4, MAGE);
        BLAZE.immune(1, BOOM, MINE, QUAKE, SORC, POISON, GOLEM, MAGE, INFERNO, STORM);
        WITCH.immune(1, MAGE, POISON, ZEUS);
        SLIME.immune(4, MAGE);
        GIANT.immune(1, QUAKE);
        WITHER.immune(1, ICE, MAGE, GOLEM, QUAKE, LEECH, FREEZE, INFERNO, METEOR, STORM, POISON);
    }

    private void immune(int from, Tag... tags) {
        for (int l = from; l <= 5; l++) can[l] &= ~Tag.mask(tags);
    }

    private void only(int from, Tag... tags) {
        for (int l = from; l <= 5; l++) can[l] = Tag.mask(tags);
    }

    /** Действует ли этот вид урона на моба такого уровня. */
    public boolean can(int lv, Tag tag) {
        return (can[lv] & tag.bit()) != 0;
    }

    public boolean invisible(int lv) {
        return this == SPIDER && lv >= 4;
    }

    private static int[] a(int... v) {
        return v;
    }

    private static double[] d(double... v) {
        return v;
    }
}
