package com.shadowHunterRolesPlugin.roleComponent.custom.hunter;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

import java.util.Random;

/**
 * 猎手的粒子工具，无状态，只把观感形状算成坐标并生成粒子，传入 {@code null} 时静默返回。
 * 组件只决定什么时候画、画在哪，主题色集中在本类的常量里。
 */
public final class HunterVfx {

    private HunterVfx() {
    }

    // ===== 主题色 =====

    public static final Color MARK_PURPLE = Color.fromRGB(168, 64, 232);

    public static final Color THRUST_VIOLET = Color.fromRGB(206, 152, 255);

    public static final Color SOUL_CYAN = Color.fromRGB(92, 220, 236);

    /** 墨紫，介于主紫与黑之间，用于环的外圈和吸入尾迹。 */
    public static final Color INK_PURPLE = Color.fromRGB(78, 24, 112);

    /** 近黑带紫调，比纯黑亮一点，暗处仍能看出层次。 */
    public static final Color INK_BLACK = Color.fromRGB(22, 10, 30);

    // ===== 几何常量 =====

    /** 菱形四个顶点到中心的距离。 */
    public static final double DIAMOND_RADIUS = 0.9d;

    /** 菱形边框相对目标脚底的高度。 */
    public static final double DIAMOND_HEIGHT = 0.8d;

    /** 菱形每条边铺的粒子数。 */
    private static final int DIAMOND_POINTS_PER_EDGE = 6;

    /** 穿刺轨迹的相邻粒子间距（格）。 */
    private static final double THRUST_STEP = 0.35d;

    private static final float DUST_SIZE_MAIN = 1.1f;

    private static final float DUST_SIZE_SUB = 0.8f;

    /** 只用于装饰性抖动的随机源。 */
    private static final Random JITTER = new Random();

    // ===== 通用 =====

    /** 放一颗指定颜色的粉尘粒子，任一入参为 {@code null} 时静默返回。 */
    public static void dust(World world, Location at, Color color, float size) {
        if (world == null || at == null || color == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, new Particle.DustOptions(color, size));
    }

    // ===== 猎杀 =====

