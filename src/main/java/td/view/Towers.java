package td.view;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.entity.TeleportFlag;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import td.core.Ev;
import td.core.Game;
import td.core.Tower;
import td.map.TowerModel;
import td.map.TowerModel.Motion;
import td.map.TowerModel.Part;

/** Башни на карте: растут из блоков, крутят кристаллами, поворачивают пушки и стреляют по событиям правил. */
public final class Towers {
    private static final int HEIGHT = 20;
    private static final String[] TEAM = {"blue", "red"};
    private static final Color[] CLOTH = {Color.fromRGB(0x3355DD), Color.fromRGB(0xCC2F2F)};
    private static final String[] SKINS = {"steve", "alex", "ari", "efe", "kai", "makena", "noor", "sunny", "zuri"};

    /** Эти блоки светятся сами. */
    private static final java.util.regex.Pattern GLOW = java.util.regex.Pattern.compile("shroomlight|magma|lantern|froglight|glass|blue_ice|slime|lime_concrete");

    private static final class Piece {
        final Part part;
        final BlockDisplay e;

        Piece(Part part, BlockDisplay e) {
            this.part = part;
            this.e = e;
        }
    }

    private final class Site {
        final Game.Built w;
        final int team, size;
        final Location center;
        TowerModel model;
        final List<Piece> pieces = new ArrayList<>();
        final List<Entity> guards = new ArrayList<>();
        final List<Entity> beasts = new ArrayList<>();
        int rise = -1, busyUntil;
        double turn = Math.random() * 6, pivot;

        Site(Game.Built w, int team) {
            this.w = w;
            this.team = team;
            size = w.kind.size;
            center = a.spot(team, w.spot);
            grow();
        }

        /** Начинает расти: слой за слоем снизу вверх. */
        void grow() {
            undress();
            model = TowerModel.of(w.kind, w.lv, w.path, TEAM[team]);
            rise = 0;
            lift();
        }

        /** Кто висит низко над клеткой, поднимается на крышу: иначе башня вырастет прямо вокруг него. */
        void lift() {
            int top = HEIGHT - 1;
            while (top > 0 && !model.solid(top)) top--;
            double y = center.getY() + top + 1.2, r = size / 2.0 + 0.3;
            for (Player p : a.world.getPlayers()) {
                Location l = p.getLocation();
                if (p.getGameMode() == GameMode.SPECTATOR || Math.abs(l.getX() - center.getX()) > r || Math.abs(l.getZ() - center.getZ()) > r || l.getY() < center.getY() - 1.5 || l.getY() > y) continue;
                l.setY(y);
                p.teleport(l, TeleportFlag.EntityState.RETAIN_OPEN_INVENTORY, TeleportFlag.Relative.VELOCITY_X, TeleportFlag.Relative.VELOCITY_Y, TeleportFlag.Relative.VELOCITY_Z);
            }
        }

        void tick() {
            if (rise >= 0) {
                for (int i = 0; i < 2 && rise < HEIGHT; i++) layer(rise++);
                if (rise >= HEIGHT) {
                    rise = -1;
                    dress();
                }
                return;
            }
            if (clock % 10 == w.id % 10) for (Piece p : pieces) if (p.part.motion() == Motion.SPIN) {
                p.e.setInterpolationDelay(0);
                p.e.setInterpolationDuration(10);
                p.e.setTransformationMatrix(form(p.part, turn, 0, lift(p.part)));
            }
            if (clock % 10 == w.id % 10) turn += 0.42;
            if (busyUntil > 0 && clock > busyUntil) { // врагов давно нет: опускают луки
                busyUntil = 0;
                for (Entity g : guards) if (g instanceof LivingEntity l) l.clearActiveItem();
            }
            if (w.kind == Tower.POISON && clock % 14 == w.id % 14) a.world.spawnParticle(Particle.ITEM_SLIME, top(), 2, 0.4, 0.1, 0.4, 0);
            if (w.kind == Tower.MAGE && clock % 12 == w.id % 12) a.world.spawnParticle(Particle.SMALL_FLAME, top(), 1, 0.35, 0.35, 0.35, 0.005);
        }

        Location top() {
            return center.clone().add(0, model.muzzle, 0);
        }

