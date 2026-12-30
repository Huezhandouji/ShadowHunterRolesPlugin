package com.shadowHunterRolesPlugin.roleComponent.custom.seek;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * 一个寻我只持有一条位移轨迹。起手立即给速度，客户端在两次服务端更新之间自然移动。
 * 路径方向固定，镜头始终由玩家控制。结束时仅在实测落点有偏差时校正一次。
 */
public final class SeekMotion {
    public enum Kind { DASH, LAUNCH, CHASE, THRUST }

    @FunctionalInterface
    public interface Arrival {
        void land(Player player, Location origin, Vector axis, double traveled);
    }

    private record Flight(Kind kind, Location origin, Vector axis, double distance, int ticks,
                          Arrival arrival, Runnable interrupted) {}

    private Flight flight;
    private int elapsed;
    private int sentTick;
    private Runnable pending;

    public boolean active() {
        return flight != null;
    }

    /** 连按仅保留最后一次输入。落地后重走原技能的冷却和使用条件。 */
    public void buffer(Runnable action) {
        if (active()) {
            pending = action;
        }
    }

    /** 水平朝向只取 yaw，抬头或俯视到极限也不会突然改为世界 +X。 */
    public static Vector facing(Player player) {
        double yaw = Math.toRadians(player.getLocation().getYaw());
        return new Vector(-Math.sin(yaw), 0d, Math.cos(yaw));
    }

    /** 速度由快到慢，首帧已出手，最后一帧收步。 */
    public static double progress(int elapsed, int duration) {
        if (duration <= 0) {
            return 1d;
        }
        double t = Math.clamp((double) elapsed / duration, 0d, 1d);
        return t + 0.4d * t * (1d - t);
    }

    static int duration(double distance, double requested, int ticks) {
        return Math.clamp((int) Math.ceil(ticks * distance / requested - 1e-7d), 1, ticks);
    }

    public void start(Player player, Kind kind, Vector axis, double requested, int ticks,
                      Arrival arrival, Runnable interrupted) {
        if (active()) {
            throw new IllegalStateException("Seek already moving");
        }
        Location origin = player.getLocation();
        Location safe = SeekVfx.dashDestination(origin, axis, requested);
        if (safe == null) {
            arrival.land(player, origin, axis, 0d);
            return;
        }
        double distance = origin.distance(safe);
        int duration = duration(distance, requested, ticks);
        flight = new Flight(kind, origin, axis.clone(), distance, duration, arrival, interrupted);
        elapsed = 0;
        push(player, origin);
    }

    private void push(Player player, Location here) {
        Flight f = flight;
        double previous = f.distance * progress(elapsed, f.ticks);
        double upcoming = f.distance * progress(elapsed + 1, f.ticks);
        double along = here.toVector().subtract(f.origin.toVector()).dot(f.axis);
        double step = Math.min(upcoming - previous, f.distance - along);
        // 只发本帧增量。客户端位置回报延迟时不能把差额累加到每一帧速度上。
        Location next = SeekVfx.dashDestination(here, f.axis, step);
        if (next == null) {
            finish(player, here);
            return;
        }
        if (f.kind == Kind.DASH) {
            SeekVfx.dashTriangleGates(here.getWorld(), f.origin, f.axis, previous, upcoming);
        }
        sentTick = Bukkit.getCurrentTick();
        player.setVelocity(next.toVector().subtract(here.toVector()));
        player.setFallDistance(0f);
    }

    public void update(Player player) {
        Flight f = flight;
        if (f == null) {
            return;
        }
        if (player == null || !player.isOnline() || player.isDead()
                || player.getWorld() != f.origin.getWorld()) {
            interrupt();
            return;
        }
        if (sentTick == Bukkit.getCurrentTick()) {
            return;
        }
        Location here = player.getLocation();
        Vector delta = here.toVector().subtract(f.origin.toVector());
        double along = delta.dot(f.axis);
        double sideways = delta.getX() * f.axis.getZ() - delta.getZ() * f.axis.getX();
        // 外部传送、被抛飞等情况下不把人拉回旧轨迹，也不在新位置补一次范围伤害。
        if (Math.abs(delta.getY()) > 1.25d || Math.abs(sideways) > 1.5d || along < -1.5d
                || along > f.distance * progress(elapsed + 1, f.ticks) + 1.5d) {
            interrupt();
            return;
        }
        elapsed++;
        if (f.kind == Kind.DASH && elapsed == 1) {
            SeekVfx.goldenRayVolley(here.getWorld(), f.origin, f.axis, 1, 2);
        }
        if (f.kind == Kind.LAUNCH && elapsed == 1) {
            SeekVfx.windupTriangles(here.getWorld(), here, f.axis, 1);
        }
        SeekVfx.speedStreaks(here.getWorld(), here, f.axis);
        if (elapsed >= f.ticks || along >= f.distance - 0.04d) {
            finish(player, here);
        } else {
            push(player, here);
        }
    }

    private void finish(Player player, Location here) {
        Flight f = flight;
        // 收步前再检查一次，途中新增的方块也会截停冲刺。
        Location target = SeekVfx.dashDestination(f.origin, f.axis, f.distance);
        if (target == null) {
            target = f.origin.clone();
        }
        player.setVelocity(new Vector());
        if (here.distanceSquared(target) > 0.12d * 0.12d) {
            if (!SeekVfx.clearCorrection(here, target)) {
                interrupt();
                return;
            }
            target.setYaw(here.getYaw());
            target.setPitch(here.getPitch());
            if (!player.teleport(target) || player.getWorld() != target.getWorld()
                    || player.getLocation().distanceSquared(target) > 0.25d) {
                interrupt();
                return;
            }
        }
        player.setFallDistance(0f);
        double traveled = player.getLocation().toVector().subtract(f.origin.toVector()).dot(f.axis);
        Runnable next = pending;
        pending = null;
        flight = null;
        f.arrival.land(player, f.origin, f.axis, Math.clamp(traveled, 0d, f.distance));
        if (next != null && !active() && player.isOnline() && !player.isDead()
                && player.getWorld() == f.origin.getWorld()) {
            next.run();
        }
    }

    private void interrupt() {
        Flight f = flight;
        flight = null;
        pending = null;
        if (f != null && f.interrupted != null) {
            f.interrupted.run();
        }
    }

    /** 角色卸载时停止自身的冲刺，不触发落地、排队动作或额外冷却。 */
    public void clear(Player player) {
        if (flight != null && player != null && player.isOnline() && !player.isDead()
                && player.getWorld() == flight.origin.getWorld()) {
            player.setVelocity(new Vector());
        }
        flight = null;
        pending = null;
    }
}
