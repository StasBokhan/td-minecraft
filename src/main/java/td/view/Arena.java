package td.view;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import td.core.Track;
import td.map.Islands;

/** Переводит координаты правил (сколько блоков по дороге, номер клетки) в точки мира. */
public final class Arena {
    public final World world;
    public final Islands map;
    public final Track track;

    public Arena(World world, Islands map) {
        this.world = world;
        this.map = map;
        this.track = map.track;
    }

    /** Точка дороги: s блоков от портала, side поперёк, up над землёй. Поворот смотрит вперёд по дороге. */
    public Location road(int team, double s, double side, double up) {
        double[] p = track.smooth(s, side);
        double dx = team == 0 ? p[2] : -p[2];
        return new Location(world, map.worldX(team, p[0]), Islands.roadY(s) + 1 + up, p[1], (float) Math.toDegrees(Math.atan2(-dx, p[3])), 0);
    }

    /** Середина клетки на уровне земли. */
    public Location spot(int team, int spot) {
        Track.Spot s = track.spots.get(spot);
        return new Location(world, map.worldX(team, s.cx()), map.spotY(spot) + 1, s.cy());
    }

    /** Угловой блок клетки, от него строится башня. */
    public Block corner(int team, int spot) {
        int[] c = map.corner(team, track.spots.get(spot));
        return world.getBlockAt(c[0], map.spotY(spot) + 1, c[1]);
    }

    /** Чья это половина карты: 0 синие, 1 красные. */
    public static int side(double x) {
        return x < Islands.AXIS ? 0 : 1;
    }

    /** Клетка, на которую смотрит игрок: сама земля или башня на ней. {команда, клетка} или null. */
    public int[] target(Player p, double reach) {
        RayTraceResult r = p.rayTraceBlocks(reach);
        if (r == null || r.getHitBlock() == null) return null;
        // точка чуть внутри блока, в который упёрся взгляд
        Vector in = r.getHitPosition().add(p.getEyeLocation().getDirection().multiply(0.05));
        int x = (int) Math.floor(in.getX()), z = (int) Math.floor(in.getZ()), team = side(in.getX()), i = map.spotAt(team, x, z);
        return i < 0 ? null : new int[] {team, i};
    }

    /** Место на дороге, куда смотрит игрок: {команда, s} или null, если дорога далеко. */
    public double[] roadTarget(Player p, double reach) {
        RayTraceResult r = p.rayTraceBlocks(reach);
        if (r == null) return null;
        Vector v = r.getHitPosition();
        int team = side(v.getX());
        double[] n = track.nearest(map.worldX(team, v.getX()), v.getZ());
        return n[1] > 6 ? null : new double[] {team, n[0]};
    }

    /** Где игрок оказывается в начале матча: над воротами своего замка, вся дорога как на ладони. */
    public Location lookout(int team) {
        Location l = new Location(world, map.worldX(team, Islands.GATE - 2 + spread(2)), Islands.YARD + 27, Islands.LOBBY_Z - 4 + spread(2));
        l.setDirection(new Vector(team == 0 ? -1 : 1, -0.62, -0.95));
        return l;
    }

    /** Площадка между замками: здесь ждут начала и смотрят на мировое древо. */
    public Location bridge() {
        return new Location(world, Islands.AXIS + spread(2.5), Islands.LOBBY_Y + 1, Islands.LOBBY_Z + 3 + spread(2), 180, -6);
    }

    /** Небольшой сдвиг, чтобы люди не стояли друг в друге. */
    private static double spread(double r) {
        return (Math.random() - 0.5) * 2 * r;
    }
}
