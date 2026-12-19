package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

/** 冷识的静态粒子特效工具，以冷蓝、深紫、青白为主色绘制共鸣圈、遗忘、召圣与重塑特效。 */
public final class LetheVfx {

    private LetheVfx() {
    }

    // ===== 配色与粉尘常量 =====

    public static final Color BLUE = Color.fromRGB(90, 180, 255);

    public static final Color PURPLE = Color.fromRGB(150, 90, 255);

    public static final Color CYAN_WHITE = Color.fromRGB(200, 235, 255);

    public static final Color DARK_RED = Color.fromRGB(200, 60, 60);

    public static final Color DEEP_PURPLE = Color.fromRGB(84, 40, 150);

    public static final Color GOLD = Color.fromRGB(255, 205, 110);

    public static final Particle.DustOptions BLUE_DUST = new Particle.DustOptions(BLUE, 1.0f);

    public static final Particle.DustOptions PURPLE_DUST = new Particle.DustOptions(PURPLE, 1.15f);

    public static final Particle.DustOptions CYAN_DUST = new Particle.DustOptions(CYAN_WHITE, 0.75f);

    public static final Particle.DustOptions RED_DUST = new Particle.DustOptions(DARK_RED, 0.9f);

    public static final Particle.DustOptions GOLD_DUST = new Particle.DustOptions(GOLD, 0.7f);

    private static final Particle.DustOptions DEEP_PURPLE_DUST = new Particle.DustOptions(DEEP_PURPLE, 1.5f);

    public static final Particle.DustTransition BLUE_TO_PURPLE =
            new Particle.DustTransition(Color.fromRGB(70, 150, 255), Color.fromRGB(160, 95, 255), 1.5f);

    public static final Particle.DustTransition PURPLE_TO_CYAN =
            new Particle.DustTransition(Color.fromRGB(120, 70, 240), Color.fromRGB(215, 242, 255), 1.35f);

    private static final Particle.DustTransition BLUE_TO_RED =
            new Particle.DustTransition(Color.fromRGB(90, 180, 255), Color.fromRGB(205, 65, 60), 1.2f);

    private static final Color FLASH_BLUE = Color.fromRGB(150, 210, 255);

    private static final Color FLASH_WHITE = Color.fromRGB(228, 244, 255);

    public static final double RING_RADIUS = 3.0d;

    public static final double DETONATE_RADIUS = 10.0d;

    public static final double AURA_RADIUS = 12.0d;

    public static final double CUBE_HALF = 2.2d;

    // ===== 主武器标记 =====

