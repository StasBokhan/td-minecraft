package td.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Правила матча без единого упоминания Bukkit: монеты, мобы, башни, зелья, Армагеддон.
 * Один вызов tick() это 1/20 секунды, расстояния в блоках вдоль дороги.
 * Состояние меняют только tick() и команды игроков. Всё, что надо показать, складывается в events.
 */
public final class Game {
    public enum Phase { PREP, PLAY, ARMA, END }

    /** Почему команда не выполнена. null у команды значит «выполнено». */
    public enum Deny {
        COINS("Не хватает монет"),
        EXP("Не хватает опыта"),
        ORDER("Мобы открываются по очереди: сначала предыдущий"),
        COOLDOWN("Ещё не перезарядилось"),
        NEAR("Слишком близко к такой же башне"),
        ONE("Такая башня может быть только одна"),
        BUSY("Клетка занята"),
        BURNT("Клетка выжжена молнией"),
        SIZE("Эта башня сюда не помещается"),
        PHASE("Бой ещё не начался"),
        LOCKED("Сначала открой за опыт"),
        MAX("Уже максимум"),
        PATH("Выбери ветку прокачки"),
        OWNER("Это башня напарника"),
        EMPTY("Волна пустая"),
        IMMUNE("Этим его не взять"),
        CHARGE("Способность ещё не заряжена: бей мобов"),
        FAR("Рядом нет мобов"),
        END("Матч окончен"),
        NONE("Такого уже нет");

        public final String text;

        Deny(String text) {
            this.text = text;
        }
    }

    /** Место за столом: команда, человек или бот. */
    public record Seat(int team, boolean bot, int level, String name) {}

    public static final class Options {
        public Track track = Track.ISLANDS;
        public Rules.Pricing pricing = Rules.Pricing.DOUBLE;
        public Rules.Arma arma = Rules.Arma.RANDOM;
        public Rules.When when = Rules.When.LATE;
        public int seed = (int) System.nanoTime();
        public List<Seat> seats = new ArrayList<>();
        /** Где бот «Кошмар» считает свои атаки. null: прямо в тике, так матч повторяется до мелочей. */
        public java.util.concurrent.Executor mind;
    }

    /** Игрок или бот. */
    public static final class Gamer {
        public final int id, team, level;
        public final boolean bot;
        public String name;
        public double coins, exp;
        /** Ступень шахты, лука и меча. */
        public int mine, bow, sword;
        /** Купленные способности и выбранные для меча и лука. */
        public final boolean[] skills = new boolean[Skill.values().length];
        public Skill blade = Skill.FROST, shot = Skill.GATLING;
        /** Заряд меча и лука в попаданиях. */
        public final int[] hits = new int[2];
        /** До какого тика строчит Пулемёт. */
        public int gatling;
        /** Открытый уровень каждого моба, 0 = закрыт. */
        public final int[] lv = new int[Mob.values().length];
        public final boolean[] potions = new boolean[Potion.values().length];
        /** Тики, когда снова можно отправить волну, кинуть зелье, выстрелить, ударить. */
        public int sendAt, potionAt, shootAt, hitAt;
        public List<Mob> last = List.of();
        /** Чем кончилась последняя волна, в которой погибли все. */
        public Wave done;
        // статистика
        public double gotExp, damage, castle, earned;
        public int kills, sent, built;
        Bot brain;
        Nightmare mind;

        Gamer(int id, Seat s) {
            this.id = id;
            team = s.team;
            bot = s.bot;
            level = s.level;
            name = s.name;
            lv[Mob.ZOMBIE.ordinal()] = 1;
            for (Skill k : Skill.values()) skills[k.ordinal()] = k.cost == 0;
        }

        public int level(Mob m) {
            return lv[m.ordinal()];
        }

        public boolean has(Potion p) {
            return potions[p.ordinal()];
        }

        public boolean has(Skill k) {
            return skills[k.ordinal()];
        }

        public Skill skill(boolean sword) {
            return sword ? blade : shot;
        }
    }

    /** Отправленная волна: сколько мобов ещё живо и что они принесли хозяину. */
    public static final class Wave {
        public final int owner, size;
        public double exp, damage;
        int left;

        Wave(int owner, int size) {
            this.owner = owner;
            this.size = left = size;
        }
    }

    /** Шипы на участке дороги. */
    public static final class Thorns {
        public final int until, owner;
        public final double a, b, dps;

        Thorns(double a, double b, double dps, int until, int owner) {
            this.a = a;
            this.b = b;
            this.dps = dps;
            this.until = until;
            this.owner = owner;
        }
    }

    /** Моб на дороге. s: сколько блоков прошёл, side: сдвиг поперёк дороги. */
    public static final class Unit implements Cloneable {
        public final int id, team, owner, lv;
        public final Mob kind;
        public double hp, max, s, before, side;
        public boolean dead, foot, givesExp = true;
        /** До какого тика действует: лёд, оглушение, защита от оглушения, огонь, яд. */
        public int slow, stun, free, burn, poison;
        /** Какое по счёту деление слизня и когда моба последний раз ранили. */
        public int gen, hit = -99;
        double burnDps;
        int burnBy = -1, poisonBy = -1, ignited = -999, attackAt, summonAt, eatAt, healAt, healed = -999, cure;
        /** До этого тика ведьма сбита ударом и не бросает зелья. */
        public int hush;
        /** Волна, с которой пришёл. null: ничья волна или черновик. */
        Wave wave;

        Unit(int id, int team, Mob kind, int lv, int owner) {
            this.id = id;
            this.team = team;
            this.kind = kind;
            this.lv = lv;
            this.owner = owner;
        }

        Unit copy() {
            try {
                Unit u = (Unit) clone();
                u.wave = null; // счёт волны ведёт только настоящий матч
                return u;
            } catch (CloneNotSupportedException e) {
                throw new IllegalStateException(e);
            }
        }

        public boolean boss() {
            return kind == Mob.WITHER;
        }

        /** Верхом ли скелет сейчас. */
        public boolean mounted() {
            return kind.mount > 0 && lv >= kind.mount && !foot;
        }

        public boolean can(Tag tag) {
            return kind.can(lv, tag) || tag == Tag.MINE && foot;
        }
    }

    /** Построенная башня. */
    public static final class Built {
        public final int id, spot, owner;
        public final Tower kind;
        public int lv = 1, path, spent, kills;
        public double damage;
        /** Заряд Пиявки в тиках. */
        public int charge;
        int wait = 10;
        byte[] cover;
        long coverKey = -1;
        /** Первый и последний участок дороги, до которого башня достаёт. */
        int from, to;

        Built(int id, Tower kind, int spot, int owner, int spent) {
            this.id = id;
            this.kind = kind;
            this.spot = spot;
            this.owner = owner;
            this.spent = spent;
        }

        public Lv now() {
            return kind.at(lv, path);
        }

        Built copy() {
            Built w = new Built(id, kind, spot, owner, spent);
            w.lv = lv;
            w.path = path;
            w.charge = charge;
            w.wait = wait;
            w.cover = cover;
            w.coverKey = coverKey;
            w.from = from;
            w.to = to;
            return w;
        }
    }

    public static final class Mine {
        public final int id, tower, owner;
        public final double s, side, dmg, blast;
        boolean gone;

        Mine(int id, int tower, int owner, double s, double side, double dmg, double blast) {
            this.id = id;
            this.tower = tower;
            this.owner = owner;
            this.s = s;
            this.side = side;
            this.dmg = dmg;
            this.blast = blast;
        }
    }

    /** Зелье, которое сейчас действует на участке дороги от a до b. */
    public static final class Cloud {
        public final int id, since, until, owner;
        public final Potion kind;
        public final double a, b;
        int hits;

        Cloud(int id, Potion kind, double a, double b, int since, int until, int owner) {
            this.id = id;
            this.kind = kind;
            this.a = a;
            this.b = b;
            this.since = since;
            this.until = until;
            this.owner = owner;
        }
    }

    /** Команда: замок, её дорога и всё, что на ней. */
    public static final class Team {
        public final int id;
        public double hp = Rules.CASTLE;
        public List<Unit> mobs = new ArrayList<>();
        public final List<Built> towers = new ArrayList<>();
        public List<Mine> mines = new ArrayList<>();
        public List<Cloud> clouds = new ArrayList<>();
        public final List<Thorns> thorns = new ArrayList<>();
        /** Клетки, выжженные молнией Армагеддона. */
        public final List<Integer> burnt = new ArrayList<>();
        final int[] guard = new int[2];
        /** Растёт при каждой постройке и сносе: по нему сбрасывается расчёт линии огня. */
        int version = 1;

