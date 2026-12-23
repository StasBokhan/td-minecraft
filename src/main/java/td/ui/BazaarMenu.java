package td.ui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import td.core.Game;
import td.core.Potion;
import td.core.Rules;
import td.play.Session;
import td.view.Text;

/** Лавка замка: золотая шахта, лук и зелья. */
public final class BazaarMenu extends Menu {
    private final Session s;

    public BazaarMenu(Session s) {
        super(s.p, 5, Component.text("Лавка замка"));
        this.s = s;
    }

    @Override
    public boolean stale() {
        return s.game().phase == Game.Phase.END;
    }

    private Component need(boolean enough, String ok, double lack, String of) {
        return enough ? Text.of(ok, Text.GOOD) : Text.of("Не хватает " + Text.num(Math.ceil(lack)) + " " + of, Text.BAD);
    }

    static Material icon(Potion k) {
        return switch (k) {
            case FREEZE -> Material.POWDER_SNOW_BUCKET;
            case INFERNO -> Material.LAVA_BUCKET;
            case STORM -> Material.LIGHTNING_ROD;
            case METEOR -> Material.FIRE_CHARGE;
            case HEAL -> Material.GLISTERING_MELON_SLICE;
            case SPEED -> Material.SUGAR;
        };
    }

    @Override
    protected void draw() {
        Game g = s.game();
        int m = s.g.mine, mul = g.o.pricing.mul;
        List<Component> lore = new ArrayList<>();
        lore.add(Text.line(Text.GRAY, "Сейчас ", Text.GOLD, Text.num(g.income(s.g)) + " монет в секунду"));
        if (m < Rules.MINE.length - 1) {
            lore.add(Text.line(Text.GRAY, "Станет ", Text.GOLD, Text.num(Rules.MINE[m + 1] * mul) + " монет в секунду"));
            lore.add(Component.empty());
            lore.add(Text.line(Text.GRAY, "Цена ", Text.EXP, Text.num(Rules.MINE_EXP[m + 1]) + " опыта"));
            lore.add(need(s.g.exp >= Rules.MINE_EXP[m + 1], "ЛКМ: улучшить", Rules.MINE_EXP[m + 1] - s.g.exp, "опыта"));
        } else lore.add(Text.of("Глубже копать некуда", Text.GOLD));
        put(11, Items.of(Material.RAW_GOLD_BLOCK, m + 1, false, Text.line(Text.WHITE, "Золотая шахта ", Text.GOLD, Text.roman(m + 1)), lore), c -> {
            if (s.say(g.mine(s.g))) p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.8f);
        });
        int b = s.g.bow;
        List<Component> bow = new ArrayList<>();
        bow.add(Text.line(Text.GRAY, "Урон ", Text.WHITE, Text.dec(Rules.BOW[b]), Text.GRAY, ", выстрел раз в секунду"));
        bow.add(Text.of("Стреляй по мобам на своей дороге сам", Text.GRAY));
        bow.add(Component.empty());
        if (b < Rules.BOW.length - 1) {
            bow.add(Text.line(Text.GRAY, "Следующий: урон ", Text.WHITE, Text.dec(Rules.BOW[b + 1]), Text.GRAY, " за ", Text.GOLD, Text.num(Rules.BOW_COST[b + 1]) + " монет"));
            bow.add(need(s.g.coins >= Rules.BOW_COST[b + 1], "ЛКМ: улучшить", Rules.BOW_COST[b + 1] - s.g.coins, "монет"));
        } else bow.add(Text.of("Лучше лука не бывает", Text.GOLD));
        put(15, Items.of(Material.BOW, b + 1, false, Text.line(Text.WHITE, "Лук ", Text.GOLD, Text.roman(b + 1)), bow), c -> {
            if (s.say(g.bow(s.g))) {
                p.playSound(p, Sound.ENTITY_ARROW_HIT_PLAYER, 0.6f, 1f);
                s.match.hotbar(s);
            }
        });
        int[] at = {28, 29, 30, 31, 33, 34};
        for (int i = 0; i < Potion.values().length; i++) {
            Potion k = Potion.values()[i];
            boolean has = s.g.has(k), picked = s.potion == k;
            List<Component> l = new ArrayList<>(Items.wrap(k.text, Text.GRAY));
            l.add(Text.line(Text.GRAY, "Кидать на ", Text.WHITE, k.defence ? "свою дорогу" : "дорогу врага", Text.GRAY, ", " + Text.dec(k.lasts) + " с"));
            l.add(Component.empty());
            if (has) {
                l.add(Text.line(Text.GRAY, "Один бросок ", Text.GOLD, Text.num(k.cost) + " монет"));
                l.add(Text.of(picked ? "Лежит в руке" : "ЛКМ: взять в руку", picked ? Text.GOLD : Text.GOOD));
            } else {
                l.add(Text.line(Text.GRAY, "Рецепт ", Text.EXP, Text.num(k.exp) + " опыта", Text.GRAY, ", бросок ", Text.GOLD, Text.num(k.cost) + " монет"));
                l.add(need(s.g.exp >= k.exp, "ЛКМ: открыть рецепт", k.exp - s.g.exp, "опыта"));
            }
            put(at[i], Items.of(has ? icon(k) : Material.GLASS_BOTTLE, 1, picked, Text.line(has ? Text.WHITE : Text.GRAY, "Зелье: " + k.title), l), c -> {
                if (!s.g.has(k)) {
                    if (!s.say(g.unlock(s.g, k))) return;
                    p.playSound(p, Sound.BLOCK_BREWING_STAND_BREW, 1f, 1.2f);
                }
                s.potion = k;
                s.match.hotbar(s);
                ok();
            });
        }
    }
}
