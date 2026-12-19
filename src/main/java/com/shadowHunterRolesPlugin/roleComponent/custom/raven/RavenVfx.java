package com.shadowHunterRolesPlugin.roleComponent.custom.raven;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

/**
 * 「绯红渡鸦」的静态粒子特效工具，以绯红、铁灰与净白为主色。
 * <p>所有带数据参数的粒子（仅 {@link Particle#DUST}）均走末位 data 重载，且不使用 {@link Particle#FLASH}。
 */
public final class RavenVfx {

    private RavenVfx() {
    }

    // ===== 主题色 =====

    public static final Color CRIMSON = Color.fromRGB(198, 26, 46);

    public static final Color CRIMSON_LIGHT = Color.fromRGB(255, 92, 104);

    public static final Color LOCK_RED = Color.fromRGB(255, 36, 36);

    public static final Color RAVEN_DARK = Color.fromRGB(38, 38, 48);

    public static final Color STEEL = Color.fromRGB(176, 186, 198);

    public static final Color WHITE = Color.fromRGB(245, 245, 250);

    private static final float SIZE_MAIN = 1.05f;

    private static final float SIZE_FINE = 0.65f;

    // ===== 散华左轮 =====

    public static void ravenMuzzleFlash(World world, Location eye, Vector facing) {
        if (world == null || eye == null || facing == null) {
            return;
        }
        Location muzzle = eye.clone().add(facing.clone().normalize().multiply(1.1d));
        world.spawnParticle(Particle.EXPLOSION, muzzle, 1, 0d, 0d, 0d, 0d);
        dust(world, muzzle, 8, 0.12d, CRIMSON_LIGHT, SIZE_MAIN);
        dust(world, muzzle, 4, 0.18d, STEEL, SIZE_FINE);
    }

    public static void ravenBulletTrail(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        dust(world, at, 2, 0.05d, CRIMSON, SIZE_FINE);
        world.spawnParticle(Particle.SMOKE, at, 1, 0.03d, 0.03d, 0.03d, 0d);
    }

