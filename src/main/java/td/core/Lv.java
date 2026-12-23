package td.core;

/** Один уровень башни. Чего у уровня нет, то равно нулю. */
public final class Lv {
    /** Цена в монетах. */
    public final int cost;
    /** Урон за срабатывание, период в секундах, радиус в блоках. */
    public final double dmg, period, range;
    public final String text;

    /** Снарядов за залп или призванных зверей. */
    public int shots = 1;
    /** Радиус взрыва. */
    public double blast;
    /** Оглушение, с. */
    public double stun;
    /** Сколько держится эффект, с. */
    public double lasts;
    /** Сколько раз перескакивает молния. */
    public int bounces;
    /** Урон осколков по соседям. */
    public double splinters;
    /** Урон огня в секунду (маг) или признак горящей стрелы. */
    public double fire;
    /** Урон яда в секунду. */
    public double poison;
    /** Ступень мин: 1 или 2. */
    public int mines;
    /** Сколько целей задевает рикошет. */
    public int ricochet;
    /** Урон лучей зарядки у Пиявки за период. */
    public double beam;
    /** Огненные шары Мага. */
    public boolean balls;
    /** На этом уровне башня начинает бить по воздуху. */
    public boolean air;

    Lv(int cost, double dmg, double period, double range, String text) {
        this.cost = cost;
        this.dmg = dmg;
        this.period = period;
        this.range = range + Rules.REACH;
        this.text = text;
    }

    Lv shots(int n) { shots = n; return this; }
    Lv blast(double r) { blast = r; return this; }
    Lv stun(double s) { stun = s; return this; }
    Lv lasts(double s) { lasts = s; return this; }
    Lv bounces(int n) { bounces = n; return this; }
    Lv splinters(double d) { splinters = d; return this; }
    Lv fire(double d) { fire = d; return this; }
    Lv poison(double d) { poison = d; return this; }
    Lv mines(int n) { mines = n; return this; }
    Lv ricochet(int n) { ricochet = n; return this; }
    Lv beam(double d) { beam = d; return this; }
    Lv balls() { balls = true; return this; }
    Lv air() { air = true; return this; }
}
