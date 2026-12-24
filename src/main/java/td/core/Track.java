package td.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Геометрия одной дороги: плавная линия с шириной и клетки под башни вокруг неё.
 * Координаты в блоках: x на восток, y на юг. Вторая дорога на карте такая же, только отражена.
 */
public final class Track {
    /** Клетка под башню: угол и сторона. */
    public record Spot(int x, int y, int size) {
        public double cx() { return x + size / 2.0; }
        public double cy() { return y + size / 2.0; }
    }

    public final String id, title;
    /** Ширина дороги, блоков. */
    public final int road;
    public final List<Spot> spots;
    /** Длина дороги и число точек с шагом полблока. */
    public final double length;
    public final int n;
    public final float[] px, py;
    /** Линия огня для клетки, радиуса и набора соседних башен: считается один раз. */
    final Map<Long, byte[]> sight = new ConcurrentHashMap<>();
    private final Map<Long, byte[]> reach = new ConcurrentHashMap<>();

    /** Дорога проходит через все точки points, повороты между ними сглаживаются. */
    public Track(String id, String title, int road, double[][] points, List<Spot> spots) {
        this.id = id;
        this.title = title;
        this.road = road;
        this.spots = List.copyOf(spots);
        List<double[]> c = curve(points);
        double[] from = new double[c.size()];
        for (int i = 1; i < from.length; i++) from[i] = from[i - 1] + Math.hypot(c.get(i)[0] - c.get(i - 1)[0], c.get(i)[1] - c.get(i - 1)[1]);
        double len = from[from.length - 1];
        n = (int) Math.round(len * 2) + 1;
        length = (n - 1) / 2.0;
        px = new float[n];
        py = new float[n];
        for (int i = 0, k = 0; i < n; i++) {
            double s = len * i / (n - 1);
            while (k < from.length - 2 && from[k + 1] < s) k++;
            double f = Math.min(1, (s - from[k]) / (from[k + 1] - from[k]));
            px[i] = (float) (c.get(k)[0] + (c.get(k + 1)[0] - c.get(k)[0]) * f);
            py[i] = (float) (c.get(k)[1] + (c.get(k + 1)[1] - c.get(k)[1]) * f);
        }
    }

    /** Кривая Катмулла и Рома через заданные точки: не выпрыгивает на поворотах и не делает петель. */
    private static List<double[]> curve(double[][] p) {
        int m = p.length;
        double[][] q = new double[m + 2][];
        System.arraycopy(p, 0, q, 1, m);
        q[0] = new double[] {2 * p[0][0] - p[1][0], 2 * p[0][1] - p[1][1]};
        q[m + 1] = new double[] {2 * p[m - 1][0] - p[m - 2][0], 2 * p[m - 1][1] - p[m - 2][1]};
        List<double[]> out = new ArrayList<>();
        for (int i = 1; i < m; i++) {
            double t1 = root(q[i - 1], q[i]), t2 = t1 + root(q[i], q[i + 1]), t3 = t2 + root(q[i + 1], q[i + 2]);
            int k = (int) Math.max(2, Math.hypot(q[i + 1][0] - q[i][0], q[i + 1][1] - q[i][1]) * 10);
            for (int j = 0; j < k; j++) {
                double t = t1 + (t2 - t1) * j / k;
                double[] a = blend(q[i - 1], q[i], 0, t1, t), b = blend(q[i], q[i + 1], t1, t2, t), c = blend(q[i + 1], q[i + 2], t2, t3, t);
                out.add(blend(blend(a, b, 0, t2, t), blend(b, c, t1, t3, t), t1, t2, t));
            }
        }
        out.add(p[m - 1]);
        return out;
    }

    private static double root(double[] a, double[] b) {
        return Math.sqrt(Math.hypot(b[0] - a[0], b[1] - a[1]));
    }

    private static double[] blend(double[] a, double[] b, double from, double to, double t) {
        double k = (t - from) / (to - from);
        return new double[] {a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k};
    }

    /** Точка на осевой линии: x, y, направление dx, dy. До начала и после конца дорога продолжается прямо. */
    public double[] at(double s) {
        double q = Math.max(0, Math.min(length, s)) * 2;
        int i = Math.min(n - 2, (int) q);
        double dx = px[i + 1] - px[i], dy = py[i + 1] - py[i], h = Math.hypot(dx, dy), f = q - i, over = s < 0 ? s : Math.max(0, s - length);
        dx /= h;
        dy /= h;
        return new double[] {px[i] + (px[i + 1] - px[i]) * f + dx * over, py[i] + (py[i + 1] - py[i]) * f + dy * over, dx, dy};
    }

