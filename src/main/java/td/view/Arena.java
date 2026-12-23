package td.view;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import td.core.Track;
import td.map.Valley;

/** Переводит координаты правил (сколько блоков по дороге, номер клетки) в точки мира. */
public final class Arena {
    public final World world;
    public final Valley map;
    public final Track track;

    public Arena(World world, Valley map) {
        this.world = world;
        this.map = map;
        this.track = map.track;
    }

    /** Точка дороги: s блоков от портала, side поперёк, up над землёй. Поворот смотрит вперёд по дороге. */
    public Location road(int team, double s, double side, double up) {
        double[] p;
        if (s < 2) {
            double[] q = track.at(s);
            p = new double[] {q[0] - q[3] * side, q[1] + q[2] * side, q[2], q[3]};
        } else p = track.smooth(s, side);
        double dx = team == 0 ? p[2] : -p[2];
        return new Location(world, Valley.worldX(team, p[0]), Valley.GROUND + 1 + up, p[1], (float) Math.toDegrees(Math.atan2(-dx, p[3])), 0);
    }

    /** Середина клетки на уровне земли. */
    public Location spot(int team, int spot) {
        Track.Spot s = track.spots.get(spot);
        return new Location(world, Valley.worldX(team, s.cx()), Valley.GROUND + 1, s.cy());
    }

    /** Угловой блок клетки, от него строится башня. */
    public Block corner(int team, int spot) {
        int[] c = Valley.corner(team, track.spots.get(spot));
        return world.getBlockAt(c[0], Valley.GROUND + 1, c[1]);
    }

    /** Чья это половина карты: 0 синие, 1 красные. */
    public static int side(Location l) {
        return l.getX() < Valley.AXIS ? 0 : 1;
    }

    /** Клетка, на которую смотрит игрок: сама земля или башня на ней. {команда, клетка} или null. */
    public int[] target(Player p, double reach) {
        RayTraceResult r = p.rayTraceBlocks(reach);
        if (r == null || r.getHitBlock() == null) return null;
        // точка чуть внутри блока, в который упёрся взгляд
        Vector in = r.getHitPosition().add(p.getEyeLocation().getDirection().multiply(0.05));
        return spotAt((int) Math.floor(in.getX()), (int) Math.floor(in.getZ()));
    }

    public int[] spotAt(int x, int z) {
        int team = x < Valley.AXIS ? 0 : 1, i = map.spotAt(team, x, z);
        return i < 0 ? null : new int[] {team, i};
    }

    /** Место на дороге, куда смотрит игрок: {команда, s} или null, если дорога далеко. */
    public double[] roadTarget(Player p, double reach) {
        RayTraceResult r = p.rayTraceBlocks(reach);
        if (r == null) return null;
        Vector v = r.getHitPosition();
        int team = v.getX() < Valley.AXIS ? 0 : 1;
        double[] n = track.nearest(Valley.worldX(team, v.getX()), v.getZ());
        return n[1] > 5 ? null : new double[] {team, n[0]};
    }

    /** Где стоит игрок в начале матча: на смотровой площадке своего замка. */
    public Location lookout(int team) {
        Location l = new Location(world, Valley.worldX(team, 42 + spread(1.5)), Valley.GROUND + 25, 27 + spread(1.5));
        l.setDirection(new Vector(team == 0 ? -1 : 1, -0.75, -0.62));
        return l;
    }

    /** Мост между замками: здесь ждут начала. */
    public Location bridge() {
        return new Location(world, Valley.AXIS + spread(1.4), Valley.GROUND + 2, 29 + spread(1.2), 180, -4);
    }

    /** Небольшой сдвиг, чтобы люди не стояли друг в друге. */
    private static double spread(double r) {
        return (Math.random() - 0.5) * 2 * r;
    }
}
