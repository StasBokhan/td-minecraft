package td.view;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.util.TriState;
import org.bukkit.Color;
import org.bukkit.EntityEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import td.core.Game;
import td.core.Mob;

/**
 * Куклы мобов: настоящие мобы Minecraft без собственного ума. Где им стоять и сколько у них здоровья, решают правила,
 * здесь их только переставляют, красят и роняют.
 */
public final class Dolls {
    /** Одна кукла: то, что двигают (скакун или сам моб), и тот, у кого полоска здоровья. */
    private final class Doll {
        final Game.Unit u;
        final int team, tag;
        Entity base;
        LivingEntity body;
        double lift;
        int bar = -1, flash = -99;
        boolean foot, fire, cold, empty;

        Doll(Game.Unit u, int team) {
            this.u = u;
            this.team = team;
            this.tag = u.id;
            foot = u.foot;
            dress(place());
        }

        /** Точка, где кукла стоит сейчас. */
        Location place() {
            double s = u.s, L = a.track.length;
            if (s < 6) s = -3.5 + s * 9.5 / 6; // выходят из портала в глубине тоннеля
            double stop = L - 0.3 - (u.id * 0.618 % 1) * 2.4; // у ворот встают толпой, а не в одну точку
            if (s > stop) s = stop;
            double up = lift;
            if (u.kind.fly) up += Math.sin((game.t + u.id * 7) * 0.12) * 0.25;
            return a.road(team, s, u.side, up);
        }

        void dress(Location l) {
            List<Entity> made = Costume.make(a.world, l, u);
            base = made.get(0);
            body = (LivingEntity) made.get(made.size() - 1);
            lift = Costume.lift(u);
            bar = -1;
            fire = cold = empty = false;
            for (Entity e : made) all.add(e);
            if (a.map.id.equals("newyear")) cap(body);
        }

        /** На новогодней карте все, кто без шлема, идут в красных колпаках. */
        void cap(LivingEntity e) {
            if (!(e instanceof Zombie || e instanceof AbstractSkeleton || e instanceof Giant) || !e.getEquipment().getHelmet().isEmpty()) return;
            ItemStack h = new ItemStack(Material.LEATHER_HELMET);
            h.editMeta(LeatherArmorMeta.class, m -> m.setColor(Color.fromRGB(0xD81E1E)));
            e.getEquipment().setHelmet(h);
        }

        void remove() {
            for (Entity e : new ArrayList<>(base.getPassengers())) e.remove();
            base.remove();
        }

        void tick(boolean move) {
            if (foot != u.foot) { // скелет потерял скакуна
                foot = true;
                Location l = base.getLocation();
                Entity horse = base;
                body.leaveVehicle();
                body.remove();
                if (horse instanceof LivingEntity h) fall(h);
                dress(l);
            }
            if (!base.isValid()) { // кто-то убрал моба командой: ставим заново
                remove();
                dress(place());
            }
            if (move) base.teleport(place());
            int k = (int) Math.ceil(u.hp / u.max * 10 - 1e-9);
            if (k != bar) {
                bar = k;
                body.customName(name());
            }
            boolean f = u.burn > game.t, c = u.slow > game.t;
            if (f != fire) {
                fire = f;
                body.setVisualFire(TriState.byBoolean(f));
            }
            if (c != cold) {
                cold = c;
                body.setFreezeTicks(c ? body.getMaxFreezeTicks() + 20 : 0);
            }
            if (u.hush > game.t != empty) { // сбитая ведьма роняет склянку
                empty = !empty;
                body.getEquipment().setItemInMainHand(empty ? null : new ItemStack(Material.SPLASH_POTION));
            }
            if (u.hit == game.t && game.t - flash >= 9) {
                flash = game.t;
                body.playHurtAnimation(0);
                if (base != body && base instanceof LivingEntity h) h.playHurtAnimation(0);
            }
            if ((game.t + tag) % 8 == 0) {
                Location l = base.getLocation();
                double h = body.getHeight() + (base == body ? 0 : base.getHeight() * 0.6);
                if (u.hush > game.t) a.world.spawnParticle(Particle.LARGE_SMOKE, l.clone().add(0, h + 0.1, 0), 3, 0.15, 0.1, 0.15, 0.01);
                if (u.stun > game.t) a.world.spawnParticle(Particle.CRIT, l.clone().add(0, h + 0.2, 0), 4, 0.3, 0.05, 0.3, 0.02);
                if (u.poison > game.t) a.world.spawnParticle(Particle.ENTITY_EFFECT, l.clone().add(0, h * 0.6, 0), 2, 0.3, 0.3, 0.3, 1, Color.fromRGB(0x6FBF2E));
                if (c) a.world.spawnParticle(Particle.SNOWFLAKE, l.clone().add(0, h * 0.4, 0), 2, 0.3, 0.3, 0.3, 0.01);
                if (u.kind.invisible(u.lv)) a.world.spawnParticle(Particle.WITCH, l.clone().add(0, 0.3, 0), 2, 0.3, 0.1, 0.3, 0);
            }
        }