    /** Точка со сдвигом side поперёк дороги: по ней ходят мобы. Направление сглажено, чтобы на поворотах никто не дёргался. */
    public double[] smooth(double s, double side) {
        double[] p = at(s - 1.2), q = at(s + 1.2);
        double dx = q[0] - p[0], dy = q[1] - p[1], h = Math.hypot(dx, dy);
        dx /= h;
        dy /= h;
        double[] c = at(s);
        return new double[] {c[0] - dy * side, c[1] + dx * side, dx, dy};
    }

    /** Ближайшее место дороги к точке: {сколько блоков от начала, расстояние}. */
    public double[] nearest(double x, double y) {
        int b = 0;
        double bd = 1e9;
        for (int i = 0; i < n; i++) {
            double ex = px[i] - x, ey = py[i] - y, d = ex * ex + ey * ey;
            if (d < bd) {
                bd = d;
                b = i;
            }
        }
        return new double[] {b / 2.0, Math.sqrt(bd)};
    }

    /** Точки дороги в круге вокруг клетки: 3 там, где башня достаёт и землю, и воздух. Считается один раз. */
    byte[] reach(int spot, double range) {
        return reach.computeIfAbsent(spot * 1000L + Math.round(range * 10), k -> {
            double x = spots.get(spot).cx(), y = spots.get(spot).cy();
            byte[] out = new byte[n];
            for (int i = 0; i < n; i++) {
                double dx = px[i] - x, dy = py[i] - y;
                if (dx * dx + dy * dy <= range * range) out[i] = 3;
            }
            return out;
        });
    }

    /** Клетки: угол и сторона, по порядку от портала к замку. */
    private static final int[][] SPOTS = {
        {8, 7, 3}, {8, 19, 3}, {14, 7, 3}, {17, 20, 5}, {20, 7, 3}, {25, 20, 3}, {26, 7, 3}, {49, 6, 3}, {55, 18, 5}, {55, 6, 3}, {61, 6, 3},
        {63, 18, 3}, {67, 6, 3}, {69, 19, 3}, {74, 5, 5}, {75, 20, 3}, {82, 9, 3}, {88, 11, 3}, {94, 16, 3}, {84, 27, 5}, {98, 22, 3}, {100, 28, 3},
        {101, 34, 3}, {89, 35, 3}, {101, 40, 3}, {99, 46, 3}, {85, 41, 5}, {96, 52, 3}, {81, 49, 3}, {84, 62, 5}, {78, 63, 3}, {72, 64, 3},
        {69, 50, 5}, {66, 64, 3}, {42, 65, 3}, {36, 65, 3}, {35, 50, 5}, {30, 64, 3}, {29, 52, 3}, {23, 52, 3}, {17, 53, 3}, {20, 66, 5},
        {11, 56, 3}, {2, 60, 5}, {14, 70, 3}, {12, 88, 3}, {2, 99, 5}, {10, 104, 3}, {18, 94, 3}, {16, 107, 3}, {22, 109, 3}, {26, 94, 5},
        {28, 109, 3}, {56, 97, 3}, {58, 111, 5}, {66, 110, 3}, {67, 94, 5}, {72, 109, 3}, {75, 96, 3},
    };

    public static final Track ISLANDS = islands();

    /** Дорога шириной 5 из таблиц: точки осевой линии и клетки {угол x, угол y, сторона}. */
    public static Track of(String id, String title, double[][] line, int[][] cells) {
        List<Spot> s = new ArrayList<>();
        for (int[] q : cells) s.add(new Spot(q[0], q[1], q[2]));
        return new Track(id, title, 5, line, s);
    }

    private static Track islands() {
        List<double[]> p = new ArrayList<>(List.of(new double[][] {{3, 14.5}, {12, 14.5}, {22, 15.1}, {33, 14.5}, {48, 14.5}, {56, 13.5}, {66, 13.3}, {74, 14.5}}));
        bend(p, 74, 37, 22.5, -90, 90);
        p.addAll(List.of(new double[][] {{62, 59.5}, {47, 59.5}, {38, 60.5}, {28, 59.5}}));
        bend(p, 28, 82, 22.5, -90, -270);
        p.addAll(List.of(new double[][] {{37, 104.5}, {53, 104.5}, {63, 105.9}, {74, 103.7}, {82, 104.4}, {88, 104.5}}));
        return of("islands", "Острова", p.toArray(new double[0][]), SPOTS);
    }

    /** Поворот по дуге: центр, радиус, углы в градусах. Первая точка дуги уже есть в списке. */
    private static void bend(List<double[]> p, double x, double y, double r, double from, double to) {
        for (int i = 1; i <= 6; i++) {
            double a = Math.toRadians(from + (to - from) * i / 6);
            p.add(new double[] {x + r * Math.cos(a), y + r * Math.sin(a)});
        }
    }
}
