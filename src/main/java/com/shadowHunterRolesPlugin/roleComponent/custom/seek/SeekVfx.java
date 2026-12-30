package com.shadowHunterRolesPlugin.roleComponent.custom.seek;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoublePredicate;

/**
 * 「寻我」的**纯工具类**（无状态、零组件依赖、零 YAML；照 {@code MatinaRageVfx} 的既有形态）。
 *
 * <p>装两类东西：
 * <ul>
 *   <li><b>金色粒子形状</b>——所有特效的几何都算成坐标再 spawn，主体白 + 金
 *       （金 = {@link #SEEK_GOLD}，与她「金色斩击」的需求主题同源）；</li>
 *   <li><b>位移 / 命中判定的纯函数</b>——突进落点采样、走廊 / 扇形判据、追击点
 *       （照 Sayaka / Lin 的既有写法，但收进一个类里让四个组件共用、且离线可测）。</li>
 * </ul>
 *
 * <p><b>边界</b>：不读玩家状态、不写任何状态、不注册任务、不调用组件；传入 {@code null} 一律静默返回。
 */
public final class SeekVfx {

    private SeekVfx() {
    }

    /** 「寻我」的金（金色斩击 / 射线的主题色）。 */
    public static final Color SEEK_GOLD = Color.fromRGB(255, 214, 64);

    /** 「寻我」的暖白（收边 / 内衬，与金叠出层次）。 */
    public static final Color SEEK_WHITE = Color.fromRGB(255, 250, 235);

    /** 突进落点采样步长（格）：越小越"贴墙精准"、也越贵。 */
    public static final double DASH_SAMPLE_STEP = 0.4d;

    /** 走廊命中的高差容差（格，脚底对脚底；与 Sayaka 连斩同值）。 */
    public static final double CORRIDOR_VERTICAL = 2.5d;

    // ───────── 位移与命中判定的纯函数（离线可测）─────────

    /**
     * **水平单位向量**（{@code null} / 近零长度 ⇒ {@code null}；调用方自行兜底方向）。
     */
    public static Vector horizontalUnit(Vector look) {
        if (look == null) {
            return null;
        }
        Vector flat = new Vector(look.getX(), 0d, look.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            return null;
        }
        return flat.normalize();
    }

    /**
     * **面向突进方向时，"身后"的落点**（二段「死与生」向后突进用）。
     */
    public static Vector backwardUnit(Vector look) {
        Vector forward = horizontalUnit(look);
        return forward == null ? null : forward.multiply(-1d);
    }

    /**
     * **突进落点采样**（Sayaka 连斩同款口径）：沿 {@code axis} 每
     * {@value #DASH_SAMPLE_STEP} 格取一个候选，返回**最后一个能站人的点**；
     * 一个都没有 ⇒ {@code null}（调用方按"原地"处理）。
     *
     * <p>用于冲刺前的路径预判和移动过程中的碰撞复查。
     */
    public static Location dashDestination(Location origin, Vector axis, double distance) {
        if (origin == null || origin.getWorld() == null || axis == null || distance <= 0d) {
            return null;
        }
        Location sample = origin.clone();
        double travel = clearDistance(distance, t -> {
            sample.setX(origin.getX() + axis.getX() * t);
            sample.setZ(origin.getZ() + axis.getZ() * t);
            return isStandable(sample);
        });
        return travel > 0d ? origin.clone().add(axis.getX() * travel, 0d, axis.getZ() * travel) : null;
    }

    /** 遇到第一处阻挡即停。最后一步不足采样步长时，仍要检查精确终点。 */
    static double clearDistance(double distance, DoublePredicate clear) {
        if (!Double.isFinite(distance) || distance <= 0d) {
            return 0d;
        }
        double last = 0d;
        for (int i = 1; last < distance; i++) {
            double step = Math.min(i * DASH_SAMPLE_STEP, distance);
            if (!clear.test(step)) {
                break;
            }
            last = step;
        }
        return last;
    }

    /** 对角偏移或有高差的收步也要沿实测位置到目标的连线检查，避免穿过拐角。 */
    static boolean clearCorrection(Location here, Location target) {
        if (here.getWorld() != target.getWorld()) {
            return false;
        }
        int steps = Math.max(1, (int) Math.ceil(here.distance(target) / 0.2d));
        Vector delta = target.toVector().subtract(here.toVector()).multiply(1d / steps);
        Location sample = here.clone();
        for (int i = 0; i < steps; i++) {
            if (!isStandable(sample.add(delta))) {
                return false;
            }
        }
        return true;
    }

