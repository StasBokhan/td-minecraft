package td.ui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.inventory.ItemStack;
import td.core.Game;
import td.core.Mob;
import td.core.Rules;
import td.play.Session;
import td.view.Text;

/**
 * Войска. Слева мобы, справа волна в порядке отправки, под ней автоотправка, внизу звезда прокачки и спаунер, который отправляет.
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

    static Material egg(Mob k, int lv) {
        return switch (k) {
            case ZOMBIE -> Material.ZOMBIE_SPAWN_EGG;
            case SPIDER -> lv >= 3 ? Material.CAVE_SPIDER_SPAWN_EGG : Material.SPIDER_SPAWN_EGG;
            case PIGMAN -> Material.ZOMBIFIED_PIGLIN_SPAWN_EGG;
            case SKELETON -> lv >= 4 ? Material.WITHER_SKELETON_SPAWN_EGG : Material.SKELETON_SPAWN_EGG;
            case CREEPER -> Material.CREEPER_SPAWN_EGG;
            case SILVERFISH -> lv >= 4 ? Material.ENDERMITE_SPAWN_EGG : Material.SILVERFISH_SPAWN_EGG;
            case BLAZE -> Material.BLAZE_SPAWN_EGG;
            case WITCH -> Material.WITCH_SPAWN_EGG;
            case SLIME -> lv >= 3 ? Material.MAGMA_CUBE_SPAWN_EGG : Material.SLIME_SPAWN_EGG;
            case GIANT, WITHER -> Material.ZOMBIE_HEAD;
        };
    }

    /** Строка «Здоровье 80 → 112»: сейчас и на следующем уровне. Если не меняется, стрелки нет. */
    private static Component row(String what, String now, String next, TextColor c) {
        return now.equals(next) ? Text.line(Text.GRAY, what + " ", c, now) : Text.line(Text.GRAY, what + " ", c, now, Text.DIM, " → ", c, next);
    }

    private static Component price(String what, int now, int next) {
        return row(what, now == next ? Text.coins(now) : Text.num(now), Text.coins(next), Text.GOLD);
    }

    /** Кого ещё надо открыть перед этим мобом: «Свинозомби, Скелет». Пусто, если очередь дошла до него. */
    private String queue(Mob k) {
        String l = "";
        if (s.g.level(k) == 0) for (Mob b = k.before(); b != null && s.g.level(b) == 0; b = b.before()) l = b.title + (l.isEmpty() ? "" : ", ") + l;
        return l;
    }

    /** Закрытый моб показывает I уровень, открытый: что есть сейчас и что даст прокачка. */
    private ItemStack icon(Mob k) {
        int lv = s.g.level(k), a = Math.max(1, lv) - 1, b = lv == 0 ? 0 : Math.min(4, lv);
        boolean up = s.upgrading && lv > 0 && lv < 5, enough = lv < 5 && s.g.exp >= k.exp[lv];
        int mul = s.game().o.pricing.mul;
        List<Component> lore = new ArrayList<>();
        lore.add(Text.of(lv == 0 ? "Пока закрыт. На I уровне:" : lv == 5 ? "Уровень максимальный" : "Сейчас и на уровне " + Text.roman(lv + 1) + ":", Text.SKY));
        lore.add(price("Отправка", k.cost[a], k.cost[b]));
        lore.add(price("Волна из " + Rules.WAVE, k.cost[a] * Rules.WAVE, k.cost[b] * Rules.WAVE));
        lore.add(row("Здоровье", Text.num(k.hp[a]), Text.num(k.hp[b]), Text.WHITE));
        lore.add(row("Скорость", Text.dec(k.speed[a]), Text.dec(k.speed[b]), Text.WHITE));
        lore.add(row("Урон замку", Text.dec(k.dmg[a]), Text.dec(k.dmg[b]), Text.WHITE));
        lore.add(row("Опыт тебе", "+" + Text.num(k.xp[a] * mul), "+" + Text.num(k.xp[b] * mul), Text.EXP));
        String trait = lv < 5 ? GuideMenu.trait(k, lv + 1) : null;
        if (trait != null) lore.addAll(Items.wrap("На уровне " + Text.roman(lv + 1) + " " + trait + ".", Text.WHITE));
        lore.add(Component.empty());
        lore.addAll(Items.wrap(k.text, Text.GRAY));
        lore.add(Component.empty());
        String queue = queue(k);
        if (!queue.isEmpty()) {
            lore.addAll(Items.wrap("Сначала открой: " + queue + ".", Text.BAD));
            lore.add(Text.line(Text.GRAY, "Вместе с ними ", Text.EXP, Text.num(Game.course(s.g, k, 1)) + " опыта"));
        } else if (lv == 0) lore.add(price("Открыть", k.exp[0]));
        else {
            if (!up) lore.add(Text.of("ЛКМ: добавить   Shift: до 12", Text.GOOD));
            if (lv < 5) lore.add(price((up ? "Клик" : "ПКМ") + ": уровень " + Text.roman(lv + 1), k.exp[lv]));
        }
        Component name = Text.line(lv == 0 ? Text.GRAY : Text.WHITE, k.title + " ", Text.SKY, Text.roman(Math.max(1, lv)), Text.GOLD, "  " + Text.coins(k.cost[a]), Text.GRAY, lv == 0 ? "  закрыт" : "");
        return Items.of(lv == 0 ? Material.GRAY_DYE : egg(k, up ? lv + 1 : lv), Math.max(1, lv), up && enough, name, lore);
    }

    /** Сколько монет автоотправка может оставлять на башни: правый клик листает по кругу. */
    private static final int[] KEEP = {0, 200, 500, 1000, 2500, 5000, 10000};

    private ItemStack auto() {
        List<Component> l = new ArrayList<>(Items.wrap("Волна уходит сама, как только перезарядится и хватит монет. Из пустой волны получится орда зомби.", Text.GRAY));
        l.add(Component.empty());
        l.add(Text.line(Text.GRAY, "Не трогать последние ", Text.GOLD, Text.num(s.keep) + " монет", Text.GRAY, ","));
        l.add(Text.of("чтобы хватало на башни.", Text.GRAY));
        l.add(Component.empty());
        l.add(Text.of("ЛКМ: " + (s.auto ? "выключить" : "включить"), Text.GOOD));
        l.add(Text.of("ПКМ: изменить запас монет", Text.GOOD));
        return Items.of(Material.REPEATER, 1, s.auto, Text.line(s.auto ? Text.GOOD : Text.WHITE, "Автоотправка: " + (s.auto ? "включена" : "выключена")), l);
    }

    private Component price(String what, int exp) {
        return s.g.exp >= exp ? Text.line(Text.EXP, what + " за " + Text.num(exp) + " опыта") : Text.line(Text.BAD, what + ": нужно ещё " + Text.num(Math.ceil(exp - s.g.exp)) + " опыта из " + Text.num(exp));
    }

    @Override
    protected void draw() {
        for (int i = 0; i < Mob.SENDABLE.length; i++) {
            Mob k = Mob.SENDABLE[i];
            put(9 + i / 5 * 18 + i % 5, icon(k), c -> {
                if (s.upgrading || c.isRightClick() || s.g.level(k) == 0) {
                    String queue = queue(k);
                    if (!queue.isEmpty()) {
                        s.say(Game.Deny.ORDER);
                        s.hint(Text.of("Сначала открой: " + queue, Text.BAD));
                    } else if (s.say(s.game().unlock(s.g, k))) p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.5f);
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
            boolean shut = !queue(k).isEmpty(), ready = !shut && lv < 5 && s.g.exp >= k.exp[lv];
            Material m = ready ? Material.YELLOW_STAINED_GLASS_PANE : lv == 0 ? Material.BLACK_STAINED_GLASS_PANE : Material.LIME_STAINED_GLASS_PANE;
            List<Component> l = new ArrayList<>();
            l.add(Text.line(Text.GRAY, lv == 0 ? "Отправка будет: " : "Отправка: ", Text.GOLD, Text.coins(k.cost[Math.max(1, lv) - 1])));
            if (lv > 0 && lv < 5) l.add(Text.line(Text.GRAY, "На уровне " + Text.roman(lv + 1) + ": ", Text.GOLD, Text.coins(k.cost[lv])));
            l.add(shut ? Text.of("Открывается после: " + k.before().title, Text.GRAY) : ready ? Text.of("Опыта хватает: ПКМ по мобу", Text.EXP) : lv == 5 ? Text.of("Выше некуда", Text.GOLD) : Text.of((lv == 0 ? "Открыть" : "Следующий уровень") + " за " + Text.num(k.exp[lv]) + " опыта", Text.GRAY));
            put(18 + i / 5 * 18 + i % 5, Items.of(m, Math.max(1, lv), false, Text.of(lv == 0 ? k.title + ": закрыт" : k.title + ": уровень " + Text.roman(lv), lv == 0 ? Text.GRAY : Text.SKY), l));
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
        put(45, Items.of(Material.NETHER_STAR, 1, s.upgrading, Text.of(s.upgrading ? "Прокачка: включена" : "Прокачка", Text.EXP), List.of(Text.of("Пока включена, любой клик по мобу", Text.GRAY), Text.of("поднимает его уровень за опыт.", Text.GRAY))), c -> {
            s.upgrading = !s.upgrading;
            ok();
        });
        put(47, Items.of(Material.EXPERIENCE_BOTTLE, Text.line(Text.EXP, Text.num(s.g.exp) + " опыта"), Text.line(Text.GRAY, "Собранная волна даст ", Text.EXP, "+" + Text.num(s.game().reward(s.g, s.wave))), Text.of("Опыт дают твои мобы, когда гибнут", Text.GRAY), Text.of("на дороге врага.", Text.GRAY)));
        put(48, Items.of(Material.GOLD_NUGGET, Text.line(Text.GOLD, Text.coins(s.g.coins)), Text.line(Text.GRAY, "Шахта даёт ", Text.GOLD, Text.num(s.game().income(s.g)), Text.GRAY, " в секунду")));
        put(42, Items.of(Material.STRUCTURE_VOID, Text.of("Очистить волну", Text.WHITE)), c -> {
            s.wave.clear();
            ok();
        });
        put(43, auto(), c -> {
            if (c.isRightClick()) {
                int i = 0;
                while (i < KEEP.length && KEEP[i] <= s.keep) i++;
                s.keep = KEEP[i % KEEP.length];
                ok();
            } else s.match.auto(s);
        });
        put(44, Items.guide(), c -> {
            s.match.arena.world.playSound(p, Sound.ITEM_BOOK_PAGE_TURN, 0.6f, 1f);
            new GuideMenu(p, s, s.game().o, this).open();
        });
        int cost = s.game().price(s.g, s.wave), wait = s.g.sendAt - s.game().t;
        boolean fight = s.game().fighting(), can = fight && wait <= 0 && !s.wave.isEmpty() && s.g.coins >= cost;
        List<Component> lore = new ArrayList<>();
        lore.add(Text.line(Text.GRAY, Text.plural(s.wave.size(), "моб", "моба", "мобов") + ", ", Text.GOLD, Text.coins(cost)));
        if (!s.wave.isEmpty()) lore.add(Text.line(Text.GRAY, "Опыт за волну: ", Text.EXP, "+" + Text.num(s.game().reward(s.g, s.wave)), Text.GRAY, ", если погибнут все"));
        if (s.g.done != null) lore.add(Text.line(Text.GRAY, "Прошлая принесла: ", Text.EXP, "+" + Text.num(s.g.done.exp), Text.GRAY, ", урон замку ", Text.WHITE, Text.num(s.g.done.damage)));
        lore.add(can ? Text.of("ЛКМ: в бой!", Text.GOOD) : !fight ? Text.of("Бой ещё не начался", Text.BAD) : s.wave.isEmpty() ? Text.of("Добавь мобов слева", Text.GRAY) : wait > 0 ? Text.of("Готово через " + (int) Math.ceil(wait / 20.0) + " с", Text.BAD) : Text.of("Не хватает монет", Text.BAD));
        for (int i = 51; i <= 53; i++) put(i, Items.of(i == 53 ? Material.SPAWNER : can ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE, 1, i == 53 && can, Text.bold("Отправить волну", can ? Text.GOOD : Text.GRAY), lore), c -> {
            if (s.say(s.game().send(s.g, s.wave))) p.playSound(p, Sound.EVENT_RAID_HORN, 1f, 1.2f);
        });
    }
}
