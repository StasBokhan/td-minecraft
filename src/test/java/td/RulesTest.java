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
        o.when = Rules.When.EARLY;
        o.seed = seed;
        for (int t = 0; t < 2; t++) for (int i = 0; i < size; i++) o.seats.add(new Game.Seat(t, bots, level, "Игрок " + t + i));
        return new Game(o);
    }

    /** Маленькие клетки подряд, начиная с дороги at: башни в гайдах ставят рядом. */
    private static int spot(int n) {
        for (int i = 0; i < Track.ISLANDS.spots.size(); i++) if (Track.ISLANDS.spots.get(i).size() == 3 && n-- == 0) return i;
        throw new IllegalArgumentException("Нет клетки");
    }

    /** Башни {вид, номер маленькой клетки, уровень} против волны: сколько прочности осталось у замка. */
    private static double defend(Object[][] towers, Mob mob, int n) {
        Game g = game(Rules.Pricing.NORMAL, Rules.Arma.BOLT, 1, 0, 5, false);
        Game.Gamer me = g.players.get(0), foe = g.players.get(1);
        me.coins = foe.coins = foe.exp = 1e6;
        for (Object[] t : towers) {
            int at = spot((int) t[1]);
            assertNull(g.build(me, at, (Tower) t[0]));
            for (int l = 1; l < (int) t[2]; l++) assertNull(g.upgrade(me, g.teams[0].at(at).id, 0));
        }
        g.ready();
        while (foe.level(mob) < 1) g.unlock(foe, mob);
        assertNull(g.send(foe, new ArrayList<>(Collections.nCopies(n, mob))));
        for (int i = 0; i < 20 * 600 && g.phase != Game.Phase.END; i++) {
            g.tick();
            if (i > 200 && g.teams[0].mobs.isEmpty()) break;
        }
        return g.teams[0].hp;
    }

    @Test
    void starterTowersFromGuideHoldFirstWave() {
        Object[][][] sets = {
            {{Tower.MAGE, 9, 3}},
            {{Tower.MAGE, 9, 2}, {Tower.QUAKE, 10, 1}},
            {{Tower.ARTILLERY, 9, 2}, {Tower.QUAKE, 10, 1}},
            {{Tower.ARTILLERY, 9, 2}, {Tower.ARTILLERY, 10, 1}},
            {{Tower.QUAKE, 9, 1}, {Tower.ICE, 10, 2}},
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
        assertEquals(Game.Deny.SIZE, g.build(me, spot(0), Tower.TURRET));
        assertNull(g.build(me, spot(0), Tower.ARCHER));
        assertEquals(Game.Deny.BUSY, g.build(me, spot(0), Tower.ARCHER));
        assertEquals(Game.Deny.COINS, g.build(me, spot(1), Tower.ZEUS));
        me.coins = 1e5;
        assertNull(g.build(me, spot(8), Tower.QUAKE));
        assertEquals(Game.Deny.NEAR, g.build(me, spot(10), Tower.QUAKE));
        g.ready();
        assertEquals(Game.Deny.LOCKED, g.send(me, List.of(Mob.GIANT)));
        assertNull(g.send(me, List.of(Mob.ZOMBIE)));
        assertEquals(Game.Deny.COOLDOWN, g.send(me, List.of(Mob.ZOMBIE)));
        double before = me.coins;
        assertNull(g.sell(me, g.teams[0].at(spot(8)).id));
        assertEquals(before + 100, me.coins);
    }
}
