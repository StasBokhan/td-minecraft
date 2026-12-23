package td;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import td.core.Tower;
import td.core.Track;
import td.map.Blocks;
import td.map.TowerModel;
import td.map.Valley;

class MapTest {
    private final Valley map = Valley.build();
    private static final int G = Valley.GROUND;

    @Test
    void roadIsFlatAndClear() {
        for (int team = 0; team < 2; team++) for (double s = 0; s <= map.track.length - 1; s += 0.5) for (double q = -1.5; q <= 1.5; q += 0.5) {
            double[] p = map.track.smooth(s, q);
            int x = (int) Math.floor(Valley.worldX(team, p[0])), z = (int) Math.floor(p[1]);
            assertNotEquals("air", map.v.get(x, G, z), "Дыра в дороге " + team + " на " + s);
            for (int y = 1; y <= 3; y++) assertEquals("air", map.v.get(x, G + y, z), "Дорогу " + team + " перегородили на " + s);
        }
    }

    @Test
    void everySpotIsFreeOnBothSides() {
        for (int team = 0; team < 2; team++) for (int i = 0; i < map.track.spots.size(); i++) {
            Track.Spot s = map.track.spots.get(i);
            int[] c = Valley.corner(team, s);
            for (int z = 0; z < s.size(); z++) for (int x = 0; x < s.size(); x++) {
                assertEquals(i, map.spotAt(team, c[0] + x, c[1] + z));
                for (int y = 1; y < 20; y++) assertEquals("air", map.v.get(c[0] + x, G + y, c[1] + z), "Клетка " + i + " команды " + team + " занята");
            }
        }
    }

    @Test
    void mirrorKeepsRoadsIdentical() {
        for (int z = 0; z < 34; z++) for (int x = 0; x < 38; x++) {
            boolean road = Blocks.name(map.v.get(x, G + 1, z)).equals("air"), other = Blocks.name(map.v.get(Valley.AXIS * 2 - 1 - x, G + 1, z)).equals("air");
            if (map.spotAt(0, x, z) >= 0) assertEquals(road, other);
        }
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
