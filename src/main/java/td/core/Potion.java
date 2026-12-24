package td.core;

/** Зелья: защитные кидают на свою дорогу, атакующие на дорогу врага. */
public enum Potion {
    FREEZE("Мороз", true, 200, 300, 11, 15, 0, 0, Tag.FREEZE, "Почти останавливает врагов на участке дороги"),
    INFERNO("Инферно", true, 300, 400, 11, 10, 42.18, 0, Tag.INFERNO, "Лава: 42 урона в секунду всем на участке"),
    STORM("Гроза", true, 450, 1200, 17, 10, 57, 8, Tag.STORM, "8 молний по 57 урона в наземных"),
    METEOR("Метеоры", true, 580, 1350, 11, 10, 8.88, 20, Tag.METEOR, "20 ударов по 9 урона всем, и летунам тоже"),
    HEAL("Лечение", false, 300, 750, 17, 10, 0, 0, null, "Лечит твоих мобов на дороге врага. Каждому помогает только одно такое зелье"),
    SPEED("Скорость", false, 350, 800, 17, 15, 0, 0, null, "Ускоряет твоих мобов на дороге врага");

    public final String title, text;
    /** true: кидают на свою дорогу. */
    public final boolean defence;
    /** Цена открытия в опыте и цена броска в монетах. */
    public final int exp, cost;
    /** Длина участка дороги, блоков, и время действия, с. */
    public final double length, lasts, dmg;
    public final int hits;
    public final Tag tag;

    Potion(String title, boolean defence, int exp, int cost, double length, double lasts, double dmg, int hits, Tag tag, String text) {
        this.title = title;
        this.defence = defence;
        this.exp = exp;
        this.cost = cost;
        this.length = length;
        this.lasts = lasts;
        this.dmg = dmg;
        this.hits = hits;
        this.tag = tag;
        this.text = text;
    }
}
