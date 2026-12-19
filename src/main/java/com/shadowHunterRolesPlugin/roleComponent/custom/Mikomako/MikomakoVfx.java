package com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** 梅妻鹤子的静态粒子特效工具，以红金为主色，满充能与狂命爆发辅以黑紫色。 */
public final class MikomakoVfx {

    public static final Particle.DustOptions RED = new Particle.DustOptions(Color.fromRGB(0xFF, 0x20, 0x20), 1.1f);

    public static final Particle.DustOptions RED_DARK = new Particle.DustOptions(Color.fromRGB(0x9E, 0x0B, 0x0B), 1.0f);

    public static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(0xFF, 0xC8, 0x3C), 1.0f);

    public static final Particle.DustOptions BLACK = new Particle.DustOptions(Color.fromRGB(0x14, 0x04, 0x04), 1.2f);

    public static final Particle.DustOptions PURPLE = new Particle.DustOptions(Color.fromRGB(0x8A, 0x2B, 0xE2), 1.0f);

    public static final Particle.DustOptions WHITE = new Particle.DustOptions(Color.fromRGB(0xF2, 0xF6, 0xFF), 0.9f);

    private MikomakoVfx() {
    }

    /** 在准星前方绘制朝向前方的半圆弧剑气粒子。 */
    public static void slashArc(Player player, int style) {
        if (player == null) {
            return;
        }
        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Vector worldUp = new Vector(0, 1, 0);
        Vector right = dir.clone().crossProduct(worldUp);
        if (right.lengthSquared() < 1e-6) {
            right = new Vector(1, 0, 0);
        }
        right.normalize();

        int mode = Math.floorMod(style, 4);
        Vector normal;
        if (mode == 3) {
            normal = right.clone();
        } else if (mode == 0) {
            normal = worldUp.clone();
        } else {
            normal = rotate(worldUp.clone(), dir, Math.toRadians(mode == 1 ? 38d : -38d));
        }
        Vector inPlane = normal.clone().crossProduct(dir);
        if (inPlane.lengthSquared() < 1e-6) {
            inPlane = right.clone();
        }
        inPlane.normalize();

        Location base = eye.clone().add(0d, -0.35d, 0d).add(dir.clone().multiply(1.35d));
        double radius = 1.55d;
        int points = 22;
        for (int i = 0; i <= points; i++) {
            double theta = Math.toRadians(-75d + 150d * i / (double) points);
            Vector offset = dir.clone().multiply(Math.cos(theta) * radius)
                    .add(inPlane.clone().multiply(Math.sin(theta) * radius));
            Location at = base.clone().add(offset);
            Particle.DustOptions options = (i % 2 == 0) ? RED : GOLD;
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, options);
        }
        world.spawnParticle(Particle.SWEEP_ATTACK, base, 1, 0d, 0d, 0d, 0d);

        world.spawnParticle(Particle.CRIT, base, 6, 0.35d, 0.35d, 0.35d, 0.05d);
        world.spawnParticle(Particle.END_ROD, base, 2, 0.15d, 0.15d, 0.15d, 0.01d);
    }

    public static void hitMarker(Player victim, int phase) {
        if (victim == null || !victim.isOnline()) {
            return;
        }
        diamond(victim, 0.42d, 0.20d, phase, RED, GOLD);
        victim.getWorld().spawnParticle(Particle.ENCHANTED_HIT, victim.getLocation().add(0d, 1.0d, 0d),
                4, 0.16d, 0.24d, 0.16d, 0.02d);
    }

    public static void rollingDiamond(Player victim, int phase) {
        if (victim == null || !victim.isOnline()) {
            return;
        }
        diamond(victim, 0.55d, 0.26d, phase * 3, RED, GOLD);
    }

    // ===== 充能特效 =====

    public static void chargeBurst(Player player) {
        Location base = player.getLocation().add(0d, 0.9d, 0d);
        World world = base.getWorld();
        for (int ring = 0; ring < 3; ring++) {
            double radius = 0.55d + ring * 0.42d;
            for (int i = 0; i < 14; i++) {
                double angle = Math.toRadians(i * (360d / 14d) + ring * 12d);
                Location at = base.clone().add(Math.cos(angle) * radius, 0.05d * ring, Math.sin(angle) * radius);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                        ring == 2 ? GOLD : RED);
            }
        }
        world.spawnParticle(Particle.CRIT, base, 26, 0.55d, 0.75d, 0.55d, 0.12d);
        world.spawnParticle(Particle.END_ROD, base, 6, 0.3d, 0.5d, 0.3d, 0.02d);
    }

    public static void chargeAura(Player player, int phase) {
        Location back = behind(player, 0.95d).add(0d, 1.05d, 0d);
        diamondAt(back, 1.05d, 0.46d, phase, BLACK, RED);
        Location inner = behind(player, 0.72d).add(0d, 1.05d, 0d);
        diamondAt(inner, 0.78d, 0.34d, -phase, RED, GOLD);
        player.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, back, 2, 0.16d, 0.35d, 0.16d, 0.0d);
    }

    public static void chargeAuraBurst(Player player) {
        Location back = behind(player, 1.15d).add(0d, 1.15d, 0d);
        diamondAt(back, 1.95d, 0.95d, 0, BLACK, RED);
        diamondAt(back, 1.50d, 0.72d, 45, RED, GOLD);
        World world = back.getWorld();
        for (int i = 0; i < 24; i++) {
            double angle = Math.toRadians(i * 15d);
            Location at = back.clone().add(Math.cos(angle) * 1.55d, Math.sin(angle) * 0.18d,
                    Math.sin(angle) * 1.55d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? RED : BLACK);
        }
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, back, 10, 0.45d, 0.75d, 0.45d, 0.0d);
    }

    public static void fullChargePulse(Player player) {
        Location base = player.getLocation().add(0d, 0.2d, 0d);
        for (int i = 0; i < 18; i++) {
            double angle = Math.toRadians(i * 20d);
            Location at = base.clone().add(Math.cos(angle) * 1.35d, 0d, Math.sin(angle) * 1.35d);
            base.getWorld().spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? BLACK : RED_DARK);
        }
    }

    // ===== 投掷特效 =====

    public static void throwTrail(Location location, int phase) {
        World world = location.getWorld();
        for (int i = 0; i < 3; i++) {
            double angle = Math.toRadians(phase * 26d + i * 120d);
            double radius = 0.42d;
            Location at = location.clone().add(Math.cos(angle) * radius, Math.sin(angle) * radius * 0.6d,
                    Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i == 1 ? GOLD : RED);
        }
        if (phase % 3 == 0) {
            world.spawnParticle(Particle.END_ROD, location, 1, 0.06d, 0.06d, 0.06d, 0.0d);
        }
    }

    public static void stuckPulse(Location location, int phase) {
        World world = location.getWorld();
        double angle = Math.toRadians(phase * 18d);
        for (int i = 0; i < 6; i++) {
            double a = angle + i * Math.PI / 3d;
            Location at = location.clone().add(Math.cos(a) * 0.35d, 0.1d + (i % 2) * 0.25d, Math.sin(a) * 0.35d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? RED : GOLD);
        }
    }

    public static void impact(Location location, boolean charged) {
        World world = location.getWorld();
        for (int ring = 0; ring < 3; ring++) {
            double radius = 0.6d + ring * 0.55d;
            for (int i = 0; i < 16; i++) {
                double angle = Math.toRadians(i * 22.5d + ring * 8d);
                Location at = location.clone().add(Math.cos(angle) * radius, 0.05d, Math.sin(angle) * radius);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, ring == 1 ? GOLD : RED);
            }
        }
        world.spawnParticle(Particle.CRIT, location, 30, 0.5d, 0.4d, 0.5d, 0.2d);
        world.spawnParticle(Particle.EXPLOSION, location, 1);
        if (charged) {
            lightningToGround(location);
        }
    }

    public static void lightningToGround(Location from) {
        World world = from.getWorld();
        int maxY = 12;
        for (int i = 0; i <= maxY; i++) {
            Location at = from.clone().add((Math.random() - 0.5d) * 0.18d, -i * 0.55d,
                    (Math.random() - 0.5d) * 0.18d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, WHITE);
            if (i % 2 == 0) {
                world.spawnParticle(Particle.ELECTRIC_SPARK, at, 1, 0.04d, 0.04d, 0.04d, 0.0d);
            }
            if (at.getBlock().getType().isSolid()) {
                break;
            }
        }
    }

    public static void pickup(Location location) {
        World world = location.getWorld();
        for (int i = 0; i < 20; i++) {
            double angle = Math.toRadians(i * 18d);
            double radius = 1.1d - (i % 5) * 0.15d;
            Location at = location.clone().add(Math.cos(angle) * radius, 0.15d + (i % 3) * 0.1d,
                    Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? GOLD : RED);
        }
        world.spawnParticle(Particle.END_ROD, location, 10, 0.3d, 0.4d, 0.3d, 0.02d);
    }

    // ===== 技能与爆发特效 =====

    public static void dashTrail(Location location) {
        World world = location.getWorld();
        for (int i = 0; i < 10; i++) {
            double angle = Math.toRadians(i * 36d);
            Location at = location.clone().add(Math.cos(angle) * 0.75d, 0.5d + Math.sin(angle) * 0.6d,
                    Math.sin(angle) * 0.75d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? RED : RED_DARK);
        }
        world.spawnParticle(Particle.SWEEP_ATTACK, location.clone().add(0d, 1d, 0d), 1, 0d, 0d, 0d, 0d);
    }

    public static void burstRange(Location center, double radius, int phase) {
        World world = center.getWorld();
        double pulse = radius + Math.sin(phase * 0.7d) * 0.12d;
        for (int i = 0; i < 72; i++) {
            double angle = Math.toRadians(i * 5d + phase * 3d);
            Location at = center.clone().add(Math.cos(angle) * pulse, 0.12d, Math.sin(angle) * pulse);
            Particle.DustOptions options = (i % 9 == 0) ? PURPLE : (i % 2 == 0 ? RED : GOLD);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, options);
        }
        for (int i = 0; i < 24; i++) {
            double angle = Math.toRadians(i * 15d - phase * 4d);
            Location at = center.clone().add(Math.cos(angle) * (radius + 0.3d), 0.05d,
                    Math.sin(angle) * (radius + 0.3d));
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, BLACK);
        }
    }

    public static void channelRange(Location center, double radius, int phase) {
        World world = center.getWorld();
        double pulse = radius + Math.sin(phase * 0.55d) * 0.10d;
        int points = 72;
        for (int i = 0; i < points; i++) {
            double angle = Math.toRadians(i * (360d / points) + phase * 2d);
            Location at = center.clone().add(Math.cos(angle) * pulse, 0.10d, Math.sin(angle) * pulse);
            Particle.DustOptions options = (i % 6 == 0) ? GOLD : RED;
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, options);
        }
        for (int i = 0; i < 36; i++) {
            double angle = Math.toRadians(i * 10d - phase * 3d);
            Location at = center.clone().add(Math.cos(angle) * (radius + 0.22d), 0.06d,
                    Math.sin(angle) * (radius + 0.22d));
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, RED_DARK);
        }
    }

    public static void shockwaveWave(Location center, Vector forward, double radius,
                                     double startDeg, int phase) {
        World world = center.getWorld();
        Vector flat = forward.clone().setY(0d);
        if (flat.lengthSquared() < 1e-6) {
            flat = new Vector(0, 0, 1);
        }
        flat.normalize();
        Vector left = new Vector(0, 1, 0).crossProduct(flat).normalize();

        for (int layer = 0; layer < 3; layer++) {
            double baseRadius = radius - layer * 0.30d;
            for (int i = 0; i <= 24; i++) {
                double deg = startDeg - i * (70d / 24d);
                double rad = Math.toRadians(deg);
                double wave = Math.sin(rad * 3d + phase * 0.8d + layer * 0.6d) * 0.34d;
                double r = baseRadius + wave;
                Location at = center.clone()
                        .add(flat.clone().multiply(Math.cos(rad) * r))
                        .add(left.clone().multiply(Math.sin(rad) * r))
                        .add(0d, 0.35d + layer * 0.28d, 0d);
                Particle.DustOptions options = (i % 2 == 0) ? RED : GOLD;
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, options);
            }
        }
        world.spawnParticle(Particle.SWEEP_ATTACK, center.clone().add(0d, 1d, 0d), 1, 0d, 0d, 0d, 0d);
    }

    public static void slashHit(Player victim, int phase) {
        if (victim == null || !victim.isOnline()) {
            return;
        }
        World world = victim.getWorld();
        Location at = victim.getLocation().add(0d, 1.0d, 0d);
        for (int i = 0; i < 16; i++) {
            double angle = Math.toRadians(i * 22.5d + phase * 17d);
            Location point = at.clone().add(Math.cos(angle) * 0.65d, Math.sin(angle) * 0.55d,
                    Math.sin(angle) * 0.65d);
            world.spawnParticle(Particle.DUST, point, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? RED : GOLD);
        }
        world.spawnParticle(Particle.CRIT, at, 10, 0.28d, 0.35d, 0.28d, 0.12d);
        world.spawnParticle(Particle.ENCHANTED_HIT, at, 6, 0.22d, 0.30d, 0.22d, 0.03d);
        diamond(victim, 0.55d, 0.24d, phase * 5, RED, GOLD);
    }

    public static void diamondBurst(Location center, double radius) {
        World world = center.getWorld();
        world.spawnParticle(Particle.EXPLOSION, center.clone().add(0d, 1d, 0d), 3, 1.2d, 0.8d, 1.2d, 0.0d);
        for (int layer = 0; layer < 3; layer++) {
            double r = radius * (0.45d + layer * 0.3d);
            int points = 40;
            for (int i = 0; i < points; i++) {
                double t = i / (double) points * Math.PI * 2d;
                double x = Math.sin(t) * Math.abs(Math.cos(t)) * r;
                double y = Math.cos(t) * Math.abs(Math.cos(t)) * r * 0.9d;
                Location at = center.clone().add(x, 1.1d + y, 0d);
                Particle.DustOptions options = (i % 7 == 0) ? PURPLE : (i % 2 == 0 ? RED : GOLD);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, options);
            }
        }
        for (int ring = 0; ring < 2; ring++) {
            double r = ring == 0 ? radius * 0.6d : radius;
            for (int i = 0; i < 36; i++) {
                double angle = Math.toRadians(i * 10d);
                Location at = center.clone().add(Math.cos(angle) * r, 0.2d + ring * 0.9d, Math.sin(angle) * r);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, (i % 9 == 0) ? PURPLE : GOLD);
            }
        }
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, center.clone().add(0d, 1d, 0d), 30, 1.1d, 0.9d, 1.1d, 0.02d);
        world.spawnParticle(Particle.END_ROD, center.clone().add(0d, 1d, 0d), 24, 1.0d, 1.0d, 1.0d, 0.03d);
    }

    public static void burstAura(Player player) {
        Location base = player.getLocation().add(0d, 1d, 0d);
        World world = base.getWorld();
        for (int i = 0; i < 26; i++) {
            double angle = Math.toRadians(i * (360d / 26d));
            double r = 1.55d;
            Location at = base.clone().add(Math.cos(angle) * r, Math.sin(angle * 3d) * 0.55d, Math.sin(angle) * r);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 3 == 0 ? BLACK : RED);
        }
        world.spawnParticle(Particle.SOUL, base, 6, 0.7d, 0.9d, 0.7d, 0.01d);
        world.spawnParticle(Particle.END_ROD, base, 4, 0.5d, 0.7d, 0.5d, 0.01d);
    }

    public static void chargedRing(Location center, double radius) {
        World world = center.getWorld();
        for (int i = 0; i < 48; i++) {
            double angle = Math.toRadians(i * 7.5d);
            Location at = center.clone().add(Math.cos(angle) * radius, 0.18d, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? GOLD : RED);
        }
        world.spawnParticle(Particle.END_ROD, center.clone().add(0d, 1d, 0d), 18,
                radius * 0.55d, 0.5d, radius * 0.55d, 0.02d);
    }

    public static void controlEcho(Location center) {        World world = center.getWorld();
        for (int i = 0; i < 24; i++) {
            double angle = Math.toRadians(i * 15d);
            Location at = center.clone().add(Math.cos(angle) * 3.2d, 0.1d, Math.sin(angle) * 3.2d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, RED_DARK);
        }
    }

    // ===== 内部工具 =====

    private static void diamond(Player target, double height, double width, int phase,
                                Particle.DustOptions first, Particle.DustOptions second) {
        Location base = target.getLocation().add(0d, 1.0d, 0d);
        float yaw = target.getLocation().getYaw();
        double rad = Math.toRadians(yaw + 90d + phase * 14d);
        Vector right = new Vector(Math.cos(rad), 0d, Math.sin(rad));
        World world = base.getWorld();
        for (int i = 0; i < 12; i++) {
            double t = i / 12d * Math.PI * 2d;
            double x = Math.sin(t) * width;
            double y = Math.cos(t) * height;
            Location at = base.clone().add(right.clone().multiply(x)).add(0d, y, 0d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? first : second);
        }
    }

    private static void diamondAt(Location center, double height, double width, int phase,
                                  Particle.DustOptions first, Particle.DustOptions second) {
        World world = center.getWorld();
        double rad = Math.toRadians(phase * 9d);
        Vector axis = new Vector(Math.cos(rad), 0d, Math.sin(rad));
        for (int i = 0; i < 14; i++) {
            double t = i / 14d * Math.PI * 2d;
            double x = Math.sin(t) * width;
            double y = Math.cos(t) * height;
            Location at = center.clone().add(axis.clone().multiply(x)).add(0d, y, 0d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? first : second);
        }
    }

    private static Location behind(Player player, double distance) {
        Vector backward = player.getLocation().getDirection().setY(0d);
        if (backward.lengthSquared() < 1e-6) {
            backward = new Vector(0, 0, 1);
        }
        backward.normalize().multiply(-distance);
        return player.getLocation().clone().add(backward);
    }

    private static Vector rotate(Vector v, Vector axis, double angle) {
        Vector k = axis.clone().normalize();
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        Vector cross = k.clone().crossProduct(v);
        double dot = k.dot(v);
        return v.clone().multiply(cos).add(cross.multiply(sin)).add(k.clone().multiply(dot * (1d - cos)));
    }
}
