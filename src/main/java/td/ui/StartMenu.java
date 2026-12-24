package td.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import td.core.Bot;
import td.core.Rules;
import td.play.Lobby;
import td.view.Arena;
import td.view.Text;

/** Перед матчем: карта, соперник, Армагеддон, темп, команды и кнопка начала. Настройки общие для всех на сервере. */
public final class StartMenu extends Menu {
    private final Lobby lobby;

    public StartMenu(Player p, Lobby lobby) {
        super(p, 6, Component.text("Замок на замок"));
        this.lobby = lobby;
    }

    @Override
    public boolean stale() {
        return lobby.match() != null;
    }

    /** Одна из настроек: выбранная светится. */
    private void choice(int slot, Material m, int count, boolean on, String name, String text, Runnable pick) {
        List<Component> l = new ArrayList<>(Items.wrap(text, Text.GRAY));
        l.add(Component.empty());
        l.add(on ? Text.of("Выбрано", Text.GOLD) : Text.of("ЛКМ: выбрать", Text.GOOD));
        put(slot, Items.of(m, count, on, Text.of(name, on ? Text.GOLD : Text.WHITE), l), c -> {
            pick.run();
            ok();
        });
    }

    @Override
    protected void draw() {
        int maps = lobby.arenas.size();
        for (int i = 0; i < maps; i++) {
            Arena a = lobby.arenas.get(i);
            boolean on = lobby.arena() == a;
            List<Component> l = new ArrayList<>(Items.wrap(a.map.about, Text.GRAY));
            l.add(Component.empty());
            l.add(on ? Text.of("Ты сейчас на ней", Text.GOLD) : Text.of("ЛКМ: перейти на эту карту", Text.GOOD));
            put(i * 2 + (maps < 5 ? 1 : 0), Items.of(Material.valueOf(a.map.icon.toUpperCase(Locale.ROOT)), 1, on, Text.line(on ? Text.GOLD : Text.WHITE, "Карта: " + a.map.title), l), c -> {
                lobby.choose(a, p);
                ok();
            });
        }
        Material[] bot = {Material.WOODEN_SWORD, Material.IRON_SWORD, Material.NETHERITE_SWORD, Material.WITHER_SKELETON_SKULL};
        for (int i = 0; i < bot.length; i++) {
            int n = i;
            choice(18 + i, bot[i], 1, lobby.level == i, "Бот: " + Bot.LEVELS[i].title().toLowerCase(), Bot.LEVELS[i].text(), () -> lobby.level = n);
        }
        int[] man = lobby.people();
        int us = Math.max(1, Math.max(man[0], man[1]));
        boolean both = man[0] > 0 && man[1] > 0; // люди по обе стороны: боты только закрывают пустые места
        String[] more = {"Ботов поровну", "На одного бота больше", "На двух ботов больше"};
        for (int i = 0; i < more.length; i++) {
            int n = i;
            choice(23 + i, Material.ARMOR_STAND, us + i, lobby.extra == i, more[i], both ? "Сейчас люди в обеих командах, поэтому боты только займут пустые места" : "Против вас выйдет " + Text.plural(us + i, "бот", "бота", "ботов") + ", у каждого своя шахта и свои монеты", () -> lobby.extra = n);
        }
        Material[] end = {Material.ENDER_EYE, Material.LIGHTNING_ROD, Material.NETHER_STAR, Material.ZOMBIE_HEAD};
        for (Rules.Arma q : Rules.Arma.values()) choice(27 + q.ordinal(), end[q.ordinal()], 1, lobby.arma == q, "Армагеддон: " + q.title.toLowerCase(), q.text, () -> lobby.arma = q);
        for (Rules.When q : Rules.When.values()) choice(32 + q.ordinal(), q == Rules.When.NEVER ? Material.BARRIER : Material.CLOCK, q == Rules.When.NEVER ? 1 : (int) (q.at / 60), lobby.when == q, "Армагеддон: " + q.title, q.text, () -> lobby.when = q);
        Material[] money = {Material.COPPER_INGOT, Material.GOLD_INGOT, Material.EMERALD};
        for (Rules.Pricing q : Rules.Pricing.values()) choice(36 + q.ordinal(), money[q.ordinal()], 1, lobby.pricing == q, "Темп: " + q.title.toLowerCase(), q.text, () -> lobby.pricing = q);
        int[] size = lobby.sizes();
        for (int t = 0; t < 2; t++) {
            int team = t;
            List<Component> l = new ArrayList<>();
            for (Player q : Bukkit.getOnlinePlayers()) if (lobby.team(q) == t) l.add(Text.of(q.getName(), Text.WHITE));
            if (size[t] > man[t]) l.add(Text.of((man[t] == 0 ? "Сыграют " : "И ещё ") + lobby.bots(size[t] - man[t]), Text.GRAY));
            l.add(Component.empty());
            boolean mine = lobby.team(p) == t;
            l.add(mine ? Text.of("Ты здесь", Text.GOLD) : Text.of("ЛКМ: перейти сюда", Text.GOOD));
            put(41 + t, Items.of(t == 0 ? Material.BLUE_BANNER : Material.RED_BANNER, size[t], mine, Text.line(Text.TEAM[t], Text.TEAM_NAME[t]), l), c -> {
                lobby.join(p, team);
                ok();
            });
        }
        put(45, Items.guide(), c -> lobby.guide(p, this));
        put(49, Items.of(Material.EMERALD_BLOCK, 1, true, Text.bold("Начать матч", Text.GOOD), List.of(Text.line(Text.TEAM[0], "Синие: " + size[0], Text.GRAY, "  против  ", Text.TEAM[1], "Красные: " + size[1]), Text.of("Все игроки сервера попадут в бой.", Text.GRAY), Text.of("Пустые места займут боты.", Text.GRAY))), c -> {
            p.closeInventory();
            lobby.start(p);
        });
    }
}