        Team(int id) {
            this.id = id;
        }

        public Built tower(int id) {
            for (Built w : towers) if (w.id == id) return w;
            return null;
        }

        public Unit unit(int id) {
            for (Unit m : mobs) if (m.id == id && !m.dead) return m;
            return null;
        }

        public Built at(int spot) {
            for (Built w : towers) if (w.spot == spot) return w;
            return null;
        }

        void each(Consumer<Unit> f) {
            // по снимку: половинки слизня не получают тот же взрыв ещё раз
            for (int i = 0, n = mobs.size(); i < n; i++) if (!mobs.get(i).dead) f.accept(mobs.get(i));
        }
    }

    private record Spawn(int at, int team, Mob kind, int lv, int owner, Wave wave) {}

    private enum Late { BOMB, BITE, KAMIKAZE, ROCKET, BULLET }

    private record Blow(int at, int team, Late kind, int target, double s, double side, double dmg, double splinters, double blast, double stun, int owner, int tower) {}

    public final Options o;
    public final Track track;
    public final List<Gamer> players = new ArrayList<>();
    public final Team[] teams = {new Team(0), new Team(1)};
    /** События тика для показа. У черновика бота список всегда пустой. */
    public List<Ev> events = new ArrayList<>();
    /** Тик матча и тик начала боя. */
    public int t, t0 = -1;
    public Phase phase = Phase.PREP;
    /** Кто победил: 0, 1 или 2 = ничья. */
    public int winner = -1;
    public Rules.Arma arma;
    private int rng, ids = 1, armaAt, armaCount;
    private List<Spawn> spawns = new ArrayList<>();
    private List<Blow> blows = new ArrayList<>();

    public Game(Options o) {
        this.o = o;
        track = o.track;
        rng = o.seed;
        for (Seat s : o.seats) {
            Gamer p = new Gamer(players.size(), s);
            p.coins = o.pricing.coins;
            p.exp = o.pricing.exp;
            players.add(p);
        }
    }

    // ---------- справочное ----------

    /** Случайное число 0..1. Одинаковое зерно даёт одинаковый матч. */
    double rnd() {
        int a = rng += 0x6D2B79F5, x = (a ^ a >>> 15) * (1 | a);
        x = x + (x ^ x >>> 7) * (61 | x) ^ x;
        return ((x ^ x >>> 14) & 0xFFFFFFFFL) / 4294967296.0;
    }

    int state() {
        return rng;
    }

    public double income(Gamer p) {
        return Rules.MINE[p.mine] * o.pricing.mul;
    }

    /** Сколько секунд идёт бой. */
    public double fightTime() {
        return t0 < 0 ? 0 : (t - t0) / (double) Rules.TPS;
    }

    public boolean fighting() {
        return phase == Phase.PLAY || phase == Phase.ARMA;
    }

    public Track.Spot spot(int i) {
        return track.spots.get(i);
    }

    /** Варианты улучшения: ветка и её следующий уровень. */
    public record Next(int path, Lv lv) {}

    public static List<Next> nexts(Built w) {
        Tower k = w.kind;
        int b = k.base.length;
        if (w.lv >= k.maxLevel()) return List.of();
        if (w.lv < b) return List.of(new Next(0, k.at(w.lv + 1, 0)));
        if (w.path == 0) return List.of(new Next(1, k.at(w.lv + 1, 1)), new Next(2, k.at(w.lv + 1, 2)));
        return List.of(new Next(w.path, k.at(w.lv + 1, w.path)));
    }

    // ---------- зона действия ----------

    /** По точкам дороги с шагом полблока: 1 = башня достаёт воздух, 2 = достаёт землю с учётом линии огня. */
    public byte[] coverage(int team, int spot, Tower k, Lv c, int self) {
        if (!k.los) return track.reach(spot, c.range);
        Track.Spot me = spot(spot);
        double x = me.cx(), y = me.cy(), r2 = c.range * c.range;
        List<double[]> walls = new ArrayList<>();
        long key = spot * 100L + Math.round(c.range), near = 0; // соседи складываются без порядка: важно, кто стоит, а не когда построен
        for (Built w : teams[team].towers) {
            if (w.id == self || w.spot == spot) continue;
            Track.Spot s = spot(w.spot);
            if (Math.hypot(s.cx() - x, s.cy() - y) >= c.range + 3) continue;
            walls.add(new double[] {s.cx(), s.cy(), s.size() / 2.0 - 0.4});
            long h = (w.spot + 1) * 0x9E3779B97F4A7C15L;
            near += h ^ h >>> 29;
        }
        byte[] ready = track.sight.get(key * 0x100000001B3L ^ near);
        if (ready != null) return ready;
        byte[] out = new byte[track.n];
        for (int i = 0; i < track.n; i++) {
            double dx = track.px[i] - x, dy = track.py[i] - y;
            if (dx * dx + dy * dy > r2) continue;
            boolean clear = true;
            for (double[] w : walls) {
                if (crosses(x, y, dx, dy, w)) {
                    clear = false;
                    break;
                }
            }
            out[i] = (byte) (clear ? 3 : 1);
        }
        if (track.sight.size() > 20000) track.sight.clear();
        track.sight.put(key * 0x100000001B3L ^ near, out);
        return out;
    }

    private static boolean crosses(double x, double y, double dx, double dy, double[] w) {
        double t0 = 0, t1 = 1;
        for (int i = 0; i < 2; i++) {
            double p = i == 0 ? x : y, d = i == 0 ? dx : dy, a = w[i] - w[2] - p, b = w[i] + w[2] - p;
            if (Math.abs(d) < 1e-6) {
                if (a > 0 || b < 0) return false;
                continue;
            }
            double u = a / d, v = b / d;
            if (u > v) {
                double q = u;
                u = v;
                v = q;
            }
            t0 = Math.max(t0, u);
            t1 = Math.min(t1, v);
            if (t0 > t1) return false;
        }
        return true;
    }

    public byte[] cover(int team, Built w) {
        long key = w.lv * 10L + w.path + (w.kind.los ? teams[team].version * 1000L : 0);
        if (w.coverKey != key) {
            w.cover = coverage(team, w.spot, w.kind, w.now(), w.id);
            w.coverKey = key;
            w.from = w.cover.length;
            w.to = -1;
            for (int i = 0; i < w.cover.length; i++) if (w.cover[i] != 0) {
                w.from = Math.min(w.from, i);
                w.to = i;
            }
        }
        return w.cover;
    }

    // ---------- команды игроков ----------

    public Deny canBuild(Gamer p, int spot, Tower k) {
        Team T = teams[p.team];
        if (phase == Phase.END) return Deny.END;
        if (spot < 0 || spot >= track.spots.size() || spot(spot).size() != k.size) return Deny.SIZE;
        if (T.burnt.contains(spot)) return Deny.BURNT;
        if (T.at(spot) != null) return Deny.BUSY;
        if (k.one) for (Built w : T.towers) if (w.kind == k && w.owner == p.id) return Deny.ONE;
        if (k.near > 0) {
            Track.Spot me = spot(spot);
            for (Built w : T.towers) {
                if (w.kind != k) continue;
                Track.Spot q = spot(w.spot);
                if (Math.hypot(q.cx() - me.cx(), q.cy() - me.cy()) < k.near - 0.01) return Deny.NEAR;
            }
        }
        return p.coins < k.base[0].cost ? Deny.COINS : null;
    }

    public Deny build(Gamer p, int spot, Tower k) {
        Deny no = canBuild(p, spot, k);
        if (no != null) return no;
        Team T = teams[p.team];
        int c = k.base[0].cost;
        p.coins -= c;
        p.built++;
        Built w = new Built(ids++, k, spot, p.id, c);
        T.towers.add(w);
        T.version++;
        events.add(new Ev(Ev.Type.BUILT, p.team).tower(w).player(p.id));
        return null;
    }

