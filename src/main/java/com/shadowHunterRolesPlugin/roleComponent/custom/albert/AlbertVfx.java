package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** 艾尔伯特的静态粒子特效工具，绘制八面体菱形无人机、待机槽位与各技能特效。 */
public final class AlbertVfx {

    private AlbertVfx() {
    }

    public static final Color PURPLE = Color.fromRGB(148, 62, 230);

    public static final Color DEEP_PURPLE = Color.fromRGB(88, 26, 148);

    public static final Color BLACK = Color.fromRGB(22, 20, 28);

    public static final Color WHITE = Color.fromRGB(242, 246, 255);

    public static final Color RED = Color.fromRGB(222, 42, 44);

    public static final Color SENTRY_BLUE = Color.fromRGB(64, 152, 255);

    public static final Color DECOY_GRAY = Color.fromRGB(132, 132, 140);

    public static final Color MARK_AMBER = Color.fromRGB(255, 138, 40);

    public static final double GAUSS_RADIUS = 0.30d;

    public static final double SENTRY_RADIUS = 0.42d;

    public static final double KAMIKAZE_RADIUS = 0.34d;

    public static final double DECOY_RADIUS = 0.75d;

    // ===== 菱形粒子 =====

    /** 绘制由六顶点与棱中点组成的八面体菱形外框。 */
    public static void diamondOctahedron(World world, Location center, Color color,
                                         double radius, float size, long seed) {
        if (world == null || center == null || color == null || radius <= 0d) {
            return;
        }
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        double[][] vertices = {
                {radius, 0d, 0d}, {-radius, 0d, 0d},
                {0d, radius, 0d}, {0d, -radius, 0d},
                {0d, 0d, radius}, {0d, 0d, -radius}
        };
        for (double[] v : vertices) {
            world.spawnParticle(Particle.DUST, center.clone().add(v[0], v[1], v[2]),
                    1, 0d, 0d, 0d, 0d, dust);
        }
        for (int i = 0; i < vertices.length; i++) {
            for (int j = i + 1; j < vertices.length; j++) {
                double[] a = vertices[i];
                double[] b = vertices[j];
                if (a[0] == -b[0] && a[1] == -b[1] && a[2] == -b[2]) {
                    continue;
                }
                world.spawnParticle(Particle.DUST,
                        center.clone().add((a[0] + b[0]) * 0.5d, (a[1] + b[1]) * 0.5d, (a[2] + b[2]) * 0.5d),
                        1, 0d, 0d, 0d, 0d, dust);
            }
        }
        world.spawnParticle(Particle.DUST, center, 1, 0d, 0d, 0d, 0d,
                new Particle.DustOptions(BLACK, Math.max(0.35f, size * 0.6f)));
    }

    public static void diamondGaussDrone(World world, Location at) {
        diamondOctahedron(world, at, WHITE, GAUSS_RADIUS, 0.75f, 0L);
        if (world != null && at != null) {
            world.spawnParticle(Particle.END_ROD, at, 1, 0.02d, 0.02d, 0.02d, 0d);
        }
    }

    public static void diamondSentryDrone(World world, Location at) {
        diamondOctahedron(world, at, SENTRY_BLUE, SENTRY_RADIUS, 0.9f, 0L);
    }

