package td.core;

/**
 * Общие числа матча. Верхняя часть взята из гайдов CubeCraft.
 * Всё, что ниже строки «оценки», в гайдах не описано: это подобранные значения, их можно спокойно крутить.
 */
public final class Rules {
    private Rules() {}

    /** Тиков в секунду, как в Minecraft. */
    public static final int TPS = 20;

    /** Сколько длится Армагеддон, с. Потом побеждает тот, чей замок целее. */
    public static final double ARMA_LASTS = 15 * 60;
    /** Откат отправки войск и зелий, с. */
    public static final double SEND_COOLDOWN = 15, POTION_COOLDOWN = 15;
    /** Максимум мобов в волне. */
    public static final int WAVE = 12;
    public static final double CASTLE = 1000;
    /** До какой доли падает прочность замков в Армагеддон. */
    public static final double CASTLE_ARMAGEDDON = 0.25;

    /** Шахта: монет в секунду и цена ступени в опыте. */
    public static final int[] MINE = {5, 10, 15, 25, 50, 100};
    public static final int[] MINE_EXP = {0, 125, 350, 1000, 2500, 6000};

    /** Лук: урон и цена в монетах. */
    public static final double[] BOW = {6.75, 11, 16.5};
    public static final int[] BOW_COST = {0, 1000, 2000};
    /** Меч: дерево, камень, железо. */
    public static final double[] SWORD = {6, 10, 12};
    public static final int[] SWORD_COST = {0, 1000, 2000};

    // ---------- оценки ----------

    /** Откат удара мечом и выстрела, с. Во сколько раз больнее удар в падении. */
    public static final double SWORD_PERIOD = 0.6, BOW_PERIOD = 1, SWORD_CRIT = 1.5;

    /** На столько блоков радиусы башен больше табличных: дорога шире, а клетки стоят от неё чуть дальше, чем на CubeCraft. */
    public static final double REACH = 2;
    /** Подготовка, с. */
    public static final double PREP = 60;
    /** Лёд: доля замедления и сколько держится, с. */
    public static final double ICE_SLOW = 0.4, ICE_LASTS = 2;
    /** После оглушения моб столько секунд неуязвим к новому. */
    public static final double STUN_FREE = 4;
    /** Удар моба по замку, раз в с. */
    public static final double HIT_RATE = 1;
    /** Стражи замка: урон, период, на скольких последних блоках дороги достают. */
    public static final double GUARD_DMG = 5, GUARD_PERIOD = 0.5, GUARD_RANGE = 14;
    /** Самолечение, доля здоровья в секунду. */
    public static final double REGEN_CREEPER = 0.006, REGEN_GIANT = 0.004, REGEN_BOSS = 0.001;
    /** Ведьма: сколько здоровья возвращает одно её зелье, по уровням. */
    public static final double[] WITCH_HEAL = {15, 24, 38, 60, 95};
    /** Раз в сколько секунд она бросает, на каком расстоянии достаёт и сколько не бросает после удара игрока. */
    public static final double WITCH_EVERY = 3, WITCH_RANGE = 5, WITCH_HUSH = 4;
    /** Здоровье скелета после потери скакуна. */
    public static final double SECOND_LIFE = 0.4;
    /** Доля здоровья каждой половинки слизня и во сколько раз слабее она бьёт замок. */
    public static final double SPLIT = 0.5, SPLIT_HIT = 0.6;
    /** Гигант зовёт зомби раз в столько секунд. */
    public static final double GIANT_SUMMON = 8;
    /** Горение от стрел: урон в секунду и длительность. */
    public static final double ARROW_FIRE = 1, ARROW_FIRE_LASTS = 5;
    /** Сколько мин держит башня на дороге на ступенях 1 и 2. */
    public static final int[] MINE_CAP = {6, 10};
    /** Возврат монет при продаже башни. */
    public static final double SELL = 0.5;
    /** Зелья: множители скорости и лечение, доля здоровья. */
    public static final double FREEZE_SPEED = 0.3, POTION_SPEED = 1.7, POTION_HEAL = 0.05;
    /** Тиков между мобами одной волны. */
    public static final int SPAWN_GAP = 6;
    /** Армагеддон: молния и орда, раз в с. */
    public static final double BOLT_EVERY = 20, HORDE_EVERY = 30;
    /** Босс: раз в сколько секунд ломает башню и зовёт скелетов, на каком расстоянии достаёт башню. */
    public static final double BOSS_EATS = 14, BOSS_SUMMONS = 10, BOSS_REACH = 9;

    public static int ticks(double seconds) {
        return (int) Math.round(seconds * TPS);
    }

    /** Монет за убийство: доля цены моба. */
    public static int killCoins(Mob m, int lv) {
        double ratio = switch (m) {
            case WITCH -> 1.2;
            case SLIME -> 0.25;
            case GIANT -> 0.2;
            default -> 0.4;
        };
        return (int) Math.max(1, Math.round(m.cost[lv - 1] * ratio));
    }

    public enum Pricing {
        NORMAL("Обычный", 1, 500, 0, "Классический медленный темп"),
        DOUBLE("Двойной", 2, 500, 0, "Вдвое больше монет и опыта"),
        QUICK("Быстрый старт", 1, 1500, 100, "1500 монет и 100 опыта сразу");

        public final String title, text;
        public final int mul, coins, exp;

        Pricing(String title, int mul, int coins, int exp, String text) {
            this.title = title;
            this.mul = mul;
            this.coins = coins;
            this.exp = exp;
            this.text = text;
        }
    }

    /** Когда наступает Армагеддон. */
    public enum When {
        EARLY("25-я минута", 25, "Короткий матч, как было на CubeCraft"),
        LATE("40-я минута", 40, "Хватает времени построить всё, что задумал"),
        LAST("60-я минута", 60, "Долгий матч"),
        NEVER("не будет", 160_000, "Матч идёт, пока один из замков не падёт");

        public final String title, text;
        /** Секунд от начала боя. */
        public final double at;

        When(String title, double minutes, String text) {
            this.title = title;
            this.text = text;
            at = minutes * 60;
        }
    }

    public enum Arma {
        RANDOM("Случайный", "Что выпадет, узнаешь, когда он начнётся"),
        BOLT("Молнии", "Молнии выжигают случайные башни, на их месте строить нельзя"),
        BOSS("Иссушитель", "К обоим замкам идёт босс: ломает башни и сносит замок одним ударом"),
        HORDE("Орда", "На обе дороги валят сильные мобы");

        public final String title, text;

        Arma(String title, String text) {
            this.title = title;
            this.text = text;
        }
    }
}
