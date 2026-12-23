package td.ui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import td.core.Game;
import td.core.Rules;
import td.play.Session;
import td.view.Text;

/** Меню стоящей башни: улучшить, выбрать ветку, продать. */
public final class TowerMenu extends Menu {
    private final Session s;
    private final Game.Built w;

    public TowerMenu(Session s, Game.Built w) {
        super(s.p, 3, Component.text(w.kind.title));
        this.s = s;
        this.w = w;
    }

    @Override
    public boolean stale() {
        return s.game().phase == Game.Phase.END || s.game().teams[s.g.team].tower(w.id) == null;
    }

    @Override
    protected void draw() {
        List<Component> info = new ArrayList<>(BuildMenu.stats(w.now()));
        info.add(Component.empty());
        info.add(Text.line(Text.GRAY, "Нанесла урона ", Text.WHITE, Text.num(w.damage), Text.GRAY, ", убила ", Text.WHITE, String.valueOf(w.kills)));
        if (w.owner != s.g.id) info.add(Text.of("Строил " + s.game().players.get(w.owner).name, Text.GRAY));
        put(10, Items.of(BuildMenu.icon(w.kind), w.lv, false, Text.line(Text.WHITE, w.kind.title + " ", Text.GOLD, Text.roman(w.lv), Text.GRAY, w.path == 0 ? "" : "  " + w.kind.pathTitle[w.path - 1]), info));
        List<Game.Next> list = Game.nexts(w);
        if (list.isEmpty()) put(13, Items.of(Material.NETHER_STAR, Text.of("Максимальный уровень", Text.GOLD)));
        for (int i = 0; i < list.size(); i++) {
            Game.Next n = list.get(i);
            boolean fork = list.size() == 2, can = s.g.coins >= n.lv().cost;
            List<Component> lore = new ArrayList<>(BuildMenu.stats(n.lv()));
            lore.add(Component.empty());
            lore.add(can ? Text.of("ЛКМ: улучшить", Text.GOOD) : Text.of("Не хватает " + Text.num(Math.ceil(n.lv().cost - s.g.coins)) + " монет", Text.BAD));
            String name = (n.path() > 0 ? w.kind.pathTitle[n.path() - 1] + " " : "Уровень ") + Text.roman(w.lv + 1);
            put(fork ? 12 + i * 2 : 13, Items.of(i == 0 ? Material.EMERALD : Material.AMETHYST_SHARD, w.lv + 1, can, Text.line(Text.WHITE, name + "  ", Text.GOLD, Text.num(n.lv().cost) + " монет"), lore), c -> {
                if (!s.say(s.game().upgrade(s.g, w.id, n.path()))) return;
                if (n.path() > 0) s.lastPath = n.path();
                ok();
            });
        }
        boolean mine = w.owner == s.g.id;
        put(16, Items.of(mine ? Material.GOLD_INGOT : Material.IRON_INGOT, Text.line(Text.BAD, "Продать  ", Text.GOLD, "+" + Text.num(Math.round(w.spent * Rules.SELL))), mine ? Text.of("ПКМ: снести и вернуть половину монет", Text.GRAY) : Text.of("Башню может продать только её хозяин", Text.GRAY)), c -> {
            if (!c.isRightClick()) {
                s.hint(Text.of("Чтобы продать, нажми правой кнопкой", Text.GRAY));
                return;
            }
            if (s.say(s.game().sell(s.g, w.id))) p.closeInventory();
        });
    }
}
