package td;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import td.map.Valley;
import td.view.ArenaWorld;

public final class TdPlugin extends JavaPlugin implements Listener {
    private World world;

    @Override
    public void onEnable() {
        try {
            long t = System.nanoTime();
            world = ArenaWorld.create(Valley.build());
            getLogger().info("Карта построена за " + (System.nanoTime() - t) / 1_000_000 + " мс");
        } catch (Exception e) {
            getLogger().log(java.util.logging.Level.SEVERE, "Карта не построилась", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(this, this);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (Boolean.getBoolean("td.test")) e.getPlayer().setOp(true);
        e.getPlayer().setGameMode(GameMode.CREATIVE);
        Bukkit.getScheduler().runTask(this, () -> {
            e.getPlayer().teleport(new Location(world, Valley.AXIS, Valley.GROUND + 2, 29, 180, 0));
            e.getPlayer().setFlying(true);
        });
    }
}
