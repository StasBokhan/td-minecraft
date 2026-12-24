package td.play;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import td.core.Bot;
import td.core.Game;
import td.core.Rules;
import td.ui.GuideMenu;
import td.ui.Items;
import td.ui.Menu;
import td.ui.StartMenu;
import td.view.Ambience;
import td.view.Arena;
import td.view.Text;

/** Всё, что вокруг матча: ожидание между замками, настройки, начало и возвращение назад. */
public final class Lobby {
    private final Plugin plugin;
    /** Все карты по порядку меню и та, на которой сейчас играют или ждут. */
    public final List<Arena> arenas;
    private Arena arena;
    /** Рыбы, машины и дракон на текущей карте. */
    Ambience life;
    /** Здесь бот «Кошмар» считает атаки: в стороне, чтобы сервер не дёргался. */
    private final Executor mind = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "td-nightmare");
        t.setDaemon(true);
        return t;
    });
    private Match match;
    private final Map<UUID, Integer> teams = new HashMap<>();
    // настройки следующего матча
    public int level = 1;
    public Rules.Pricing pricing = Rules.Pricing.NORMAL;
    public Rules.Arma arma = Rules.Arma.RANDOM;
    public Rules.When when = Rules.When.LATE;
    /** На сколько ботов больше, чем людей, когда люди все в одной команде. */
    public int extra;

    public Lobby(Plugin plugin, List<Arena> arenas) {
        this.plugin = plugin;
        this.arenas = arenas;
        arena = arenas.get(0);
        arena.world.setTime(arena.map.time);
        life = new Ambience(arena);
    }

    public Arena arena() {
        return arena;
    }

    /** Карта этого мира или null. */
    public Arena at(World w) {
        for (Arena a : arenas) if (a.world == w) return a;
        return null;
    }

    /** Меняет карту: все, кто ждёт матча, сразу переносятся на неё и могут осмотреться. */
    public void choose(Arena a, Player who) {
        if (match != null || a == arena) return;
        arena = a;
        a.world.setTime(a.map.time); // часы у всех миров могут быть общими, поэтому каждый раз ставим время этой карты
        life.stop();
        life = new Ambience(a);
        for (Player p : Bukkit.getOnlinePlayers()) {
            rest(p);
            Match.title(p, Text.bold(a.map.title, Text.GOLD), Text.of("ПКМ компасом: начать матч", Text.WHITE), 3500);
            if (p != who) p.sendMessage(Text.line(Text.GOLD, who.getName(), Text.GRAY, " выбрал карту «" + a.map.title + "»."));
        }
    }

    public Match match() {
        return match;
    }

    public int team(Player p) {
        return teams.getOrDefault(p.getUniqueId(), 0);
    }

    public void join(Player p, int team) {
        teams.put(p.getUniqueId(), team);
    }

    /** Новый человек на сервере. Первый попадает к синим, второй к красным и так далее. */
    void welcome(Player p) {
        int[] n = new int[2];
        for (Player q : Bukkit.getOnlinePlayers()) if (q != p) n[team(q)]++;
        teams.putIfAbsent(p.getUniqueId(), n[0] <= n[1] ? 0 : 1);
        if (match != null && match.back(p)) {
            join(p, match.of(p).g.team);
            return;
        }
        rest(p);
        if (match != null && !match.finished()) {
            p.sendMessage(Text.line(Text.GOLD, "Идёт матч. ", Text.GRAY, "Пока можно летать и смотреть, в следующий ты попадёшь сам."));
            return;
        }
        Match.title(p, Text.bold("Замок на замок", Text.GOLD), Text.of("ПКМ компасом: начать матч", Text.WHITE), 5000);
    }

    /** Отправляет игрока ждать на площадь между замками. */
    void rest(Player p) {
        p.closeInventory();
        p.getInventory().clear();
        p.setGameMode(GameMode.ADVENTURE);
        p.setAllowFlight(true);
        p.setFlySpeed(0.09f);
        p.setFoodLevel(20);
        p.setHealth(20);
        p.setExp(0);
        p.setLevel(0);
        p.setFireTicks(0);
        if (p.getAttribute(Attribute.BLOCK_INTERACTION_RANGE) != null) p.getAttribute(Attribute.BLOCK_INTERACTION_RANGE).setBaseValue(6);
        if (p.getAttribute(Attribute.ENTITY_INTERACTION_RANGE) != null) p.getAttribute(Attribute.ENTITY_INTERACTION_RANGE).setBaseValue(3);
        p.teleport(arena.rest());
        p.getInventory().setItem(4, Items.of(Material.COMPASS, 1, true, Text.of("Меню матча", Text.GOLD), List.of(Text.of("ПКМ: карта, соперник, темп, команды и старт", Text.GRAY))));
        p.getInventory().setItem(5, Items.guide());
        p.getInventory().setHeldItemSlot(4);
    }

    void quit(Player p) {
        if (match != null) match.leave(p);
        teams.remove(p.getUniqueId());
    }

    public void menu(Player p) {
        if (match == null) new StartMenu(p, this).open();
    }

    /** Справочник: в бою с цифрами этого матча, до него с теми, что выбраны в меню. */
    public void guide(Player p, Menu back) {
        Session s = match == null ? null : match.of(p);
        new GuideMenu(p, s, s == null ? options() : s.game().o, back).open();
    }

    Game.Options options() {
        Game.Options o = new Game.Options();
        o.pricing = pricing;
        o.arma = arma;
        o.when = when;
        return o;
    }

    /** Сколько людей в командах. */
    public int[] people() {
        int[] n = new int[2];
        for (Player p : Bukkit.getOnlinePlayers()) n[team(p)]++;
        return n;
    }

    /** Сколько игроков выйдет в каждой команде, если начать сейчас: ботов столько же, сколько людей, и ещё extra. */
    public int[] sizes() {
        int[] n = people();
        int size = Math.max(1, Math.max(n[0], n[1]));
        return new int[] {n[0] == 0 && n[1] > 0 ? size + extra : size, n[1] == 0 ? size + extra : size};
    }

    /** Например «2 бота «Средний»». */
    public String bots(int n) {
        return Text.plural(n, "бот", "бота", "ботов") + " «" + Bot.LEVELS[level].title() + "»";
    }

    /** Рассаживает всех, кто на сервере, по командам. Пустые места занимают боты. */
    public void start(Player who) {
        if (match != null) return;
        List<List<Player>> side = List.of(new ArrayList<>(), new ArrayList<>());
        for (Player p : Bukkit.getOnlinePlayers()) side.get(team(p)).add(p);
        int[] size = sizes();
        Game.Options o = options();
        for (int t = 0; t < 2; t++) for (int i = 0; i < size[t]; i++) {
            boolean man = i < side.get(t).size();
            o.seats.add(new Game.Seat(t, !man, level, man ? side.get(t).get(i).getName() : "Бот " + (i + 1)));
        }
        run(o);
        for (int t = 0; t < 2; t++) for (int i = 0; i < side.get(t).size(); i++) match.seat(side.get(t).get(i), match.game.players.get(t * size[0] + i));
        StringBuilder b = new StringBuilder("Карта: " + arena.map.title + ", темп: " + pricing.title.toLowerCase() + ", " + (when == Rules.When.NEVER ? "без Армагеддона" : "Армагеддон: " + when.title + ", " + arma.title.toLowerCase()) + ".");
        for (int t = 0; t < 2; t++) {
            int n = size[t] - side.get(t).size();
            if (n > 0) b.append(' ').append(Text.TEAM_NAME[t]).append(side.get(t).isEmpty() ? ": " : ", на пустых местах: ").append(bots(n)).append('.');
        }
        Component text = Text.line(Text.GOLD, "Матч начался. ", Text.GRAY, b.toString());
        for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(text);
    }

    Match run(Game.Options o) {
        arena.world.setTime(arena.map.time);
        o.track = arena.track;
        o.mind = mind;
        match = new Match(arena, o);
        return match;
    }

    public void stop() {
        if (match == null) return;
        match.close();
        match = null;
        for (Player p : Bukkit.getOnlinePlayers()) rest(p);
    }

    public void tick() {
        life.tick();
        if (match == null) {
            if (Bukkit.getCurrentTick() % 10 == 0) for (Player p : Bukkit.getOnlinePlayers()) if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu m) m.refresh();
            return;
        }
        try {
            match.tick();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Матч остановлен из-за ошибки", e);
            for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(Text.of("В матче случилась ошибка, он остановлен. Подробности в журнале сервера.", Text.BAD));
            stop();
            return;
        }
        if (match.finished()) stop();
    }
}
