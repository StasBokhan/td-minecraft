package td.core;

import static td.core.Mob.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Бот «Кошмар». Правила для него те же, что для всех: ни лишних монет, ни подглядывания в будущее.
 * Сила в расчёте: перед каждой покупкой и каждой атакой он проигрывает её на копии дороги до конца.
 * Башни строит ровно под тех, кто уже идёт, остальное вкладывает в рост, а бьёт туда, где расчёт показал пролом.
 */
final class Nightmare {
    /** Что тратить на рост и в каком порядке. */
    static String[] PLAN = {"SPIDER1", "gm1", "gm2", "SKELETON1", "gm3", "gm4", "gm5", "WITCH1", "BLAZE3", "SKELETON4", "p:INFERNO", "SPIDER5", "BLAZE5", "SLIME3", "p:HEAL", "WITCH5", "SILVERFISH5", "SLIME5", "SKELETON5", "p:METEOR", "GIANT3", "CREEPER5", "GIANT5"};
    /** Подобрано матчами: запас прочности в своей обороне, с какой доли замка атака стоит того, сколько минут дохода за неё не жалко, доход за сколько секунд враг пустит на ответ. */
    static double TOUGH = 1.12, WORTH = 0.35, PRICE = 2.5, ANSWER = 45;

    private final Game S;
    private final Game.Gamer p;
    private final ConcurrentLinkedQueue<Runnable> done = new ConcurrentLinkedQueue<>();
    private int next, goal, watchAt, scoutAt, raidAt;
    private boolean watching, scouting, planning;
    /** Кто дойдёт до замка, если ничего не менять, и сколько монет на них отложено. */
    private List<Bot.Threat> leaks = List.of();
    private double save;
    /** Волны начатой атаки и сколько монет ещё понадобится. */
    private ArrayDeque<List<Mob>> raid = new ArrayDeque<>();
    private double fund;
    private int fundTill;

    Nightmare(Game S, Game.Gamer p) {
        this.S = S;
        this.p = p;
    }

    /** Считает в стороне, если есть где, а итог принимает уже в тике матча. */
    private <T> void ask(Supplier<T> job, Consumer<T> then) {
        if (S.o.mind == null) then.accept(job.get());
        else S.o.mind.execute(() -> {
            try {
                T r = job.get();
                done.add(() -> then.accept(r));
            } catch (RuntimeException e) { // из-за сбоя в расчёте матч не останавливаем: бот просто посчитает заново
                new IllegalStateException("«Кошмар» сбился со счёта", e).printStackTrace();
                done.add(() -> watching = scouting = planning = false);
            }
        });
    }

    void think() {
        for (Runnable r; (r = done.poll()) != null;) r.run();
        if (S.t < next) return;
        next = S.t + 8 + (int) (S.rnd() * 5);
        grow();
        guard();
        potions();
        attack();
        if (p.coins > 8000 && p.bow < 2) S.bow(p);
    }

    private double income() {
        return S.income(p);
    }

    // ---------- рост ----------

