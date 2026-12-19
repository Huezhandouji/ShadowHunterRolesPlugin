package com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;

/** 「罪棘」的静态粒子几何工具，供被动与三个技能复用螺旋、十字架、紫色引导柱与尖牙形状绘制。 */
public final class SinThornVfx {

    private SinThornVfx() {
    }

    public static final Particle.DustOptions THORN_RED = new Particle.DustOptions(Color.fromRGB(120, 20, 40), 1f);

    public static final Particle.DustOptions BONE_WHITE = new Particle.DustOptions(Color.fromRGB(226, 220, 200), 1f);

    public static final Particle.DustOptions JUDGMENT_PURPLE = new Particle.DustOptions(Color.fromRGB(150, 80, 220), 1f);

    /** 绕中心绘制旋转向上的螺旋线。 */
    public static void spawnSpiral(World world, Location center, double phase, double radius, double height,
                                   int points, Particle.DustOptions options) {
        if (world == null || center == null || points <= 0) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double t = (double) i / points;
            double angle = phase + t * Math.PI * 2d;
            double y = t * height;
            Location at = center.clone().add(Math.cos(angle) * radius, 0.15 + y, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0, 0, 0, options);
        }
    }

    /** 在竖直平面内绘制单个朝向 {@code (dx, dz)} 的十字架。 */
    public static void spawnCross(World world, Location center, double dx, double dz, double size,
                                  int armSteps, Particle particle) {
        if (world == null || center == null || armSteps <= 0) {
            return;
        }
        double len = Math.hypot(dx, dz);
        if (len < 1.0E-6) {
            return;
        }
        double tx = -dz / len;
        double tz = dx / len;
        double step = size / armSteps;

        for (int i = -armSteps; i <= armSteps; i++) {
            double o = i * step;
            world.spawnParticle(particle, center.clone().add(0, o, 0), 1, 0, 0, 0, 0);
            world.spawnParticle(particle, center.clone().add(tx * o, 0, tz * o), 1, 0, 0, 0, 0);
        }
    }

    /** 绕中心均匀旋转绘制多个十字架。 */
    public static void spawnOrbitingCrosses(World world, Location center, double radius, double phase,
                                            int count, double size, int armSteps, Particle particle) {
        if (world == null || center == null || count <= 0) {
            return;
        }
        for (int i = 0; i < count; i++) {
            double angle = phase + i * (Math.PI * 2d / count);
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            Location at = center.clone().add(dx * radius, 0, dz * radius);
            spawnCross(world, at, dx, dz, size, armSteps, particle);
        }
    }

    /** 绕中心旋转绘制零散布的单颗粒子点。 */
    public static void spawnOrbitingPoints(World world, Location center, double radius, double phase,
                                           int count, double ySpread, Particle particle) {
        if (world == null || center == null || count <= 0) {
            return;
        }
        for (int i = 0; i < count; i++) {
            double angle = phase + i * (Math.PI * 2d / count);
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            double y = ((i % 3) - 1) * ySpread;
            Location at = center.clone().add(dx * radius, 1.0 + y, dz * radius);
            world.spawnParticle(particle, at, 1, 0, 0, 0, 0);
        }
    }

    /** 绕范围边缘旋转绘制单个爆炸粒子。 */
    public static void spawnOrbitingExplosions(World world, Location center, double radius, double phase,
                                               int count, double ySpread) {
        spawnOrbitingPoints(world, center, radius, phase, count, ySpread, Particle.EXPLOSION);
    }

    /** 在目标周身绘制连续垂直并随相位旋转的紫色引导螺旋柱。 */
    public static void spawnPurpleHelix(World world, Location base, double phase, double height,
                                        double radius, int points) {
        if (world == null || base == null || points <= 0) {
            return;
        }
        for (int i = 0; i <= points; i++) {
            double t = (double) i / points;
            double angle = phase + t * Math.PI * 4d;   
            double y = t * height;
            Location at = base.clone().add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0, 0, 0, JUDGMENT_PURPLE);
        }
    }

    /** 用单个爆炸粒子排布尖牙轮廓，按 {@code yaw} 旋转到对应竖直平面。 */
    public static void spawnFangShape(World world, Location base, float yaw, double scale) {
        if (world == null || base == null) {
            return;
        }
        double[][] outline = {
                {-0.55, 0.00}, {0.55, 0.00},          
                {0.50, 0.30}, {-0.50, 0.30},
                {0.42, 0.70}, {-0.42, 0.70},
                {0.32, 1.10}, {-0.32, 1.10},
                {0.22, 1.50}, {-0.22, 1.50},
                {0.12, 1.90}, {-0.12, 1.90},
                {0.00, 2.30}                          
        };
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);

        for (double[] p : outline) {
            double lx = p[0] * scale;
            double ly = p[1] * scale;
            double wx = lx * cos;
            double wz = lx * sin;
            world.spawnParticle(Particle.EXPLOSION, base.clone().add(wx, 0.2 + ly, wz), 1, 0, 0, 0, 0);
        }
    }

    public static void spawnBurst(World world, Location center, int count, double spread, Particle particle) {
        if (world == null || center == null) {
            return;
        }
        world.spawnParticle(particle, center.clone().add(0, 0.4, 0), count, spread, spread * 0.6, spread, 0.02);
    }
}
