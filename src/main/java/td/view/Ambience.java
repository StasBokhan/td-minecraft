package td.view;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Cod;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.GlowSquid;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Nautilus;
import org.bukkit.entity.Player;
import org.bukkit.entity.Salmon;
import org.bukkit.entity.TropicalFish;
import org.bukkit.entity.Turtle;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

/** Жизнь вокруг дороги: рыбы за стеклом куполов, аэромобили между небоскрёбами, дыхание дракона, зимний праздник. На правила не влияет и работает только на карте, где сейчас люди. */
public final class Ambience {
    /** Аэромобиль из нескольких блоков летит по прямой от a до b. */
    private record Car(List<BlockDisplay> parts, Vector a, Vector b, double speed, double[] at) {}

    /** Сколько тиков клиент плавно ведёт машину до следующей точки. */
    private static final int HOP = 20, CARS = 14, SHOAL = 60;

    private final Arena arena;
    private final World w;
    private final List<Entity> fish = new ArrayList<>();
    private final List<Car> cars = new ArrayList<>();
    private final Winter winter;
    private int t;

    public Ambience(Arena arena) {
        this.arena = arena;
        w = arena.world;
        winter = new Winter(arena);
    }

    public void tick() {
        t++;
        if (w.getPlayers().isEmpty()) return;
        switch (arena.map.id) {
            case "ocean" -> {
                if (t % 8 == 0) swim();
            }
            case "cyber" -> {
                if (t % HOP == 0) drive();
            }
            case "medieval" -> breathe();
            case "newyear" -> winter.tick();
            default -> { }
        }
    }

    public void stop() {
        for (Entity e : fish) e.remove();
        for (Car c : cars) for (Entity e : c.parts) e.remove();
        fish.clear();
        cars.clear();
        winter.stop();
    }

    // ---------- рыбы ----------

