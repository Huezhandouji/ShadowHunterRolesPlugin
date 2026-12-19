package com.shadowHunterRolesPlugin.roleComponent.custom.lin;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

/** 「林」的静态粒子特效工具，涵盖铁血镇压者、开普勒装置、殉道、三重打击、影袭与透骨钉特效。 */
public final class LinVfx {

    private LinVfx() {
    }

    // ===== 主题色 =====

    public static final Color LIN_PURPLE = Color.fromRGB(150, 60, 220);

    public static final Color LIN_PURPLE_BRIGHT = Color.fromRGB(205, 130, 255);

    public static final Color LIN_HOLY_WHITE = Color.fromRGB(255, 255, 255);

    public static final Color LIN_TOTEM_GREEN = Color.fromRGB(120, 230, 140);

    public static final Color LIN_QUARTZ_WHITE = Color.fromRGB(245, 245, 235);

    public static final Color LIN_RAIL_WHITE = Color.fromRGB(240, 242, 248);

    public static final Color LIN_RAIL_GRAY = Color.fromRGB(140, 146, 158);

    private static final float SIZE_MAIN = 1.2f;
    private static final float SIZE_SUB = 0.9f;

    // ===== 铁血镇压者 =====

    /** 绘制命中点向外扩散的紫色打击粉尘粒子。 */
    public static void ironBloodHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 12, 0.35d, 0.35d, 0.35d, 0d,
                new Particle.DustOptions(LIN_PURPLE, SIZE_MAIN));
        world.spawnParticle(Particle.DUST, at, 6, 0.22d, 0.22d, 0.22d, 0d,
                new Particle.DustOptions(LIN_PURPLE_BRIGHT, SIZE_SUB));
        world.spawnParticle(Particle.CRIT, at, 4, 0.2d, 0.2d, 0.2d, 0.05d);
    }

    // ===== 开普勒装置 =====

    /** 绘制能量转化时缓缓升腾的不死图腾粒子。 */
    public static void keplerConvert(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, at.clone().add(0d, 0.2d, 0d),
                2, 0.25d, 0.05d, 0.25d, 0.012d);
    }

    /** 绘制能量充裕时脚下的不死图腾踪迹粒子。 */
    public static void keplerFootprint(World world, Location at, double phase) {
        if (world == null || at == null) {
            return;
        }
        final int points = 4;
        final double radius = 0.75d;
        for (int i = 0; i < points; i++) {
            double angle = phase + (Math.PI * 2d / points) * i;
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            world.spawnParticle(Particle.TOTEM_OF_UNDYING,
                    at.clone().add(x, 0.08d, z), 1, 0d, 0d, 0d, 0d);
        }
    }

    // ===== 殉道 =====

    /** 在玩家身后的竖直平面上绘制 4 格高的白色十字架，朝向随玩家水平视线端正立起。 */
    public static void martyrCross(World world, Location center, Vector facing) {
        if (world == null || center == null) {
            return;
        }
        Vector forward = horizontalUnit(facing);
        Vector back = forward.clone().multiply(-1d);
        Vector side = new Vector(-forward.getZ(), 0d, forward.getX());

        Location base = center.clone().add(back.clone().multiply(CROSS_DISTANCE));

        for (double y = 0d; y <= CROSS_HEIGHT; y += CROSS_STEP) {
            Location point = base.clone().add(0d, y, 0d);
            world.spawnParticle(Particle.DUST, point, 2, 0.06d, 0.06d, 0.06d, 0d,
                    new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_MAIN));
        }
        double armY = CROSS_HEIGHT * CROSS_ARM_RATIO;
        for (double x = -CROSS_ARM; x <= CROSS_ARM; x += CROSS_STEP) {
            Location point = base.clone().add(side.clone().multiply(x)).add(0d, armY, 0d);
            world.spawnParticle(Particle.DUST, point, 2, 0.06d, 0.06d, 0.06d, 0d,
                    new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_MAIN));
        }
        world.spawnParticle(Particle.END_ROD, base.clone().add(0d, CROSS_HEIGHT, 0d), 6, 0.1d, 0.1d, 0.1d, 0.01d);
    }

    public static void martyrBurst(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        Location at = center.clone().add(0d, 1d, 0d);
        world.spawnParticle(Particle.EXPLOSION, at, 3, 0.6d, 0.7d, 0.6d, 0d);
        world.spawnParticle(Particle.DUST, at, 40, 0.7d, 0.9d, 0.7d, 0.08d,
                new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_MAIN));
        world.spawnParticle(Particle.END_ROD, at, 24, 0.6d, 0.8d, 0.6d, 0.14d);
    }

    public static final double CROSS_HEIGHT = 4.0d;

    private static final double CROSS_DISTANCE = 0.8d;

    private static final double CROSS_ARM = 1.2d;

    private static final double CROSS_ARM_RATIO = 0.62d;

    private static final double CROSS_STEP = 0.22d;

    // ===== 三重打击 =====

    /** 绘制三重打击命中时的暴击星芒与白色石英尘。 */
    public static void tripleStrikeBurst(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.CRIT, at, 18, 0.35d, 0.35d, 0.35d, 0.12d);
        world.spawnParticle(Particle.DUST, at, 12, 0.35d, 0.35d, 0.35d, 0.04d,
                new Particle.DustOptions(LIN_QUARTZ_WHITE, SIZE_MAIN));
    }

    /** 在玩家身体中部绘制不死图腾扩散粒子。 */
    public static void tripleStrikeTotemBurst(World world, Location bodyMid) {
        if (world == null || bodyMid == null) {
            return;
        }
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, bodyMid, 40, 0.5d, 0.6d, 0.5d, 0.35d);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, bodyMid, 18, 0.2d, 0.25d, 0.2d, 0.08d);
    }

    // ===== 影袭 =====

    /** 沿跃进路径绘制中间粗、两端细的横向紫色螺旋粒子。 */
    public static void shadowRaidSpiral(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector path = to.toVector().subtract(from.toVector());
        double length = path.length();
        if (length < 1.0E-6d) {
            return;
        }
        Vector axis = path.clone().normalize();
        Vector side = perpendicularUnit(axis);
        Vector up = axis.clone().crossProduct(side).normalize();

        final int samples = 90;
        final double turns = 3.0d;
        for (int i = 0; i <= samples; i++) {
            double t = (double) i / samples;
            double angle = t * turns * Math.PI * 2d;
            double radius = 0.45d * Math.sin(Math.PI * t) + 0.12d;
            Vector offset = side.clone().multiply(Math.cos(angle) * radius)
                    .add(up.clone().multiply(Math.sin(angle) * radius));
            Location point = from.clone().add(path.clone().multiply(t)).add(offset);
            Particle.DustOptions options = (i % 2 == 0)
                    ? new Particle.DustOptions(LIN_PURPLE, SIZE_MAIN)
                    : new Particle.DustOptions(LIN_PURPLE_BRIGHT, SIZE_SUB);
            world.spawnParticle(Particle.DUST, point, 1, 0d, 0d, 0d, 0d, options);
        }
    }

    // ===== 透骨钉 =====

    /** 沿玩家视线在手部勾勒白灰配色的科幻粒子狙击枪。 */
    public static void boneNailRifle(World world, Location eye, Vector facing) {
        if (world == null || eye == null) {
            return;
        }
        Vector forward = horizontalUnit(facing);
        Vector right = new Vector(-forward.getZ(), 0d, forward.getX());
        Vector up = new Vector(0d, 1d, 0d);

        Location stock = eye.clone().add(forward.clone().multiply(0.35d))
                .add(right.clone().multiply(0.28d)).add(0d, -0.32d, 0d);

        final double barrel = 1.6d;
        final int tubePoints = 14;
        for (int i = 0; i <= tubePoints; i++) {
            double t = (double) i / tubePoints;
            Location point = stock.clone().add(forward.clone().multiply(barrel * t));
            Particle.DustOptions options = (i % 3 == 0)
                    ? new Particle.DustOptions(LIN_RAIL_GRAY, SIZE_SUB)
                    : new Particle.DustOptions(LIN_RAIL_WHITE, SIZE_SUB);
            world.spawnParticle(Particle.DUST, point, 1, 0.01d, 0.01d, 0.01d, 0d, options);
        }
        Location scopeBase = stock.clone().add(forward.clone().multiply(barrel * 0.45d)).add(0d, 0.12d, 0d);
        for (int i = 0; i < 6; i++) {
            double angle = Math.PI * 2d * i / 6d;
            Location point = scopeBase.clone()
                    .add(right.clone().multiply(Math.cos(angle) * 0.08d))
                    .add(up.clone().multiply(Math.sin(angle) * 0.08d));
            world.spawnParticle(Particle.DUST, point, 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions(LIN_RAIL_GRAY, SIZE_SUB));
        }
        world.spawnParticle(Particle.END_ROD,
                stock.clone().add(forward.clone().multiply(barrel)), 1, 0d, 0d, 0d, 0d);
    }

    /** 绘制从 {@code from} 到 {@code to} 区间的白色螺旋射线与亮白中轴。 */
    public static void boneNailBeam(World world, Location from, Location to, double phase) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector path = to.toVector().subtract(from.toVector());
        double length = path.length();
        if (length < 1.0E-6d) {
            return;
        }
        Vector axis = path.clone().normalize();
        Vector side = perpendicularUnit(axis);
        Vector up = axis.clone().crossProduct(side).normalize();

        final int samples = 10;
        for (int i = 0; i <= samples; i++) {
            double t = (double) i / samples;
            double angle = phase + t * Math.PI * 1.6d;
            double radius = 0.22d;
            Vector offset = side.clone().multiply(Math.cos(angle) * radius)
                    .add(up.clone().multiply(Math.sin(angle) * radius));
            Location point = from.clone().add(path.clone().multiply(t)).add(offset);
            world.spawnParticle(Particle.DUST, point, 2, 0.02d, 0.02d, 0.02d, 0d,
                    new Particle.DustOptions(LIN_RAIL_WHITE, SIZE_MAIN));
        }
        world.spawnParticle(Particle.END_ROD, from.clone().add(path.clone().multiply(0.5d)),
                3, 0.03d, 0.03d, 0.03d, 0d);
    }

    public static void boneNailImpact(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.EXPLOSION, at, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.DUST, at, 20, 0.35d, 0.35d, 0.35d, 0.06d,
                new Particle.DustOptions(LIN_RAIL_WHITE, SIZE_MAIN));
    }

    /** 在枪口位置生成单颗爆炸粒子。 */
    public static void boneNailMuzzleFlash(World world, Location eye, Vector facing) {
        if (world == null || eye == null) {
            return;
        }
        Location muzzle = muzzleLocation(eye, facing);
        world.spawnParticle(Particle.EXPLOSION, muzzle, 1, 0d, 0d, 0d, 0d);
    }

    public static Location muzzleLocation(Location eye, Vector facing) {
        if (eye == null) {
            return null;
        }
        Vector forward = horizontalUnit(facing);
        return eye.clone().add(forward.multiply(MUZZLE_AHEAD)).add(0d, -0.32d, 0d);
    }

    private static final double MUZZLE_AHEAD = 1.6d;

    /** 绘制命中目标时的白色电火花粒子。 */
    public static void boneNailCopperSpark(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.ELECTRIC_SPARK, at, 28, 0.4d, 0.55d, 0.4d, 0.22d);
    }

    /** 沿入射方向绘制两端渐细的白色穿刺特效。 */
    public static void boneNailPierce(World world, Location at, Vector axis) {
        if (world == null || at == null) {
            return;
        }
        Vector dir = (axis == null) ? new Vector(0d, 0d, -1d) : axis.clone();
        if (dir.lengthSquared() < 1.0E-9d) {
            dir = new Vector(0d, 0d, -1d);
        }
        dir.normalize();

        final int points = 12;
        final double halfLength = 0.95d;
        for (int i = -points; i <= points; i++) {
            double t = (double) i / points * halfLength;
            Location point = at.clone().add(dir.clone().multiply(t));
            float size = (float) (SIZE_SUB * (1.0d - 0.5d * Math.abs(t) / halfLength));
            world.spawnParticle(Particle.DUST, point, 1, 0.02d, 0.02d, 0.02d, 0d,
                    new Particle.DustOptions(LIN_HOLY_WHITE, Math.max(0.3f, size)));
        }
        world.spawnParticle(Particle.END_ROD, at.clone().add(dir.clone().multiply(halfLength)),
                3, 0.04d, 0.04d, 0.04d, 0.01d);
        world.spawnParticle(Particle.END_ROD, at.clone().add(dir.clone().multiply(-halfLength)),
                3, 0.04d, 0.04d, 0.04d, 0.01d);
    }

    /** 在钉墙控制期内绕目标绘制 3 个互成 120 度的竖直平面白色菱形围笼。 */
    public static void boneNailPinDiamonds(World world, Location center, double phase) {
        if (world == null || center == null) {
            return;
        }
        final int faces = 3;
        final int stepsPerEdge = 7;
        final double halfWidth = 0.72d;
        final double halfHeight = 1.05d;
        for (int f = 0; f < faces; f++) {
            double yaw = phase * 0.0d + (Math.PI * 2d / faces) * f;
            Vector side = new Vector(Math.cos(yaw), 0d, Math.sin(yaw));
            Vector right = side.clone().multiply(halfWidth);
            Vector left = side.clone().multiply(-halfWidth);
            Vector top = new Vector(0d, halfHeight, 0d);
            Vector bottom = new Vector(0d, -halfHeight, 0d);
            drawEdge(world, center, right, top, stepsPerEdge);
            drawEdge(world, center, top, left, stepsPerEdge);
            drawEdge(world, center, left, bottom, stepsPerEdge);
            drawEdge(world, center, bottom, right, stepsPerEdge);
        }
    }

    private static void drawEdge(World world, Location center, Vector a, Vector b, int steps) {
        if (steps <= 0) {
            return;
        }
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Vector offset = a.clone().multiply(1.0d - t).add(b.clone().multiply(t));
            world.spawnParticle(Particle.DUST, center.clone().add(offset), 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_SUB));
        }
    }

    public static void boneNailPinBurst(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.EXPLOSION, at, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.DUST, at, 24, 0.45d, 0.45d, 0.45d, 0.1d,
                new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_MAIN));
        world.spawnParticle(Particle.ELECTRIC_SPARK, at, 16, 0.4d, 0.5d, 0.4d, 0.2d);
    }

    // ===== 几何工具 =====

    private static Vector horizontalUnit(Vector direction) {
        if (direction == null) {
            return new Vector(0d, 0d, -1d);
        }
        Vector flat = new Vector(direction.getX(), 0d, direction.getZ());
        if (flat.lengthSquared() < 1.0E-9d) {
            return new Vector(0d, 0d, -1d);
        }
        return flat.normalize();
    }

    private static Vector perpendicularUnit(Vector axis) {
        Vector reference = (Math.abs(axis.getY()) > 0.9d)
                ? new Vector(1d, 0d, 0d)
                : new Vector(0d, 1d, 0d);
        Vector side = axis.clone().crossProduct(reference);
        if (side.lengthSquared() < 1.0E-9d) {
            return new Vector(1d, 0d, 0d);
        }
        return side.normalize();
    }
}