        void layer(int y) {
            Block b0 = a.corner(team, w.spot);
            boolean any = false;
            for (int z = 0; z < size; z++) for (int x = 0; x < size; x++) {
                Block b = b0.getRelative(x, y, z);
                String s = model.stamp.v.get(x, y, z);
                BlockData d = s.equals("air") ? AIR : cache.computeIfAbsent(s, Fx::data);
                if (b.getBlockData().equals(d)) continue;
                b.setBlockData(d, false);
                if (d == AIR) continue;
                if (!any || Math.random() < 0.25) a.world.spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 5, 0.3, 0.3, 0.3, d);
                any = true;
            }
            if (any && y % 2 == 0) fx.sound(center, Sound.BLOCK_STONE_PLACE, 0.8, 0.8 + y * 0.04);
        }

        void dress() {
            pivot = 0;
            for (Part p : model.parts) if (p.motion() == Motion.AIM) {
                pivot = p.y();
                break;
            }
            for (Part p : model.parts) {
                boolean aim = p.motion() == Motion.AIM;
                // часть стоит на своей высоте: свет игра берёт из блока, где она стоит, и внутри башни она была бы чёрной
                Location l = center.clone().add(0, aim ? pivot : p.y(), 0);
                BlockDisplay e = fx.block(l, cache.computeIfAbsent(p.block(), Fx::data), form(p, turn, 0, lift(p)));
                e.setTeleportDuration(aim ? 4 : 0);
                if (GLOW.matcher(p.block()).find()) e.setBrightness(new Display.Brightness(15, 15));
                if (aim) e.setRotation(face(), 0);
                pieces.add(new Piece(p, e));
            }
            for (TowerModel.Guard g : model.guards) guards.add(man(g));
            a.world.spawnParticle(Particle.HAPPY_VILLAGER, center.clone().add(0, 2, 0), 14, 1, 1.4, 1, 0);
        }

        /** На сколько опустить часть относительно точки, в которой она стоит. */
        double lift(Part p) {
            return p.motion() == Motion.AIM ? -pivot : -p.y();
        }

        /** Куда смотрит башня, пока врагов нет: на ближайшую дорогу. */
        float face() {
            Location r = a.road(team, a.track.nearest(a.track.spots.get(w.spot).cx(), a.track.spots.get(w.spot).cy())[0], 0, 0);
            return yaw(center, r);
        }

        void undress() {
            for (Piece p : pieces) p.e.remove();
            for (Entity g : guards) g.remove();
            for (Entity g : beasts) g.remove();
            pieces.clear();
            guards.clear();
            beasts.clear();
        }

