package com.shadowHunterRolesPlugin.roleComponent.custom.canglu;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

/**
 * 「湛蓝命运」领域的**粒子特效层**（2026-11-15 重构）。
 *
 * <p>这一层只负责画粒子，不持有组件状态、不读技能字段（除 {@link HeronFateSkill#DOMAIN_RADIUS}
 * 这个公共几何常量）。技能每刻把 {@code domainTicks} 交给这里，由本类自己决定
 * “哪些帧画、画什么形状、用什么颜色”。
 *
 * <h2>视觉结构</h2>
 * <ul>
 *   <li><b>边界</b>：每 4 刻一圈 120 点的蓝白双色边环 + 每 8 刻 8 根边柱，确保 25 格领域边界一眼可读；</li>
 *   <li><b>底面</b>：每 4 刻更新一次的正三角形 / 正方形 / 正六边形 / 三重圆，四层同时旋转；</li>
 *   <li><b>中心</b>：4 张大型竖直平面几何图（三角形 / 正方形 / 六边形 / 三重圆）绕初始召唤位置交错排布，
 *       每 4 刻差分换色、换尺寸、换相位，形成 0.2 秒一次的立体闪动；</li>
 *   <li><b>入场 / 收场</b>：开场四重扩散环 + 中心电火花；收场反向收缩 + 白蓝爆闪。</li>
 * </ul>
 */
public final class HeronFateVfx {

    /** 每 4 刻 = 0.2 秒刷新一次底面 / 中心几何图。 */
    private static final int FRAME_TICKS = 4;

    /** 领域边界半径（比判定半径略小一点，避免粒子贴墙消失）。 */
    private static final double EDGE_RADIUS = HeronFateSkill.DOMAIN_RADIUS - 0.2d;

    // ───────── 色板：蓝白为主，穿插青 / 冰蓝 / 淡紫 ─────────

    private static final Color DEEP_BLUE = Color.fromRGB(35, 95, 255);
    private static final Color AZURE = Color.fromRGB(80, 175, 255);
    private static final Color CYAN = Color.fromRGB(130, 255, 255);
    private static final Color WHITE = Color.fromRGB(255, 255, 255);
    private static final Color ICE = Color.fromRGB(195, 235, 255);
    private static final Color VIOLET = Color.fromRGB(155, 175, 255);

    private static final Color[] CORE_PALETTE = {
            DEEP_BLUE, AZURE, CYAN, WHITE, ICE, VIOLET
    };

    private HeronFateVfx() {
    }

    // ───────── 入场 / 收场 ─────────

    /** 领域展开瞬间的冲击波：四重扩散环 + 中心电光 + 边界柱。 */
    public static void openingBurst(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        ring(world, center, 3d, 32, DEEP_BLUE, 1.8f, 0d);
        ring(world, center, 8d, 48, AZURE, 1.6f, Math.PI / 8d);
        ring(world, center, 13d, 64, CYAN, 1.45f, Math.PI / 4d);
        ring(world, center, 18d, 80, WHITE, 1.25f, 3d * Math.PI / 8d);

        world.spawnParticle(Particle.END_ROD, center.clone().add(0d, 1d, 0d),
                28, 1.2d, 1.2d, 1.2d, 0.07d);
        world.spawnParticle(Particle.ELECTRIC_SPARK, center.clone().add(0d, 1d, 0d),
                44, 1.5d, 1.2d, 1.5d, 0.13d);
        world.spawnParticle(Particle.CRIT, center.clone().add(0d, 0.6d, 0d),
                32, 1.1d, 0.8d, 1.1d, 0.10d);

        for (int i = 0; i < 8; i++) {
            double angle = Math.toRadians(i * 45d);
            Location base = center.clone().add(Math.cos(angle) * EDGE_RADIUS, 0.1d,
                    Math.sin(angle) * EDGE_RADIUS);
            pillar(world, base, 5, i % 2 == 0 ? AZURE : CYAN, 1.3f);
        }
    }

    /** 领域结束的收场爆闪：反向收缩 + 白蓝中心爆发。 */
    public static void closingBurst(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        ring(world, center, 20d, 72, WHITE, 1.5f, 0d);
        ring(world, center, 14d, 56, CYAN, 1.4f, Math.PI / 8d);
        ring(world, center, 8d, 40, AZURE, 1.3f, Math.PI / 4d);
        ring(world, center, 3d, 24, DEEP_BLUE, 1.2f, 3d * Math.PI / 8d);

        world.spawnParticle(Particle.END_ROD, center.clone().add(0d, 1d, 0d),
                24, 1.0d, 1.0d, 1.0d, 0.06d);
        world.spawnParticle(Particle.CRIT, center.clone().add(0d, 0.7d, 0d),
                64, 1.4d, 0.9d, 1.4d, 0.18d);
    }

    // ───────── 领域持续期间的三个图层 ─────────

