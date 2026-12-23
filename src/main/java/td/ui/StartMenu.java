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

/** Перед матчем: карта, соперник, темп, Армагеддон, команды и кнопка начала. Настройки общие для всех на сервере. */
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

    private List<Component> choice(boolean on, String text) {
        List<Component> l = new ArrayList<>(Items.wrap(text, Text.GRAY));
        l.add(Component.empty());
        l.add(on ? Text.of("Выбрано", Text.GOLD) : Text.of("ЛКМ: выбрать", Text.GOOD));
        return l;
    }

    @Override
    protected void draw() {
        for (int i = 0; i < lobby.arenas.size(); i++) {
            Arena a = lobby.arenas.get(i);
            boolean on = lobby.arena() == a;
            List<Component> l = new ArrayList<>(Items.wrap(a.map.about, Text.GRAY));
            l.add(Component.empty());
            l.add(on ? Text.of("Ты сейчас на ней", Text.GOLD) : Text.of("ЛКМ: перейти на эту карту", Text.GOOD));
            put(1 + i * 2, Items.of(Material.valueOf(a.map.icon.toUpperCase(Locale.ROOT)), 1, on, Text.line(on ? Text.GOLD : Text.WHITE, "Карта: " + a.map.title), l), c -> {
                lobby.choose(a, p);
                ok();
            });
        }
        Material[] bot = {Material.WOODEN_SWORD, Material.IRON_SWORD, Material.NETHERITE_SWORD, Material.WITHER_SKELETON_SKULL};
        for (int i = 0; i < bot.length; i++) {
            int n = i;
            boolean on = lobby.level == i;
            put(19 + i, Items.of(bot[i], 1, on, Text.line(on ? Text.GOLD : Text.WHITE, "Бот: " + Bot.LEVELS[i].title().toLowerCase()), choice(on, Bot.LEVELS[i].text())), c -> {
                lobby.level = n;
                ok();
            });
        }
        Material[] money = {Material.COPPER_INGOT, Material.GOLD_INGOT, Material.EMERALD};
        for (Rules.Pricing q : Rules.Pricing.values()) {
            boolean on = lobby.pricing == q;
            put(24 + q.ordinal(), Items.of(money[q.ordinal()], 1, on, Text.line(on ? Text.GOLD : Text.WHITE, "Темп: " + q.title.toLowerCase()), choice(on, q.text)), c -> {
                lobby.pricing = q;
                ok();
            });
        }
        Material[] end = {Material.ENDER_EYE, Material.LIGHTNING_ROD, Material.NETHER_STAR, Material.ZOMBIE_HEAD};
        for (Rules.Arma q : Rules.Arma.values()) {
            boolean on = lobby.arma == q;
            put(37 + q.ordinal(), Items.of(end[q.ordinal()], 1, on, Text.line(on ? Text.GOLD : Text.WHITE, "Армагеддон: " + q.title.toLowerCase()), choice(on, q.text)), c -> {
                lobby.arma = q;
                ok();
            });
        }
        for (int t = 0; t < 2; t++) {
            int team = t;
            List<Component> l = new ArrayList<>();
            int n = 0;
            for (Player q : Bukkit.getOnlinePlayers()) if (lobby.team(q) == t) {
                l.add(Text.of(q.getName(), Text.WHITE));
                n++;
            }
            if (n == 0) l.add(Text.of("Пусто: за них сыграет бот", Text.GRAY));
            l.add(Component.empty());
            boolean mine = lobby.team(p) == t;
            l.add(mine ? Text.of("Ты здесь", Text.GOLD) : Text.of("ЛКМ: перейти сюда", Text.GOOD));
            put(42 + t, Items.of(t == 0 ? Material.BLUE_BANNER : Material.RED_BANNER, Math.max(1, n), mine, Text.line(Text.TEAM[t], Text.TEAM_NAME[t]), l), c -> {
                lobby.join(p, team);
                ok();
            });
        }
        put(49, Items.of(Material.EMERALD_BLOCK, 1, true, Text.bold("Начать матч", Text.GOOD), List.of(Text.of("Все игроки сервера попадут в бой.", Text.GRAY), Text.of("Пустые места займут боты.", Text.GRAY))), c -> {
            p.closeInventory();
            lobby.start(p);
        });
    }
}