    public Deny upgrade(Gamer p, int tower, int path) {
        if (phase == Phase.END) return Deny.END;
        Built w = teams[p.team].tower(tower);
        if (w == null) return Deny.NONE;
        List<Next> list = nexts(w);
        if (list.isEmpty()) return Deny.MAX;
        Next n = null;
        for (Next q : list) if (q.path == path) n = q;
        if (n == null && list.size() == 1) n = list.get(0);
        if (n == null) return Deny.PATH;
        if (p.coins < n.lv.cost) return Deny.COINS;
        p.coins -= n.lv.cost;
        w.lv++;
        w.path = n.path;
        w.spent += n.lv.cost;
        events.add(new Ev(Ev.Type.UPGRADED, p.team).tower(w).player(p.id));
        return null;
    }

    public Deny sell(Gamer p, int tower) {
        if (phase == Phase.END) return Deny.END;
        Team T = teams[p.team];
        Built w = T.tower(tower);
        if (w == null) return Deny.NONE;
        if (w.owner != p.id) return Deny.OWNER;
        p.coins += Math.round(w.spent * Rules.SELL);
        drop(T, w);
        events.add(new Ev(Ev.Type.SOLD, p.team).tower(w).player(p.id));
        return null;
    }

    private void drop(Team T, Built w) {
        T.towers.remove(w);
        T.mines.removeIf(m -> m.tower == w.id);
        T.version++;
    }

    public int price(Gamer p, List<Mob> wave) {
        int c = 0;
        for (Mob k : wave) c += k.cost[Math.max(1, p.level(k)) - 1];
        return c;
    }

    /** Сколько опыта принесёт волна, если погибнут все. */
    public int reward(Gamer p, List<Mob> wave) {
        int x = 0;
        for (Mob k : wave) x += k.xp[Math.max(1, p.level(k)) - 1];
        return x * o.pricing.mul;
    }

    public Deny send(Gamer p, List<Mob> wave) {
        if (phase == Phase.END) return Deny.END;
        if (!fighting()) return Deny.PHASE;
        if (t < p.sendAt) return Deny.COOLDOWN;
        List<Mob> q = List.copyOf(wave.subList(0, Math.min(wave.size(), Rules.WAVE)));
        if (q.isEmpty()) return Deny.EMPTY;
        for (Mob k : q) if (p.level(k) == 0) return Deny.LOCKED;
        int c = price(p, q);
        if (p.coins < c) return Deny.COINS;
        p.coins -= c;
        p.sendAt = t + Rules.ticks(Rules.SEND_COOLDOWN);
        p.last = q;
        p.sent += q.size();
        Wave v = new Wave(p.id, q.size());
        for (int i = 0; i < q.size(); i++) spawns.add(new Spawn(t + 4 + i * Rules.SPAWN_GAP, 1 - p.team, q.get(i), p.level(q.get(i)), p.id, v));
        events.add(new Ev(Ev.Type.WAVE, 1 - p.team).player(p.id).count(q.size()));
        return null;
    }

    public Deny unlock(Gamer p, Mob k) {
        if (phase == Phase.END) return Deny.END;
        int l = p.level(k);
        if (k == Mob.WITHER) return Deny.NONE;
        if (l >= 5) return Deny.MAX;
        if (l == 0 && k.before() != null && p.level(k.before()) == 0) return Deny.ORDER;
        if (p.exp < k.exp[l]) return Deny.EXP;
        p.exp -= k.exp[l];
        p.lv[k.ordinal()]++;
        return null;
    }

    /** Сколько опыта нужно, чтобы довести моба до уровня to вместе с теми, кого надо открыть перед ним. */
    public static double course(Gamer p, Mob k, int to) {
        double c = 0;
        for (int l = p.level(k); l < to; l++) c += k.exp[l];
        for (Mob b = k.before(); b != null && p.level(b) == 0; b = b.before()) c += b.exp[0];
        return c;
    }

    /** Открывает по очереди всех, кто стоит перед мобом, и поднимает его до уровня to, пока хватает опыта. */
    public void learn(Gamer p, Mob k, int to) {
        if (k.before() != null && p.level(k.before()) == 0) learn(p, k.before(), 1);
        while (p.level(k) < to) if (unlock(p, k) != null) return;
    }

    public Deny mine(Gamer p) {
        if (phase == Phase.END) return Deny.END;
        if (p.mine >= Rules.MINE.length - 1) return Deny.MAX;
        int c = Rules.MINE_EXP[p.mine + 1];
        if (p.exp < c) return Deny.EXP;
        p.exp -= c;
        p.mine++;
        return null;
    }

    public Deny bow(Gamer p) {
        if (phase == Phase.END) return Deny.END;
        if (p.bow >= Rules.BOW.length - 1) return Deny.MAX;
        int c = Rules.BOW_COST[p.bow + 1];
        if (p.coins < c) return Deny.COINS;
        p.coins -= c;
        p.bow++;
        return null;
    }

    public Deny unlock(Gamer p, Potion k) {
        if (phase == Phase.END) return Deny.END;
        if (p.has(k)) return Deny.MAX;
        if (p.exp < k.exp) return Deny.EXP;
        p.exp -= k.exp;
        p.potions[k.ordinal()] = true;
        return null;
    }

    public Deny drink(Gamer p, Potion k, double at) {
        if (phase == Phase.END) return Deny.END;
        if (!fighting()) return Deny.PHASE;
        if (!p.has(k)) return Deny.LOCKED;
        if (t < p.potionAt) return Deny.COOLDOWN;
        if (p.coins < k.cost) return Deny.COINS;
        p.coins -= k.cost;
        p.potionAt = t + Rules.ticks(Rules.POTION_COOLDOWN);
        int tm = k.defence ? p.team : 1 - p.team;
        double s = Math.max(0, Math.min(track.length, at));
        Cloud c = new Cloud(ids++, k, s - k.length / 2, s + k.length / 2, t, t + Rules.ticks(k.lasts), p.id);
        teams[tm].clouds.add(c);
        events.add(new Ev(Ev.Type.POTION, tm).cloud(c).at(s, 0).player(p.id));
        return null;
    }

    // ---------- меч и лук ----------

    /** Удар или стрела могут прийти чуть раньше срока: связь неровная. Лишний тик вычтется из следующего. */
    private static final int EARLY = 4;

    /** Стрела попала. burst: очередь Пулемёта, у неё нет отката и она не заряжает способность. */
    public Deny shoot(Gamer p, int unit, boolean burst) {
        if (phase == Phase.END) return Deny.END;
        if (!burst && t < p.shootAt - EARLY) return Deny.COOLDOWN;
        Team T = teams[p.team];
        Unit m = T.unit(unit);
        if (m == null) return Deny.NONE;
        if (!burst) p.shootAt = Math.max(t, p.shootAt) + Rules.ticks(Rules.BOW_PERIOD);
        if (!m.can(Tag.BOW)) return Deny.IMMUNE;
        if (!burst) charge(p, false);
        hurt(T, m, burst ? Skill.GATLING.power[p.bow] : Rules.BOW[p.bow], p.id, null);
        return null;
    }

    /** Удар мечом. crit: игрок падает, такой удар сильнее, как в обычном Minecraft. */
    public Deny slash(Gamer p, int unit, boolean crit) {
        if (phase == Phase.END) return Deny.END;
        if (t < p.hitAt - EARLY) return Deny.COOLDOWN;
        Team T = teams[p.team];
        Unit m = T.unit(unit);
        if (m == null) return Deny.NONE;
        p.hitAt = Math.max(t, p.hitAt) + Rules.ticks(Rules.SWORD_PERIOD);
        if (!m.can(Tag.SWORD)) return Deny.IMMUNE;
        charge(p, true);
        events.add(new Ev(Ev.Type.SLASH, p.team).unit(m).player(p.id).flag(crit));
        hurt(T, m, Rules.SWORD[p.sword] * (crit ? Rules.SWORD_CRIT : 1), p.id, null);
        return null;
    }

    private static void charge(Gamer p, boolean sword) {
        int i = sword ? 0 : 1;
        p.hits[i] = Math.min(p.skill(sword).hits, p.hits[i] + 1);
    }

    /** Следующий уровень меча за монеты. */
    public Deny arm(Gamer p) {
        if (phase == Phase.END) return Deny.END;
        if (p.sword >= Rules.SWORD.length - 1) return Deny.MAX;
        int c = Rules.SWORD_COST[p.sword + 1];
        if (p.coins < c) return Deny.COINS;
        p.coins -= c;
        p.sword++;
        return null;
    }

