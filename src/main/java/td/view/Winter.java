package td.view;

import java.util.ArrayList;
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
import org.bukkit.entity.Horse;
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
        if (glow.isEmpty()) {
            if (t % 10 == 0) kindle();
        } else if (t % WAVE == 0) wave();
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
        for (Ray r : glow) for (Entity e : r.parts) e.remove();
        for (Skater s : skaters) s.who.remove();
        glow.clear();
        skaters.clear();
        land();
    }

    int size() {
        return glow.size() + skaters.size() + sleigh.size();
    }

    // ---------- северное сияние ----------

    /** Один вертикальный луч: несколько прозрачных полотен друг над другом. Они всегда повёрнуты к зрителю. */
    private record Ray(List<TextDisplay> parts, int band, double u) {}

    private static final int WAVE = 60;
    private final List<Ray> glow = new ArrayList<>();
    /** Цвета снизу вверх: прозрачность, красный, зелёный, синий. Второй ряд для Армагеддона. */
    private static final int[][][] SKY = {
        {{70, 190, 255, 205}, {104, 80, 255, 160}, {74, 50, 235, 175}, {46, 60, 190, 220}, {24, 140, 110, 240}},
        {{70, 255, 210, 170}, {104, 255, 90, 60}, {74, 240, 50, 60}, {46, 210, 40, 110}, {24, 160, 50, 170}},
    };
    private static final double[] TALL = {1.6, 6, 8, 10, 12};

    /** Развешивает лучи двумя волнистыми лентами высоко над горой. */
    private void kindle() {
        for (int band = 0; band < 2; band++) for (int i = 0; i < 36; i++) {
            double u = i / 35.0;
            double[] p = ribbon(band, u, 0);
            Location l = new Location(w, p[0], p[1], p[2]);
            if (!w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) continue;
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
                    e.setTeleportDuration(59);
                    paint(e, n, band(0, 0, 0), 0.1);
                }));
            }
            glow.add(new Ray(parts, band, u));
        }
        if (!glow.isEmpty()) wave();
    }

    private static double[] ribbon(int band, double u, double time) {
        double x = -60 + 380 * u, a = u * 11 + band * 2.4 + time * 0.07;
        return new double[] {x, 176 + band * 16 + 5 * Math.sin(u * 7 + band * 2 + time * 0.05), (band == 0 ? 34 : -4) + 17 * Math.sin(a) + 6 * Math.sin(a * 2.3 + 1)};
    }

    /** Яркость луча: по ленте бегут светлые и тёмные места, к концам она гаснет. */
    private static double band(int band, double u, double time) {
        double k = 0.55 + 0.45 * Math.sin(u * 23 + band * 3 + time * 0.31) * Math.sin(u * 9 - time * 0.17 + band);
        return Math.max(0.12, k) * Math.min(1, Math.sin(Math.PI * Math.min(1, Math.max(0, u))) * 2.6);
    }

    private void wave() {
        double time = t / 20.0;
        for (Ray r : glow) {
            double[] p = ribbon(r.band, r.u, time);
            double k = band(r.band, r.u, time), tall = 0.75 + 0.5 * k + 0.18 * Math.sin(r.u * 41 + time * 0.5);
            Location l = new Location(w, p[0], p[1], p[2]);
            for (int i = 0; i < r.parts.size(); i++) {
                TextDisplay e = r.parts.get(i);
                if (!e.isValid()) continue;
                e.teleport(l);
                e.setInterpolationDelay(0);
                e.setInterpolationDuration(WAVE);
                paint(e, i, k, tall);
            }
        }
        if (glow.stream().anyMatch(r -> !r.parts.get(0).isValid())) { // часть неба выгрузилась вместе с чанками: зажжём заново
            for (Ray r : glow) for (Entity e : r.parts) e.remove();
            glow.clear();
        }
    }

    private void paint(TextDisplay e, int i, double k, double tall) {
        int[] c = SKY[w.getTime() > 17000 ? 1 : 0][i];
        double from = 0;
        for (int j = 0; j < i; j++) from += TALL[j];
        e.setBackgroundColor(Color.fromARGB((int) (c[0] * k), c[1], c[2], c[3])); // фон пробела при масштабе 8 на 4 занимает ровно один блок
        e.setTransformation(new Transformation(new Vector3f(0, (float) (from * tall), 0), new Quaternionf(), new Vector3f(8 * 11.2f, (float) (4 * TALL[i] * tall), 1), new Quaternionf()));
    }

    // ---------- тройка ----------

    private record Part(Entity e, double ahead, double side, double up) {}

    private final List<Part> sleigh = new ArrayList<>();
    private Location from;
    private double fx, fz, flown;
    private int next = 260;
    private static final double SPEED = 0.72, FLIGHT = 300;

    /** Раз в минуту с лишним тройка пролетает над картой, за полозьями остаётся искристый след. */
    private void troika() {
        if (sleigh.isEmpty()) {
            if (--next > 0) return;
            next = 1300;
            launch();
            return;
        }
        flown += SPEED;
        Location l = at(flown);
        if (flown > FLIGHT || !w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4) || sleigh.stream().anyMatch(q -> !q.e.isValid())) {
            land();
            return;
        }
        if (t % 2 == 0) for (Part q : sleigh) q.e.teleport(at(flown + q.ahead).add(-fz * q.side, q.up, fx * q.side));
        for (int s = -1; s <= 1; s += 2) w.spawnParticle(Particle.FIREWORK, l.getX() - fx * 5 - fz * s * 1.6, l.getY() + 0.3, l.getZ() - fz * 5 + fx * s * 1.6, 1, 0.3, 0.1, 0.3, 0.01, null, true);
        if (t % 9 == 0) w.playSound(l, Sound.BLOCK_NOTE_BLOCK_BELL, SoundCategory.AMBIENT, 3, t % 18 == 0 ? 1.8f : 1.6f);
    }

    /** Точка пути: дуга над картой. */
    private Location at(double d) {
        Location l = from.clone().add(fx * d, 16 * Math.sin(Math.PI * Math.max(0, Math.min(1, d / FLIGHT))), fz * d);
        l.setYaw((float) Math.toDegrees(Math.atan2(-fx, fz)));
        return l;
    }

    private void launch() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        boolean east = r.nextBoolean();
        double z = r.nextDouble(60, 130), a = r.nextDouble(-0.3, 0.3);
        fx = (east ? 1 : -1) * Math.cos(a);
        fz = Math.sin(a);
        from = new Location(w, arena.map.axis - fx * FLIGHT / 2, 126, z - fz * FLIGHT / 2);
        if (!w.isChunkLoaded(from.getBlockX() >> 4, from.getBlockZ() >> 4)) return;
        flown = 0;
        for (int i = -1; i <= 1; i++) sleigh.add(new Part(w.spawn(at(0), Horse.class, false, h -> {
            calm(h, 2.1);
            h.setAdult();
            h.setColor(Horse.Color.WHITE);
            h.setStyle(Horse.Style.NONE);
        }), i == 0 ? 9.5 : 8, i * 3.4, 0));
        // сани: середина, сдвиг вперёд, вверх, вбок и размеры каждой детали
        piece(Material.RED_CONCRETE, 0, 1.3, 0, 2.8, 0.5, 5.4);
        piece(Material.RED_CONCRETE, -2.5, 2.4, 0, 2.8, 2, 0.45);
        piece(Material.RED_CONCRETE, 2.6, 1.9, 0, 2.6, 1.1, 0.4);
        for (int s = -1; s <= 1; s += 2) {
            piece(Material.RED_CONCRETE, -0.9, 2, s * 1.3, 0.3, 1, 3.4);
            piece(Material.GOLD_BLOCK, 0.2, 0.35, s * 1.25, 0.22, 0.22, 6.6);
            piece(Material.GOLD_BLOCK, 3.5, 0.75, s * 1.25, 0.22, 0.9, 0.22);
            piece(Material.GOLD_BLOCK, -1.6, 0.8, s * 1.25, 0.18, 0.8, 0.18);
            piece(Material.GOLD_BLOCK, 1.6, 0.8, s * 1.25, 0.18, 0.8, 0.18);
            piece(Material.GOLD_BLOCK, 5.6, 2, s * 0.9, 0.1, 0.1, 5);
        }
        piece(Material.BROWN_WOOL, -1.5, 2.8, 0, 2, 2, 1.8);
        piece(Material.LIME_CONCRETE, -1.6, 4, 0.5, 0.8, 0.8, 0.8);
        piece(Material.YELLOW_CONCRETE, -1.2, 3.9, -0.5, 0.7, 0.7, 0.7);
        // Дед Мороз: шуба, борода, лицо, шапка
        piece(Material.RED_WOOL, 0.7, 2.7, 0, 1.5, 1.9, 1.1);
        piece(Material.WHITE_WOOL, 1.25, 2.9, 0, 0.7, 1, 0.3);
        piece(Material.PINK_TERRACOTTA, 0.75, 4, 0, 0.8, 0.8, 0.8);
        piece(Material.WHITE_WOOL, 0.75, 4.5, 0, 1, 0.25, 1);
        piece(Material.RED_WOOL, 0.75, 4.85, 0, 0.8, 0.6, 0.8);
    }

    private void piece(Material m, double ahead, double up, double side, double sx, double sy, double sz) {
        sleigh.add(new Part(w.spawn(at(0), BlockDisplay.class, false, e -> {
            e.setPersistent(false);
            e.setBlock(m.createBlockData());
            e.setTransformationMatrix(new Matrix4f().translate((float) side, (float) up, (float) ahead).scale((float) sx, (float) sy, (float) sz).translate(-0.5f, -0.5f, -0.5f));
            e.setTeleportDuration(3);
            e.setBrightness(new Display.Brightness(12, 15));
            e.setViewRange(4);
        }), 0, 0, 0));
    }

    private void land() {
        for (Part q : sleigh) q.e.remove();
        sleigh.clear();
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
