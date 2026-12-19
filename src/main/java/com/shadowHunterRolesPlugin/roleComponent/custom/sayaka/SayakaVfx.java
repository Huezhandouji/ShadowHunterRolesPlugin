package com.shadowHunterRolesPlugin.roleComponent.custom.sayaka;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

/** 「芹泽沙耶香」的静态粒子特效工具，采用黑红影尘主题并按充能层数分档增强表现，所有带数据参数的粒子均走末位 data 重载。 */
public final class SayakaVfx {

    private SayakaVfx() {
    }

    // ===== 主题色与粉尘 =====

    public static final Particle.DustOptions BLACK_DUST = new Particle.DustOptions(Color.fromRGB(18, 4, 8), 1.4f);

    public static final Particle.DustOptions RED_DUST = new Particle.DustOptions(Color.fromRGB(214, 16, 28), 1.1f);

    public static final Particle.DustOptions DEEP_RED_DUST = new Particle.DustOptions(Color.fromRGB(120, 4, 12), 1.2f);

    public static final Particle.DustTransition CRIMSON =
            new Particle.DustTransition(Color.fromRGB(20, 0, 4), Color.fromRGB(236, 26, 36), 1.6f);

    public static final Particle.DustOptions MOTE_RED_DUST =
            new Particle.DustOptions(Color.fromRGB(255, 40, 48), 0.9f);

    public static final Color FLASH_RED = Color.fromRGB(255, 72, 84);

    public static final double IAI_CHARGE_HEIGHT = 0.5d;

    // ===== 失衡与爆发 =====

