package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

import java.util.Random;

/** 「特克」的静态粒子特效工具，绘制真理金环、穿刺轨线、落岳爆炸、裁决光环与三叉戟蓄力收敛粒子。 */
public final class TekVfx {

    private TekVfx() {
    }

    // ===== 主题色与基础粒子 =====

    public static final org.bukkit.Color TRUTH_GOLD = org.bukkit.Color.fromRGB(255, 214, 92);

    public static final org.bukkit.Color TRUTH_PALE = org.bukkit.Color.fromRGB(255, 244, 205);

    public static final org.bukkit.Color THRUST_CYAN = org.bukkit.Color.fromRGB(120, 240, 235);

    public static final org.bukkit.Color TUFF_GRAY = org.bukkit.Color.fromRGB(150, 146, 135);

    public static final org.bukkit.Color VERDICT_RED = org.bukkit.Color.fromRGB(220, 60, 70);

    private static final float DUST_SIZE_MAIN = 1.1f;

    private static final float DUST_SIZE_SUB = 0.85f;

    private static final Random JITTER = new Random();

    public static void dust(World world, Location at, org.bukkit.Color color, float size) {
        if (world == null || at == null || color == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, new Particle.DustOptions(color, size));
    }

    // ===== 真理环绕粒子 =====

    /** 在目标周身绘制逐颗叠高的真理金色环绕粒子。 */
    public static void truthOrbit(World world, Location center, int layers, double phase,
                                  double radius, double stepY) {
        if (world == null || center == null || layers <= 0) {
            return;
        }
        for (int i = 0; i < layers; i++) {
            double angle = phase + i * (Math.PI * 2d / Math.max(1, layers));
            Location at = center.clone().add(
                    Math.cos(angle) * radius,
                    i * stepY,
                    Math.sin(angle) * radius);
            dust(world, at, TRUTH_GOLD, DUST_SIZE_MAIN);
        }
    }

    // ===== 穿刺与突进 =====

