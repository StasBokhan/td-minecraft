package td.core;

import static td.core.Mob.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Соперник. Играет по тем же правилам и теми же командами, что и человек.
 * Оборона: считает, какой урон его дорога нанесёт каждой возможной волне врага, и докупает то,
 * что закрывает самую слабую сторону за монету. Атака: фарм опыта и раши, как советуют гайды.
 */
public final class Bot {
    /** Пауза между решениями, запас обороны, доля монет на фарм, промахи, пауза между рашами, с какой части дороги замечает прорыв, отдых между волнами. */
    public record Level(String title, String text, double pause, double safe, double farm, double err, double rushGap, double watch, double rest) {}

    public static final Level[] LEVELS = {
        new Level("Лёгкий", "Думает медленно и реже шлёт войска", 5, 0.55, 0.45, 0.6, 320, 0.55, 28),
        new Level("Средний", "Растит шахту, готовит раши, следит за твоей армией", 2.5, 1, 0.6, 0.3, 210, 0.45, 5),
        new Level("Сложный", "Ищет дыру в твоей обороне и бьёт туда", 1, 1.45, 0.75, 0, 110, 0.35, 0),
        new Level("Кошмар", "Проигрывает каждую атаку в уме и бьёт, только когда уверен. Денег лишних не получает", 0.5, 1, 0.95, 0, 60, 0.3, 0),
    };

    private static final String[] SKELETON_PLAN = {"SPIDER1", "gm1", "gm2", "SKELETON1", "p:SPEED", "SKELETON4", "gm3", "p:INFERNO", "gm4", "BLAZE2", "WITCH2", "BLAZE4", "gm5", "p:HEAL", "WITCH4", "SLIME3", "p:METEOR", "SLIME5", "BLAZE5", "SKELETON5", "GIANT2", "CREEPER1", "GIANT4", "CREEPER5", "GIANT5"};
    private static final String[] BLAZE_PLAN = {"SPIDER1", "gm1", "gm2", "SKELETON1", "gm3", "BLAZE2", "p:SPEED", "p:INFERNO", "gm4", "BLAZE4", "WITCH3", "gm5", "SKELETON4", "p:HEAL", "SLIME3", "p:METEOR", "SLIME5", "BLAZE5", "WITCH5", "GIANT2", "SKELETON5", "GIANT5"};
    private static final String[] PIGMAN_PLAN = {"SPIDER1", "gm1", "PIGMAN1", "gm2", "PIGMAN3", "p:SPEED", "gm3", "p:INFERNO", "SKELETON1", "gm4", "SKELETON4", "BLAZE3", "WITCH3", "gm5", "p:HEAL", "SLIME4", "p:METEOR", "BLAZE5", "SLIME5", "GIANT2", "WITCH5", "SKELETON5", "GIANT5"};

    /** Во столько раз башни на деле бьют сильнее расчёта: подобрано прогоном матчей. */
    static final double FACT = 1.1;

    private static final class Rush {
        Mob kind;
        int left, till;
        double coins;
        boolean on;
    }

    private int next, goal, rushAt, alarm, look;
    private final String[] plan;
    private Rush rush;
    private double need, save, hp = Rules.CASTLE;

    private Bot(Game S) {
        double r = S.rnd();
        boolean quick = S.o.pricing == Rules.Pricing.QUICK;
        plan = quick && r < 0.5 ? PIGMAN_PLAN : r < 0.4 ? SKELETON_PLAN : r < 0.8 ? BLAZE_PLAN : PIGMAN_PLAN;
        rushAt = Rules.ticks(150 + 60 * S.rnd());
    }

    static void think(Game S, Game.Gamer p) {
        if (p.level == 3) {
            if (p.mind == null) p.mind = new Nightmare(S, p);
            p.mind.think();
            return;
        }
        Bot b = p.brain;
        if (b == null) b = p.brain = new Bot(S);
        if (S.t < b.next) return;
        Level D = LEVELS[p.level];
        b.next = S.t + (int) Math.round(Rules.ticks(D.pause) * (0.8 + 0.4 * S.rnd()));
        double hp = S.teams[p.team].hp;
        if (b.hp > hp + 3 && S.phase != Game.Phase.PREP) { // бьют замок: раш подождёт
            b.alarm = S.t + Rules.ticks(12);
            if (b.rush != null && !b.rush.on && D.err < 0.5) b.rush = null;
        }
        b.hp = hp;
        b.spendExp(S, p);
        if (b.rush == null || b.rush.on || S.t < b.alarm || S.t >= b.look) {
            b.defend(S, p, D);
            b.look = S.t + Rules.ticks(8);
        }
        b.potions(S, p, D);
        b.attack(S, p, D);
        if (p.coins > 6000 && p.sword < 2) S.arm(p);
    }

