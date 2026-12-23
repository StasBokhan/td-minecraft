package td.ui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.inventory.ItemStack;
import td.core.Game;
import td.core.Mob;
import td.core.Rules;
import td.play.Session;
import td.view.Text;

/**
 * Войска. Слева мобы, справа волна в порядке отправки, внизу звезда прокачки и спаунер, который отправляет.
 * Устроено как сундук отправки на CubeCraft: клик добавляет, Shift добавляет сразу до 12.
 */
public final class TroopsMenu extends Menu {
    private final Session s;

    public TroopsMenu(Session s) {
        super(s.p, 6, Component.text("Войска"));
        this.s = s;
    }

    @Override
    public boolean stale() {
        return s.game().phase == Game.Phase.END;
    }

    private static Material egg(Mob k, int lv) {
        return switch (k) {
            case ZOMBIE -> Material.ZOMBIE_SPAWN_EGG;
            case SPIDER -> lv >= 3 ? Material.CAVE_SPIDER_SPAWN_EGG : Material.SPIDER_SPAWN_EGG;
            case PIGMAN -> Material.ZOMBIFIED_PIGLIN_SPAWN_EGG;
            case SKELETON -> lv >= 4 ? Material.WITHER_SKELETON_SPAWN_EGG : Material.SKELETON_SPAWN_EGG;
            case CREEPER -> Material.CREEPER_SPAWN_EGG;
            case SILVERFISH -> lv >= 4 ? Material.ENDERMITE_SPAWN_EGG : Material.SILVERFISH_SPAWN_EGG;
            case BLAZE -> Material.BLAZE_SPAWN_EGG;
            case WITCH -> Material.WITCH_SPAWN_EGG;
            case SLIME -> lv >= 4 ? Material.MAGMA_CUBE_SPAWN_EGG : Material.SLIME_SPAWN_EGG;
            case GIANT, WITHER -> Material.ZOMBIE_HEAD;
        };
    }

    private ItemStack icon(Mob k) {
        int lv = s.g.level(k), show = Math.max(1, lv);
        List<Component> lore = new ArrayList<>();
        boolean up = s.upgrading && lv < 5;
        int at = up ? lv + 1 : show;
        lore.add(Text.line(Text.GRAY, "Здоровье ", Text.WHITE, Text.num(k.hp[at - 1]), Text.GRAY, "  Скорость ", Text.WHITE, Text.dec(k.speed[at - 1])));
        lore.add(Text.line(Text.GRAY, "Урон замку ", Text.WHITE, Text.dec(k.dmg[at - 1]), Text.GRAY, "  Опыт ", Text.EXP, "+" + Text.num(k.xp[at - 1] * s.game().o.pricing.mul)));
        lore.add(Component.empty());
        lore.addAll(Items.wrap(k.text, Text.GRAY));
        lore.add(Component.empty());
        if (lv == 0) lore.add(price("Открыть", k.exp[0]));
        else {
            if (!up) lore.add(Text.of("ЛКМ: добавить   Shift: до 12", Text.GOOD));
            if (lv < 5) lore.add(price("ПКМ: уровень " + Text.roman(lv + 1), k.exp[lv]));
            else lore.add(Text.of("Уровень максимальный", Text.GOLD));
        }
        Component name = lv == 0 ? Text.line(Text.GRAY, k.title + "  закрыт") : Text.line(Text.WHITE, k.title + " ", Text.SKY, Text.roman(at), Text.GOLD, "  " + Text.num(k.cost[at - 1]) + " монет");
        return Items.of(lv == 0 ? Material.GRAY_DYE : egg(k, at), show, up && s.g.exp >= k.exp[lv], name, lore);
    }

    private Component price(String what, int exp) {
        return s.g.exp >= exp ? Text.line(Text.EXP, what + " за " + Text.num(exp) + " опыта") : Text.line(Text.BAD, what + ": нужно ещё " + Text.num(Math.ceil(exp - s.g.exp)) + " опыта");
    }