    /** 一簇灵魂沙粒子，外面叠一小撮灵魂火做体积感。 */
    public static void soulClusterHunterPreyMark(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        world.spawnParticle(Particle.SOUL, center, 7, 0.35d, 0.45d, 0.35d, 0.01d);
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, center, 4, 0.25d, 0.35d, 0.25d, 0.005d);
    }

    /** 在目标脚底上方 {@value #DIAMOND_HEIGHT} 格处画一个紫色水平菱形边框。 */
    public static void purpleDiamondHunterPreyMark(World world, Location feet) {
        diamondHunterMark(world, feet, DIAMOND_RADIUS, MARK_PURPLE, DUST_SIZE_MAIN);
    }

    // ===== 拉回 =====

    /** 与标记同形的紫色菱形边框，半径略大一圈以便区分。 */
    public static void purpleDiamondHunterPullHit(World world, Location feet) {
        diamondHunterMark(world, feet, DIAMOND_RADIUS * 1.2d, MARK_PURPLE, DUST_SIZE_MAIN);
    }

    /** 暴击粒子加单个爆炸粒子。 */
    public static void critBurstHunterPullHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.CRIT, at, 14, 0.3d, 0.4d, 0.3d, 0.12d);
        // 单个爆炸粒子，数量恰为 1
        world.spawnParticle(Particle.EXPLOSION, at, 1, 0d, 0d, 0d, 0d);
    }

    /** 从 {@code from} 到 {@code to} 铺一条紫与墨紫交替的直线粒子模拟穿刺，两端各补一个爆点。 */
    public static void purpleThrustHunterPullCast(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        double distance = from.distance(to);
        if (distance <= 0.001d) {
            dust(world, to, INK_PURPLE, DUST_SIZE_MAIN);
            return;
        }
        int steps = Math.max(2, (int) Math.ceil(distance / THRUST_STEP));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Location at = from.clone().add(
                    (to.getX() - from.getX()) * t,
                    (to.getY() - from.getY()) * t,
                    (to.getZ() - from.getZ()) * t);
            // 主轨，紫与墨紫交替
            dust(world, at, (i % 2 == 0) ? MARK_PURPLE : INK_PURPLE, DUST_SIZE_MAIN);
            // 每 3 段一颗灵魂
            if (i % 3 == 0) {
                world.spawnParticle(Particle.SOUL, at, 1, 0.06d, 0.06d, 0.06d, 0.004d);
            }
        }
        // 速度线，主轨两侧各一条更细的平行线，只取中段
        Vector axis = to.toVector().subtract(from.toVector());
        if (axis.lengthSquared() > 1.0E-6d) {
            axis.normalize();
            Vector up = new Vector(0d, 1d, 0d);
            Vector right = axis.getCrossProduct(up);
            if (right.lengthSquared() < 1.0E-6d) {
                right = new Vector(1d, 0d, 0d);
            }
            right.normalize();
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 6; i++) {
                    double t = 0.22d + 0.56d * i / 5d;
                    Location at = from.clone().add(axis.clone().multiply(distance * t))
                            .add(right.clone().multiply(side * 0.42d))
                            .add(0d, 0.18d, 0d);
                    dust(world, at, side > 0 ? INK_PURPLE : INK_BLACK, DUST_SIZE_SUB);
                }
            }
        }
        // 两端爆点
        ringHunterBurst(world, from, 0.65d, INK_PURPLE, 10, 0d);
        world.spawnParticle(Particle.CRIT, from, 8, 0.25d, 0.25d, 0.25d, 0.12d);
        ringHunterBurst(world, to, 1.0d, MARK_PURPLE, 14, 0d);
        world.spawnParticle(Particle.CRIT, to, 14, 0.35d, 0.35d, 0.35d, 0.16d);
        world.spawnParticle(Particle.SOUL, to, 8, 0.3d, 0.35d, 0.3d, 0.02d);
    }

    /** 在被拽的目标与锚点之间铺一条锁链，目标脚下补一圈冲击环。每刻调用，灵魂粒子刻意放得稀疏。 */
    public static void pullTetherHunterPullDrag(World world, Location target, Location anchor) {
        if (world == null || target == null || anchor == null) {
            return;
        }
        double distance = target.distance(anchor);
        int steps = Math.max(3, (int) Math.ceil(distance / 0.55d));
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / (steps + 1);
            Location at = target.clone().add(
                    (anchor.getX() - target.getX()) * t,
                    (anchor.getY() - target.getY()) * t + 0.6d,
                    (anchor.getZ() - target.getZ()) * t);
            // 链环，每第 3 段放大一号当锁扣
            boolean lock = i % 3 == 0;
            dust(world, at, lock ? MARK_PURPLE : INK_PURPLE, lock ? DUST_SIZE_MAIN : DUST_SIZE_SUB);
            // 灵魂粒子刻意稀疏，每 8 段一颗
            if (i % 8 == 0) {
                world.spawnParticle(Particle.SOUL, at, 1, 0.05d, 0.05d, 0.05d, 0.004d);
            }
        }
        ringHunterBurst(world, target, 0.7d, INK_PURPLE, 8, 0.05d);
        world.spawnParticle(Particle.SMOKE, target.clone().add(0d, 0.1d, 0d), 3, 0.2d, 0.05d, 0.2d, 0.01d);
        world.spawnParticle(Particle.SOUL, target.clone().add(0d, 0.9d, 0d), 1, 0.18d, 0.2d, 0.18d, 0.01d);
    }

    // ===== 遗愤 =====

    /** 普攻命中时目标胸口一小簇灵魂青，只是轻量反馈。 */
    public static void hitSoulHunterGrudgeAttack(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.SOUL, at, 3, 0.2d, 0.25d, 0.2d, 0.005d);
        dust(world, at, SOUL_CYAN, DUST_SIZE_SUB);
    }

    /** 打中被标记者时的重特效，灵魂粒子、双色粉尘、暴击加一圈菱形边框。 */
    public static void consumeBurstHunterGrudgeMarkedHit(World world, Location at, Location feet) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.SOUL, at, MARK_CONSUME_SOUL_COUNT, 0.45d, 0.55d, 0.45d, 0.02d);
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, at, 10, 0.35d, 0.45d, 0.35d, 0.01d);
        world.spawnParticle(Particle.CRIT, at, 18, 0.4d, 0.5d, 0.4d, 0.14d);
        for (int i = 0; i < 10; i++) {
            dust(world, at.clone().add(
                    (JITTER.nextDouble() - 0.5d) * 1.1d,
                    (JITTER.nextDouble() - 0.5d) * 1.1d,
                    (JITTER.nextDouble() - 0.5d) * 1.1d), (i % 2 == 0) ? MARK_PURPLE : SOUL_CYAN, DUST_SIZE_MAIN);
        }
        if (feet != null) {
            purpleDiamondHunterPullHit(world, feet);
        }
    }

    private static final int MARK_CONSUME_SOUL_COUNT = 22;

    // ===== 扑击 =====

    /** 沿位移拉一条划痕，两侧补灵魂，后缘一圈外扩环。每刻调用，连成一条尾迹。 */
    public static void dashTrailHunterPounceDash(World world, Location at, Location from, Location to) {
        if (world == null || at == null) {
            return;
        }
        if (from != null && to != null) {
            double distance = from.distance(to);
            int steps = Math.max(1, (int) Math.ceil(distance / THRUST_STEP));
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                Location point = from.clone().add(
                        (to.getX() - from.getX()) * t,
                        (to.getY() - from.getY()) * t,
                        (to.getZ() - from.getZ()) * t);
                // 划痕主体，紫与墨紫交替
                dust(world, point, (i % 2 == 0) ? MARK_PURPLE : INK_PURPLE, DUST_SIZE_SUB);
                if (i % 2 == 0) {
                    world.spawnParticle(Particle.SOUL, point.clone().add(0d, 0.35d, 0d), 1, 0.28d, 0.1d, 0.28d, 0.008d);
                }
            }
        }
        // 后缘外扩环
        ringHunterBurst(world, at.clone().add(0d, 0.55d, 0d), 0.55d, INK_PURPLE, 8, 0d);
        // 气浪、擦地烟和火星
        world.spawnParticle(Particle.CLOUD, at, 5, 0.25d, 0.2d, 0.25d, 0.03d);
        world.spawnParticle(Particle.SMOKE, at.clone().add(0d, -0.45d, 0d), 4, 0.22d, 0.05d, 0.22d, 0.01d);
        world.spawnParticle(Particle.CRIT, at.clone().add(0d, 0.7d, 0d), 4, 0.2d, 0.2d, 0.2d, 0.08d);
    }

    // ===== 遁形 =====

    /** 在球壳内随机位置放紫色粉尘，像紫雾在周身浮出。 */
    public static void randomPurpleHunterStealth(World world, Location center, int count, double radius) {
        if (world == null || center == null || count <= 0 || radius <= 0d) {
            return;
        }
        for (int i = 0; i < count; i++) {
            double theta = JITTER.nextDouble() * Math.PI * 2d;
            double phi = Math.acos(2d * JITTER.nextDouble() - 1d);
            double r = radius * Math.cbrt(JITTER.nextDouble());
            Location at = center.clone().add(
                    r * Math.sin(phi) * Math.cos(theta),
                    radius * 0.6d + r * Math.cos(phi) * 0.8d,
                    r * Math.sin(phi) * Math.sin(theta));
            dust(world, at, MARK_PURPLE, DUST_SIZE_SUB);
        }
    }

    /** 随机位置放药水漩涡粒子，颜色在青与紫之间随机。 */
    public static void potionSpiralHunterStealth(World world, Location center, int count, double radius) {
        if (world == null || center == null || count <= 0 || radius <= 0d) {
            return;
        }
        for (int i = 0; i < count; i++) {
            Location at = center.clone().add(
                    (JITTER.nextDouble() - 0.5d) * radius * 2d,
                    JITTER.nextDouble() * radius * 1.6d,
                    (JITTER.nextDouble() - 0.5d) * radius * 2d);
            world.spawnParticle(Particle.ENTITY_EFFECT, at, 1, 0d, 0d, 0d, 0d,
                    JITTER.nextBoolean() ? MARK_PURPLE : SOUL_CYAN);
        }
    }

    // ===== 扑击起手与命中 =====

    /** 扑击起手聚气，脚下双环、八方向上浮的灵魂和身前一道前向风压，只画一帧。 */
    public static void castGatherHunterPounceCharge(World world, Location feet) {
        if (world == null || feet == null) {
            return;
        }
        // 脚下同心双环
        ringHunterBurst(world, feet, 1.35d, MARK_PURPLE, 16, 0.05d);
        ringHunterBurst(world, feet, 0.85d, INK_PURPLE, 10, 0.05d);
        // 八方向上浮的残魂
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2d * i / 8d;
            Location at = feet.clone().add(Math.cos(angle) * 1.05d, 0.15d + i * 0.12d, Math.sin(angle) * 1.05d);
            world.spawnParticle(Particle.SOUL, at, 1, 0.02d, 0.02d, 0.02d, 0.008d);
        }
        // 前向风压
        Vector forward = feet.getDirection();
        forward.setY(0d);
        if (forward.lengthSquared() < 1.0E-6d) {
            forward = new Vector(0d, 0d, 1d);
        }
        forward.normalize();
        for (int i = 1; i <= 4; i++) {
            Location at = feet.clone().add(forward.clone().multiply(0.55d * i)).add(0d, 0.35d, 0d);
            dust(world, at, i % 2 == 0 ? MARK_PURPLE : INK_PURPLE, DUST_SIZE_SUB);
        }
    }

    /** 扑击撕咬命中，三道爪痕、灵魂爆点、暴击火星、单发爆炸，脚下再有冲击环和上冲魂柱。 */
    public static void biteImpactHunterPounceImpact(World world, Location chest, Location feet, Vector axis) {
        if (world == null || chest == null) {
            return;
        }
        // 三道爪痕，横向排开，从胸口斜向下划
        Vector forward = axis == null ? new Vector(0d, 0d, 1d) : axis.clone();
        forward.setY(0d);
        if (forward.lengthSquared() < 1.0E-6d) {
            forward = new Vector(0d, 0d, 1d);
        }
        forward.normalize();
        Vector lateral = new Vector(-forward.getZ(), 0d, forward.getX());
        for (int claw = -1; claw <= 1; claw++) {
            double offset = claw * 0.38d;
            Location start = chest.clone()
                    .add(lateral.clone().multiply(offset))
                    .add(forward.clone().multiply(-0.2d))
                    .add(0d, 0.85d, 0d);
            Location end = chest.clone()
                    .add(lateral.clone().multiply(offset * 1.6d))
                    .add(forward.clone().multiply(0.15d))
                    .add(0d, -0.55d, 0d);
            for (int i = 0; i <= 5; i++) {
                double t = (double) i / 5d;
                Location at = start.clone().add(
                        (end.getX() - start.getX()) * t,
                        (end.getY() - start.getY()) * t,
                        (end.getZ() - start.getZ()) * t);
                dust(world, at, claw == 0 ? MARK_PURPLE : INK_PURPLE, claw == 0 ? DUST_SIZE_MAIN : DUST_SIZE_SUB);
            }
        }
        // 命中核心
        world.spawnParticle(Particle.SOUL, chest, 14, 0.4d, 0.5d, 0.4d, 0.03d);
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, chest, 8, 0.3d, 0.4d, 0.3d, 0.015d);
        world.spawnParticle(Particle.CRIT, chest, 16, 0.45d, 0.55d, 0.45d, 0.18d);
        world.spawnParticle(Particle.SWEEP_ATTACK, chest, 2, 0.25d, 0.25d, 0.25d, 0d);
        world.spawnParticle(Particle.EXPLOSION, chest, 1, 0d, 0d, 0d, 0d);
        // 脚下的冲击环和上冲魂柱
        if (feet != null) {
            ringHunterBurst(world, feet, 1.5d, MARK_PURPLE, 18, 0.05d);
            for (int i = 0; i < 6; i++) {
                world.spawnParticle(Particle.SOUL, feet.clone().add(0d, 0.1d + i * 0.22d, 0d),
                        1, 0.18d, 0.05d, 0.18d, 0.01d);
            }
        }
    }

    /** 扑击咬空时的轻量反馈，一小圈环加零星火星与烟，比命中轻得多。 */
    public static void whiffHunterPounceWhiff(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        ringHunterBurst(world, at, 1.0d, INK_PURPLE, 12, 0.05d);
        world.spawnParticle(Particle.CRIT, at.clone().add(0d, 1.0d, 0d), 6, 0.3d, 0.25d, 0.3d, 0.05d);
        world.spawnParticle(Particle.SMOKE, at.clone().add(0d, 0.2d, 0d), 3, 0.2d, 0.05d, 0.2d, 0.01d);
    }

    // ===== 拉回过程 =====

    /**
     * 拉回蓄力汇聚，引导期间逐刻调用。一圈垂直面的吸入环随引导收束，白点只在最外圈向里挪。
     * {@code center} 由组件给在胸前偏下并前移，不要给眼睛位置，否则会挡准星。
     */
    public static void channelGatherHunterPullChannel(World world, Location center, Vector forward, int tick) {
        if (world == null || center == null) {
            return;
        }
        Vector axis = forward == null ? new Vector(0d, 0d, 1d) : forward.clone();
        axis.setY(0d);
        if (axis.lengthSquared() < 1.0E-6d) {
            axis = new Vector(0d, 0d, 1d);
        }
        axis.normalize();
        Vector right = axis.getCrossProduct(new Vector(0d, 1d, 0d));
        if (right.lengthSquared() < 1.0E-6d) {
            right = new Vector(1d, 0d, 0d);
        }
        right.normalize();
        Vector up = right.getCrossProduct(axis).normalize();

        int total = 5;
        int t = Math.max(0, Math.min(tick, total));
        double progress = (double) t / total;
        // 外圈和内圈随进度收束，整圈随进度旋转
        double outer = 1.10d - 0.45d * progress;
        double inner = 0.62d - 0.50d * progress;
        double spin = progress * Math.PI * 1.5d;

        // 白点只在最外圈，随外圈收缩向里挪
        for (int i = 0; i < 4; i++) {
            double angle = spin + Math.PI * 2d * i / 4d;
            Location at = center.clone()
                    .add(right.clone().multiply(Math.cos(angle) * outer))
                    .add(up.clone().multiply(Math.sin(angle) * outer * 0.5d));
            world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
        }
        // 吸入环，三色交替，半径内外交错
        for (int i = 0; i < 10; i++) {
            double angle = spin + Math.PI * 2d * i / 10d;
            double r = inner + (outer - inner) * (i % 2 == 0 ? 0.18d : 0.62d);
            Location at = center.clone()
                    .add(right.clone().multiply(Math.cos(angle) * r))
                    .add(up.clone().multiply(Math.sin(angle) * r * 0.5d));
            Color color = (i % 3 == 0) ? INK_BLACK : ((i % 3 == 1) ? MARK_PURPLE : INK_PURPLE);
            dust(world, at, color, i % 2 == 0 ? DUST_SIZE_SUB : DUST_SIZE_MAIN);
        }
        // 吸入尾迹
        for (int i = 0; i < 3; i++) {
            double angle = spin + Math.PI * 2d * i / 3d;
            for (int k = 1; k <= 3; k++) {
                double r = inner + (outer - inner) * (k / 4d);
                Location at = center.clone()
                        .add(right.clone().multiply(Math.cos(angle) * r))
                        .add(up.clone().multiply(Math.sin(angle) * r * 0.5d));
                dust(world, at, INK_PURPLE, DUST_SIZE_SUB);
            }
        }
        // 核心，吸满时补两颗火星
        dust(world, center, INK_BLACK, DUST_SIZE_MAIN * 1.3f);
        if (t >= total) {
            world.spawnParticle(Particle.CRIT, center, 2, 0.06d, 0.06d, 0.06d, 0.01d);
        }
    }

    /** 以被命中者为心，沿拉回方向的垂直平面炸开 8 道放射线，越接近水平方向越长。 */
    public static void impactFanHunterPullHit(World world, Location chest, Vector pullDirection) {
        if (world == null || chest == null) {
            return;
        }
        Vector axis = pullDirection == null ? new Vector(0d, 0d, 1d) : pullDirection.clone();
        if (axis.lengthSquared() < 1.0E-6d) {
            axis = new Vector(0d, 0d, 1d);
        }
        axis.normalize();
        Vector right = axis.getCrossProduct(new Vector(0d, 1d, 0d));
        if (right.lengthSquared() < 1.0E-6d) {
            right = new Vector(1d, 0d, 0d);
        }
        right.normalize();
        Vector up = right.getCrossProduct(axis).normalize();
        for (int ray = 0; ray < 8; ray++) {
            double angle = Math.PI * 2d * ray / 8d;
            Vector dir = right.clone().multiply(Math.cos(angle)).add(up.clone().multiply(Math.sin(angle)));
            double length = 0.85d + 0.45d * Math.abs(Math.cos(angle));
            for (int i = 1; i <= 4; i++) {
                double d = length * i / 4d;
                Location at = chest.clone().add(dir.clone().multiply(d));
                dust(world, at, i % 2 == 0 ? MARK_PURPLE : INK_PURPLE,
                        i == 4 ? DUST_SIZE_MAIN : DUST_SIZE_SUB);
            }
        }
        world.spawnParticle(Particle.SOUL, chest, 10, 0.35d, 0.45d, 0.35d, 0.02d);
        world.spawnParticle(Particle.CRIT, chest, 12, 0.4d, 0.45d, 0.4d, 0.16d);
    }

    /** 拉回等待期间逐刻调用，目标与锚点之间一条暗紫虚线，目标身上的锁环随剩余刻收缩。 */
    public static void delayLockHunterPullDelay(World world, Location targetChest, Location anchor, int remainingTicks) {
        if (world == null || targetChest == null || anchor == null) {
            return;
        }
        // 暗紫虚线，比拖拽时的锁链稀疏
        double distance = targetChest.distance(anchor);
        int steps = Math.max(2, (int) Math.ceil(distance / 1.1d));
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / (steps + 1);
            Location at = targetChest.clone().add(
                    (anchor.getX() - targetChest.getX()) * t,
                    (anchor.getY() - targetChest.getY()) * t,
                    (anchor.getZ() - targetChest.getZ()) * t);
            dust(world, at, INK_PURPLE, DUST_SIZE_SUB);
        }
        // 锁环半径随剩余刻收缩
        int total = 16;
        int remain = Math.max(0, Math.min(remainingTicks, total));
        double radius = 0.35d + 0.55d * ((double) remain / total);
        ringHunterBurst(world, targetChest, radius, MARK_PURPLE, 10, 0d);
        // 锚点处的火星，指示要拉到哪
        world.spawnParticle(Particle.CRIT, anchor, 2, 0.12d, 0.12d, 0.12d, 0.02d);
    }

    /** 拉回起拉瞬间，目标胸口一记爆点和一圈环，再铺一条比等待相更密更亮的链连到锚点。 */
    public static void gripBurstHunterPullBegin(World world, Location targetChest, Location anchor) {
        if (world == null || targetChest == null) {
            return;
        }
        ringHunterBurst(world, targetChest, 0.85d, MARK_PURPLE, 14, 0d);
        world.spawnParticle(Particle.SOUL, targetChest, 8, 0.3d, 0.35d, 0.3d, 0.02d);
        world.spawnParticle(Particle.CRIT, targetChest, 8, 0.25d, 0.25d, 0.25d, 0.1d);
        if (anchor != null) {
            double distance = targetChest.distance(anchor);
            int steps = Math.max(2, (int) Math.ceil(distance / 0.45d));
            for (int i = 1; i <= steps; i++) {
                double t = (double) i / (steps + 1);
                Location at = targetChest.clone().add(
                        (anchor.getX() - targetChest.getX()) * t,
                        (anchor.getY() - targetChest.getY()) * t,
                        (anchor.getZ() - targetChest.getZ()) * t);
                dust(world, at, i % 2 == 0 ? MARK_PURPLE : INK_PURPLE, DUST_SIZE_MAIN);
            }
        }
    }

    /** 再次释放加速时，施法者脚下一圈环和一道连到目标的亮链。{@code targetChest} 为 {@code null} 时只画环。 */
    public static void accelerateBurstHunterPullSprint(World world, Location ownerLocation, Location targetChest) {
        if (world == null || ownerLocation == null) {
            return;
        }
        ringHunterBurst(world, ownerLocation, 1.0d, MARK_PURPLE, 12, 0.05d);
        world.spawnParticle(Particle.CRIT, ownerLocation.clone().add(0d, 1.0d, 0d),
                6, 0.25d, 0.3d, 0.25d, 0.06d);
        if (targetChest == null) {
            return;
        }
        double distance = ownerLocation.distance(targetChest);
        int steps = Math.max(2, (int) Math.ceil(distance / 0.5d));
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / (steps + 1);
            Location at = ownerLocation.clone().add(
                    (targetChest.getX() - ownerLocation.getX()) * t,
                    (targetChest.getY() - ownerLocation.getY()) * t + 0.9d,
                    (targetChest.getZ() - ownerLocation.getZ()) * t);
            if (i % 2 == 0) {
                dust(world, at, INK_PURPLE, DUST_SIZE_SUB);
            }
        }
    }

    /** 目标被拽到锚点那一下的收尾爆点，单发爆炸、双环、魂柱和火星。 */
    public static void arriveBurstHunterPullImpact(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        ringHunterBurst(world, at, 1.4d, MARK_PURPLE, 18, 0.05d);
        ringHunterBurst(world, at, 0.8d, INK_PURPLE, 10, 0.05d);
        world.spawnParticle(Particle.EXPLOSION, at.clone().add(0d, 1.0d, 0d), 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.SOUL, at.clone().add(0d, 1.0d, 0d), 12, 0.4d, 0.5d, 0.4d, 0.03d);
        world.spawnParticle(Particle.CRIT, at.clone().add(0d, 1.0d, 0d), 12, 0.4d, 0.4d, 0.4d, 0.16d);
        for (int i = 0; i < 5; i++) {
            world.spawnParticle(Particle.SOUL, at.clone().add(0d, 0.1d + i * 0.24d, 0d),
                    1, 0.16d, 0.05d, 0.16d, 0.01d);
        }
        world.spawnParticle(Particle.SMOKE, at.clone().add(0d, 0.1d, 0d), 5, 0.25d, 0.05d, 0.25d, 0.01d);
    }

    /** 目标脱离控制时的轻量反馈，紫雾加一圈散开的链环，不画重爆点免得被误读成拉到了。 */
    public static void escapePuffHunterPullEscape(World world, Location chest) {
        if (world == null || chest == null) {
            return;
        }
        world.spawnParticle(Particle.CLOUD, chest, 6, 0.3d, 0.3d, 0.3d, 0.02d);
        world.spawnParticle(Particle.SOUL, chest, 4, 0.25d, 0.3d, 0.25d, 0.01d);
        ringHunterBurst(world, chest, 0.9d, INK_PURPLE, 10, 0d);
    }

    // ===== 内部几何 =====

    /** 画一个水平圆环，等分 {@code points} 个点。 */
    private static void ringHunterBurst(World world, Location center, double radius, Color color, int points,
                                        double yOffset) {
        if (world == null || center == null || color == null || radius <= 0d || points <= 0) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2d * i / points;
            Location at = center.clone().add(Math.cos(angle) * radius, yOffset, Math.sin(angle) * radius);
            dust(world, at, color, DUST_SIZE_MAIN);
        }
    }

    /** 在 {@code feet} 上方画一个水平菱形轮廓，每条边等距铺粒子。 */
    private static void diamondHunterMark(World world, Location feet, double radius, Color color, float size) {
        if (world == null || feet == null || color == null || radius <= 0d) {
            return;
        }
        double centerY = feet.getY() + DIAMOND_HEIGHT;
        double[][] vertices = {
                { radius, 0d },
                { 0d, radius },
                { -radius, 0d },
                { 0d, -radius }
        };
        for (int edge = 0; edge < vertices.length; edge++) {
            double[] from = vertices[edge];
            double[] to = vertices[(edge + 1) % vertices.length];
            for (int i = 0; i < DIAMOND_POINTS_PER_EDGE; i++) {
                double t = (double) i / DIAMOND_POINTS_PER_EDGE;
                Location at = new Location(world,
                        feet.getX() + from[0] + (to[0] - from[0]) * t,
                        centerY,
                        feet.getZ() + from[1] + (to[1] - from[1]) * t);
                dust(world, at, color, size);
            }
        }
    }
}
