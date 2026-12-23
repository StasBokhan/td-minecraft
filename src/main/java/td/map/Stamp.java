package td.map;

/**
 * Башня из блоков на клетке 3×3 или 5×5. Слои задают по кольцам: угол, сторона, середина,
 * остальное получается поворотом. Значок в конце имени поворачивает блок: "<" лицом к середине, ">" наружу.
 */
public final class Stamp {
    public final int size;
    public final Voxels v;
    private final String color;

    Stamp(int size, String color) {
        this.size = size;
        this.color = color;
        v = new Voxels(0, 0, 0, size, 20, size);
    }

    /** Слой башни 3×3. "-" оставляет место пустым. */
    Stamp at(int y, String corner, String side, String mid) {
        ring(y, 1, 1, corner);
        ring(y, 1, 0, side);
        return put(1, y, 1, mid);
    }

    /** То же для нескольких слоёв подряд. */
    Stamp up(int y0, int y1, String corner, String side, String mid) {
        for (int y = y0; y <= y1; y++) at(y, corner, side, mid);
        return this;
    }

    /** Слой башни 5×5: угол, рядом с углом, середина стороны, внутренний угол, внутренняя сторона, центр. */
    Stamp at(int y, String corner, String near, String side, String inCorner, String inSide, String mid) {
        ring(y, 2, 2, corner);
        ring(y, 2, 1, near);
        ring(y, 2, 0, side);
        ring(y, 1, 1, inCorner);
        ring(y, 1, 0, inSide);
        return put(2, y, 2, mid);
    }

    Stamp up(int y0, int y1, String corner, String near, String side, String inCorner, String inSide, String mid) {
        for (int y = y0; y <= y1; y++) at(y, corner, near, side, inCorner, inSide, mid);
        return this;
    }

    /** Ставит блок на расстоянии r от середины к северу и t вбок, затем повторяет на остальных сторонах. */
    private void ring(int y, int r, int t, String spec) {
        if (spec.equals("-")) return;
        int m = size / 2;
        boolean corner = r == t;
        String b = orient(spec, corner);
        // для угла начальная точка северо-запад, для стороны север
        int x = -t, z = -r;
        for (int i = 0; i < 4; i++) {
            v.set(m + x, y, m + z, b);
            if (t > 0 && !corner) v.set(m + (z == -r || z == r ? -x : x), y, m + (z == -r || z == r ? z : -z), b);
            int nx = -z;
            z = x;
            x = nx;
            b = Blocks.turn(b);
        }
    }

    Stamp put(int x, int y, int z, String spec) {
        if (!spec.equals("-")) v.set(x, y, z, orient(spec, false));
        return this;
    }

    private String orient(String spec, boolean corner) {
        String s = spec.replace("{c}", color);
        char c = s.charAt(s.length() - 1);
        if (c != '<' && c != '>') return s;
        s = s.substring(0, s.length() - 1);
        String p = "facing=" + (c == '<' ? "south" : "north") + (corner && c == '<' && Blocks.name(s).endsWith("_stairs") ? ",shape=outer_left" : "");
        return s.endsWith("]") ? s.substring(0, s.length() - 1) + "," + p + "]" : s + "[" + p + "]";
    }
}