    /** Держит стайки в воде вокруг людей: далёких убирает, новых выпускает там, где их видно сквозь стекло. */
    private void swim() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        List<Player> people = w.getPlayers();
        fish.removeIf(e -> {
            boolean gone = !e.isValid() || people.stream().noneMatch(p -> p.getLocation().distanceSquared(e.getLocation()) < 75 * 75);
            if (gone) e.remove();
            return gone;
        });
        if (fish.size() >= SHOAL) return;
        Player p = people.get(r.nextInt(people.size()));
        double a = Math.toRadians(p.getYaw() + r.nextDouble(-80, 80)), d = r.nextDouble(9, 40); // чаще там, куда человек смотрит
        Location l = p.getLocation().add(-Math.sin(a) * d, r.nextDouble(-4, 4 + d / 3), Math.cos(a) * d);
        if (!wet(l)) return;
        double k = r.nextDouble();
        Class<? extends LivingEntity> kind = k < 0.6 ? TropicalFish.class : k < 0.72 ? Cod.class : k < 0.82 ? Salmon.class : k < 0.92 ? GlowSquid.class : k < 0.96 ? Nautilus.class : Turtle.class;
        int n = kind == TropicalFish.class ? r.nextInt(4, 9) : k >= 0.82 ? 1 : 3;
        DyeColor[] dye = DyeColor.values();
        DyeColor body = dye[r.nextInt(dye.length)], mark = dye[r.nextInt(dye.length)];
        TropicalFish.Pattern pattern = TropicalFish.Pattern.values()[r.nextInt(TropicalFish.Pattern.values().length)];
        double scale = r.nextDouble(1.5, 3); // мелкую рыбу Minecraft показывает только вблизи
        for (int i = 0; i < n; i++) {
            Location at = l.clone().add(r.nextDouble(-3, 3), r.nextDouble(-1.5, 1.5), r.nextDouble(-3, 3));
            if (!wet(at)) continue;
            fish.add(w.spawn(at, kind, false, e -> {
                e.setPersistent(false);
                e.setInvulnerable(true);
                e.setCollidable(false);
                e.setSilent(true);
                if (e.getAttribute(Attribute.SCALE) != null) e.getAttribute(Attribute.SCALE).setBaseValue(scale);
                if (e instanceof TropicalFish f) {
                    f.setBodyColor(body);
                    f.setPatternColor(mark);
                    f.setPattern(pattern);
                }
            }));
        }
    }

    private boolean wet(Location l) {
        return w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4) && l.getBlock().getType() == Material.WATER && l.clone().add(0, 1, 0).getBlock().getType() == Material.WATER;
    }

    // ---------- аэромобили ----------

    /** Полосы движения на синей половине: откуда и куда. На красной такие же, только зеркальные. */
    private static final double[][] LANES = {{26.5, 103, -50, 26.5, 103, 165}, {30, 107, 165, 30, 107, -50}, {63, 101, 165, 63, 101, -50}, {60, 108, -50, 60, 108, 165}, {-46, 97.5, -6.5, 128, 97.5, -6.5}, {128, 113, 116, -46, 113, 116}, {112, 120, -50, 112, 120, 165}, {-23.5, 116, -50, -23.5, 116, 165}};
    private static final Material[] PAINT = {Material.WHITE_CONCRETE, Material.RED_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.ORANGE_CONCRETE, Material.LIME_CONCRETE, Material.PURPLE_CONCRETE, Material.YELLOW_CONCRETE, Material.BLACK_CONCRETE};

    private void drive() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < cars.size(); i++) {
            Car c = cars.get(i);
            c.at[0] += c.speed * HOP;
            Vector v = c.b.clone().subtract(c.a);
            Location l = spot(c.a.clone().add(v.clone().multiply(c.at[0] / v.length())), v);
            if (c.at[0] >= v.length() || !w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4) || !c.parts.get(0).isValid()) {
                for (Entity e : c.parts) e.remove();
                cars.remove(i--);
            } else for (Entity e : c.parts) e.teleport(l);
        }
        if (cars.size() >= CARS) return;
        double[] q = LANES[r.nextInt(LANES.length)];
        boolean red = r.nextBoolean();
        double m = arena.map.axis * 2;
        Vector a = new Vector(red ? m - q[0] : q[0], q[1] + r.nextDouble(-1.5, 1.5), q[2]), b = new Vector(red ? m - q[3] : q[3], 0, q[5]).setY(a.getY());
        Vector v = b.clone().subtract(a);
        double start = r.nextDouble() * v.length() * 0.8;
        Location l = spot(a.clone().add(v.clone().multiply(start / v.length())), v);
        if (!w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) return;
        BlockData paint = PAINT[r.nextInt(PAINT.length)].createBlockData(), glass = Material.BLACK_STAINED_GLASS.createBlockData();
        cars.add(new Car(List.of(part(l, paint, 0, 0, 0, 1.9, 0.6, 4.2), part(l, glass, 0, 0.55, -0.2, 1.5, 0.55, 2), part(l, Material.SEA_LANTERN.createBlockData(), 0, 0.02, 2.05, 1.6, 0.28, 0.2),
            part(l, Material.REDSTONE_BLOCK.createBlockData(), 0, 0.02, -2.05, 1.6, 0.24, 0.2), part(l, Material.CYAN_CONCRETE.createBlockData(), 0, -0.36, 0, 1.3, 0.12, 3)), a, b, r.nextDouble(0.45, 0.8), new double[] {start}));
    }

    /** Точка на полосе: нос смотрит вперёд. */
    private Location spot(Vector p, Vector v) {
        return new Location(w, p.getX(), p.getY(), p.getZ(), (float) Math.toDegrees(Math.atan2(-v.getX(), v.getZ())), 0);
    }

    /** Кусок машины: сдвиг от её середины и размеры. */
    private BlockDisplay part(Location l, BlockData d, double x, double y, double z, double sx, double sy, double sz) {
        return w.spawn(l, BlockDisplay.class, false, e -> {
            e.setPersistent(false);
            e.setBlock(d);
            e.setTransformationMatrix(new Matrix4f().translate((float) x, (float) y, (float) z).scale((float) sx, (float) sy, (float) sz).translate(-0.5f, -0.5f, -0.5f));
            e.setTeleportDuration(HOP);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(3);
        });
    }

    // ---------- дракон ----------

    /** Из пасти дракона вьётся дым, а изредка вырывается пламя. */
    private void breathe() {
        for (int team = 0; team < 2; team++) {
            double x = arena.map.worldX(team, 8.5);
            int flame = Math.floorMod(t + team * 610, 1220);
            if (flame < 34) { // струя вперёд и вниз, над дорогой
                for (int i = 0; i < 14; i++) {
                    double k = Math.random() * Math.min(1, flame / 12.0);
                    w.spawnParticle(Particle.FLAME, x, 111.5 - k * 7, 91 - k * 19, 0, (Math.random() - 0.5) * 0.12, -0.05, -0.25, 1, null, true);
                    if (i % 4 == 0) w.spawnParticle(Particle.LARGE_SMOKE, x, 112 - k * 6, 91 - k * 19, 0, 0, 0.05, -0.1, 1, null, true);
                }
                if (flame == 0) w.playSound(new Location(w, x, 112, 92), Sound.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.AMBIENT, 2.2f, 0.75f);
            } else if (t % 5 == team) w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, x + (Math.random() - 0.5) * 1.6, 112.5, 90.5, 0, 0, 0.05, -0.03, 1, null, true);
        }
    }

    /** Есть ли что показывать: для проверки на GitHub. */
    public int size() {
        return fish.size() + cars.size() + winter.size();
    }
}