    @Override
    protected void draw() {
        for (int i = 0; i < Mob.SENDABLE.length; i++) {
            Mob k = Mob.SENDABLE[i];
            put(9 + i / 5 * 18 + i % 5, icon(k), c -> {
                if (s.upgrading || c.isRightClick() || s.g.level(k) == 0) {
                    if (s.say(s.game().unlock(s.g, k))) p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.5f);
                    return;
                }
                int n = c.isShiftClick() ? Rules.WAVE : 1;
                for (int j = 0; j < n && s.wave.size() < Rules.WAVE; j++) s.wave.add(k);
                p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 0.35f, 0.8f + s.wave.size() * 0.07f);
            });
        }
        // под каждым мобом видно, открыт ли он и хватает ли опыта на следующий уровень
        for (int i = 0; i < Mob.SENDABLE.length; i++) {
            Mob k = Mob.SENDABLE[i];
            int lv = s.g.level(k);
            boolean ready = lv < 5 && s.g.exp >= k.exp[lv];
            Material m = ready ? Material.YELLOW_STAINED_GLASS_PANE : lv == 0 ? Material.BLACK_STAINED_GLASS_PANE : Material.LIME_STAINED_GLASS_PANE;
            String text = lv == 0 ? "Закрыт" : "Уровень " + Text.roman(lv);
            put(18 + i / 5 * 18 + i % 5, Items.of(m, Math.max(1, lv), false, Text.of(text, lv == 0 ? Text.GRAY : Text.SKY), List.of(ready ? Text.of("Хватает опыта на уровень " + Text.roman(lv + 1) + ": ПКМ по мобу", Text.EXP) : lv == 5 ? Text.of("Выше некуда", Text.GOLD) : Text.of("Следующий за " + Text.num(k.exp[lv]) + " опыта", Text.GRAY))));
        }
        for (int i = 0; i < Rules.WAVE; i++) {
            int slot = 6 + i / 3 * 9 + i % 3, n = i;
            if (i >= s.wave.size()) {
                put(slot, Items.pane(Material.LIGHT_GRAY_STAINED_GLASS_PANE));
                continue;
            }
            Mob k = s.wave.get(i);
            put(slot, Items.of(egg(k, s.g.level(k)), Text.line(Text.GRAY, (i + 1) + ". ", Text.WHITE, k.title + " ", Text.SKY, Text.roman(s.g.level(k))), Text.of("ЛКМ: убрать   Shift: убрать всех таких", Text.GRAY)), c -> {
                if (c.isShiftClick()) s.wave.removeIf(q -> q == k);
                else if (n < s.wave.size()) s.wave.remove(n);
                ok();
            });
        }
        put(45, Items.of(Material.NETHER_STAR, 1, s.upgrading, Text.of(s.upgrading ? "Прокачка: включена" : "Прокачка", Text.EXP), List.of(Text.of("Показывает следующий уровень мобов.", Text.GRAY), Text.of("Клик по мобу открывает его за опыт.", Text.GRAY))), c -> {
            s.upgrading = !s.upgrading;
            ok();
        });
        put(47, Items.of(Material.EXPERIENCE_BOTTLE, Text.line(Text.EXP, Text.num(s.g.exp) + " опыта"), Text.of("Опыт дают твои мобы, когда гибнут", Text.GRAY), Text.of("на дороге врага.", Text.GRAY)));
        put(48, Items.of(Material.GOLD_NUGGET, Text.line(Text.GOLD, Text.num(s.g.coins) + " монет"), Text.line(Text.GRAY, "Шахта даёт ", Text.GOLD, Text.num(s.game().income(s.g)), Text.GRAY, " в секунду")));
        put(42, Items.of(Material.STRUCTURE_VOID, Text.of("Очистить волну", Text.WHITE)), c -> {
            s.wave.clear();
            ok();
        });
        int cost = s.game().price(s.g, s.wave), wait = s.g.sendAt - s.game().t;
        boolean fight = s.game().fighting(), can = fight && wait <= 0 && !s.wave.isEmpty() && s.g.coins >= cost;
        List<Component> lore = new ArrayList<>();
        lore.add(Text.line(Text.GRAY, Text.plural(s.wave.size(), "моб", "моба", "мобов") + ", ", Text.GOLD, Text.num(cost) + " монет"));
        lore.add(can ? Text.of("ЛКМ: в бой!", Text.GOOD) : !fight ? Text.of("Бой ещё не начался", Text.BAD) : s.wave.isEmpty() ? Text.of("Добавь мобов слева", Text.GRAY) : wait > 0 ? Text.of("Готово через " + (int) Math.ceil(wait / 20.0) + " с", Text.BAD) : Text.of("Не хватает монет", Text.BAD));
        for (int i = 51; i <= 53; i++) put(i, Items.of(i == 53 ? Material.SPAWNER : can ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE, 1, i == 53 && can, Text.bold("Отправить волну", can ? Text.GOOD : Text.GRAY), lore), c -> {
            if (s.say(s.game().send(s.g, s.wave))) p.playSound(p, Sound.EVENT_RAID_HORN, 1f, 1.2f);
        });
    }
}