    // ---------- оценка обороны ----------

    static double health(Mob k, int lv) {
        return k.hp[lv - 1] * (k.mount > 0 && lv >= 2 ? 1.5 : 1) * (k.split ? 1 + lv * 0.65 : 1) * (k.regen > 0 && lv >= k.regen ? 1.25 : 1);
    }

    private static double crowd(double a, double n) {
        return Math.min(n, Math.max(1, a * 2 / 0.5 * 0.9));
    }

    /** Урон в секунду по всей волне из n мобов, пока она в радиусе башни. */
    static double waveDps(Tower k, Lv c, Mob m, int lv, double n) {
        if (!m.can(lv, c.mines > 0 ? Tag.MINE : k.tag)) return 0;
        if (m.fly && !(k.air || c.air)) return 0;
        double d = c.dmg, r = c.period;
        return switch (k) {
            case ARCHER -> c.blast > 0 ? d * crowd(c.blast, n) / r : d / r + (c.fire > 0 && m.can(lv, Tag.MAGE) ? 1 : 0);
            case TURRET -> c.ricochet > 0 ? d * Math.min(1, n / c.ricochet) / r : d / r;
            case ARTILLERY -> c.mines > 0 ? d * crowd(c.blast, n) / r : (d + c.splinters * (crowd(c.blast, n) - 1)) / r;
            case MAGE -> n * (d / r + c.fire * Math.min(1, c.lasts / r)) + (c.balls ? 10 : 0);
            case POISON -> n * (c.poison > 0 ? c.poison * Math.min(1, c.lasts / r) : d / r);
            case QUAKE -> n * d / r;
            case SORCERER -> d / r * (c.blast > 0 ? crowd(c.blast, n) : 1);
            case ZEUS -> (c.bounces > 0 ? d * Math.min(1, n / (c.bounces + 1)) : d) / r;
            case NECRO -> d / r;
            case LEECH -> n * d / r + c.beam / r;
            default -> 0;
        };
    }

    /** Полная прокачка башни по ветке и её суммарная цена. */
    record Final(Lv lv, double cost, int path) {}

    static final EnumMap<Tower, List<Final>> FINALS = new EnumMap<>(Tower.class);

    static {
        for (Tower k : Tower.values()) {
            List<Final> l = new ArrayList<>();
            int[] paths = k.path != null ? new int[] {1, 2} : k == Tower.LEECH || k == Tower.ICE ? new int[0] : new int[] {0};
            for (int p : paths) l.add(new Final(k.at(k.maxLevel(), p), Game.fullCost(k, p), p));
            FINALS.put(k, l);
        }
    }

    /** Что можно купить: новая башня или улучшение. */
    record Offer(Game.Built w, Tower kind, int spot, Lv lv, int path) {}

    static List<Final> goals(Offer a) {
        List<Final> l = new ArrayList<>();
        l.add(new Final(a.lv, a.lv.cost, a.path));
        if (a.w == null) {
            l.addAll(FINALS.get(a.kind));
            return l;
        }
        for (Final f : FINALS.get(a.kind)) {
            if (a.path != 0 && a.path != f.path) continue;
            double c = 0;
            for (int i = a.w.lv + 1; i <= a.kind.maxLevel(); i++) c += a.kind.at(i, f.path).cost;
            l.add(new Final(f.lv, c, f.path));
        }
        return l;
    }

    private static boolean single(Tower k) {
        return switch (k) {
            case ARCHER, TURRET, ZEUS, NECRO, SORCERER, ARTILLERY -> true;
            default -> false;
        };
    }

    /** Дорога глазами бота: где лёд, где оглушение, где уже есть огонь. */
    static final class Lane {
        final int n;
        final boolean[] ice;
        final float[] quake, mage;

