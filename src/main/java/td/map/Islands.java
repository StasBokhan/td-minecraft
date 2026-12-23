package td.map;

import static td.map.Noise.hash;
import static td.map.Noise.mix;
import static td.map.Noise.smooth;

import java.util.ArrayList;
import java.util.List;
import td.core.Track;

/**
 * Карта «Острова»: две одинаковые цепочки парящих островов над облаками, замки в середине друг против друга.
 * Дорога первой команды лежит в мире как есть: x дороги = X мира, y дороги = Z мира. Вторая отражена относительно оси AXIS.
 */
public final class Islands {
    /** Ось симметрии по X, край ворот замка, высота его двора. Ниже VOID только пустота. */
    public static final int AXIS = 130, GATE = 88, YARD = 220, VOID = 165;
    /** Полуширина полотна и полотна вместе с бордюром. */
    static final double ROAD = 2.5, CURB = 3.6;
    private static final int X0 = -48, Z0 = -52, W = 2 * (AXIS - X0), D = 226, Y0 = 150, H = 138;

    /** Остров: вид, участок дороги на нём, высота земли, выступы {x, z, радиус, холм}. */
    record Isle(Theme theme, double from, double to, int level, double[][] lobes) {}

    /** Мост между соседними островами: участок дороги и насколько он выгнут вверх. */
    record Span(double from, double to, int a, int b, double arch) {}

    static final Isle[] ISLES = {
        new Isle(Theme.DARK, 0, 30, 203, new double[][] {{-8, 14, 12, 0}, {4, 0, 7, 2}, {19, 0, 6, 2}, {7, 28, 7, 2}}),
        new Isle(Theme.CHERRY, 45, 153.5, 208, new double[][] {{70, 37, 14, 0}, {57, 33, 7, 0}, {57, -3, 7, 2}, {75, -4, 7, 1}, {102, 9, 9, 2}, {112, 38, 6, 1}, {103, 65, 8, 2}}),
        new Isle(Theme.SNOW, 168.5, 214.5, 213, new double[][] {{29, 44, 9, 1}, {12, 48, 8, 3}, {-2, 58, 7, 4}, {40, 71, 6, 0}}),
        new Isle(Theme.AUTUMN, 230.5, 267.5, 215, new double[][] {{27, 91, 8, 0}, {-5, 106, 8, 3}, {3, 115, 8, 2}, {21, 118, 8, 1}, {35, 116, 6, 1}}),
        new Isle(Theme.CASTLE, 283.5, 320, 220, new double[][] {{101, 104, 19, 0}, {99, 105, 19, 0}, {62, 91, 8, 1}, {76, 88, 7, 1}, {58, 117, 7, 1}, {73, 120, 9, 1}}),
    };
    static final Span[] SPANS = {
        new Span(30, 45, 203, 208, 0.5), new Span(153.5, 168.5, 208, 213, 1.2), new Span(214.5, 230.5, 213, 215, 0.8), new Span(267.5, 283.5, 215, 220, 1),
    };

    public final Track track = Track.ISLANDS;
    public final Voxels v = new Voxels(X0, Y0, Z0, W, H, D);
    final Noise big = new Noise(5), rough = new Noise(131), patch = new Noise(17), teeth = new Noise(77);
    private final int w = AXIS - X0;
    /** Для каждого столбца половины карты: расстояние до дороги, место на ней, расстояние до ближайшей клетки. */
    private final float[] far = new float[w * D], along = new float[w * D], gap = new float[w * D];
    /** Остров под столбцом (0 = пусто), расстояние вглубь от берега, верх и низ земли, клетка + 1. */
    private final byte[] isle = new byte[w * D];
    private final float[] deep = new float[w * D];
    private final short[] top = new short[w * D], low = new short[w * D];
    private final int[] spotAt = new int[w * D];

    private Islands() {
        measure();
        for (int i = 0; i < ISLES.length; i++) shape(i);
    }

    public static Islands build() {
        Islands m = new Islands();
        for (int team = 0; team < 2; team++) m.lane(team);
        m.middle();
        m.v.connect();
        return m;
    }

    // ---------- перевод координат карты в мир ----------

    public double worldX(int team, double x) {
        return team == 0 ? x : AXIS * 2 - x;
    }

    public Brush brush(int team) {
        return team == 0 ? v : v.mirror(AXIS * 2);
    }

    /** Угол клетки в мире: наименьшие X и Z. */
    public int[] corner(int team, Track.Spot s) {
        return new int[] {team == 0 ? s.x() : AXIS * 2 - s.x() - s.size(), s.y()};
    }

    /** Биом нужен для цвета травы, воды и неба. */
    public String biome(int x, int z) {
        if (Math.hypot(x - AXIS, z - 22) < 24) return "flower_forest";
        int c = cell(x < AXIS ? x : AXIS * 2 - 1 - x, z);
        return c < 0 ? "meadow" : isle[c] > 0 ? ISLES[isle[c] - 1].theme.biome : far[c] < 30 ? ISLES[isle(along[c])].theme.biome : "meadow";
    }