        Component name() {
            double k = u.hp / u.max;
            TextColor c = k > 0.6 ? Text.GOOD : k > 0.3 ? Text.GOLD : Text.BAD;
            return Component.text(u.boss() ? "Иссушитель " : u.lv > 1 ? Text.roman(u.lv) + " " : "", Text.WHITE).append(Text.bar(k, u.boss() ? 20 : 10, c, Text.DIM));
        }
    }

    private final Arena a;
    private final Game game;
    private final Map<Integer, Doll> dolls = new HashMap<>();
    private final List<Entity> all = new ArrayList<>();
    /** Падающие: кого и на каком тике убрать. */
    private final Map<Entity, Integer> falling = new HashMap<>();
    private static final Map<Mob, Sound> CRY = new EnumMap<>(Mob.class);

    static {
        CRY.put(Mob.ZOMBIE, Sound.ENTITY_ZOMBIE_DEATH);
        CRY.put(Mob.SPIDER, Sound.ENTITY_SPIDER_DEATH);
        CRY.put(Mob.PIGMAN, Sound.ENTITY_ZOMBIFIED_PIGLIN_DEATH);
        CRY.put(Mob.SKELETON, Sound.ENTITY_SKELETON_DEATH);
        CRY.put(Mob.CREEPER, Sound.ENTITY_CREEPER_DEATH);
        CRY.put(Mob.SILVERFISH, Sound.ENTITY_SILVERFISH_DEATH);
        CRY.put(Mob.BLAZE, Sound.ENTITY_BLAZE_DEATH);
        CRY.put(Mob.WITCH, Sound.ENTITY_WITCH_DEATH);
        CRY.put(Mob.SLIME, Sound.ENTITY_SLIME_DEATH);
        CRY.put(Mob.GIANT, Sound.ENTITY_ZOMBIE_DEATH);
        CRY.put(Mob.WITHER, Sound.ENTITY_WITHER_DEATH);
    }

    public Dolls(Arena a, Game game) {
        this.a = a;
        this.game = game;
    }

    /** Расставляет кукол по правилам. Каждую двигают раз в 3 тика: клиент сам ведёт моба плавно между точками. */
    public void tick() {
        for (Game.Team T : game.teams) for (Game.Unit u : T.mobs) {
            Doll d = dolls.get(u.id);
            if (d == null) dolls.put(u.id, d = new Doll(u, T.id));
            d.tick((game.t + u.id) % 3 == 0);
        }
        for (Iterator<Map.Entry<Entity, Integer>> it = falling.entrySet().iterator(); it.hasNext();) {
            Map.Entry<Entity, Integer> e = it.next();
            if (clock < e.getValue()) continue;
            e.getKey().playEffect(EntityEffect.SPAWN_DEATH_SMOKE);
            e.getKey().remove();
            it.remove();
        }
        clock++;
        if (clock % 200 == 0) all.removeIf(e -> !e.isValid());
    }

