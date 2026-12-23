package td.view;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Mannequin;
import td.core.Ev;
import td.core.Game;
import td.core.Potion;
import td.map.Islands;

/** Весь показ одного матча: читает состояние и события правил и рисует их в мире. */
public final class Show {
    public final Arena a;
    public final Game game;
    public final Fx fx;
    public final Dolls dolls;
    public final Towers towers;
    private final Mannequin[][] guards = new Mannequin[2][2];
    private final Map<Integer, BlockDisplay> mines = new HashMap<>();
    /** Дорога под зельем: что было на месте блока и сколько зелий на нём лежит. */
    private final Map<Block, BlockData> covered = new HashMap<>();
    private final Map<Block, Integer> layers = new HashMap<>();
    private final Map<Integer, List<Block>> carpets = new HashMap<>();

    public Show(Arena a, Game game) {
        this.a = a;
        this.game = game;
        fx = new Fx(a.world);
        dolls = new Dolls(a, game);
        towers = new Towers(a, dolls, fx);
        for (int t = 0; t < 2; t++) for (int i = 0; i < 2; i++) {
            Location l = new Location(a.world, a.map.worldX(t, Islands.GATE + 1.6), Islands.YARD + 16, Islands.LOBBY_Z + (i == 0 ? -2.5 : 3.5), t == 0 ? 90 : -90, 10);
            guards[t][i] = towers.person(l, t, Material.BOW, t * 2 + i + 4);
        }
    }

    public void tick() {
        dolls.tick();
        for (Ev e : new ArrayList<>(game.events)) handle(e);
        game.events.clear();
        towers.tick();
        fx.tick();
        if (game.t % 4 == 0) mines();
        clouds();
    }

    /** После промотки: кукол погибших убирает, башни ставит заново по состоянию правил. */
    public void resync() {
        dolls.clear();
        towers.clear();
        for (Game.Team T : game.teams) for (Game.Built w : T.towers) towers.put(w, T.id);
    }

    public void clear() {
        dolls.clear();
        towers.clear();
        for (BlockDisplay d : mines.values()) d.remove();
        mines.clear();
        covered.forEach((b, d) -> b.setBlockData(d, false));
        covered.clear();
        layers.clear();
        carpets.clear();
        fx.clear();
    }

    private void handle(Ev e) {
        switch (e.type) {
            case DIE -> dolls.die(e.unit);
            case FALL -> fx.sound(a.road(e.team, e.s, e.side, 1), Sound.ENTITY_SKELETON_HORSE_DEATH, 0.7, 1);
            case BOOM -> fx.boom(a.road(e.team, e.s, e.side, 0.1), e.radius);
            case GUARD -> {
                Mannequin g = guards[e.team][e.count % 2];
                if (!g.isValid()) return;
                Location to = dolls.at(e.unit, 0.6), from = g.getLocation().add(0, 1.5, 0);
                float y = Towers.yaw(from, to);
                g.setRotation(y, Towers.pitch(from, to));
                g.setBodyYaw(y);
                g.swingMainHand();
                fx.arrow(from, to, false);
                fx.sound(from, Sound.ENTITY_ARROW_SHOOT, 0.25, 1.1);
            }
            case CASTLE -> {
                dolls.swing(e.unit);
                Location l = a.road(e.team, a.track.length + 0.6, (Math.random() - 0.5) * 3, 1 + Math.random() * 1.5);
                a.world.spawnParticle(Particle.BLOCK, l, 8, 0.3, 0.3, 0.3, Fx.data("dark_oak_planks"));
                a.world.spawnParticle(Particle.DAMAGE_INDICATOR, l, 1, 0.2, 0.2, 0.2, 0.05);
                fx.sound(l, Sound.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, e.damage > 5 ? 1 : 0.35, e.damage > 5 ? 0.6 : 0.9 + Math.random() * 0.2);
            }
            case SKY -> a.world.strikeLightningEffect(a.road(e.team, e.s, e.side, 0));
            case POTION -> splash(e.cloud, e.team);
            case WAVE -> {
                Location l = a.road(e.team, 0, 0, 1);
                a.world.spawnParticle(Particle.REVERSE_PORTAL, l, 60, 1, 1, 1, 0.15);
                fx.sound(l, Sound.BLOCK_PORTAL_TRIGGER, 0.35, 1.6);
            }
            default -> towers.handle(e);
        }
    }

