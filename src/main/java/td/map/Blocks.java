package td.map;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/** Мелочи про блоки, записанные строками вида "oak_stairs[facing=east]". */
public final class Blocks {
    private Blocks() {}

    private static final Map<String, String> MIRROR = new ConcurrentHashMap<>();
    private static final Set<String> THIN = Set.of("air", "water", "lava", "lantern", "soul_lantern", "torch", "ladder", "cobweb", "beacon", "lightning_rod", "end_rod", "campfire", "hopper", "anvil",
        "short_grass", "tall_grass", "fern", "large_fern", "poppy", "dandelion", "cornflower", "azure_bluet", "oxeye_daisy", "allium", "blue_orchid", "bush", "firefly_bush", "leaf_litter", "wildflowers",
        "pink_petals", "lily_pad", "sugar_cane", "seagrass", "vine", "glow_lichen", "azalea", "flowering_azalea", "sweet_berry_bush", "lily_of_the_valley", "snow", "iron_chain", "chain", "nether_portal", "brewing_stand", "cauldron", "conduit", "decorated_pot", "flower_pot", "kelp", "kelp_plant", "bell", "grindstone", "lectern", "rail");

    public static String name(String block) {
        int i = block.indexOf('[');
        return i < 0 ? block : block.substring(0, i);
    }

    /** Полный ли это блок: к нему цепляются заборы и стены. */
    public static boolean solid(String name) {
        if (THIN.contains(name)) return false;
        for (String s : new String[] {"_slab", "_stairs", "_carpet", "_banner", "_button", "_pressure_plate", "_trapdoor", "_door", "_leaves", "_candle", "_head", "_skull", "_sign", "_tulip", "_sapling", "_roots", "_cluster", "_bud", "_lantern", "_chain", "_torch", "_shelf", "potted_"}) if (name.contains(s)) return false;
        return true;
    }

    private static TreeMap<String, String> props(String block) {
        TreeMap<String, String> m = new TreeMap<>();
        int i = block.indexOf('[');
        if (i < 0) return m;
        for (String p : block.substring(i + 1, block.length() - 1).split(",")) {
            int e = p.indexOf('=');
            m.put(p.substring(0, e), p.substring(e + 1));
        }
        return m;
    }

    private static String join(String name, TreeMap<String, String> m) {
        if (m.isEmpty()) return name;
        StringBuilder b = new StringBuilder(name).append('[');
        m.forEach((k, v) -> b.append(k).append('=').append(v).append(','));
        b.setCharAt(b.length() - 1, ']');
        return b.toString();
    }

    /** Отражение по оси X: восток меняется с западом, левое с правым. */
    public static String mirror(String block) {
        if (block.indexOf('[') < 0) return block;
        return MIRROR.computeIfAbsent(block, k -> {
            TreeMap<String, String> m = props(k);
            m.computeIfPresent("facing", (a, v) -> v.equals("east") ? "west" : v.equals("west") ? "east" : v);
            m.computeIfPresent("hinge", (a, v) -> v.equals("left") ? "right" : "left");
            m.computeIfPresent("shape", (a, v) -> v.contains("left") ? v.replace("left", "right") : v.replace("right", "left"));
            m.computeIfPresent("rotation", (a, v) -> Integer.toString((16 - Integer.parseInt(v)) % 16));
            String e = m.get("east"), w = m.get("west");
            if (e != null || w != null) {
                if (w != null) m.put("east", w);
                if (e != null) m.put("west", e);
            }
            return join(name(k), m);
        });
    }

    /** Поворот на 90° по часовой стрелке, если смотреть сверху: север становится востоком. */
    public static String turn(String block) {
        if (block.indexOf('[') < 0) return block;
        TreeMap<String, String> m = props(block);
        m.computeIfPresent("facing", (a, v) -> switch (v) {
            case "north" -> "east";
            case "east" -> "south";
            case "south" -> "west";
            case "west" -> "north";
            default -> v;
        });
        m.computeIfPresent("axis", (a, v) -> v.equals("x") ? "z" : v.equals("z") ? "x" : v);
        m.computeIfPresent("rotation", (a, v) -> Integer.toString((Integer.parseInt(v) + 4) % 16));
        String n = m.get("north"), e = m.get("east"), s = m.get("south"), w = m.get("west");
        if (n != null) m.put("east", n);
        if (e != null) m.put("south", e);
        if (s != null) m.put("west", s);
        if (w != null) m.put("north", w);
        return join(name(block), m);
    }
}