    private int clock;

    /** Где сейчас стоит кукла: сюда летят стрелы. height от ног, 1 = макушка. */
    public Location at(Game.Unit u, double height) {
        Doll d = dolls.get(u.id);
        if (d == null) return a.road(u.team, u.s, u.side, 1);
        Location l = d.place();
        double h = d.body.getHeight();
        if (d.base != d.body) l.add(0, d.base.getHeight() * 0.7, 0);
        return l.add(0, h * height, 0);
    }

    public LivingEntity body(Game.Unit u) {
        Doll d = dolls.get(u.id);
        return d == null ? null : d.body;
    }

    /** Какого моба правил изображает эта кукла, или null. */
    public Game.Unit unit(Entity e) {
        for (Doll d : dolls.values()) if (d.base == e || d.body == e) return d.u;
        return null;
    }

    /** Моб погиб: падает набок и через секунду исчезает в облачке. */
    public void die(Game.Unit u) {
        Doll d = dolls.remove(u.id);
        if (d == null) return;
        Location l = d.base.getLocation();
        Sound s = CRY.get(u.kind);
        if (s != null) a.world.playSound(l, s, SoundCategory.HOSTILE, u.boss() ? 4 : 0.7f, 0.9f + (u.id % 5) * 0.05f);
        if (u.kind == Mob.SLIME && u.gen < u.lv) { // слизень лопается, а не падает
            a.world.spawnParticle(u.lv >= 3 ? Particle.FLAME : Particle.ITEM_SLIME, l.add(0, 0.5, 0), 14, 0.5, 0.3, 0.5, 0.05);
            d.remove();
            return;
        }
        d.body.customName(null);
        d.body.setCustomNameVisible(false);
        if (d.base != d.body && d.base instanceof LivingEntity h) fall(h);
        d.body.leaveVehicle();
        fall(d.body);
    }

    private void fall(LivingEntity e) {
        e.setVisualFire(TriState.FALSE);
        e.playEffect(EntityEffect.ENTITY_DEATH);
        falling.put(e, clock + 19);
    }

    /** Моб ударил ворота. */
    public void swing(Game.Unit u) {
        LivingEntity b = body(u);
        if (b != null) b.swingMainHand();
    }

    public void clear() {
        for (Doll d : dolls.values()) d.remove();
        dolls.clear();
        for (Entity e : falling.keySet()) e.remove();
        falling.clear();
        for (Entity e : all) if (e.isValid()) e.remove();
        all.clear();
    }

    /** Во что одет моб на каждом уровне. Повторяет облик из режима CubeCraft. */
    static final class Costume {
        private static final Material[] HELMET = {null, Material.LEATHER_HELMET, Material.CHAINMAIL_HELMET, Material.IRON_HELMET, Material.DIAMOND_HELMET};
        private static final Material[] BLADE = {null, Material.GOLDEN_SWORD, Material.STONE_SWORD, Material.IRON_SWORD, Material.DIAMOND_SWORD};

        static double lift(Game.Unit u) {
            return switch (u.kind) {
                case SILVERFISH -> 2.4;
                case BLAZE -> 1.7;
                case WITHER -> 0.6;
                default -> 0;
            };
        }

