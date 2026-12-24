package td.ui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import td.core.Lv;
import td.core.Rules;
import td.core.Skill;
import td.core.Tower;
import td.view.Text;

/** Строки вида «Скорость атаки: раз в 1,5 с (-0,5)»: что есть у уровня и насколько он лучше прежнего. */
final class Stats {
    private Stats() {}

    /** Узел дерева прокачки: построен, можно взять, рано, закрыт другой веткой. */
    enum Node {
        HAVE(Material.LIME_STAINED_GLASS_PANE), NEXT(Material.ORANGE_STAINED_GLASS_PANE), LATER(Material.RED_STAINED_GLASS_PANE), CLOSED(Material.BLACK_STAINED_GLASS_PANE);

        final Material pane;

        Node(Material pane) {
            this.pane = pane;
        }
    }

    /** was: сколько было, NaN: сравнивать не с чем. less: меньше значит лучше. */
    static Component row(String what, String before, double now, String after, double was, boolean less) {
        double d = Math.round((now - was) * 100) / 100.0;
        Component c = Text.line(Text.GRAY, what + ": " + before, Text.WHITE, Text.dec(now), Text.GRAY, after);
        return Double.isNaN(d) || d == 0 ? c : c.append(Text.of(" (" + (d > 0 ? "+" : "-") + Text.dec(Math.abs(d)) + ")", d > 0 != less ? Text.GOOD : Text.BAD));
    }

    /** Урон в секунду вместе с огнём и ядом, пока есть кого бить. */
    static double dps(Tower k, Lv c) {
        double hit = c.dmg / c.period;
        return switch (k) {
            case ARCHER -> hit + (c.fire > 0 ? Rules.ARROW_FIRE * Math.min(1, Rules.ARROW_FIRE_LASTS / c.period) : 0);
            case MAGE -> hit + c.fire * Math.min(1, c.lasts / c.period) + (c.balls ? 10 / c.period : 0);
            case POISON -> hit + c.poison * Math.min(1, c.lasts / c.period);
            case LEECH -> hit + c.beam / c.period;
            default -> hit;
        };
    }

    /** Характеристики уровня башни. was: уровень, с которым сравнить, или null. */
    static List<Component> tower(Tower k, Lv c, Lv was) {
        double no = Double.NaN;
        List<Component> l = new ArrayList<>();
        l.add(Text.of(c.text, Text.WHITE));
        if (c.dmg > 0) {
            l.add(row("Урон", "", c.dmg, "", was == null ? no : was.dmg, false));
            l.add(row("Скорость атаки", "раз в ", c.period, " с", was == null ? no : was.period, true));
            l.add(row("Урон в секунду", "", dps(k, c), "", was == null ? no : dps(k, was), false));
        }
        if (c.stun > 0) l.add(row("Оглушение", "", c.stun, " с", was == null ? no : was.stun, false));
        if (c.lasts > 0 && c.lasts < 1000) l.add(row(c.poison > 0 ? "Яд держится" : "Горение", "", c.lasts, " с", was == null || was.lasts == 0 ? no : was.lasts, false));
        l.add(row("Радиус", "", c.range, " блоков", was == null ? no : was.range, false));
        return l;
    }

    /** Меч или лук: урон, скорость, урон в секунду. */
    static List<Component> weapon(double[] dmg, int i, double period) {
        List<Component> l = new ArrayList<>();
        l.add(row("Урон", "", dmg[i], "", i == 0 ? Double.NaN : dmg[i - 1], false));
        l.add(row("Скорость атаки", "раз в ", period, " с", Double.NaN, true));
        l.add(row("Урон в секунду", "", dmg[i] / period, "", i == 0 ? Double.NaN : dmg[i - 1] / period, false));
        return l;
    }

    /** Способность на уровне оружия i (с нуля). */
    static List<Component> skill(Skill k, int i) {
        List<Component> l = new ArrayList<>(Items.wrap(k.text + ".", Text.WHITE));
        l.add(Text.line(Text.GRAY, "Заряд: ", Text.WHITE, Text.plural(k.hits, "попадание", "попадания", "попаданий")));
        String many = " (по уровням " + Text.dec(k.power[0]) + ", " + Text.dec(k.power[1]) + ", " + Text.dec(k.power[2]) + ")";
        l.add(Text.line(Text.GRAY, k == Skill.FLAME || k == Skill.SPIKES ? "Урон в секунду: " : k == Skill.SHULKER ? "Урон снаряда: " : k == Skill.GATLING ? "Урон стрелы: " : "Урон: ", Text.WHITE, Text.dec(k.power[i]), Text.GRAY, many));
        if (k == Skill.SHULKER) l.add(Text.line(Text.GRAY, "Снарядов: ", Text.WHITE, String.valueOf(Skill.bullets(i))));
        else if (k.radius[i] > 0) l.add(Text.line(Text.GRAY, "Радиус: ", Text.WHITE, Text.dec(k.radius[i]) + " блоков"));
        if (k.lasts[i] > 0) l.add(Text.line(Text.GRAY, "Длится: ", Text.WHITE, Text.dec(k.lasts[i]) + " с"));
        return l;
    }

    static Material icon(Skill k) {
        return switch (k) {
            case FROST -> Material.PACKED_ICE;
            case FLAME -> Material.BLAZE_POWDER;
            case QUAKE -> Material.ANVIL;
            case SPIKES -> Material.POINTED_DRIPSTONE;
            case GATLING -> Material.SPECTRAL_ARROW;
            case BAZOOKA -> Material.FIRE_CHARGE;
            case SHULKER -> Material.SHULKER_SHELL;
            case SNIPER -> Material.SPYGLASS;
        };
    }

    /** Значок ветки башни. */
    static Material branch(Tower k, int path) {
        boolean a = path == 1;
        return switch (k) {
            case ARCHER -> a ? Material.ARROW : Material.FLINT_AND_STEEL;
            case ARTILLERY -> a ? Material.BELL : Material.TNT_MINECART;
            case POISON -> a ? Material.FERMENTED_SPIDER_EYE : Material.DRAGON_BREATH;
            case SORCERER -> a ? Material.GUNPOWDER : Material.BONE;
            case ZEUS -> a ? Material.TRIDENT : Material.LIGHTNING_ROD;
            case NECRO -> a ? Material.SHULKER_SHELL : Material.SNOWBALL;
            case TURRET -> a ? Material.CROSSBOW : Material.SLIME_BALL;
            default -> Material.NAME_TAG;
        };
    }
}
