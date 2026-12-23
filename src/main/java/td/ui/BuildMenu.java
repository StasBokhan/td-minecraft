package td.ui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import td.core.Game;
import td.core.Lv;
import td.core.Tower;
import td.play.Session;
import td.view.Text;

/** Что построить на пустой клетке. */
public final class BuildMenu extends Menu {
    private final Session s;
    private final int spot;

    public BuildMenu(Session s, int spot) {
        super(s.p, 3, Component.text("Построить на клетке " + s.game().spot(spot).size() + "×" + s.game().spot(spot).size()));
        this.s = s;
        this.spot = spot;
    }

    @Override
    public boolean stale() {
        return s.game().phase == Game.Phase.END || s.game().teams[s.g.team].at(spot) != null;
    }

    static Material icon(Tower k) {
        return switch (k) {
            case ARCHER -> Material.BOW;
            case ARTILLERY -> Material.TNT;
            case MAGE -> Material.BLAZE_POWDER;
            case ICE -> Material.PACKED_ICE;
            case POISON -> Material.SPIDER_EYE;
            case QUAKE -> Material.ANVIL;
            case SORCERER -> Material.BONE;
            case ZEUS -> Material.LIGHTNING_ROD;
            case NECRO -> Material.SKELETON_SKULL;
            case TURRET -> Material.CROSSBOW;
            case LEECH -> Material.END_CRYSTAL;
        };
    }

    static List<Component> stats(Lv c) {
        List<Component> l = new ArrayList<>();
        l.add(Text.of(c.text, Text.WHITE));
        if (c.dmg > 0) l.add(Text.line(Text.GRAY, "Урон ", Text.WHITE, Text.dec(c.dmg), Text.GRAY, " раз в ", Text.WHITE, Text.dec(c.period) + " с"));
        l.add(Text.line(Text.GRAY, "Радиус ", Text.WHITE, Text.dec(c.range) + " блоков"));
        return l;
    }

    @Override
    protected void draw() {
        List<Tower> list = new ArrayList<>();
        for (Tower k : Tower.values()) if (k.size == s.game().spot(spot).size()) list.add(k);
        int[] at = list.size() > 3 ? new int[] {9, 10, 11, 12, 14, 15, 16, 17} : new int[] {11, 13, 15};
        for (int i = 0; i < list.size(); i++) {
            Tower k = list.get(i);
            Game.Deny no = s.game().canBuild(s.g, spot, k);
            List<Component> lore = new ArrayList<>(stats(k.base[0]));
            lore.add(Component.empty());
            lore.addAll(Items.wrap(k.text, Text.GRAY));
            lore.add(Component.empty());
            lore.add(no == null ? Text.of("ЛКМ: построить", Text.GOOD) : Text.of(no.text, Text.BAD));
            put(at[i], Items.of(icon(k), 1, false, Text.line(no == null ? Text.WHITE : Text.GRAY, k.title + "  ", Text.GOLD, Text.num(k.base[0].cost) + " монет"), lore), c -> {
                if (!s.say(s.game().build(s.g, spot, k))) return;
                s.lastTower = k;
                p.closeInventory();
            });
        }
        put(22, Items.of(Material.PAPER, Text.of("Подсказка", Text.SKY), Text.of("Shift + ПКМ молотком по клетке", Text.GRAY), Text.of("строит такую же башню ещё раз.", Text.GRAY)));
    }
}