    /** Берёт способность для её оружия, а если её ещё нет, сначала покупает. */
    public Deny learn(Gamer p, Skill k) {
        if (phase == Phase.END) return Deny.END;
        if (!p.has(k)) {
            if (p.coins < k.cost) return Deny.COINS;
            p.coins -= k.cost;
            p.skills[k.ordinal()] = true;
        }
        if (k.blade) p.blade = k;
        else p.shot = k;
        int i = k.blade ? 0 : 1;
        p.hits[i] = Math.min(p.hits[i], k.hits);
        return null;
    }

    /** Включает заряженную способность в точке s своей дороги. unit: в кого целится Снайпер. */
    public Deny use(Gamer p, boolean sword, double s, int unit) {
        if (phase == Phase.END) return Deny.END;
        Skill k = p.skill(sword);
        int lv = sword ? p.sword : p.bow;
        if (p.hits[sword ? 0 : 1] < k.hits) return Deny.CHARGE;
        Team T = teams[p.team];
        double power = k.power[lv], r = k.radius[lv], at = Math.max(0, Math.min(track.length, s));
        Unit aim = T.unit(unit);
        if (k == Skill.SNIPER && aim == null) return Deny.NONE;
        if (k == Skill.SNIPER && !aim.can(k.tag)) return Deny.IMMUNE;
        List<Unit> hit = new ArrayList<>();
        for (Unit m : T.mobs) if (!m.dead && (k == Skill.SNIPER ? m == aim : Math.abs(m.s - at) <= r) && m.can(k.tag)) hit.add(m);
        if (hit.isEmpty() && k != Skill.SPIKES && k != Skill.GATLING && k != Skill.BAZOOKA) return Deny.FAR; // заряд впустую не тратится
        if (k == Skill.SHULKER) hit.sort(Comparator.comparingDouble(m -> Math.abs(m.s - at)));
        p.hits[sword ? 0 : 1] = 0;
        events.add(new Ev(Ev.Type.SKILL, T.id).skill(k).player(p.id).at(at, 0).radius(r).damage(k.lasts[lv]).units(hit).count(Skill.bullets(lv)));
        switch (k) {
            case FROST -> {
                for (Unit m : hit) {
                    stun(m, k.lasts[lv]);
                    m.slow = Math.max(m.slow, t + Rules.ticks(k.lasts[lv] + 2));
                    hurt(T, m, power, p.id, null);
                }
            }
            case FLAME -> {
                for (Unit m : hit) burn(m, power, k.lasts[lv], p.id);
            }
            case QUAKE -> {
                for (Unit m : hit) {
                    stun(m, k.lasts[lv]);
                    hurt(T, m, power, p.id, null);
                }
            }
            case SPIKES -> T.thorns.add(new Thorns(at - r, at + r, power, t + Rules.ticks(k.lasts[lv]), p.id));
            case GATLING -> p.gatling = t + Rules.ticks(k.lasts[lv]);
            case BAZOOKA -> blows.add(new Blow(t + 10, T.id, Late.ROCKET, 0, at, 0, power, 0, r, 0, p.id, -1));
            case SHULKER -> {
                for (int i = 0; i < Skill.bullets(lv); i++) {
                    Unit m = hit.get(i % hit.size());
                    blows.add(new Blow(t + 14, T.id, Late.BULLET, m.id, m.s, m.side, power, 0, 0, 0, p.id, -1));
                }
            }
            case SNIPER -> hurt(T, aim, power, p.id, null);
        }
        return null;
    }

    private void stepThorns(Team T) {
        if (t % 5 == 0) for (Thorns q : T.thorns) T.each(m -> {
            if (!m.kind.fly && m.s >= q.a && m.s <= q.b && m.can(Tag.SWORD)) hurt(T, m, q.dps / 4, q.owner, null);
        });
        T.thorns.removeIf(q -> t >= q.until);
    }

    /** Боты со «Среднего» тоже дерутся мечом: бьют первого на своей дороге по тем же правилам, что и человек, только медленнее. */
    private static final double[] FENCE = {0, 1.4, 1, 0.8};

    private void fence(Gamer p) {
        if (FENCE[p.level] == 0 || t < p.hitAt || teams[p.team].mobs.isEmpty()) return;
        Team T = teams[p.team];
        // умные боты сбивают ведьму раньше, чем она бросит зелье
        Unit m = p.level < 2 ? null : first(T, q -> q.kind == Mob.WITCH && !q.dead && q.s > 6 && t + 20 > q.healAt && patient(T, q) != null);
        if (m == null) m = first(T, q -> !q.dead && q.s > 6 && q.can(Tag.SWORD));
        if (m == null) return;
        slash(p, m.id, false);
        p.hitAt = t + Rules.ticks(FENCE[p.level]);
        if (p.level < 2 || p.hits[0] < p.blade.hits) return;
        int near = 0;
        for (Unit q : T.mobs) if (!q.dead && Math.abs(q.s - m.s) <= p.blade.radius[p.sword] && q.can(p.blade.tag)) near++;
        if (near >= 4) use(p, true, m.s, -1);
    }

    public Deny share(Gamer p, Gamer to, double sum) {
        if (phase == Phase.END) return Deny.END;
        if (to == p || to.team != p.team) return Deny.NONE;
        double n = Math.floor(sum);
        if (!(n > 0) || p.coins < n) return Deny.COINS;
        p.coins -= n;
        to.coins += n;
        return null;
    }

    /** Начать бой, не дожидаясь конца подготовки. Доход за пропущенное время начисляется сразу. */
    public Deny ready() {
        if (phase != Phase.PREP) return Deny.PHASE;
        double left = Math.max(0, Rules.PREP - t / (double) Rules.TPS);
        for (Gamer q : players) q.coins += income(q) * left;
        begin();
        return null;
    }

    /** Закончить матч досрочно. */
    public void finish(int winner) {
        if (phase == Phase.END) return;
        phase = Phase.END;
        this.winner = winner;
        events.add(new Ev(Ev.Type.PHASE, 0));
    }

    private void begin() {
        phase = Phase.PLAY;
        t0 = t;
        events.add(new Ev(Ev.Type.PHASE, 0));
    }

    // ---------- мобы ----------

    private Unit spawn(int team, Mob k, int lv, int owner, Wave wave) {
        Unit m = new Unit(ids++, team, k, lv, owner);
        m.wave = wave;
        m.hp = m.max = k.hp[lv - 1];
        m.side = (rnd() - 0.5) * (track.road - 1.3);
        m.summonAt = t + Rules.ticks(Rules.GIANT_SUMMON);
        teams[team].mobs.add(m);
        return m;
    }

    private void placed(Unit m, double s, double side) {
        m.s = s = Math.max(0, Math.min(track.length, s)); // слизень делится и у самых ворот: дальше дороги нет
        if (s != 0) m.before = s;
        m.side = side;
    }

    private void hurt(Team T, Unit m, double d, int by, Built w) {
        if (m.dead) return;
        double real = Math.min(d, m.hp);
        m.hp -= d;
        m.hit = t;
        if (m.kind == Mob.WITCH && w == null && by >= 0) hush(T, m);
        if (w != null) w.damage += real;
        if (by >= 0) players.get(by).damage += real;
        if (m.hp <= 0) die(T, m, by, w);
    }

    private void die(Team T, Unit m, int by, Built w) {
        if (m.mounted()) { // скелет без скакуна встаёт и идёт дальше
            m.foot = true;
            m.hp = m.max = m.max * Rules.SECOND_LIFE;
            m.burn = m.poison = 0;
            events.add(new Ev(Ev.Type.FALL, T.id).unit(m));
            return;
        }
        m.dead = true;
        double coins = 0;
        if (w != null) w.kills++;
        if (!m.boss() && m.gen == 0) {
            if (m.givesExp && m.owner >= 0) {
                double x = m.kind.xp[m.lv - 1] * o.pricing.mul;
                Gamer q = players.get(m.owner);
                q.exp += x;
                q.gotExp += x;
                if (m.wave != null) m.wave.exp += x;
            }
            if (by >= 0) {
                coins = Rules.killCoins(m.kind, m.lv) * o.pricing.mul;
                Gamer q = players.get(by);
                q.coins += coins;
                q.kills++;
                q.earned += coins;
            }
        }
        events.add(new Ev(Ev.Type.DIE, T.id).unit(m).coins(coins).player(by));
        if (m.kind.split && m.gen < m.lv) {
            double hp = m.max * Rules.SPLIT, edge = track.road / 2.0 - 0.5;
            for (int i = 0; i < 2; i++) {
                Unit h = spawn(T.id, m.kind, m.lv, m.owner, m.wave);
                if (m.wave != null) m.wave.left++;
                h.gen = m.gen + 1;
                h.hp = h.max = hp;
                h.givesExp = false;
                placed(h, Math.max(0, m.s - 0.3 + i * 0.5), Math.max(-edge, Math.min(edge, m.side + (i == 1 ? 0.7 : -0.7))));
                h.slow = m.slow;
                h.ignited = m.ignited;
            }
        }
        if (m.wave == null || --m.wave.left > 0) return;
        players.get(m.wave.owner).done = m.wave;
        events.add(new Ev(Ev.Type.DONE, 1 - T.id).wave(m.wave).player(m.wave.owner));
    }