        Lane(Game S, int team) {
            n = S.track.n;
            ice = new boolean[n];
            quake = new float[n];
            mage = new float[n];
            for (Game.Built w : S.teams[team].towers) {
                if (w.kind != Tower.ICE && w.kind != Tower.QUAKE && w.kind != Tower.MAGE) continue;
                Lv c = w.now();
                byte[] v = S.cover(team, w);
                for (int i = 0; i < n; i++) {
                    if (v[i] == 0) continue;
                    if (w.kind == Tower.ICE) ice[i] = true;
                    else if (w.kind == Tower.QUAKE) quake[i] = (float) Math.max(quake[i], c.stun);
                    else mage[i] = (float) Math.max(mage[i], c.dmg / c.period + 5 * Math.min(1, c.lasts / c.period));
                }
            }
        }

        /** Сколько секунд моб проводит на каждой половине блока. */
        float[] timing(Mob m, int lv) {
            double v = m.speed[lv - 1];
            boolean sl = m.can(lv, Tag.ICE), st = m.can(lv, Tag.QUAKE) && !m.fly;
            float[] out = new float[n];
            for (int i = 0; i < n; i++) out[i] = (float) (0.5 / v / (ice[i] && sl ? 1 - Rules.ICE_SLOW : 1) * (quake[i] > 0 && st ? 1 + quake[i] / Rules.STUN_FREE : 1));
            return out;
        }

        /** Суммарный урон в секунду по волне на каждом участке. */
        float[] density(Game S, int team, Mob m, int lv, double count) {
            float[] d = new float[n];
            int bit = m.fly ? 1 : 2;
            for (Game.Built w : S.teams[team].towers) {
                if (w.kind == Tower.ICE || w.kind == Tower.MAGE) continue;
                Lv c = w.now();
                double q = waveDps(w.kind, c, m, lv, count);
                if (q == 0) continue;
                byte[] v = S.cover(team, w);
                int far = 0;
                for (int i = 0; i < n; i++) if ((v[i] & bit) != 0) {
                    d[i] += q;
                    far = i;
                }
                if (w.kind == Tower.POISON && c.poison > 0 && c.lasts > 6) {
                    int to = (int) Math.min(n, far + Math.round(c.lasts * m.speed[lv - 1] * 2));
                    for (int i = far + 1; i < to; i++) d[i] += q;
                }
            }
            if (m.can(lv, Tag.MAGE)) for (int i = 0; i < n; i++) d[i] += (double) mage[i] * count;
            if (S.phase != Game.Phase.ARMA && m.can(lv, Tag.ARROW)) for (int i = (int) Math.max(0, n - Rules.GUARD_RANGE * 2); i < n; i++) d[i] += 2 * Rules.GUARD_DMG / Rules.GUARD_PERIOD;
            return d;
        }
    }

    static double total(float[] d, float[] t) {
        double s = 0;
        for (int i = 0; i < d.length; i++) s += (double) d[i] * t[i];
        return s;
    }

    /** Чего бояться: вид моба, уровень, сколько их, общее здоровье. */
    static final class Threat {
        final Mob k;
        int lv, seen;
        double n, health, from = 1e9, dealt, gap;
        float[] t, d;

        Threat(Mob k, int lv, double n) {
            this.k = k;
            this.lv = lv;
            this.n = n;
        }
    }

    /** По каждому открытому виду самая большая волна, на которую врагу хватит денег. */
    private static List<Threat> threats(Game S, int team) {
        Map<Mob, Threat> L = new LinkedHashMap<>();
        for (Game.Gamer e : S.players) {
            if (e.team == team) continue;
            for (Mob k : Mob.SENDABLE) {
                int l = e.level(k);
                if (l == 0 || k == GIANT && e.coins < GIANT.cost[l - 1] * 0.7) continue;
                double cash = e.coins + S.income(e) * 25, n = Math.min(12, Math.floor(cash / k.cost[l - 1]));
                if (n < 1) continue;
                Threat q = L.computeIfAbsent(k, z -> new Threat(k, l, 0));
                q.lv = Math.max(q.lv, l);
                q.n += n;
            }
        }
        // уже идущие мобы важнее догадок
        for (Game.Unit m : S.teams[team].mobs) if (!m.boss()) L.computeIfAbsent(m.kind, z -> new Threat(m.kind, m.lv, 0)).seen++;
        List<Threat> r = new ArrayList<>();
        for (Threat q : L.values()) if (q.k != ZOMBIE || S.t < Rules.ticks(150)) r.add(q);
        if (r.isEmpty()) r.add(new Threat(ZOMBIE, 1, 12));
        if (S.phase == Game.Phase.PREP) r.add(new Threat(SPIDER, 1, 12));
        for (Threat q : r) {
            q.n = Math.max(q.n, Math.min(24, q.seen));
            q.health = q.n * health(q.k, q.lv);
        }
        return r;
    }