    /**
     * 底面图层：每 4 刻更新一次，**正三角形 / 正方形 / 正六边形 / 三重圆同时存在**，
     * 各自以不同方向、不同速度旋转，叠成完整的领域法阵。
     */
    public static void domainFloor(World world, Location center, int tick) {
        if (world == null || center == null || tick < 0 || tick % FRAME_TICKS != 0) {
            return;
        }
        int frame = tick / FRAME_TICKS;
        double rotation = Math.toRadians(frame * 15d);
        //稍微抬离地面，避免粒子被方块顶面吞掉
        Location floor = center.clone().add(0d, 0.18d, 0d);

        polygon(world, floor, 3, 21d, rotation, DEEP_BLUE, 1.60f, 14);
        polygon(world, floor, 4, 18d, rotation + Math.PI / 4d, AZURE, 1.55f, 12);
        polygon(world, floor, 6, 15d, -rotation, CYAN, 1.50f, 10);

        //三重圆：三个方向/相位都不同的同心环，正好对应需求里的"3 重圆圈"
        ring(world, floor, 7d, 24, DEEP_BLUE, 1.45f, rotation);
        ring(world, floor, 12d, 30, AZURE, 1.40f, -rotation);
        ring(world, floor, 17d, 38, WHITE, 1.30f, rotation * 2d);
    }

    /**
     * 中心图层：4 张大型竖直平面几何图，围绕初始召唤位置交错排布。
     * <p>每 4 刻差分换色 / 换尺寸 / 换相位，形成 0.2 秒一次的立体闪动。
     */
    public static void domainCore(World world, Location center, int tick) {
        if (world == null || center == null || tick < 0 || tick % FRAME_TICKS != 0) {
            return;
        }
        int frame = tick / FRAME_TICKS;
        double rotation = Math.toRadians(frame * 15d);
        for (int plane = 0; plane < 4; plane++) {
            Color color = CORE_PALETTE[(frame + plane) % CORE_PALETTE.length];
            float size = 1.20f + 0.25f * ((frame + plane) % 2);
            double yaw = Math.toRadians(plane * 45d);
            Vector horizontal = new Vector(Math.cos(yaw), 0d, Math.sin(yaw));
            //平面半径越大，中心抬得越高 ⇒ 保证整张图形落在地面以上，不被领域地板切掉
            double radius = switch (plane) {
                case 0 -> 8d;
                case 1 -> 10d;
                case 2 -> 12d;
                default -> 13d;
            };
            Location planeCenter = center.clone().add(0d, radius + 1.0d, 0d);
            double shapeRotation = rotation + Math.toRadians(plane * 30d);
            switch (plane) {
                case 0 -> verticalPolygon(world, planeCenter, 3, radius, horizontal,
                        shapeRotation, color, size, 10);
                case 1 -> verticalPolygon(world, planeCenter, 4, radius, horizontal,
                        shapeRotation, color, size, 10);
                case 2 -> verticalPolygon(world, planeCenter, 6, radius, horizontal,
                        shapeRotation, color, size, 8);
                case 3 -> {
                    verticalRing(world, planeCenter, 5d, 20, horizontal,
                            shapeRotation, color, size);
                    verticalRing(world, planeCenter, 9d, 24, horizontal,
                            shapeRotation + Math.PI / 6d, color, size);
                    verticalRing(world, planeCenter, 13d, 28, horizontal,
                            shapeRotation + Math.PI / 3d, color, size);
                }
                default -> {
                    // 不会到达
                }
            }
            world.spawnParticle(Particle.END_ROD, planeCenter, 1, 0d, 0d, 0d, 0d);
        }
    }

    /** 边界图层：每 4 刻一圈 120 点蓝白边环，每 8 刻 8 根边柱。 */
    public static void domainEdge(World world, Location center, int tick) {
        if (world == null || center == null || tick < 0) {
            return;
        }
        if (tick % FRAME_TICKS == 0) {
            int points = 120;
            double start = Math.toRadians(tick * 3d);
            for (int i = 0; i < points; i++) {
                double angle = start + Math.PI * 2d * i / points;
                Location at = center.clone().add(Math.cos(angle) * EDGE_RADIUS, 0.15d,
                        Math.sin(angle) * EDGE_RADIUS);
                Color color = i % 2 == 0 ? DEEP_BLUE : WHITE;
                dust(world, at, color, 1.45f);
                if (i % 12 == 0) {
                    world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
                }
            }
        }
        if (tick % (FRAME_TICKS * 2) == 0) {
            for (int i = 0; i < 8; i++) {
                double angle = Math.toRadians(i * 45d + tick * 1.5d);
                Location base = center.clone().add(Math.cos(angle) * EDGE_RADIUS, 0.10d,
                        Math.sin(angle) * EDGE_RADIUS);
                pillar(world, base, 4, i % 2 == 0 ? AZURE : CYAN, 1.30f);
            }
        }
    }

    // ───────── 巨剑落点反馈 ─────────