    /** Мины на дороге: ставит новые, убирает сработавшие. */
    private void mines() {
        java.util.Set<Integer> live = new java.util.HashSet<>();
        for (Game.Team T : game.teams) for (Game.Mine m : T.mines) {
            live.add(m.id);
            if (mines.containsKey(m.id)) continue;
            Location l = a.road(T.id, m.s, m.side, 0);
            l.setYaw(0);
            l.setPitch(0);
            mines.put(m.id, fx.block(l, Fx.data("tnt"), Fx.shape(0, 0.06, 0, 0.55, 0.2, 0.55, m.id, 0)));
            a.world.spawnParticle(Particle.SMOKE, l, 4, 0.1, 0.1, 0.1, 0.01);
        }
        mines.entrySet().removeIf(e -> {
            if (live.contains(e.getKey())) return false;
            e.getValue().remove();
            return true;
        });
    }

    // ---------- зелья ----------

    private void splash(Game.Cloud c, int team) {
        Location l = a.road(team, (c.a + c.b) / 2, 0, 0.3);
        fx.sound(l, Sound.ENTITY_SPLASH_POTION_BREAK, 1, 0.9);
        String[] floor = c.kind == Potion.INFERNO ? new String[] {"magma_block", "magma_block", "netherrack"} : c.kind == Potion.FREEZE ? new String[] {"packed_ice", "blue_ice", "snow_block"} : null;
        if (floor == null) return;
        List<Block> list = new ArrayList<>();
        for (double s = Math.max(0, c.a); s <= Math.min(a.track.length, c.b); s += 0.5) for (double q = -a.track.road / 2.0 + 0.25; q < a.track.road / 2.0; q += 0.5) {
            Block b = a.road(team, s, q, -0.5).getBlock();
            if (list.contains(b) || b.getType().isAir() || b.getBlockData() instanceof Slab) continue; // на ступенях мостов плиты не трогаем
            list.add(b);
            covered.putIfAbsent(b, b.getBlockData());
            layers.merge(b, 1, Integer::sum);
            b.setBlockData(Fx.data(floor[(int) (Math.random() * floor.length)]), false);
        }
        carpets.put(c.id, list);
    }

    private void clouds() {
        java.util.Set<Integer> live = new java.util.HashSet<>();
        for (Game.Team T : game.teams) for (Game.Cloud c : T.clouds) {
            live.add(c.id);
            for (int i = 0; i < 3; i++) {
                double s = Math.max(0, Math.min(a.track.length, c.a + Math.random() * (c.b - c.a)));
                Location l = a.road(T.id, s, (Math.random() - 0.5) * (a.track.road - 0.4), 0.15);
                switch (c.kind) {
                    case INFERNO -> {
                        a.world.spawnParticle(Particle.FLAME, l, 2, 0.2, 0.1, 0.2, 0.03);
                        if (i == 0 && game.t % 3 == 0) a.world.spawnParticle(Particle.LAVA, l, 1);
                    }
                    case FREEZE -> a.world.spawnParticle(Particle.SNOWFLAKE, l.add(0, 0.6, 0), 2, 0.3, 0.5, 0.3, 0.01);
                    case STORM -> a.world.spawnParticle(Particle.CLOUD, l.add(0, 7.5, 0), 2, 0.6, 0.15, 0.6, 0.01);
                    case METEOR -> {
                        if (i == 0 && (game.t - c.since) % 5 == 0) {
                            Location sky = l.clone().add(4, 13, -3);
                            fx.spark(sky, l, Material.FIRE_CHARGE, 1.3, Particle.FLAME);
                            fx.later(9, () -> fx.boom(l, 1.4));
                        }
                    }
                    case HEAL -> {
                        if (i == 0) a.world.spawnParticle(Particle.HEART, l.add(0, 0.8, 0), 1, 0.2, 0.3, 0.2, 0);
                        else a.world.spawnParticle(Particle.EFFECT, l, 1, 0.2, 0.2, 0.2, 0, new Particle.Spell(Color.fromRGB(0xF82423), 1));
                    }
                    case SPEED -> a.world.spawnParticle(Particle.EFFECT, l, 2, 0.3, 0.1, 0.3, 0, new Particle.Spell(Color.fromRGB(0x33EBFF), 1));
                }
            }
        }
        for (Iterator<Map.Entry<Integer, List<Block>>> it = carpets.entrySet().iterator(); it.hasNext();) {
            Map.Entry<Integer, List<Block>> e = it.next();
            if (live.contains(e.getKey())) continue;
            for (Block b : e.getValue()) if (layers.merge(b, -1, Integer::sum) <= 0) {
                layers.remove(b);
                BlockData d = covered.remove(b);
                if (d != null) b.setBlockData(d, false);
            }
            it.remove();
        }
    }
}
