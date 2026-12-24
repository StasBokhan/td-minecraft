package td.play;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import td.core.Ev;
import td.core.Game;
import td.core.Mob;
import td.core.Potion;
import td.core.Rules;
import td.core.Skill;
import td.core.Tower;
import td.ui.BuildMenu;
import td.ui.Items;
import td.ui.Menu;
import td.ui.TowerMenu;
import td.ui.WeaponMenu;
import td.view.Arena;
import td.view.Hud;
import td.view.Show;
import td.view.Text;

/** Один матч от подготовки до салюта: правила, показ и люди, которые в нём играют. */
public final class Match {
    /** Докуда достаёт жезл строителя, блоков. */
    private static final double REACH = 90;
    /** Сколько секунд команда ждёт вышедших, прежде чем проиграть. */
    private static final int WAIT = 60;
    /** Метка стрел Пулемёта. */
    static final String BURST = "td_burst";

    public final Game game;
    public final Arena arena;
    public final Show show;
    private final Map<UUID, Session> people = new LinkedHashMap<>();
    /** Кто вышел посреди матча: место остаётся за ним. */
    private final Map<UUID, Session> away = new HashMap<>();
    /** Сколько тиков в команде нет никого из её людей. */
    private final int[] alone = new int[2];
    private final Map<UUID, Hud> huds = new HashMap<>();
    private final Map<UUID, int[]> looks = new HashMap<>();
    private Game.Phase phase = Game.Phase.PREP;
    /** Сколько тиков матч уже закончен. */
    private int over = -1;

    Match(Arena arena, Game.Options o) {
        this.arena = arena;
        game = new Game(o);
        show = new Show(arena, game);
        show.eye = id -> {
            for (Session s : people.values()) if (s.g.id == id) {
                Location l = s.p.getEyeLocation();
                return l.add(l.getDirection().multiply(2)).subtract(0, 0.9, 0); // чуть впереди и ниже глаз, чтобы не закрыть экран
            }
            return null;
        };
    }

    Session seat(Player p, Game.Gamer g) {
        Session s = new Session(p, this, g);
        people.put(p.getUniqueId(), s);
        p.closeInventory();
        p.setGameMode(GameMode.ADVENTURE);
        p.setAllowFlight(true);
        p.setFlySpeed(0.09f);
        p.setHealth(20);
        p.setFoodLevel(20);
        if (p.getAttribute(Attribute.BLOCK_INTERACTION_RANGE) != null) p.getAttribute(Attribute.BLOCK_INTERACTION_RANGE).setBaseValue(6);
        if (p.getAttribute(Attribute.ENTITY_INTERACTION_RANGE) != null) p.getAttribute(Attribute.ENTITY_INTERACTION_RANGE).setBaseValue(4.5);
        p.teleport(arena.lookout(g.team));
        p.setFlying(true);
        huds.put(p.getUniqueId(), new Hud(s));
        hotbar(s);
        p.getInventory().setHeldItemSlot(0);
        title(p, Text.bold(g.team == 0 ? "Ты за синих" : "Ты за красных", Text.TEAM[g.team]), Text.of("Жезлом по клеткам: строй башни", Text.WHITE), 4000);
        return s;
    }

    public Session of(Player p) {
        return people.get(p.getUniqueId());
    }

    public boolean finished() {
        return over > 20 * 12;
    }

    void leave(Player p) {
        Session s = people.remove(p.getUniqueId());
        looks.remove(p.getUniqueId());
        Hud h = huds.remove(p.getUniqueId());
        if (h != null) h.close();
        if (s == null || over >= 0) return;
        away.put(p.getUniqueId(), s);
        boolean last = !manned(people, s.g.team);
        for (Session q : people.values()) q.p.sendMessage(Text.line(Text.BAD, p.getName() + " вышел. ", Text.GRAY, last ? "Если за минуту он не вернётся, победа твоя." : "Его башни остались на месте."));
    }

    /** Вернулся тот, кто вышел посреди матча: сажает его на прежнее место. */
    boolean back(Player p) {
        Session old = over >= 0 ? null : away.remove(p.getUniqueId());
        if (old == null) return false;
        Session s = seat(p, old.g);
        s.wave.addAll(old.wave);
        s.lastTower = old.lastTower;
        s.lastPath = old.lastPath;
        s.potion = old.potion;
        s.auto = old.auto;
        s.keep = old.keep;
        hotbar(s);
        title(p, Text.bold("С возвращением", Text.GOLD), Text.of("Матч продолжается", Text.WHITE), 2500);
        for (Session q : people.values()) if (q != s) q.p.sendMessage(Text.line(Text.GOLD, p.getName(), Text.GRAY, " вернулся."));
        return true;
    }

