package td.view;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import td.map.Valley;
import td.map.Voxels;

/** Мир арены. Каждый запуск сервера строится заново из кода, поэтому сломать его нельзя. */
public final class ArenaWorld {
    private ArenaWorld() {}

    public static World create(Valley map) throws IOException {
        NamespacedKey key = new NamespacedKey("td", "arena");
        Path old = Bukkit.getServer().getLevelDirectory().resolve("dimensions").resolve("td").resolve("arena");
        if (Files.isDirectory(old)) wipe(old);
        World w = new WorldCreator(key).generator(new Painter(map.v)).generateStructures(false).createWorld();
        if (w == null) throw new IOException("Мир арены не создался");
        w.setAutoSave(false);
        w.setDifficulty(Difficulty.NORMAL);
        w.setGameRule(GameRules.ADVANCE_TIME, false);
        w.setGameRule(GameRules.ADVANCE_WEATHER, false);
        w.setGameRule(GameRules.SPAWN_MOBS, false);
        w.setGameRule(GameRules.SPAWN_MONSTERS, false);
        w.setGameRule(GameRules.MOB_GRIEFING, false);
        w.setGameRule(GameRules.MAX_ENTITY_CRAMMING, 0);
        w.setGameRule(GameRules.MOB_DROPS, false);
        w.setGameRule(GameRules.BLOCK_DROPS, false);
        w.setGameRule(GameRules.FALL_DAMAGE, false);
        w.setGameRule(GameRules.PVP, false);
        w.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        w.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        w.setGameRule(GameRules.ALLOW_ENTERING_NETHER_USING_PORTALS, false);
        w.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        w.setGameRule(GameRules.LOCATOR_BAR, false);
        w.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
        w.setGameRule(GameRules.KEEP_INVENTORY, true);
        w.setTime(5200);
        w.setStorm(false);
        return w;
    }

    /** Удаляет только папку мира, которую создал сам плагин в прошлый запуск. */
    private static void wipe(Path dir) throws IOException {
        Files.walkFileTree(dir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                Files.delete(f);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
                Files.delete(d);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Переносит куб блоков в чанки. */
    private static final class Painter extends ChunkGenerator {
        private final Voxels v;
        private final BlockData[] data;

        Painter(Voxels v) {
            this.v = v;
            data = v.palette().stream().map(b -> Bukkit.createBlockData("minecraft:" + b)).toArray(BlockData[]::new);
        }

        @Override
        public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData chunk) {
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                int wx = cx * 16 + x, wz = cz * 16 + z;
                if (!v.inside(wx, v.y0, wz)) continue;
                for (int y = v.y0; y < v.y0 + v.h; y++) {
                    int id = v.id(wx, y, wz);
                    if (id != 0) chunk.setBlock(x, y, z, data[id]);
                }
            }
        }

        @Override
        public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
            return new BiomeProvider() {
                @Override
                public Biome getBiome(WorldInfo w, int x, int y, int z) {
                    return x > -12 && x < Valley.AXIS * 2 + 12 && z > -30 && z < 100 ? Biome.CHERRY_GROVE : Biome.MEADOW;
                }

                @Override
                public List<Biome> getBiomes(WorldInfo w) {
                    return List.of(Biome.CHERRY_GROVE, Biome.MEADOW);
                }
            };
        }

        @Override
        public Location getFixedSpawnLocation(World world, Random random) {
            return new Location(world, Valley.AXIS, Valley.GROUND + 2, 29, 180, 0);
        }
    }
}