    /** Клетка под столбцом мира на стороне команды, или -1. */
    public int spotAt(int team, int x, int z) {
        int i = cell(team == 0 ? x : AXIS * 2 - 1 - x, z);
        return i < 0 ? -1 : spotAt[i] - 1;
    }

    /** Верхний блок земли под клеткой. */
    public int spotY(int spot) {
        return ISLES[home[spot]].level;
    }

    /** Высота верхнего блока дороги на расстоянии s от портала. На мостах плавно меняется. */
    public static double roadY(double s) {
        for (Span q : SPANS) if (s > q.from && s < q.to) {
            double t = (s - q.from) / (q.to - q.from);
            return mix(q.a, q.b, t) + q.arch * Math.sin(Math.PI * t);
        }
        return ISLES[isle(s)].level;
    }

    private static int isle(double s) {
        int i = 0;
        while (i < ISLES.length - 1 && s >= (ISLES[i].to + ISLES[i + 1].from) / 2) i++;
        return i;
    }

    private int cell(int x, int z) {
        return x < X0 || x >= AXIS || z < Z0 || z >= Z0 + D ? -1 : (z - Z0) * w + x - X0;
    }

    // ---------- форма ----------

    /** На каком острове каждая клетка. */
    private final int[] home = new int[track.spots.size()];

