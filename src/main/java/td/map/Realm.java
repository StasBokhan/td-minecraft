package td.map;

import java.util.Arrays;
import td.core.Track;

/**
 * Карта: две одинаковые половины, вторая отражена относительно оси axis.
 * Дорога первой команды лежит в мире как есть: x дороги = X мира, y дороги = Z мира.
 * Здесь всё общее: перевод координат, расстояния до дороги и клеток, полотно. Пейзаж рисуют наследники.
 */
public abstract class Realm {
    /** Точка и направление взгляда. Для точек половины x задан на стороне первой команды. */
    public record Point(double x, double y, double z, double yaw, double pitch) {}

    /** Столбик блоков за краем куба: снизу вверх включительно. */
    public interface Column {
        void fill(int from, int to, String block);
    }

    /** Полуширина полотна и полотна вместе с бордюром. */
    static final double ROAD = 2.5, CURB = 3.6;

    /** Имя мира, название, описание и предмет для меню. */
    public final String id, title, about, icon;
    public final Track track;
    public final Voxels v;
    public final int axis;
    /** Начало матча над своим замком, ожидание до матча (сразу в мире), середина салюта. */
    public Point look, rest, sky;
    /** Два стража замка. */
    public Point[] guards;
    /** Ниже этой высоты игрока возвращают наверх. Границы полёта по Z и высоте. */
    public int floor, south = 170, north = -60, ceiling = 310;
    /** Время суток до Армагеддона и во время него; начинается ли тогда гроза. */
    public int time = 5200, dusk = 13200;
    public boolean storm;

    protected final int x0, z0, d, w;
    /** Для каждого столбца половины карты: расстояние до дороги, место на ней, расстояние до ближайшей клетки. */
    protected final float[] far, along, gap;
    protected final int[] spotAt;
    /** Ближайшая к столбцу клетка. */
    protected final short[] close;
    /** Занятые постройками столбцы: туда не сажаем деревья. */
    protected final boolean[] used;

    protected Realm(String id, String title, String about, String icon, Track track, int axis, int x0, int y0, int z0, int h, int d) {
        this.id = id;
        this.title = title;
        this.about = about;
        this.icon = icon;
        this.track = track;
        this.axis = axis;
        this.x0 = x0;
        this.z0 = z0;
        this.d = d;
        w = axis - x0;
        v = new Voxels(x0, y0, z0, 2 * w, h, d);
        far = new float[w * d];
        along = new float[w * d];
        gap = new float[w * d];
        spotAt = new int[w * d];
        close = new short[w * d];
        used = new boolean[w * d];
        measure();
    }

    // ---------- то, что у каждой карты своё ----------

    /** Высота верхнего блока дороги на расстоянии s от портала. */
    public abstract double roadY(double s);

    /** Верхний блок земли под клеткой. */
    public abstract int spotY(int spot);

    /** Биом: от него цвет травы, воды, неба и тумана. */
    public abstract String biome(int x, int z);

    /** Все биомы карты. */
    public abstract java.util.List<String> biomes();

    /** Что лежит за краем построенного: море, город до горизонта или ничего. */
    public void beyond(int x, int z, Column c) {}

    // ---------- перевод координат ----------

    public double worldX(int team, double x) {
        return team == 0 ? x : axis * 2 - x;
    }

    /** Чья это половина: 0 синие, 1 красные. */
    public int side(double x) {
        return x < axis ? 0 : 1;
    }

    public Brush brush(int team) {
        return team == 0 ? v : v.mirror(axis * 2);
    }

    /** Угол клетки в мире: наименьшие X и Z. */
    public int[] corner(int team, Track.Spot s) {
        return new int[] {team == 0 ? s.x() : axis * 2 - s.x() - s.size(), s.y()};
    }

    /** Клетка под столбцом мира на стороне команды, или -1. */
    public int spotAt(int team, int x, int z) {
        int i = cell(team == 0 ? x : axis * 2 - 1 - x, z);
        return i < 0 ? -1 : spotAt[i] - 1;
    }

    protected int cell(int x, int z) {
        return x < x0 || x >= axis || z < z0 || z >= z0 + d ? -1 : (z - z0) * w + x - x0;
    }

    // ---------- измерения ----------

    private void measure() {
        for (int z = z0; z < z0 + d; z++) for (int x = x0; x < axis; x++) {
            int c = cell(x, z);
            double[] q = track.nearest(x + 0.5, z + 0.5);
            far[c] = (float) q[1];
            along[c] = (float) q[0];
            double g = 1e9;
            for (int i = 0; i < track.spots.size(); i++) {
                Track.Spot s = track.spots.get(i);
                double dx = Math.max(Math.max(s.x() - x - 0.5, x + 0.5 - s.x() - s.size()), 0), dz = Math.max(Math.max(s.y() - z - 0.5, z + 0.5 - s.y() - s.size()), 0);
                double q2 = Math.hypot(dx, dz);
                if (q2 < g) {
                    g = q2;
                    close[c] = (short) i;
                }
                if (q2 == 0 && x >= s.x() && z >= s.y() && x < s.x() + s.size() && z < s.y() + s.size()) spotAt[c] = i + 1;
            }
            gap[c] = (float) g;
        }
    }