    /** Кто уже прошёл мимо большей части башен: их здоровье и оставшийся путь известны точно. */
    private static List<Threat> close(Game S, int team, Level D) {
        Map<Mob, Threat> g = new LinkedHashMap<>();
        for (Game.Unit m : S.teams[team].mobs) {
            if (m.boss() || m.s < S.track.length * D.watch) continue;
            Threat q = g.computeIfAbsent(m.kind, z -> new Threat(m.kind, m.lv, 0));
            q.n++;
            q.health += m.hp;
            q.from = Math.min(q.from, m.s);
        }
        return new ArrayList<>(g.values());
    }

    private void defend(Game S, Game.Gamer p, Level D) {
        int tm = p.team;
        Lane Ln = new Lane(S, tm);
        Game.Team T = S.teams[tm];
        boolean alarm = S.t < this.alarm;
        double worst = 0, safe = S.t - S.t0 < Rules.ticks(240) ? Math.max(1, D.safe) : D.safe; // первые волны отбивает даже лёгкий
        Collection<Threat> list = threats(S, tm);
        List<Threat> close = close(S, tm, D);
        boolean urgent = false;
        if (alarm) { // замок уже бьют: считаем только тех, кто на дороге, и только оставшийся им путь
            Map<Mob, Threat> g = new LinkedHashMap<>();
            for (Game.Unit m : T.mobs) {
                if (m.boss()) continue;
                Threat q = g.computeIfAbsent(m.kind, z -> new Threat(m.kind, m.lv, 0));
                q.n++;
                q.health += m.hp;
                q.from = Math.min(q.from, m.s);
            }
            if (!g.isEmpty()) {
                list = g.values();
                urgent = true;
            }
        }
        if (!urgent) {
            list = new ArrayList<>(list);
            list.addAll(close);
        }
        for (Threat q : list) {
            boolean real = urgent || close.contains(q);
            q.t = Ln.timing(q.k, q.lv);
            if (real) for (int i = 0; i < q.from * 2 && i < Ln.n - 24; i++) q.t[i] = 0;
            q.d = Ln.density(S, tm, q.k, q.lv, q.n);
            q.dealt = total(q.d, q.t) * FACT;
            q.gap = Math.max(alarm ? 0.12 : 0, 1 - q.dealt / (q.health * (real ? Math.max(1, safe) : safe)));
            worst = Math.max(worst, q.gap);
        }
        need = worst;
        if (worst <= 0.02) {
            save = 0;
            return;
        }
        // кандидаты: улучшения своих башен и постройка на случайных свободных клетках
        List<Offer> offers = new ArrayList<>();
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < S.track.spots.size(); i++) if (T.at(i) == null && !T.burnt.contains(i)) free.add(i);
        for (int i = free.size() - 1; i > 0; i--) Collections.swap(free, i, (int) Math.floor(S.rnd() * (i + 1)));
        int n3 = 0, n5 = 0;
        for (int i : free) {
            int size = S.spot(i).size();
            if (size == 3 ? n3++ > 9 : n5++ > 3) continue;
            for (Tower k : Tower.values()) {
                if (k.size != size) continue;
                Game.Deny e = S.canBuild(p, i, k);
                if (e != null && e != Game.Deny.COINS) continue;
                offers.add(new Offer(null, k, i, k.base[0], 0));
            }
        }
        for (Game.Built w : T.towers) if (w.owner == p.id || S.players.get(w.owner).bot) for (Game.Next n : Game.nexts(w)) offers.add(new Offer(w, w.kind, w.spot, n.lv(), n.path()));
        Offer best = null;
        double bs = 0;
        for (Offer a : offers) {
            byte[] old = a.w == null ? null : S.cover(tm, a.w);
            Lv oc = a.w == null ? null : a.w.now();
            int same = 0; // не застраивать всё одним видом
            if (a.w == null) for (Game.Built w : T.towers) if (w.kind == a.kind) same++;
            double r = 0;
            for (Final f : goals(a)) {
                byte[] v = S.coverage(tm, a.spot, a.kind, f.lv, a.w == null ? -1 : a.w.id);
                double u = 0;
                for (Threat q : list) if (q.gap > 0) u += q.gap * q.gap * Math.min(value(a.kind, f.lv, v, old, oc, q, Ln) * FACT, Math.max(q.health * 0.15, q.health * safe - q.dealt)) / q.health;
                r = Math.max(r, u / f.cost * (f.lv == a.lv ? 1 : 0.85));
            }
            double s = r / (1 + same * 0.1) * (1 + D.err * (S.rnd() - 0.5) * 2);
            if (s > bs) {
                bs = s;
                best = a;
            }
        }
        if (best == null) {
            save = 0;
            return;
        }
        if (p.coins >= best.lv.cost) {
            if (best.w != null) S.upgrade(p, best.w.id, best.path);
            else S.build(p, best.spot, best.kind);
            save = 0;
            if (worst > 0.35) next = Math.min(next, S.t + 6); // горит: решаем быстрее
        } else save = best.lv.cost;
    }

    /** Сколько урона прибавит покупка против этой волны. */
    static double value(Tower k, Lv c, byte[] v, byte[] old, Lv oc, Threat q, Lane Ln) {
        int bit = q.k.fly ? 1 : 2, N = Ln.n;
        double g = 0;
        if (k == Tower.ICE) {
            if (!q.k.can(q.lv, Tag.ICE)) return 0;
            for (int i = 0; i < N; i++) if (v[i] != 0 && !Ln.ice[i]) g += (q.d[i] + q.health * 0.0025) * q.t[i] * (1 / (1 - Rules.ICE_SLOW) - 1);
            return g;
        }
        double nd = waveDps(k, c, q.k, q.lv, q.n), od = oc != null ? waveDps(k, oc, q.k, q.lv, q.n) : 0;
        if (k == Tower.MAGE) {
            double per = nd / Math.max(1, q.n);
            if (nd == 0) return 0;
            for (int i = 0; i < N; i++) if (v[i] != 0) g += Math.max(0, per - Ln.mage[i]) * q.n * q.t[i];
            return g;
        }
        for (int i = 0; i < N; i++) {
            if ((v[i] & bit) != 0) g += nd * q.t[i];
            if (old != null && (old[i] & bit) != 0) g -= od * q.t[i];
        }
        if (k == Tower.QUAKE && !q.k.fly && q.k.can(q.lv, Tag.QUAKE)) for (int i = 0; i < N; i++)
            if (v[i] != 0 && c.stun > Ln.quake[i]) g += (double) q.d[i] * q.t[i] * ((1 + c.stun / Rules.STUN_FREE) / (1 + Ln.quake[i] / Rules.STUN_FREE) - 1);
        if (k == Tower.POISON && c.poison > 0 && c.lasts > 6) {
            int far = 0;
            for (int i = 0; i < N; i++) if (v[i] != 0) far = i;
            double sp = q.k.speed[q.lv - 1];
            long to = Math.min(N, far + Math.round(c.lasts * sp * 2));
            long from = oc != null && oc.poison > 0 ? far + Math.round((oc.lasts > 6 ? oc.lasts : 0) * sp * 2) : far + 1;
            for (long i = Math.min(from, to); i < to; i++) g += nd * q.t[(int) i];
            g *= 0.8;
        }
        if (single(k)) g *= 1.15; // волна растянута, одиночные башни стреляют дольше
        return g;
    }

    // ---------- опыт ----------

    private void spendExp(Game S, Game.Gamer p) {
        while (goal < plan.length) {
            String g = plan[goal];
            if (g.startsWith("gm")) {
                if (p.mine >= Integer.parseInt(g.substring(2))) {
                    goal++;
                    continue;
                }
                if (S.mine(p) != null) return;
                continue;
            }
            if (g.startsWith("p:")) {
                Potion k = Potion.valueOf(g.substring(2));
                if (p.has(k)) {
                    goal++;
                    continue;
                }
                if (S.unlock(p, k) != null) return;
                continue;
            }
            Mob k = Mob.valueOf(g.substring(0, g.length() - 1));
            int to = g.charAt(g.length() - 1) - '0';
            if (p.level(k) >= to) {
                goal++;
                continue;
            }
            double c = 0;
            for (int l = p.level(k); l < to; l++) c += k.exp[l];
            if (p.exp < c) return; // копим сразу на весь скачок, как советуют гайды
            while (p.level(k) < to) S.unlock(p, k);
            if ((k == SKELETON || k == BLAZE || k == PIGMAN || k == SLIME) && to > 1) rushAt = Math.min(rushAt, S.t);
        }
    }

    // ---------- атака ----------

    static int price(Game.Gamer p, Mob k) {
        return k.cost[p.level(k) - 1];
    }

    static List<Mob> of(int n, Mob k) {
        return new ArrayList<>(Collections.nCopies(n, k));
    }

    private void attack(Game S, Game.Gamer p, Level D) {
        if (!S.fighting() || S.t < p.sendAt) return;
        if (rush != null) {
            rushStep(S, p, D);
            return;
        }
        if (S.t >= rushAt && S.t - S.t0 > Rules.ticks(120)) {
            planRush(S, p, D);
            if (rush != null) return;
        }
        if (S.t < p.sendAt + Rules.ticks(D.rest * (0.6 + 0.8 * S.rnd()))) return;
        // фарм: волна из самых выгодных, лишние деньги меняем на тех, за кого дают больше опыта
        double keep = save > 0 ? Math.min(save, p.coins * (need > 0.4 ? 1 : 0.6)) : 0;
        double bud = (p.coins - keep) * (need > 0.4 ? D.farm * 0.8 : 0.95);
        List<Mob> pool = new ArrayList<>();
        for (Mob k : new Mob[] {ZOMBIE, SPIDER, SKELETON, PIGMAN, BLAZE, SLIME}) if (p.level(k) > 0 && !(k == PIGMAN && p.level(SKELETON) > 0)) pool.add(k);
        List<Mob> cheap = new ArrayList<>(pool);
        cheap.sort(Comparator.comparingDouble(k -> price(p, k) / (double) k.xp[p.level(k) - 1]));
        Mob base = p.level(SPIDER) == 0 ? pool.get(0) : cheap.get(0);
        int bc = price(p, base), bx = base.xp[p.level(base) - 1];
        int n = (int) Math.min(12, Math.floor(bud / bc));
        if (n < (S.t - S.t0 < Rules.ticks(60) ? 6 : 10)) return;
        List<Mob> q = of(n, base);
        bud -= n * bc;
        List<Mob> rich = new ArrayList<>();
        for (Mob k : pool) if (k.xp[p.level(k) - 1] > bx) rich.add(k);
        rich.sort(Comparator.comparingInt(k -> -k.xp[p.level(k) - 1]));
        for (Mob u : rich) for (int i = 0; i < n; i++) {
            if (q.get(i) != base) continue;
            double d = price(p, u) - bc;
            if (d > bud * 0.8) break;
            q.set(i, u);
            bud -= d;
        }
        S.send(p, q);
    }

    private record Plan(Mob k, int n, double cost, double r) {}

    private void planRush(Game S, Game.Gamer p, Level D) {
        int et = 1 - p.team;
        Lane Ln = new Lane(S, et);
        List<Plan> opts = new ArrayList<>();
        for (Mob k : new Mob[] {PIGMAN, SKELETON, BLAZE, SLIME, SPIDER, GIANT}) {
            int lv = p.level(k);
            if (lv == 0 || k == SPIDER && lv < 4 || k == PIGMAN && S.t - S.t0 > Rules.ticks(700) || k == SKELETON && lv < 3 && p.level(BLAZE) > 0) continue;
            double c = price(p, k), inc = Math.max(5, S.income(p));
            int n = k == GIANT ? 3 : k == SLIME ? 12 : 24, w = Math.min(n, 12); // волны идут одна за другой, поэтому считаем одну
            double dmg = total(Ln.density(S, et, k, lv, w), Ln.timing(k, lv)) * FACT, H = w * health(k, lv), cost = n * c;
            if (cost > p.coins + inc * 150) continue;
            opts.add(new Plan(k, n, cost, (H - dmg) / H + (k == BLAZE ? 0.05 : 0)));
        }
        rushAt = S.t + Rules.ticks(D.rushGap * (0.8 + 0.4 * S.rnd()));
        if (opts.isEmpty()) return;
        opts.sort(Comparator.comparingDouble(a -> -a.r));
        Plan o = D.err > 0.5 ? opts.get((int) Math.floor(S.rnd() * opts.size())) : opts.get(0);
        if (o.r < 0.12 && D.err == 0 && S.t - S.t0 < Rules.ticks(1200)) { // заведомо не пройдём: растём дальше и скоро проверим снова
            rushAt = S.t + Rules.ticks(45);
            return;
        }
        rush = new Rush();
        rush.kind = o.k;
        rush.left = o.n;
        rush.coins = o.cost + (p.has(Potion.SPEED) ? Potion.SPEED.cost : 0) + (p.has(Potion.HEAL) && o.cost > 4000 ? Potion.HEAL.cost : 0);
        rush.till = S.t + Rules.ticks(150);
    }

    private void rushStep(Game S, Game.Gamer p, Level D) {
        Rush r = rush;
        int c = price(p, r.kind);
        if (!r.on && p.coins < r.coins) {
            if (S.t > r.till) {
                r.on = true;
                return;
            }
            if (p.level(SPIDER) > 0 && p.coins > r.coins * 0.5 && S.income(p) >= 25) { // пока копим, капаем опытом
                int s = price(p, SPIDER);
                if (p.level(SPIDER) < 4 && p.coins - s * 12 > r.coins * 0.45) S.send(p, of(12, SPIDER));
            }
            return;
        }
        r.on = true;
        int wit = p.level(WITCH) > 0 && r.kind != PIGMAN && r.kind != SPIDER ? 2 : 0;
        int n = (int) Math.min(Math.min(12 - wit, r.left), Math.floor(p.coins / c));
        if (n < 1) {
            rush = null;
            return;
        }
        List<Mob> q = of(n, r.kind);
        if (wit > 0 && p.coins - n * c > wit * price(p, WITCH)) for (int i = 0; i < wit; i++) {
            if (r.kind == SLIME) q.add(WITCH);
            else if (r.kind == BLAZE) q.add(0, WITCH);
            else q.add(n / 2, WITCH);
        }
        if (S.send(p, q) == null) r.left -= n;
        if (r.left <= 0) rush = null;
    }

    // ---------- зелья ----------

    private void potions(Game S, Game.Gamer p, Level D) {
        if (S.t < p.potionAt || S.phase == Game.Phase.PREP) return;
        double L = S.track.length;
        List<Game.Unit> near = new ArrayList<>();
        double hp = 0;
        for (Game.Unit m : S.teams[p.team].mobs) if (!m.boss() && m.s > L * (D.err > 0 ? 0.6 : 0.4)) {
            near.add(m);
            hp += m.hp;
        }
        if (!near.isEmpty() && (hp > 700 + 6 * S.income(p) || S.teams[p.team].hp < 400 && hp > 300)) {
            for (Potion k : new Potion[] {Potion.INFERNO, Potion.METEOR, Potion.FREEZE, Potion.STORM}) {
                if (!p.has(k) || p.coins < k.cost) continue;
                int ok = 0;
                double s = 0;
                for (Game.Unit m : near) if (m.can(k.tag)) {
                    ok++;
                    s += m.s;
                }
                if (ok < near.size() * 0.5) continue;
                if (S.drink(p, k, Math.min(L, s / ok + (k == Potion.FREEZE ? 0 : 2))) == null) return;
            }
        }
        List<Game.Unit> mine = new ArrayList<>();
        boolean giant = false;
        for (Game.Unit m : S.teams[1 - p.team].mobs) {
            if (m.owner != p.id || m.lv <= 1 || m.s <= L * 0.3 || m.s >= L * 0.9) continue;
            if (m.kind != SKELETON && m.kind != BLAZE && m.kind != PIGMAN && m.kind != SLIME && m.kind != GIANT) continue;
            mine.add(m);
            giant |= m.kind == GIANT;
        }
        if (mine.size() >= 6 || giant) {
            double s = 0, left = 0;
            for (Game.Unit m : mine) {
                s += m.s;
                left += m.hp / m.max;
            }
            s /= mine.size();
            left /= mine.size();
            if (p.has(Potion.HEAL) && left < 0.6 && p.coins >= Potion.HEAL.cost) {
                S.drink(p, Potion.HEAL, s + 4);
                return;
            }
            if (p.has(Potion.SPEED) && p.coins >= Potion.SPEED.cost) S.drink(p, Potion.SPEED, s + 5);
        }
    }
}
