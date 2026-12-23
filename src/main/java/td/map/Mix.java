package td.map;

/** Смесь блоков: какой достанется месту, решает случайное число от его координат, поэтому карта всегда одинаковая. */
public final class Mix {
    private final String[] blocks;
    private final double[] upTo;
    private final int salt;

    /** Пары «блок, вес». */
    public Mix(int salt, Object... pairs) {
        this.salt = salt;
        int n = pairs.length / 2;
        blocks = new String[n];
        upTo = new double[n];
        double sum = 0;
        for (int i = 0; i < n; i++) sum += ((Number) pairs[i * 2 + 1]).doubleValue();
        double at = 0;
        for (int i = 0; i < n; i++) {
            blocks[i] = (String) pairs[i * 2];
            at += ((Number) pairs[i * 2 + 1]).doubleValue() / sum;
            upTo[i] = at;
        }
    }

    public String at(int x, int y, int z) {
        return pick(Noise.hash(x, y, z, salt));
    }

    public String pick(double r) {
        for (int i = 0; i < upTo.length - 1; i++) if (r < upTo[i]) return blocks[i];
        return blocks[blocks.length - 1];
    }
}
