package td;

import java.nio.file.Path;
import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.plugin.java.JavaPlugin;

public final class TdPlugin extends JavaPlugin implements Listener {
    private World world;

    @Override
    public void onEnable() {
        Path level = getServer().getLevelDirectory();
        getLogger().info("Папка мира: " + level);
        world = new WorldCreator(new NamespacedKey("td", "valley")).generator(new ChunkGenerator() {
            @Override
            public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData data) {
                data.setRegion(0, 60, 0, 16, 64, 16, Material.GRASS_BLOCK);
            }
        }).generateStructures(false).createWorld();
        getLogger().info("Папка арены: " + world.getWorldPath());
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("TD READY");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        e.getPlayer().setGameMode(GameMode.ADVENTURE);
        Bukkit.getScheduler().runTask(this, () -> e.getPlayer().teleport(new Location(world, 8, 66, 8, 0, 10)));
    }
}
