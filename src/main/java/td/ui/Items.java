package td.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import td.view.Text;

/** Предметы для меню и панели быстрого доступа. */
public final class Items {
    private Items() {}

    public static ItemStack of(Material m, Component name, Component... lore) {
        return of(m, 1, false, name, Arrays.asList(lore));
    }

    public static ItemStack of(Material m, int count, boolean glow, Component name, List<Component> lore) {
        ItemStack i = new ItemStack(m, Math.max(1, Math.min(m.getMaxStackSize() == 1 ? 1 : 64, count)));
        i.editMeta(e -> {
            e.displayName(name);
            e.lore(new ArrayList<>(lore));
            e.addItemFlags(ItemFlag.values());
            if (glow) e.setEnchantmentGlintOverride(true);
        });
        return i;
    }

    /** Книга, которая открывает справочник. */
    public static ItemStack guide() {
        return of(Material.BOOK, Text.of("Справочник", Text.GOLD), Text.of("ПКМ: башни, мобы, оружие, зелья, правила", Text.GRAY));
    }

    /** Фон меню: пустая панель без подсказки. */
    public static ItemStack pane(Material m) {
        ItemStack i = new ItemStack(m);
        i.editMeta(e -> {
            e.displayName(Component.empty());
            e.setHideTooltip(true);
        });
        return i;
    }

    /** Разбивает длинное описание на строки, чтобы подсказка не растягивалась на пол-экрана. */
    public static List<Component> wrap(String text, TextColor c) {
        List<Component> out = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        for (String w : text.split(" ")) {
            if (b.length() + w.length() > 38 && !b.isEmpty()) {
                out.add(Text.of(b.toString(), c));
                b.setLength(0);
            }
            if (!b.isEmpty()) b.append(' ');
            b.append(w);
        }
        if (!b.isEmpty()) out.add(Text.of(b.toString(), c));
        return out;
    }
}