    private static boolean manned(Map<UUID, Session> who, int team) {
        for (Session s : who.values()) if (s.g.team == team) return true;
        return false;
    }

    int people() {
        return people.size();
    }

    // ---------- панель предметов ----------

    public void hotbar(Session s) {
        s.stale = s.p.hasActiveItem();
        if (s.stale) return; // замена лука в руке сбила бы натяжение: обновит tick()
        ItemStack[] bar = new ItemStack[9];
        bar[0] = Items.of(Material.BLAZE_ROD, Text.of("Жезл строителя", Text.GOLD), Text.of("ПКМ по клетке: построить или улучшить", Text.GRAY), Text.of("Shift + ПКМ: повторить последнее", Text.GRAY));
        bar[1] = Items.of(Material.CHEST, 1, s.auto, Text.of("Войска", Text.GOLD), List.of(Text.of("ПКМ: собрать волну и отправить врагу", Text.GRAY), Text.of("ЛКМ: послать ту же волну ещё раз", Text.GRAY), Text.of("Shift + ЛКМ: автоотправка " + (s.auto ? "включена" : "выключена"), s.auto ? Text.GOOD : Text.GRAY)));
        bar[2] = Items.of(Material.STONE_BRICKS, Text.of("Лавка замка", Text.GOLD), Text.of("Шахта, меч, лук и зелья", Text.GRAY));
        bar[3] = weapon(s, false);
        bar[3].editMeta(m -> m.addEnchant(Enchantment.INFINITY, 1, true)); // стрела не тратится
        if (s.potion != null) bar[4] = bottle(s.potion);
        bar[5] = weapon(s, true);
        bar[6] = Items.guide();
        bar[7] = new ItemStack(Material.ARROW);
        bar[8] = Items.of(Material.CLOCK, Text.of("Матч", Text.GOLD), Text.of("Начать бой раньше или сдаться", Text.GRAY));
        for (int i = 0; i < 9; i++) {
            ItemStack have = s.p.getInventory().getItem(i);
            if (bar[i] == null ? have != null : !bar[i].equals(have)) s.p.getInventory().setItem(i, bar[i]);
        }
    }

    /** Меч или лук. Полоска прочности показывает заряд способности, а когда он полный, оружие светится. */
    private static ItemStack weapon(Session s, boolean sword) {
        Skill k = s.g.skill(sword);
        int lv = sword ? s.g.sword : s.g.bow, have = s.g.hits[sword ? 0 : 1];
        ItemStack i = Items.of(WeaponMenu.blade(sword, lv), Text.line(Text.GOLD, sword ? "Меч " : "Лук ", Text.WHITE, Text.roman(lv + 1)), Text.of(sword ? "ЛКМ: бить мобов на своей дороге" : "ПКМ: стрелять по мобам на своей дороге", Text.GRAY),
            Text.line(Text.GRAY, sword ? "ПКМ: " : "ЛКМ: ", Text.WHITE, k.title, Text.GRAY, ", заряжается за " + Text.plural(k.hits, "попадание", "попадания", "попаданий")));
        i.editMeta(Damageable.class, m -> {
            m.setMaxDamage(k.hits + 1);
            m.setDamage(k.hits - have);
            m.setEnchantmentGlintOverride(have >= k.hits);
        });
        return i;
    }

    private static final Map<Potion, Color> TINT = Map.of(Potion.FREEZE, Color.fromRGB(0x9CD8FF), Potion.INFERNO, Color.fromRGB(0xFF7A1A), Potion.STORM, Color.fromRGB(0xE8E060), Potion.METEOR, Color.fromRGB(0xB03A2E), Potion.HEAL, Color.fromRGB(0xF82423), Potion.SPEED, Color.fromRGB(0x33EBFF));

    private static ItemStack bottle(Potion k) {
        ItemStack i = Items.of(Material.SPLASH_POTION, Text.line(Text.GOLD, "Зелье: " + k.title + "  ", Text.WHITE, Text.coins(k.cost)), Text.of("ПКМ: кинуть на " + (k.defence ? "свою дорогу" : "дорогу врага"), Text.GRAY));
        i.editMeta(PotionMeta.class, m -> m.setColor(TINT.get(k)));
        return i;
    }