    private void burn(Unit m, double dps, double lasts, int by) {
        if (!m.can(Tag.MAGE)) return;
        if (m.burn > t && m.burnDps > dps) return;
        m.burnDps = dps;
        m.burn = t + Rules.ticks(lasts);
        m.burnBy = by;
    }

    private void stun(Unit m, double d) {
        if (d == 0 || m.boss() || t < m.free) return;
        m.stun = t + Rules.ticks(d);
        m.free = m.stun + Rules.ticks(Rules.STUN_FREE);
    }

    private void stepMobs(Team T) {
        double L = track.length;
        boolean second = t % Rules.TPS == 0;
        for (int i = 0; i < T.mobs.size(); i++) {
            Unit m = T.mobs.get(i);
            if (m.dead) continue;
            m.before = m.s;
            double v = m.kind.speed[m.lv - 1];
            if (m.stun > t) v = 0;
            else {
                if (m.slow > t) v *= 1 - Rules.ICE_SLOW;
                double sp = 1;
                if (!m.boss()) for (Cloud a : T.clouds) {
                    if (m.s < a.a || m.s > a.b) continue;
                    if (a.kind == Potion.FREEZE && m.can(Tag.FREEZE)) v *= Rules.FREEZE_SPEED;
                    else if (a.kind == Potion.SPEED) sp = Rules.POTION_SPEED;
                }
                v *= sp;
            }
            if (m.s < L) m.s = Math.min(L, m.s + v / Rules.TPS);
            if (m.burn > t) {
                hurt(T, m, m.burnDps / Rules.TPS, m.burnBy, null);
                if (m.dead) continue;
            }
            if (m.poison > t && m.hp > 1) { // яд не добивает
                double d = Math.min(2.0 / Rules.TPS, m.hp - 1);
                m.hp -= d;
                if (m.poisonBy >= 0) players.get(m.poisonBy).damage += d;
            }
            if (second) {
                double rg = m.boss() ? Rules.REGEN_BOSS : m.kind == Mob.GIANT ? Rules.REGEN_GIANT : m.kind.regen > 0 && m.lv >= m.kind.regen ? Rules.REGEN_CREEPER : 0;
                if (rg > 0) m.hp = Math.min(m.max, m.hp + m.max * rg);
            }
            if (m.kind == Mob.GIANT && t >= m.summonAt) {
                m.summonAt = t + Rules.ticks(Rules.GIANT_SUMMON);
                for (int j = 0; j < 2; j++) {
                    Unit z = spawn(T.id, Mob.ZOMBIE, m.lv, m.owner, null);
                    z.givesExp = false;
                    placed(z, Math.max(0, m.s - 0.5), j == 1 ? 1.7 : -1.7);
                }
            }
            if (m.boss()) {
                if (t >= m.eatAt) {
                    m.eatAt = t + Rules.ticks(Rules.BOSS_EATS);
                    eatNearest(T, m.s);
                }
                if (t >= m.summonAt) {
                    m.summonAt = t + Rules.ticks(Rules.BOSS_SUMMONS);
                    for (int j = 0; j < 2; j++) placed(spawn(T.id, Mob.SKELETON, 4, -1, null), Math.max(0, m.s - 1), j == 1 ? 1.7 : -1.7);
                }
                if (m.s >= L) hitCastle(T, T.hp, m);
                continue;
            }
            if (m.s >= L && m.stun <= t && t >= m.attackAt) {
                m.attackAt = t + Rules.ticks(Rules.HIT_RATE);
                hitCastle(T, m.kind.dmg[m.lv - 1] * Math.pow(Rules.SPLIT_HIT, m.gen), m);
            }
        }
        if (t % 5 == 0) for (Unit w : T.mobs) if (!w.dead && w.kind == Mob.WITCH && t >= w.healAt) brew(T, w);
    }

    // ---------- ведьма ----------

    /** Бросает зелье одному мобу и снова варит. */
    private void brew(Team T, Unit w) {
        Unit b = patient(T, w);
        if (b == null) return;
        double d = Math.min(b.max - b.hp, Rules.WITCH_HEAL[w.lv - 1]);
        b.hp += d;
        b.healed = t;
        w.healAt = t + Rules.ticks(Rules.WITCH_EVERY);
        events.add(new Ev(Ev.Type.BREW, T.id).unit(w).units(List.of(b)).damage(d));
    }

    /** Самый раненый рядом. Ведьм она не лечит, а два зелья подряд одному мобу не помогают, сколько бы ведьм ни шло. */
    private Unit patient(Team T, Unit w) {
        Unit b = null;
        for (Unit m : T.mobs) {
            if (m.dead || m.kind == Mob.WITCH || m.boss() || m.hp >= m.max || t - m.healed < Rules.ticks(Rules.WITCH_EVERY) || Math.abs(m.s - w.s) > Rules.WITCH_RANGE) continue;
            if (b == null || m.hp / m.max < b.hp / b.max) b = m;
        }
        return b;
    }

    /** Удар самого игрока, а не башни, сбивает ведьму: какое-то время она не бросает. */
    private void hush(Team T, Unit w) {
        if (w.hush <= t) events.add(new Ev(Ev.Type.HUSH, T.id).unit(w));
        w.hush = t + Rules.ticks(Rules.WITCH_HUSH);
        w.healAt = Math.max(w.healAt, w.hush);
    }

    private void hitCastle(Team T, double d, Unit m) {
        if (phase == Phase.END) return;
        T.hp = Math.max(0, T.hp - d);
        if (m.owner >= 0) players.get(m.owner).castle += d;
        if (m.wave != null) m.wave.damage += d;
        events.add(new Ev(Ev.Type.CASTLE, T.id).unit(m).damage(d));
        if (T.hp <= 0) finish(1 - T.id);
    }

    private void wreck(Team T, Built w, boolean scorch) {
        drop(T, w);
        if (scorch) T.burnt.add(w.spot);
        events.add(new Ev(Ev.Type.LOST, T.id).tower(w).player(w.owner).flag(scorch));
    }

    private void eatNearest(Team T, double s) {
        double[] p = track.at(s);
        Built b = null;
        double bd = Rules.BOSS_REACH;
        for (Built w : T.towers) {
            Track.Spot c = spot(w.spot);
            double d = Math.hypot(c.cx() - p[0], c.cy() - p[1]);
            if (d < bd) {
                bd = d;
                b = w;
            }
        }
        if (b != null) wreck(T, b, false);
    }

    // ---------- зелья ----------

    private void stepClouds(Team T) {
        for (Cloud a : T.clouds) {
            Potion D = a.kind;
            int age = t - a.since;
            Predicate<Unit> inside = m -> !m.dead && !m.boss() && m.s >= a.a && m.s <= a.b;
            switch (D) {
                case INFERNO -> T.each(m -> {
                    if (inside.test(m) && m.can(Tag.INFERNO)) hurt(T, m, D.dmg / Rules.TPS, a.owner, null);
                });
                case METEOR -> {
                    if (age % Rules.ticks(D.lasts / D.hits) == 5 && a.hits < D.hits) {
                        a.hits++;
                        T.each(m -> {
                            if (inside.test(m) && m.can(Tag.METEOR)) hurt(T, m, D.dmg, a.owner, null);
                        });
                    }
                }
                case STORM -> {
                    if (age % Rules.ticks(D.lasts / D.hits) == 5 && a.hits < D.hits) {
                        a.hits++;
                        List<Unit> c = new ArrayList<>();
                        for (Unit m : T.mobs) if (inside.test(m) && m.can(Tag.STORM)) c.add(m);
                        if (!c.isEmpty()) {
                            c.sort(Comparator.comparingDouble(m -> -m.hp));
                            Unit m = c.get(0);
                            events.add(new Ev(Ev.Type.SKY, T.id).unit(m));
                            hurt(T, m, D.dmg, a.owner, null);
                        }
                    }
                }
                case HEAL -> {
                    if (age % Rules.TPS == 5) for (Unit m : T.mobs) if (inside.test(m) && (m.cure == 0 || m.cure == a.id)) { // каждого моба зелье лечит только один раз
                        m.cure = a.id;
                        m.hp = Math.min(m.max, m.hp + m.max * Rules.POTION_HEAL);
                    }
                }
                default -> { }
            }
        }
        T.clouds.removeIf(a -> t >= a.until);
    }

