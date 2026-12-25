package td.core;

import static td.core.Mob.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Бот «Кошмар». Правила для него те же, что для всех: ни лишних монет, ни подглядывания в будущее.
 * Сила в расчёте: он ищет моба, против которого оборона врага слабее всего, и растит именно его,
 * а перед каждой покупкой и атакой проигрывает её на копии дороги до конца вместе с ответом врага.
 * Несколько «Кошмаров» играют как один: оборону и удар считает первый, платит самый богатый, бьют все разом.
 */
final class Nightmare {
    /** Порядок роста, проверен прогоном матчей. best: тот моб, которого врагу сейчас дороже всего остановить. */
    private static final String[] PLAN = ("SPIDER1 gm1 gm2 SKELETON1 gm3 best gm4 p:SPEED best gm5 best p:HEAL best best p:INFERNO best best best best best p:METEOR" + " best".repeat(16)).split(" ");
    /** Во столько раз крепче настоящих считаем идущих к замку: запас обороны. */
    private static final double TOUGH = 1.12;
    /** Бьём, если и после ответа врага снимем хотя бы такую долю его прочности. */
    private static final double WORTH = 0.35;
    /** Удар, который не добивает замок, может стоить не больше стольких минут дохода, а опыт дороже монет во столько раз. */
    private static final double PRICE = 2.5, KEEN = 3;
    /** Враг успеет ответить на удар деньгами, что есть, и доходом за столько секунд. */
    private static final double ANSWER = 100;
    /** Сколько секунд копим на обычный удар и на решающий. */
    private static final double SOON = 50, LONG = 170;
    /** Раз в сколько секунд ищет удар, сколько замыслов проигрывает и для скольких считает ответ врага. */
    private static final int EVERY = 12, TRY = 40, CHECK = 20;
    /** Растим того, на кого опыта хватит за столько секунд, а силу мерим волной на доход за столько. */
    private static final double[] FAR = {250, 600, 1e6};
    private static final double SUM = 100;
    /** Больше стольких монет за единицу лишнего опыта фарм не платит: 40% цены волны достаются врагу и уходят в его башни. */
    private static final double THRIFT = 4;
    /** Монеты сверх всех нужд, с которых покупается меч. */
    private static final double ARM = 8000;

    private final Game S;
    private final Game.Gamer p;
    private final ConcurrentLinkedQueue<Runnable> done = new ConcurrentLinkedQueue<>();
    private int next, goal, watchAt, scoutAt, raidAt;
    private boolean watching, scouting, planning;
    /** Кто дойдёт до замка, если ничего не менять, и кого стоит ждать. Знает только первый из ботов. */
    private List<Bot.Threat> leaks = List.of(), scouted = List.of();
    /** Сколько монет отложено на башню. */
    private double save;
    /** Насколько враг готов отвечать: 1 = тратит всё сразу и с умом. Поправляется после каждого удара. */
    private double wary;
    private int judgeAt = -1;
    private double before, hoped;
    /** Общий удар, в котором бот участвует. */
    private Strike strike;

