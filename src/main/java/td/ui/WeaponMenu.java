package td.ui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import td.core.Game;
import td.core.Rules;
import td.core.Skill;
import td.play.Session;
import td.view.Text;

/** Меч и лук: три уровня подряд, а от них четыре способности на выбор. Сверху меч, снизу лук. */
public final class WeaponMenu extends Menu {
    private final Session s;

    public WeaponMenu(Session s) {
        super(s.p, 6, Component.text("Меч и лук"));
        this.s = s;
    }

    @Override
    public boolean stale() {
        return s.game().phase == Game.Phase.END;
    }

    @Override
    protected void draw() {
        weapon(9, true);
        weapon(27, false);
        put(45, Items.of(Material.ARROW, Text.of("Назад в лавку", Text.WHITE)), c -> new BazaarMenu(s).open());
        put(49, Items.guide(), c -> new GuideMenu(p, s, s.game().o, this).weapons().open());
        put(53, Items.of(Material.PAPER, Text.of("Как это работает", Text.SKY), Text.of("Каждое попадание заряжает выбранную", Text.GRAY), Text.of("способность. Полоска под оружием", Text.GRAY), Text.of("показывает заряд. Меч: ПКМ, лук: ЛКМ.", Text.GRAY)));
    }

    private void weapon(int row, boolean sword) {
        int have = sword ? s.g.sword : s.g.bow;
        double[] dmg = sword ? Rules.SWORD : Rules.BOW;
        int[] cost = sword ? Rules.SWORD_COST : Rules.BOW_COST;
        double period = sword ? Rules.SWORD_PERIOD : Rules.BOW_PERIOD;
        put(row, Items.of(blade(sword, have), Text.line(Text.GOLD, sword ? "Меч " : "Лук ", Text.WHITE, Text.roman(have + 1)), Text.of(sword ? "Бей мобов на своей дороге. В падении" : "Стреляй по мобам на своей дороге.", Text.GRAY), Text.of(sword ? "урон в полтора раза больше." : "Достаёт и летунов.", Text.GRAY)));
        for (int i = 0; i < dmg.length; i++) {
            Stats.Node n = i <= have ? Stats.Node.HAVE : i == have + 1 ? Stats.Node.NEXT : Stats.Node.LATER;
            boolean can = n == Stats.Node.NEXT && s.g.coins >= cost[i];
            List<Component> l = new ArrayList<>();
            l.add(n == Stats.Node.HAVE ? Text.of(i == have ? "Сейчас в руке" : "Куплено", Text.GOOD) : n == Stats.Node.LATER ? Text.of("Сначала предыдущий уровень", Text.BAD) : can ? Text.of("ЛКМ: улучшить", Text.GOOD) : Text.of("Не хватает " + Text.num(Math.ceil(cost[i] - s.g.coins)) + " монет", Text.BAD));
            if (n != Stats.Node.HAVE) l.add(Text.line(Text.GRAY, "Цена: ", Text.GOLD, Text.coins(cost[i])));
            l.add(Component.empty());
            l.addAll(Stats.weapon(dmg, i, period));
            if (n != Stats.Node.HAVE) l.add(Text.of("Все способности тоже станут сильнее", Text.GRAY));
            put(row + 1 + i, Items.of(n.pane, i + 1, false, Text.of("Уровень " + Text.roman(i + 1), n == Stats.Node.NEXT ? Text.GOLD : n == Stats.Node.HAVE ? Text.GOOD : Text.GRAY), l), c -> {
                if (n != Stats.Node.NEXT || !s.say(sword ? s.game().arm(s.g) : s.game().bow(s.g))) return;
                p.playSound(p, Sound.BLOCK_ANVIL_USE, 0.5f, 1.3f);
                s.match.hotbar(s);
            });
        }
        int at = 0;
        for (Skill k : Skill.values()) {
            if (k.blade != sword) continue;
            int slot = row + 5 + at++;
            boolean own = s.g.has(k), on = s.g.skill(sword) == k, can = s.g.coins >= k.cost;
            List<Component> l = new ArrayList<>(Stats.skill(k, have));
            l.add(Component.empty());
            if (!own) l.add(Text.line(Text.GRAY, "Цена: ", Text.GOLD, Text.coins(k.cost)));
            l.add(on ? Text.of("Выбрана", Text.GOLD) : own ? Text.of("ЛКМ: выбрать", Text.GOOD) : can ? Text.of("ЛКМ: купить и выбрать", Text.GOOD) : Text.of("Не хватает " + Text.num(Math.ceil(k.cost - s.g.coins)) + " монет", Text.BAD));
            java.util.function.Consumer<org.bukkit.event.inventory.ClickType> pick = c -> {
                if (on || !s.say(s.game().learn(s.g, k))) return;
                p.playSound(p, own ? Sound.UI_BUTTON_CLICK : Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.4f);
                s.match.hotbar(s);
            };
            put(slot, Items.of(Stats.icon(k), 1, on, Text.of(k.title, on ? Text.GOLD : own ? Text.WHITE : Text.GRAY), l), pick);
            Stats.Node n = on ? Stats.Node.HAVE : own ? Stats.Node.CLOSED : can ? Stats.Node.NEXT : Stats.Node.LATER;
            put(slot + 9, Items.of(n.pane, 1, false, Text.of(on ? "Выбрана" : own ? "Куплена" : Text.coins(k.cost), on ? Text.GOOD : own ? Text.WHITE : Text.GOLD), List.of()), pick);
        }
    }

    /** Каким предметом выглядит оружие. */
    public static Material blade(boolean sword, int lv) {
        return !sword ? Material.BOW : lv == 0 ? Material.WOODEN_SWORD : lv == 1 ? Material.STONE_SWORD : Material.IRON_SWORD;
    }
}
