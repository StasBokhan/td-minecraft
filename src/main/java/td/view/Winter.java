package td.view;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.util.Transformation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Жизнь на новогодней карте: северное сияние, тройка в небе, люди на катках, салют и музыкальная шкатулка у ёлки. */
final class Winter {
    private static final int LOW = 68;
    private final Arena arena;
    private final World w;
    private int t;

    Winter(Arena arena) {
        this.arena = arena;
        w = arena.world;
    }

    void tick() {
        t++;
        if (t % 10 == 0) kindle();
        if (t % WAVE == 0) wave();
        if (t % 2 == 0) skate();
        troika();
        salute();
        music();
        if (t % 3 == 0) for (int team = 0; team < 2; team++) { // снег внутри стеклянного шара
            double a = Math.random() * Math.PI * 2, q = Math.sqrt(Math.random()) * 7;
            w.spawnParticle(Particle.SNOWFLAKE, arena.map.worldX(team, 34.5 + Math.cos(a) * q), 104 - q * 0.4, 54.5 + Math.sin(a) * q, 0, 0, -0.02, 0, 1, null, true);
        }
    }

    void stop() {
        for (Ray r : glow) if (r != null) for (Entity e : r.parts) e.remove();
        for (Skater s : skaters) s.who.remove();
        Arrays.fill(glow, null);
        skaters.clear();
        land();
    }

    int size() {
        int n = skaters.size();
        for (Ray r : glow) if (r != null) n++;
        return n;
    }

    // ---------- северное сияние ----------

    /** Один вертикальный луч: несколько прозрачных полотен друг над другом. Они всегда повёрнуты к зрителю. */
    private record Ray(List<TextDisplay> parts, int band, double u) {}

    private static final int WAVE = 80, RAYS = 48;
    private final Ray[] glow = new Ray[RAYS * 2];
    /** Цвета снизу вверх: прозрачность, красный, зелёный, синий. Второй ряд для Армагеддона. */
    private static final int[][][] SKY = {
        {{130, 200, 255, 215}, {165, 90, 255, 165}, {125, 55, 245, 185}, {80, 65, 200, 235}, {42, 150, 110, 250}},
        {{130, 255, 215, 175}, {165, 255, 95, 65}, {125, 245, 55, 65}, {80, 220, 45, 120}, {42, 170, 55, 185}},
    };
    private static final double[] TALL = {1.4, 6, 8, 10, 13};

    /** Развешивает лучи двумя волнистыми лентами высоко над горой, понемногу и только там, где мир уже загружен. */
    private void kindle() {
        int made = 0;
        for (int i = 0; i < glow.length; i++) {
            if (glow[i] != null && glow[i].parts.stream().allMatch(Entity::isValid)) continue;
            if (glow[i] != null) for (Entity e : glow[i].parts) e.remove();
            glow[i] = null;
            int band = i / RAYS;
            double u = i % RAYS / (RAYS - 1.0), a = u * 11 + band * 2.4;
            Location l = new Location(w, -60 + 380 * u, 172 + band * 17 + 5 * Math.sin(u * 7 + band * 2), (band == 0 ? 36 : -4) + 17 * Math.sin(a) + 6 * Math.sin(a * 2.3 + 1));
            if (made > 9 || !w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) continue;
            made++;
            List<TextDisplay> parts = new ArrayList<>();
            for (int k = 0; k < TALL.length; k++) {
                int n = k;
                parts.add(w.spawn(l, TextDisplay.class, false, e -> {
                    e.setPersistent(false);
                    e.text(Component.text(" "));
                    e.setBillboard(Display.Billboard.VERTICAL);
                    e.setBrightness(new Display.Brightness(15, 15));
                    e.setViewRange(8);
                    e.setShadowed(false);
                    e.setDefaultBackground(false);
                    paint(e, n, 0, 0.7);
                }));
            }
            glow[i] = new Ray(parts, band, u);
        }
    }