    Nightmare(Game S, Game.Gamer p) {
        this.S = S;
        this.p = p;
        boolean human = false;
        for (Game.Seat q : S.o.seats) human |= q.team() != p.team && !q.bot();
        wary = human ? 0.85 : 1; // люди отвечают не так точно, как бот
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
                done.add(() -> watching = scouting = planning = choosing = false);
            }
        });
    }

    void think() {
        for (Runnable r; (r = done.poll()) != null;) r.run();
        if (S.t < next) return;
        next = S.t + 8 + (int) (S.rnd() * 5);
        grow();
        if (squad().get(0) == this) guard();
        potions();
        attack();
        if (p.sword < 2 && p.coins - save > ARM) S.arm(p);
    }

    /** Все «Кошмары» команды, первый из них думает за всех. */
    private List<Nightmare> squad() {
        List<Nightmare> l = new ArrayList<>();
        for (Game.Gamer q : S.players) if (q.team == p.team && q.mind != null) l.add(q.mind);
        return l;
    }

    private double income() {
        return S.income(p);
    }

    // ---------- рост ----------

    /** Возможный шаг роста: какого моба, до какого уровня, сколько это опыта и волна, которой меряем. */
    private record Step(Mob k, int to, double exp, double luck, Game.Volley test) {}

    /** Шаг, который выбран на месте best, и опыт в секунду за последнюю минуту. */
    private Step chosen;
    private boolean choosing;
    private double rate = 6, had;
    private int rateAt;

    private void grow() {
        if (S.fighting() && S.t >= rateAt) {
            if (rateAt > 0) rate = Math.max(4, (p.gotExp - had) / 60);
            had = p.gotExp;
            rateAt = S.t + Rules.ticks(60);
        }
        while (goal < PLAN.length) {
            String g = PLAN[goal];
            if (g.startsWith("gm")) {
                int to = g.charAt(2) - '0';
                if (p.mine < to && S.mine(p) != null) return;
                if (p.mine >= to) goal++;
                continue;
            }
            if (g.startsWith("p:")) {
                Potion k = Potion.valueOf(g.substring(2));
                if (!p.has(k) && S.unlock(p, k) != null) return;
                goal++;
                continue;
            }
            Mob k;
            int to;
            if (g.equals("best")) {
                if (chosen == null && !choosing) choose();
                if (chosen == null) return;
                k = chosen.k;
                to = chosen.to;
            } else {
                k = Mob.valueOf(g.substring(0, g.length() - 1));
                to = g.charAt(g.length() - 1) - '0';
            }
            if (p.level(k) < to) {
                if (p.exp < Game.course(p, k, to)) return; // копим сразу на весь скачок
                S.learn(p, k, to);
            }
            goal++;
            chosen = null;
        }
    }

    /** С какого уровня моб страшен обороне: ради слабых копить опыт не стоит. */
    private static int strong(Mob k) {
        return k == GIANT ? 1 : k == BLAZE || k == SLIME ? 3 : 4;
    }

    /** Для каждого моба берёт самый высокий уровень, до которого близко, и меряет, во что он обойдётся врагу. */
    private void choose() {
        List<Step> list = new ArrayList<>();
        double cash = Math.max(1500, p.coins - save + income() * SUM);
        for (double far : FAR) {
            for (Mob k : KINDS) {
                int l = p.level(k), to = l;
                while (to < 5 && Game.course(p, k, to + 1) <= p.exp + rate * far) to++;
                if (to == l || to < strong(k)) continue;
                int n = (int) Math.min(k == GIANT ? 4 : 24, cash / k.cost[to - 1]);
                if (n < 1) continue;
                int[] lv = p.lv.clone();
                grown(lv, k, to);
                List<List<Mob>> w = new ArrayList<>();
                for (int left = n; left > 0; left -= Rules.WAVE) w.add(Bot.of(Math.min(Rules.WAVE, left), k));
                list.add(new Step(k, to, Game.course(p, k, to), 0.9 + 0.2 * S.rnd(), new Game.Volley(p.id, lv, w)));
            }
            if (!list.isEmpty()) break;
        }
        if (list.isEmpty()) {
            goal++;
            return;
        }
        choosing = true;
        List<Mob> taken = new ArrayList<>(); // напарники растят разных, чтобы враг не закрылся от всех сразу
        for (Nightmare q : squad()) if (q != this && q.chosen != null) taken.add(q.chosen.k);
        weigh(S.draft(1 - p.team, false), (int) purse(0)[0], list, taken, 0, null, 0);
    }

    /** Меряет шаги по одному: между ними успевают расчёты обороны. */
    private void weigh(Game base, int foe, List<Step> list, List<Mob> taken, int i, Step best, double top) {
        if (i == list.size()) {
            choosing = false;
            chosen = best;
            return;
        }
        Step q = list.get(i);
        ask(() -> toll(base.draft(1 - p.team, false), foe, q.test), c -> {
            double v = (c + 300) / Math.sqrt(q.exp + 400) * q.luck * (taken.contains(q.k) ? 0.75 : 1);
            weigh(base, foe, list, taken, i + 1, v > top ? q : best, Math.max(v, top));
        });
    }

    /** Сколько монет врагу надо вложить в башни, чтобы такой залп не прошёл. */
    private double toll(Game d, int foe, Game.Volley v) {
        Game.Gamer e = d.players.get(foe);
        double all = 1e6;
        e.coins = all;
        for (int i = 0; i < 12; i++) {
            Game.Fate f = d.draft(e.team, false).play(e.team, List.of(v), v.owner(), 1, 15, 330);
            if (f.leaks().isEmpty()) break;
            List<Bot.Threat> list = group(f.leaks());
            for (int j = 0; j < 3; j++) {
                Bot.Offer a = pick(d, e, list, all);
                if (a == null || !apply(d, e, a)) break;
            }
        }
        return all - e.coins;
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
                if (leaks.isEmpty() && scouted.isEmpty()) relax();
            });
        }
        if (!scouting && S.t >= scoutAt) scout();
        if (!leaks.isEmpty()) {
            if (buy(leaks)) watchAt = S.t;
        } else if (!scouted.isEmpty() && buy(scouted)) scoutAt = S.t;
    }

    private void relax() {
        for (Nightmare q : squad()) q.save = 0;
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
        if (scouted.isEmpty()) relax();
        return true;
    }

    /** Во сколько раз урон башен больше здоровья волны, грубая оценка. */
    private double margin(Bot.Lane Ln, int team, Mob k, int lv, double n, double from) {
        return margin(S, Ln, team, k, lv, n, from);
    }

    private static double margin(Game S, Bot.Lane Ln, int team, Mob k, int lv, double n, double from) {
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

    /** Чего ждать от врага: его лучшая атака на те деньги, что у него есть. Готовимся, только если не успеем ответить на ходу. */
    private void scout() {
        scoutAt = S.t + Rules.ticks(9);
        record Case(List<List<Mob>> w, int[] lv, int owner) {}
        List<Case> cases = new ArrayList<>();
        Bot.Lane Ln = new Bot.Lane(S, p.team);
        for (Game.Gamer e : S.players) {
            if (e.team == p.team) continue;
            double cash = e.coins + S.income(e) * 20;
            for (Mob k : KINDS) {
                int l = e.level(k);
                if (l == 0) continue;
                int n = (int) Math.min(k == GIANT ? 2 : 24, cash / k.cost[l - 1]);
                if (n < (k == GIANT ? 1 : 6) || margin(Ln, p.team, k, l, Math.min(12, n), 0) > 2.5) continue;
                List<List<Mob>> w = new ArrayList<>();
                for (int left = n; left > 0; left -= 12) w.add(Bot.of(Math.min(12, left), k));
                if (e.level(WITCH) > 0 && n >= 8) for (List<Mob> one : w) for (int i = 0; i < 2 && one.size() > 6; i++) one.set((i + 1) * one.size() / 3, WITCH);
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
            double hp = S.teams[p.team].hp, bear = Math.min(60, hp * 0.12), miss = 0, purse = 0;
            for (Game.Unit m : f.leaks()) miss += m.hp;
            for (Nightmare q : squad()) purse += q.p.coins + q.income() * 60;
            scouted = f.damage() <= bear || miss < purse * REPLY ? List.of() : group(f.leaks());
        });
    }

    /** Сколько здоровья волны башни успевают снять на каждую вложенную монету: грубо, для решения «ответим на ходу». */
    private static final double REPLY = 1.2;
    /** Во сколько монет оценить занятую клетку. */
    private static final double SPOT = 260;

    /** Покупает то, что лучше всего добавит недостающий урон. Платит самый богатый. Не хватает монет: откладывает на это. */
    private boolean buy(List<Bot.Threat> list) {
        Nightmare z = this;
        for (Nightmare q : squad()) if (q.p.coins > z.p.coins) z = q;
        for (Bot.Threat q : list) q.from = list == scouted ? 0 : where(q);
        Bot.Offer best = pick(S, z.p, list, z.p.coins + z.income() * 45);
        relax();
        if (best == null || z.p.coins < best.lv().cost) {
            z.save = best == null ? 0 : best.lv().cost;
            return false;
        }
        return apply(S, z.p, best);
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

    static final Mob[] KINDS = {SPIDER, PIGMAN, SKELETON, CREEPER, SILVERFISH, BLAZE, SLIME, GIANT};
    /** Кого смешивать: одни и те же башни против обоих не работают. */
    private static final Mob[][] PAIRS = {{SKELETON, SILVERFISH}, {SKELETON, BLAZE}, {CREEPER, SILVERFISH}, {CREEPER, BLAZE}, {SPIDER, SKELETON}, {SPIDER, SILVERFISH}, {PIGMAN, SILVERFISH}, {PIGMAN, BLAZE}, {SLIME, BLAZE}, {GIANT, BLAZE}, {GIANT, SKELETON}};

    /** Замысел: кто главный и до какого уровня его дорастить, кто с ним, сколько ведьм и волн, сколько секунд копить. */
    private record Idea(Mob a, int la, Mob b, int wit, int rows, double hold) {}

    /** Удар всей команды: залпы ботов, цена и что он сделает. */
    private record Raid(Idea idea, List<Nightmare> who, List<Game.Volley> volleys, double coins, double exp, double damage) {}

    /** Удар, который уже решён. on: волны пошли. */
    private static final class Strike {
        final Map<Nightmare, ArrayDeque<List<Mob>>> waves = new LinkedHashMap<>();
        final Map<Nightmare, Double> fund = new LinkedHashMap<>();
        Raid raid;
        int till;
        boolean on, asked;
    }

    /** Сколько команда сняла с замка врага. */
    private double dealt() {
        double d = 0;
        for (Nightmare q : squad()) d += q.p.castle;
        return d;
    }

    private void attack() {
        if (!S.fighting()) return;
        List<Nightmare> all = squad();
        if (judgeAt > 0 && S.t >= judgeAt) { // удар дошёл: сбылся ли расчёт
            double part = (dealt() - before) / hoped;
            wary = part < 0.3 ? Math.min(2, wary * 1.35) : part > 0.8 ? Math.max(0.4, wary * 0.85) : wary;
            judgeAt = -1;
        }
        if (all.get(0) == this && !planning && strike == null && S.t >= raidAt && S.t - S.t0 > Rules.ticks(100)) plan(all);
        if (S.t < p.sendAt) return;
        if (strike != null && march()) return;
        farm();
    }

    /** Ход бота в общем ударе. false: он уже отправил всё своё. */
    private boolean march() {
        Strike z = strike;
        ArrayDeque<List<Mob>> q = z.waves.get(this);
        if (!z.on) {
            if (S.t > z.till) {
                cancel(z);
                return false;
            }
            for (Map.Entry<Nightmare, ArrayDeque<List<Mob>>> e : z.waves.entrySet()) if (e.getKey().p.coins < z.fund.get(e.getKey()) || S.t < e.getKey().p.sendAt) return true;
            if (z.raid.idea.hold <= SOON) z.on = true;
            else if (!z.asked) again(z); // копили долго: враг за это время мог достроиться
            if (!z.on) return true;
        }
        if (!q.isEmpty() && p.coins >= S.price(p, q.peek()) && S.send(p, q.peek()) == null) q.poll();
        else if (S.t > p.sendAt + Rules.ticks(20)) q.clear();
        if (q.isEmpty()) {
            z.waves.remove(this);
            strike = null;
        }
        return true;
    }

    private static void cancel(Strike z) {
        for (Nightmare q : z.waves.keySet()) q.strike = null;
    }

    private void again(Strike z) {
        z.asked = true;
        int et = 1 - p.team;
        Game base = S.draft(et, false);
        double goal = goal(), purse[] = purse(ANSWER);
        ask(() -> answered(base.draft(et, false), et, purse, z.raid, goal * 1.45)[0], d -> {
            if (d >= goal * 0.8) z.on = true;
            else cancel(z);
        });
    }

    /** Сколько прочности надо снять. Перед Армагеддоном копим: от замка останется четверть. */
    private double goal() {
        double hp = S.teams[1 - p.team].hp;
        return S.o.when.at - S.fightTime() < 330 ? Math.min(hp, Rules.CASTLE * Rules.CASTLE_ARMAGEDDON) : hp;
    }

    /** Монеты врагов вместе с доходом за seconds. Первое число: номер самого богатого. */
    private double[] purse(double seconds) {
        double sum = 0, top = -1;
        int foe = 0;
        for (Game.Gamer e : S.players) if (e.team != p.team) {
            double c = (e.coins + S.income(e) * seconds) * wary;
            sum += c;
            if (c > top) {
                top = c;
                foe = e.id;
            }
        }
        return new double[] {foe, sum};
    }

    /** Уровни, если дорастить моба k до l: все перед ним тоже открыты. */
    private static void grown(int[] lv, Mob k, int l) {
        lv[k.ordinal()] = Math.max(lv[k.ordinal()], l);
        for (Mob b = k.before(); b != null; b = b.before()) lv[b.ordinal()] = Math.max(lv[b.ordinal()], 1);
    }

    /** До какого уровня хватит опыта дорастить моба. */
    private int top(Mob k) {
        int l = p.level(k);
        double e = l > 0 ? p.exp : p.exp - Game.course(p, k, 1) + k.exp[0];
        while (l < 5 && e >= k.exp[l]) e -= k.exp[l++];
        return l;
    }

    /** До какого уровня стоит дорастить моба ради удара: до сильного или никак. Второго ждём до четвёртой шахты: доход важнее. */
    private int aim(Mob k) {
        int l = top(k);
        return l < strong(k) || p.mine < 4 && armed() ? p.level(k) : l;
    }

    /** Дорос ли хоть один моб до сильного уровня. */
    private boolean armed() {
        for (Mob k : KINDS) if (p.level(k) >= strong(k)) return true;
        return false;
    }

    private double study(int[] lv) {
        double c = 0;
        for (Mob k : Mob.SENDABLE) for (int l = p.level(k); l < lv[k.ordinal()]; l++) c += k.exp[l];
        return c;
    }

    /** Залп этого бота по общему замыслу: на что хватит его монет и опыта. null: ему нечем бить. */
    private Game.Volley volley(Idea q) {
        int[] lv = p.lv.clone();
        int l = Math.min(q.la, top(q.a));
        Mob a = q.a;
        if (l == 0) return null;
        grown(lv, a, l);
        int wit = q.wit;
        if (wit > 0 && p.level(WITCH) == 0) {
            int[] z = lv.clone();
            grown(z, WITCH, 1);
            if (study(z) <= p.exp) lv = z;
            else wit = 0;
        }
        double cash = (p.coins - save + income() * (q.hold + 15 * (q.rows - 1))) / q.rows;
        int ca = a.cost[l - 1], cw = WITCH.cost[Math.max(1, lv[WITCH.ordinal()]) - 1];
        Mob b = q.b != null && lv[q.b.ordinal()] > 0 ? q.b : null;
        int full = a == GIANT ? 4 : 12, room = full - (b != null && a != GIANT ? 6 : wit);
        int n = (int) Math.min(room, (cash - wit * cw) / ca);
        if (n < (a == GIANT ? 1 : a == SLIME ? 2 : a == BLAZE ? 3 : 5)) return null;
        double left = cash - wit * cw - n * ca;
        List<Mob> w = new ArrayList<>();
        Mob f = b != null ? b : lv[SKELETON.ordinal()] > 0 && a != SKELETON ? SKELETON : null; // свободные места занимает тот, на кого хватит остатка
        int m = f == null ? 0 : (int) Math.min(Rules.WAVE - wit - n, Math.max(0, left) / f.cost[lv[f.ordinal()] - 1]);
        if (b != null && m < 3) return null;
        blend(w, a, n, f, m, wit);
        List<List<Mob>> all = new ArrayList<>();
        for (int i = 0; i < q.rows; i++) all.add(w);
        return new Game.Volley(p.id, lv, all);
    }

    /** Перемешивает волну поровну, ведьмы внутри. */
    private static void blend(List<Mob> w, Mob a, int n, Mob b, int m, int wit) {
        for (int i = 0, j = 0; i < n || j < m;) if (j * (long) n <= i * (long) m && j < m || i >= n) {
            w.add(b);
            j++;
        } else {
            w.add(a);
            i++;
        }
        for (int i = 0; i < wit; i++) w.add((i + 1) * w.size() / (wit + 1), WITCH);
    }

    /** Чем поддержит удар напарник: тем же мобом, а если он качал другого, то своим лучшим. */
    private Idea own(Idea q) {
        if (top(q.a) >= q.la) return q;
        Mob b = null;
        for (Mob k : KINDS) if (k != SPIDER && p.level(k) >= 3) b = k;
        return b == null ? q : new Idea(b, p.level(b), null, q.wit, q.rows, q.hold);
    }

    private static double cost(Game.Volley v) {
        double c = 0;
        for (List<Mob> w : v.waves()) for (Mob k : w) c += k.cost[v.lv()[k.ordinal()] - 1];
        return c;
    }

    private Raid raid(Idea q, List<Nightmare> all) {
        List<Nightmare> who = new ArrayList<>();
        List<Game.Volley> v = new ArrayList<>();
        double coins = 0, exp = 0;
        for (Nightmare z : all) {
            Game.Volley one = z.volley(z == this ? q : z.own(q));
            if (one == null) continue;
            who.add(z);
            v.add(one);
            coins += cost(one);
            exp += z.study(one.lv());
        }
        return v.isEmpty() || who.get(0) != this ? null : new Raid(q, who, v, coins, exp, 0);
    }

    /** Чем можно ударить: один вид, вид с ведьмами или смесь, одной или несколькими волнами. Заведомо слабое отсеяно прикидкой. */
    private List<Raid> ideas(List<Nightmare> all, double wait) {
        record Guess(Raid r, double s) {}
        List<Guess> out = new ArrayList<>();
        Bot.Lane Ln = new Bot.Lane(S, 1 - p.team);
        Map<Integer, Double> known = new LinkedHashMap<>();
        List<Idea> list = new ArrayList<>();
        for (Mob k : KINDS) {
            int have = p.level(k), aim = aim(k);
            for (int l : aim > have ? new int[] {have, aim} : new int[] {have}) if (l > 0) for (int rows : new int[] {1, 2, 4}) for (int wit : new int[] {0, 2}) list.add(new Idea(k, l, null, wit, rows, wait));
        }
        for (Mob[] z : PAIRS) {
            int l = aim(z[0]);
            if (p.level(z[1]) > 0 && l > 0) for (int rows : new int[] {1, 2, 4}) list.add(new Idea(z[0], l, z[1], 0, rows, wait));
        }
        for (Idea q : list) {
            Raid r = raid(q, all);
            if (r == null) continue;
            double hp = 0, dealt = 0;
            Map<Integer, Integer> crowd = new LinkedHashMap<>(); // кто идёт первой волной от всех сразу: вид и уровень
            for (Game.Volley v : r.volleys) for (Mob k : v.waves().get(0)) crowd.merge(k.ordinal() * 10 + v.lv()[k.ordinal()], 1, Integer::sum);
            for (Map.Entry<Integer, Integer> e : crowd.entrySet()) {
                Mob k = Mob.values()[e.getKey() / 10];
                int l = e.getKey() % 10, n = e.getValue();
                double h = n * Bot.health(k, l), g = known.computeIfAbsent(e.getKey() * 100 + n, x -> margin(Ln, 1 - p.team, k, l, n, 0));
                hp += h;
                dealt += Math.min(g, 4) * h;
            }
            if (dealt / hp > 2.4) continue;
            out.add(new Guess(r, hp / (dealt + 0.15 * hp) / Math.pow(r.coins + r.exp * 2 + 300, 0.45)));
        }
        out.sort(Comparator.comparingDouble(g -> -g.s));
        List<Raid> r = new ArrayList<>();
        for (Guess g : out) if (r.size() < TRY) r.add(g.r);
        return r;
    }

    /** Перебирает атаки, проигрывает каждую на копии дороги врага, для лучших добавляет в расчёт его ответ и бьёт, если всё равно проходит. */
    private void plan(List<Nightmare> all) {
        raidAt = S.t + Rules.ticks(EVERY);
        int et = 1 - p.team;
        double goal = goal(), inc = 0;
        for (Nightmare q : all) inc += q.income();
        boolean late = S.o.when.at - S.fightTime() < 330 || this.goal >= PLAN.length;
        List<Raid> near = ideas(all, SOON), far = p.mine >= 3 ? ideas(all, LONG) : List.of();
        if (near.isEmpty() && far.isEmpty()) return;
        planning = true;
        Game base = S.draft(et, false); // один снимок дороги снимаем здесь, а копии для каждой пробы делаются уже в стороне
        double[] now = purse(ANSWER), then = purse(ANSWER + LONG * 0.8);
        double income = inc;
        ask(() -> {
            Raid[] push = new Raid[1];
            Raid a = best(base, et, near, goal, WORTH, now, push);
            if (a == null || a.damage < goal && !far.isEmpty()) a = or(a, best(base, et, far, goal, 1.05, then, null));
            return a != null ? a : push[0];
        }, b -> {
            planning = false;
            if (b == null || S.phase == Game.Phase.END) return;
            double part = b.damage / goal;
            if (b.damage > 0 && part < 1 && !late && b.coins + b.exp * KEEN > part * PRICE * 60 * income) return;
            Strike z = new Strike();
            z.raid = b;
            for (int i = 0; i < b.who.size(); i++) {
                Nightmare q = b.who.get(i);
                Game.Volley v = b.volleys.get(i);
                for (Mob k : Mob.SENDABLE) while (q.p.level(k) < v.lv()[k.ordinal()]) if (S.unlock(q.p, k) != null) break;
                boolean ok = true;
                double need = 0, got = 0; // первую волну пускаем, когда дохода хватит и на остальные
                for (int j = 0; j < v.waves().size(); j++) {
                    for (Mob k : v.waves().get(j)) ok &= q.p.level(k) > 0;
                    if (!ok) break;
                    need += S.price(q.p, v.waves().get(j));
                    got = Math.max(got, need - q.income() * 15 * j);
                }
                if (!ok) continue;
                z.waves.put(q, new ArrayDeque<>(v.waves()));
                z.fund.put(q, got);
                q.strike = z;
            }
            z.till = S.t + Rules.ticks(b.idea.hold + 30);
            if (b.damage > 0 && judgeAt < 0) {
                judgeAt = z.till + Rules.ticks(200);
                before = dealt();
                hoped = Math.min(goal, b.damage);
            }
        });
    }

    private static Raid or(Raid a, Raid b) {
        return b != null ? b : a;
    }

    /** Лучшая из атак, у которой и после ответа врага останется хотя бы доля worth. push: сюда нажим, если пролома нет. */
    private Raid best(Game base, int et, List<Raid> ideas, double goal, double worth, double[] purse, Raid[] push) {
        List<Raid> r = new ArrayList<>();
        for (Raid q : ideas) {
            Game.Fate f = base.draft(et, false).play(et, q.volleys, p.id, 1 / 1.05, 15, 330, goal * 1.45);
            if (f.damage() > goal * Math.min(worth, 0.15)) r.add(new Raid(q.idea, q.who, q.volleys, q.coins, q.exp, f.damage()));
        }
        r.sort(Comparator.comparingDouble(q -> -score(q, goal)));
        Map<Integer, Integer> kinds = new LinkedHashMap<>(); // дешёвое легко отбить, поэтому смотрим лучших каждого вида, а не просто лучших
        Raid best = null;
        double gain = 0;
        int n = 0;
        for (Raid q : r) {
            if (n >= CHECK) break;
            if (kinds.merge(q.idea.a.ordinal() * 20 + (q.idea.b == null ? 0 : q.idea.b.ordinal()), 1, Integer::sum) > 2) continue;
            n++;
            double[] z = answered(base.draft(et, false), et, new double[] {purse[0], purse[1] + q.coins * 0.2}, q, goal * 1.45);
            Raid w = new Raid(q.idea, q.who, q.volleys, q.coins, q.exp, z[0]);
            if (z[0] > goal * worth && (best == null || score(w, goal) > score(best, goal))) best = w;
            if (push == null || q.exp > 0 || q.idea.rows > 1) continue;
            double xp = 0; // нажим: замок не возьмём, но враг потратит на оборону больше, чем мы на волну
            for (Game.Volley v : q.volleys) for (Mob k : v.waves().get(0)) xp += k.xp[v.lv()[k.ordinal()] - 1];
            double g = z[1] - Math.max(q.coins * 0.3, q.coins - 2 * xp * S.o.pricing.mul);
            if (g > gain) {
                gain = g;
                push[0] = new Raid(new Idea(q.idea.a, q.idea.la, q.idea.b, q.idea.wit, 1, 20), q.who, q.volleys, q.coins, 0, 0);
            }
        }
        return best;
    }

    private static double score(Raid q, double goal) {
        double part = Math.min(1.4, q.damage / goal);
        return part / Math.pow(q.coins + q.exp * 2 + 300, 0.6) * (part >= 1 ? 3 : 1);
    }

    /** Враг увидит волну и потратит на неё свои монеты: покупаем за него лучшее и смотрим, что от атаки останется. Возвращает урон и сколько он истратил. */
    private double[] answered(Game d, int team, double[] purse, Raid q, double enough) {
        Game.Gamer e = d.players.get((int) purse[0]);
        e.coins = purse[1];
        Map<Mob, Bot.Threat> g = new LinkedHashMap<>();
        for (Game.Volley v : q.volleys) for (List<Mob> w : v.waves()) for (Mob k : w) {
            Bot.Threat z = g.computeIfAbsent(k, x -> new Bot.Threat(k, v.lv()[k.ordinal()], 0));
            z.n++;
            z.health += Bot.health(k, z.lv);
            z.from = 40;
        }
        List<Bot.Threat> list = new ArrayList<>(g.values());
        for (int i = 0; i < 25; i++) {
            Bot.Lane Ln = new Bot.Lane(d, team);
            boolean held = true;
            for (Bot.Threat z : list) held &= margin(d, Ln, team, z.k, z.lv, Math.min(Rules.WAVE * q.who.size(), z.n), 40) > 1.5;
            if (held) break;
            Bot.Offer a = pick(d, e, list, e.coins);
            if (a == null || a.lv().cost > e.coins || !apply(d, e, a)) break;
        }
        double spent = purse[1] - e.coins;
        return new double[] {d.play(team, q.volleys, q.volleys.get(0).owner(), 1, 15, 330, enough).damage(), spent};
    }

    /** Фарм: каждые 15 секунд самая выгодная по опыту волна. Мобов дороже добавляет, только если опыт с них недорог. */
    private void farm() {
        if (goal >= PLAN.length) return; // учиться больше нечему: монеты копятся на удар
        double bud = p.coins - save;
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
            if (d > bud * 0.8 || d > (u.xp[p.level(u) - 1] - bx) * THRIFT) break;
            q.set(i, u);
            bud -= d;
        }
        S.send(p, q);
    }

    // ---------- зелья ----------

    private void potions() {
        if (S.t < p.potionAt || S.phase == Game.Phase.PREP) return;
        double L = S.track.length;
        if (!squad().get(0).leaks.isEmpty()) {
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