    public static void imbalanceHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 5, 0.25d, 0.25d, 0.25d, 0.02d, BLACK_DUST);
        world.spawnParticle(Particle.DUST, at, 4, 0.3d, 0.3d, 0.3d, 0.02d, RED_DUST);
    }

    public static void imbalanceDecay(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.SQUID_INK, at, 3, 0.22d, 0.28d, 0.22d, -0.06d);
        world.spawnParticle(Particle.DUST, at.clone().add(0d, -0.35d, 0d), 3,
                0.2d, 0.15d, 0.2d, 0d, DEEP_RED_DUST);
        world.spawnParticle(Particle.DUST, at, 2, 0.3d, 0.35d, 0.3d, 0d, BLACK_DUST);
    }

    public static void burstErupt(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at, 40, 0.5d, 0.7d, 0.5d, 0.06d, CRIMSON);
        world.spawnParticle(Particle.LARGE_SMOKE, at, 18, 0.45d, 0.6d, 0.45d, 0.02d);
        world.spawnParticle(Particle.SQUID_INK, at, 12, 0.4d, 0.5d, 0.4d, 0.05d);
        ring(world, at, 2.2d, 22, RED_DUST, 0.1d);
        ring(world, at.clone().add(0d, 1.0d, 0d), 1.4d, 16, BLACK_DUST, 0d);
    }

    public static void burstBlast(World world, Location center, double radius) {
        if (world == null || center == null) {
            return;
        }
        double r = Math.max(0.5d, radius);
        Location ground = center.clone().add(0d, 0.15d, 0d);
        ring(world, ground, r, 30, RED_DUST, 0d);
        ring(world, ground.clone().add(0d, 0.35d, 0d), r * 0.66d, 22, BLACK_DUST, 0d);
        ring(world, ground.clone().add(0d, 0.7d, 0d), r * 0.36d, 16, RED_DUST, 0d);
        for (int i = 0; i < 18; i++) {
            double a = (i / 18d) * Math.PI * 2d;
            double rr = r * (0.25d + 0.75d * ((i % 5) / 4d));
            Location p = ground.clone().add(Math.cos(a) * rr, 0.15d + (i % 4) * 0.45d, Math.sin(a) * rr);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? DEEP_RED_DUST : BLACK_DUST);
        }
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, ground.clone().add(0d, 0.5d, 0d),
                26, r / 2.2d, 0.5d, r / 2.2d, 0.05d, CRIMSON);
        world.spawnParticle(Particle.LARGE_SMOKE, ground.clone().add(0d, 0.4d, 0d),
                10, r / 2.6d, 0.35d, r / 2.6d, 0.02d);
    }

    public static void burstAura(World world, Location at, int phase) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.0d, 0d);
        double angle = (phase % 40) * (Math.PI / 20d);
        for (int i = 0; i < 4; i++) {
            double a = angle + i * (Math.PI / 2d);
            Location p = center.clone().add(Math.cos(a) * 0.9d, 0d, Math.sin(a) * 0.9d);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? RED_DUST : BLACK_DUST);
        }
        world.spawnParticle(Particle.SMOKE, center, 1, 0.35d, 0.4d, 0.35d, 0.005d);
    }

    public static void burstDrain(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        ring(world, at.clone().add(0d, 0.2d, 0d), 1.1d, 12, RED_DUST, 0d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at.clone().add(0d, 1.0d, 0d),
                6, 0.3d, 0.4d, 0.3d, 0.01d, CRIMSON);
    }

    public static void allyBless(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at.clone().add(0d, 1.2d, 0d), 3, 0.3d, 0.4d, 0.3d, 0d, RED_DUST);
    }

    // ===== 回血追猎粒子 =====

    public static void healthMoteTrail(World world, Location at, int seed) {
        if (world == null || at == null) {
            return;
        }
        Location p = at.clone();
        world.spawnParticle(Particle.DUST, p, 1, 0.02d, 0.02d, 0.02d, 0d, MOTE_RED_DUST);
        if ((seed & 1) == 0) {
            world.spawnParticle(Particle.SMOKE, p, 1, 0.02d, 0.02d, 0.02d, 0.002d);
        }
    }

    public static void healthMoteArrive(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.0d, 0d);
        world.spawnParticle(Particle.DUST, center, 6, 0.28d, 0.35d, 0.28d, 0.02d, RED_DUST);
        world.spawnParticle(Particle.HEART, center, 1, 0.1d, 0.1d, 0.1d, 0d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 4, 0.2d, 0.25d, 0.2d, 0.01d, CRIMSON);
    }

    // ===== 主武器与居合 =====

    public static void chargeLoad(World world, Location at, Vector dir, int level) {
        if (world == null || at == null) {
            return;
        }
        Location front = at.clone().add(dir.clone().multiply(0.8d));
        int n = 6 + 4 * Math.max(1, Math.min(3, level));
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, front, n, 0.25d, 0.3d, 0.25d, 0.03d, CRIMSON);
        world.spawnParticle(Particle.SQUID_INK, front, 4, 0.2d, 0.2d, 0.2d, 0.02d);
    }

    public static void chargeConsumed(World world, Location at, int level) {
        if (world == null || at == null) {
            return;
        }
        int lv = Math.max(1, Math.min(3, level));
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at, 6 + 6 * lv,
                0.35d + 0.1d * lv, 0.35d, 0.35d + 0.1d * lv, 0.05d, CRIMSON);
        if (lv >= 3) {
            ring(world, at, 1.6d, 18, RED_DUST, 0d);
        }
    }

    public static void stanceToggle(World world, Location at, boolean toSheathed) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at.clone().add(0d, 1.0d, 0d), 10, 0.5d, 0.5d, 0.5d, 0.01d,
                toSheathed ? BLACK_DUST : RED_DUST);
        world.spawnParticle(Particle.SMOKE, at.clone().add(0d, 0.6d, 0d), 6, 0.4d, 0.3d, 0.4d, 0.01d);
    }

    // ===== 居合蓄力 =====

    /** 在腰线以下绘制随蓄力进度收束的环绕影尘螺旋，避免遮挡第一人称视线。 */
    public static void iaiCharge(World world, Location at, double progress, int phase) {
        if (world == null || at == null) {
            return;
        }
        double p = clamp01(progress);
        Location center = at.clone().add(0d, IAI_CHARGE_HEIGHT, 0d);
        int arms = 2 + (int) Math.round(p * 2);          
        double radius = 0.7d - 0.2d * p;                 
        int perArm = 1 + (int) Math.round(p);            
        for (int arm = 0; arm < arms; arm++) {
            double base = phase * 0.26d + arm * (2d * Math.PI / arms);
            for (int i = 0; i < perArm; i++) {
                double a = base + i * 0.2d;
                double y = -0.45d + p * 0.45d + 0.1d * Math.sin(a * 1.7d);
                Location pnt = center.clone().add(Math.cos(a) * radius, y, Math.sin(a) * radius);
                world.spawnParticle(Particle.DUST, pnt, 1, 0d, 0d, 0d, 0d,
                        i % 2 == 0 ? RED_DUST : BLACK_DUST);
            }
        }
        if (p > 0.6d) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 2 + (int) Math.round(p * 2),
                    0.2d, 0.25d, 0.2d, 0.01d, CRIMSON);
        }
    }

    /** 在贴地高度绘制居合蓄满光环提示，不使用全屏白闪。 */
    public static void iaiReady(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        ring(world, at.clone().add(0d, 0.08d, 0d), 1.35d, 20, RED_DUST, 0d);
        ring(world, at.clone().add(0d, 0.30d, 0d), 0.85d, 14, BLACK_DUST, 0d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at.clone().add(0d, 0.3d, 0d),
                14, 0.35d, 0.18d, 0.35d, 0.02d, CRIMSON);
        world.spawnParticle(Particle.CRIT, at.clone().add(0d, 0.4d, 0d),
                6, 0.4d, 0.18d, 0.4d, 0.06d);
    }

    // ===== 拔刀与居合斩击 =====

    public static void drawnSlash(World world, Location at, int level) {
        if (world == null || at == null) {
            return;
        }
        int lv = clampLevel(level);
        world.spawnParticle(Particle.SWEEP_ATTACK, at, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.DUST, at, 6 + 4 * lv, 0.4d, 0.3d, 0.4d, 0.03d, RED_DUST);
        if (lv >= 1) {
            world.spawnParticle(Particle.SQUID_INK, at, 2 + 2 * lv, 0.3d, 0.3d, 0.3d, 0.02d);
            ring(world, at, 0.9d + 0.2d * lv, 12 + 4 * lv, lv >= 3 ? RED_DUST : DEEP_RED_DUST, 0d);
        }
        if (lv >= 2) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at, 8 + 4 * lv,
                    0.45d, 0.4d, 0.45d, 0.05d, CRIMSON);
            world.spawnParticle(Particle.LARGE_SMOKE, at, 3 + lv, 0.4d, 0.35d, 0.4d, 0.01d);
        }
        if (lv >= 3) {
            world.spawnParticle(Particle.FLASH, at, 1, 0d, 0d, 0d, 0d, FLASH_RED);
            world.spawnParticle(Particle.CRIT, at, 10, 0.6d, 0.5d, 0.6d, 0.12d);
            ring(world, at, 2.0d, 22, BLACK_DUST, 0d);
            ring(world, at.clone().add(0d, 0.5d, 0d), 1.25d, 16, RED_DUST, 0d);
        }
    }

    public static void iaiSlash(World world, Location from, Location to, boolean defensive, int level) {
        if (world == null || from == null || to == null) {
            return;
        }
        int lv = clampLevel(level);
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 1.0E-4d) {
            return;
        }
        Vector flat = new Vector(delta.getX(), 0d, delta.getZ());
        Vector side = flat.lengthSquared() < 1.0E-6d
                ? new Vector(0d, 0d, 1d)
                : new Vector(-flat.getZ(), 0d, flat.getX()).normalize();
        Vector step = delta.clone().multiply(1d / Math.max(1d, length * 2d));
        int points = (int) Math.ceil(length * 2d);
        int perPoint = (defensive ? 2 : 1) + lv;
        for (int i = 0; i <= points; i++) {
            Location p = from.clone().add(step.clone().multiply(i)).add(0d, 1.0d, 0d);
            world.spawnParticle(Particle.DUST, p, perPoint, 0.06d, 0.08d, 0.06d, 0d,
                    defensive ? RED_DUST : DEEP_RED_DUST);
            if (i % 2 == 0) {
                world.spawnParticle(Particle.DUST, p.clone().add(side.clone().multiply(0.22d)),
                        1, 0d, 0d, 0d, 0d, BLACK_DUST);
                world.spawnParticle(Particle.DUST, p.clone().add(side.clone().multiply(-0.22d)),
                        1, 0d, 0d, 0d, 0d, BLACK_DUST);
            }
            if (i % 4 == 0) {
                world.spawnParticle(Particle.CRIT, p.clone().add(0d, 0.15d, 0d), 2, 0.12d, 0.15d, 0.12d, 0.05d);
            }
        }
        world.spawnParticle(Particle.SWEEP_ATTACK, to.clone().add(0d, 1.0d, 0d),
                (defensive ? 2 : 1) + (lv >= 2 ? 1 : 0), 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, from.clone().add(0d, 1d, 0d),
                10 + 4 * lv, 0.28d, 0.35d, 0.28d, 0.04d, CRIMSON);
        if (lv >= 3) {
            world.spawnParticle(Particle.FLASH, to.clone().add(0d, 1.0d, 0d), 1, 0d, 0d, 0d, 0d, FLASH_RED);
            world.spawnParticle(Particle.CRIT, to.clone().add(0d, 1.0d, 0d), 12, 0.5d, 0.4d, 0.5d, 0.1d);
            ring(world, to.clone().add(0d, 1.0d, 0d), 1.8d, 20, RED_DUST, 0d);
        }
    }

    public static void iaiHit(World world, Location at, int level) {
        if (world == null || at == null) {
            return;
        }
        int lv = clampLevel(level);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at, 18 + 6 * lv,
                0.45d, 0.5d, 0.45d, 0.06d, CRIMSON);
        world.spawnParticle(Particle.SQUID_INK, at, 8 + 2 * lv, 0.4d, 0.45d, 0.4d, 0.04d);
        world.spawnParticle(Particle.CRIT, at, 12 + 4 * lv, 0.5d, 0.5d, 0.5d, 0.14d);
        ring(world, at.clone().add(0d, 0.1d, 0d), 1.2d + 0.2d * lv, 18, RED_DUST, 0d);
        ring(world, at.clone().add(0d, 0.55d, 0d), 0.8d, 12, BLACK_DUST, 0d);
        if (lv >= 2) {
            world.spawnParticle(Particle.FLASH, at, 1, 0d, 0d, 0d, 0d, FLASH_RED);
        }
    }

    public static void aoeCleave(World world, Location center, double radius, int level) {
        if (world == null || center == null) {
            return;
        }
        int lv = clampLevel(level);
        ring(world, center.clone().add(0d, 0.2d, 0d), radius, 24, RED_DUST, 0d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 14 + 4 * lv,
                radius / 2d, 0.4d, radius / 2d, 0.04d, CRIMSON);
        if (lv >= 2) {
            ring(world, center.clone().add(0d, 0.45d, 0d), radius * 0.7d, 20, BLACK_DUST, 0d);
        }
        if (lv >= 3) {
            world.spawnParticle(Particle.FLASH, center.clone().add(0d, 0.6d, 0d), 1, 0d, 0d, 0d, 0d, FLASH_RED);
            world.spawnParticle(Particle.CRIT, center, 10, radius / 2.4d, 0.35d, radius / 2.4d, 0.1d);
        }
    }

    public static void immuneShield(World world, Location at, int phase) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.0d, 0d);
        double angle = (phase % 30) * (Math.PI / 15d);
        for (int i = 0; i < 6; i++) {
            double a = angle + i * (Math.PI / 3d);
            world.spawnParticle(Particle.DUST, center.clone().add(Math.cos(a) * 0.75d, 0.15d * Math.sin(a * 2d), Math.sin(a) * 0.75d),
                    1, 0d, 0d, 0d, 0d, RED_DUST);
        }
    }

    // ===== 影稳态榴弹 =====

    public static void grenadeTrail(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.SMOKE, at, 2, 0.08d, 0.08d, 0.08d, 0.005d);
        world.spawnParticle(Particle.DUST, at, 2, 0.1d, 0.1d, 0.1d, 0d, DEEP_RED_DUST);
        world.spawnParticle(Particle.CRIT, at, 1, 0.05d, 0.05d, 0.05d, 0.01d);
    }

    public static void grenadeMuzzle(World world, Location eye, Vector dir) {
        if (world == null || eye == null) {
            return;
        }
        Vector forward = dir == null ? new Vector(0d, 0d, 1d) : dir.clone().normalize();
        Location muzzle = eye.clone().add(forward.clone().multiply(0.9d));
        Location back = eye.clone().add(forward.clone().multiply(-0.2d));
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, muzzle, 12, 0.18d, 0.18d, 0.18d, 0.06d, CRIMSON);
        world.spawnParticle(Particle.LARGE_SMOKE, back, 8, 0.22d, 0.18d, 0.22d, 0.05d);
        world.spawnParticle(Particle.SQUID_INK, back, 5, 0.18d, 0.15d, 0.18d, 0.04d);
        world.spawnParticle(Particle.CRIT, muzzle, 10, 0.16d, 0.16d, 0.16d, 0.2d);
        world.spawnParticle(Particle.ELECTRIC_SPARK, muzzle, 4, 0.12d, 0.12d, 0.12d, 0.08d);
    }

    public static void grenadeExplode(World world, Location at, double radius) {
        if (world == null || at == null) {
            return;
        }
        double r = Math.max(0.5d, radius);
        Location ground = at.clone().add(0d, 0.12d, 0d);
        world.spawnParticle(Particle.FLASH, at.clone().add(0d, 0.6d, 0d), 1, 0d, 0d, 0d, 0d, FLASH_RED);
        world.spawnParticle(Particle.SONIC_BOOM, at.clone().add(0d, 0.4d, 0d), 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at, 42, r / 2.4d, 0.7d, r / 2.4d, 0.09d, CRIMSON);
        world.spawnParticle(Particle.LARGE_SMOKE, at, 22, r / 3.0d, 0.6d, r / 3.0d, 0.04d);
        world.spawnParticle(Particle.SQUID_INK, at, 14, r / 3.4d, 0.5d, r / 3.4d, 0.06d);
        world.spawnParticle(Particle.CRIT, at, 16, r / 2.6d, 0.5d, r / 2.6d, 0.14d);
        ring(world, ground, r, 34, RED_DUST, 0d);
        ring(world, ground.clone().add(0d, 0.25d, 0d), r * 0.62d, 26, DEEP_RED_DUST, 0d);
        ring(world, ground.clone().add(0d, 0.5d, 0d), r * 0.3d, 18, BLACK_DUST, 0d);
        for (int i = 0; i < 16; i++) {
            double a = (i / 16d) * Math.PI * 2d;
            double rr = r * (0.2d + 0.55d * ((i % 4) / 3d));
            Location p = ground.clone().add(Math.cos(a) * rr, 0.2d + (i % 3) * 0.55d, Math.sin(a) * rr);
            world.spawnParticle(Particle.CLOUD, p, 1, 0d, 0.02d, 0d, 0.01d);
        }
    }

    public static void fieldRing(World world, Location center, double radius, int phase) {
        if (world == null || center == null) {
            return;
        }
        int points = 20;
        int offset = Math.floorMod(phase * 2, points);
        for (int i = 0; i < 6; i++) {
            double a = ((i + offset) % points) * (2d * Math.PI / points);
            Location p = center.clone().add(Math.cos(a) * radius, 0.12d, Math.sin(a) * radius);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? DEEP_RED_DUST : BLACK_DUST);
        }
        world.spawnParticle(Particle.SMOKE, center.clone().add(0d, 0.3d, 0d), 1, radius / 2d, 0.1d, radius / 2d, 0.002d);
    }

    public static void fieldTickFlash(World world, Location center, double radius) {
        if (world == null || center == null) {
            return;
        }
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center.clone().add(0d, 0.4d, 0d),
                14, radius / 2.4d, 0.2d, radius / 2.4d, 0.01d, CRIMSON);
    }

    public static void fieldSelfBuff(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at.clone().add(0d, 1.0d, 0d), 4, 0.3d, 0.5d, 0.3d, 0.01d, RED_DUST);
        world.spawnParticle(Particle.ENCHANTED_HIT, at.clone().add(0d, 1.2d, 0d), 2, 0.2d, 0.3d, 0.2d, 0.01d);
    }

    // ===== 瞬影连斩与剑刃风暴 =====

    public static void dashTrail(World world, Location from, Location to, int level) {
        if (world == null || from == null || to == null) {
            return;
        }
        int lv = clampLevel(level);
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 1.0E-4d) {
            return;
        }
        Vector step = delta.clone().multiply(1d / Math.max(1d, length * 1.5d));
        int points = (int) Math.ceil(length * 1.5d);
        for (int i = 0; i <= points; i++) {
            Location p = from.clone().add(step.clone().multiply(i)).add(0d, 1.0d, 0d);
            world.spawnParticle(Particle.DUST, p, 1, 0.05d, 0.08d, 0.05d, 0d, RED_DUST);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.SQUID_INK, p, 1, 0.05d, 0.05d, 0.05d, 0.01d);
            }
            if (lv >= 2 && i % 2 == 0) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, p, 1, 0.04d, 0.04d, 0.04d, 0d, CRIMSON);
            }
        }
        if (lv >= 3) {
            world.spawnParticle(Particle.SWEEP_ATTACK, to.clone().add(0d, 1.0d, 0d), 2, 0.3d, 0.2d, 0.3d, 0d);
            world.spawnParticle(Particle.CRIT, to.clone().add(0d, 1.0d, 0d), 8, 0.4d, 0.3d, 0.4d, 0.08d);
        }
    }

    public static void blink(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        world.spawnParticle(Particle.SQUID_INK, from.clone().add(0d, 1d, 0d), 12, 0.3d, 0.5d, 0.3d, 0.03d);
        world.spawnParticle(Particle.DUST, from.clone().add(0d, 1d, 0d), 8, 0.3d, 0.5d, 0.3d, 0.02d, BLACK_DUST);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, to.clone().add(0d, 1d, 0d), 16, 0.35d, 0.5d, 0.35d, 0.05d, CRIMSON);
    }

    public static void stormStage(World world, Location at, double radius, int stage) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.0d, 0d);
        world.spawnParticle(Particle.SWEEP_ATTACK, center, 3, 0.6d, 0.3d, 0.6d, 0d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 26 + 8 * Math.max(0, stage),
                radius / 2.4d, 0.5d, radius / 2.4d, 0.06d, CRIMSON);
        world.spawnParticle(Particle.LARGE_SMOKE, center, 10, radius / 3.4d, 0.4d, radius / 3.4d, 0.03d);
        ring(world, at.clone().add(0d, 0.2d, 0d), radius * 0.8d, 28, RED_DUST, 0d);
    }

    public static void stormFinal(World world, Location at, double radius) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at.clone().add(0d, 1d, 0d),
                60, radius / 2.2d, 1.0d, radius / 2.2d, 0.08d, CRIMSON);
        world.spawnParticle(Particle.SQUID_INK, at.clone().add(0d, 1d, 0d),
                40, radius / 2.6d, 0.8d, radius / 2.6d, 0.06d);
        world.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0d, 0.5d, 0d),
                24, radius / 2.8d, 0.4d, radius / 2.8d, 0.02d);
        ring(world, at.clone().add(0d, 0.2d, 0d), radius, 36, BLACK_DUST, 0d);
    }

    // ===== 大招锁定提示 =====

    public static void stormLock(World world, Location at, int phase, int seed) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.05d, 0d);
        diamond(world, center, 0.95d, phase * 0.13d + seed * 1.7d, phase * 0.27d + seed, RED_DUST);
        diamond(world, center, 0.8d, -phase * 0.11d + seed * 0.9d + Math.PI, -phase * 0.23d + seed * 2.1d, BLACK_DUST);
    }

    public static void stormLockOn(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.05d, 0d);
        ring(world, at.clone().add(0d, 0.15d, 0d), 1.25d, 18, RED_DUST, 0d);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 14, 0.3d, 0.4d, 0.3d, 0.02d, CRIMSON);
        world.spawnParticle(Particle.CRIT, center, 6, 0.35d, 0.35d, 0.35d, 0.04d);
    }

    // ===== 笼手与几何工具 =====

    public static void chargeStored(World world, Location at, boolean fromBurst) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.0d, 0d);
        world.spawnParticle(Particle.DUST, center, fromBurst ? 14 : 8, 0.4d, 0.5d, 0.4d, 0.02d, RED_DUST);
        world.spawnParticle(Particle.SQUID_INK, center, fromBurst ? 8 : 4, 0.3d, 0.4d, 0.3d, 0.02d);
        if (fromBurst) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 10, 0.3d, 0.5d, 0.3d, 0.04d, CRIMSON);
        }
    }

    private static void diamond(World world, Location center, double size,
                                double yaw, double roll, Particle.DustOptions option) {
        double cosYaw = Math.cos(yaw);
        double sinYaw = Math.sin(yaw);
        double cosRoll = Math.cos(roll);
        double sinRoll = Math.sin(roll);
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI / 4d * i;
            double scale = (i % 2 == 0) ? size : size * 0.7071067811865476d;
            double lx = Math.cos(angle) * scale;
            double ly = Math.sin(angle) * scale;
            double rx = lx * cosRoll - ly * sinRoll;
            double ry = lx * sinRoll + ly * cosRoll;
            double wx = rx * cosYaw;
            double wz = -rx * sinYaw;
            world.spawnParticle(Particle.DUST, center.clone().add(wx, ry, wz), 1, 0d, 0d, 0d, 0d, option);
        }
    }

    private static void ring(World world, Location center, double radius, int points, Particle.DustOptions option,
                             double extraY) {
        for (int i = 0; i < points; i++) {
            double a = i * (2d * Math.PI / points);
            Location p = center.clone().add(Math.cos(a) * radius, extraY, Math.sin(a) * radius);
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d, option);
        }
    }

    public static double clamp01(double value) {
        if (Double.isNaN(value)) {
            return 0d;
        }
        return Math.max(0d, Math.min(1d, value));
    }

    public static int clampLevel(int level) {
        return Math.max(0, Math.min(3, level));
    }
}
