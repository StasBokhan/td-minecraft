package td.core;

/** Вид урона или воздействия. От него зависит, действует ли оно на конкретного моба. */
public enum Tag {
    ARROW, BOOM, MINE, MAGE, ICE, POISON, QUAKE, SORC, ZEUS, GOLEM, LEECH,
    FREEZE, INFERNO, STORM, METEOR, BOW, SWORD;

    public int bit() {
        return 1 << ordinal();
    }

    static int mask(Tag... tags) {
        int m = 0;
        for (Tag t : tags) m |= t.bit();
        return m;
    }
}
