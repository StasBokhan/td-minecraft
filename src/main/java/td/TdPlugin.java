package td;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import td.core.Tower;
import td.map.Islands;
import td.map.Realm;
import td.map.TowerModel;
import td.play.Commands;
import td.play.Events;
import td.play.Lobby;
import td.view.Arena;
import td.view.ArenaWorld;

/** Точка входа: строит карту и включает игру. */
public final class TdPlugin extends JavaPlugin {
    /** Карты в порядке меню. */
    private static final List<Supplier<Realm>> MAPS = List.of(Islands::build);

    private Lobby lobby;

    @Override
    public void onEnable() {
        try {
            long t = System.nanoTime();
            List<CompletableFuture<Realm>> build = new ArrayList<>();
            for (Supplier<Realm> r : MAPS) build.add(CompletableFuture.supplyAsync(r));
            ArenaWorld.sweep();
            List<Arena> arenas = new ArrayList<>();
            for (CompletableFuture<Realm> r : build) {
                Realm map = r.join();
                arenas.add(new Arena(ArenaWorld.create(map), map));
            }
            lobby = new Lobby(this, arenas);
            int models = check();
            getLogger().info("Карт построено: " + arenas.size() + " за " + (System.nanoTime() - t) / 1_000_000 + " мс, башен проверено: " + models);
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Игра не запустилась", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(new Events(this, lobby), this);
        registerCommand("td", "Меню игры", new Commands(lobby));
        Bukkit.getScheduler().runTaskTimer(this, lobby::tick, 1, 1);
    }

    @Override
    public void onDisable() {
        if (lobby != null) lobby.stop();
    }

    /** Проверяет, что все блоки башен есть в этой версии Minecraft. Иначе лучше узнать об этом сразу, а не посреди матча. */
    private int check() {
        int n = 0;
        for (Tower k : Tower.values()) for (int path = k.path == null ? 0 : 1; path <= (k.path == null ? 0 : 2); path++) for (int lv = 1; lv <= k.maxLevel(); lv++) {
            TowerModel m = TowerModel.of(k, lv, lv > k.base.length ? path : 0, "red");
            for (String b : m.stamp.v.palette()) Bukkit.createBlockData("minecraft:" + b);
            for (TowerModel.Part p : m.parts) Bukkit.createBlockData("minecraft:" + p.block());
            n++;
        }
        return n;
    }
}
