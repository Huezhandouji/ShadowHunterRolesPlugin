package com.shadowHunterRolesPlugin.roleComponent.custom.matina;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * 「马提娜」的静态粒子特效工具，绘制狂暴环绕粒子、神罚魔法阵、像素画阵面、十字架与无人机特效。
 * <p>像素画魔法阵统一使用白色 {@link Particle#END_ROD} 渲染，不取源画 RGB。
 */
public final class MatinaRageVfx {

    private MatinaRageVfx() {
    }

    public static final Color RAGE_RED = Color.fromRGB(200, 30, 30);

    public static final Color HOLY_WHITE = Color.fromRGB(240, 245, 255);

    public static final Color HOLY_CYAN = Color.fromRGB(120, 235, 255);

    // ===== 基础粒子 =====

    public static void dust(World world, Location at, Color color, float size) {
        if (world == null || at == null || color == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, new Particle.DustOptions(color, size));
    }

    /** 绘制狂暴层数环绕红石粒子，从脚底逐颗叠高并随相位旋转。 */
    public static void rageOrbit(World world, Location center, int layers, double phase,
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
            dust(world, at, RAGE_RED, 0.9f);
        }
    }

    // ===== 圆环与魔法阵 =====

    public static void ring(World world, Location center, double radius, int points, Particle particle) {
        if (world == null || center == null || particle == null || points <= 0 || radius <= 0d) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2d * i / points;
            world.spawnParticle(particle, center.clone().add(
                    Math.cos(angle) * radius, 0d, Math.sin(angle) * radius), 1, 0d, 0d, 0d, 0d);
        }
    }

    public static void dustRing(World world, Location center, double radius, int points,
                                double phase, Color color, float size) {
        if (world == null || center == null || points <= 0 || radius <= 0d) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double angle = phase + Math.PI * 2d * i / points;
            dust(world, center.clone().add(
                    Math.cos(angle) * radius, 0d, Math.sin(angle) * radius), color, size);
        }
    }

    /** 绘制由外缘、自转同心环、符线与阵眼节点组成的大型魔法阵。 */
    public static void magicCircle(World world, Location center, double radius,
                                   double phase, int pointBudget) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        int budget = Math.max(48, pointBudget);

        int outerPoints = budget;
        for (int i = 0; i < outerPoints; i++) {
            double angle = Math.PI * 2d * i / outerPoints;
            world.spawnParticle(Particle.END_ROD, center.clone().add(
                    Math.cos(angle) * radius, 0d, Math.sin(angle) * radius), 1, 0d, 0d, 0d, 0d);
        }

        dustRing(world, center, radius * 0.86d, Math.max(24, budget / 2), phase, HOLY_WHITE, 1.1f);
        dustRing(world, center, radius * 0.55d, Math.max(16, budget / 3), -phase * 1.6d, HOLY_WHITE, 0.9f);
        dustRing(world, center, radius * 0.34d, Math.max(12, budget / 4), phase * 2.2d, HOLY_WHITE, 0.8f);

        int linePoints = Math.max(8, budget / 6);
        for (int line = 0; line < 4; line++) {
            double lineAngle = phase * 0.5d + line * (Math.PI / 4d);
            double dx = Math.cos(lineAngle);
            double dz = Math.sin(lineAngle);
            for (int step = 1; step <= linePoints; step++) {
                double t = (double) step / linePoints;
                world.spawnParticle(Particle.END_ROD, center.clone().add(
                        dx * radius * t, 0d, dz * radius * t), 1, 0d, 0d, 0d, 0d);
                world.spawnParticle(Particle.END_ROD, center.clone().add(
                        -dx * radius * t, 0d, -dz * radius * t), 1, 0d, 0d, 0d, 0d);
            }
        }

        nodeRing(world, center, radius, phase, 8);
        nodeRing(world, center, radius * 0.86d, -phase * 1.6d, 6);
        nodeRing(world, center, radius * 0.34d, phase * 2.2d, 4);
    }

    private static void nodeRing(World world, Location center, double radius, double phase, int nodes) {
        if (radius <= 0d || nodes <= 0) {
            return;
        }
        for (int i = 0; i < nodes; i++) {
            double angle = phase + Math.PI * 2d * i / nodes;
            world.spawnParticle(Particle.END_ROD, center.clone().add(
                    Math.cos(angle) * radius, 0.05d, Math.sin(angle) * radius), 1, 0d, 0d, 0d, 0.01d);
        }
    }

    /** 绘制周身向上旋转的白色双圈螺旋粒子。 */
    public static void holySpiralUp(World world, Location base, double height, double radius,
                                    double phase, int points) {
        if (world == null || base == null || points <= 0 || height <= 0d) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double t = (double) i / points;
            double angle = phase + t * Math.PI * 4d;      
            double y = t * height;
            double r = radius * (1d - 0.45d * t);          
            Location at = base.clone().add(Math.cos(angle) * r, y, Math.sin(angle) * r);
            world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            if (i % 3 == 0) {
                dust(world, at, HOLY_WHITE, 0.7f);
            }
        }
    }

    // ===== 光柱、十字架与状态特效 =====

    /** 绘制短暂的竖直白色光柱，主体使用短命白色红石粉尘，顶端点缀少量末地烛提亮。 */
    public static void whitePillar(World world, Location base, double height, int points) {
        if (world == null || base == null || points <= 0 || height <= 0d) {
            return;
        }
        for (int i = 0; i <= points; i++) {
            double t = (double) i / points;
            Location at = base.clone().add(0d, t * height, 0d);
            if (t >= 0.8d && i % 3 == 0) {
                world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            }
            dust(world, at, HOLY_WHITE, 0.7f);
        }
    }

    // ===== 巨大粒子十字架 =====

    public static final double HOLY_CROSS_HEIGHT = 5.0d;

    public static final double HOLY_CROSS_ARM = 2.0d;

    public static final double HOLY_CROSS_ARM_RATIO = 0.62d;

    private static final double HOLY_CROSS_STEP = 0.2d;

    private static final double HOLY_CROSS_FORWARD = 1.5d;

    /** 计算十字架在自身竖直平面内的归一化采样偏移，交点不重复。 */
    public static List<Vector> crossLocalPoints() {
        List<Vector> points = new ArrayList<>();
        double half = HOLY_CROSS_HEIGHT / 2d;
        int verticalSteps = (int) Math.round(HOLY_CROSS_HEIGHT / HOLY_CROSS_STEP);
        for (int i = 0; i <= verticalSteps; i++) {
            points.add(new Vector(0d, -half + i * HOLY_CROSS_STEP, 0d));
        }
        int armSteps = (int) Math.round(HOLY_CROSS_ARM / HOLY_CROSS_STEP);
        double armY = HOLY_CROSS_HEIGHT * (HOLY_CROSS_ARM_RATIO - 0.5d);
        for (int i = -armSteps; i <= armSteps; i++) {
            if (i == 0) {
                continue;   
            }
            points.add(new Vector(i * HOLY_CROSS_STEP, armY, 0d));
        }
        return points;
    }

    /** 在技能中心沿施法者水平视线正面立起巨大白青双色粒子十字架。 */
    public static void holyCross(World world, Location skillCenter, Vector look) {
        if (world == null || skillCenter == null) {
            return;
        }
        Vector normal = horizontalUnit(look);
        Vector side = new Vector(normal.getZ(), 0d, -normal.getX()).normalize();
        Location center = skillCenter.clone()
                .add(0d, HOLY_CROSS_HEIGHT / 2d, 0d)
                .add(normal.clone().multiply(HOLY_CROSS_FORWARD));
        for (Vector offset : crossLocalPoints()) {
            Location at = center.clone()
                    .add(side.clone().multiply(offset.getX()))
                    .add(0d, offset.getY(), 0d);
            world.spawnParticle(Particle.DUST, at, 2, 0.02d, 0.02d, 0.02d, 0d,
                    new Particle.DustOptions(HOLY_WHITE, 0.9f));
            world.spawnParticle(Particle.DUST, at, 1, 0.02d, 0.02d, 0.02d, 0d,
                    new Particle.DustOptions(HOLY_CYAN, 1.25f));
        }
        double armY = HOLY_CROSS_HEIGHT * (HOLY_CROSS_ARM_RATIO - 0.5d);
        spawnCrossTip(world, center.clone().add(0d, HOLY_CROSS_HEIGHT / 2d, 0d));
        spawnCrossTip(world, center.clone().add(side.clone().multiply(HOLY_CROSS_ARM)).add(0d, armY, 0d));
        spawnCrossTip(world, center.clone().add(side.clone().multiply(-HOLY_CROSS_ARM)).add(0d, armY, 0d));
    }

    private static void spawnCrossTip(World world, Location at) {
        world.spawnParticle(Particle.END_ROD, at, 5, 0.06d, 0.06d, 0.06d, 0.01d);
    }

    private static Vector horizontalUnit(Vector look) {
        if (look == null) {
            return new Vector(0d, 0d, -1d);
        }
        Vector flat = new Vector(look.getX(), 0d, look.getZ());
        if (flat.lengthSquared() < 1.0E-9d) {
            return new Vector(0d, 0d, -1d);
        }
        return flat.normalize();
    }

    public static void hearts(World world, Location at, int count, double spread) {
        if (world == null || at == null || count <= 0) {
            return;
        }
        world.spawnParticle(Particle.HEART, at, count, spread, spread * 0.5d, spread, 0d);
    }

    public static void boneMeal(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.HAPPY_VILLAGER, at, 14, 0.45d, 0.6d, 0.45d, 0d);
    }

    public static void villagerAngry(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.ANGRY_VILLAGER, at, 10, 0.45d, 0.6d, 0.45d, 0d);
    }

    public static void purpleRising(World world, Location base, double height, double phase, int points) {
        if (world == null || base == null || points <= 0) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double t = (double) i / points;
            double angle = phase + t * Math.PI * 3d;
            double y = t * height;
            Location at = base.clone().add(Math.cos(angle) * 0.45d, y, Math.sin(angle) * 0.45d);
            world.spawnParticle(Particle.WITCH, at, 1, 0d, 0d, 0d, 0d);
        }
    }

    /** 绘制无人机爱心本体、红石粉或白糖模式标记与电火花尾迹。 */
    public static void drone(World world, Location core, boolean mode, double phase) {
        if (world == null || core == null) {
            return;
        }
        world.spawnParticle(Particle.HEART, core, 2, 0.15d, 0.15d, 0.15d, 0d);
        if (mode) {
            dust(world, core.clone().add(0d, 0.35d, 0d), RAGE_RED, 1.0f);
        } else {
            world.spawnParticle(Particle.ITEM, core, 2, 0.12d, 0.12d, 0.12d, 0d,
                    new ItemStack(org.bukkit.Material.SUGAR));
        }
        world.spawnParticle(Particle.ELECTRIC_SPARK, core.clone().add(
                Math.cos(phase) * 0.25d, -0.15d, Math.sin(phase) * 0.25d), 1, 0d, 0d, 0d, 0d);
    }

    // ===== 几何工具 =====

    /** 将相对玩家视角的右、上、前偏移转换为世界坐标。 */
    public static Location viewOffset(Player player, double right, double up, double forward) {
        if (player == null) {
            return null;
        }
        Vector look = player.getEyeLocation().getDirection();
        Vector flat = new Vector(look.getX(), 0d, look.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            flat = player.getLocation().getDirection();
            flat = new Vector(flat.getX(), 0d, flat.getZ());
        }
        if (flat.lengthSquared() < 1.0E-6d) {
            flat = new Vector(0d, 0d, 1d);
        }
        flat.normalize();
        Vector rightVector = flat.clone().crossProduct(new Vector(0d, 1d, 0d));
        if (rightVector.lengthSquared() < 1.0E-6d) {
            rightVector = new Vector(1d, 0d, 0d);
        }
        rightVector.normalize();
        return player.getEyeLocation().clone()
                .add(rightVector.multiply(right))
                .add(new Vector(0d, up, 0d))
                .add(flat.multiply(forward));
    }

    public static Vector direction(Location from, Location to) {
        if (from == null || to == null) {
            return new Vector();
        }
        return to.toVector().subtract(from.toVector());
    }

    // ===== 像素画魔法阵 =====

    /** 归一化像素画数据，局部坐标范围在 {@code -0.5..0.5} 并保持源画长宽比。 */
    public record PixelArt(float[] localX, float[] localY, Color[] colors) {

        public int size() {
            return localX == null ? 0 : localX.length;
        }
    }

    /** 保留的 dust 尺寸常量，当前像素画路径使用无尺寸参数的 {@link Particle#END_ROD}。 */
    public static final float PIXEL_DUST_SIZE = 0.5f;

    private static final double PIXEL_END_ROD_SPREAD = 0d;

    /** 将像素画按片交错平铺在脚下，统一使用白色末地烛渲染以控制每刻粒子数。 */
    public static void pixelCircle(World world, Location center, double diameter, double phase,
                                   int sliceIndex, int sliceCount, PixelArt art, float dustSize) {
        if (world == null || center == null || art == null || diameter <= 0d) {
            return;
        }
        int n = art.size();
        if (n <= 0) {
            return;
        }
        int slices = Math.max(1, sliceCount);
        int start = Math.floorMod(sliceIndex, slices);

        double cos = Math.cos(phase);
        double sin = Math.sin(phase);
        float[] lx = art.localX();
        float[] ly = art.localY();

        for (int i = start; i < n; i += slices) {
            double px = lx[i] * diameter;
            double py = ly[i] * diameter;
            double dx = px * cos - py * sin;
            double dz = px * sin + py * cos;
            world.spawnParticle(Particle.END_ROD, center.clone().add(dx, 0d, dz), 1,
                    0d, 0d, 0d, PIXEL_END_ROD_SPREAD);
        }
    }
}
