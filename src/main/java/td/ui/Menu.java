package td.ui;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** Меню в виде сундука. draw() раскладывает предметы, на каждый можно повесить действие. */
public abstract class Menu implements InventoryHolder {
    protected final Player p;
    private final Inventory inv;
    private final Map<Integer, Consumer<ClickType>> clicks = new HashMap<>();
    private final Map<Integer, ItemStack> next = new HashMap<>();
    private static final ItemStack BACK = Items.pane(Material.GRAY_STAINED_GLASS_PANE);

    protected Menu(Player p, int rows, Component title) {
        this.p = p;
        inv = Bukkit.createInventory(this, rows * 9, title);
    }

    protected abstract void draw();

    /** Меню устарело: матч кончился, башню снесли. Тогда оно закроется само. */
    public boolean stale() {
        return false;
    }

    protected void put(int slot, ItemStack item, Consumer<ClickType> click) {
        next.put(slot, item);
        if (click != null) clicks.put(slot, click);
    }

    protected void put(int slot, ItemStack item) {
        put(slot, item, null);
    }

    public final void open() {
        refresh();
        p.openInventory(inv);
        p.playSound(p, Sound.BLOCK_CHEST_OPEN, 0.3f, 1.5f);
    }

    /** Перерисовывает меню на месте. Одинаковые предметы не трогает, чтобы у игрока ничего не мигало. */
    public final void refresh() {
        clicks.clear();
        next.clear();
        draw();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack want = next.getOrDefault(i, BACK), have = inv.getItem(i);
            if (!want.equals(have)) inv.setItem(i, want);
        }
    }

    public final void click(int slot, ClickType type) {
        Consumer<ClickType> c = clicks.get(slot);
        if (c == null) return;
        c.accept(type);
        if (p.getOpenInventory().getTopInventory().getHolder(false) == this) refresh();
    }

    protected void ok() {
        p.playSound(p, Sound.UI_BUTTON_CLICK, 0.4f, 1.2f);
    }

    protected void no() {
        p.playSound(p, Sound.ENTITY_VILLAGER_NO, 0.5f, 1f);
    }

    @Override
    public final Inventory getInventory() {
        return inv;
    }
}
