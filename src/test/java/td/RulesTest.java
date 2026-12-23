package td;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import td.core.Game;
import td.core.Mob;
import td.core.Rules;
import td.core.Tower;
import td.core.Track;

class RulesTest {
    private static Game game(Rules.Pricing pricing, Rules.Arma arma, int size, int level, int seed, boolean bots) {
        Game.Options o = new Game.Options();
        o.pricing = pricing;
        o.arma = arma;
        o.seed = seed;
        for (int t = 0; t < 2; t++) for (int i = 0; i < size; i++) o.seats.add(new Game.Seat(t, bots, level, "Игрок " + t + i));
        return new Game(o);
    }

    private static int spot(int x, int y) {
        for (int i = 0; i < Track.VALLEY.spots.size(); i++) if (Track.VALLEY.spots.get(i).x() == x && Track.VALLEY.spots.get(i).y() == y) return i;
        throw new IllegalArgumentException("Нет клетки " + x + " " + y);
    }

    /** Башни {вид, x, y, уровень} против волны: сколько прочности осталось у замка. */
    private static double defend(Object[][] towers, Mob mob, int n) {
        Game g = game(Rules.Pricing.NORMAL, Rules.Arma.BOLT, 1, 0, 5, false);
        Game.Gamer me = g.players.get(0), foe = g.players.get(1);
        me.coins = foe.coins = foe.exp = 1e6;
        for (Object[] t : towers) {
            int at = spot((int) t[1], (int) t[2]);
            assertNull(g.build(me, at, (Tower) t[0]));
            for (int l = 1; l < (int) t[3]; l++) assertNull(g.upgrade(me, g.teams[0].at(at).id, 0));
        }
        g.ready();
        while (foe.level(mob) < 1) g.unlock(foe, mob);
        assertNull(g.send(foe, new ArrayList<>(Collections.nCopies(n, mob))));
        for (int i = 0; i < 20 * 400 && g.phase != Game.Phase.END; i++) {
            g.tick();
            if (i > 200 && g.teams[0].mobs.isEmpty()) break;
        }
        return g.teams[0].hp;
    }

    @Test
    void starterTowersFromGuideHoldFirstWave() {
        Object[][][] sets = {
            {{Tower.MAGE, 13, 0, 3}},
            {{Tower.MAGE, 13, 0, 2}, {Tower.QUAKE, 4, 0, 1}},
            {{Tower.ARTILLERY, 13, 0, 2}, {Tower.QUAKE, 4, 0, 1}},
            {{Tower.ARTILLERY, 13, 0, 2}, {Tower.ARTILLERY, 16, 0, 1}},
            {{Tower.QUAKE, 4, 0, 1}, {Tower.ICE, 16, 0, 2}},
        };
        for (Object[][] s : sets) assertTrue(defend(s, Mob.ZOMBIE, 12) > 990, "12 зомби прошли мимо " + s[0][0]);
        assertTrue(defend(new Object[0][], Mob.SKELETON, 12) < 500, "12 скелетов должны громить пустую оборону");
    }

    @Test
    void botsFinishEveryKindOfMatch() {
        int n = 0;
        for (Rules.Pricing p : Rules.Pricing.values()) for (Rules.Arma a : List.of(Rules.Arma.BOLT, Rules.Arma.BOSS, Rules.Arma.HORDE)) {
            Game g = game(p, a, 1 + n % 3, n % 3, 100 + n++, true);
            while (g.phase != Game.Phase.END) {
                g.tick();
                g.events.clear();
                assertTrue(g.t < 20 * 60 * 60, "Матч не кончается");
            }
            System.out.printf("%s, %s, %d на %d: победили %d на %d-й минуте%n", p.title, a.title, g.players.size() / 2, g.players.size() / 2, g.winner, g.t / 1200);
        }
    }

    @Test
    void commandsRefuseWhatRulesForbid() {
        Game g = game(Rules.Pricing.DOUBLE, Rules.Arma.BOLT, 1, 0, 7, false);
        Game.Gamer me = g.players.get(0);
        assertEquals(Game.Deny.PHASE, g.send(me, List.of(Mob.ZOMBIE)));
        assertEquals(Game.Deny.SIZE, g.build(me, spot(2, 10), Tower.ARCHER));
        assertNull(g.build(me, spot(4, 0), Tower.ARCHER));
        assertEquals(Game.Deny.BUSY, g.build(me, spot(4, 0), Tower.ARCHER));
        assertEquals(Game.Deny.COINS, g.build(me, spot(7, 0), Tower.ZEUS));
        me.coins = 1e5;
        assertNull(g.build(me, spot(10, 0), Tower.QUAKE));
        assertEquals(Game.Deny.NEAR, g.build(me, spot(13, 0), Tower.QUAKE));
        g.ready();
        assertEquals(Game.Deny.LOCKED, g.send(me, List.of(Mob.GIANT)));
        assertNull(g.send(me, List.of(Mob.ZOMBIE)));
        assertEquals(Game.Deny.COOLDOWN, g.send(me, List.of(Mob.ZOMBIE)));
        double before = me.coins;
        assertNull(g.sell(me, g.teams[0].at(spot(10, 0)).id));
        assertEquals(before + 100, me.coins);
    }
}