    private void measure() {
        for (int i = 0; i < home.length; i++) home[i] = isle(track.nearest(track.spots.get(i).cx(), track.spots.get(i).cy())[0]);
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            double[] q = track.nearest(x + 0.5, z + 0.5);
            far[c] = (float) q[1];
            along[c] = (float) q[0];
            double g = 1e9;
            for (int i = 0; i < track.spots.size(); i++) {
                Track.Spot s = track.spots.get(i);
                double dx = Math.max(Math.max(s.x() - x - 0.5, x + 0.5 - s.x() - s.size()), 0), dz = Math.max(Math.max(s.y() - z - 0.5, z + 0.5 - s.y() - s.size()), 0);
                double d = Math.hypot(dx, dz);
                if (d < g) g = d;
                if (d == 0 && x >= s.x() && z >= s.y() && x < s.x() + s.size() && z < s.y() + s.size()) spotAt[c] = i + 1;
            }
            gap[c] = (float) g;
        }
    }

    /** Мягкий минимум: выступы сливаются без углов. */
    private static double melt(double a, double b) {
        double k = 7, h = Math.max(0, k - Math.abs(a - b)) / k;
        return Math.min(a, b) - h * h * k / 4;
    }

    /** Расстояние до края острова: меньше нуля внутри. */
    private double shore(Isle q, int x, int z, List<Track.Spot> mine) {
        int lo = (int) (q.from * 2), hi = (int) Math.min(track.n - 1, q.to * 2), c = cell(x, z);
        double d = 1e9;
        for (int i = lo + 17; i <= hi - 17; i++) d = Math.min(d, Math.hypot(track.px[i] - x - 0.5, track.py[i] - z - 0.5) - 9.2);
        for (Track.Spot s : mine) d = melt(d, Math.hypot(s.cx() - x - 0.5, s.cy() - z - 0.5) - s.size() / 2.0 - 3.6);
        for (double[] l : q.lobes) d = melt(d, Math.hypot(l[0] - x - 0.5, l[1] - z - 0.5) - l[2]);
        d += rough.fbm(x / 12.0, z / 12.0, 2) * 3.2 + rough.at(x / 4.3, z / 4.3) * 1.2;
        if (far[c] < 5.6 && along[c] >= q.from && along[c] <= q.to) d = Math.min(d, far[c] - 6.6);
        // под мостами пусто, и чем дальше от дороги, тем раньше отступает берег: углы получаются круглыми
        if (far[c] < 22) for (Span m : SPANS) {
            double in = Math.min(along[c] - m.from, m.to - along[c]) + Math.max(0, Math.min(6, (far[c] - 4.5) * 0.6)) - Math.max(0, far[c] - 14) * 1.8 - 0.5;
            d = Math.max(d, (in + rough.at(x / 3.0, z / 3.0) * 0.8) * 1.2);
        }
        return d;
    }

    private void shape(int number) {
        Isle q = ISLES[number];
        List<Track.Spot> mine = new ArrayList<>();
        for (int i = 0; i < track.spots.size(); i++) if (home[i] == number) mine.add(track.spots.get(i));
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            boolean near = far[c] < 26 && along[c] > q.from - 26 && along[c] < q.to + 26;
            for (double[] l : q.lobes) near |= Math.hypot(l[0] - x, l[1] - z) < l[2] + 8;
            if (!near) continue;
            double t = -shore(q, x, z, mine);
            if (gap[c] < 1.6 && isle(along[c]) == number) t = Math.max(t, 1.5);
            if (t <= deep[c]) continue;
            // холмы только там, где нет ни дороги, ни клеток
            double free = smooth((far[c] - 7) / 6) * smooth((gap[c] - 2) / 4), hill = 0;
            for (double[] l : q.lobes) hill = Math.max(hill, l[3] * (1 - smooth(Math.hypot(l[0] - x, l[1] - z) / (l[2] + 3))));
            top[c] = (short) (q.level + Math.round(free * (hill * (0.9 + rough.at(x / 5.0, z / 5.0) * 1.1) + big.at(x / 9.0, z / 9.0) * 1.2)) - (t < 1.2 && free > 0.4 ? 1 : 0));
            double under = 3.5 + 2.3 * Math.pow(t, 0.84) * (0.9 + 0.45 * big.fbm(x / 15.0, z / 15.0 + 40, 2)) + Math.pow(Math.max(0, teeth.at(x / 5.5, z / 5.5)), 1.6) * Math.min(t, 9) * 1.7 + hash(x, 3, z, 9) * 1.6;
            low[c] = (short) (q.level - Math.round(under));
            isle[c] = (byte) (number + 1);
            deep[c] = (float) t;
        }
    }

    private void lane(int team) {
        Brush b = brush(team);
        land(b);
        pave(b);
        for (int i = 0; i < track.spots.size(); i++) pad(b, track.spots.get(i), spotY(i));
        new Castle(b.shift(GATE, YARD, 104), team == 0 ? "blue" : "red").build();
        dress(b, new Scenery(b, team == 0 ? "blue" : "red"));
        clear(b);
        for (int i = 0; i < SPANS.length; i++) bridge(b, i, team == 0 ? "blue" : "red");
    }

    /** Земля в точке половины карты: верхний блок или высота острова, если там пусто. */
    private int ground(int x, int z) {
        int c = cell(x, z);
        return c < 0 || isle[c] == 0 ? 0 : top[c];
    }

    /** Свободно ли вокруг точки: ни дороги, ни клеток, ни обрыва ближе margin. */
    private boolean open(int x, int z, double margin) {
        int c = cell(x, z);
        return c >= 0 && isle[c] > 0 && far[c] > CURB + margin && gap[c] > margin && deep[c] > margin * 0.6 && !used[c];
    }

    private void use(int x, int z, double r) {
        for (int dz = (int) -r; dz <= r; dz++) for (int dx = (int) -r; dx <= r; dx++) if (Math.hypot(dx, dz) <= r) {
            int c = cell(x + dx, z + dz);
            if (c >= 0) used[c] = true;
        }
    }

    private final boolean[] used = new boolean[w * D];

    private void dress(Brush b, Scenery s) {
        java.util.Arrays.fill(used, false);
        // тёмный остров
        s.skull(4, 203, 14);
        use(-8, 14, 13);
        s.spikes(2, ground(2, -2) - 1, -2, 7, 4.5, 15, Scenery.BASALT, 501);
        s.spikes(20, ground(20, -1) - 1, -1, 6, 3.5, 11, Scenery.BASALT, 502);
        s.spikes(-14, ground(-14, 25) - 1, 25, 5, 3, 13, Scenery.BASALT, 503);
        s.pond(8, 203, 29, 4, "lava", new Mix(511, "magma_block", 1), new Mix(512, "blackstone", 3, "magma_block", 1, "basalt", 2), 513);
        s.fall(7, 203, 31, 0, 1, 3, 12, 168, "lava");
        Plants.fungus(b, 13, ground(13, 1) + 1, 1, 521);
        Plants.fungus(b, 25, ground(25, 27) + 1, 27, 522);
        // остров сакуры
        s.pond(62, 208, 36, 6, "water", BED, new Mix(531, "grass_block", 2, "moss_block", 2, "mossy_cobblestone", 1, "sand", 1), 532);
        s.fall(56, 208, 35, -1, 0, 3, 14, 170, "water");
        use(62, 36, 8);
        Plants.bigCherry(b, 74, ground(74, 38) + 1, 38);
        use(74, 38, 4);
        s.pagoda(102, ground(102, 8), 8);
        use(102, 8, 7);
        s.torii(64, 208, 45, false);
        // снежный остров
        s.cabin(29, ground(29, 43), 43);
        use(29, 43, 7);
        s.spikes(11, ground(11, 47) - 1, 47, 9, 5, 15, Scenery.ICE, 541);
        s.spikes(-2, ground(-2, 58) - 1, 58, 6, 4, 11, Scenery.ICE, 542);
        use(11, 47, 6);
        s.pond(40, 213, 71, 4, "ice", new Mix(551, "packed_ice", 1), new Mix(552, "snow_block", 3, "packed_ice", 1), 553);
        use(40, 71, 6);
        s.snowman(21, ground(21, 45), 45);
        // осенний остров
        s.windmill(-4, ground(-4, 106), 106);
        use(-4, 106, 8);
        s.field(6, 215, 113, 14, 9);
        use(13, 117, 9);
        s.ruin(27, 215, 91, 4);
        use(27, 91, 5);
        // остров замка
        s.cottage(73, ground(73, 120), 120, "dark_oak", "spruce", 561);
        use(73, 120, 6);
        s.cottage(59, ground(59, 117), 117, "brick", "oak", 562);
        use(59, 117, 6);
        s.cottage(62, ground(62, 90), 90, "deepslate_tile", "dark_oak", 563);
        use(62, 90, 6);
        use(100, 104, 21);
        s.balloon(-26, 246, 62, 7);
        s.balloon(46, 252, 132, 6);
        woods(b);
        lamps(s);
        meadow(b);
        snow(b);
    }

    // ---------- середина карты ----------

    /** Где стоят до матча: круглая площадка посреди моста между замками. */
    public static final int LOBBY_Z = 104, LOBBY_Y = YARD;

    /** Мировое древо на своём острове, мост между замками и камни, парящие вокруг. */
    private void middle() {
        rock(AXIS, 214, 22, 15, 1, Theme.CHERRY, 801);
        tree(AXIS, 214, 22);
        for (int s = -1; s <= 1; s += 2) {
            Scenery q = new Scenery(v, "blue");
            q.fall(AXIS + s * 9 - 1, 214, 26, 0, 1, 3, 14, 168, "water");
        }
        plaza();
        // {x, y, z, радиус, вид}: по обе стороны одинаково
        int[][] small = {{-34, 206, 34, 5, 1}, {-30, 226, 92, 4, 3}, {20, 222, -28, 6, 1}, {58, 230, -34, 5, 2}, {98, 232, -30, 4, 1}, {66, 216, 82, 3, 4}, {24, 208, 37, 3, 2}, {52, 232, 146, 5, 3}, {92, 228, 148, 6, 1}, {8, 226, 140, 5, 3},
            {-26, 214, 122, 4, 3}, {112, 236, 62, 3, 1}, {118, 206, 74, 4, 4}, {-24, 216, -14, 4, 0}, {44, 214, 78, 3, 2}, {116, 244, -10, 3, 4}};
        for (int i = 0; i < small.length; i++) {
            int[] r = small[i];
            for (int t = 0; t < 2; t++) {
                Brush b = brush(t);
                islet(b, r[0], r[1], r[2], r[3], Theme.values()[r[4]], 820 + i);
            }
        }
    }

    /** Остров-осколок на оси карты: рисуется прямо в мире. */
    private void rock(int cx, int y, int cz, double r, int hill, Theme t, int salt) {
        Noise n = new Noise(salt);
        int m = (int) r + 5;
        for (int dz = -m; dz <= m; dz++) for (int dx = -m; dx < m; dx++) {
            double d = r - Math.hypot(dx + 0.5, dz) + n.fbm(dx / 6.0, dz / 6.0, 2) * r * 0.32;
            if (d <= 0) continue;
            int up = y + (d > 3 ? (int) Math.round(hill * n.at(dx / 5.0 + 9, dz / 5.0)) : 0) - (d < 1 ? 1 : 0), down = y - (int) Math.round(3 + 2.1 * Math.pow(d, 0.95) * (0.9 + 0.5 * n.at(dx / 4.0, dz / 4.0)) + hash(dx, 1, dz, salt) * 2);
            for (int k = down; k <= up; k++) v.set(cx + dx, k, cz + dz, k == up ? t.top(n.at(dx / 7.0, dz / 7.0 + 5), n.at(dx / 5.0 + 3, dz / 5.0), dx, dz) : k >= up - 2 && k > down ? t.soil.at(dx, k, dz) : t.rock(cx + dx, k, cz + dz, rough.at(dx / 5.0 + k * 0.31, dz / 5.0 - k * 0.23)));
            if (d > 1.5 && up == y && hash(dx, 2, dz, salt) < 0.35) v.fill(cx + dx, up + 1, cz + dz, hash(dx, 3, dz, salt) < 0.3 ? FLOWERS.at(dx, 4, dz) : "short_grass");
        }
    }

    /** Маленький парящий камень с одним деревом. */
    private void islet(Brush b, int cx, int y, int cz, double r, Theme t, int salt) {
        Noise n = new Noise(salt);
        int m = (int) r + 3;
        for (int dz = -m; dz <= m; dz++) for (int dx = -m; dx <= m; dx++) {
            double d = r - Math.hypot(dx, dz) + n.at(dx / 3.0, dz / 3.0) * 1.3;
            if (d <= 0) continue;
            int down = y - (int) Math.round(1.5 + 1.9 * d * (0.8 + 0.6 * n.at(dx / 2.6 + 7, dz / 2.6)) + hash(dx, 1, dz, salt) * 1.5);
            for (int k = down; k <= y; k++) b.set(cx + dx, k, cz + dz, k == y ? t.top(n.at(dx / 6.0, dz / 6.0), n.at(dx / 5.0 + 3, dz / 5.0), dx, dz) : k == y - 1 && k > down ? t.soil.at(dx, k, dz) : t.rock(cx + dx, k, cz + dz, n.at(dx / 4.0 + k * 0.4, dz / 4.0)));
        }
        if (r < 4) {
            if (t == Theme.SNOW) Plants.spike(b, cx + 0.5, y, cz + 0.5, 1.3, 6, 0, Scenery.ICE);
            else if (t != Theme.DARK) b.set(cx, y + 1, cz, t == Theme.CHERRY ? "flowering_azalea" : "azalea");
            return;
        }
        switch (t) {
            case DARK -> Plants.spike(b, cx + 0.5, y, cz + 0.5, 1.8, 11, 0.6, Scenery.BASALT);
            case CHERRY -> Plants.cherry(b, cx, y + 1, cz, salt);
            case SNOW -> Plants.spruce(b, cx, y + 1, cz, salt);
            case AUTUMN -> Plants.maple(b, cx, y + 1, cz, salt);
            case CASTLE -> Plants.oak(b, cx, y + 1, cz, salt);
        }
    }

    /** Мировое древо. */
    private void tree(int x, int y, int z) {
        double cx = x, cz = z;
        String bark = "dark_oak_wood";
        for (int i = 0; i < 9; i++) { // корни
            double a = i * Math.PI * 2 / 9 + 0.2, len = 8 + hash(i, 1, 0, 811) * 4;
            Plants.limb(v, cx + Math.cos(a) * 2, y + 5, cz + Math.sin(a) * 2, cx + Math.cos(a) * len, y - 0.5, cz + Math.sin(a) * len, 1.7, 0.6, bark);
        }
        Plants.limb(v, cx, y - 2, cz, cx + 1.5, y + 14, cz + 0.5, 4.6, 3.2, bark);
        Plants.limb(v, cx + 1.5, y + 14, cz + 0.5, cx - 1, y + 30, cz - 0.5, 3.2, 2, bark);
        Plants.limb(v, cx - 1, y + 30, cz - 0.5, cx, y + 42, cz, 2, 0.8, bark);
        for (int i = 0; i < 13; i++) {
            double a = i * 2.4, t = i / 12.0, h = 18 + t * 20, len = 14 - t * 7 + hash(i, 2, 0, 811) * 2, ex = cx + Math.cos(a) * len, ez = cz + Math.sin(a) * len, ey = y + h + 4 + hash(i, 3, 0, 811) * 3;
            Plants.limb(v, cx, y + h - 4, cz, ex, ey, ez, 1.3, 0.6, bark);
            Plants.ball(v, ex, ey + 1.5, ez, 6 - t * 1.3, 3.6, Plants.CROWN, 830 + i);
            Plants.ball(v, cx + Math.cos(a) * len * 0.55, ey + 2, cz + Math.sin(a) * len * 0.55, 4.6, 3, Plants.CROWN, 850 + i);
            for (int k = 0; k < 3; k++) { // фонари на цепях
                int lx = (int) Math.floor(ex + (hash(i, 4, k, 811) - 0.5) * 7), lz = (int) Math.floor(ez + (hash(i, 5, k, 811) - 0.5) * 7), ly = (int) ey;
                while (ly > y + 8 && !v.get(lx, ly, lz).equals("air")) ly--;
                if (v.get(lx, ly + 1, lz).equals("air")) continue;
                int n = 1 + (int) (hash(i, 6, k, 811) * 4);
                for (int j = 0; j < n; j++) v.fill(lx, ly - j, lz, "iron_chain[axis=y]");
                v.fill(lx, ly - n, lz, k == 0 ? "lantern[hanging=true]" : "pearlescent_froglight");
            }
        }
        Plants.ball(v, cx, y + 44, cz, 6.5, 4.6, Plants.CROWN, 871);
        // дупло со светом
        for (int k = 3; k <= 7; k++) for (int dx = -1; dx <= 1; dx++) if (!(k == 7 && dx != 0)) for (int dz = 2; dz <= 6; dz++) {
            if (v.get(x + dx, y + k, z + dz).equals(bark)) v.set(x + dx, y + k, z + dz, dz == 2 ? "shroomlight" : "air");
        }
    }

    /** Мост между замками и круглая площадка посередине. */
    private void plaza() {
        Mix deck = new Mix(881, "stone_bricks", 8, "polished_andesite", 3, "andesite", 1), body = new Mix(882, "stone_bricks", 6, "andesite", 2, "mossy_stone_bricks", 2);
        int from = GATE + Castle.DEEP + 1, to = AXIS * 2 - 1 - from;
        for (int x = from; x <= to; x++) for (int z = LOBBY_Z - 9; z <= LOBBY_Z + 9; z++) {
            double dx = x + 0.5 - AXIS, dz = z - LOBBY_Z, q = Math.hypot(dx, dz), t = Math.abs(dx) / (AXIS - from);
            boolean round = q < 8, way = Math.abs(dz) <= 3;
            if (!round && !way) continue;
            boolean edge = round ? q >= 7 && Math.abs(dz) > 2 : Math.abs(dz) == 3;
            v.set(x, LOBBY_Y, z, edge ? "polished_deepslate" : round && q > 5.6 ? "polished_andesite" : round && q < 2 ? "chiseled_stone_bricks" : round && ((int) Math.floor(q) & 1) == 0 ? "deepslate_tiles" : deck.at(x, 0, z));
            for (int k = 1; k <= 3; k++) v.set(x, LOBBY_Y + k, z, "air");
            if (edge) {
                boolean post = round ? Math.abs(Math.abs(Math.atan2(dz, dx)) - Math.PI / 2) < 0.08 || q >= 7 && (Math.floorMod(x * 3 + z * 5, 11) == 0) : Math.floorMod(x - from, 6) == 0 || Math.floorMod(to - x, 6) == 0;
                v.set(x, LOBBY_Y + 1, z, post ? "polished_deepslate" : "stone_brick_wall");
                if (post) v.set(x, LOBBY_Y + 2, z, "lantern");
            }
            int thick = round ? (int) Math.round(2 + (8 - q) * 1.5) : 1 + (int) Math.round(7 * Math.pow(Math.max(0, (t - 0.25) / 0.75), 2.2));
            if (way && !round) thick = Math.max(thick, 1);
            for (int k = 1; k <= thick; k++) v.set(x, LOBBY_Y - k, z, body.at(x, k, z));
        }
    }

    private static final Mix BED = new Mix(4, "sand", 4, "gravel", 3, "clay", 1, "dirt", 1);
    private static final Mix FLOWERS = new Mix(5, "poppy", 3, "dandelion", 3, "oxeye_daisy", 3, "cornflower", 3, "azure_bluet", 2, "allium", 2, "lily_of_the_valley", 1, "red_tulip", 1, "pink_tulip", 1);

    /** Деревья своего вида на каждом острове, не ближе, чем позволяют дорога и клетки. */
    private void woods(Brush b) {
        for (int i = 0; i < 900; i++) {
            int x = X0 + (int) (hash(i, 1, 0, 601) * w), z = Z0 + (int) (hash(i, 2, 0, 601) * D), c = cell(x, z);
            if (!open(x, z, 3.4)) continue;
            Theme t = ISLES[isle[c] - 1].theme;
            if (t == Theme.DARK) continue;
            int y = top[c] + 1;
            double k = hash(i, 3, 0, 601);
            switch (t) {
                case CHERRY -> Plants.cherry(b, x, y, z, i);
                case SNOW -> Plants.spruce(b, x, y, z, i);
                case AUTUMN -> Plants.maple(b, x, y, z, i);
                default -> {
                    if (k < 0.3) Plants.birch(b, x, y, z, i);
                    else Plants.oak(b, x, y, z, i);
                }
            }
            use(x, z, t == Theme.SNOW ? 3.6 : 4.8);
        }
    }

    /** Фонари вдоль дороги через каждые полтора десятка блоков, попеременно с двух сторон. */
    private void lamps(Scenery s) {
        for (double at = 6, side = 1; at < track.length - 4; at += 1) {
            boolean bridge = false;
            for (Span q : SPANS) bridge |= at > q.from - 2 && at < q.to + 2;
            if (bridge) continue;
            double[] p = track.smooth(at, side * 4.9);
            int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]), c = cell(x, z);
            if (isle[c] == 0 || gap[c] < 1.2 || far[c] < CURB + 0.6) continue;
            s.lamp(ISLES[isle[c] - 1].theme, x, top[c], z, p[2] > 0.3 ? 1 : -1);
            side = -side;
            at += 8;
        }
    }

    /** Трава, цветы и лепестки. */
    private void meadow(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (isle[c] == 0 || far[c] < CURB + 0.3 || gap[c] < 0.4) continue;
            int y = top[c] + 1;
            String g = Blocks.name(b.get(x, y - 1, z));
            double q = hash(x, 0, z, 611), f = patch.at(x / 7.0 + 9, z / 7.0 - 4);
            boolean soil = g.equals("grass_block") || g.equals("moss_block") || g.equals("podzol");
            switch (ISLES[isle[c] - 1].theme) {
                case DARK -> {
                    if (g.equals("crimson_nylium") && q < 0.45) b.fill(x, y, z, q < 0.08 ? "crimson_fungus" : "crimson_roots");
                }
                case CHERRY -> {
                    if (!soil) break;
                    if (Math.hypot(x - 74, z - 38) < 10 && q < 0.7 || f > 0.2 && q < 0.4) b.fill(x, y, z, "pink_petals[flower_amount=" + (2 + (int) (hash(x, 1, z, 612) * 3)) + ",facing=" + (q * 97 % 1 < 0.5 ? "north" : "east") + "]");
                    else if (q < 0.22) b.fill(x, y, z, "short_grass");
                    else if (q > 0.985) b.fill(x, y, z, "flowering_azalea");
                    else if (q > 0.965) b.fill(x, y, z, "pink_tulip");
                }
                case AUTUMN -> {
                    if (!soil && !g.equals("coarse_dirt")) break;
                    if (f > -0.1 && q < 0.42) b.fill(x, y, z, "leaf_litter[segment_amount=" + (2 + (int) (hash(x, 1, z, 612) * 3)) + ",facing=" + (q * 97 % 1 < 0.5 ? "north" : "west") + "]");
                    else if (q < 0.2 && soil) b.fill(x, y, z, q < 0.03 ? "fern" : "short_grass");
                    else if (q > 0.988) b.fill(x, y, z, "pumpkin");
                    else if (q > 0.975 && soil) b.fill(x, y, z, "sweet_berry_bush[age=3]");
                }
                case CASTLE -> {
                    if (!soil) break;
                    if (f > 0.05 && q < 0.34) b.fill(x, y, z, FLOWERS.pick((hash(x / 5, 1, z / 5, 613) + hash(x, 2, z, 613) * 0.35) % 1));
                    else if (q < 0.3) b.fill(x, y, z, "short_grass");
                    else if (q > 0.985) b.fill(x, y, z, "flowering_azalea");
                }
                default -> { }
            }
        }
    }

    /** Снег ложится сверху на всё, что стоит на снежном острове, кроме дороги. */
    private void snow(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (isle[c] == 0 || ISLES[isle[c] - 1].theme != Theme.SNOW || far[c] < CURB + 0.2 || gap[c] < 0.4) continue;
            for (int y = top[c] + 26; y >= top[c]; y--) {
                String k = Blocks.name(b.get(x, y, z));
                if (k.equals("air")) continue;
                if (k.endsWith("_leaves") || k.equals("snow_block") && hash(x, 1, z, 621) < 0.5) b.fill(x, y + 1, z, "snow[layers=" + (1 + (int) (hash(x, 2, z, 621) * 3)) + "]");
                break;
            }
        }
    }

    /** Над дорогой и клетками не должно висеть ни веток, ни камней. */
    private void clear(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (spotAt[c] > 0) for (int y = 1; y <= 20; y++) b.set(x, spotY(spotAt[c] - 1) + y, z, "air");
            else if (far[c] < CURB && along[c] > 4 && along[c] < track.length - 1) {
                boolean bridge = false;
                for (Span q : SPANS) bridge |= along[c] > q.from - 1 && along[c] < q.to + 1;
                if (!bridge && isle[c] > 0) for (int y = 1; y <= 14; y++) b.set(x, ISLES[isle[c] - 1].level + y, z, "air");
            }
        }
    }

    private void land(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (isle[c] == 0) continue;
            Theme q = ISLES[isle[c] - 1].theme;
            double a = patch.fbm(x / 8.0, z / 8.0, 2), n = patch.at(x / 6.0 + 90, z / 6.0);
            for (int y = low[c]; y <= top[c]; y++) {
                int depth = top[c] - y;
                b.set(x, y, z, depth == 0 ? q.top(a, n, x, z) : depth <= 2 && y > low[c] + 1 ? q.soil.at(x, y, z) : q.rock(x, y, z, rough.at(x / 5.0 + y * 0.31, z / 5.0 - y * 0.23)));
            }
        }
    }

    // ---------- дорога и клетки ----------

    private void pave(Brush b) {
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            if (far[c] >= CURB || isle[c] == 0 || along[c] <= 0.1) continue;
            Isle q = ISLES[isle[c] - 1];
            boolean bridge = false;
            for (Span s : SPANS) bridge |= along[c] > s.from && along[c] < s.to;
            if (bridge) continue;
            b.set(x, q.level, z, (far[c] < ROAD ? q.theme.road : q.theme.curb).at(x, 0, z));
        }
    }

    /** Из чего сделан мост: настил, край, перила, опоры, фонарь. arch: каменная арка снизу. */
    private record Style(Mix deck, String slab, String edge, String rail, String post, String cap, Mix body, boolean arch) {}

    private static final Style[] STYLES = {
        new Style(new Mix(701, "polished_blackstone_bricks", 8, "cracked_polished_blackstone_bricks", 3), "polished_blackstone_brick_slab", "polished_blackstone", "polished_blackstone_brick_wall", "chiseled_polished_blackstone", "soul_lantern",
            new Mix(702, "polished_blackstone_bricks", 5, "blackstone", 4, "basalt", 1), true),
        new Style(new Mix(703, "mangrove_planks", 1), "mangrove_slab", "red_terracotta", "mangrove_fence", "stripped_mangrove_log", "lantern", new Mix(704, "mangrove_log", 1), false),
        new Style(new Mix(705, "spruce_planks", 5, "stripped_spruce_log[axis=x]", 1), "spruce_slab", "spruce_log[axis=z]", "spruce_fence", "stripped_spruce_log", "lantern", new Mix(706, "spruce_log", 1), false),
        new Style(new Mix(707, "stone_bricks", 8, "polished_andesite", 3, "cracked_stone_bricks", 1), "stone_brick_slab", "polished_andesite", "stone_brick_wall", "polished_deepslate", "lantern", new Mix(708, "stone_bricks", 6, "andesite", 2, "mossy_stone_bricks", 2), true),
    };

    private void bridge(Brush b, int number, String color) {
        Span q = SPANS[number];
        Style m = STYLES[number];
        double len = q.to - q.from;
        for (int z = Z0; z < Z0 + D; z++) for (int x = X0; x < AXIS; x++) {
            int c = cell(x, z);
            double s = along[c], d = far[c];
            if (d >= CURB + 0.3 || s < q.from - 0.6 || s > q.to + 0.6) continue;
            double y = roadY(Math.max(q.from + 1e-3, Math.min(q.to - 1e-3, s))), t = Math.max(0, Math.min(1, (s - q.from) / len));
            int full = (int) Math.floor(y + 0.25);
            boolean half = y - full >= 0.25, edge = d >= ROAD + 0.1;
            for (int k = 1; k <= 3; k++) b.set(x, full + k, z, "air");
            if (edge) {
                int up = half ? full + 1 : full;
                b.set(x, up, z, m.edge);
                b.set(x, up - 1, z, m.edge);
                b.set(x, up + 1, z, m.rail);
            } else {
                b.set(x, full, z, m.deck.at(x, 0, z));
                if (half) b.set(x, full + 1, z, m.slab);
            }
            if (m.arch) { // арка: у берегов толстая, в середине тонкая
                int thick = 1 + (int) Math.round(8 * Math.pow(Math.abs(t - 0.5) * 2, 2.4));
                for (int k = 1; k <= thick; k++) b.set(x, full - k, z, m.body.at(x, full - k, z));
            } else if (d < 0.8 || d > 1.9 && d < ROAD + 0.1) b.set(x, full - 1, z, Blocks.name(m.body.at(x, 0, z)) + "[axis=" + (Math.abs(track.at(s)[2]) > 0.7 ? "x" : "z") + "]");
        }
        // столбы с фонарями: по краям и через каждые пять блоков, у берегов повыше и со знаменем
        int n = (int) Math.round(len / 5);
        for (int i = 0; i <= n; i++) for (int side = -1; side <= 1; side += 2) {
            double at = q.from + 0.3 + (len - 0.6) * i / n;
            double out = 3;
            double[] p = track.smooth(at, side * out);
            while (far[cell((int) Math.floor(p[0]), (int) Math.floor(p[1]))] < ROAD + 0.4) p = track.smooth(at, side * (out += 0.2));
            int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[1]), y = (int) Math.floor(roadY(Math.max(q.from + 1e-3, Math.min(q.to - 1e-3, at))) + 0.25);
            boolean end = i == 0 || i == n;
            int tall = end ? 5 : 2;
            for (int k = -1; k <= tall; k++) b.set(x, y + k, z, m.post);
            b.set(x, y + tall + 1, z, m.cap);
            if (!m.arch) for (int k = 2; k <= (end ? 9 : 3); k++) b.fill(x, y - k, z, m.body.at(x, k, z));
            if (end && number == SPANS.length - 1) {
                b.set(x, y + tall + 1, z, "polished_deepslate_slab");
                b.fill(x, y + 4, z + (p[3] >= 0 ? side : -side), color + "_wall_banner[facing=" + ((p[3] >= 0 ? side : -side) > 0 ? "south" : "north") + "]");
            }
        }
    }

    /** Площадка под башню. */
    private void pad(Brush b, Track.Spot s, int y) {
        int n = s.size();
        for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) {
            boolean corner = (x == 0 || x == n - 1) && (z == 0 || z == n - 1), mid = x == n / 2 && z == n / 2, ring = x == 0 || z == 0 || x == n - 1 || z == n - 1;
            b.set(s.x() + x, y, s.y() + z, corner ? "polished_deepslate" : mid ? "chiseled_stone_bricks" : ring ? "polished_andesite" : "stone_bricks");
        }
    }
}