    // ---------- действия ----------

    /** Правая кнопка с жезлом или пустой рукой. */
    void wand(Session s, boolean again) {
        int[] at = arena.target(s.p, REACH);
        if (at == null) {
            s.hint(Text.of("Наведи на клетку у дороги", Text.GRAY));
            return;
        }
        if (at[0] != s.g.team) {
            s.hint(Text.of("Это сторона врага", Text.BAD));
            return;
        }
        if (game.phase == Game.Phase.END) return;
        Game.Built w = game.teams[s.g.team].at(at[1]);
        if (!again) {
            (w == null ? new BuildMenu(s, at[1]) : new TowerMenu(s, w)).open();
            return;
        }
        if (w == null) {
            Tower k = s.lastTower;
            if (k == null) s.hint(Text.of("Сначала построй башню через меню", Text.GRAY));
            else s.say(game.build(s.g, at[1], k));
            return;
        }
        List<Game.Next> n = Game.nexts(w);
        if (n.size() == 2 && s.lastPath == 0) new TowerMenu(s, w).open();
        else s.say(game.upgrade(s.g, w.id, n.size() == 2 ? s.lastPath : 0));
    }

    void again(Session s) {
        if (s.wave.isEmpty()) s.hint(Text.of("Волна пустая: открой сундук правой кнопкой", Text.GRAY));
        else if (s.say(game.send(s.g, s.wave))) s.p.playSound(s.p, Sound.EVENT_RAID_HORN, 1f, 1.2f);
    }

    /** Включает и выключает автоотправку. Пустую волну сама заполняет ордой зомби. */
    public void auto(Session s) {
        s.auto = !s.auto;
        if (s.auto && s.wave.isEmpty()) s.wave.addAll(Collections.nCopies(Rules.WAVE, Mob.ZOMBIE));
        hotbar(s);
        s.hint(s.auto ? Text.of("Автоотправка включена: " + Text.plural(s.wave.size(), "моб", "моба", "мобов") + " раз в " + Text.dec(Rules.SEND_COOLDOWN) + " с", Text.GOOD) : Text.of("Автоотправка выключена", Text.GRAY));
        s.p.playSound(s.p, Sound.BLOCK_LEVER_CLICK, 0.6f, s.auto ? 1.3f : 0.9f);
    }

    void cast(Session s) {
        if (s.potion == null) return;
        double[] at = arena.roadTarget(s.p, REACH);
        if (at == null) {
            s.hint(Text.of("Целься в дорогу", Text.GRAY));
            return;
        }
        int want = s.potion.defence ? s.g.team : 1 - s.g.team;
        if ((int) at[0] != want) {
            s.hint(Text.of(s.potion.defence ? "Это зелье кидают на свою дорогу" : "Это зелье кидают на дорогу врага", Text.BAD));
            return;
        }
        if (!s.say(game.drink(s.g, s.potion, at[1]))) return;
        Location from = s.p.getEyeLocation().subtract(0, 0.2, 0);
        show.fx.spark(from, arena.road(want, at[1], 0, 0.2), Material.SPLASH_POTION, 0.7, Particle.CRIT);
        s.p.swingMainHand();
    }

    /** Стрела игрока попала в куклу моба. burst: стрела Пулемёта. */
    void hit(Session s, Game.Unit u, boolean burst) {
        if (u.team != s.g.team) {
            s.hint(Text.of("Стрелять можно только на своей дороге", Text.BAD));
            return;
        }
        Game.Deny no = game.shoot(s.g, u.id, burst);
        if (no == null) {
            s.p.playSound(s.p, Sound.ENTITY_ARROW_HIT_PLAYER, burst ? 0.2f : 0.5f, 1.2f);
            if (!burst) charge(s, false);
        } else if (!burst) s.say(no);
    }

    /** Удар мечом по кукле моба. */
    void slash(Session s, Game.Unit u) {
        if (u.team != s.g.team) {
            s.hint(Text.of("Бить можно только на своей дороге", Text.BAD));
            return;
        }
        Game.Deny no = game.slash(s.g, u.id, !s.p.isFlying() && !s.p.isOnGround() && s.p.getFallDistance() > 0);
        if (no == null) charge(s, true);
        else if (no != Game.Deny.COOLDOWN) s.say(no); // слишком частый удар просто не считается
    }