    /** Яркость луча: по ленте бегут светлые и тёмные места, к концам она гаснет. */
    private static double shine(int band, double u, double time) {
        double k = 0.62 + 0.38 * Math.sin(u * 23 + band * 3 + time * 0.31) * Math.sin(u * 9 - time * 0.17 + band) + 0.16 * Math.sin(u * 71 + band);
        return Math.max(0.15, Math.min(1, k)) * Math.min(1, Math.sin(Math.PI * u) * 2.8);
    }

    private void wave() {
        double time = t / 20.0;
        for (Ray r : glow) {
            if (r == null) continue;
            double k = shine(r.band, r.u, time), tall = 0.7 + 0.5 * k + 0.16 * Math.sin(r.u * 41 + time * 0.5);
            for (int i = 0; i < r.parts.size(); i++) {
                TextDisplay e = r.parts.get(i);
                e.setInterpolationDelay(0);
                e.setInterpolationDuration(WAVE);
                paint(e, i, k, tall);
            }
        }
    }

    private void paint(TextDisplay e, int i, double k, double tall) {
        int[] c = SKY[w.getTime() > 17000 ? 1 : 0][i];
        double from = 0;
        for (int j = 0; j < i; j++) from += TALL[j];
        e.setBackgroundColor(Color.fromARGB((int) (c[0] * k), c[1], c[2], c[3])); // фон пробела при масштабе 8 на 4 занимает ровно один блок
        e.setTransformation(new Transformation(new Vector3f(0, (float) (from * tall), 0), new Quaternionf(), new Vector3f(8 * 8.6f, (float) (4 * TALL[i] * tall), 1), new Quaternionf()));
    }

    // ---------- тройка ----------

    /** Нога коня: где бедро и в какой фазе она машет. */
    private record Leg(BlockDisplay e, double ahead, double side, double phase) {}

    private final List<BlockDisplay> sleigh = new ArrayList<>();
    private final List<Leg> legs = new ArrayList<>();
    private Location from;
    private double flown;
    private int next = 240;
    private static final double SPEED = 0.7, FLIGHT = 340;
    /** Где летает тройка: Z и высота начала пути. Перед ёлкой, над ярмаркой, над мастерской. */
    private static final double[][] ROUTES = {{143, 99}, {143, 99}, {61, 118}, {3, 131}};

