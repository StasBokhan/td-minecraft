package td;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import td.core.Tower;
import td.core.Track;
import td.map.Blocks;
import td.map.Maps;
import td.map.Realm;
import td.map.TowerModel;

class MapTest {
    private static final List<Realm> MAPS = Maps.ALL.stream().map(Supplier::get).toList();

    /** Блоки, сквозь которые ходят. */
    private static boolean soft(String b) {
        return b.equals("air") || b.contains("banner") || b.contains("vine") || b.contains("snow[") || b.contains("carpet") || b.startsWith("light[");
    }

    /** Мобы идут по твёрдой дороге шириной не меньше пяти блоков, над головой свободно. */
    @Test
    void roadIsWideAndClear() {
        for (Realm map : MAPS) checkRoadIsWideAndClear(map);
    }

    private static void checkRoadIsWideAndClear(Realm map) {
        double before = map.roadY(0);
        for (double s = 0; s <= map.track.length; s += 0.5) {
            double y = map.roadY(s);
            assertTrue(Math.abs(y - before) < 0.45, map.title + ": ступенька на дороге на " + s);
            before = y;
            for (int team = 0; team < 2; team++) for (double q = -1.9; q <= 1.9; q += 0.38) {
                double[] p = map.track.smooth(s, q);
                int x = (int) Math.floor(map.worldX(team, p[0])), z = (int) Math.floor(p[1]), k = (int) Math.floor(y) + 4;
                while (k > y - 3 && soft(map.v.get(x, k, z))) k--;
                double floor = k + (map.v.get(x, k, z).endsWith("_slab") ? 0.5 : 1);
                assertTrue(Math.abs(floor - y - 1) < 0.8, map.title + ": дорога " + team + " на " + s + ": под ногами " + map.v.get(x, k, z) + " на высоте " + floor + ", а нужно " + (y + 1));
            }
        }
    }

    @Test
    void everySpotIsFreeOnBothSides() {
        for (Realm map : MAPS) checkEverySpotIsFreeOnBothSides(map);
    }

    private static void checkEverySpotIsFreeOnBothSides(Realm map) {
        for (int team = 0; team < 2; team++) for (int i = 0; i < map.track.spots.size(); i++) {
            Track.Spot s = map.track.spots.get(i);
            int[] c = map.corner(team, s);
            for (int z = 0; z < s.size(); z++) for (int x = 0; x < s.size(); x++) {
                assertEquals(i, map.spotAt(team, c[0] + x, c[1] + z));
                assertNotEquals("air", map.v.get(c[0] + x, map.spotY(i), c[1] + z), map.title + ": клетка " + i + " висит в воздухе");
                for (int y = 1; y < 20; y++) assertEquals("air", map.v.get(c[0] + x, map.spotY(i) + y, c[1] + z), map.title + ": клетка " + i + " команды " + team + " занята");
            }
        }
    }

    /** Между башнями остаётся проход, и ни одна не стоит на дороге. */
    @Test
    void spotsKeepDistance() {
        for (Realm map : MAPS) checkSpotsKeepDistance(map);
    }

    private static void checkSpotsKeepDistance(Realm map) {
        for (int i = 0; i < map.track.spots.size(); i++) {
            Track.Spot a = map.track.spots.get(i);
            for (int j = 0; j < i; j++) {
                Track.Spot b = map.track.spots.get(j);
                int dx = Math.max(a.x() - b.x() - b.size(), b.x() - a.x() - a.size()), dy = Math.max(a.y() - b.y() - b.size(), b.y() - a.y() - a.size());
                assertTrue(Math.max(dx, dy) >= 3, map.title + ": клетки " + i + " и " + j + " стоят вплотную");
            }
            assertTrue(map.track.nearest(a.cx(), a.cy())[1] - a.size() / 2.0 > map.track.road / 2.0 + 0.5, map.title + ": клетка " + i + " залезла на дорогу");
        }
    }

    @Test
    void sidesAreMirrored() {
        for (Realm map : MAPS) checkSidesAreMirrored(map);
    }

    private static void checkSidesAreMirrored(Realm map) {
        for (int z = map.v.z0; z < map.v.z0 + map.v.d; z += 3) for (int x = map.v.x0; x < map.axis - 30; x += 3) for (int y = map.v.y0; y < map.v.y0 + map.v.h; y += 3) {
            String a = Blocks.mirror(map.v.get(x, y, z)).replace("blue", "#").replace("red", "#"), b = Blocks.mirror(Blocks.mirror(map.v.get(map.axis * 2 - 1 - x, y, z))).replace("blue", "#").replace("red", "#");
            if (a.endsWith("_concrete") && b.endsWith("_concrete") || a.endsWith("coral_block") && b.endsWith("coral_block")) continue; // буквы на вывесках не отражаются, а кораллы у дворца цвета команды
            assertEquals(a, b, map.title + ": стороны разные в " + x + " " + y + " " + z);
        }
    }

    /** Карты отличаются видом, а не правилами: длина дороги и число клеток у всех почти одинаковые. */
    @Test
    void mapsAreEquallyHard() {
        for (Realm map : MAPS) {
            long big = map.track.spots.stream().filter(q -> q.size() == 5).count();
            assertTrue(Math.abs(map.track.length - 319) < 5, map.title + ": длина дороги " + map.track.length);
            assertTrue(Math.abs(map.track.spots.size() - 60) <= 2 && big == 14, map.title + ": клеток " + map.track.spots.size() + ", больших " + big);
            for (int i = 0; i < map.track.spots.size(); i++) {
                Track.Spot q = map.track.spots.get(i);
                assertTrue(Math.abs(map.spotY(i) - map.roadY(map.track.nearest(q.cx(), q.cy())[0])) <= 2, map.title + ": клетка " + i + " не вровень с дорогой");
            }
        }
    }

    @Test
    void blocksTurn() {
        assertEquals("oak_stairs[facing=west,shape=outer_right]", Blocks.mirror("oak_stairs[facing=east,shape=outer_left]"));
        assertEquals("oak_stairs[facing=south]", Blocks.turn("oak_stairs[facing=east]"));
    }

    @Test
    void everyTowerHasLook() {
        for (Tower k : Tower.values()) for (int path = k.path == null ? 0 : 1; path <= (k.path == null ? 0 : 2); path++) for (int lv = 1; lv <= k.maxLevel(); lv++) {
            TowerModel m = TowerModel.of(k, lv, lv > k.base.length ? path : 0, "blue");
            int top = 0;
            for (int y = 0; y < 20; y++) for (int z = 0; z < k.size; z++) for (int x = 0; x < k.size; x++) if (!m.stamp.v.get(x, y, z).equals("air")) top = y;
            assertTrue(top >= 2 && top < 18, k + " " + lv + " высотой " + top);
            assertTrue(!m.parts.isEmpty() || !m.guards.isEmpty(), k + " " + lv + " без движения");
        }
    }
}