    private void grow() {
        while (goal < PLAN.length) {
            String g = PLAN[goal];
            if (g.startsWith("gm")) {
                if (p.mine < Integer.parseInt(g.substring(2)) && S.mine(p) != null) return;
                if (p.mine >= Integer.parseInt(g.substring(2))) goal++;
                continue;
            }
            if (g.startsWith("p:")) {
                Potion k = Potion.valueOf(g.substring(2));
                if (!p.has(k) && S.unlock(p, k) != null) return;
                goal++;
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
            if (p.exp < c) return;
            while (p.level(k) < to) S.unlock(p, k);
        }
    }

    // ---------- оборона ----------

    private void guard() {
        Game.Team T = S.teams[p.team];
        if (S.phase == Game.Phase.PREP) { // к началу боя одна башня, остальное в рост
            if (T.towers.isEmpty() && S.t > Rules.ticks(Rules.PREP - 6)) {
                Bot.Threat z = new Bot.Threat(ZOMBIE, 1, 12);
                z.health = 12 * ZOMBIE.hp[0];
                z.from = 0;
                buy(List.of(z));
            }
            return;
        }
        if (!watching && S.t >= watchAt && changed() && !calm()) {
            watching = true;
            Game d = S.draft(p.team, true);
            for (Game.Unit m : d.teams[p.team].mobs) m.hp *= TOUGH;
            int[] lv = p.lv.clone(); // в стороне нельзя смотреть на живой матч: он в это время идёт дальше
            double far = bossy() ? 900 : 420;
            ask(() -> d.play(p.team, List.of(), lv, p.id, 1, 15, far), f -> {
                watching = false;
                watchAt = S.t + Rules.ticks(f.leaks().isEmpty() ? 4 : 1);
                leaks = group(f.leaks());
                if (leaks.isEmpty() && scouted.isEmpty()) save = 0;
            });
        }
        if (!scouting && S.t >= scoutAt) scout();
        if (!leaks.isEmpty()) {
            if (buy(leaks)) watchAt = S.t;
        } else if (!scouted.isEmpty() && buy(scouted)) scoutAt = S.t;
    }

    private long seen = -1;

    private boolean bossy() {
        for (Game.Unit m : S.teams[p.team].mobs) if (m.boss()) return true;
        return false;
    }

    /** Пока на дороге ничего нового, прошлый расчёт остаётся верным. */
    private boolean changed() {
        long k = S.teams[p.team].version * 31L;
        for (Game.Built w : S.teams[p.team].towers) k = k * 7 + w.lv * 3L + w.path;
        for (Game.Gamer e : S.players) if (e.team != p.team) k = k * 1009 + e.sent;
        if (k == seen && S.t < watchAt + Rules.ticks(25)) return false;
        seen = k;
        return true;
    }

    /** Прикидка без расчёта: если башни снимут втрое больше здоровья, чем есть у идущих, считать незачем. */
    private boolean calm() {
        Map<Mob, Bot.Threat> g = new LinkedHashMap<>();
        for (Game.Unit m : S.teams[p.team].mobs) {
            if (m.boss()) return false;
            Bot.Threat q = g.computeIfAbsent(m.kind, z -> new Bot.Threat(m.kind, m.lv, 0));
            q.n++;
            q.health += m.hp;
            q.lv = Math.max(q.lv, m.lv);
            q.from = Math.min(q.from, m.s);
        }
        Bot.Lane Ln = new Bot.Lane(S, p.team);
        for (Bot.Threat q : g.values()) if (margin(Ln, p.team, q.k, q.lv, q.n, q.from) < 2.5) return false;
        leaks = List.of();
        if (scouted.isEmpty()) save = 0;
        return true;
    }

    /** Во сколько раз урон башен больше здоровья волны, грубая оценка. */
    private double margin(Bot.Lane Ln, int team, Mob k, int lv, double n, double from) {
        float[] t = Ln.timing(k, lv);
        for (int i = 0; i < from * 2 && i < Ln.n; i++) t[i] = 0;
        return Bot.total(Ln.density(S, team, k, lv, n), t) / (n * Bot.health(k, lv));
    }

    private static List<Bot.Threat> group(List<Game.Unit> list) {
        Map<Mob, Bot.Threat> g = new LinkedHashMap<>();
        for (Game.Unit m : list) {
            Bot.Threat q = g.computeIfAbsent(m.kind, z -> new Bot.Threat(m.kind, m.lv, 0));
            q.n++;
            q.health += Math.max(1, m.hp);
            q.lv = Math.max(q.lv, m.lv);
        }
        for (Bot.Threat q : g.values()) q.from = 0;
        return new ArrayList<>(g.values());
    }

    private List<Bot.Threat> scouted = List.of();

    /** Чего ждать от врага: его лучшая атака на те деньги, что у него есть. Готовимся, только если не успеем ответить на ходу. */
    private void scout() {
        scoutAt = S.t + Rules.ticks(9);
        record Case(List<List<Mob>> w, int[] lv, int owner) {}
        List<Case> cases = new ArrayList<>();
        Bot.Lane Ln = new Bot.Lane(S, p.team);
        for (Game.Gamer e : S.players) {
            if (e.team == p.team) continue;
            double cash = e.coins + S.income(e) * 20;
            for (Mob k : new Mob[] {SPIDER, SKELETON, PIGMAN, BLAZE, SILVERFISH, SLIME, GIANT, CREEPER}) {
                int l = e.level(k);
                if (l == 0) continue;
                int n = (int) Math.min(k == GIANT ? 2 : 24, cash / k.cost[l - 1]);
                if (n < (k == GIANT ? 1 : 6) || margin(Ln, p.team, k, l, Math.min(12, n), 0) > 2.5) continue;
                List<List<Mob>> w = new ArrayList<>();
                for (int left = n; left > 0; left -= 12) w.add(Bot.of(Math.min(12, left), k));
                cases.add(new Case(w, e.lv.clone(), e.id));
            }
        }
        if (cases.isEmpty()) {
            scouted = List.of();
            return;
        }
        scouting = true;
        Game base = S.draft(p.team, false);
        ask(() -> {
            Game.Fate worst = null;
            for (Case c : cases) {
                Game.Fate f = base.draft(p.team, false).play(p.team, c.w, c.lv, c.owner, 1, 15, 420);
                if (worst == null || f.damage() > worst.damage()) worst = f;
            }
            return worst;
        }, f -> {
            scouting = false;
            // терпимо, если на ответ хватит денег, пока волна идёт
            double hp = S.teams[p.team].hp, bear = Math.min(60, hp * 0.12), miss = 0;
            for (Game.Unit m : f.leaks()) miss += m.hp;
            scouted = f.damage() <= bear || miss < (p.coins + income() * 60) * REPLY ? List.of() : group(f.leaks());
        });
    }

    /** Сколько здоровья волны башни успевают снять на каждую вложенную монету: грубо, для решения «ответим на ходу». */
    static double REPLY = 1.2;
    /** Во сколько монет оценить занятую клетку. */
    static double SPOT = 260;

    /** Покупает то, что лучше всего добавит недостающий урон. Не хватает монет: откладывает на это. */
    private boolean buy(List<Bot.Threat> list) {
        for (Bot.Threat q : list) q.from = list == scouted ? 0 : where(q);
        Bot.Offer best = pick(S, p, list, p.coins + income() * 45);
        if (best == null || p.coins < best.lv().cost) {
            save = best == null ? 0 : best.lv().cost;
            return false;
        }
        save = 0;
        return apply(S, p, best);
    }

    private static boolean apply(Game S, Game.Gamer p, Bot.Offer a) {
        return (a.w() != null ? S.upgrade(p, a.w().id, a.path()) : S.build(p, a.spot(), a.kind())) == null;
    }

    /** Лучшая покупка против этих мобов на монету. soon: сколько монет будет в ближайшее время. */
    private static Bot.Offer pick(Game S, Game.Gamer p, List<Bot.Threat> list, double soon) {
        int tm = p.team;
        Game.Team T = S.teams[tm];
        Bot.Lane Ln = new Bot.Lane(S, tm);
        for (Bot.Threat q : list) {
            q.t = Ln.timing(q.k, q.lv);
            for (int i = 0; i < q.from * 2 && i < Ln.n - 24; i++) q.t[i] = 0;
            q.d = Ln.density(S, tm, q.k, q.lv, q.n);
        }
        List<Bot.Offer> offers = new ArrayList<>();
        for (int i = 0; i < S.track.spots.size(); i++) {
            if (T.at(i) != null || T.burnt.contains(i)) continue;
            for (Tower k : Tower.values()) {
                if (k.size != S.spot(i).size()) continue;
                Game.Deny e = S.canBuild(p, i, k);
                if (e == null || e == Game.Deny.COINS) offers.add(new Bot.Offer(null, k, i, k.base[0], 0));
            }
        }
        for (Game.Built w : T.towers) if (w.owner == p.id || S.o.seats.get(w.owner).bot()) for (Game.Next n : Game.nexts(w)) offers.add(new Bot.Offer(w, w.kind, w.spot, n.lv(), n.path()));
        Bot.Offer best = null;
        double bs = 0, full = T.towers.size() / (double) S.track.spots.size();
        for (Bot.Offer a : offers) {
            byte[] old = a.w() == null ? null : S.cover(tm, a.w());
            Lv oc = a.w() == null ? null : a.w().now();
            int same = 0;
            if (a.w() == null) for (Game.Built w : T.towers) if (w.kind == a.kind()) same++;
            double place = a.w() == null ? SPOT * (1 + 5 * full * full) : 0, r = 0; // клетки кончаются раньше монет: новая должна того стоить
            for (Bot.Final f : Bot.goals(a)) {
                byte[] v = S.coverage(tm, a.spot(), a.kind(), f.lv(), a.w() == null ? -1 : a.w().id);
                double u = 0;
                for (Bot.Threat q : list) u += Math.min(Bot.value(a.kind(), f.lv(), v, old, oc, q, Ln) * Bot.FACT, q.health * 1.1);
                r = Math.max(r, u / (f.cost() + place) * (f.lv() == a.lv() ? 1 : f.cost() > soon ? 0.35 : 0.95));
            }
            r /= 1 + same * 0.1;
            if (r > bs) {
                bs = r;
                best = a;
            }
        }
        return best;
    }

    /** Где сейчас последний из мобов этого вида: башни позади него уже не помогут. */
    private double where(Bot.Threat q) {
        double s = 1e9;
        for (Game.Unit m : S.teams[p.team].mobs) if (m.kind == q.k) s = Math.min(s, m.s);
        return s > 1e8 ? 0 : s;
    }

    // ---------- атака ----------

    /** Задуманная атака: волны и уровни мобов, с которыми она пойдёт. Недостающие уровни откроем перед самым ударом. */
    private record Raid(List<List<Mob>> waves, int[] lv, double coins, double exp, double damage) {}

    private void attack() {
        if (!S.fighting()) return;
        if (!planning && raid.isEmpty() && S.t >= raidAt && S.t - S.t0 > Rules.ticks(100)) plan();
        if (S.t < p.sendAt) return;
        if (!raid.isEmpty()) {
            List<Mob> w = raid.peek();
            if (p.coins >= Math.max(S.price(p, w), fund)) {
                if (S.send(p, w) == null) {
                    raid.poll();
                    fund = 0;
                }
            } else if (S.t > fundTill) {
                raid.clear();
                fund = 0;
            }
            if (!raid.isEmpty() || p.sendAt > S.t) return;
        }
        if (!planning) farm();
    }

    private static double cost(List<List<Mob>> waves, int[] lv) {
        double c = 0;
        for (List<Mob> w : waves) for (Mob k : w) c += k.cost[lv[k.ordinal()] - 1];
        return c;
    }

    /** Сколько опыта стоит дорасти до уровней lv. */
    private double study(int[] lv) {
        double c = 0;
        for (Mob k : Mob.SENDABLE) for (int l = p.level(k); l < lv[k.ordinal()]; l++) c += k.exp[l];
        return c;
    }

    /** Чем можно ударить: одним видом, видом с ведьмами или смесью земли и воздуха, одной или несколькими волнами. */
    private List<Raid> ideas(double reach, double inc) {
        List<Raid> out = new ArrayList<>();
        Bot.Lane Ln = new Bot.Lane(S, 1 - p.team);
        for (Mob k : new Mob[] {SPIDER, SKELETON, SILVERFISH, PIGMAN, BLAZE, SLIME, CREEPER, GIANT}) {
            int have = p.level(k), top = have;
            double e = p.exp;
            while (top < 5 && e >= k.exp[top]) e -= k.exp[top++];
            for (int l = have; l <= top; l = l == top ? 9 : top) {
                if (l == 0) continue;
                if (margin(Ln, 1 - p.team, k, l, k == GIANT ? 2 : 12, 0) > 2.2) continue;
                int[] lv = p.lv.clone();
                lv[k.ordinal()] = l;
                boolean wit = k != SPIDER && k != SILVERFISH && k != PIGMAN && (p.level(WITCH) > 0 || l == have && p.exp >= WITCH.exp[0]);
                if (wit && p.level(WITCH) == 0) lv[WITCH.ordinal()] = 1;
                for (int n : new int[] {1, 2, 4}) {
                    List<List<Mob>> w = new ArrayList<>();
                    double c = 0;
                    for (int i = 0; i < n; i++) {
                        List<Mob> one = new ArrayList<>(Bot.of(k == GIANT ? 3 : wit ? 10 : 12, k));
                        if (wit) {
                            one.add(one.size() / 2, WITCH);
                            one.add(k == SLIME ? one.size() : 0, WITCH);
                        }
                        c += cost(List.of(one), lv);
                        if (c > reach + inc * 15 * i) break;
                        w.add(one);
                    }
                    if (w.size() == n) out.add(new Raid(w, lv, c, study(lv), 0));
                }
            }
        }
        return out;
    }

    /** Перебирает атаки, проигрывает каждую на копии дороги врага, для лучших добавляет в расчёт его ответ и бьёт, если всё равно проходит. */
    private void plan() {
        raidAt = S.t + Rules.ticks(PLAN_EVERY);
        int et = 1 - p.team;
        double left = Rules.ARMAGEDDON - S.fightTime(), inc = income(), hp = S.teams[et].hp; // перед Армагеддоном копим дольше: от замка останется четверть
        double goal = left < 330 ? Math.min(hp, Rules.CASTLE * Rules.CASTLE_ARMAGEDDON) : hp, wait = left < 330 || this.goal >= PLAN.length ? 150 : 60;
        List<Raid> ideas = ideas(p.coins - save + inc * wait, inc);
        if (ideas.isEmpty()) return;
        planning = true;
        Game base = S.draft(et, false); // один снимок дороги снимаем здесь, а копии для каждой пробы делаются уже в стороне
        double[] purse = new double[S.players.size()];
        int foe = -1;
        for (Game.Gamer e : S.players) if (e.team == et) {
            purse[e.id] = e.coins + S.income(e) * ANSWER;
            if (foe < 0 || purse[e.id] > purse[foe]) foe = e.id;
        }
        int rich = foe;
        ask(() -> {
            List<Raid> r = new ArrayList<>();
            for (int i = 0; i < ideas.size(); i++) {
                Raid q = ideas.get(i);
                Game.Fate f = base.draft(et, false).play(et, q.waves, q.lv, p.id, 1 / 1.05, 15, 330);
                if (f.damage() > goal * WORTH) r.add(new Raid(q.waves, q.lv, q.coins, q.exp, f.damage()));
            }
            r.sort(Comparator.comparingDouble(q -> -score(q, goal)));
            Raid best = null;
            for (int i = 0; i < Math.min(4, r.size()); i++) {
                Raid q = r.get(i);
                double hurt = answered(base.draft(et, false), et, rich, purse[rich], q);
                Raid z = new Raid(q.waves, q.lv, q.coins, q.exp, hurt);
                if (hurt > goal * WORTH && (best == null || score(z, goal) > score(best, goal))) best = z;
            }
            return best;
        }, best -> {
            planning = false;
            if (best == null || S.phase == Game.Phase.END) return;
            double part = best.damage / goal;
            if (part < 1 && best.coins + best.exp * 3 > part * PRICE * 60 * income()) return;
            for (Mob k : Mob.SENDABLE) while (p.level(k) < best.lv[k.ordinal()]) if (S.unlock(p, k) != null) return;
            raid.addAll(best.waves);
            double need = 0, got = 0; // первую волну пускаем, когда дохода хватит и на остальные
            for (int i = 0; i < best.waves.size(); i++) {
                need += S.price(p, best.waves.get(i));
                got = Math.max(got, need - income() * 15 * i);
            }
            fund = got;
            fundTill = S.t + Rules.ticks(wait + 25);
        });
    }

    /** Как часто искать пролом, с. */
    static double PLAN_EVERY = 14;

    private static double score(Raid q, double goal) {
        double part = Math.min(1.4, q.damage / goal);
        return part / Math.pow(q.coins + q.exp * 2 + 300, 0.6) * (part >= 1 ? 3 : 1);
    }

    /** Враг увидит волну и потратит на неё свои монеты: покупаем за него лучшее и смотрим, что от атаки останется. */
    private static double answered(Game d, int team, int foe, double purse, Raid q) {
        Game.Gamer e = d.players.get(foe);
        e.coins = purse;
        List<Bot.Threat> list = new ArrayList<>();
        Map<Mob, Bot.Threat> g = new LinkedHashMap<>();
        for (List<Mob> w : q.waves) for (Mob k : w) {
            Bot.Threat z = g.computeIfAbsent(k, x -> new Bot.Threat(k, q.lv[k.ordinal()], 0));
            z.n++;
            z.health += Bot.health(k, z.lv);
            z.from = 40;
        }
        list.addAll(g.values());
        for (int i = 0; i < 12; i++) {
            Bot.Offer a = pick(d, e, list, e.coins);
            if (a == null || a.lv().cost > e.coins || !apply(d, e, a)) break;
        }
        return d.play(team, q.waves, q.lv, d.players.size() - 1 == foe ? 0 : d.players.size() - 1, 1, 15, 330).damage();
    }

    /** Фарм: каждые 15 секунд самая выгодная по опыту волна, богаче доход, дороже мобы. */
    private void farm() {
        if (goal >= PLAN.length) return; // учиться больше нечему: монеты копятся на удар
        double bud = p.coins - save - fund;
        List<Mob> pool = new ArrayList<>();
        for (Mob k : new Mob[] {ZOMBIE, SPIDER, SKELETON, BLAZE, PIGMAN, SILVERFISH, CREEPER, SLIME}) if (p.level(k) > 0) pool.add(k);
        pool.sort(Comparator.comparingDouble(k -> Bot.price(p, k) / (double) k.xp[p.level(k) - 1]));
        Mob base = pool.get(0);
        int bc = Bot.price(p, base), bx = base.xp[p.level(base) - 1], n = (int) Math.min(12, Math.floor(bud / bc));
        if (n < (S.t - S.t0 < Rules.ticks(60) ? 6 : 10)) return;
        List<Mob> q = Bot.of(n, base);
        bud -= n * bc;
        List<Mob> rich = new ArrayList<>();
        for (Mob k : pool) if (k.xp[p.level(k) - 1] > bx) rich.add(k);
        rich.sort(Comparator.comparingInt(k -> -k.xp[p.level(k) - 1]));
        for (Mob u : rich) for (int i = 0; i < n; i++) {
            if (q.get(i) != base) continue;
            double d = Bot.price(p, u) - bc;
            if (d > bud * 0.8) break;
            q.set(i, u);
            bud -= d;
        }
        S.send(p, q);
    }

    // ---------- зелья ----------

    private void potions() {
        if (S.t < p.potionAt || S.phase == Game.Phase.PREP) return;
        double L = S.track.length;
        if (!leaks.isEmpty()) {
            List<Game.Unit> near = new ArrayList<>();
            for (Game.Unit m : S.teams[p.team].mobs) if (!m.boss() && m.s > L * 0.72) near.add(m);
            for (Potion k : new Potion[] {Potion.INFERNO, Potion.METEOR, Potion.STORM, Potion.FREEZE}) {
                if (!p.has(k) || p.coins < k.cost || near.isEmpty()) continue;
                double s = 0;
                int ok = 0;
                for (Game.Unit m : near) if (m.can(k.tag)) {
                    ok++;
                    s += m.s;
                }
                if (ok >= near.size() * 0.5 && ok >= 3 && S.drink(p, k, Math.min(L, s / ok + (k == Potion.FREEZE ? 0 : 2))) == null) return;
            }
        }
        double s = 0, left = 0;
        int n = 0;
        for (Game.Unit m : S.teams[1 - p.team].mobs) {
            if (m.owner != p.id || m.s < L * 0.45 || m.s > L * 0.92 || m.kind == ZOMBIE || m.kind == SPIDER) continue;
            n++;
            s += m.s;
            left += m.hp / m.max;
        }
        if (n < 5) return;
        if (p.has(Potion.HEAL) && left / n < 0.6 && p.coins >= Potion.HEAL.cost + save) S.drink(p, Potion.HEAL, s / n + 4);
        else if (p.has(Potion.SPEED) && p.coins >= Potion.SPEED.cost + save) S.drink(p, Potion.SPEED, s / n + 5);
    }
}
