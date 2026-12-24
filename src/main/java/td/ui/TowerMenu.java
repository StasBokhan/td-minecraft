package td.ui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import td.core.Game;
import td.core.Lv;
import td.core.Rules;
import td.core.Tower;
import td.play.Session;
import td.view.Text;

/**
 * Меню стоящей башни: дерево прокачки, как было на CubeCraft. Слева общие уровни, от них вверх и вниз расходятся ветки.
 * Зелёное построено, оранжевое можно взять сейчас, красное позже.
 */
public final class TowerMenu extends Menu {
    private final Session s;
    private final Game.Built w;

    public TowerMenu(Session s, Game.Built w) {
        super(s.p, 6, Component.text(w.kind.title));
        this.s = s;
        this.w = w;
    }

    @Override
    public boolean stale() {
        return s.game().phase == Game.Phase.END || s.game().teams[s.g.team].tower(w.id) == null;
    }

    @Override
    protected void draw() {
        Tower k = w.kind;
        int base = k.base.length;
        for (int i = 1; i <= base; i++) node(18 + i, i, 0);
        if (k.path != null) for (int q = 1; q <= 2; q++) {
            int row = q == 1 ? 9 : 27;
            for (int i = 1; i <= k.path[q - 1].length; i++) node(row + base + i, base + i, q);
            boolean on = w.path == q, off = w.path != 0 && !on;
            Lv[] road = k.path[q - 1];
            List<Component> l = new ArrayList<>(Items.wrap("На " + Text.roman(k.maxLevel()) + " уровне: " + road[road.length - 1].text + ".", Text.WHITE));
            l.addAll(Items.wrap(GuideMenu.misses(k, q), Text.GRAY));
            if (off) l.add(Text.of("Ты уже выбрал другую ветку", Text.BAD));
            put(row + 7, Items.of(Stats.branch(k, q), 1, on, Text.of("Ветка «" + k.pathTitle[q - 1] + "»", on ? Text.GOLD : off ? Text.GRAY : Text.WHITE), l));
        }
        List<Component> info = new ArrayList<>(Items.wrap(k.text, Text.GRAY));
        info.add(Component.empty());
        info.add(Text.line(Text.GRAY, "Нанесла урона ", Text.WHITE, Text.num(w.damage), Text.GRAY, ", убила ", Text.WHITE, String.valueOf(w.kills)));
        info.add(Text.line(Text.GRAY, "Вложено ", Text.GOLD, Text.coins(w.spent)));
        if (w.owner != s.g.id) info.add(Text.of("Строил " + s.game().players.get(w.owner).name, Text.GRAY));
        info.add(Text.of("ЛКМ: открыть справочник", Text.GOOD));
        put(49, Items.of(Material.BOOK, 1, false, Text.line(Text.GOLD, k.title + " ", Text.WHITE, Text.roman(w.lv)), info), c -> new GuideMenu(p, s, s.game().o, this).at(k).open());
        boolean mine = w.owner == s.g.id;
        put(53, Items.of(Material.BARRIER, Text.line(Text.BAD, "Продать  ", Text.GOLD, "+" + Text.coins(Math.round(w.spent * Rules.SELL))), mine ? Text.of("ПКМ: снести и вернуть половину монет", Text.GRAY) : Text.of("Башню может продать только её хозяин", Text.GRAY)), c -> {
            if (!c.isRightClick()) {
                s.hint(Text.of("Чтобы продать, нажми правой кнопкой", Text.GRAY));
                return;
            }
            if (s.say(s.game().sell(s.g, w.id))) p.closeInventory();
        });
    }

    /** Один уровень на дереве. */
    private void node(int slot, int lv, int path) {
        Lv c = w.kind.at(lv, path);
        boolean mine = path == 0 || path == w.path;
        Stats.Node n = path != 0 && w.path != 0 && !mine ? Stats.Node.CLOSED : lv <= w.lv && mine ? Stats.Node.HAVE : lv == w.lv + 1 ? Stats.Node.NEXT : Stats.Node.LATER;
        boolean can = n == Stats.Node.NEXT && s.g.coins >= c.cost;
        List<Component> l = new ArrayList<>();
        l.add(switch (n) {
            case HAVE -> Text.of(lv == w.lv ? "Построено, это нынешний уровень" : "Построено", Text.GOOD);
            case NEXT -> can ? Text.of("ЛКМ: улучшить", Text.GOOD) : Text.of("Не хватает " + Text.num(Math.ceil(c.cost - s.g.coins)) + " монет", Text.BAD);
            case LATER -> Text.of("Сначала предыдущий уровень", Text.BAD);
            case CLOSED -> Text.of("Ты уже выбрал другую ветку", Text.GRAY);
        });
        if (n != Stats.Node.HAVE) l.add(Text.line(Text.GRAY, "Цена: ", Text.GOLD, Text.coins(c.cost)));
        l.add(Component.empty());
        l.addAll(Stats.tower(w.kind, c, lv == 1 || n == Stats.Node.HAVE ? null : w.kind.at(lv - 1, path)));
        put(slot, Items.of(n.pane, lv, false, Text.line(n == Stats.Node.NEXT ? Text.GOLD : n == Stats.Node.HAVE ? Text.GOOD : Text.GRAY, "Уровень " + Text.roman(lv), Text.GRAY, path == 0 ? "" : "  " + w.kind.pathTitle[path - 1]), l), c1 -> {
            if (n != Stats.Node.NEXT) return;
            if (!s.say(s.game().upgrade(s.g, w.id, path))) return;
            if (path > 0) s.lastPath = path;
            ok();
        });
    }
}
