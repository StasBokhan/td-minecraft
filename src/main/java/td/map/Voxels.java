package td.map;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Куб блоков в памяти. Карта и башни сначала собираются здесь, а потом переносятся в мир.
 * Блоки записаны строками, как в команде /setblock: "minecraft:" в начале можно не писать.
 */
public final class Voxels implements Brush {
    public final int x0, y0, z0, w, h, d;
    private final short[] data;
    private final List<String> palette = new ArrayList<>();
    private final Map<String, Short> index = new HashMap<>();

    public Voxels(int x0, int y0, int z0, int w, int h, int d) {
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        this.w = w;
        this.h = h;
        this.d = d;
        data = new short[w * h * d];
        palette.add("air");
        index.put("air", (short) 0);
    }

    public boolean inside(int x, int y, int z) {
        return x >= x0 && y >= y0 && z >= z0 && x < x0 + w && y < y0 + h && z < z0 + d;
    }

    private int at(int x, int y, int z) {
        return ((y - y0) * d + (z - z0)) * w + (x - x0);
    }

    @Override
    public void set(int x, int y, int z, String block) {
        if (!inside(x, y, z)) return;
        data[at(x, y, z)] = index.computeIfAbsent(block, k -> {
            palette.add(k);
            return (short) (palette.size() - 1);
        });
    }

    @Override
    public String get(int x, int y, int z) {
        return inside(x, y, z) ? palette.get(data[at(x, y, z)]) : "air";
    }

    /** Номер блока в палитре, 0 = воздух. */
    public int id(int x, int y, int z) {
        return data[at(x, y, z)];
    }

    public List<String> palette() {
        return palette;
    }

    /** Самый высокий непустой блок столбца, или y0 - 1. */
    public int top(int x, int z) {
        for (int y = y0 + h - 1; y >= y0; y--) if (inside(x, y, z) && data[at(x, y, z)] != 0) return y;
        return y0 - 1;
    }

    /** Соединяет заборы, стены, решётки и стеклянные панели с соседями: сам Minecraft сделал бы это при постройке руками. */
    public void connect() {
        for (int y = y0; y < y0 + h; y++) for (int z = z0; z < z0 + d; z++) for (int x = x0; x < x0 + w; x++) {
            int i = data[at(x, y, z)];
            if (i == 0) continue;
            String b = palette.get(i), name = Blocks.name(b);
            boolean wall = name.endsWith("_wall") && !name.contains("wall_"), fence = name.endsWith("_fence"), pane = name.endsWith("_pane") || name.endsWith("iron_bars") || name.endsWith("copper_bars");
            if (!wall && !fence && !pane) continue;
            boolean n = joins(x, y, z - 1, wall, fence, pane), s = joins(x, y, z + 1, wall, fence, pane);
            boolean west = joins(x - 1, y, z, wall, fence, pane), east = joins(x + 1, y, z, wall, fence, pane);
            if (wall) {
                boolean straight = n && s && !west && !east || west && east && !n && !s, above = !Blocks.name(get(x, y + 1, z)).equals("air");
                String on = "low";
                set(x, y, z, name + "[east=" + (east ? on : "none") + ",north=" + (n ? on : "none") + ",south=" + (s ? on : "none") + ",west=" + (west ? on : "none") + ",up=" + (!straight || above) + "]");
            } else set(x, y, z, name + "[east=" + east + ",north=" + n + ",south=" + s + ",west=" + west + "]");
        }
    }

    private boolean joins(int x, int y, int z, boolean wall, boolean fence, boolean pane) {
        String n = Blocks.name(get(x, y, z));
        if (n.endsWith("_fence")) return fence;
        if (n.endsWith("_wall") && !n.contains("wall_")) return wall || pane;
        if (n.endsWith("_pane") || n.endsWith("iron_bars")) return pane || wall;
        if (n.endsWith("_fence_gate")) return wall || fence;
        return Blocks.solid(n);
    }
}