    private void charge(Session s, boolean sword) {
        Skill k = s.g.skill(sword);
        int have = s.g.hits[sword ? 0 : 1];
        hotbar(s);
        if (have < k.hits) s.hint(Text.line(Text.GRAY, k.title + "  ", Text.SKY, have + " / " + k.hits));
        else s.hint(Text.line(Text.GOLD, k.title + " заряжен" + (k == Skill.FLAME ? "о" : k == Skill.QUAKE || k == Skill.BAZOOKA ? "а" : k == Skill.SPIKES ? "ы" : ""), Text.WHITE, sword ? ": жми ПКМ" : ": жми ЛКМ"));
        if (have == k.hits && s.ready[sword ? 0 : 1] != k) {
            s.ready[sword ? 0 : 1] = k;
            s.p.playSound(s.p, Sound.BLOCK_BEACON_POWER_SELECT, 0.6f, 1.6f);
        }
    }

    /** Включает способность меча вокруг игрока или лука там, куда он смотрит. */
    void use(Session s, boolean sword) {
        if (game.phase == Game.Phase.END || Math.abs(game.t - s.used) < 6) return;
        Skill k = s.g.skill(sword);
        int have = s.g.hits[sword ? 0 : 1];
        if (have < k.hits) {
            s.hint(Text.line(Text.GRAY, k.title + ": нужно ещё ", Text.WHITE, Text.plural(k.hits - have, "попадание", "попадания", "попаданий")));
            return;
        }
        s.used = game.t;
        double at = -1;
        int unit = -1;
        if (sword) {
            Location l = s.p.getLocation();
            double[] n = arena.track.nearest(arena.map.worldX(s.g.team, l.getX()), l.getZ());
            double up = l.getY() - arena.map.roadY(n[0]) - 1;
            if (arena.map.side(l.getX()) == s.g.team && n[1] < 7 && up > -4 && up < 8) at = n[0];
            else {
                s.hint(Text.of("Подойди к своей дороге", Text.BAD));
                return;
            }
        } else if (k != Skill.GATLING) {
            Location eye = s.p.getEyeLocation();
            RayTraceResult r = arena.world.rayTraceEntities(eye, eye.getDirection(), 140, 0.7, e -> {
                Game.Unit u = show.dolls.unit(e);
                return u != null && u.team == s.g.team;
            });
            Game.Unit u = r == null ? null : show.dolls.unit(r.getHitEntity());
            double[] road = u != null || k == Skill.SNIPER ? null : arena.roadTarget(s.p, REACH);
            if (u != null) {
                unit = u.id;
                at = u.s;
            } else if (road != null && (int) road[0] == s.g.team) at = road[1];
            else {
                s.hint(Text.of(k == Skill.SNIPER ? "Наведись на моба" : "Целься в свою дорогу", Text.BAD));
                return;
            }
        } else at = 0;
        if (!s.say(game.use(s.g, sword, at, unit))) return;
        s.ready[sword ? 0 : 1] = null;
        s.p.swingMainHand();
        hotbar(s);
    }

    /** Очередь Пулемёта: стрелы летят, куда смотрит игрок. */
    private void burst(Session s) {
        Location eye = s.p.getEyeLocation(), from = eye.clone().add(eye.getDirection().multiply(2.5)).subtract(0, 0.4, 0); // впереди и ниже глаз: стрела не мелькает на весь экран
        Vector aim = eye.clone().add(eye.getDirection().multiply(30)).subtract(from).toVector();
        Arrow a = arena.world.spawnArrow(from, aim, 3.2f, 1.6f, Arrow.class);
        a.setShooter(s.p);
        a.addScoreboardTag(BURST);
        a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        a.setPersistent(false);
        a.setLifetimeTicks(1150);
        s.p.playSound(s.p, Sound.ENTITY_ARROW_SHOOT, 0.35f, 1.6f);
    }

    // ---------- тик ----------