    // ---------- башни ----------

    private void stepTowers(Team T) {
        for (Built w : T.towers) {
            if (w.kind == Tower.LEECH) {
                leech(T, w);
                continue;
            }
            if (w.wait > 0) {
                w.wait--;
                continue;
            }
            Lv c = w.now();
            if (c.mines > 0) { // мины ставятся и без врагов
                byte[] cv = cover(T.id, w);
                int have = 0;
                for (Mine m : T.mines) if (m.tower == w.id) have++;
                if (have < Rules.MINE_CAP[c.mines - 1]) {
                    for (int tr = 0; tr < 12; tr++) {
                        int n = (int) Math.floor(rnd() * track.n);
                        if ((cv[n] & 2) == 0) continue;
                        Mine m = new Mine(ids++, w.id, w.owner, n / 2.0, (rnd() - 0.5) * (track.road - 1.4), c.dmg, c.blast);
                        T.mines.add(m);
                        break;
                    }
                    w.wait = Rules.ticks(c.period) - 1;
                }
                continue;
            }
            if (T.mobs.isEmpty()) continue;
            byte[] cv = cover(T.id, w);
            if (away(T, w)) continue;
            boolean air = w.kind.air || c.air;
            Predicate<Unit> sees = m -> {
                if (m.dead) return false;
                int v = cv[(int) Math.round(m.s * 2)];
                return (m.kind.fly ? air && (v & 1) != 0 : (v & 2) != 0) && m.can(w.kind.tag);
            };
            boolean fired = false;
            if (w.kind.pulse) fired = pulse(T, w, c, sees);
            else {
                Unit m = null;
                if (w.kind == Tower.ZEUS) m = first(T, w, q -> q.kind == Mob.GIANT && sees.test(q));
                if (m == null) m = first(T, w, sees);
                if (m != null) {
                    fired = true;
                    fire(T, w, c, m, sees);
                }
            }
            if (fired) w.wait = Math.max(1, Rules.ticks(c.period)) - 1;
        }
        // стражи замка
        if (phase != Phase.ARMA) for (int i = 0; i < 2; i++) {
            if (T.guard[i] > 0) {
                T.guard[i]--;
                continue;
            }
            Unit m = first(T, q -> !q.dead && q.s > track.length - Rules.GUARD_RANGE && q.can(Tag.ARROW));
            if (m != null) {
                events.add(new Ev(Ev.Type.GUARD, T.id).unit(m).count(i));
                hurt(T, m, Rules.GUARD_DMG, -1, null);
                T.guard[i] = Rules.ticks(Rules.GUARD_PERIOD) - 1;
            }
        }
    }

    private static Unit first(Team T, Predicate<Unit> f) {
        for (Unit m : T.mobs) if (f.test(m)) return m;
        return null;
    }

    /** Никто из мобов ещё не дошёл до башни или все уже прошли. Мобы стоят по порядку, впереди идущие первыми. */
    private static boolean away(Team T, Built w) {
        return T.mobs.get(0).s * 2 + 1 < w.from || T.mobs.get(T.mobs.size() - 1).s * 2 - 1 > w.to;
    }

    private static Unit first(Team T, Built w, Predicate<Unit> f) {
        for (Unit m : T.mobs) {
            if (m.s * 2 + 1 < w.from) break;
            if (m.s * 2 - 1 <= w.to && f.test(m)) return m;
        }
        return null;
    }

    private static List<Unit> firsts(Team T, Built w, int n, Predicate<Unit> f) {
        List<Unit> list = new ArrayList<>();
        for (Unit m : T.mobs) {
            if (list.size() >= n || m.s * 2 + 1 < w.from) break;
            if (m.s * 2 - 1 <= w.to && f.test(m)) list.add(m);
        }
        return list;
    }

    private boolean pulse(Team T, Built w, Lv c, Predicate<Unit> sees) {
        List<Unit> list = firsts(T, w, Integer.MAX_VALUE, sees), hit = new ArrayList<>();
        if (list.isEmpty()) return false;
        for (Unit m : list) {
            switch (w.kind) {
                case MAGE -> {
                    if (t - m.ignited < Rules.ticks(c.period) - 1) continue; // Маги рядом не складываются
                    m.ignited = t;
                    hit.add(m);
                    burn(m, c.fire, c.lasts, w.owner);
                    hurt(T, m, c.dmg, w.owner, w);
                }
                case ICE -> {
                    m.slow = t + Rules.ticks(Rules.ICE_LASTS);
                    hit.add(m);
                }
                case POISON -> {
                    hit.add(m);
                    if (c.poison > 0) {
                        m.poison = Math.max(m.poison, t + Rules.ticks(c.lasts));
                        m.poisonBy = w.owner;
                    }
                    hurt(T, m, c.dmg, w.owner, w);
                }
                default -> { // землетряс
                    hit.add(m);
                    stun(m, c.stun);
                    hurt(T, m, c.dmg, w.owner, w);
                }
            }
        }
        int n = hit.size();
        if (c.balls) {
            Unit m = list.get((int) Math.floor(rnd() * list.size()));
            if (!m.dead) {
                events.add(new Ev(Ev.Type.BALL, T.id).tower(w).unit(m));
                hurt(T, m, 5 + rnd() * 10, w.owner, w);
                n++;
            }
        }
        if (n > 0) events.add(new Ev(Ev.Type.PULSE, T.id).tower(w).units(hit));
        return n > 0 || w.kind == Tower.ICE;
    }