    /** 检查站立玩家的整个碰撞箱，防止肩部嵌入墙角。 */
    public static boolean isStandable(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        double x = at.getX(), y = at.getY(), z = at.getZ();
        return at.getWorld().getWorldBorder().isInside(at)
                && at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)
                && !at.getWorld().hasCollisionsIn(new BoundingBox(
                x - 0.3d, y, z - 0.3d, x + 0.3d, y + 1.8d, z + 0.3d));
    }

    /**
     * **走廊命中判据**（纯函数）：前向 ∈ [0, range]、侧向 ≤ lateral、高差 ≤ {@value #CORRIDOR_VERTICAL}。
     * <p>主武器第 3 击刺击、金色斩击突刺、「死与生」路径判定共用。
     */
    public static boolean insideCorridor(double dx, double dz, double dy,
                                         double axisX, double axisZ, double range, double lateral) {
        double along = dx * axisX + dz * axisZ;
        if (along < 0d || along > range) {
            return false;
        }
        if (Math.abs(dx * axisZ - dz * axisX) > lateral) {
            return false;
        }
        return Math.abs(dy) <= CORRIDOR_VERTICAL;
    }

    /**
     * **扇形命中判据**（纯函数）：水平距离 ≤ radius 且与视线的水平夹角 ≤ halfAngleDeg。
     * <p>「金色斩击」的面前扇形判定（Red 圣刃的锥形同构，参数化进本类共用）。
     */
    public static boolean insideSector(double dx, double dz, double axisX, double axisZ,
                                       double radius, double halfAngleDeg) {
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 1.0E-6d || distance > radius + 1.0E-9d) {
            return false;
        }
        double cos = (dx * axisX + dz * axisZ) / distance;
        return cos + 1.0E-9d >= Math.cos(Math.toRadians(halfAngleDeg));
    }

    /** 角度从正前方起算，确保刀痕、扫掠和扇形判定使用同一朝向。 */
    static Vector sectorDirection(Vector axis, double radians) {
        double forward = Math.cos(radians), side = Math.sin(radians);
        return new Vector(axis.getX() * forward + axis.getZ() * side, 0d,
                axis.getZ() * forward - axis.getX() * side);
    }

    /**
     * **挑飞追击的落点**（纯函数）：朝 {@code enemy} 方向突进，最多 {@code maxTravel} 格，
     * 并在距敌 {@code standoff} 格前收步（「死与生」之外的口径：敌人过近时停在连线上 0.5 格处）。
     *
     * <p>距离 ≤ standoff ⇒ 原地不动（travel = 0）；距离远 ⇒ 走满 maxTravel。
     */
    public static Vector chasePoint(Vector self, Vector enemy, double maxTravel, double standoff) {
        if (self == null || enemy == null) {
            return self == null ? null : self.clone();
        }
        Vector delta = new Vector(enemy.getX() - self.getX(), 0d, enemy.getZ() - self.getZ());
        double distance = delta.length();
        if (distance < 1.0E-6d) {
            return self.clone();
        }
        double travel = Math.min(maxTravel, Math.max(0d, distance - standoff));
        Vector dir = delta.multiply(1d / distance);
        return new Vector(self.getX() + dir.getX() * travel, self.getY(), self.getZ() + dir.getZ() * travel);
    }

    // ───────── 粒子形状（金色主题）─────────

    /** 一颗金 dust。 */
    public static void gold(World world, Location at, float size) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, new Particle.DustOptions(SEEK_GOLD, size));
    }

    /** 一颗暖白 dust。 */
    public static void warmWhite(World world, Location at, float size) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, new Particle.DustOptions(SEEK_WHITE, size));
    }

    /**
     * **斜向金射线的本地采样点**（纯函数 ⇒ 离线可测）：一条长 {@code length} 的线段，
     * 起点 = {@code lateral} 格侧向偏移（身左 / 右由调用方镜像 x），向"前 + 斜"倾
     * {@code tiltDeg} 度（「斜向」的落点：射线不与突进轴平行，而是斜切出去）。
     *
     * <p>本地系：x = 视线右侧、z = 视线前方（调用方用 {@code side / axis} 两轴展开到世界）。
     */
    public static List<Vector> goldenRayOffsets(double length, double lateral, double tiltDeg, int points) {
        List<Vector> offsets = new ArrayList<>(Math.max(0, points));
        if (length <= 0d || points <= 0) {
            return offsets;
        }
        double tilt = Math.toRadians(tiltDeg);
        double dx = -Math.sin(tilt);          // 本地 x（侧向）分量
        double dz = Math.cos(tilt);           // 本地 z（前方）分量
        int denom = Math.max(1, points - 1);
        for (int i = 0; i < points; i++) {
            double t = length * i / denom;
            offsets.add(new Vector(lateral + dx * t, 0.9d, dz * t));
        }
        return offsets;
    }

    /**
     * **金射线的一批**（「死与生」突刺特效，需求原文：身左右斜向金射线，先于突刺分批生成）：
     * 在 {@code origin}（突刺起点）两侧各画一条斜向射线，本批只画
     * {@code batch}/{@code batches} 那一段（分批 ⇒ 生成有先后、不一次糊满）。
     */
    public static void goldenRayVolley(World world, Location origin, Vector axis, int batch, int batches) {
        if (world == null || origin == null || axis == null || batch < 0 || batches <= 0) {
            return;
        }
        Vector side = new Vector(axis.getZ(), 0d, -axis.getX());
        int points = 14;
        List<Vector> ray = goldenRayOffsets(5.5d, 1.1d, 38d, points);
        int from = points * batch / batches;
        int to = points * (batch + 1) / batches;
        for (int i = from; i < to && i < points; i++) {
            Vector local = ray.get(i);
            //身左一条（本地 x 取负 = 镜像）
            Location left = origin.clone().add(
                    side.getX() * -local.getX() + axis.getX() * local.getZ(), local.getY(),
                    side.getZ() * -local.getX() + axis.getZ() * local.getZ());
            Location right = origin.clone().add(
                    side.getX() * local.getX() + axis.getX() * local.getZ(), local.getY(),
                    side.getZ() * local.getX() + axis.getZ() * local.getZ());
            gold(world, left, 1.0f);
            warmWhite(world, left.clone().add(0d, 0.15d, 0d), 0.7f);
            gold(world, right, 1.0f);
            warmWhite(world, right.clone().add(0d, 0.15d, 0d), 0.7f);
        }
    }

    /**
     * **金射线的旋散一帧**（需求原文：突进结束后 0.1 秒，每个射线粒子绕射线中心快速旋转后消失）。
     *
     * <p>形态：把两条射线各自的点绕<b>自身段中心</b>旋转 {@code frame × 72°}（快速旋转 ⇒
     * 3 帧就扫过大半圈），长度逐帧收短，暖白转为金色。
     */
    public static void goldenRaySpinOut(World world, Location origin, Vector axis, int frame) {
        if (world == null || origin == null || axis == null || frame < 0) {
            return;
        }
        Vector side = new Vector(axis.getZ(), 0d, -axis.getX());
        List<Vector> ray = goldenRayOffsets(5.5d, 1.1d, 38d, 14);
        Vector mid = ray.getFirst().clone().midpoint(ray.getLast());
        for (int sign : new int[]{-1, 1}) {
            Vector localCenter = axis.clone().multiply(mid.getZ()).add(side.clone().multiply(sign * mid.getX()));
            Location center = origin.clone().add(localCenter).add(0d, mid.getY(), 0d);
            double turn = sign * (frame + 1) * Math.PI * 0.4d;
            double scale = 1d - 0.3d * frame;
            for (Vector point : ray) {
                Vector offset = axis.clone().multiply(point.getZ() - mid.getZ())
                        .add(side.clone().multiply(sign * (point.getX() - mid.getX())))
                        .rotateAroundY(turn).multiply(scale);
                glint(world, center.clone().add(offset), frame == 0);
            }
        }
    }

    // 以 4 刻的普攻间隔为上限，刀光只出三帧。颜色从白金过渡到琥珀色。
    public static final int SWEEP_FRAMES = 3;
    private static final Particle.DustTransition EDGE =
            new Particle.DustTransition(SEEK_WHITE, SEEK_GOLD, 0.78f);
    private static final Particle.DustTransition AFTERGLOW =
            new Particle.DustTransition(SEEK_GOLD, Color.fromRGB(238, 128, 27), 0.65f);

    private static void glint(World world, Location at, boolean bright) {
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at, 1, 0d, 0d, 0d, 0d,
                bright ? EDGE : AFTERGLOW);
    }

    /** 第一剑从左上向右下，第二剑反向。弧线中心最宽，首尾收尖。 */
    static Vector slashOffset(Vector axis, double radius, double halfAngle, boolean reverse, double progress) {
        double u = Math.clamp(progress, 0d, 1d);
        double angle = (2d * u - 1d) * (reverse ? -halfAngle : halfAngle);
        double edge = Math.sin(Math.PI * u);
        return sectorDirection(axis, Math.toRadians(angle))
                .multiply(radius * (0.84d + 0.16d * edge))
                .setY(1.48d - 0.92d * u + 0.07d * edge);
    }

    /** 每帧只画新扫过的一段。强化剑弧另带内侧余光和扇面外缘刻度。 */
    public static void slashFrame(Location origin, Vector axis, double radius, double halfAngle,
                                  boolean reverse, boolean empowered, int frame) {
        World world = origin.getWorld();
        if (world == null || frame < 0 || frame >= SWEEP_FRAMES) {
            return;
        }
        int steps = empowered ? 10 : 6;
        int count = SWEEP_FRAMES * steps;
        int end = (frame + 1) * steps;
        for (int i = frame * steps + (frame == 0 ? 0 : 1); i <= end; i++) {
            double u = (double) i / count;
            Vector offset = slashOffset(axis, radius, halfAngle, reverse, u);
            Location edge = origin.clone().add(offset);
            glint(world, edge, true);
            if (i > 0 && i < count && i % 2 == 0) {
                double width = Math.sin(u * Math.PI);
                double inset = (empowered ? 0.18d : 0.12d) * width;
                glint(world, origin.clone().add(offset.getX() * (1 - inset),
                        offset.getY() + 0.15d * width, offset.getZ() * (1 - inset)), false);
            }
            if (empowered && i % 3 == 0) {
                Vector rim = offset.setY(0).normalize().multiply(radius);
                gold(world, origin.clone().add(rim).add(0d, 0.12d, 0d), 0.68f);
            }
            if (i == end) {
                gold(world, edge, empowered ? 1.16f : 0.9f);
                if (empowered) {
                    world.spawnParticle(Particle.END_ROD, edge, 0,
                            axis.getZ() * (reverse ? -1 : 1), -0.35d,
                            axis.getX() * (reverse ? 1 : -1), 0.075d);
                }
            }
        }
    }

    /** 第三剑的白色剑脊，两侧金线在剑尖相交。强化突刺加一圈三角形收锋。 */
    public static void thrust(Location origin, Vector axis, double range, boolean empowered) {
        World world = origin.getWorld();
        if (world == null || range <= 0d) {
            return;
        }
        Vector side = new Vector(axis.getZ(), 0d, -axis.getX());
        int steps = empowered ? 24 : 18;
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            Location spine = origin.clone().add(axis.getX() * range * t,
                    0.93d + t * 0.15d, axis.getZ() * range * t);
            glint(world, spine, true);
            if (i % 2 == 0 && i < steps) {
                double width = (empowered ? 0.64d : 0.31d) * Math.sin(Math.PI * t);
                double sideOffset = width * Math.cos(t * Math.PI * 0.75d);
                Vector wing = side.clone().multiply(sideOffset).setY(width * Math.sin(t * Math.PI * 0.75d));
                glint(world, spine.clone().add(wing), false);
                glint(world, spine.clone().subtract(wing), false);
            }
        }
        Location tip = origin.clone().add(axis.getX() * range, 1.08d, axis.getZ() * range);
        if (empowered) {
            drawUprightTriangle(world, tip.clone().subtract(0d, 0.46d, 0d), side, 0.92d, 0.82f, false);
        }
        world.spawnParticle(Particle.END_ROD, tip, 0, axis.getX(), 0d, axis.getZ(), 0.12d);
    }

    /** 命中才出现短促的碎金，中心放在胸口以下，避免遮住双方视线。 */
    public static void bladeImpact(Location feet) {
        World world = feet.getWorld();
        if (world == null) {
            return;
        }
        Location center = feet.clone().add(0d, 0.96d, 0d);
        warmWhite(world, center, 1.16f);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, center, 5, 0.18d, 0.16d, 0.18d, 0d, AFTERGLOW);
        world.spawnParticle(Particle.CRIT, center, 3, 0.1d, 0.12d, 0.1d, 0.12d);
    }

    /** 闪金触发时亮起一枚四芒星，贴近胸前，不在目标头顶持续刷粒子。 */
    public static void markSpark(Location feet, Vector axis) {
        World world = feet.getWorld();
        if (world == null || axis == null) {
            return;
        }
        Location center = feet.clone().add(axis.getX() * 0.36d, 1.04d, axis.getZ() * 0.36d);
        warmWhite(world, center, 1.12f);
        for (int i : new int[]{-2, -1, 1, 2}) {
            glint(world, center.clone().add(0d, i * 0.16d, 0d), Math.abs(i) == 1);
            glint(world, center.clone().add(axis.getZ() * i * 0.12d, 0d, -axis.getX() * i * 0.12d),
                    Math.abs(i) == 1);
        }
    }

    // ───────── 三角基元（她的几何签名；全部纯几何 + dust）─────────

    /**
     * **竖立正三角形的本地采样点**（纯函数 ⇒ 离线可测）：底边中心在原点、底宽 = 高（正三角），
     * 顶点朝上；每条边 {@code edgeSteps} 个内点 + 三个顶点。
     *
     * <p>本地系：x = 底边方向（由调用方映射到世界），y = 高度。
     */
    public static List<Vector> triangleOffsets(double height, int edgeSteps) {
        List<Vector> points = new ArrayList<>();
        if (height <= 0d || edgeSteps <= 0) {
            return points;
        }
        double half = height / 2d;
        //三个顶点：底左 / 底右 / 顶
        Vector[] vertices = {new Vector(-half, 0d, 0d), new Vector(half, 0d, 0d),
                new Vector(0d, height, 0d)};
        for (int edge = 0; edge < 3; edge++) {
            Vector from = vertices[edge];
            Vector to = vertices[(edge + 1) % 3];
            for (int step = 0; step < edgeSteps; step++) {
                double t = step / (double) edgeSteps;
                points.add(new Vector(from.getX() + (to.getX() - from.getX()) * t,
                        from.getY() + (to.getY() - from.getY()) * t, 0d));
            }
        }
        return points;
    }

    /**
     * **画一枚竖立的正三角形**（底边中心落在 {@code baseCenter}、平面由 {@code faceDir} 朝向决定）。
     *
     * @param faceDir 平面的水平朝向（三角形"面对"的方向；null ⇒ 世界 +x）
     * @param vertex 顶点是否补白色 END_ROD（收锋提亮）
     */
    public static void drawUprightTriangle(World world, Location baseCenter, Vector faceDir,
                                           double height, float dustSize, boolean vertex) {
        if (world == null || baseCenter == null) {
            return;
        }
        Vector face = horizontalUnit(faceDir);
        if (face == null) {
            face = new Vector(1d, 0d, 0d);
        }
        for (Vector offset : triangleOffsets(height, 4)) {
            Location at = baseCenter.clone().add(face.getX() * offset.getX(), offset.getY(),
                    face.getZ() * offset.getX());
            gold(world, at, dustSize);
        }
        if (vertex) {
            Location apex = baseCenter.clone().add(0d, height, 0d);
            world.spawnParticle(Particle.END_ROD, apex, 2, 0.02d, 0.02d, 0.02d, 0.01d);
        }
    }

    /** **突刺拖尾**（金色斩击突刺变体 / 理与义短突进）：从 from 到 to 的金点连线，一拍即散。 */
    public static void goldDashTrail(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        delta.setY(0d);
        double length = delta.length();
        if (length < 1.0E-6d) {
            return;
        }
        int steps = (int) Math.ceil(length / 0.35d);
        Vector step = delta.multiply(1d / steps);
        for (int i = 0; i <= steps; i++) {
            Location at = from.clone().add(step.clone().multiply(i));
            gold(world, at, 1.0f);
            if (i % 3 == 0) {
                warmWhite(world, at.clone().add(0d, 0.24d, 0d), 0.7f);
            }
        }
    }

    /** **挑飞爆发**（理与义落点）：金环 + 三根短竖光。 */
    public static void launchBurst(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2d * i / 24d;
            gold(world, at.clone().add(Math.cos(a) * 3.0d, 0.15d, Math.sin(a) * 3.0d), 1.1f);
        }
        for (int p = 0; p < 3; p++) {
            double angle = 2d * Math.PI * p / 3d;
            Location pillar = at.clone().add(0.8d * Math.cos(angle), 0d, 0.8d * Math.sin(angle));
            for (int h = 0; h < 6; h++) {
                warmWhite(world, pillar.clone().add(0d, 0.5d + h * 0.55d, 0d), 0.85f);
            }
            world.spawnParticle(Particle.END_ROD, pillar.clone().add(0d, 3.6d, 0d), 1, 0d, 0d, 0d, 0d);
        }
    }

    /** **被挑飞者身上的金光柱尖**（追击目标的可视提示，短命 dust 不占预算）。 */
    public static void launchMark(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        for (int h = 0; h < 5; h++) {
            gold(world, at.clone().add(0d, 0.4d + h * 0.5d, 0d), 0.9f);
        }
    }

    /** **刷新漩涡**（存在与消亡收尾的一拍）：金白双色的小旋涡 + 顶灯。 */
    public static void refreshSwirl(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        for (int i = 0; i < 20; i++) {
            double t = i / 20d;
            double a = Math.PI * 3d * t;
            double r = 1.6d * (1d - 0.6d * t);
            Location point = at.clone().add(Math.cos(a) * r, 0.2d + t * 2.2d, Math.sin(a) * r);
            gold(world, point, 0.9f);
            if (i % 4 == 0) {
                warmWhite(world, point, 0.7f);
            }
        }
        world.spawnParticle(Particle.END_ROD, at.clone().add(0d, 2.6d, 0d), 2, 0.08d, 0.08d, 0.08d, 0.01d);
    }

    /**
     * **充能提示**（金色斩击在手时）：一枚绕身旋转的小正三角轮廓 —— 她的几何签名
     * （比三个点更"个性"，也在为三技能的大三角阵做视觉铺垫）。
     */
    public static void chargeHint(World world, Location at, double phase) {
        if (world == null || at == null) {
            return;
        }
        //旋转的"朝向"：绕一圈 ⇒ 三角形跟着转
        double a = phase;
        Vector face = new Vector(Math.cos(a), 0d, Math.sin(a));
        Vector facePerp = new Vector(-face.getZ(), 0d, face.getX());
        Location base = at.clone().add(facePerp.getX() * 0.95d, 0.35d, facePerp.getZ() * 0.95d);
        for (Vector offset : triangleOffsets(0.7d, 3)) {
            Location point = base.clone().add(face.getX() * offset.getX(), offset.getY(),
                    face.getZ() * offset.getX());
            gold(world, point, 0.85f);
        }
    }

    // ───────── 一技能：路径三角门 / 冲刺流光 / 落点三角迸发 ─────────

    /**
     * **突进道路上的三角门**（2026-11-24 需求：突进道路上竖的正三角）：
     * 沿 {@code from → to} 每 2 格立一枚竖立正三角（平面朝突进方向 ⇒ 施法者一路"穿门而过"）。
     */
    public static void dashTriangleGates(World world, Location from, Vector axis, double distance) {
        dashTriangleGates(world, from, axis, 0d, distance);
    }

    /** 只点亮下一步会穿过的门，避免四个门同时叠在准星上。 */
    static void dashTriangleGates(World world, Location from, Vector axis, double previous, double distance) {
        if (world == null || from == null || axis == null || distance <= 0d) {
            return;
        }
        Vector side = new Vector(axis.getZ(), 0d, -axis.getX());
        for (double t = 1.0d; t < distance; t += 2.0d) {
            if (t < previous) {
                continue;
            }
            Location base = from.clone().add(axis.getX() * t, 0d, axis.getZ() * t);
            drawUprightTriangle(world, base, side, 1.21d, 0.75f, false);
        }
    }

    /**
     * **冲刺流光一拍**（我加的：逐刻位移时身侧的两三道短流光 + 一点末地烛——
     * "破风而行"的速度感；END_ROD 带反向初速 ⇒ 留在原地拉出细尾）。
     */
    public static void speedStreaks(World world, Location at, Vector axis) {
        if (world == null || at == null || axis == null) {
            return;
        }
        Vector side = new Vector(axis.getZ(), 0d, -axis.getX());
        for (int sign = -1; sign <= 1; sign += 2) {
            Location point = at.clone().add(side.getX() * sign * 0.7d, 0.94d, side.getZ() * sign * 0.7d);
            world.spawnParticle(Particle.END_ROD, point, 0,
                    (float) (-axis.getX() * 0.25d), 0.02f, (float) (-axis.getZ() * 0.25d), 0.35d);
            for (int i = 0; i < 3; i++) {
                glint(world, point, i == 0);
                point.subtract(axis.getX() * 0.32d, 0.09d, axis.getZ() * 0.32d);
            }
        }
    }

    /** 回旋斩的双刃沿相反方向同时起扫，三帧扫完整周。三角形只在落地时出现一次。 */
    public static void triangleBurst(World world, Location center, int frame) {
        if (world == null || center == null || frame < 0 || frame >= SWEEP_FRAMES) {
            return;
        }
        if (frame == 0) {
            drawUprightTriangle(world, center, new Vector(1d, 0d, 0d), 1.35d, 0.84f, true);
        }
        for (int blade = 0; blade < 2; blade++) {
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * (blade + (frame + i / 12d) / SWEEP_FRAMES);
                double x = Math.cos(a), z = Math.sin(a);
                double y = 0.83d + Math.sin(2d * a) * 0.28d;
                glint(world, center.clone().add(x * 4.4d, y, z * 4.4d), true);
                if (i % 2 == 0) {
                    glint(world, center.clone().add(x * 3.9d, y + 0.12d, z * 3.9d), false);
                }
                if (i % 3 == 0) {
                    gold(world, center.clone().add(x * 5d, 0.12d, z * 5d), 0.75f);
                }
            }
        }
    }

    // ───────── 二技能：前摇聚拢 / 落点三角风暴 / 受害者上升三角流 ─────────

    /**
     * **挑飞前摇一帧**（2026-11-24 需求：0.1 秒突进前摇）：三面小三角从 3 格外向脚下聚拢
     * （{@code frame} 0→2 ⇒ 半径 3→1），脚下金尘上涌 —— "蓄势"的读感。
     */
    public static void windupTriangles(World world, Location center, Vector axis, int frame) {
        if (world == null || center == null || frame < 0) {
            return;
        }
        double radius = 3.0d - frame * 0.8d;
        for (int i = 0; i < 3; i++) {
            double a = Math.PI * 2d * i / 3d + frame * 0.5d;
            Vector dir = new Vector(Math.cos(a), 0d, Math.sin(a));
            Location base = center.clone().add(dir.getX() * radius, 0d, dir.getZ() * radius);
            drawUprightTriangle(world, base, axis, 0.9d, 1.0f, false);
        }
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2d * i / 6d + frame;
            world.spawnParticle(Particle.END_ROD, center.clone().add(
                    Math.cos(a) * 0.6d, 0.1d, Math.sin(a) * 0.6d), 0, 0f, 0.45f, 0f, 0.35d);
        }
    }

    /**
     * **挑飞三角风暴**（2026-11-24 需求：大量三角形粒子）：落点地面 8 方向三角圈
     * （两层大小交错）+ 上升的碎三角流（带向上初速的 dust ⇒ 顺着挑飞方向"喷上去"）。
     */
    public static void triangleStorm(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2d * i / 8d;
            boolean outer = i % 2 == 0;
            double radius = outer ? 2.6d : 1.45d;
            Vector tangent = new Vector(-Math.sin(a), 0d, Math.cos(a));
            Location base = center.clone().add(Math.cos(a) * radius, 0d, Math.sin(a) * radius);
            drawUprightTriangle(world, base, tangent, outer ? 1.25d : 0.75d, 0.9f, outer);
        }
        //上升碎三角流：每个方向 1 粒带向上初速的金 dust（count=0 ⇒ 方向即速度）
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * 2d * i / 10d;
            Location at = center.clone().add(Math.cos(a) * 1.5d, 0.3d, Math.sin(a) * 1.5d);
            world.spawnParticle(Particle.DUST, at, 0,
                    (float) Math.cos(a) * 0.12f, 0.55f, (float) Math.sin(a) * 0.12f, 0.6d,
                    new Particle.DustOptions(SEEK_GOLD, 1.1f));
        }
    }

    /**
     * **被挑飞者身上的上升三角流**（受害者可视化：3 层三角沿一条竖线快速上飘）。
     */
    public static void launchTriangleStream(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        for (int layer = 0; layer < 3; layer++) {
            Location base = at.clone().add(0d, 0.3d + layer * 0.7d, 0d);
            for (Vector offset : triangleOffsets(0.55d, 2)) {
                Location point = base.clone().add(offset.getX(), offset.getY(), 0d);
                world.spawnParticle(Particle.DUST, point, 0, 0f, 0.5f, 0f, 0.45d,
                        new Particle.DustOptions(SEEK_GOLD, 0.95f));
            }
        }
    }

    // ───────── 三技能：三角法阵 / 收束 / 爆裂 / 闪升 ─────────

    /**
     * **侧翼三角阵一帧**（2026-11-24 需求：左右 3 格处各 3 层大中小正三角形，引导期间错位旋转）。
     *
     * <p>一侧 = 3 层嵌套三角（高 2.4 / 1.7 / 1.0），每层绕自己的竖轴旋转，层间相位
     * 错开（{@code rotation} 由调用方按层推进）⇒ "错位旋转"。
     *
     * @param sideSign 在中心左侧（-1）还是右侧（+1，沿 {@code sideBase} 方向）
     * @param radius   距中心的距离（推进阶段由调用方逐帧收小）
     * @param rotation 本帧旋转角（弧度）
     */
    public static void sigilTriangleSet(World world, Location center, Vector sideBase,
                                        int sideSign, double radius, double rotation) {
        if (world == null || center == null || sideBase == null) {
            return;
        }
        Vector offsetDir = sideBase.clone().multiply(sideSign);
        Location base = center.clone().add(offsetDir.getX() * radius, 0d, offsetDir.getZ() * radius);
        double[] heights = {2.4d, 1.7d, 1.0d};
        for (int layer = 0; layer < heights.length; layer++) {
            //层的"面对方向"随旋转角走 ⇒ 整个三角在绕竖轴转；层间相位错开 60°
            double a = rotation + layer * Math.PI / 3d * sideSign;
            Vector face = new Vector(Math.cos(a), 0d, Math.sin(a));
            // 由外至内逐层减细，留出阵心和金剑轮廓，避免向视线持续喷射末地烛。
            for (Vector offset : triangleOffsets(heights[layer], 4 - layer)) {
                Location point = base.clone().add(face.getX() * offset.getX(), offset.getY(),
                        face.getZ() * offset.getX());
                if (layer == 0) {
                    glint(world, point, true);
                } else {
                    gold(world, point, layer == 1 ? 0.82f : 0.64f);
                }
            }
        }
    }

    /**
     * **法阵爆裂一拍**（收束到位后的"随后爆裂"）：末地烛爆心 + 6 片带外向初速的碎三角飞出
     * + 金尘圆盘。一次性画面，不加后续任务。
     */
    public static void sigilDetonate(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        world.spawnParticle(Particle.END_ROD, center.clone().add(0d, 1.1d, 0d),
                14, 0.7d, 0.7d, 0.7d, 0.06d);
        world.spawnParticle(Particle.DUST, center.clone().add(0d, 0.7d, 0d), 0,
                0f, 0f, 0f, 0d, new Particle.DustOptions(SEEK_WHITE, 2.2f));
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2d * i / 6d;
            Vector dir = new Vector(Math.cos(a), 0d, Math.sin(a));
            //碎三角：以带外向初速的 3 点近似（三角太小、用速度飞出去比逐点画更"炸"）
            for (int p = 0; p < 3; p++) {
                Location at = center.clone().add(dir.getX() * (0.4d + p * 0.3d),
                        0.8d + (p == 2 ? 0.7d : 0d), dir.getZ() * (0.4d + p * 0.3d));
                world.spawnParticle(Particle.DUST, at, 0,
                        (float) dir.getX() * 0.5f, 0.16f, (float) dir.getZ() * 0.5f, 0.7d,
                        new Particle.DustOptions(SEEK_GOLD, 1.2f));
            }
        }
    }

    /**
     * **闪升三角一拍**（2026-11-24 需求：角色位置 0.2 秒一闪的快速上升平面三角，持续 1 秒）：
     * 三面竖直平面三角（朝向随 {@code seed} 错开）以 0.45/刻 的初速整体上射，
     * dust 短命 ⇒ 看上去就是"三角形一道道闪着往上窜"。
     */
    public static void flashRiseTriangles(World world, Location at, int seed) {
        if (world == null || at == null) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            double a = Math.PI * 2d * (i + seed % 3) / 3d;
            Vector face = new Vector(Math.cos(a), 0d, Math.sin(a));
            Location base = at.clone().add(Math.cos(a) * 0.7d, 0.2d, Math.sin(a) * 0.7d);
            for (Vector offset : triangleOffsets(1.1d, 3)) {
                Location point = base.clone().add(face.getX() * offset.getX(), offset.getY(),
                        face.getZ() * offset.getX());
                world.spawnParticle(Particle.DUST, point, 0, 0f, 0.45f, 0f, 0.6d,
                        new Particle.DustOptions(SEEK_GOLD, 1.05f));
                if (offset.getY() > 0.9d) {
                    world.spawnParticle(Particle.END_ROD, point, 1, 0d, 0d, 0d, 0d);
                }
            }
        }
    }
}