    public static void thrustLine(World world, Location from, Location to, double step) {
        if (world == null || from == null || to == null) {
            return;
        }
        double spacing = step > 0d ? step : 0.35d;
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 1.0E-6d) {
            dust(world, from, TRUTH_GOLD, DUST_SIZE_MAIN);
            return;
        }
        Vector dir = delta.normalize();
        int points = (int) Math.floor(length / spacing) + 1;
        for (int i = 0; i < points; i++) {
            Location at = from.clone().add(dir.clone().multiply(i * spacing));
            dust(world, at, (i % 2 == 0) ? TRUTH_GOLD : THRUST_CYAN, DUST_SIZE_SUB);
        }
    }

    public static void dashTrail(World world, Location at, double spread) {
        if (world == null || at == null) {
            return;
        }
        double s = spread > 0d ? spread : 0.35d;
        world.spawnParticle(Particle.DUST, at, 3, s, s * 0.5d, s, 0d,
                new Particle.DustOptions(THRUST_CYAN, DUST_SIZE_MAIN));
    }

    // ===== 落岳 =====

    public static void leapColumn(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        dust(world, at, TUFF_GRAY, DUST_SIZE_MAIN);
        dust(world, at.clone().add(0d, 0.4d, 0d), TRUTH_GOLD, DUST_SIZE_SUB);
        world.spawnParticle(Particle.CLOUD, at, 4, 0.3d, 0.1d, 0.3d, 0.02d);
    }

    public static void impactBurst(World world, Location center, double radius, double phase) {
        if (world == null || center == null) {
            return;
        }
        double r = radius > 0d ? radius : 5d;
        for (double y = 0d; y <= 1.6d; y += 0.25d) {
            dust(world, center.clone().add(0d, y, 0d), TRUTH_GOLD, DUST_SIZE_MAIN);
        }
        int inner = Math.max(12, (int) (r * 8));
        for (int i = 0; i < inner; i++) {
            double angle = Math.PI * 2d * i / inner;
            Location at = center.clone().add(Math.cos(angle) * r * 0.55d, 0.15d, Math.sin(angle) * r * 0.55d);
            dust(world, at, TUFF_GRAY, DUST_SIZE_MAIN);
        }
        int outer = Math.max(16, (int) (r * 7));
        for (int i = 0; i < outer; i++) {
            double angle = phase + Math.PI * 2d * i / outer;
            Location at = center.clone().add(Math.cos(angle) * r, 0.1d, Math.sin(angle) * r);
            dust(world, at, TRUTH_PALE, DUST_SIZE_SUB);
        }
        world.spawnParticle(Particle.EXPLOSION, center, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.CLOUD, center, 12, r * 0.35d, 0.2d, r * 0.35d, 0.04d);
    }

    // ===== 真理之刺与突进就绪 =====

    public static void verdictAura(World world, Location center, double radius, double phase, int points) {
        if (world == null || center == null || points <= 0) {
            return;
        }
        double r = radius > 0d ? radius : 1.6d;
        for (int i = 0; i < points; i++) {
            double angle = phase + Math.PI * 2d * i / points;
            Location at = center.clone().add(Math.cos(angle) * r, 0.08d, Math.sin(angle) * r);
            dust(world, at, VERDICT_RED, DUST_SIZE_MAIN);
        }
        world.spawnParticle(Particle.END_ROD, center.clone().add(0d, 0.6d, 0d), 3,
                r * 0.6d, 0.4d, r * 0.6d, 0.01d);
    }

    public static void truthStripped(World world, Location at, int layers) {
        if (world == null || at == null) {
            return;
        }
        int amount = Math.max(6, Math.min(48, layers * 4));
        world.spawnParticle(Particle.DUST, at, amount, 0.5d, 0.7d, 0.5d, 0.02d,
                new Particle.DustOptions(TRUTH_GOLD, DUST_SIZE_MAIN));
        world.spawnParticle(Particle.END_ROD, at, 8, 0.4d, 0.5d, 0.4d, 0.03d);
    }

    public static void dashReadySpark(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 2, 0.12d, 0.12d, 0.12d, 0d,
                new Particle.DustOptions(TRUTH_GOLD, DUST_SIZE_SUB));
        world.spawnParticle(Particle.CRIT, at, 1, 0.1d, 0.1d, 0.1d, 0d);
    }

    // ===== 三叉戟蓄力 =====

    public static void chargeConverge(World world, Location center, double progress, double phase,
                                      double outerRadius) {
        if (world == null || center == null) {
            return;
        }
        double p = Math.max(0d, Math.min(1d, progress));
        double outer = outerRadius > 0d ? outerRadius : 1.6d;
        double radius = outer * (1d - 0.75d * p);
        int points = 6 + (int) Math.round(10d * p);
        for (int i = 0; i < points; i++) {
            double angle = phase + Math.PI * 2d * i / points;
            double y = 0.15d + 0.9d * p + Math.sin(angle * 2d + phase) * 0.12d;
            Location at = center.clone().add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            Color color = (i % 2 == 0) ? TRUTH_GOLD : THRUST_CYAN;
            float size = DUST_SIZE_SUB + 0.45f * (float) p;
            dust(world, at, color, size);
        }
        world.spawnParticle(Particle.END_ROD, center.clone().add(0d, 0.35d, 0d),
                1 + (int) Math.round(2d * p), radius * 0.6d, 0.35d, radius * 0.6d, 0.012d);
        if (p >= 0.999d) {
            world.spawnParticle(Particle.DUST, center.clone().add(0d, 1.0d, 0d), 12,
                    0.25d, 0.25d, 0.25d, 0.02d, new Particle.DustOptions(TRUTH_PALE, DUST_SIZE_MAIN));
        }
    }

    public static void blinkEcho(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, at, 8, 0.3d, 0.5d, 0.3d, 0.01d);
        world.spawnParticle(Particle.DUST, at, 10, 0.35d, 0.6d, 0.35d, 0.02d,
                new Particle.DustOptions(THRUST_CYAN, DUST_SIZE_SUB));
    }

    public static Location jitter(Location base, double amount) {
        if (base == null || amount <= 0d) {
            return base;
        }
        return base.clone().add(
                (JITTER.nextDouble() - 0.5d) * 2d * amount,
                (JITTER.nextDouble() - 0.5d) * 2d * amount,
                (JITTER.nextDouble() - 0.5d) * 2d * amount);
    }
}