    private void fire(Team T, Built w, Lv c, Unit m, Predicate<Unit> sees) {
        switch (w.kind) {
            case ARCHER, TURRET -> {
                if (c.blast > 0) { // взрывная стрела
                    events.add(new Ev(Ev.Type.ARROW, T.id).tower(w).unit(m).flag(true).radius(c.blast));
                    double s = m.s;
                    T.each(q -> {
                        if (Math.abs(q.s - s) <= c.blast && q.can(Tag.ARROW)) {
                            burn(q, Rules.ARROW_FIRE, Rules.ARROW_FIRE_LASTS, w.owner);
                            hurt(T, q, c.dmg, w.owner, w);
                        }
                    });
                    break;
                }
                if (c.ricochet > 0) {
                    double d = c.dmg / c.ricochet, s = m.s;
                    List<Unit> list = new ArrayList<>(List.of(m));
                    for (Unit q : T.mobs) {
                        if (list.size() >= c.ricochet) break;
                        if (q != m && !q.dead && Math.abs(q.s - s) <= 5 && q.can(Tag.ARROW)) list.add(q);
                    }
                    events.add(new Ev(Ev.Type.ARROW, T.id).tower(w).unit(m).units(list));
                    for (Unit q : list) hurt(T, q, d, w.owner, w);
                    break;
                }
                double d = c.dmg / c.shots;
                List<Unit> list = firsts(T, w, c.shots, sees);
                for (int i = 0; i < c.shots; i++) {
                    Unit q = i < list.size() && !list.get(i).dead ? list.get(i) : null;
                    if (q == null) for (Unit z : list) if (!z.dead) {
                        q = z;
                        break;
                    }
                    if (q == null) break;
                    events.add(new Ev(Ev.Type.ARROW, T.id).tower(w).unit(q).flag(c.fire > 0).count(i));
                    if (c.fire > 0) burn(q, Rules.ARROW_FIRE, Rules.ARROW_FIRE_LASTS, w.owner);
                    hurt(T, q, d, w.owner, w);
                }
            }
            case ARTILLERY -> {
                double v = m.stun > t ? 0 : (m.s - m.before) * Rules.TPS, s = Math.min(track.length, m.s + v * 0.7);
                events.add(new Ev(Ev.Type.BOMB, T.id).tower(w).unit(m).at(s, m.side));
                blows.add(new Blow(t + Rules.ticks(0.7), T.id, Late.BOMB, 0, s, m.side, c.dmg, c.splinters, c.blast > 0 ? c.blast : 1.2, c.stun, w.owner, w.id));
            }
            case SORCERER -> {
                if (c.blast > 0) {
                    events.add(new Ev(Ev.Type.BEAST, T.id).tower(w).unit(m).count(c.shots).flag(true));
                    blows.add(new Blow(t + Rules.ticks(0.8), T.id, Late.KAMIKAZE, m.id, m.s, m.side, c.dmg, 0, c.blast, 0, w.owner, w.id));
                    break;
                }
                List<Unit> list = firsts(T, w, c.shots, sees);
                for (int i = 0; i < c.shots; i++) {
                    Unit q = list.get(i % list.size());
                    events.add(new Ev(Ev.Type.BEAST, T.id).tower(w).unit(q).count(1));
                    blows.add(new Blow(t + Rules.ticks(0.8), T.id, Late.BITE, q.id, q.s, q.side, c.dmg / c.shots, 0, 0, 0, w.owner, w.id));
                }
            }
            case ZEUS -> {
                double s = m.s;
                List<Unit> hits = new ArrayList<>(List.of(m));
                for (Unit q : T.mobs) {
                    if (hits.size() > c.bounces) break;
                    if (q != m && !q.dead && Math.abs(q.s - s) <= 5 && q.can(Tag.ZEUS)) hits.add(q);
                }
                events.add(new Ev(Ev.Type.ZAP, T.id).tower(w).unit(m).units(hits));
                double one = c.bounces > 0 ? 15 : c.dmg, rest = c.bounces > 0 ? (c.dmg - 15) / c.bounces : 0;
                for (int i = 0; i < hits.size(); i++) hurt(T, hits.get(i), i > 0 ? rest : one, w.owner, w);
            }
            case NECRO -> {
                events.add(new Ev(Ev.Type.GOLEM, T.id).tower(w).unit(m));
                hurt(T, m, c.dmg, w.owner, w);
            }
            default -> { }
        }
    }

    private void leech(Team T, Built w) {
        Lv c = w.now();
        byte[] cv = cover(T.id, w);
        if (T.mobs.isEmpty() || away(T, w)) return;
        List<Unit> tg = firsts(T, w, Integer.MAX_VALUE, m -> !m.dead && cv[(int) Math.round(m.s * 2)] != 0 && m.can(Tag.LEECH));
        if (tg.isEmpty()) return;
        w.charge++;
        List<Unit> beams = tg.subList(0, Math.min(c.shots, tg.size()));
        if (w.charge % 5 == 0) events.add(new Ev(Ev.Type.BEAM, T.id).tower(w).units(List.copyOf(beams)));
        for (Unit m : beams) hurt(T, m, c.beam / c.period / Rules.TPS / c.shots, w.owner, w);
        if (w.charge >= Rules.ticks(c.period)) {
            w.charge = 0;
            events.add(new Ev(Ev.Type.RAY, T.id).tower(w).units(List.copyOf(tg)));
            for (Unit m : tg) hurt(T, m, c.dmg, w.owner, w);
        }
    }

    private void stepMines(Team T) {
        if (T.mines.isEmpty() || T.mobs.isEmpty()) return;
        boolean boom = false;
        for (Mine n : T.mines) {
            if (first(T, m -> !m.dead && !m.kind.fly && Math.abs(m.s - n.s) < 0.5 && m.can(Tag.MINE)) == null) continue;
            n.gone = boom = true;
            Built w = T.tower(n.tower);
            events.add(new Ev(Ev.Type.BOOM, T.id).at(n.s, n.side).radius(n.blast).count(n.id));
            T.each(m -> {
                if (Math.abs(m.s - n.s) <= n.blast && m.can(Tag.MINE)) hurt(T, m, n.dmg, n.owner, w);
            });
        }
        if (boom) T.mines.removeIf(n -> n.gone);
    }

    private void stepBlows() {
        if (blows.isEmpty()) return;
        List<Blow> due = new ArrayList<>(), rest = new ArrayList<>();
        for (Blow q : blows) (q.at <= t ? due : rest).add(q);
        if (due.isEmpty()) return;
        blows = rest;
        for (Blow q : due) {
            Team T = teams[q.team];
            Built w = T.tower(q.tower);
            switch (q.kind) {
                case BITE -> {
                    Unit m = first(T, z -> z.id == q.target && !z.dead);
                    if (m == null) m = first(T, z -> !z.dead && Math.abs(z.s - q.s) < 3 && z.can(Tag.SORC));
                    if (m != null) hurt(T, m, q.dmg, q.owner, w);
                }
                case BULLET -> {
                    Unit m = T.unit(q.target);
                    if (m == null) m = first(T, z -> !z.dead && Math.abs(z.s - q.s) < 6 && z.can(Tag.BOW));
                    if (m != null) hurt(T, m, q.dmg, q.owner, null);
                }
                case ROCKET -> {
                    events.add(new Ev(Ev.Type.BOOM, T.id).at(q.s, q.side).radius(q.blast));
                    T.each(m -> {
                        double d = Math.abs(m.s - q.s) / q.blast;
                        if (d <= 1 && m.can(Tag.BOW)) hurt(T, m, q.dmg * (1 - 0.65 * d), q.owner, null);
                    });
                }
                case KAMIKAZE -> {
                    Unit m0 = first(T, z -> z.id == q.target && !z.dead);
                    double s = m0 != null ? m0.s : q.s;
                    events.add(new Ev(Ev.Type.BOOM, T.id).at(s, q.side).radius(q.blast));
                    T.each(m -> {
                        if (Math.abs(m.s - s) <= q.blast && m.can(Tag.SORC)) hurt(T, m, q.dmg, q.owner, w);
                    });
                }
                case BOMB -> {
                    Unit b = null;
                    double bd = q.blast + 0.3;
                    for (Unit m : T.mobs) {
                        double d = Math.abs(m.s - q.s);
                        if (!m.dead && d < bd && m.can(Tag.BOOM)) {
                            bd = d;
                            b = m;
                        }
                    }
                    events.add(new Ev(Ev.Type.BOOM, T.id).at(q.s, q.side).radius(q.splinters > 0 ? q.blast : 1));
                    if (b == null) continue;
                    Unit main = b;
                    T.each(m -> {
                        if ((m == main || q.splinters > 0 && Math.abs(m.s - q.s) <= q.blast) && m.can(Tag.BOOM)) {
                            stun(m, q.stun);
                            hurt(T, m, m == main ? q.dmg : q.splinters, q.owner, w);
                        }
                    });
                }
            }
        }
    }

    // ---------- Армагеддон ----------

    private static final Object[][] HORDE = {{Mob.PIGMAN, 5}, {Mob.SKELETON, 5}, {Mob.CREEPER, 4}, {Mob.BLAZE, 3}, {Mob.SLIME, 3}};

    private void stepArma() {
        if (arma == Rules.Arma.BOLT && t >= armaAt) {
            armaAt = t + Rules.ticks(Rules.BOLT_EVERY);
            for (Team T : teams) if (!T.towers.isEmpty()) wreck(T, T.towers.get((int) Math.floor(rnd() * T.towers.size())), true);
        } else if (arma == Rules.Arma.HORDE && t >= armaAt) {
            armaAt = t + Rules.ticks(Rules.HORDE_EVERY);
            armaCount++;
            List<Object[]> q = new ArrayList<>();
            for (int i = 0; i < 4 + armaCount; i++) q.add(HORDE[(int) Math.floor(rnd() * Math.min(HORDE.length, 2 + armaCount / 2.0))]);
            for (int tm = 0; tm < 2; tm++) for (int i = 0; i < q.size(); i++)
                spawns.add(new Spawn(t + 4 + i * Rules.SPAWN_GAP, tm, (Mob) q.get(i)[0], (Integer) q.get(i)[1], -1, null));
        }
    }