    public static void diamondKamikazeDrone(World world, Location at) {
        diamondOctahedron(world, at, RED, KAMIKAZE_RADIUS, 0.85f, 0L);
        if (world != null && at != null) {
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, at, 1, 0.03d, 0.03d, 0.03d, 0d);
        }
    }

    public static void diamondDecoyGround(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location flat = at.clone().subtract(0d, 0.05d, 0d);
        Particle.DustOptions dust = new Particle.DustOptions(DECOY_GRAY, 0.8f);
        double h = DECOY_RADIUS;
        double v = DECOY_RADIUS * DECOY_FLATTEN;
        double[][] pts = {
                {h, 0d, 0d}, {-h, 0d, 0d}, {0d, 0d, h}, {0d, 0d, -h},
                {0d, v, 0d}, {0d, -v, 0d},
                {h * 0.5d, 0d, h * 0.5d}, {-h * 0.5d, 0d, h * 0.5d},
                {h * 0.5d, 0d, -h * 0.5d}, {-h * 0.5d, 0d, -h * 0.5d}
        };
        for (double[] p : pts) {
            world.spawnParticle(Particle.DUST, flat.clone().add(p[0], p[1], p[2]), 1, 0d, 0d, 0d, 0d, dust);
        }
    }

    public static final double DECOY_FLATTEN = 0.22d;

    // ===== 待机位偏移 =====

    /** 按玩家视角前、右、上三轴计算世界偏移坐标。 */
    public static Location viewOffset(Player player, double right, double up, double forward) {
        if (player == null || player.getWorld() == null) {
            return null;
        }
        Location eye = player.getEyeLocation();
        Vector look = eye.getDirection().normalize();
        Vector rightAxis = look.clone().crossProduct(new Vector(0d, 1d, 0d));
        if (rightAxis.lengthSquared() < 1.0E-6d) {
            Vector body = player.getLocation().getDirection();
            rightAxis = body.clone().crossProduct(new Vector(0d, 1d, 0d));
            if (rightAxis.lengthSquared() < 1.0E-6d) {
                rightAxis = new Vector(1d, 0d, 0d);
            }
        }
        rightAxis.normalize();
        Vector upAxis = rightAxis.clone().crossProduct(look).normalize();

        return eye.clone()
                .add(rightAxis.multiply(right))
                .add(upAxis.multiply(up))
                .add(look.multiply(forward));
    }

    /** 计算四架高斯无人机对应的视角角与双肩待机位置。 */
    public static Location dockSlot(Player player, int index) {
        int i = Math.floorMod(index, DOCK_RIGHT.length);
        return viewOffset(player, DOCK_RIGHT[i], DOCK_UP[i], DOCK_FORWARD[i]);
    }

    private static final double[] DOCK_RIGHT = {0.92d, -0.92d, 0.62d, -0.62d};

    private static final double[] DOCK_UP = {0.88d, 0.88d, -0.34d, -0.34d};

    private static final double[] DOCK_FORWARD = {1.15d, 1.15d, -0.45d, -0.45d};

    public static final int DOCK_SLOTS = 4;

    // ===== 技能特效 =====

    public static void shieldBurstAlbertOverResponse(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        ring(world, at, 1.05d, 14, WHITE, 0.85f);
        ring(world, at, 1.35d, 12, PURPLE, 0.8f);
        world.spawnParticle(Particle.ELECTRIC_SPARK, at, 8, 0.4d, 0.4d, 0.4d, 0.05d);
    }

    public static void tracerAlbertGunbladeShot(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 1.0E-6d) {
            return;
        }
        Vector unit = delta.clone().multiply(1d / length);
        int points = (int) Math.max(2d, Math.min(24d, length * 1.6d));
        for (int i = 0; i <= points; i++) {
            Location at = from.clone().add(unit.clone().multiply(length * i / points));
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions(BLACK, 0.6f));
            if (i % 3 == 0) {
                world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            }
        }
    }

    public static void hitSparkAlbertGunbladeMelee(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.CRIT, at, 10, 0.28d, 0.35d, 0.28d, 0.08d);
        world.spawnParticle(Particle.DUST, at, 8, 0.3d, 0.35d, 0.3d, 0d,
                new Particle.DustOptions(PURPLE, 0.8f));
    }

    public static void markAlbertHuntTarget(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        diamondOctahedron(world, at, MARK_AMBER, 0.6d, 0.9f, 0L);
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, at, 3, 0.2d, 0.25d, 0.2d, 0.005d);
    }

    public static void deployAlbertAssemble(World world, Location center, double phase) {
        if (world == null || center == null) {
            return;
        }
        ring(world, center.clone().add(0d, 1.0d, 0d), 1.6d, 20, PURPLE, 0.85f);
        ring(world, center.clone().add(0d, 2.0d, 0d), 1.2d, 14, WHITE, 0.8f);
        for (int i = 0; i < 4; i++) {
            double angle = phase + i * Math.PI / 2d;
            Location at = center.clone().add(Math.cos(angle) * 1.4d, 1.4d, Math.sin(angle) * 1.4d);
            diamondOctahedron(world, at, WHITE, GAUSS_RADIUS, 0.75f, 0L);
        }
    }

    public static void sentryAlbertAssemble(World world, Location at, double phase) {
        if (world == null || at == null) {
            return;
        }
        diamondSentryDrone(world, at.clone().add(0d, 1.2d, 0d));
        ringStaggered(world, at, 10d, 40, SENTRY_BLUE, 0.7f, (int) phase, 4);
    }

    public static void alarmAlbertSentry(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        ring(world, at.clone().add(0d, 1.2d, 0d), 0.9d, 12, MARK_AMBER, 1.0f);
        world.spawnParticle(Particle.ENCHANTED_HIT, at.clone().add(0d, 1.2d, 0d), 8, 0.3d, 0.3d, 0.3d, 0.05d);
    }

    public static void signalAlbertHuntOrder(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length > 1.0E-6d) {
            Vector unit = delta.clone().multiply(1d / length);
            for (double t = 0d; t <= length; t += 0.5d) {
                Location at = from.clone().add(unit.clone().multiply(t));
                double arc = Math.sin(Math.PI * (t / length)) * 2.2d;
                world.spawnParticle(Particle.DUST, at.clone().add(0d, arc, 0d), 1, 0d, 0d, 0d, 0d,
                        new Particle.DustOptions(MARK_AMBER, 0.9f));
            }
        }
        ring(world, to, 10d, 48, MARK_AMBER, 0.85f);
        ring(world, to, 10d, 24, RED, 0.7f);
    }

    public static void highlightAlbertHuntOrder(World world, Location center, double radius, double phase) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        int tick = (int) phase;
        ringStaggered(world, center, radius, 72, MARK_AMBER, 0.9f, tick, 6);
        ringStaggered(world, center, radius * 0.62d, 48, PURPLE, 0.8f, -tick, 5);
        for (int corner = 0; corner < 4; corner++) {
            double angle = Math.PI / 2d * corner;
            double cx = Math.cos(angle) * radius;
            double cz = Math.sin(angle) * radius;
            for (double h = 0d; h <= 3d; h += 0.75d) {
                Location at = center.clone().add(cx, h, cz);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                        new Particle.DustOptions(h <= 0.1d ? MARK_AMBER : RED, 0.85f));
            }
        }
        if (tick % 4 == 0) {
            for (int i = 0; i < 4; i++) {
                double angle = phase * 0.4d + i * Math.PI / 2d;
                Location at = center.clone().add(Math.cos(angle) * radius * 0.8d, 1.2d,
                        Math.sin(angle) * radius * 0.8d);
                world.spawnParticle(Particle.END_ROD, at, 1, 0.02d, 0.02d, 0.02d, 0d);
            }
        }
    }

    public static void thrustAlbertOverdrive(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        ring(world, from.clone().add(0d, 1.0d, 0d), 1.1d, 14, PURPLE, 0.95f);
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length > 1.0E-6d) {
            Vector unit = delta.clone().multiply(1d / length);
            for (double t = 0d; t <= length; t += 0.6d) {
                Location at = from.clone().add(unit.clone().multiply(t));
                world.spawnParticle(Particle.DUST, at.clone().add(0d, 1.0d, 0d), 1, 0.06d, 0.06d, 0.06d, 0d,
                        new Particle.DustOptions(t % 1.2d < 0.6d ? PURPLE : WHITE, 0.85f));
            }
        }
    }

    public static void explodeAlbertDecoy(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.EXPLOSION, at, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.DUST, at, 30, 0.5d, 0.5d, 0.5d, 0d,
                new Particle.DustOptions(DECOY_GRAY, 1.1f));
        ring(world, at, 4d, 32, PURPLE, 0.9f);
        ring(world, at, 4d, 16, RED, 0.8f);
    }

    public static void chargeAlbertOverload(World world, Location at, double progress) {
        if (world == null || at == null) {
            return;
        }
        double radius = 2.2d * (1d - Math.max(0d, Math.min(1d, progress)) * 0.7d);
        ring(world, at, radius, 24, RED, 0.9f);
        ring(world, at.clone().add(0d, 0.6d, 0d), radius * 0.7d, 16, PURPLE, 0.8f);
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, at.clone().add(0d, 0.3d, 0d), 3,
                0.5d, 0.15d, 0.5d, 0.01d);
    }

    public static void explodeAlbertKamikaze(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.EXPLOSION, at, 1, 0d, 0d, 0d, 0d);
        ring(world, at, 7d, 56, RED, 1.0f);
        ring(world, at, 7d, 28, PURPLE, 0.85f);
        world.spawnParticle(Particle.SOUL, at, 20, 1.2d, 0.8d, 1.2d, 0.04d);
    }

    public static void shatterAlbertDrone(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 6, 0.35d, 0.35d, 0.35d, 0d,
                new Particle.DustOptions(WHITE, 0.9f));
        world.spawnParticle(Particle.LARGE_SMOKE, at, 3, 0.2d, 0.2d, 0.2d, 0.01d);
    }

    public static void overloadAlbertAftermath(World world, Location at, double phase) {
        if (world == null || at == null) {
            return;
        }
        ring(world, at, 6d, 36, RED, 0.9f);
        ring(world, at, 9d, 48, PURPLE, 0.75f);
    }

    // ===== 基础图形 =====

    public static void ring(World world, Location center, double radius, int points,
                            Color color, float size) {
        if (world == null || center == null || color == null || radius <= 0d || points <= 0) {
            return;
        }
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        for (int i = 0; i < points; i++) {
            double angle = 2d * Math.PI * i / points;
            world.spawnParticle(Particle.DUST,
                    center.clone().add(Math.cos(angle) * radius, 0d, Math.sin(angle) * radius),
                    1, 0d, 0d, 0d, 0d, dust);
        }
    }

    public static void ringStaggered(World world, Location center, double radius, int points,
                                     Color color, float size, int phase, int stride) {
        if (world == null || center == null || color == null || radius <= 0d || points <= 0) {
            return;
        }
        int step = Math.max(1, stride);
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        int start = Math.floorMod(phase, points);
        for (int i = start; i < start + points; i += step) {
            double angle = 2d * Math.PI * Math.floorMod(i, points) / points;
            world.spawnParticle(Particle.DUST,
                    center.clone().add(Math.cos(angle) * radius, 0d, Math.sin(angle) * radius),
                    1, 0d, 0d, 0d, 0d, dust);
        }
    }
}