    void tick() {
        if (over < 0) {
            for (int i = 0; i < 2; i++) {
                alone[i] = manned(away, i) && !manned(people, i) ? alone[i] + 1 : 0;
                if (alone[i] > WAIT * 20) game.finish(1 - i);
            }
            for (Session s : people.values()) if (s.auto && !s.wave.isEmpty() && s.lack() <= 0) game.send(s.g, s.wave);
            game.tick();
        }
        for (Ev e : game.events) tell(e);
        show.tick();
        if (over >= 0) over++;
        if (game.phase != phase) {
            phase = game.phase;
            phase();
        }
        for (Session s : new ArrayList<>(people.values())) {
            if (s.stale) hotbar(s);
            if (s.g.gatling > game.t && over < 0 && game.t % 4 == 0 && s.p.getInventory().getItemInMainHand().getType() == Material.BOW) burst(s);
            if (game.t % 5 == 0 && over < 0) huds.get(s.p.getUniqueId()).tick();
            if (game.t % 10 == 0 && s.p.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu m) {
                if (m.stale()) s.p.closeInventory();
                else m.refresh();
            }
            if (game.t % 3 == 0 && over < 0) look(s);
        }
        if (over > 0 && over < 160 && over % 12 == 0 && game.winner < 2) firework(game.winner);
    }

    private void tell(Ev e) {
        switch (e.type) {
            case WAVE -> {
                for (Session s : people.values()) {
                    if (s.g.id == e.player) s.hint(Text.line(Text.GRAY, "Волна ушла: ", Text.WHITE, Text.plural(e.count, "моб", "моба", "мобов"), Text.GRAY, ", принесёт до ", Text.EXP, Text.num(game.reward(s.g, s.g.last)) + " опыта"));
                    if (s.g.team != e.team) continue;
                    s.hint(Text.line(Text.BAD, "Враг отправил волну: ", Text.WHITE, Text.plural(e.count, "моб", "моба", "мобов")));
                    s.p.playSound(s.p, Sound.BLOCK_BELL_USE, 0.6f, 0.8f);
                }
            }
            case DIE -> {
                if (e.player < 0 || e.coins <= 0 || game.players.get(e.player).bot) return;
                show.fx.popup(show.dolls.at(e.unit, 1.15), Text.bold("+" + Text.num(e.coins), Text.GOLD));
            }
            case DONE -> {
                for (Session s : people.values()) if (s.g.id == e.player) {
                    s.hint(Text.line(Text.GRAY, "Волна погибла: ", Text.EXP, "+" + Text.num(e.wave.exp) + " опыта", Text.GRAY, e.wave.damage > 0 ? ", замку врага -" + Text.num(Math.ceil(e.wave.damage)) : ""));
                    s.p.playSound(s.p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.3f, 0.8f);
                }
            }
            case LOST -> {
                if (e.player < 0) return;
                for (Session s : people.values()) if (s.g.team == e.team) s.hint(Text.of("Башня потеряна: " + e.tower.kind.title, Text.BAD));
            }
            default -> { }
        }
    }

    /** Подсветка клетки под прицелом и подсказка, что с ней можно сделать. */
    private void look(Session s) {
        if (s.p.getInventory().getHeldItemSlot() != 0) return;
        int[] at = arena.target(s.p, REACH);
        if (at == null || at[0] != s.g.team) {
            looks.remove(s.p.getUniqueId());
            return;
        }
        int[] was = looks.put(s.p.getUniqueId(), at);
        Game.Built w = game.teams[s.g.team].at(at[1]);
        Location c = arena.spot(at[0], at[1]);
        double h = game.spot(at[1]).size() / 2.0;
        Particle.DustOptions d = new Particle.DustOptions(w == null ? Color.fromRGB(0xFFE27A) : Color.fromRGB(0x7CC8FF), 0.8f);
        if (game.t % 6 == 0) for (double q = -h; q <= h; q += 0.5) for (int i = 0; i < 4; i++) {
            double x = i == 0 ? q : i == 1 ? h : i == 2 ? -q : -h, z = i == 0 ? -h : i == 1 ? q : i == 2 ? h : -q;
            s.p.spawnParticle(Particle.DUST, c.getX() + x, c.getY() + 0.1, c.getZ() + z, 1, 0, 0, 0, 0, d, true);
        }
        if (w != null && game.t % 12 == 0) {
            double r = w.now().range;
            int n = (int) (r * 5);
            for (int i = 0; i < n; i++) s.p.spawnParticle(Particle.DUST, c.getX() + Math.cos(Math.PI * 2 * i / n) * r, c.getY() + 0.25, c.getZ() + Math.sin(Math.PI * 2 * i / n) * r, 1, 0, 0, 0, 0, d, true);
        }
        if (was != null && was[1] == at[1] && game.t % 30 != 0) return;
        if (w == null) s.hint(Text.line(Text.WHITE, "Клетка " + game.spot(at[1]).size() + "×" + game.spot(at[1]).size() + " свободна", Text.GRAY, s.lastTower == null ? "   ПКМ: построить" : "   ПКМ: построить   Shift+ПКМ: " + s.lastTower.title));
        else {
            List<Game.Next> n = Game.nexts(w);
            s.hint(Text.line(Text.WHITE, w.kind.title + " " + Text.roman(w.lv), Text.GRAY, n.isEmpty() ? "   максимум" : "   ПКМ: улучшить за " + Text.num(n.get(0).lv().cost)));
        }
    }