    private void startArma() {
        phase = Phase.ARMA;
        arma = o.arma;
        if (arma == Rules.Arma.RANDOM) arma = Rules.Arma.values()[1 + (int) Math.floor(rnd() * 3)];
        armaAt = t + Rules.ticks(5);
        for (Team T : teams) {
            T.hp = Math.min(T.hp, Rules.CASTLE * Rules.CASTLE_ARMAGEDDON);
            if (arma != Rules.Arma.BOSS) continue;
            Unit m = new Unit(ids++, T.id, Mob.WITHER, 1, -1);
            m.hp = m.max = Mob.WITHER.hp[0];
            m.eatAt = t + Rules.ticks(Rules.BOSS_EATS);
            m.summonAt = t + Rules.ticks(Rules.BOSS_SUMMONS);
            T.mobs.add(m);
        }
        events.add(new Ev(Ev.Type.PHASE, 0));
    }

    // ---------- черновик ----------

    /** Чем кончится воображаемая атака: урон замку, сколько опыта получит хозяин, сколько секунд она длилась. */
    record Fate(double damage, double exp, double seconds, List<Unit> leaks) {}

    /** Копия одной дороги, на которой бот проигрывает атаку в уме. Настоящий матч при этом не меняется. */
    Game draft(int team, boolean mobs) {
        Options q = new Options();
        q.track = track;
        q.pricing = o.pricing;
        q.arma = o.arma;
        q.when = o.when;
        q.seed = o.seed * 31 + t;
        for (Seat s : o.seats) q.seats.add(new Seat(s.team, false, 0, s.name));
        Game g = new Game(q);
        for (Gamer p : players) g.players.get(p.id).sword = p.sword;
        g.t = t;
        g.t0 = t0 < 0 ? t : t0;
        g.phase = phase == Phase.ARMA ? Phase.ARMA : Phase.PLAY;
        g.arma = arma;
        g.ids = ids + 1_000_000;
        g.events = new ArrayList<>() { // черновик никто не смотрит
            @Override
            public boolean add(Ev e) {
                return false;
            }
        };
        Team A = teams[team], B = g.teams[team];
        B.hp = A.hp;
        B.version = A.version;
        for (Built w : A.towers) B.towers.add(w.copy());
        for (Mine m : A.mines) B.mines.add(new Mine(m.id, m.tower, m.owner, m.s, m.side, m.dmg, m.blast));
        if (!mobs) return g;
        for (Unit m : A.mobs) B.mobs.add(m.copy());
        for (Spawn s : spawns) if (s.team == team) g.spawns.add(new Spawn(s.at, s.team, s.kind, s.lv, s.owner, null));
        for (Blow s : blows) if (s.team == team) g.blows.add(s);
        return g;
    }

    /** Волны одного хозяина: уходят одна за другой по откату. */
    record Volley(int owner, int[] lv, List<List<Mob>> waves) {}

    Fate play(int team, List<List<Mob>> waves, int[] level, int owner, double tough, double gap, double seconds) {
        return play(team, List.of(new Volley(owner, level, waves)), owner, tough, gap, seconds);
    }

    /** Проигрывает на черновике залпы. owner: чей опыт считать, tough: во сколько раз мобы крепче настоящих. */
    Fate play(int team, List<Volley> volleys, int owner, double tough, double gap, double seconds) {
        return play(team, volleys, owner, tough, gap, seconds, 1e6);
    }

    /** enough: после такого урона дальше считать незачем. */
    Fate play(int team, List<Volley> volleys, int owner, double tough, double gap, double seconds, double enough) {
        Team T = teams[team];
        double all = 1e7;
        T.hp = all;
        List<Spawn> mine = new ArrayList<>();
        for (Volley v : volleys) for (int i = 0; i < v.waves.size(); i++) for (int j = 0; j < v.waves.get(i).size(); j++) {
            Mob k = v.waves.get(i).get(j);
            mine.add(new Spawn(t + 4 + Rules.ticks(gap * i) + j * Rules.SPAWN_GAP, team, k, Math.max(1, v.lv[k.ordinal()]), v.owner, null));
        }
        spawns.addAll(mine);
        int from = t, till = t + Rules.ticks(seconds);
        double exp = players.get(owner).gotExp;
        List<Unit> leaks = new ArrayList<>();
        while (t < till && (!spawns.isEmpty() || !T.mobs.isEmpty())) {
            t++;
            if (phase == Phase.PLAY && t - t0 >= Rules.ticks(o.when.at)) phase = Phase.ARMA;
            for (int i = 0; i < spawns.size(); i++) {
                Spawn q = spawns.get(i);
                if (q.at > t) continue;
                Unit m = spawn(q.team, q.kind, q.lv, q.owner, null);
                if (mine.contains(q)) m.hp = m.max *= tough;
                spawns.remove(i--);
            }
            if (!T.clouds.isEmpty()) stepClouds(T);
            if (!T.mobs.isEmpty()) {
                stepMobs(T);
                front(T.mobs);
            }
            for (Unit m : T.mobs) if (m.s >= track.length && m.before < track.length) leaks.add(m.copy());
            for (Gamer p : players) if (p.team == team && t % 20 == p.id) { // защитники машут мечами
                Unit m = first(T, q -> !q.dead && q.s > 6 && q.can(Tag.SWORD));
                if (m != null) hurt(T, m, Rules.SWORD[p.sword], p.id, null);
            }
            stepTowers(T);
            stepMines(T);
            stepBlows();
            T.mobs.removeIf(m -> m.dead);
            if (all - T.hp >= enough) break;
        }
        return new Fate(all - T.hp, players.get(owner).gotExp - exp, (t - from) / (double) Rules.TPS, leaks);
    }

    // ---------- тик ----------

    public void tick() {
        if (phase == Phase.END) return;
        t++;
        if (t % Rules.TPS == 0) for (Gamer p : players) p.coins += income(p);
        if (phase == Phase.PREP && t >= Rules.ticks(Rules.PREP)) begin();
        if (phase == Phase.PLAY && t - t0 >= Rules.ticks(o.when.at)) startArma();
        if (phase == Phase.ARMA) {
            stepArma();
            if (t - t0 >= Rules.ticks(o.when.at + Rules.ARMA_LASTS)) {
                double d = teams[0].hp - teams[1].hp;
                finish(Math.abs(d) < 0.01 ? 2 : d > 0 ? 0 : 1);
                return;
            }
        }
        for (Gamer p : players) if (p.bot) {
            Bot.think(this, p);
            fence(p);
        }
        if (!spawns.isEmpty()) {
            List<Spawn> rest = new ArrayList<>();
            for (Spawn q : spawns) {
                if (q.at <= t) spawn(q.team, q.kind, q.lv, q.owner, q.wave);
                else rest.add(q);
            }
            spawns = rest;
        }
        for (Team T : teams) {
            if (!T.clouds.isEmpty()) stepClouds(T);
            if (!T.mobs.isEmpty()) {
                stepMobs(T);
                if (phase == Phase.END) return;
                front(T.mobs);
            }
            if (!T.thorns.isEmpty()) stepThorns(T);
            stepTowers(T);
            stepMines(T);
        }
        stepBlows();
        for (Team T : teams) T.mobs.removeIf(m -> m.dead);
        if (events.size() > 4000) events.subList(0, events.size() - 2000).clear();
    }

    /** Впереди идущие в начале списка: башни бьют первого. Список почти отсортирован, поэтому вставками. */
    private static void front(List<Unit> list) {
        boolean ok = true;
        for (int i = 1, n = list.size(); i < n && ok; i++) ok = list.get(i - 1).s >= list.get(i).s;
        if (ok) return;
        Unit[] a = list.toArray(new Unit[0]);
        for (int i = 1; i < a.length; i++) {
            Unit m = a[i];
            int j = i - 1;
            while (j >= 0 && a[j].s < m.s) {
                a[j + 1] = a[j];
                j--;
            }
            a[j + 1] = m;
        }
        list.clear();
        list.addAll(Arrays.asList(a));
    }

    /** Сколько монет стоит башня вместе со всеми улучшениями до максимума ветки. */
    public static int fullCost(Tower k, int path) {
        int c = 0;
        for (int l = 1; l <= k.maxLevel(); l++) c += k.at(l, path).cost;
        return c;
    }

    /** Состав команды по видам мобов: нужен показу и проверкам. */
    public static EnumMap<Mob, Integer> census(Team T) {
        EnumMap<Mob, Integer> r = new EnumMap<>(Mob.class);
        for (Unit m : T.mobs) r.merge(m.kind, 1, Integer::sum);
        return r;
    }
}
