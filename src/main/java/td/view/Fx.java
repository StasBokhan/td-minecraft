package td.view;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Снаряды, вспышки, частицы и звуки. Ничего не решает, только показывает. */
public final class Fx {
    private final World w;
    private final List<Step> steps = new ArrayList<>();
    private final List<Entity> made = new ArrayList<>();

    /** Действие, которое идёт несколько тиков: получает номер тика и говорит, пора ли закончить. */
    private record Step(int[] age, IntPredicate done) {}

    public Fx(World w) {
        this.w = w;
    }

    public void tick() {
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            if (s.done.test(s.age[0]++)) steps.remove(i--);
        }
    }

    public void run(IntPredicate done) {
        steps.add(new Step(new int[1], done));
    }

    public void later(int ticks, Runnable what) {
        run(t -> {
            if (t < ticks) return false;
            what.run();
            return true;
        });
    }

    public void clear() {
        steps.clear();
        for (Entity e : made) if (e.isValid()) e.remove();
        made.clear();
    }

    <T extends Entity> T own(T e) {
        if (made.size() > 400) made.removeIf(x -> !x.isValid());
        made.add(e);
        return e;
    }

    public void sound(Location l, Sound s, double volume, double pitch) {
        w.playSound(l, s, SoundCategory.BLOCKS, (float) volume, (float) pitch);
    }

    public static BlockData data(String block) {
        return Bukkit.createBlockData("minecraft:" + block);
    }

    // ---------- части из блоков ----------

    /** Матрица для части башни: сдвиг, поворот вокруг вертикали, наклон, размер. */
    static Matrix4f shape(double x, double y, double z, double sx, double sy, double sz, double turn, double tilt) {
        Matrix4f m = new Matrix4f().rotateY((float) turn).translate((float) x, (float) y, (float) z);
        if (tilt != 0) m.rotateX((float) Math.toRadians(tilt)).rotateZ((float) Math.toRadians(tilt * 0.78));
        return m.scale((float) sx, (float) sy, (float) sz).translate(-0.5f, -0.5f, -0.5f);
    }

    BlockDisplay block(Location l, BlockData d, Matrix4f shape) {
        return own(w.spawn(l, BlockDisplay.class, false, e -> {
            e.setPersistent(false);
            e.setBlock(d);
            e.setTransformationMatrix(shape);
            e.setTeleportDuration(2);
            e.setViewRange(2.5f);
        }));
    }

    private ItemDisplay item(Location l, Material m, double size) {
        return own(w.spawn(l, ItemDisplay.class, false, e -> {
            e.setPersistent(false);
            e.setItemStack(new ItemStack(m));
            e.setBillboard(Display.Billboard.CENTER);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f((float) size), new Quaternionf()));
            e.setTeleportDuration(2);
            e.setBrightness(new Display.Brightness(15, 15));
        }));
    }

    // ---------- снаряды ----------

    /** Стрела из точки в моба. Летит по прямой сквозь всё и исчезает у цели. */
    public void arrow(Location from, Location to, boolean fire) {
        Vector v = to.toVector().subtract(from.toVector());
        double d = v.length();
        if (d < 0.1) return;
        int ticks = (int) Math.max(2, Math.ceil(d / 2.6));
        Arrow a = own(w.spawnArrow(from, v, (float) (d / ticks), 0, Arrow.class));
        a.setPersistent(false);
        a.setGravity(false);
        a.setNoPhysics(true);
        a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        a.setSilent(true);
        if (fire) a.setVisualFire(net.kyori.adventure.util.TriState.TRUE);
        run(t -> {
            if (fire && t < ticks) w.spawnParticle(Particle.SMALL_FLAME, a.getLocation(), 1, 0, 0, 0, 0);
            if (t < ticks) return false;
            a.remove();
            w.spawnParticle(fire ? Particle.FLAME : Particle.CRIT, to, 4, 0.12, 0.12, 0.12, 0.08);
            return true;
        });
    }

    /** Предмет или блок по дуге. up: высота дуги, land: что сделать при падении. */
    public void lob(Location from, Location to, int ticks, double up, Display what, Particle trail, Runnable land) {
        Vector v = to.toVector().subtract(from.toVector());
        run(t -> {
            if (t >= ticks || !what.isValid()) {
                what.remove();
                if (land != null) land.run();
                return true;
            }
            double k = Math.min(1, (t + 2) / (double) ticks);
            Location l = from.clone().add(v.clone().multiply(k)).add(0, up * 4 * k * (1 - k), 0);
            if (t % 2 == 0) what.teleport(l);
            if (trail != null) w.spawnParticle(trail, l, 1, 0.03, 0.03, 0.03, 0.005);
            return false;
        });
    }

    public void ball(Location from, Location to, int ticks, String block, double size, Particle trail, Runnable land) {
        lob(from, to, ticks, 1 + from.distance(to) * 0.22, block(from, data(block), shape(0, 0, 0, size, size, size, 0, 20)), trail, land);
    }

    public void spark(Location from, Location to, Material m, double size, Particle trail) {
        int ticks = (int) Math.max(3, Math.ceil(from.distance(to) / 1.5));
        lob(from, to, ticks, 0.3, item(from, m, size), trail, () -> w.spawnParticle(trail, to, 6, 0.2, 0.2, 0.2, 0.03));
    }

    /** Предмет-снаряд, который долетает ровно за ticks. */
    public void rocket(Location from, Location to, int ticks, double up, Material m, double size, Particle trail) {
        lob(from, to, ticks, up, item(from, m, size), trail, null);
    }

    /** Искры, которые сами долетают от точки до точки за несколько тиков. */
    public void trail(Location from, Location to, Color c, int count, int ticks) {
        w.spawnParticle(Particle.TRAIL, from, count, 0.12, 0.12, 0.12, 0, new Particle.Trail(to, c, ticks));
    }

    /** Молния из светящихся отрезков: ломаная от точки до точки. */
    public void bolt(Location from, Location to, String block, double thick, int life) {
        Vector v = to.toVector().subtract(from.toVector());
        double d = v.length();
        int n = (int) Math.max(2, Math.min(7, d / 2.2));
        Location a = from.clone();
        BlockData b = data(block);
        List<Display> parts = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            Location c = from.clone().add(v.clone().multiply(i / (double) n));
            if (i < n) c.add((Math.random() - 0.5) * 1.1, (Math.random() - 0.5) * 1.1, (Math.random() - 0.5) * 1.1);
            parts.add(rod(a, c, b, thick));
            a = c;
        }
        run(t -> {
            if (t < life) return false;
            for (Display p : parts) p.remove();
            return true;
        });
    }

    /** Прямой светящийся стержень между двумя точками. */
    private Display rod(Location a, Location c, BlockData b, double thick) {
        Vector v = c.toVector().subtract(a.toVector());
        float len = (float) v.length();
        Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) v.getX(), (float) v.getY(), (float) v.getZ()).normalize());
        Matrix4f m = new Matrix4f().rotate(q).translate((float) -thick / 2, 0, (float) -thick / 2).scale((float) thick, len, (float) thick);
        Location at = a.clone();
        at.setYaw(0);
        at.setPitch(0);
        return own(w.spawn(at, BlockDisplay.class, false, e -> {
            e.setPersistent(false);
            e.setBlock(b);
            e.setTransformationMatrix(m);
            e.setBrightness(new Display.Brightness(15, 15));
        }));
    }

    public void line(Location a, Location c, double step, Particle p) {
        Vector v = c.toVector().subtract(a.toVector());
        double d = v.length();
        for (double t = 0; t < d; t += step) w.spawnParticle(p, a.getX() + v.getX() * t / d, a.getY() + v.getY() * t / d, a.getZ() + v.getZ() * t / d, 1, 0, 0, 0, 0);
    }

    // ---------- вспышки ----------

    /** Кольцо, бегущее от башни до края её радиуса. each рисует частицы в точке кольца. */
    public void ring(Location center, double radius, int ticks, double density, java.util.function.Consumer<Location> each) {
        run(t -> {
            double r = radius * (t + 1) / ticks;
            int n = (int) Math.max(8, r * density);
            double turn = Math.random() * Math.PI;
            for (int i = 0; i < n; i++) {
                double a = turn + Math.PI * 2 * i / n;
                each.accept(center.clone().add(Math.cos(a) * r, 0.15, Math.sin(a) * r));
            }
            return t + 1 >= ticks;
        });
    }

    public void boom(Location l, double r) {
        w.spawnParticle(Particle.EXPLOSION, l.clone().add(0, 0.5, 0), r > 2.5 ? 3 : 1, r * 0.3, 0.1, r * 0.3, 0);
        w.spawnParticle(Particle.LARGE_SMOKE, l, (int) (5 * r), r * 0.35, 0.2, r * 0.35, 0.03);
        w.spawnParticle(Particle.FLAME, l, (int) (4 * r), r * 0.3, 0.2, r * 0.3, 0.05);
        sound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.55, 1.15 + Math.random() * 0.2);
    }

    /** Надпись, которая всплывает и гаснет: монеты за убийство. */
    public void popup(Location l, Component text) {
        TextDisplay d = own(w.spawn(l, TextDisplay.class, false, e -> {
            e.setPersistent(false);
            e.text(text);
            e.setBillboard(Display.Billboard.CENTER);
            e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            e.setShadowed(true);
            e.setTeleportDuration(20);
            e.setViewRange(0.5f);
        }));
        run(t -> {
            if (t == 1) d.teleport(l.clone().add(0, 1.4, 0));
            if (t < 24) return false;
            d.remove();
            return true;
        });
    }

    public void repeat(int every, int until, Supplier<Boolean> stop, Runnable what) {
        run(t -> {
            if (t >= until || stop.get()) return true;
            if (t % every == 0) what.run();
            return false;
        });
    }
}