    /** Раз в минуту с лишним тройка пролетает над картой, за полозьями остаётся искристый след. */
    private void troika() {
        if (sleigh.isEmpty()) {
            if (--next > 0) return;
            next = 1200;
            launch();
            return;
        }
        flown += SPEED;
        Location l = at(flown);
        if (flown > FLIGHT || !w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4) || !sleigh.get(0).isValid()) {
            land();
            return;
        }
        if (t % 2 == 0) for (BlockDisplay e : sleigh) e.teleport(l);
        if (t % 4 == 0) for (Leg q : legs) {
            q.e.setInterpolationDelay(0);
            q.e.setInterpolationDuration(4);
            q.e.setTransformationMatrix(leg(q));
        }
        double f = from.getYaw() < 0 ? 1 : -1;
        for (int s = -1; s <= 1; s += 2) w.spawnParticle(Particle.FIREWORK, l.getX() - f * 4, l.getY() + 0.4, l.getZ() + s * 1.3, 1, 0.3, 0.1, 0.2, 0.01, null, true);
        if (t % 8 == 0) w.playSound(l, Sound.BLOCK_NOTE_BLOCK_BELL, SoundCategory.AMBIENT, 2.4f, t % 16 == 0 ? 1.8f : 1.6f);
    }

    /** Точка пути: пологая дуга с запада на восток или обратно. */
    private Location at(double d) {
        return from.clone().add((from.getYaw() < 0 ? 1 : -1) * d, 8 * Math.sin(Math.PI * Math.max(0, Math.min(1, d / FLIGHT))) + 0.35 * Math.sin(d * 0.35), 0);
    }

    private void launch() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean east = r.nextBoolean();
        double[] q = ROUTES[r.nextInt(ROUTES.length)];
        from = new Location(w, arena.map.axis + (east ? -1 : 1) * FLIGHT / 2, q[1], q[0] + r.nextDouble(-2.5, 2.5), east ? -90 : 90, 0);
        if (!w.isChunkLoaded(from.getBlockX() >> 4, from.getBlockZ() >> 4)) return;
        flown = 0;
        for (int i = -1; i <= 1; i++) horse(i == 0 ? 8.4 : 7.4, i * 2.1);
        // сани. У каждой детали: сдвиг вперёд, вверх, вбок, наклон и размеры поперёк, вверх, вдоль
        piece(Material.RED_CONCRETE, 0, 1.3, 0, 0, 2.6, 0.5, 5);
        piece(Material.RED_CONCRETE, -2.4, 2.5, 0, 0.2, 2.6, 2.2, 0.4);
        piece(Material.RED_CONCRETE, 2.5, 1.9, 0, -0.35, 2.5, 1.2, 0.35);
        for (int s = -1; s <= 1; s += 2) {
            piece(Material.RED_CONCRETE, -0.9, 2, s * 1.2, 0, 0.28, 1, 3.2);
            piece(Material.GOLD_BLOCK, 0.1, 0.35, s * 1.15, 0, 0.2, 0.2, 6);
            piece(Material.GOLD_BLOCK, 3.35, 0.7, s * 1.15, 0.7, 0.2, 1, 0.2);
            for (int k = -1; k <= 1; k += 2) piece(Material.GOLD_BLOCK, k * 1.5, 0.75, s * 1.15, 0, 0.16, 0.8, 0.16);
            piece(Material.GOLD_BLOCK, 5, 2.1, s * 0.8, 0.06, 0.09, 0.09, 4.4);
        }
        piece(Material.OCHRE_FROGLIGHT, 2.9, 2.7, 0, 0, 0.4, 0.5, 0.4);
        piece(Material.BROWN_WOOL, -1.4, 2.8, 0, 0.1, 1.9, 1.9, 1.6);
        piece(Material.LIME_CONCRETE, -1.6, 3.95, 0.5, 0.2, 0.8, 0.8, 0.8);
        piece(Material.YELLOW_CONCRETE, -1.1, 3.9, -0.5, 0, 0.7, 0.7, 0.7);
        // Дед Мороз: шуба, рукава, борода, лицо, шапка
        piece(Material.RED_CONCRETE, 0.6, 2.7, 0, 0, 1.4, 1.9, 1);
        for (int s = -1; s <= 1; s += 2) piece(Material.RED_CONCRETE, 1.2, 2.9, s * 0.75, 0.5, 0.35, 0.4, 1.3);
        piece(Material.WHITE_WOOL, 1.12, 3.1, 0, 0.15, 0.7, 1, 0.25);
        piece(Material.PINK_TERRACOTTA, 0.65, 4, 0, 0, 0.75, 0.75, 0.75);
        piece(Material.WHITE_WOOL, 0.65, 4.45, 0, 0, 0.95, 0.25, 0.95);
        piece(Material.RED_CONCRETE, 0.65, 4.8, 0, 0, 0.75, 0.6, 0.75);
    }

    private void horse(double z, double x) {
        piece(Material.WHITE_CONCRETE, z, 2.15, x, 0, 0.95, 1.05, 2.5);
        piece(Material.WHITE_CONCRETE, z + 1.45, 3, x, 0.55, 0.5, 1.6, 0.7);
        piece(Material.WHITE_CONCRETE, z + 2.2, 3.7, x, 0.35, 0.46, 0.5, 1.15);
        piece(Material.LIGHT_GRAY_WOOL, z + 1.1, 3.2, x, 0.55, 0.2, 1.5, 0.3);
        piece(Material.LIGHT_GRAY_WOOL, z - 1.5, 2.1, x, 0.6, 0.24, 1.3, 0.28);
        piece(Material.RED_CONCRETE, z - 0.1, 2.7, x, 0, 1, 0.14, 0.9);
        piece(Material.GOLD_BLOCK, z + 1.2, 2.5, x, 0.5, 0.62, 0.2, 0.85);
        for (int s = -1; s <= 1; s += 2) {
            piece(Material.WHITE_CONCRETE, z + 1.8, 4.1, x + s * 0.16, 0, 0.13, 0.32, 0.13);
            for (int k = -1; k <= 1; k += 2) {
                Leg q = new Leg(piece(Material.WHITE_CONCRETE, 0, 0, 0, 0, 1, 1, 1), z + k * 0.95, x + s * 0.3, (k > 0 ? 0 : Math.PI) + s * 0.35 + x);
                legs.add(q);
                q.e.setTransformationMatrix(leg(q));
            }
        }
    }

    private Matrix4f leg(Leg q) {
        return new Matrix4f().translate((float) q.side, 1.8f, (float) q.ahead).rotateX((float) (0.8 * Math.sin(t * 0.55 + q.phase))).scale(0.28f, 1.6f, 0.28f).translate(-0.5f, -1, -0.5f);
    }

    private BlockDisplay piece(Material m, double ahead, double up, double side, double tilt, double sx, double sy, double sz) {
        BlockDisplay d = w.spawn(at(0), BlockDisplay.class, false, e -> {
            e.setPersistent(false);
            e.setBlock(m.createBlockData());
            e.setTransformationMatrix(new Matrix4f().translate((float) side, (float) up, (float) ahead).rotateX((float) tilt).scale((float) sx, (float) sy, (float) sz).translate(-0.5f, -0.5f, -0.5f));
            e.setTeleportDuration(3);
            e.setBrightness(new Display.Brightness(13, 15));
            e.setViewRange(4);
        });
        sleigh.add(d);
        return d;
    }

    private void land() {
        for (Entity e : sleigh) e.remove();
        sleigh.clear();
        legs.clear();
    }

    /** Неигровая фигурка: стоит, куда поставили, и ничего не делает сама. */
    private static void calm(LivingEntity e, double scale) {
        e.setPersistent(false);
        e.setAI(false);
        e.setGravity(false);
        e.setInvulnerable(true);
        e.setCollidable(false);
        e.setSilent(true);
        e.setRemoveWhenFarAway(false);
        if (e.getAttribute(Attribute.SCALE) != null) e.getAttribute(Attribute.SCALE).setBaseValue(scale);
    }

    // ---------- каток ----------

    private record Skater(Villager who, int team, double radius, double speed, double[] angle) {}

    private final List<Skater> skaters = new ArrayList<>();
    private static final Villager.Profession[] JOBS = {Villager.Profession.NONE, Villager.Profession.FARMER, Villager.Profession.LIBRARIAN, Villager.Profession.CLERIC, Villager.Profession.BUTCHER, Villager.Profession.SHEPHERD};

    /** Пока рядом есть люди, по кругу катаются жители с детьми. */
    private void skate() {
        if (t % 40 == 0) for (int team = 0; team < 2; team++) {
            int side = team;
            Location c = new Location(w, arena.map.worldX(team, 83.5), LOW + 1, 98.5);
            boolean near = false;
            for (Player p : w.getPlayers()) near |= p.getLocation().distanceSquared(c) < 110 * 110;
            boolean there = skaters.stream().anyMatch(s -> s.team == side);
            if (near && !there && w.isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4)) for (int i = 0; i < 7; i++) {
                int n = i;
                skaters.add(new Skater(w.spawn(c, Villager.class, false, v -> {
                    calm(v, 1);
                    v.setVillagerType(Villager.Type.SNOW);
                    v.setProfession(JOBS[n % JOBS.length]);
                    if (n % 3 == 2) v.setBaby();
                    else v.setAdult();
                }), team, 5 + i % 3 * 1.7, 0.16 + 0.03 * (i % 4), new double[] {i * 0.9}));
            } else if (!near && there) skaters.removeIf(s -> {
                if (s.team == side) s.who.remove();
                return s.team == side;
            });
        }
        skaters.removeIf(s -> !s.who.isValid());
        for (Skater s : skaters) {
            s.angle[0] += s.speed * 2 / s.radius;
            double a = s.angle[0] * (s.team == 0 ? 1 : -1), q = s.radius + 0.5 * Math.sin(s.angle[0] * 2.3 + s.speed * 90), dir = s.team == 0 ? 1 : -1;
            s.who.teleport(new Location(w, arena.map.worldX(s.team, 83.5) + Math.cos(a) * q, LOW + 1, 98.5 + Math.sin(a) * q, (float) Math.toDegrees(Math.atan2(Math.sin(a) * dir, Math.cos(a) * dir)), 0));
        }
    }

    // ---------- салют и музыка ----------

    private static final Color[] SPARK = {Color.fromRGB(0xFF4A4A), Color.fromRGB(0x4FA3FF), Color.fromRGB(0xFFD23D), Color.fromRGB(0x6BE07A), Color.fromRGB(0xC77BFF), Color.fromRGB(0xFFFFFF)};

    /** Залп над горой примерно раз в минуту. */
    private void salute() {
        int k = t % 1100;
        if (k < 1000 || k % 14 != 0) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location l = new Location(w, arena.map.axis + r.nextDouble(-95, 95), r.nextDouble(112, 126), r.nextDouble(-14, 40));
        if (!w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) return;
        w.spawn(l, Firework.class, f -> {
            f.setPersistent(false);
            FireworkMeta m = f.getFireworkMeta();
            m.setPower(1);
            FireworkEffect.Type[] kind = {FireworkEffect.Type.BALL_LARGE, FireworkEffect.Type.BURST, FireworkEffect.Type.STAR, FireworkEffect.Type.BALL_LARGE};
            m.addEffect(FireworkEffect.builder().with(kind[r.nextInt(kind.length)]).withColor(SPARK[r.nextInt(SPARK.length)], SPARK[r.nextInt(SPARK.length)]).withFade(SPARK[r.nextInt(SPARK.length)]).trail(r.nextBoolean()).flicker(r.nextBoolean()).build());
            f.setFireworkMeta(m);
        });
    }

    /** «Jingle Bells» Джеймса Пирпонта, 1857 год: полутон от соль и длительность в восьмых. */
    private static final int[][] TUNE = {{4, 2}, {4, 2}, {4, 4}, {4, 2}, {4, 2}, {4, 4}, {4, 2}, {7, 2}, {0, 3}, {2, 1}, {4, 8}, {5, 2}, {5, 2}, {5, 3}, {5, 1}, {5, 2}, {4, 2}, {4, 2}, {4, 1}, {4, 1}, {4, 2}, {2, 2}, {2, 2}, {4, 2}, {2, 4}, {7, 4},
        {4, 2}, {4, 2}, {4, 4}, {4, 2}, {4, 2}, {4, 4}, {4, 2}, {7, 2}, {0, 3}, {2, 1}, {4, 8}, {5, 2}, {5, 2}, {5, 3}, {5, 1}, {5, 2}, {4, 2}, {4, 2}, {4, 1}, {4, 1}, {7, 2}, {7, 2}, {5, 2}, {2, 2}, {0, 8}};
    private int note, pause = 60;

    /** Музыкальная шкатулка под ёлкой: слышно только на площади. */
    private void music() {
        if (--pause > 0) return;
        if (note == TUNE.length) {
            note = 0;
            pause = 1200;
            return;
        }
        int[] q = TUNE[note++];
        pause = q[1] * 3;
        w.playSound(new Location(w, arena.map.axis, LOW + 3, 140), Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.RECORDS, 1.7f, (float) Math.pow(2, (q[0] - 5) / 12.0));
    }
}