    /** 单把钻石巨剑落地冲击：三重小环 + 电火花 + 白色末地烛。 */
    public static void swordImpact(World world, Location base) {
        if (world == null || base == null) {
            return;
        }
        ring(world, base, 1.2d, 24, WHITE, 1.60f, 0d);
        ring(world, base, 2.4d, 32, AZURE, 1.40f, Math.PI / 8d);
        ring(world, base, 3.6d, 40, CYAN, 1.25f, Math.PI / 4d);
        world.spawnParticle(Particle.END_ROD, base.clone().add(0d, 0.6d, 0d),
                12, 0.5d, 0.7d, 0.5d, 0.04d);
        world.spawnParticle(Particle.ELECTRIC_SPARK, base.clone().add(0d, 0.4d, 0d),
                24, 0.8d, 0.6d, 0.8d, 0.10d);
    }

    /** 落地后的静态巨剑底座微光：小环 + 短竖柱。 */
    public static void swordGlow(World world, Location base) {
        if (world == null || base == null) {
            return;
        }
        ring(world, base, 1.0d, 16, ICE, 1.20f, 0d);
        pillar(world, base, 3, AZURE, 1.10f);
        world.spawnParticle(Particle.END_ROD, base.clone().add(0d, 1.2d, 0d),
                2, 0.10d, 0.20d, 0.10d, 0.01d);
    }

    // ───────── 基础几何件 ─────────

    /** 水平正多边形：以 {@code center} 为心，在 XZ 平面画一圈边。 */
    private static void polygon(World world, Location center, int sides, double radius,
                                double rotation, Color color, float size, int pointsPerEdge) {
        if (world == null || center == null || sides < 3 || radius <= 0d || pointsPerEdge <= 0) {
            return;
        }
        double step = Math.PI * 2d / sides;
        for (int i = 0; i < sides; i++) {
            double a0 = rotation + i * step;
            double a1 = a0 + step;
            Location from = center.clone().add(Math.cos(a0) * radius, 0d, Math.sin(a0) * radius);
            Location to = center.clone().add(Math.cos(a1) * radius, 0d, Math.sin(a1) * radius);
            line(world, from, to, pointsPerEdge, color, size);
        }
    }

    /** 竖直正多边形：在由 {@code horizontal} 与 Y 轴张成的平面里画一圈边。 */
    private static void verticalPolygon(World world, Location center, int sides, double radius,
                                        Vector horizontal, double rotation,
                                        Color color, float size, int pointsPerEdge) {
        if (world == null || center == null || horizontal == null
                || sides < 3 || radius <= 0d || pointsPerEdge <= 0) {
            return;
        }
        double step = Math.PI * 2d / sides;
        for (int i = 0; i < sides; i++) {
            double a0 = rotation + i * step;
            double a1 = a0 + step;
            Location from = planePoint(center, horizontal, radius, a0);
            Location to = planePoint(center, horizontal, radius, a1);
            line(world, from, to, pointsPerEdge, color, size);
        }
    }

    /** 水平圆环。 */
    private static void ring(World world, Location center, double radius, int points,
                             Color color, float size, double startAngle) {
        if (world == null || center == null || radius <= 0d || points <= 0) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double angle = startAngle + Math.PI * 2d * i / points;
            Location at = center.clone().add(Math.cos(angle) * radius, 0d,
                    Math.sin(angle) * radius);
            dust(world, at, color, size);
            if (i % 8 == 0) {
                world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            }
        }
    }

    /** 竖直圆环。 */
    private static void verticalRing(World world, Location center, double radius, int points,
                                     Vector horizontal, double startAngle,
                                     Color color, float size) {
        if (world == null || center == null || horizontal == null || radius <= 0d || points <= 0) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double angle = startAngle + Math.PI * 2d * i / points;
            Location at = planePoint(center, horizontal, radius, angle);
            dust(world, at, color, size);
            if (i % 8 == 0) {
                world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            }
        }
    }

    /** 两点连线（含端点）。 */
    private static void line(World world, Location from, Location to, int points,
                             Color color, float size) {
        if (world == null || from == null || to == null || points <= 0) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        for (int i = 0; i <= points; i++) {
            double t = i / (double) points;
            Location at = from.clone().add(delta.clone().multiply(t));
            dust(world, at, color, size);
            if (i % 8 == 0) {
                world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            }
        }
    }

    /** 竖直粒子柱：从底座往上按 0.45 格一格画。 */
    private static void pillar(World world, Location base, int points, Color color, float size) {
        if (world == null || base == null || points <= 0) {
            return;
        }
        for (int i = 0; i < points; i++) {
            Location at = base.clone().add(0d, i * 0.45d, 0d);
            dust(world, at, color, size);
            if (i % 2 == 0) {
                world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            }
        }
    }

    /** 竖直平面上的点：水平轴 × cos + Y × sin。 */
    private static Location planePoint(Location center, Vector horizontal,
                                       double radius, double angle) {
        Vector offset = horizontal.clone().multiply(Math.cos(angle) * radius)
                .add(new Vector(0d, Math.sin(angle) * radius, 0d));
        return center.clone().add(offset);
    }

    /** 单颗彩色尘粒。 */
    private static void dust(World world, Location at, Color color, float size) {
        world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                new Particle.DustOptions(color, size));
    }
}
