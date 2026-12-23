package td.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Геометрия одной дороги: ломаная с шириной и клетки под башни вокруг неё.
 * Координаты в блоках. Вторая дорога на карте такая же, только отражена.
 */
public final class Track {
    /** Клетка под башню: угол и сторона. */
    public record Spot(int x, int y, int size) {
        public double cx() { return x + size / 2.0; }
        public double cy() { return y + size / 2.0; }
    }

    private record Seg(double x, double y, double dx, double dy, double from, double length) {}

    public final String id, title;
    public final int width, height, road;
    public final double[][] points;
    public final List<Spot> spots;
    /** Длина дороги и число точек с шагом полблока. */
    public final double length;
    public final int n;
    public final float[] px, py;
    private final List<Seg> segs = new ArrayList<>();
    private final Map<Long, byte[]> reach = new ConcurrentHashMap<>();

    public Track(String id, String title, int width, int height, int road, double[][] points, List<Spot> spots) {
        this.id = id;
        this.title = title;
        this.width = width;
        this.height = height;
        this.road = road;
        this.points = points;
        this.spots = List.copyOf(spots);
        double len = 0;
        for (int i = 0; i < points.length - 1; i++) {
            double dx = points[i + 1][0] - points[i][0], dy = points[i + 1][1] - points[i][1], l = Math.hypot(dx, dy);
            segs.add(new Seg(points[i][0], points[i][1], dx / l, dy / l, len, l));
            len += l;
        }
        length = len;
        n = (int) Math.round(len * 2) + 1;
        px = new float[n];
        py = new float[n];
        for (int i = 0; i < n; i++) {
            double[] p = at(i / 2.0);
            px[i] = (float) p[0];
            py[i] = (float) p[1];
        }
    }

    /** Точка на осевой линии: x, y, направление dx, dy. */
    public double[] at(double s) {
        Seg g = segs.get(0);
        for (Seg q : segs) {
            if (s >= q.from) g = q;
            else break;
        }
        double d = s - g.from;
        return new double[] {g.x + g.dx * d, g.y + g.dy * d, g.dx, g.dy};
    }

    /** Точка со скруглёнными поворотами и сдвигом side поперёк дороги: по ней ходят мобы. */
    public double[] smooth(double s, double side) {
        double[] p = at(Math.max(-3, s - 1.6)), q = at(Math.min(length + 0.1, s + 1.6));
        double dx = q[0] - p[0], dy = q[1] - p[1], h = Math.hypot(dx, dy);
        if (h == 0) h = 1;
        dx /= h;
        dy /= h;
        return new double[] {(p[0] + q[0]) / 2 - dy * side, (p[1] + q[1]) / 2 + dx * side, dx, dy};
    }

    /** Ближайшее место дороги к точке: {сколько блоков от начала, расстояние}. Нужно для зелий. */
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

    public static final Track VALLEY = valley();

    private static Track valley() {
        List<Spot> s = new ArrayList<>();
        row(s, 4, 37, 0);
        row(s, 2, 38, 7);
        for (int x : new int[] {2, 18, 34}) s.add(new Spot(x, 10, 5));
        for (int x : new int[] {8, 11, 14, 24, 27, 30}) s.add(new Spot(x, 12, 3));
        row(s, 8, 44, 19);
        for (int x : new int[] {9, 25}) s.add(new Spot(x, 22, 5));
        for (int x : new int[] {15, 18, 21, 31, 34}) s.add(new Spot(x, 24, 3));
        row(s, 8, 35, 31);
        for (int y : new int[] {3, 6, 9, 12, 15}) s.add(new Spot(45, y, 3));
        for (int y : new int[] {16, 19, 22, 25, 28}) s.add(new Spot(0, y, 3));
        return new Track("valley", "Долина", 48, 34, 4, new double[][] {{1, 5}, {43, 5}, {43, 17}, {5, 17}, {5, 29}, {39, 29}}, s);
    }

    private static void row(List<Spot> s, int from, int to, int y) {
        for (int x = from; x <= to; x += 3) s.add(new Spot(x, y, 3));
    }
}
