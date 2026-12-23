package td.map;

/** Чем рисуют: сам куб блоков или его зеркало. */
public interface Brush {
    void set(int x, int y, int z, String block);

    String get(int x, int y, int z);

    default void box(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) set(x, y, z, block);
    }

    default void box(int x0, int y0, int z0, int x1, int y1, int z1, Mix mix) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) set(x, y, z, mix.at(x, y, z));
    }

    /** Ставит блок, только если место свободно. */
    default void fill(int x, int y, int z, String block) {
        if (get(x, y, z).equals("air")) set(x, y, z, block);
    }

    /** Та же кисть со сдвинутым началом координат. */
    default Brush shift(int dx, int dy, int dz) {
        Brush me = this;
        return new Brush() {
            @Override
            public void set(int x, int y, int z, String block) {
                me.set(x + dx, y + dy, z + dz, block);
            }

            @Override
            public String get(int x, int y, int z) {
                return me.get(x + dx, y + dy, z + dz);
            }
        };
    }

    /** Та же кисть, повёрнутая вокруг начала координат на quarter четвертей по часовой стрелке, если смотреть сверху: юг становится западом. */
    default Brush spin(int quarter) {
        Brush me = this;
        int q = Math.floorMod(quarter, 4);
        if (q == 0) return me;
        return new Brush() {
            private int wx(int x, int z) {
                return q == 1 ? -z : q == 2 ? -x : z;
            }

            private int wz(int x, int z) {
                return q == 1 ? x : q == 2 ? -z : -x;
            }

            @Override
            public void set(int x, int y, int z, String block) {
                String b = block;
                for (int i = 0; i < q; i++) b = Blocks.turn(b);
                me.set(wx(x, z), y, wz(x, z), b);
            }

            @Override
            public String get(int x, int y, int z) {
                String b = me.get(wx(x, z), y, wz(x, z));
                for (int i = q; i < 4; i++) b = Blocks.turn(b);
                return b;
            }
        };
    }

    /** Та же кисть, отражённая по оси X: блок x попадает на axis2 - 1 - x. */
    default Brush mirror(int axis2) {
        Brush me = this;
        return new Brush() {
            @Override
            public void set(int x, int y, int z, String block) {
                me.set(axis2 - 1 - x, y, z, Blocks.mirror(block));
            }

            @Override
            public String get(int x, int y, int z) {
                return Blocks.mirror(me.get(axis2 - 1 - x, y, z));
            }
        };
    }
}
