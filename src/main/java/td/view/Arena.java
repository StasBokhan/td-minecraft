package td.view;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import td.core.Track;
import td.map.Realm;

/** Переводит координаты правил (сколько блоков по дороге, номер клетки) в точки мира. */
public final class Arena {
    public final World world;
    public final Realm map;
    public final Track track;

    public Arena(World world, Realm map) {
        this.world = world;
        this.map = map;
        this.track = map.track;
    }

    /** Точка дороги: s блоков от портала, side поперёк, up над землёй. Поворот смотрит вперёд по дороге. */
    public Location road(int team, double s, double side, double up) {
        double[] p = track.smooth(s, side);
        double dx = team == 0 ? p[2] : -p[2];
        return new Location(world, map.worldX(team, p[0]), map.roadY(s) + 1 + up, p[1], (float) Math.toDegrees(Math.atan2(-dx, p[3])), 0);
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

    /** Клетка, на которую смотрит игрок: сама земля или башня на ней. {команда, клетка} или null. */
    public int[] target(Player p, double reach) {
        RayTraceResult r = p.rayTraceBlocks(reach);
        if (r == null || r.getHitBlock() == null) return null;
        // точка чуть внутри блока, в который упёрся взгляд
        Vector in = r.getHitPosition().add(p.getEyeLocation().getDirection().multiply(0.05));
        int x = (int) Math.floor(in.getX()), z = (int) Math.floor(in.getZ()), team = map.side(in.getX()), i = map.spotAt(team, x, z);
        return i < 0 ? null : new int[] {team, i};
    }

    /** Место на дороге, куда смотрит игрок: {команда, s} или null, если дорога далеко. */
    public double[] roadTarget(Player p, double reach) {
        RayTraceResult r = p.rayTraceBlocks(reach);
        if (r == null) return null;
        Vector v = r.getHitPosition();
        int team = map.side(v.getX());
        double[] n = track.nearest(map.worldX(team, v.getX()), v.getZ());
        return n[1] > 6 ? null : new double[] {team, n[0]};
    }

    /** Где игрок оказывается в начале матча: над воротами своего замка, вся дорога как на ладони. */
    public Location lookout(int team) {
        Realm.Point p = map.look;
        return new Location(world, map.worldX(team, p.x() + spread(2)), p.y(), p.z() + spread(2), (float) (team == 0 ? p.yaw() : -p.yaw()), (float) p.pitch());
    }

    /** Площадка, где ждут начала матча. */
    public Location rest() {
        Realm.Point p = map.rest;
        return new Location(world, p.x() + spread(2.2), p.y(), p.z() + spread(1.8), (float) p.yaw(), (float) p.pitch());
    }

    /** Точка на половине команды: x и поворот отражаются. */
    public Location of(int team, Realm.Point p) {
        return new Location(world, map.worldX(team, p.x()), p.y(), p.z(), (float) (team == 0 ? p.yaw() : -p.yaw()), (float) p.pitch());
    }

    /** Небольшой сдвиг, чтобы люди не стояли друг в друге. */
    private static double spread(double r) {
        return (Math.random() - 0.5) * 2 * r;
    }
}