    /** Плавная земля: закреплённые столбцы держат высоту, остальные заполняют промежутки между ними без уступов. */
    protected void relax(float[] h, boolean[] fixed, int rounds) {
        for (int r = 0; r < rounds; r++) for (int i = 0; i < h.length; i++) {
            int c = (r & 1) == 0 ? i : h.length - 1 - i, x = c % w, z = c / w;
            if (fixed[c]) continue;
            float a = h[x > 0 ? c - 1 : c], b = h[x < w - 1 ? c + 1 : c], e = h[z > 0 ? c - w : c], f = h[z < d - 1 ? c + w : c];
            h[c] += 1.86f * ((a + b + e + f) / 4 - h[c]);
        }
    }

    protected void use(int x, int z, double r) {
        for (int dz = (int) -r; dz <= r; dz++) for (int dx = (int) -r; dx <= r; dx++) if (Math.hypot(dx, dz) <= r) {
            int c = cell(x + dx, z + dz);
            if (c >= 0) used[c] = true;
        }
    }

    protected void useBox(int xa, int za, int xb, int zb) {
        for (int z = za; z <= zb; z++) for (int x = xa; x <= xb; x++) {
            int c = cell(x, z);
            if (c >= 0) used[c] = true;
        }
    }

    protected void unuse() {
        Arrays.fill(used, false);
    }

    /** Далеко ли столбец от дороги и клеток. */
    protected boolean apart(int x, int z, double margin) {
        int c = cell(x, z);
        return c >= 0 && far[c] > CURB + margin && gap[c] > margin && !used[c];
    }

    /** Дом на половине карты: x, z наименьший угол, turn: куда смотрит дверь (0 юг, 1 запад, 2 север, 3 восток), y: верх земли. */
    static House house(Brush b, House.Look k, int x, int y, int z, int w, int d, int floors, int turn, int salt) {
        int dx = turn == 1 ? d - 1 : turn == 2 ? w - 1 : 0, dz = turn == 2 ? d - 1 : turn == 3 ? w - 1 : 0;
        return new House(b.shift(x + dx, y, z + dz).spin(turn), k, w, d, floors, salt);
    }

    // ---------- полотно ----------

    /** Дорога со склонами: половинки ступеней закрывают плиты. slab: плита полотна и бордюра. */
    protected void pave(Brush b, Mix road, Mix curb, String slab, String edge) {
        for (int z = z0; z < z0 + d; z++) for (int x = x0; x < axis; x++) {
            int c = cell(x, z);
            if (far[c] >= CURB || along[c] <= 0.1) continue;
            double y = roadY(along[c]);
            int full = (int) Math.floor(y + 0.25);
            boolean lane = far[c] < ROAD;
            for (int k = 1; k <= 4; k++) b.set(x, full + k, z, "air");
            b.set(x, full, z, (lane ? road : curb).at(x, 0, z));
            if (y - full >= 0.25) b.set(x, full + 1, z, lane ? slab : edge);
        }
    }

    /** Площадка под башню. */
    protected void pad(Brush b, Track.Spot s, int y, String corner, String mid, String ring, String in) {
        int n = s.size();
        for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) {
            boolean c = (x == 0 || x == n - 1) && (z == 0 || z == n - 1), m = x == n / 2 && z == n / 2, r = x == 0 || z == 0 || x == n - 1 || z == n - 1;
            b.set(s.x() + x, y, s.y() + z, c ? corner : m ? mid : r ? ring : in);
        }
    }

    /** Над клетками и дорогой не висит ничего: ни веток, ни крыш. */
    protected void clear(Brush b, int overSpot, int overRoad) {
        for (int z = z0; z < z0 + d; z++) for (int x = x0; x < axis; x++) {
            int c = cell(x, z);
            if (spotAt[c] > 0) for (int y = 1; y <= overSpot; y++) b.set(x, spotY(spotAt[c] - 1) + y, z, "air");
            else if (far[c] < CURB && along[c] > 4 && along[c] < track.length - 1) {
                double r = roadY(along[c]);
                int full = (int) Math.floor(r + 0.25), from = r - full >= 0.25 ? 2 : 1;
                for (int y = from; y <= overRoad; y++) b.set(x, full + y, z, "air");
            }
        }
    }
}