    private void phase() {
        switch (phase) {
            case PLAY -> all(Text.bold("Бой!", Text.GOLD), Text.of("Собери волну в сундуке и отправь", Text.WHITE), Sound.EVENT_RAID_HORN);
            case ARMA -> {
                arena.world.setTime(arena.map.dusk);
                all(Text.bold("Армагеддон", Text.BAD), Text.of(game.arma.text, Text.WHITE), Sound.ENTITY_ENDER_DRAGON_GROWL);
            }
            case END -> end();
            default -> { }
        }
    }

    private void end() {
        over = 0;
        List<Component> table = new ArrayList<>();
        table.add(Text.of("Итоги матча", Text.GOLD));
        for (int t = 0; t < 2; t++) for (Game.Gamer g : game.players) if (g.team == t)
            table.add(Text.line(Text.TEAM[t], "■ " + g.name, Text.GRAY, "   убито ", Text.WHITE, String.valueOf(g.kills), Text.GRAY, "   отправлено ", Text.WHITE, String.valueOf(g.sent), Text.GRAY, "   урон замку ", Text.WHITE, Text.num(g.castle)));
        for (Session s : people.values()) {
            s.p.closeInventory();
            huds.get(s.p.getUniqueId()).tick();
            for (Component line : table) s.p.sendMessage(line);
            boolean draw = game.winner == 2, won = game.winner == s.g.team;
            title(s.p, draw ? Text.bold("Ничья", Text.WHITE) : won ? Text.bold("Победа!", Text.GOLD) : Text.bold("Замок пал", Text.BAD),
                Text.line(Text.GRAY, "Убито ", Text.WHITE, String.valueOf(s.g.kills), Text.GRAY, ", отправлено ", Text.WHITE, String.valueOf(s.g.sent), Text.GRAY, ", урон замку ", Text.WHITE, Text.num(s.g.castle)), 9000);
            s.p.playSound(s.p, won ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_WITHER_DEATH, 0.7f, won ? 1f : 1.3f);
        }
        if (game.winner < 2) {
            Location gate = arena.road(1 - game.winner, arena.track.length + 2, 0, 3);
            show.fx.boom(gate, 4);
        }
    }

    private void firework(int team) {
        Location l = arena.of(team, arena.map.sky).add(Math.random() * 26 - 13, 0, Math.random() * 24 - 12);
        arena.world.spawn(l, Firework.class, f -> {
            f.setPersistent(false);
            FireworkMeta m = f.getFireworkMeta();
            m.setPower(1);
            m.addEffect(FireworkEffect.builder().with(Math.random() < 0.5 ? FireworkEffect.Type.BALL_LARGE : FireworkEffect.Type.STAR).withColor(team == 0 ? Color.fromRGB(0x4F7BFF) : Color.fromRGB(0xFF4A4A), Color.fromRGB(0xFFD23D)).withFade(Color.WHITE).trail(true).build());
            f.setFireworkMeta(m);
        });
    }

    void all(Component big, Component small, Sound sound) {
        for (Session s : people.values()) {
            title(s.p, big, small, 3000);
            s.p.playSound(s.p, sound, 0.8f, 1f);
        }
    }

    static void title(Player p, Component big, Component small, long ms) {
        p.showTitle(Title.title(big, small, Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(ms), Duration.ofMillis(700))));
    }

    /** Убирает всё, что матч поставил на карту. */
    void close() {
        for (Session s : new ArrayList<>(people.values())) {
            if (s.p.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu) s.p.closeInventory();
            Hud h = huds.get(s.p.getUniqueId());
            if (h != null) h.close();
        }
        people.clear();
        huds.clear();
        show.clear();
        arena.world.setTime(arena.map.time);
        arena.world.setStorm(false);
    }
}