        /** Сносит башню целиком. */
        void raze(boolean smoke) {
            undress();
            Block b0 = a.corner(team, w.spot);
            for (int y = 0; y < HEIGHT; y++) for (int z = 0; z < size; z++) for (int x = 0; x < size; x++) {
                Block b = b0.getRelative(x, y, z);
                if (b.getType().isAir()) continue;
                if (smoke && Math.random() < 0.4) a.world.spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 6, 0.3, 0.3, 0.3, b.getBlockData());
                b.setBlockData(AIR, false);
            }
        }

        void aim(Location at) {
            busyUntil = clock + 60;
            for (Piece p : pieces) if (p.part.motion() == Motion.AIM) {
                Location l = p.e.getLocation();
                p.e.setRotation(yaw(l, at), pitch(l, at));
            }
            for (Entity g : guards) if (g instanceof LivingEntity l && !(g instanceof Shulker)) {
                float y = yaw(g.getLocation(), at);
                l.setRotation(y, pitch(g.getLocation().add(0, l.getEyeHeight(), 0), at));
                l.setBodyYaw(y);
            }
        }

        /** Отдача: части, которые целятся, дёргаются назад и возвращаются. */
        void kick(double by) {
            for (Piece p : pieces) if (p.part.motion() == Motion.AIM) {
                p.e.setInterpolationDelay(0);
                p.e.setInterpolationDuration(1);
                p.e.setTransformationMatrix(form(p.part, 0, -by, lift(p.part)));
            }
            fx.later(2, () -> {
                for (Piece p : pieces) if (p.part.motion() == Motion.AIM && p.e.isValid()) {
                    p.e.setInterpolationDelay(0);
                    p.e.setInterpolationDuration(6);
                    p.e.setTransformationMatrix(form(p.part, 0, 0, lift(p.part)));
                }
            });
        }

        /** Насколько молоту падать: самая нижняя его часть должна лечь на пол башни. */
        double drop() {
            double low = 99;
            for (Piece p : pieces) if (p.part.motion() == Motion.HAMMER) low = Math.min(low, p.part.y() - p.part.sy() / 2);
            return low - 1.02;
        }

        void hammer() {
            for (Piece p : pieces) if (p.part.motion() == Motion.HAMMER) {
                p.e.setInterpolationDelay(0);
                p.e.setInterpolationDuration(2);
                p.e.setTransformationMatrix(form(p.part, 0, 0, lift(p.part) - drop()));
            }
            fx.later(4, () -> {
                for (Piece p : pieces) if (p.part.motion() == Motion.HAMMER && p.e.isValid()) {
                    p.e.setInterpolationDelay(0);
                    p.e.setInterpolationDuration(16);
                    p.e.setTransformationMatrix(form(p.part, 0, 0, lift(p.part)));
                }
            });
        }

        private Entity man(TowerModel.Guard g) {
            Location l = center.clone().add(g.x(), g.y(), g.z());
            l.setYaw(face());
            return switch (g.who()) {
                case "archer" -> person(l, team, Material.BOW, w.id + guards.size());
                case "zeus" -> {
                    Mannequin m = person(l, team, Material.TRIDENT, 3);
                    m.getEquipment().setHelmet(new ItemStack(Material.GOLDEN_HELMET));
                    m.getEquipment().setChestplate(new ItemStack(Material.GOLDEN_CHESTPLATE));
                    yield m;
                }
                case "evoker" -> still(l, Evoker.class);
                case "golem" -> still(l, IronGolem.class);
                case "snowman" -> still(l, Snowman.class);
                case "shulker" -> {
                    Shulker s = still(l, Shulker.class);
                    s.setPeek(0.4f);
                    yield s;
                }
                case "crystal" -> fx.own(a.world.spawn(l, EnderCrystal.class, false, e -> {
                    e.setPersistent(false);
                    e.setShowingBottom(false);
                    e.setInvulnerable(true);
                }));
                default -> throw new IllegalStateException(g.who());
            };
        }
    }

    private static final BlockData AIR = Material.AIR.createBlockData();
    private final Map<String, BlockData> cache = new HashMap<>();
    private final Arena a;
    private final Dolls dolls;
    private final Fx fx;
    private final Map<Integer, Site> sites = new HashMap<>();
    /** Выжженные молнией клетки: после матча им возвращают вид. */
    private final Map<Block, BlockData> scorched = new HashMap<>();
    private int clock;

    public Towers(Arena a, Dolls dolls, Fx fx) {
        this.a = a;
        this.dolls = dolls;
        this.fx = fx;
    }

    private static org.joml.Matrix4f form(Part p, double turn, double back, double lift) {
        boolean spin = p.motion() == Motion.SPIN;
        return Fx.shape(p.x(), p.y() + lift, p.z() + back, p.sx(), p.sy(), p.sz(), spin ? turn : 0, p.tilt());
    }

    static float yaw(Location from, Location to) {
        return (float) Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
    }

    static float pitch(Location from, Location to) {
        return (float) Math.toDegrees(-Math.atan2(to.getY() - from.getY(), Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ())));
    }

    /** Человек в цветах команды: стрелок на башне или страж замка. */
    Mannequin person(Location l, int team, Material weapon, int skin) {
        return fx.own(a.world.spawn(l, Mannequin.class, false, m -> {
            m.setPersistent(false);
            m.setImmovable(true);
            m.setInvulnerable(true);
            m.setGravity(false);
            m.setSilent(true);
            m.setCollidable(false);
            m.setDescription(null);
            String s = SKINS[Math.floorMod(skin, SKINS.length)];
            m.setProfile(ResolvableProfile.resolvableProfile().skinPatch(p -> p.body(Key.key("minecraft", "entity/player/wide/" + s))).build());
            EntityEquipment q = m.getEquipment();
            q.setChestplate(cloth(Material.LEATHER_CHESTPLATE, team));
            q.setHelmet(cloth(Material.LEATHER_HELMET, team));
            q.setItemInMainHand(new ItemStack(weapon));
        }));
    }

    private static ItemStack cloth(Material m, int team) {
        ItemStack i = new ItemStack(m);
        i.editMeta(LeatherArmorMeta.class, e -> e.setColor(CLOTH[team]));
        return i;
    }

    private <T extends Mob> T still(Location l, Class<T> type) {
        return fx.own(a.world.spawn(l, type, false, m -> {
            m.setPersistent(false);
            m.setAI(false);
            m.setInvulnerable(true);
            m.setGravity(false);
            m.setSilent(true);
            m.setCollidable(false);
            m.setPersistenceRequired(true);
        }));
    }

    public void tick() {
        clock++;
        for (Site s : sites.values()) s.tick();
    }

    public void clear() {
        for (Site s : sites.values()) s.raze(false);
        sites.clear();
        scorched.forEach((b, d) -> b.setBlockData(d, false));
        scorched.clear();
    }

    /** Ставит башню без события постройки. */
    public void put(Game.Built w, int team) {
        sites.put(w.id, new Site(w, team));
    }

    /** Точка вылета снаряда у башни. */
    private Location mouth(Site s, int n) {
        if (s.guards.isEmpty() || s.w.kind == Tower.LEECH) return s.top();
        Entity g = s.guards.get(n % s.guards.size());
        return g.getLocation().add(0, g.getHeight() * 0.82, 0);
    }

    public void handle(Ev e) {
        switch (e.type) {
            case BUILT -> {
                sites.put(e.tower.id, new Site(e.tower, e.team));
                fx.sound(a.spot(e.team, e.tower.spot), Sound.BLOCK_ANVIL_USE, 0.5, 1.4);
            }
            case UPGRADED -> {
                Site s = sites.get(e.tower.id);
                if (s == null) return;
                s.grow();
                fx.sound(s.center, Sound.ENTITY_PLAYER_LEVELUP, 0.5, 1.3);
            }
            case SOLD, LOST -> {
                Site s = sites.remove(e.tower.id);
                if (s == null) return;
                s.raze(true);
                if (e.type == Ev.Type.SOLD) {
                    fx.sound(s.center, Sound.ENTITY_ITEM_BREAK, 0.8, 0.9);
                    return;
                }
                if (e.flag) {
                    a.world.strikeLightningEffect(s.center);
                    Block b0 = a.corner(e.team, e.tower.spot).getRelative(0, -1, 0);
                    for (int z = 0; z < s.size; z++) for (int x = 0; x < s.size; x++) {
                        Block b = b0.getRelative(x, 0, z);
                        scorched.putIfAbsent(b, b.getBlockData());
                        b.setBlockData(Math.random() < 0.3 ? Material.MAGMA_BLOCK.createBlockData() : Math.random() < 0.6 ? Material.BLACKSTONE.createBlockData() : Material.BASALT.createBlockData(), false);
                    }
                } else fx.boom(s.center.clone().add(0, 1, 0), 3.5);
            }
            default -> shot(e);
        }
    }

    private void shot(Ev e) {
        Site s = e.tower == null ? null : sites.get(e.tower.id);
        if (s == null || s.rise >= 0) return;
        Game.Built w = e.tower;
        switch (e.type) {
            case ARROW -> {
                Location to = dolls.at(e.unit, 0.6);
                s.aim(to);
                boolean gun = w.kind == Tower.TURRET;
                Location from = gun ? muzzle(s, to, 1.7) : mouth(s, e.count);
                fx.arrow(from, to, e.flag);
                if (gun) s.kick(0.12);
                fx.sound(from, gun ? Sound.ITEM_CROSSBOW_SHOOT : Sound.ENTITY_ARROW_SHOOT, 0.35, gun ? 1.6 : 1 + Math.random() * 0.2);
                if (!gun) for (Entity g : s.guards) if (g instanceof LivingEntity l) {
                    l.clearActiveItem();
                    fx.later(4, () -> {
                        if (l.isValid()) l.startUsingItem(EquipmentSlot.HAND);
                    });
                }
                for (int i = 1; i < e.units.size(); i++) { // рикошет
                    Location next = dolls.at(e.units.get(i), 0.6), prev = dolls.at(e.units.get(i - 1), 0.6);
                    fx.later(3 + i * 2, () -> fx.line(prev, next, 0.35, Particle.CRIT));
                }
                if (e.radius > 0) fx.later(5, () -> fx.boom(to, 2));
            }
            case BOMB -> {
                Location to = a.road(e.team, e.s, e.side, 0.2);
                s.aim(to.clone().add(0, 5, 0));
                s.kick(0.4);
                Location from = muzzle(s, to.clone().add(0, 5, 0), 1.6);
                a.world.spawnParticle(Particle.LARGE_SMOKE, from, 8, 0.15, 0.15, 0.15, 0.04);
                a.world.spawnParticle(Particle.FLAME, from, 4, 0.1, 0.1, 0.1, 0.05);
                fx.sound(from, Sound.ENTITY_GENERIC_EXPLODE, 0.6, 1.6);
                fx.ball(from, to, 14, "black_concrete", 0.42, Particle.SMOKE, null);
            }
            case PULSE -> pulse(e, s);
            case BALL -> {
                Location to = dolls.at(e.unit, 0.6);
                fx.spark(s.top(), to, Material.FIRE_CHARGE, 0.7, Particle.FLAME);
                fx.sound(s.top(), Sound.ENTITY_BLAZE_SHOOT, 0.4, 1.3);
            }
            case BEAST -> beast(e, s);
            case GOLEM -> {
                Location to = dolls.at(e.unit, 0.5);
                s.aim(to);
                Location from = mouth(s, 0);
                Entity g = s.guards.isEmpty() ? null : s.guards.get(0);
                if (g instanceof IronGolem) {
                    g.playEffect(org.bukkit.EntityEffect.ENTITY_ATTACK);
                    fx.ball(from, to, 7, "cobbled_deepslate", 0.5, Particle.SOUL, () -> a.world.spawnParticle(Particle.BLOCK, to, 10, 0.3, 0.3, 0.3, Fx.data("cobbled_deepslate")));
                    fx.sound(from, Sound.ENTITY_IRON_GOLEM_ATTACK, 0.6, 0.9);
                } else if (g instanceof Snowman) {
                    fx.spark(from, to, Material.SNOWBALL, 0.6, Particle.ITEM_SNOWBALL);
                    fx.sound(from, Sound.ENTITY_SNOW_GOLEM_SHOOT, 0.6, 1);
                } else {
                    fx.spark(from, to, Material.SHULKER_SHELL, 0.6, Particle.END_ROD);
                    fx.sound(from, Sound.ENTITY_SHULKER_SHOOT, 0.6, 1);
                }
            }
            case ZAP -> {
                Location from = s.top();
                for (Game.Unit u : e.units) {
                    Location to = dolls.at(u, 0.6);
                    fx.bolt(from, to, "sea_lantern", 0.09, 4);
                    a.world.spawnParticle(Particle.ELECTRIC_SPARK, to, 8, 0.25, 0.35, 0.25, 0.1);
                    from = to;
                }
                s.aim(from);
                fx.sound(s.top(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.45, 1.7);
            }
            case BEAM -> {
                Entity g = s.guards.isEmpty() ? null : s.guards.get(0);
                if (e.units.isEmpty() || !(g instanceof EnderCrystal c)) return;
                Location to = dolls.at(e.units.get(0), 0.3);
                c.setBeamTarget(to.clone().subtract(0, 1.5, 0));
                s.busyUntil = clock + 12;
                fx.later(8, () -> {
                    if (c.isValid() && clock >= s.busyUntil - 4) c.setBeamTarget(null);
                });
                for (int i = 1; i < e.units.size(); i++) fx.trail(s.top(), dolls.at(e.units.get(i), 0.5), Color.fromRGB(0xD23A6A), 6, 6);
            }
            case RAY -> {
                for (int i = 0; i < Math.min(10, e.units.size()); i++) fx.bolt(s.top(), dolls.at(e.units.get(i), 0.5), "redstone_block", 0.12, 5);
                fx.ring(s.center, w.now().range, 6, 3, l -> a.world.spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(0xD0103A), 1.4f)));
                fx.sound(s.top(), Sound.ENTITY_WARDEN_SONIC_BOOM, 0.5, 1.5);
            }
            default -> { }
        }
    }

    /** Конец ствола пушки, повёрнутой к цели. */
    private Location muzzle(Site s, Location to, double len) {
        Location l = s.center.clone().add(0, s.model.muzzle - 0.2, 0);
        return l.add(to.toVector().subtract(l.toVector()).normalize().multiply(len));
    }

    private void pulse(Ev e, Site s) {
        double r = s.w.now().range;
        switch (s.w.kind) {
            case MAGE -> {
                for (int i = 0; i < Math.min(12, e.units.size()); i++) fx.trail(s.top(), dolls.at(e.units.get(i), 0.5), Color.fromRGB(0xFF8A2A), 5, 7);
                fx.ring(s.center, r, 7, 2.2, l -> a.world.spawnParticle(Particle.FLAME, l, 1, 0, 0, 0, 0.01));
                fx.sound(s.top(), Sound.ITEM_FIRECHARGE_USE, 0.45, 1.2);
            }
            case ICE -> {
                fx.ring(s.center, r, 9, 2, l -> a.world.spawnParticle(Particle.SNOWFLAKE, l, 1, 0, 0.05, 0, 0.01));
                if (clock % 3 == 0) fx.sound(s.top(), Sound.BLOCK_GLASS_BREAK, 0.12, 1.8);
            }
            case POISON -> {
                Particle.Spell c = new Particle.Spell(Color.fromRGB(0x74C72C), 1);
                fx.ring(s.center, r, 10, 2.4, l -> a.world.spawnParticle(Particle.EFFECT, l, 1, 0.1, 0.1, 0.1, 0, c));
                for (Game.Unit u : e.units) a.world.spawnParticle(Particle.EFFECT, dolls.at(u, 0.6), 2, 0.2, 0.3, 0.2, 0, c);
                fx.sound(s.top(), Sound.ENTITY_SPLASH_POTION_BREAK, 0.45, 0.8);
            }
            case QUAKE -> {
                s.hammer();
                fx.later(2, () -> {
                    fx.ring(s.center, r, 8, 1.6, l -> {
                        BlockData d = l.clone().subtract(0, 0.6, 0).getBlock().getBlockData();
                        if (!d.getMaterial().isAir()) a.world.spawnParticle(Particle.BLOCK, l, 3, 0.2, 0.05, 0.2, d);
                    });
                    fx.sound(s.center, Sound.ENTITY_IRON_GOLEM_DAMAGE, 0.8, 0.6);
                    fx.sound(s.center, Sound.BLOCK_ANVIL_LAND, 0.35, 0.6);
                });
            }
            default -> { }
        }
    }

    /** Зверь Колдуна спрыгивает с башни на моба. */
    private void beast(Ev e, Site s) {
        Location to = dolls.at(e.unit, 0.1), from = s.top();
        s.aim(to);
        for (Entity g : s.guards) if (g instanceof Evoker v) {
            v.setSpell(Spellcaster.Spell.FANGS);
            fx.later(12, () -> {
                if (v.isValid()) v.setSpell(Spellcaster.Spell.NONE);
            });
        }
        fx.sound(from, Sound.ENTITY_EVOKER_CAST_SPELL, 0.5, 1.2);
        for (int i = 0; i < Math.max(1, e.count); i++) {
            double off = (i - (e.count - 1) / 2.0) * 0.9;
            Location start = from.clone().add(off, 0, 0), end = to.clone().add(off * 0.5, 0, 0);
            start.setYaw(yaw(start, end));
            Mob m = e.flag ? still(start, Vex.class) : still(start, Wolf.class);
            if (m instanceof Wolf f) f.setAngry(true);
            if (m instanceof Vex v) v.setCharging(true);
            s.beasts.add(m);
            org.bukkit.util.Vector v = end.toVector().subtract(start.toVector());
            fx.run(t -> {
                double k = Math.min(1, (t + 1) / 15.0);
                Location l = start.clone().add(v.clone().multiply(k)).add(0, 4 * 1.6 * k * (1 - k), 0);
                if (t % 2 == 0 && m.isValid()) m.teleport(l);
                if (t < 20) return false;
                a.world.spawnParticle(Particle.POOF, m.getLocation().add(0, 0.4, 0), 6, 0.2, 0.2, 0.2, 0.02);
                m.remove();
                s.beasts.remove(m);
                return true;
            });
        }
    }
}