        /** Создаёт моба и, если надо, скакуна под ним. Первый в списке тот, кого двигают, последний тот, кого бьют. */
        static List<Entity> make(org.bukkit.World w, Location l, Game.Unit u) {
            int lv = u.lv;
            switch (u.kind) {
                case ZOMBIE: {
                    Zombie z = put(w, l, Zombie.class);
                    z.setAdult();
                    helmet(z, lv);
                    return List.of(z);
                }
                case SPIDER: {
                    Spider s = lv < 3 ? put(w, l, Spider.class) : put(w, l, CaveSpider.class);
                    if (u.kind.invisible(lv)) s.setInvisible(true);
                    return List.of(s);
                }
                case PIGMAN: {
                    PigZombie p = put(w, l, PigZombie.class);
                    p.setAdult();
                    if (BLADE[lv - 1] != null) p.getEquipment().setItemInMainHand(new ItemStack(BLADE[lv - 1]));
                    return List.of(p);
                }
                case SKELETON: {
                    AbstractSkeleton s = lv < 4 ? put(w, l, Skeleton.class) : put(w, l, WitherSkeleton.class);
                    s.getEquipment().setItemInMainHand(new ItemStack(lv < 4 ? Material.BOW : Material.STONE_SWORD));
                    if (!u.mounted()) return List.of(s);
                    AbstractHorse h = lv % 2 == 0 ? put(w, l, ZombieHorse.class) : put(w, l, SkeletonHorse.class);
                    return ride(h, s);
                }
                case CREEPER: {
                    Creeper c = put(w, l, Creeper.class);
                    if (lv == 5) c.setPowered(true);
                    if (lv == 3) return ride(put(w, l, Pig.class), c);
                    if (lv == 4) return ride(put(w, l, Cow.class), c);
                    return List.of(c);
                }
                case SILVERFISH: {
                    // летит верхом на летучей мыши, иначе непонятно, почему её не берут наземные башни
                    Bat b = put(w, l, Bat.class);
                    b.setAwake(true);
                    return ride(b, lv < 4 ? put(w, l, Silverfish.class) : put(w, l, Endermite.class));
                }
                case BLAZE:
                    return List.of(put(w, l, Blaze.class));
                case WITCH: {
                    Witch s = put(w, l, Witch.class);
                    s.getEquipment().setItemInMainHand(new ItemStack(Material.SPLASH_POTION));
                    return List.of(s);
                }
                case SLIME: {
                    int size = Math.max(1, (int) Math.round(4.6 * Math.pow(0.7, u.gen)));
                    AbstractCubeMob s = lv < 3 ? put(w, l, Slime.class) : put(w, l, MagmaCube.class);
                    s.setSize(size);
                    return List.of(s);
                }
                case GIANT: {
                    Giant g = put(w, l, Giant.class);
                    helmet(g, lv);
                    return List.of(g);
                }
                case WITHER: {
                    Wither b = put(w, l, Wither.class);
                    b.setInvulnerableTicks(0);
                    if (b.getBossBar() != null) b.getBossBar().setVisible(false);
                    return List.of(b);
                }
            }
            throw new IllegalStateException("Нет костюма: " + u.kind);
        }

        private static void helmet(org.bukkit.entity.Mob z, int lv) {
            z.getEquipment().clear();
            if (HELMET[lv - 1] != null) z.getEquipment().setHelmet(new ItemStack(HELMET[lv - 1]));
        }

        private static List<Entity> ride(LivingEntity horse, LivingEntity rider) {
            horse.setCustomNameVisible(false);
            horse.addPassenger(rider);
            return List.of(horse, rider);
        }

        private static <T extends org.bukkit.entity.Mob> T put(org.bukkit.World w, Location l, Class<T> type) {
            return w.spawn(l, type, false, e -> {
                e.setPersistent(false);
                e.setAI(false);
                e.setSilent(true);
                e.setInvulnerable(true);
                e.setGravity(false);
                e.setPersistenceRequired(true);
                e.setCanPickupItems(false);
                e.lockFreezeTicks(true);
                e.setCustomNameVisible(true);
                e.setVisualFire(TriState.FALSE); // огонь видно только у тех, кого подожгла башня
                if (e instanceof Ageable g) g.setAdult();
                if (e.getEquipment() != null) e.getEquipment().clear();
            });
        }
    }
}