    public static void ravenBulletHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.CRIT, at, 12, 0.25d, 0.25d, 0.25d, 0.1d);
        world.spawnParticle(Particle.ENCHANTED_HIT, at, 8, 0.2d, 0.2d, 0.2d, 0.08d);
        dust(world, at, 10, 0.22d, CRIMSON, SIZE_MAIN);
        dust(world, at, 4, 0.1d, WHITE, SIZE_FINE);
    }

    public static void ravenBulletWall(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.SMOKE, at, 6, 0.12d, 0.12d, 0.12d, 0.02d);
        dust(world, at, 8, 0.16d, RAVEN_DARK, SIZE_FINE);
    }

    // ===== 换弹 =====

    public static void ravenReloadClip(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        dust(world, at, 6, 0.18d, WHITE, SIZE_FINE);
        dust(world, at, 4, 0.22d, STEEL, SIZE_FINE);
        world.spawnParticle(Particle.ENCHANT, at, 5, 0.25d, 0.25d, 0.25d, 0.35d);
    }

    public static void ravenReloadInterrupt(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.POOF, at, 6, 0.2d, 0.2d, 0.2d, 0.02d);
        dust(world, at, 6, 0.2d, RAVEN_DARK, SIZE_FINE);
    }

    public static void ravenFullReloadBurst(World world, Location bodyMid) {
        if (world == null || bodyMid == null) {
            return;
        }
        world.spawnParticle(Particle.ENCHANT, bodyMid, 24, 0.55d, 0.55d, 0.55d, 0.9d);
        ring(world, bodyMid.clone().subtract(0d, 0.4d, 0d), 0.85d, 16, WHITE, SIZE_FINE);
    }

    // ===== 浮空机动 =====

    public static void ravenHoverRing(World world, Location feet, double phase) {
        if (world == null || feet == null) {
            return;
        }
        Location base = feet.clone().add(0d, 0.12d, 0d);
        ringPhase(world, base, 0.95d, 20, phase, CRIMSON, SIZE_FINE);
        ringPhase(world, base.clone().add(0d, 0.28d, 0d), 0.62d, 14, -phase * 0.7d, STEEL, SIZE_FINE);
        world.spawnParticle(Particle.END_ROD, base, 1, 0.25d, 0.05d, 0.25d, 0.005d);
    }

    public static void ravenHoverEnterBurst(World world, Location feet) {
        if (world == null || feet == null) {
            return;
        }
        ring(world, feet.clone().add(0d, 0.15d, 0d), 1.5d, 28, CRIMSON_LIGHT, SIZE_MAIN);
        world.spawnParticle(Particle.GUST, feet, 1, 0d, 0.1d, 0d, 0d);
        dust(world, feet.clone().add(0d, 0.5d, 0d), 14, 0.5d, RAVEN_DARK, SIZE_FINE);
    }

    public static void ravenHoverExitBurst(World world, Location feet) {
        if (world == null || feet == null) {
            return;
        }
        world.spawnParticle(Particle.CLOUD, feet, 10, 0.4d, 0.1d, 0.4d, 0.02d);
        dust(world, feet, 10, 0.45d, RAVEN_DARK, SIZE_FINE);
    }

    // ===== 空中主动机动 =====

    public static void ravenAirDashTrail(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        line(world, from.clone().add(0d, 1d, 0d), to.clone().add(0d, 1d, 0d), 0.35d, CRIMSON, SIZE_MAIN, 2);
        line(world, from.clone().add(0d, 0.4d, 0d), to.clone().add(0d, 0.4d, 0d), 0.5d, STEEL, SIZE_FINE, 1);
    }

    public static void ravenQuickLoad(World world, Location bodyMid) {
        if (world == null || bodyMid == null) {
            return;
        }
        dust(world, bodyMid, 12, 0.35d, WHITE, SIZE_MAIN);
        world.spawnParticle(Particle.ENCHANTED_HIT, bodyMid, 8, 0.3d, 0.3d, 0.3d, 0.15d);
    }

    // ===== 锁定射击 =====

    public static void ravenLockCharge(World world, Location feet, double progress) {
        if (world == null || feet == null) {
            return;
        }
        double clamped = Math.max(0d, Math.min(1d, progress));
        double radius = 2.4d - 1.5d * clamped;
        Location base = feet.clone().add(0d, 0.15d, 0d);
        ring(world, base, radius, 24, LOCK_RED, SIZE_FINE);
        world.spawnParticle(Particle.SCULK_CHARGE_POP, feet.clone().add(0d, 1d, 0d), 1,
                0.3d, 0.3d, 0.3d, 0d);
    }

    public static void ravenLockMarker(World world, Location raven, Location target, double phase) {
        if (world == null || raven == null || target == null) {
            return;
        }
        Location mid = raven.clone().add(0d, 0.5d, 0d)
                .add(target.clone().add(0d, 1d, 0d)).multiply(0.5d);
        reticle(world, mid, 0.55d, phase);
    }

    public static void ravenLockConfirm(World world, Location target) {
        if (world == null || target == null) {
            return;
        }
        Location chest = target.clone().add(0d, 1d, 0d);
        ring(world, chest, 0.8d, 20, LOCK_RED, SIZE_MAIN);
        reticle(world, chest, 0.7d, 0d);
        world.spawnParticle(Particle.ENCHANTED_HIT, chest, 10, 0.25d, 0.25d, 0.25d, 0.1d);
    }

    public static void ravenLockBeam(World world, Location muzzle, Location targetChest) {
        if (world == null || muzzle == null || targetChest == null) {
            return;
        }
        line(world, muzzle, targetChest, 0.4d, CRIMSON_LIGHT, SIZE_FINE, 1);
    }

    // ===== 升空突袭 =====

    public static void ravenWindBombPath(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        spiral(world, from, to, 0.45d, 3, CRIMSON, SIZE_FINE);
        line(world, from, to, 0.4d, STEEL, SIZE_FINE, 1);
    }

    public static void ravenWindBombHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.GUST, at, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.CRIT, at, 10, 0.3d, 0.3d, 0.3d, 0.08d);
        dust(world, at, 10, 0.3d, CRIMSON_LIGHT, SIZE_MAIN);
    }

    // ===== 死亡之眼 =====

    public static void ravenDeathEyeJumpBurst(World world, Location feet) {
        if (world == null || feet == null) {
            return;
        }
        ring(world, feet.clone().add(0d, 0.1d, 0d), 1.0d, 20, RAVEN_DARK, SIZE_MAIN);
        world.spawnParticle(Particle.REVERSE_PORTAL, feet.clone().add(0d, 1d, 0d), 30,
                0.5d, 0.6d, 0.5d, 0.02d);
        world.spawnParticle(Particle.SCULK_SOUL, feet.clone().add(0d, 0.6d, 0d), 12,
                0.4d, 0.3d, 0.4d, 0.01d);
    }

    public static void ravenLifeSteal(World world, Location target, Location self) {
        if (world == null || target == null || self == null) {
            return;
        }
        Location chest = target.clone().add(0d, 1d, 0d);
        dust(world, chest, 8, 0.25d, WHITE, SIZE_MAIN);
        line(world, chest, self.clone().add(0d, 1d, 0d), 0.5d, CRIMSON_LIGHT, SIZE_FINE, 1);
    }

    // ===== 涅斯捷罗夫筋斗 =====

    public static void ravenLandingMarker(World world, Location center, double radius) {
        if (world == null || center == null) {
            return;
        }
        Location flat = center.clone();
        ring(world, flat, radius, 32, CRIMSON, SIZE_FINE);
        crossFlat(world, flat, radius * 0.85d, CRIMSON, SIZE_FINE);
        dust(world, flat, 6, 0.15d, CRIMSON_LIGHT, SIZE_FINE);
    }

    public static void ravenSomersaultDiveTrail(World world, Location at, double phase) {
        if (world == null || at == null) {
            return;
        }
        dust(world, at, 5, 0.28d, RAVEN_DARK, SIZE_MAIN);
        dust(world, at, 3, 0.34d, CRIMSON, SIZE_FINE);
        ringPhase(world, at.clone().subtract(0d, 1d, 0d), 0.7d, 12, phase, CRIMSON_LIGHT, SIZE_FINE);
    }

    public static void ravenSomersaultLandBurst(World world, Location center, double radius) {
        if (world == null || center == null) {
            return;
        }
        world.spawnParticle(Particle.EXPLOSION_EMITTER, center, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.GUST_EMITTER_LARGE, center, 1, 0d, 0d, 0d, 0d);
        ring(world, center, radius, 40, CRIMSON, SIZE_MAIN);
        ring(world, center.clone().add(0d, 0.35d, 0d), radius * 0.6d, 28, CRIMSON_LIGHT, SIZE_FINE);
        crossFlat(world, center, radius * 0.9d, WHITE, SIZE_MAIN);
        world.spawnParticle(Particle.LARGE_SMOKE, center, 24, radius * 0.5d, 0.3d, radius * 0.5d, 0.02d);
        dust(world, center.clone().add(0d, 0.6d, 0d), 30, radius * 0.5d, RAVEN_DARK, SIZE_FINE);
    }

    // ===== 落地冲击与充能 =====

    public static void ravenLandingImpact(World world, Location center, double radius) {
        if (world == null || center == null) {
            return;
        }
        world.spawnParticle(Particle.GUST_EMITTER_LARGE, center, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.GUST_EMITTER_SMALL, center, 2, radius * 0.4d, 0d, radius * 0.4d, 0d);
        world.spawnParticle(Particle.EXPLOSION, center.clone().add(0d, 0.25d, 0d), 2,
                radius * 0.25d, 0d, radius * 0.25d, 0d);
        world.spawnParticle(Particle.SMALL_GUST, center.clone().add(0d, 0.4d, 0d), 3,
                radius * 0.3d, 0d, radius * 0.3d, 0d);
        ring(world, center, radius, 32, CRIMSON, SIZE_MAIN);
        crossFlat(world, center, radius * 0.75d, WHITE, SIZE_FINE);
        ring(world, center.clone().add(0d, 0.22d, 0d), radius * 0.55d, 20, CRIMSON_LIGHT, SIZE_FINE);
        dust(world, center.clone().add(0d, 0.4d, 0d), 16, radius * 0.45d, RAVEN_DARK, SIZE_FINE);
        world.spawnParticle(Particle.CRIT, center.clone().add(0d, 0.3d, 0d), 14,
                radius * 0.35d, 0.35d, radius * 0.35d, 0.35d);
    }

    public static void ravenLandingHasteBurst(World world, Location feet) {
        if (world == null || feet == null) {
            return;
        }
        ring(world, feet.clone().add(0d, 0.08d, 0d), 1.3d, 22, CRIMSON_LIGHT, SIZE_FINE);
        world.spawnParticle(Particle.SMALL_GUST, feet.clone().add(0d, 0.3d, 0d), 1, 0d, 0d, 0d, 0d);
    }

    public static void ravenChargeStored(World world, Location bodyMid) {
        if (world == null || bodyMid == null) {
            return;
        }
        ring(world, bodyMid, 1.1d, 20, CRIMSON_LIGHT, SIZE_FINE);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, bodyMid, 8, 0.3d, 0.4d, 0.3d, 0.35d);
    }

    public static void ravenChargeFromKill(World world, Location bodyMid) {
        if (world == null || bodyMid == null) {
            return;
        }
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, bodyMid, 16, 0.4d, 0.5d, 0.4d, 0.5d);
        dust(world, bodyMid, 14, 0.4d, CRIMSON_LIGHT, SIZE_MAIN);
    }

    // ===== 基础图元 =====

    private static void dust(World world, Location at, int count, double spread, Color color, float size) {
        if (world == null || at == null || color == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, count, spread, spread, spread, 0d,
                new Particle.DustOptions(color, size));
    }

    private static void ring(World world, Location center, double radius, int points,
                             Color color, float size) {
        ringPhase(world, center, radius, points, 0d, color, size);
    }

    private static void ringPhase(World world, Location center, double radius, int points,
                                  double phase, Color color, float size) {
        if (world == null || center == null || color == null) {
            return;
        }
        int n = Math.max(3, points);
        for (int i = 0; i < n; i++) {
            double a = phase + (2d * Math.PI * i) / n;
            Location at = center.clone().add(Math.cos(a) * radius, 0d, Math.sin(a) * radius);
            dust(world, at, 1, 0d, color, size);
        }
    }

    private static void crossFlat(World world, Location center, double half, Color color, float size) {
        if (world == null || center == null || color == null) {
            return;
        }
        for (double d = -half; d <= half + 1.0E-6d; d += 0.25d) {
            dust(world, center.clone().add(d, 0d, 0d), 1, 0d, color, size);
            dust(world, center.clone().add(0d, 0d, d), 1, 0d, color, size);
        }
    }

    private static void reticle(World world, Location center, double radius, double phase) {
        if (world == null || center == null) {
            return;
        }
        ringPhase(world, center, radius, 18, phase, LOCK_RED, SIZE_MAIN);
        crossFlat(world, center, radius * 0.75d, LOCK_RED, SIZE_FINE);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4d + i * Math.PI / 2d;
            Location tick = center.clone().add(Math.cos(a) * radius * 1.12d, 0d, Math.sin(a) * radius * 1.12d);
            dust(world, tick, 3, 0.06d, LOCK_RED, SIZE_MAIN);
        }
    }

    private static void line(World world, Location from, Location to, double step,
                             Color color, float size, int density) {
        if (world == null || from == null || to == null || color == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 1.0E-4d) {
            return;
        }
        Vector unit = delta.clone().multiply(1d / length);
        int perStep = Math.max(1, density);
        for (double t = 0d; t <= length + 1.0E-6d; t += step) {
            Location at = from.clone().add(unit.clone().multiply(t));
            dust(world, at, perStep, 0.04d, color, size);
        }
    }

    private static void spiral(World world, Location from, Location to, double radius, double turns,
                               Color color, float size) {
        if (world == null || from == null || to == null || color == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 1.0E-4d) {
            return;
        }
        Vector axis = delta.clone().multiply(1d / length);
        Vector helper = Math.abs(axis.getY()) > 0.9d ? new Vector(1d, 0d, 0d) : new Vector(0d, 1d, 0d);
        Vector u = axis.clone().crossProduct(helper).normalize();
        Vector v = axis.clone().crossProduct(u).normalize();

        double step = 0.35d;
        for (double t = 0d; t <= length + 1.0E-6d; t += step) {
            double angle = (t / length) * turns * 2d * Math.PI;
            double ox = (Math.cos(angle) * u.getX() + Math.sin(angle) * v.getX()) * radius;
            double oy = (Math.cos(angle) * u.getY() + Math.sin(angle) * v.getY()) * radius;
            double oz = (Math.cos(angle) * u.getZ() + Math.sin(angle) * v.getZ()) * radius;
            Location at = from.clone().add(axis.clone().multiply(t)).add(ox, oy, oz);
            dust(world, at, 1, 0d, color, size);
        }
    }
}