    /** 绘制标记箭的蓝紫飞行拖尾。 */
    public static void arrowMarkTrail(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 1.0E-4d) {
            world.spawnParticle(Particle.DUST, to, 2, 0.06d, 0.06d, 0.06d, 0d, BLUE_DUST);
            return;
        }
        int points = (int) Math.min(32d, Math.max(2d, Math.ceil(length / 0.3d)));
        Vector step = delta.clone().multiply(1d / points);
        for (int i = 0; i <= points; i++) {
            Location p = from.clone().add(step.clone().multiply(i));
            world.spawnParticle(Particle.DUST, p, 1, 0.02d, 0.02d, 0.02d, 0d,
                    i % 2 == 0 ? BLUE_DUST : PURPLE_DUST);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.DUST, p.clone().add(0d, 0.06d, 0d), 1, 0d, 0d, 0d, 0d, PURPLE_DUST);
            }
            if (i % 5 == 0) {
                world.spawnParticle(Particle.END_ROD, p, 1, 0.01d, 0.01d, 0.01d, 0d);
            }
        }
        world.spawnParticle(Particle.DUST, to, 2, 0.07d, 0.07d, 0.07d, 0d, CYAN_DUST);
    }

    public static void arrowMarkHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 0.05d, 0d);
        cross(world, center, 0.75d, 0.13d, PURPLE_DUST);
        world.spawnParticle(Particle.DUST, center, 4, 0.05d, 0.05d, 0.05d, 0d, CYAN_DUST);
        world.spawnParticle(Particle.END_ROD, center, 3, 0.05d, 0.05d, 0.05d, 0.02d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 10, 0.28d, 0.28d, 0.28d, 0.04d, PURPLE_TO_CYAN);
        world.spawnParticle(Particle.DUST, center, 3, 0.22d, 0.22d, 0.22d, 0d, RED_DUST);
    }

    // ===== 共鸣圈 =====

    public static void ringSpawn(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        Location ground = center.clone().add(0d, 0.12d, 0d);
        ring(world, ground, RING_RADIUS, 48, PURPLE_DUST, 0d);
        ring(world, ground.clone().add(0d, 0.45d, 0d), RING_RADIUS * 0.985d, 40, BLUE_DUST, 0d);
        ring(world, ground.clone().add(0d, 0.9d, 0d), RING_RADIUS * 0.62d, 26, PURPLE_DUST, 0d);
        world.spawnParticle(Particle.DUST, ground, 26, RING_RADIUS / 2d, 0.1d, RING_RADIUS / 2d, 0.004d, BLUE_DUST);
        for (int i = 0; i < 8; i++) {
            double a = i * (Math.PI / 4d);
            Location p = ground.clone().add(Math.cos(a) * RING_RADIUS, 0d, Math.sin(a) * RING_RADIUS);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, p, 1, 0.03d, 0.02d, 0.03d, 0.01d);
            world.spawnParticle(Particle.DUST, p.clone().add(0d, 0.35d, 0d), 1, 0d, 0d, 0d, 0d, CYAN_DUST);
        }
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, ground.clone().add(0d, 0.3d, 0d),
                24, RING_RADIUS / 2.4d, 0.35d, RING_RADIUS / 2.4d, 0.06d, BLUE_TO_PURPLE);
        world.spawnParticle(Particle.END_ROD, ground, 10, 0.2d, 0.1d, 0.2d, 0.03d);
    }

    /** 按剩余触发次数绘制共鸣圈脉冲与收缩提示。 */
    public static void ringPulse(World world, Location center, int triggersLeft) {
        if (world == null || center == null) {
            return;
        }
        int left = Math.max(0, Math.min(8, triggersLeft));
        double ratio = Math.min(1.0d, left / 5.0d);
        double radius = RING_RADIUS * (0.34d + 0.66d * ratio);
        Location ground = center.clone().add(0d, 0.12d, 0d);
        Particle.DustOptions main = left >= 4 ? PURPLE_DUST : (left >= 2 ? BLUE_DUST : CYAN_DUST);
        ring(world, ground, radius, 32, main, 0d);
        ring(world, ground.clone().add(0d, 0.3d, 0d), radius * 0.74d, 20, left <= 1 ? CYAN_DUST : BLUE_DUST, 0d);
        for (int i = 0; i < 8; i++) {
            double a = i * (Math.PI / 4d);
            double tick = 0.1d + 0.35d * ratio;
            Location p = ground.clone().add(Math.cos(a) * radius, 0d, Math.sin(a) * radius);
            world.spawnParticle(Particle.DUST, p.clone().add(0d, tick, 0d), 1, 0d, 0d, 0d, 0d, CYAN_DUST);
        }
        world.spawnParticle(Particle.DUST, center, 4, radius / 2.5d, 0.25d, radius / 2.5d, 0.004d, BLUE_DUST);
        if (left <= 1) {
            world.spawnParticle(Particle.DUST, ground, 6, radius / 2.2d, 0.15d, radius / 2.2d, 0d, RED_DUST);
        }
    }

    public static void ringPulseSimple(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        int points = 24;
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2d / points) * i;
            Location point = center.clone().add(Math.cos(angle) * RING_RADIUS, 0.05d, Math.sin(angle) * RING_RADIUS);
            world.spawnParticle(Particle.DUST, point, 1, 0.02d, 0.02d, 0.02d, 0d, BLUE_DUST);
        }
        for (int i = 0; i < 4; i++) {
            double angle = (Math.PI / 2d) * i + 0.35d;
            Location point = center.clone().add(Math.cos(angle) * RING_RADIUS, 0.28d, Math.sin(angle) * RING_RADIUS);
            world.spawnParticle(Particle.END_ROD, point, 1, 0.02d, 0.02d, 0.02d, 0.0d);
        }
        world.spawnParticle(Particle.DUST, center.clone().add(0d, 0.22d, 0d), 4,
                RING_RADIUS * 0.55d, 0.06d, RING_RADIUS * 0.55d, 0d, CYAN_DUST);
    }
    public static void ringExpire(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        Location ground = center.clone().add(0d, 0.1d, 0d);
        ring(world, ground, RING_RADIUS, 40, PURPLE_DUST, 0d);
        ring(world, ground.clone().add(0d, 0.4d, 0d), RING_RADIUS * 0.62d, 28, BLUE_DUST, 0d);
        ring(world, ground.clone().add(0d, 0.85d, 0d), RING_RADIUS * 0.26d, 16, CYAN_DUST, 0d);
        for (int i = 0; i < 14; i++) {
            double a = i * 0.45d;
            double rr = RING_RADIUS * (0.15d + 0.8d * ((i % 5) / 4d));
            Location p = ground.clone().add(Math.cos(a) * rr, 0.2d + (i % 4) * 0.45d, Math.sin(a) * rr);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, p, 1, 0d, 0.02d, 0d, 0.01d);
        }
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, ground.clone().add(0d, 0.4d, 0d),
                26, RING_RADIUS / 2.6d, 0.5d, RING_RADIUS / 2.6d, 0.05d, PURPLE_TO_CYAN);
        world.spawnParticle(Particle.DUST, ground, 8, 0.4d, 0.3d, 0.4d, 0d, RED_DUST);
    }

    // ===== 遗忘 =====

    public static void forgetPlace(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location base = at.clone().add(0d, 0.05d, 0d);
        ring(world, base, 1.15d, 20, PURPLE_DUST, 0d);
        for (int i = 0; i < 16; i++) {
            double t = i / 15d;
            double y = 0.15d + t * 2.4d;
            double rr = 0.22d + 0.16d * Math.sin(t * Math.PI * 3d);
            double a = t * 3.2d;
            Location p = base.clone().add(Math.cos(a) * rr, y, Math.sin(a) * rr);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, p, 1, 0.02d, 0.02d, 0.02d, 0.008d);
            if (i % 2 == 0) {
                world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, t < 0.5d ? CYAN_DUST : PURPLE_DUST);
            }
        }
        for (int i = 0; i < 22; i++) {
            double y = i * 0.16d;
            double sway = Math.sin(i * 1.35d) * 0.09d;
            double bulge = Math.cos(i * 0.9d) * 0.07d;
            Location p = base.clone().add(sway, y, 0.45d + bulge);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, i % 3 == 0 ? CYAN_DUST : PURPLE_DUST);
            if (i % 2 == 0) {
                world.spawnParticle(Particle.DUST, p.clone().add(0.16d, 0d, 0d), 1, 0d, 0d, 0d, 0d, PURPLE_DUST);
            }
        }
        world.spawnParticle(Particle.END_ROD, base.clone().add(0d, 0.3d, 0d), 8, 0.15d, 0.25d, 0.15d, 0.02d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, base.clone().add(0d, 0.8d, 0d),
                20, 0.3d, 0.7d, 0.3d, 0.05d, BLUE_TO_PURPLE);
        world.spawnParticle(Particle.DUST, base, 4, 0.3d, 0.1d, 0.3d, 0d, RED_DUST);
    }

    public static void forgetReturn(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location base = at.clone();
        int points = 36;
        for (int i = 0; i < points; i++) {
            double t = i / (double) (points - 1);        
            double rr = 1.9d * (1d - t);
            double y = 2.3d * (1d - t) - 0.1d;
            double a = t * Math.PI * 4d;
            Location p = base.clone().add(Math.cos(a) * rr, y, Math.sin(a) * rr);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, t > 0.72d ? CYAN_DUST : BLUE_DUST);
            if (i % 4 == 0) {
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, p, 1, 0d, 0d, 0d, 0d);
            }
        }
        Location heart = base.clone().add(0d, 1.0d, 0d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, heart, 18, 0.18d, 0.25d, 0.18d, 0.05d, PURPLE_TO_CYAN);
        world.spawnParticle(Particle.END_ROD, heart, 10, 0.12d, 0.18d, 0.12d, 0.04d);
        world.spawnParticle(Particle.DUST, base.clone().add(0d, 0.1d, 0d), 6, 0.5d, 0.1d, 0.5d, 0d, PURPLE_DUST);
    }

    public static void forgetGuide(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 1.0E-4d) {
            return;
        }
        Vector unit = delta.clone().multiply(1d / length);
        double step = 0.22d;
        int total = (int) Math.min(220d, Math.ceil(length / step));
        Location eye = from.clone().add(0d, 0.9d, 0d);
        for (int i = 0; i <= total; i++) {
            double d = i * step;
            if ((int) (d / 0.6d) % 2 == 1) {
                continue;
            }
            double near = d / length;
            Location p = eye.clone().add(unit.clone().multiply(d));
            world.spawnParticle(Particle.DUST, p, 1, 0.03d, 0.03d, 0.03d, 0d, near > 0.6d ? CYAN_DUST : BLUE_DUST);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.DUST, p.clone().add(0d, 0.16d, 0d), 1, 0d, 0d, 0d, 0d, PURPLE_DUST);
            }
        }
        Location tip = to.clone().add(0d, 0.9d, 0d);
        cross(world, tip, 0.35d, 0.11d, PURPLE_DUST);
        world.spawnParticle(Particle.END_ROD, tip, 2, 0.05d, 0.05d, 0.05d, 0.01d);
    }

    // ===== 召圣 =====

    public static void summonLift(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location base = at.clone().add(0d, 0.05d, 0d);
        ring(world, base, 1.35d, 22, PURPLE_DUST, 0d);
        ring(world, base.clone().add(0d, 0.35d, 0d), 0.85d, 16, BLUE_DUST, 0d);
        int points = 18;
        for (int i = 0; i < points; i++) {
            double t = i / (double) (points - 1);
            double y = 0.2d + t * 3.8d;
            double a = t * Math.PI * 2.6d;
            double rr = 0.32d * (1d - 0.55d * t);
            Location p = base.clone().add(Math.cos(a) * rr, y, Math.sin(a) * rr);
            world.spawnParticle(Particle.DUST, p, 1, 0.02d, 0.02d, 0.02d, 0d, t > 0.66d ? CYAN_DUST : BLUE_DUST);
        }
        for (int i = 0; i < 4; i++) {
            double y = 0.6d + i * 0.9d;
            world.spawnParticle(Particle.DUST, base.clone().add(0d, y, 0d), 3, 0.22d, 0.06d, 0.22d, 0d, PURPLE_DUST);
        }
        world.spawnParticle(Particle.END_ROD, base.clone().add(0d, 1.4d, 0d), 6, 0.15d, 0.9d, 0.15d, 0.03d);
    }

    public static void summonHover(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        double[] heights = {0.55d, 1.25d, 1.95d};
        Particle.DustOptions[] colors = {BLUE_DUST, PURPLE_DUST, CYAN_DUST};
        for (int h = 0; h < heights.length; h++) {
            int points = 14 + h * 2;
            double radius = 1.1d - h * 0.14d;
            for (int i = 0; i < points; i++) {
                double a = i * (2d * Math.PI / points) + h * 0.7d;
                Location p = at.clone().add(Math.cos(a) * radius, heights[h], Math.sin(a) * radius);
                world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, colors[h]);
            }
        }
        for (int i = 0; i < 8; i++) {
            double a = i * 0.9d;
            Location p = at.clone().add(Math.cos(a) * 0.9d, 0.35d + (i % 4) * 0.5d, Math.sin(a) * 0.9d);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, p, 1, 0d, 0.015d, 0d, 0.005d);
        }
        world.spawnParticle(Particle.END_ROD, at.clone().add(0d, 1.6d, 0d), 3, 0.25d, 0.5d, 0.25d, 0.01d);
    }

    public static void summonRecallTrail(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 3, 0.05d, 0.05d, 0.05d, 0.01d, PURPLE_DUST);
        world.spawnParticle(Particle.DUST, at, 2, 0.04d, 0.04d, 0.04d, 0.01d, BLUE_DUST);
        world.spawnParticle(Particle.END_ROD, at, 1, 0.02d, 0.02d, 0.02d, 0d);
        int hash = Math.floorMod(at.getBlockX() * 31 + at.getBlockY() * 17 + at.getBlockZ() * 13, 3);
        if (hash == 0) {
            world.spawnParticle(Particle.DUST, at, 1, 0.02d, 0.02d, 0.02d, 0d, CYAN_DUST);
        }
        if (hash == 1) {
            world.spawnParticle(Particle.DUST, at, 1, 0.06d, 0.06d, 0.06d, 0d, RED_DUST);
        }
    }

    public static void summonDetonate(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location base = at.clone().add(0d, 0.1d, 0d);
        ring(world, base, DETONATE_RADIUS, 72, PURPLE_DUST, 0d);
        ring(world, base.clone().add(0d, 0.45d, 0d), DETONATE_RADIUS * 0.65d, 48, BLUE_DUST, 0d);
        ring(world, base.clone().add(0d, 0.9d, 0d), DETONATE_RADIUS * 0.3d, 28, CYAN_DUST, 0d);
        world.spawnParticle(Particle.DUST, base, 60, DETONATE_RADIUS / 2.2d, 0.5d, DETONATE_RADIUS / 2.2d, 0.01d, PURPLE_DUST);
        for (int i = 0; i < 26; i++) {
            double a = i * (2d * Math.PI / 26d);
            Location p = base.clone().add(Math.cos(a) * DETONATE_RADIUS, 0d, Math.sin(a) * DETONATE_RADIUS);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, p, 2, 0.08d, 0.18d, 0.08d, 0.03d);
            world.spawnParticle(Particle.SOUL, p, 1, 0.15d, 0.3d, 0.15d, 0.02d);
        }
        world.spawnParticle(Particle.FLASH, base.clone().add(0d, 1.2d, 0d), 1, 0d, 0d, 0d, 0d, FLASH_BLUE);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, base.clone().add(0d, 1.0d, 0d),
                50, 1.2d, 2.2d, 1.2d, 0.09d, PURPLE_TO_CYAN);
        for (int i = 0; i < 12; i++) {
            Location p = base.clone().add(0d, 0.6d + i * 0.5d, 0d);
            world.spawnParticle(Particle.DUST, p, 2, 0.35d, 0.05d, 0.35d, 0d, i % 2 == 0 ? BLUE_DUST : CYAN_DUST);
        }
        world.spawnParticle(Particle.DUST, base, 10, DETONATE_RADIUS / 2.6d, 0.2d, DETONATE_RADIUS / 2.6d, 0d, RED_DUST);
    }

    // ===== 重塑 =====

    /** 按引导与下落刻数绘制旋转下坠的重塑立方体粒子。 */
    public static void reshapeCubeFall(World world, Location at, int tick) {
        if (world == null || at == null) {
            return;
        }
        int t = Math.max(0, tick);
        double progress = Math.min(1.0d, t / 40.0d);
        double fall = 11.5d * (1d - progress);
        double half = CUBE_HALF;
        Location center = at.clone().add(0d, half + fall, 0d);
        double yaw = t * 0.16d;
        double roll = t * 0.11d;
        double cosYaw = Math.cos(yaw);
        double sinYaw = Math.sin(yaw);
        double cosRoll = Math.cos(roll);
        double sinRoll = Math.sin(roll);
        double[][] corner = new double[8][3];
        for (int i = 0; i < 8; i++) {
            double x = ((i & 4) == 0 ? -1d : 1d) * half;
            double y = ((i & 2) == 0 ? -1d : 1d) * half;
            double z = ((i & 1) == 0 ? -1d : 1d) * half;
            double ry = y * cosRoll - z * sinRoll;
            double rz = y * sinRoll + z * cosRoll;
            corner[i][0] = x * cosYaw - rz * sinYaw;
            corner[i][1] = ry;
            corner[i][2] = x * sinYaw + rz * cosYaw;
        }
        Particle.DustOptions edgeDust = (t % 2 == 0) ? BLUE_DUST : PURPLE_DUST;
        for (int a = 0; a < 8; a++) {
            for (int b = a + 1; b < 8; b++) {
                int diff = a ^ b;
                if (diff != 1 && diff != 2 && diff != 4) {
                    continue;
                }
                for (int s = 0; s <= 3; s++) {
                    double f = s / 3d;
                    Location p = center.clone().add(
                            corner[a][0] + (corner[b][0] - corner[a][0]) * f,
                            corner[a][1] + (corner[b][1] - corner[a][1]) * f,
                            corner[a][2] + (corner[b][2] - corner[a][2]) * f);
                    world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, edgeDust);
                }
            }
        }
        for (int i = 0; i < 8; i++) {
            Location p = center.clone().add(corner[i][0], corner[i][1], corner[i][2]);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, CYAN_DUST);
        }
        world.spawnParticle(Particle.DUST, center, 6, half * 0.6d, half * 0.6d, half * 0.6d, 0.004d, PURPLE_DUST);
        for (int i = 0; i < 5; i++) {
            Location p = center.clone().add(0d, half + 0.35d + i * 0.55d, 0d);
            world.spawnParticle(Particle.DUST, p, 1, 0.12d, 0d, 0.12d, 0d, BLUE_DUST);
        }
        Location shadow = at.clone().add(0d, 0.08d, 0d);
        ring(world, shadow, 2.6d, 28, PURPLE_DUST, 0d);
        if (progress > 0.55d) {
            double spread = 2.2d * progress;
            world.spawnParticle(Particle.DUST, shadow, 6, spread, 0.05d, spread, 0.002d, BLUE_DUST);
        }
        if (progress > 0.85d) {
            world.spawnParticle(Particle.DUST, shadow, 5, 1.6d, 0.12d, 1.6d, 0d, RED_DUST);
        }
    }

    public static void reshapeImpact(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location base = at.clone().add(0d, 0.1d, 0d);
        ring(world, base, 4.6d, 40, PURPLE_DUST, 0d);
        ring(world, base.clone().add(0d, 0.35d, 0d), 3.0d, 30, BLUE_DUST, 0d);
        ring(world, base.clone().add(0d, 0.7d, 0d), 1.5d, 18, CYAN_DUST, 0d);
        for (int i = 0; i < 20; i++) {
            double t = i / 19d;
            double y = 0.2d + t * 5.8d;
            double a = t * Math.PI * 3d;
            double rr = 0.45d * (1d - t);
            Location p = base.clone().add(Math.cos(a) * rr, y, Math.sin(a) * rr);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, t > 0.6d ? CYAN_DUST : BLUE_DUST);
        }
        world.spawnParticle(Particle.FLASH, base.clone().add(0d, 0.8d, 0d), 1, 0d, 0d, 0d, 0d, FLASH_WHITE);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, base.clone().add(0d, 0.6d, 0d),
                46, 1.8d, 0.9d, 1.8d, 0.07d, BLUE_TO_PURPLE);
        for (int i = 0; i < 16; i++) {
            double a = i * (Math.PI * 2d / 16d);
            double rr = 1.2d + (i % 4) * 1.1d;
            Location p = base.clone().add(Math.cos(a) * rr, 0.15d + (i % 3) * 0.5d, Math.sin(a) * rr);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, p, 1, 0d, 0.02d, 0d, 0.01d);
            if (i % 2 == 0) {
                world.spawnParticle(Particle.SOUL, p, 1, 0.1d, 0.2d, 0.1d, 0.01d);
            }
        }
        world.spawnParticle(Particle.DUST, base, 8, 2.4d, 0.15d, 2.4d, 0d, RED_DUST);
    }

    public static void reshapeShard(World world, Location at, int index) {
        if (world == null || at == null) {
            return;
        }
        int idx = Math.max(0, index);
        double golden = Math.PI * (3d - Math.sqrt(5d));
        double angle = idx * golden;
        double dist = 1.4d + idx * 0.85d;
        double lift = 0.6d + (idx % 4) * 0.7d;
        Vector radial = new Vector(Math.cos(angle), 0d, Math.sin(angle));
        Location center = at.clone().add(radial.getX() * dist, lift, radial.getZ() * dist);
        Vector right = radial.clone();
        Vector up = new Vector(0d, 1d, 0d).multiply(Math.cos(0.35d))
                .add(right.clone().multiply(Math.sin(0.35d)));
        Vector side = new Vector(-radial.getZ(), 0d, radial.getX());
        diamondSheet(world, center, side, up, 0.9d, 1.5d, 0.3d, BLUE_DUST);
        diamondSheet(world, center.clone().add(radial.clone().multiply(-0.14d)), side, up,
                0.62d, 1.05d, 0.34d, PURPLE_DUST);
        for (int i = -4; i <= 4; i++) {
            Location p = center.clone().add(0d, i * 0.32d, 0d);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, CYAN_DUST);
        }
        world.spawnParticle(Particle.END_ROD, center, 2, 0.1d, 0.2d, 0.1d, 0.01d);
    }

    public static void reshapeFloat(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        double[][] blob = {
                {0.0d, 0.15d, 0.0d}, {0.35d, 0.32d, 0.12d}, {-0.3d, 0.4d, 0.22d},
                {0.12d, 0.62d, -0.28d}, {-0.22d, 0.75d, -0.1d}, {0.28d, 0.9d, 0.2d},
                {-0.1d, 1.05d, 0.05d}, {0.05d, 1.3d, -0.15d}, {-0.25d, 1.45d, 0.18d}
        };
        for (int i = 0; i < blob.length; i++) {
            Location p = at.clone().add(blob[i][0], blob[i][1], blob[i][2]);
            world.spawnParticle(Particle.DUST, p, 1, 0.09d, 0.09d, 0.09d, 0.002d,
                    i % 3 == 2 ? PURPLE_DUST : BLUE_DUST);
            if (i % 4 == 0) {
                world.spawnParticle(Particle.DUST, p, 1, 0.18d, 0.05d, 0.18d, 0.002d, BLUE_DUST);
            }
        }
        world.spawnParticle(Particle.DUST, at.clone().add(0d, 1.1d, 0d), 2, 0.25d, 0.35d, 0.25d, 0d, CYAN_DUST);
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, at.clone().add(0d, 0.7d, 0d), 2, 0.22d, 0.5d, 0.22d, 0.012d);
        world.spawnParticle(Particle.END_ROD, at.clone().add(0d, 1.35d, 0d), 2, 0.14d, 0.14d, 0.14d, 0.01d);
    }

    public static void reshapeMarkExplosion(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        double half = 0.34d;
        for (int i = 0; i < 8; i++) {
            Location p = at.clone().add(
                    ((i & 4) == 0 ? -1d : 1d) * half,
                    ((i & 2) == 0 ? -1d : 1d) * half,
                    ((i & 1) == 0 ? -1d : 1d) * half);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, CYAN_DUST);
        }
        for (int a = 0; a < 8; a++) {
            for (int b = a + 1; b < 8; b++) {
                int diff = a ^ b;
                if (diff != 1 && diff != 2 && diff != 4) {
                    continue;
                }
                double midX = (((a & 4) == 0 ? -1d : 1d) + ((b & 4) == 0 ? -1d : 1d)) * half * 0.5d;
                double midY = (((a & 2) == 0 ? -1d : 1d) + ((b & 2) == 0 ? -1d : 1d)) * half * 0.5d;
                double midZ = (((a & 1) == 0 ? -1d : 1d) + ((b & 1) == 0 ? -1d : 1d)) * half * 0.5d;
                world.spawnParticle(Particle.DUST, at.clone().add(midX, midY, midZ), 1, 0d, 0d, 0d, 0d, BLUE_DUST);
            }
        }
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at, 14, 0.35d, 0.35d, 0.35d, 0.05d, BLUE_TO_PURPLE);
        world.spawnParticle(Particle.DUST, at, 5, 0.45d, 0.45d, 0.45d, 0.02d, PURPLE_DUST);
        world.spawnParticle(Particle.DUST, at, 2, 0.3d, 0.3d, 0.3d, 0d, RED_DUST);
    }

    // ===== 常驻与进化 =====

    public static void auraTick(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location ground = at.clone().add(0d, 0.06d, 0d);
        ring(world, ground, AURA_RADIUS, 32, DEEP_PURPLE_DUST, 0d);
        ring(world, ground.clone().add(0d, 0.5d, 0d), AURA_RADIUS * 0.985d, 20, PURPLE_DUST, 0d);
        for (int i = 0; i < 8; i++) {
            double a = i * (Math.PI / 4d);
            double cos = Math.cos(a);
            double sin = Math.sin(a);
            for (int h = 0; h < 3; h++) {
                Location p = ground.clone().add(cos * AURA_RADIUS, 0.3d + h * 0.5d, sin * AURA_RADIUS);
                world.spawnParticle(Particle.DUST, p, 1, 0.08d, 0.02d, 0.08d, 0d, DEEP_PURPLE_DUST);
            }
        }
        world.spawnParticle(Particle.DUST, at, 8, AURA_RADIUS / 3.5d, 0.35d, AURA_RADIUS / 3.5d, 0.002d, DEEP_PURPLE_DUST);
        for (int i = 0; i < 4; i++) {
            double a = i * (Math.PI / 2d) + 0.4d;
            Location p = ground.clone().add(Math.cos(a) * AURA_RADIUS, 0.15d, Math.sin(a) * AURA_RADIUS);
            world.spawnParticle(Particle.SOUL, p, 1, 0.1d, 0.25d, 0.1d, 0.01d);
        }
    }

    public static void equipForge(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        ring(world, at.clone().add(0d, 0.15d, 0d), 0.9d, 16, BLUE_DUST, 0d);
        world.spawnParticle(Particle.ELECTRIC_SPARK, at, 10, 0.35d, 0.3d, 0.35d, 0.06d);
        world.spawnParticle(Particle.CRIT, at, 8, 0.3d, 0.3d, 0.3d, 0.12d);
        world.spawnParticle(Particle.DUST, at, 8, 0.3d, 0.35d, 0.3d, 0.02d, GOLD_DUST);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at.clone().add(0d, 0.6d, 0d),
                12, 0.3d, 0.5d, 0.3d, 0.04d, PURPLE_TO_CYAN);
        world.spawnParticle(Particle.DUST, at, 3, 0.4d, 0.2d, 0.4d, 0d, RED_DUST);
    }

    public static void evolutionFlash(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.0d, 0d);
        ring(world, at.clone().add(0d, 0.1d, 0d), 1.4d, 20, CYAN_DUST, 0d);
        ring(world, at.clone().add(0d, 0.5d, 0d), 2.4d, 28, BLUE_DUST, 0d);
        ring(world, at.clone().add(0d, 0.9d, 0d), 3.4d, 34, PURPLE_DUST, 0d);
        world.spawnParticle(Particle.FLASH, center, 1, 0d, 0d, 0d, 0d, FLASH_WHITE);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 44, 0.9d, 1.4d, 0.9d, 0.08d, PURPLE_TO_CYAN);
        for (int i = 0; i < 16; i++) {
            Location p = at.clone().add(0d, 0.2d + i * 0.28d, 0d);
            world.spawnParticle(Particle.DUST, p, 1, 0.2d, 0d, 0.2d, 0d, i % 2 == 0 ? CYAN_DUST : BLUE_DUST);
        }
        world.spawnParticle(Particle.END_ROD, center, 14, 0.5d, 0.9d, 0.5d, 0.05d);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 6, 0.4d, 0.7d, 0.4d, 0.06d);
        world.spawnParticle(Particle.DUST, at, 6, 0.5d, 0.3d, 0.5d, 0d, GOLD_DUST);
    }

    public static void quiverRestore(World world, Location at, boolean bloodTear) {
        if (world == null || at == null) {
            return;
        }
        Location mouth = at.clone().add(0d, 0.9d, 0d);
        ring(world, mouth, 0.55d, 14, BLUE_DUST, 0d);
        for (int i = 0; i < 10; i++) {
            double a = i * (Math.PI * 2d / 10d);
            double rr = 0.55d * (1d - i * 0.012d);
            Location p = mouth.clone().add(Math.cos(a) * rr, i * 0.07d, Math.sin(a) * rr);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? GOLD_DUST : BLUE_DUST);
        }
        world.spawnParticle(Particle.END_ROD, mouth.clone().add(0d, 0.25d, 0d), 5, 0.2d, 0.1d, 0.2d, -0.02d);
        world.spawnParticle(Particle.DUST, mouth, 6, 0.22d, 0.18d, 0.22d, -0.01d,
                bloodTear ? RED_DUST : GOLD_DUST);
        if (bloodTear) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, mouth, 12, 0.25d, 0.3d, 0.25d, 0.03d, BLUE_TO_RED);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, mouth, 3, 0.18d, 0.18d, 0.18d, 0.02d);
            world.spawnParticle(Particle.DUST, mouth, 4, 0.2d, 0.25d, 0.2d, 0d, RED_DUST);
        } else {
            world.spawnParticle(Particle.DUST, mouth, 4, 0.2d, 0.25d, 0.2d, 0d, CYAN_DUST);
        }
    }

    // ===== 受伤反馈 =====

    public static void damageSoul(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.0d, 0d);
        for (int s = 0; s < 3; s++) {
            double a = s * (Math.PI * 2d / 3d) + 0.35d;
            double ca = Math.cos(a);
            double sa = Math.sin(a);
            for (int i = 0; i < 4; i++) {
                double d = 0.18d + i * 0.16d;
                Location p = center.clone().add(ca * d, 0.12d * i - 0.1d, sa * d);
                world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d,
                        i % 2 == 0 ? PURPLE_DUST : DEEP_PURPLE_DUST);
            }
        }
        world.spawnParticle(Particle.SOUL, center, 4, 0.28d, 0.25d, 0.28d, 0.02d);
        world.spawnParticle(Particle.SCULK_SOUL, center, 2, 0.3d, 0.2d, 0.3d, 0.01d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 10, 0.3d, 0.3d, 0.3d, 0.04d, PURPLE_TO_CYAN);
    }

    public static void damageSante(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.0d, 0d);
        world.spawnParticle(Particle.END_ROD, center, 8, 0.35d, 0.35d, 0.35d, 0.06d);
        world.spawnParticle(Particle.DUST, center, 10, 0.4d, 0.4d, 0.4d, 0.02d, CYAN_DUST);
        world.spawnParticle(Particle.DUST, center, 6, 0.45d, 0.45d, 0.45d, 0.02d, BLUE_DUST);
        world.spawnParticle(Particle.ENCHANTED_HIT, center, 4, 0.3d, 0.3d, 0.3d, 0.05d);
        world.spawnParticle(Particle.DUST, center, 2, 0.35d, 0.35d, 0.35d, 0d, PURPLE_DUST);
    }

    // ===== 几何工具与引导环绕 =====

    /** 在水平面上按等角绘制粉尘圆环。 */
    private static void ring(World world, Location center, double radius, int points,
                             Particle.DustOptions dust, double extraY) {
        if (points <= 0 || radius <= 0d) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double a = i * (2d * Math.PI / points);
            Location p = center.clone().add(Math.cos(a) * radius, extraY, Math.sin(a) * radius);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, dust);
        }
    }

    /** 在空间中绘制带厚度回声的十字记号。 */
    private static void cross(World world, Location center, double arm, double step, Particle.DustOptions dust) {
        if (arm <= 0d || step <= 0d) {
            return;
        }
        int segments = Math.max(1, (int) Math.ceil(arm / step));
        for (int s = 0; s <= segments; s++) {
            double d = s * step;
            world.spawnParticle(Particle.DUST, center.clone().add(d, 0d, 0d), 1, 0d, 0d, 0d, 0d, dust);
            world.spawnParticle(Particle.DUST, center.clone().add(-d, 0d, 0d), 1, 0d, 0d, 0d, 0d, dust);
            world.spawnParticle(Particle.DUST, center.clone().add(0d, d, 0d), 1, 0d, 0d, 0d, 0d, dust);
            world.spawnParticle(Particle.DUST, center.clone().add(0d, -d, 0d), 1, 0d, 0d, 0d, 0d, dust);
        }
        for (int s = 1; s <= 2; s++) {
            double y = arm * (0.35d + 0.3d * s);
            world.spawnParticle(Particle.DUST, center.clone().add(0.1d, y, 0d), 1, 0d, 0d, 0d, 0d, dust);
            world.spawnParticle(Particle.DUST, center.clone().add(-0.1d, -y, 0d), 1, 0d, 0d, 0d, 0d, dust);
        }
    }

    /** 在两条半轴张成的平面内绘制菱形薄片外框。 */
    private static void diamondSheet(World world, Location center, Vector axisA, Vector axisB,
                                     double halfA, double halfB, double step, Particle.DustOptions dust) {
        if (halfA <= 0d || halfB <= 0d || step <= 0d) {
            return;
        }
        double[][] vertices = {{0d, halfB}, {halfA, 0d}, {0d, -halfB}, {-halfA, 0d}};
        for (int edge = 0; edge < vertices.length; edge++) {
            double ax = vertices[edge][0];
            double ay = vertices[edge][1];
            double bx = vertices[(edge + 1) % vertices.length][0];
            double by = vertices[(edge + 1) % vertices.length][1];
            double length = Math.hypot(bx - ax, by - ay);
            int segments = Math.max(2, (int) Math.ceil(length / step));
            for (int i = 0; i <= segments; i++) {
                double f = i / (double) segments;
                Location p = center.clone()
                        .add(axisA.clone().multiply(ax + (bx - ax) * f))
                        .add(axisB.clone().multiply(ay + (by - ay) * f));
                world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, dust);
            }
        }
    }

    public static void forgetOpenOrbit(World world, Location at, int tick) {
        if (world == null || at == null) {
            return;
        }
        for (int corner = 0; corner < 4; corner++) {
            double angle = tick * 0.32d + corner * (Math.PI / 2d);
            double radius = 0.95d;
            double rise = 0.15d + ((tick * 0.09d) + corner * 0.55d) % 2.3d;
            Location point = at.clone().add(Math.cos(angle) * radius, rise, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, point, 2, 0.05d, 0.05d, 0.05d, 0d, BLUE_DUST);
            world.spawnParticle(Particle.END_ROD, point, 1, 0.02d, 0.04d, 0.02d, 0.01d);
        }
        world.spawnParticle(Particle.DUST, at.clone().add(0d, 0.05d, 0d), 10, 0.85d, 0.04d, 0.85d, 0d, CYAN_DUST);
    }

    public static void forgetCloseOrbit(World world, Location at, int tick) {
        if (world == null || at == null) {
            return;
        }
        for (int corner = 0; corner < 4; corner++) {
            double angle = -tick * 0.46d + corner * (Math.PI / 2d);
            double radius = 0.95d - 0.05d * corner;
            double rise = 0.1d + ((tick * 0.13d) + corner * 0.5d) % 2.6d;
            Location point = at.clone().add(Math.cos(angle) * radius, rise, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, point, 2, 0.05d, 0.05d, 0.05d, 0d, BLUE_DUST);
            world.spawnParticle(Particle.END_ROD, point, 1, 0.02d, 0.04d, 0.02d, 0.012d);
        }
        world.spawnParticle(Particle.DUST, at.clone().add(0d, 0.05d, 0d), 8, 0.8d, 0.04d, 0.8d, 0d, PURPLE_DUST);
    }

    public static void reshapeAura(World world, Location at, int tick) {
        if (world == null || at == null) {
            return;
        }
        for (int i = 0; i < 6; i++) {
            double angle = tick * 0.25d + i * (Math.PI / 3d);
            double radius = (i % 2 == 0) ? 1.55d : 1.15d;
            double height = 0.55d + (i % 3) * 0.5d;
            Location point = at.clone().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, point, 2, 0.04d, 0.04d, 0.04d, 0d, PURPLE_DUST);
        }
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, at.clone().add(0d, 0.8d, 0d), 3, 0.9d, 0.7d, 0.9d, 0.005d);
        world.spawnParticle(Particle.DUST, at.clone().add(0d, 0.1d, 0d), 8, 1.1d, 0.08d, 1.1d, 0d, PURPLE_DUST);
    }
}
