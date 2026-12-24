package td.view;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import td.core.Ev;
import td.core.Game;
import td.core.Mob;
import td.core.Potion;

/** Весь показ одного матча: читает состояние и события правил и рисует их в мире. */
public final class Show {
    public final Arena a;
    public final Game game;
    public final Fx fx;
    public final Dolls dolls;
    public final Towers towers;
    /** Откуда стреляет человек с этим номером. null: это бот, в мире его не видно. */
    public IntFunction<Location> eye = id -> null;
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
            guards[t][i] = towers.person(a.of(t, a.map.guards[i]), t, Material.BOW, t * 2 + i + 4);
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
                if (e.unit.kind == Mob.CREEPER) {
                    a.world.spawnParticle(Particle.EXPLOSION, l, 1, 0, 0, 0, 0);
                    fx.sound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.35, 1.3);
                } else fx.sound(l, Sound.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, e.damage > 5 ? 1 : 0.35, e.damage > 5 ? 0.6 : 0.9 + Math.random() * 0.2);
            }
            case SKY -> a.world.strikeLightningEffect(a.road(e.team, e.s, e.side, 0));
            case POTION -> splash(e.cloud, e.team);
            case WAVE -> {
                Location l = a.road(e.team, 0, 0, 1);
                a.world.spawnParticle(Particle.REVERSE_PORTAL, l, 60, 1, 1, 1, 0.15);
                fx.sound(l, Sound.BLOCK_PORTAL_TRIGGER, 0.35, 1.6);
            }
            case SLASH -> {
                Location l = dolls.at(e.unit, 0.6);
                a.world.spawnParticle(Particle.SWEEP_ATTACK, l, 1, 0, 0, 0, 0);
                if (e.flag) a.world.spawnParticle(Particle.CRIT, l, 10, 0.3, 0.4, 0.3, 0.2);
                fx.sound(l, e.flag ? Sound.ENTITY_PLAYER_ATTACK_CRIT : Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.6, 1);
            }
            case SKILL -> skill(e);
            case BREW -> brew(e);
            case HUSH -> {
                Location l = dolls.at(e.unit, 1.15);
                fx.popup(l, Text.of("сбита", Text.BAD));
                fx.sound(l, Sound.ENTITY_WITCH_HURT, 0.8, 1);
            }
            case DONE -> { }
            default -> towers.handle(e);
        }
    }

    /** Ведьма бросает склянку в раненого: видно, кого она лечит и на сколько. */
    private void brew(Ev e) {
        Game.Unit m = e.units.get(0);
        Location from = dolls.at(e.unit, 0.85);
        int fly = 7;
        fx.rocket(from, dolls.at(m, 0.6), fly, 0.5, Material.SPLASH_POTION, 0.6, Particle.WITCH);
        fx.sound(from, Sound.ENTITY_WITCH_THROW, 0.6, 1);
        fx.later(fly, () -> {
            if (m.dead) return;
            Location l = dolls.at(m, 0.8);
            a.world.spawnParticle(Particle.HEART, l, 3, 0.35, 0.25, 0.35, 0);
            fx.popup(dolls.at(m, 1.1), Text.of("+" + Text.num(e.damage), Text.GOOD));
            fx.sound(l, Sound.ENTITY_SPLASH_POTION_BREAK, 0.35, 1.3);
        });
    }

    // ---------- способности меча и лука ----------

    private void skill(Ev e) {
        World w = a.world;
        Location c = a.road(e.team, e.s, 0, 0.1), from = eye.apply(e.player);
        if (from == null) from = c.clone().add(0, 6, 0);
        switch (e.skill) {
            case FROST -> {
                fx.ring(c, e.radius, 8, 5, l -> w.spawnParticle(Particle.SNOWFLAKE, l, 3, 0.15, 0.3, 0.15, 0.02));
                fx.sound(c, Sound.BLOCK_GLASS_BREAK, 1, 0.7);
                fx.sound(c, Sound.ENTITY_PLAYER_HURT_FREEZE, 1, 0.8);
                for (Game.Unit u : e.units) if (!u.dead && u.stun > game.t) cage(u);
            }
            case FLAME -> {
                fx.ring(c, e.radius, 9, 6, l -> w.spawnParticle(Particle.FLAME, l, 3, 0.15, 0.2, 0.15, 0.03));
                fx.sound(c, Sound.ITEM_FIRECHARGE_USE, 1, 0.8);
            }
            case QUAKE -> {
                BlockData ground = a.road(e.team, e.s, 0, -0.5).getBlock().getBlockData();
                fx.ring(c, e.radius, 8, 4, l -> w.spawnParticle(Particle.BLOCK, l, 5, 0.3, 0.1, 0.3, ground));
                for (int i = 0; i < 12; i++) { // куски дороги подпрыгивают
                    Location l = a.road(e.team, Math.max(0, Math.min(a.track.length, e.s + (Math.random() - 0.5) * 2 * e.radius)), (Math.random() - 0.5) * 4, 0.1), to = l.clone().add(Math.random() - 0.5, 0, Math.random() - 0.5);
                    fx.lob(l, to, 14, 1.2 + Math.random(), fx.block(l, ground, Fx.shape(0, 0, 0, 0.5, 0.5, 0.5, Math.random() * 6, 25)), null, null);
                }
                fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 0.8, 0.6);
                fx.sound(c, Sound.BLOCK_ANVIL_LAND, 0.5, 0.5);
            }
            case SPIKES -> fx.repeat(22, (int) (e.damage * 20), () -> game.phase == Game.Phase.END, () -> {
                for (double s = e.s - e.radius + 0.5; s < e.s + e.radius; s += 1.6) for (double q = -1.7; q <= 1.8; q += 1.7) {
                    if (s < 0 || s > a.track.length) continue;
                    Location l = a.road(e.team, s, q, 0);
                    l.setYaw((float) (Math.random() * 360));
                    fx.own(w.spawn(l, EvokerFangs.class, false, f -> f.setPersistent(false)));
                }
            });
            case GATLING -> fx.sound(from, Sound.ITEM_CROSSBOW_LOADING_END, 1, 1.4);
            case BAZOOKA -> {
                fx.rocket(from, c, 10, 0.4, Material.FIRE_CHARGE, 1.2, Particle.FLAME);
                fx.sound(from, Sound.ENTITY_GHAST_SHOOT, 0.8, 1.2);
            }
            case SHULKER -> {
                for (int i = 0; i < e.count; i++) fx.rocket(from, dolls.at(e.units.get(i % e.units.size()), 0.6), 14, 1 + Math.random() * 1.6, Material.SHULKER_SHELL, 0.6, Particle.END_ROD);
                fx.sound(from, Sound.ENTITY_SHULKER_SHOOT, 1, 1);
            }
            case SNIPER -> {
                Location to = dolls.at(e.units.get(0), 0.6);
                fx.line(from, to, 0.3, Particle.ELECTRIC_SPARK);
                w.spawnParticle(Particle.EXPLOSION, to, 1, 0, 0, 0, 0);
                fx.sound(from, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1, 0.7);
                fx.sound(to, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.6, 1.4);
            }
        }
    }

    /** Глыба льда вокруг замороженного моба, пока он стоит. */
    private void cage(Game.Unit u) {
        LivingEntity b = dolls.body(u);
        double h = b == null ? 1.8 : b.getHeight(), wide = (b == null ? 0.6 : b.getWidth()) + 0.4;
        Location l = dolls.at(u, 0);
        l.setYaw(0);
        l.setPitch(0);
        BlockDisplay d = fx.block(l, Fx.data("ice"), Fx.shape(0, h / 2, 0, wide, h + 0.3, wide, 0, 0));
        fx.run(t -> {
            if (!u.dead && u.stun > game.t && d.isValid()) return false;
            a.world.spawnParticle(Particle.BLOCK, l.clone().add(0, h / 2, 0), 12, wide / 3, h / 3, wide / 3, Fx.data("ice"));
            d.remove();
            return true;
        });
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
