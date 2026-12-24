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
import td.core.Potion;
import td.core.Rules;
import td.core.Skill;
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
        g.learn(foe, mob, 1);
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

    /** Матч без ботов, где враг уже послал волну из 12 мобов этого уровня. */
    private static Game wave(Mob k, int lv) {
        Game g = game(Rules.Pricing.NORMAL, Rules.Arma.BOLT, 1, 0, 3, false);
        Game.Gamer foe = g.players.get(1);
        g.players.get(0).coins = foe.coins = foe.exp = 1e6;
        g.learn(foe, k, lv);
        g.ready();
        assertNull(g.send(foe, new ArrayList<>(Collections.nCopies(12, k))));
        return g;
    }

    @Test
    void everyAbilityChargesFromHitsAndHurts() {
        for (Skill k : Skill.values()) {
            Game g = wave(Mob.CREEPER, 5);
            Game.Gamer me = g.players.get(0);
            int i = k.blade ? 0 : 1;
            assertNull(g.learn(me, k));
            assertEquals(Game.Deny.CHARGE, g.use(me, k.blade, 0, -1));
            while (me.hits[i] < k.hits) {
                g.tick();
                assertTrue(g.t < 20 * 120, k.title + " не заряжается");
                if (g.teams[0].mobs.isEmpty()) continue;
                int id = g.teams[0].mobs.get(0).id;
                if (k.blade) g.slash(me, id, false);
                else g.shoot(me, id, false);
            }
            Game.Unit aim = g.teams[0].mobs.get(0);
            double before = me.damage;
            assertNull(g.use(me, k.blade, aim.s, aim.id));
            assertEquals(0, me.hits[i]);
            if (k == Skill.GATLING) assertNull(g.shoot(me, aim.id, true));
            for (int t = 0; t < 40; t++) g.tick();
            assertTrue(me.damage > before, k.title + " никого не ранит");
        }
    }

    @Test
    void mobsOpenOneAfterAnother() {
        Game g = game(Rules.Pricing.NORMAL, Rules.Arma.BOLT, 1, 0, 3, false);
        Game.Gamer me = g.players.get(0);
        me.exp = 1e4;
        assertEquals(Game.Deny.ORDER, g.unlock(me, Mob.SKELETON));
        assertEquals(100 + 150 + 200, Game.course(me, Mob.SKELETON, 1));
        g.learn(me, Mob.SKELETON, 4);
        assertEquals(1, me.level(Mob.PIGMAN));
        assertEquals(4, me.level(Mob.SKELETON));
        assertEquals(0, me.level(Mob.CREEPER));
        assertNull(g.unlock(me, Mob.CREEPER));
    }

    /** Враг послал эту волну, все вышли на дорогу и ранены: осталась десятая часть здоровья. */
    private static Game wounded(List<Mob> wave) {
        Game g = game(Rules.Pricing.NORMAL, Rules.Arma.BOLT, 1, 0, 3, false);
        Game.Gamer foe = g.players.get(1);
        foe.coins = foe.exp = 1e6;
        for (Mob k : wave) g.learn(foe, k, 5);
        g.ready();
        assertNull(g.send(foe, new ArrayList<>(wave)));
        for (int i = 0; i < 40; i++) g.tick();
        for (Game.Unit m : g.teams[0].mobs) m.hp = m.max / 10;
        return g;
    }

    private static Game.Unit find(Game g, Mob k) {
        return g.teams[0].mobs.stream().filter(m -> m.kind == k).findFirst().orElseThrow();
    }

    /** Три ведьмы лечат не сильнее одной и не лечат друг друга. */
    @Test
    void witchesDoNotStack() {
        for (int n = 1; n <= 3; n++) {
            List<Mob> wave = new ArrayList<>(Collections.nCopies(n, Mob.WITCH));
            wave.add(0, Mob.SKELETON);
            Game g = wounded(wave);
            Game.Unit m = find(g, Mob.SKELETON), w = find(g, Mob.WITCH);
            double before = m.hp, sick = w.hp;
            for (int i = 0; i < Rules.ticks(Rules.WITCH_EVERY * 5); i++) g.tick();
            assertEquals(before + Rules.WITCH_HEAL[4] * 5, m.hp, Rules.WITCH_HEAL[4] + 1, "Ведьм: " + n);
            assertEquals(sick, w.hp);
        }
    }

    @Test
    void playerInterruptsWitch() {
        Game g = wounded(List.of(Mob.SKELETON, Mob.WITCH));
        Game.Unit m = find(g, Mob.SKELETON), w = find(g, Mob.WITCH);
        w.hp = w.max;
        g.shoot(g.players.get(0), w.id, true);
        double before = m.hp;
        for (int i = 1; i <= 200; i++) {
            if (i % 40 == 0) g.shoot(g.players.get(0), w.id, true);
            g.tick();
        }
        assertEquals(before, m.hp);
        for (int i = 0; i < 120; i++) g.tick();
        assertTrue(m.hp > before, "Ведьма так и не очнулась");
    }

    @Test
    void healingPotionHelpsEachMobOnce() {
        Game g = wounded(List.of(Mob.SKELETON));
        Game.Gamer foe = g.players.get(1);
        Game.Unit m = find(g, Mob.SKELETON);
        g.unlock(foe, Potion.HEAL);
        double[] hp = new double[3];
        for (int n = 1; n <= 2; n++) {
            assertNull(g.drink(foe, Potion.HEAL, m.s + 5));
            for (int i = 0; i < 20 * 25; i++) g.tick();
            hp[n] = m.hp;
        }
        assertTrue(hp[1] > m.max * 0.3, "Первое зелье не помогло");
        assertEquals(hp[1], hp[2]);
    }

    /** Половинки слизня и скелет без скакуна не сбивают счёт волны. */
    @Test
    void deadWaveBringsPromisedExperience() {
        for (Mob k : List.of(Mob.ZOMBIE, Mob.SLIME, Mob.SKELETON)) {
            Game g = wave(k, 2);
            Game.Gamer foe = g.players.get(1);
            while (foe.done == null) {
                g.tick();
                assertTrue(g.t < 20 * 300, k.title + ": волна не кончается");
                for (Game.Unit m : new ArrayList<>(g.teams[0].mobs)) g.shoot(g.players.get(0), m.id, true);
            }
            assertTrue(g.teams[0].mobs.stream().allMatch(m -> m.dead));
            assertEquals(g.reward(foe, foe.last), foe.done.exp);
        }
    }
}
