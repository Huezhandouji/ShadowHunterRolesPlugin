package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 「特克」的**纯粒子工具**（无状态、零组件依赖、零 YAML）。
 *
 * <p>职责单一：把需求的观感形状算成坐标并 spawn 出去。所有几何都是**纯函数**
 * （给相位 / 半径 / 点数 ⇒ 一组坐标），组件只负责"什么时候画、画在哪"。
 *
 * <p><b>为什么独立成类</b>：工程约定"组件需要专属类支持时，专属类放到与组件同级的文件夹下"
 * （照 {@code custom/matina/MatinaRageVfx} 的既有形态）⇒ 粒子几何不进组件、更不进框架。
 *
 * <p><b>边界</b>：不读玩家状态、不写任何状态、不注册任务、不调用组件；传入 {@code null} 一律静默返回。
 * 主题色集中在下面几个 {@code public static final} 常量里，要调色只改那一处。
 */
public final class TekVfx {

    private TekVfx() {
    }

    // ───────── 主题色 ─────────

    /** 真理主色：金（{@code PRIMARY} 那一支，最贴近"真理/裁决"的观感）。 */
    public static final org.bukkit.Color TRUTH_GOLD = org.bukkit.Color.fromRGB(255, 214, 92);

    /** 真理副色：近白的淡金（叠在金粉上出层次）。 */
    public static final org.bukkit.Color TRUTH_PALE = org.bukkit.Color.fromRGB(255, 244, 205);

    /** 突进 / 刺击的青色（与金色区分，表示"穿刺"）。 */
    public static final org.bukkit.Color THRUST_CYAN = org.bukkit.Color.fromRGB(120, 240, 235);

    /** 「落岳」落地的凝灰岩灰（{@code TUFF} 的对应色）。 */
    public static final org.bukkit.Color TUFF_GRAY = org.bukkit.Color.fromRGB(150, 146, 135);

    /** 真理之刺的深红（贯穿 + 鸣响）。 */
    public static final org.bukkit.Color VERDICT_RED = org.bukkit.Color.fromRGB(220, 60, 70);

    /** 粒径：主粉尘。 */
    private static final float DUST_SIZE_MAIN = 1.1f;

    /** 粒径：副粉尘（更小，做层次）。 */
    private static final float DUST_SIZE_SUB = 0.85f;

    /** 仅供装饰性抖动的随机源（不影响任何判定）。 */
    private static final Random JITTER = new Random();

    // ───────── 通用：一个点上的单颗粒子 ─────────

    /** 在某一格放一颗指定颜色的**红石粉**（{@code DUST}）粒子。 */
    public static void dust(World world, Location at, org.bukkit.Color color, float size) {
        if (world == null || at == null || color == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, new Particle.DustOptions(color, size));
    }

    // ───────── 真理层数的环绕粒子 ─────────

    /**
     * **真理层数的环绕粒子**：脚底一圈，每层多一颗、逐个叠高。
     *
     * @param layers 要画的**粒子数**（&le; 0 ⇒ 不画）—— 由调用方把层数折算好（如 {@code truth / 2}），
     *               本方法只认"画几颗"
     * @param phase  当前相位（弧度；调用方每帧推进 ⇒ 整圈一起转）
     * @param radius 环绕半径（格）
     * @param stepY  每颗抬高多少格（"逐个叠高"；第 0 颗贴着 {@code center}）
     */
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

    // ───────── 刺击（刺霄 / 真理之刺）─────────

    /**
     * **穿刺轨线**：从 {@code from} 到 {@code to} 的一条直线粒子（每 {@code step} 格一颗，
     * 沿线交替金 / 青两色，观感像一道刺出的枪芒）。
     *
     * @param step 相邻两颗粒子的间距（格，&le; 0 时按 0.35 处理）
     */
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

    /** **突进残影**：在释放者身后拉一串青色尾迹（每帧调一次，{@code back} = 向后第几格）。 */
    public static void dashTrail(World world, Location at, double spread) {
        if (world == null || at == null) {
            return;
        }
        double s = spread > 0d ? spread : 0.35d;
        world.spawnParticle(Particle.DUST, at, 3, s, s * 0.5d, s, 0d,
                new Particle.DustOptions(THRUST_CYAN, DUST_SIZE_MAIN));
    }

    // ───────── 落岳（跃起 / 落地爆炸）─────────

    /** **跃起床**：向上的一柱凝灰岩灰 + 金粉（跃起 15 格时每帧画在脚下）。 */
    public static void leapColumn(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        dust(world, at, TUFF_GRAY, DUST_SIZE_MAIN);
        dust(world, at.clone().add(0d, 0.4d, 0d), TRUTH_GOLD, DUST_SIZE_SUB);
        world.spawnParticle(Particle.CLOUD, at, 4, 0.3d, 0.1d, 0.3d, 0.02d);
    }

    /**
     * **落地爆炸**：r = {@code radius} 的凝灰岩尘环 + 中心金柱 + 外圈真理金环。
     * 需求"落地位置产生爆炸粒子"。
     */
    public static void impactBurst(World world, Location center, double radius, double phase) {
        if (world == null || center == null) {
            return;
        }
        double r = radius > 0d ? radius : 5d;
        //① 中心金柱
        for (double y = 0d; y <= 1.6d; y += 0.25d) {
            dust(world, center.clone().add(0d, y, 0d), TRUTH_GOLD, DUST_SIZE_MAIN);
        }
        //② 凝灰岩尘环（内圈，密）
        int inner = Math.max(12, (int) (r * 8));
        for (int i = 0; i < inner; i++) {
            double angle = Math.PI * 2d * i / inner;
            Location at = center.clone().add(Math.cos(angle) * r * 0.55d, 0.15d, Math.sin(angle) * r * 0.55d);
            dust(world, at, TUFF_GRAY, DUST_SIZE_MAIN);
        }
        //③ 外圈金环（带相位，观感在转）
        int outer = Math.max(16, (int) (r * 7));
        for (int i = 0; i < outer; i++) {
            double angle = phase + Math.PI * 2d * i / outer;
            Location at = center.clone().add(Math.cos(angle) * r, 0.1d, Math.sin(angle) * r);
            dust(world, at, TRUTH_PALE, DUST_SIZE_SUB);
        }
        //④ 爆炸核心
        world.spawnParticle(Particle.EXPLOSION, center, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.CLOUD, center, 12, r * 0.35d, 0.2d, r * 0.35d, 0.04d);
    }

    // ───────── 真理之刺（裁决）─────────

    /** **裁决光环**：施法者脚下一圈深红 + 不断上升的金色小星（表示"全场的真理被收走"）。 */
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

    /** **真理被剥离**：在一名敌人身上炸出一团金色（层数被清空 / 被结算时的观感）。 */
    public static void truthStripped(World world, Location at, int layers) {
        if (world == null || at == null) {
            return;
        }
        int amount = Math.max(6, Math.min(48, layers * 4));
        world.spawnParticle(Particle.DUST, at, amount, 0.5d, 0.7d, 0.5d, 0.02d,
                new Particle.DustOptions(TRUTH_GOLD, DUST_SIZE_MAIN));
        world.spawnParticle(Particle.END_ROD, at, 8, 0.4d, 0.5d, 0.4d, 0.03d);
    }

    /** **主武器突进就绪**：在武器持有者手上打一缕金闪（每帧一次，节流后调用）。 */
    public static void dashReadySpark(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 2, 0.12d, 0.12d, 0.12d, 0d,
                new Particle.DustOptions(TRUTH_GOLD, DUST_SIZE_SUB));
        world.spawnParticle(Particle.CRIT, at, 1, 0.1d, 0.1d, 0.1d, 0d);
    }

    // ───────── 蓄力（按住右键的 0.8 秒）─────────

    /**
     * **蓄力中的收敛粒子**（需求：蓄力过程中会有粒子）。
     *
     * <p>观感 = 一圈**由外向内收缩**的金色能量 + 底部升起的火花 + 手上汇聚的亮点：
     * {@code progress} 从 0 → 1，环半径从 {@code outerRadius} 收到几乎贴手，
     * 越接近蓄满越密、越亮 ⇒ 一眼能看出"还差多少"。
     *
     * @param progress    蓄力进度（0~1；超界会被夹住）
     * @param phase       相位（调用方每刻推进，让环上下浮动）
     * @param outerRadius 起手时的环半径（格）
     */
    public static void chargeConverge(World world, Location center, double progress, double phase,
                                      double outerRadius) {
        if (world == null || center == null) {
            return;
        }
        double p = Math.max(0d, Math.min(1d, progress));
        double outer = outerRadius > 0d ? outerRadius : 1.6d;
        //环半径随进度收缩（外侧 → 贴身）
        double radius = outer * (1d - 0.75d * p);
        int points = 6 + (int) Math.round(10d * p);
        for (int i = 0; i < points; i++) {
            double angle = phase + Math.PI * 2d * i / points;
            double y = 0.15d + 0.9d * p + Math.sin(angle * 2d + phase) * 0.12d;
            Location at = center.clone().add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            //用两色交替 + 越满越大颗，做出"充能"的层次
            Color color = (i % 2 == 0) ? TRUTH_GOLD : THRUST_CYAN;
            float size = DUST_SIZE_SUB + 0.45f * (float) p;
            dust(world, at, color, size);
        }
        //底部升起的小火花 + 手心汇聚的亮点
        world.spawnParticle(Particle.END_ROD, center.clone().add(0d, 0.35d, 0d),
                1 + (int) Math.round(2d * p), radius * 0.6d, 0.35d, radius * 0.6d, 0.012d);
        if (p >= 0.999d) {
            //蓄满：手心炸出一圈金环（与 chargeArmedSound 同步的那一下）
            world.spawnParticle(Particle.DUST, center.clone().add(0d, 1.0d, 0d), 12,
                    0.25d, 0.25d, 0.25d, 0.02d, new Particle.DustOptions(TRUTH_PALE, DUST_SIZE_MAIN));
        }
    }

    /** **闪避 / 瞬移残影**（瞬移到敌人身后时，在原位置留一团）。 */
    public static void blinkEcho(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, at, 8, 0.3d, 0.5d, 0.3d, 0.01d);
        world.spawnParticle(Particle.DUST, at, 10, 0.35d, 0.6d, 0.35d, 0.02d,
                new Particle.DustOptions(THRUST_CYAN, DUST_SIZE_SUB));
    }

    // ───────── 刺霄增强（2026-10-31：更惊艳 / 更丰富 / 更有力量感）─────────

    /**
     * **刺出瞬间的起手爆发**：沿视线方向的**竖直圆环**（像枪尖撕开空气）+ 前冲短轨 + 手部金闪。
     * <p>只画一次（施放瞬间），不参与逐刻开销。
     *
     * @param axis 前向轴（只需水平分量；近乎垂直 ⇒ 静默返回）
     */
    public static void thrustLaunchBurst(World world, Location eye, Vector axis) {
        if (world == null || eye == null || axis == null) {
            return;
        }
        Vector flat = new Vector(axis.getX(), 0d, axis.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            return;
        }
        Vector forward = flat.normalize();
        Vector side = new Vector(-forward.getZ(), 0d, forward.getX());
        //① 竖直圆环（"前向-上"平面，半径 0.55）：金白 / 青交替
        int ring = 14;
        for (int i = 0; i < ring; i++) {
            double angle = Math.PI * 2d * i / ring;
            Location at = eye.clone()
                    .add(side.clone().multiply(Math.cos(angle) * 0.55d))
                    .add(0d, Math.sin(angle) * 0.55d, 0d);
            dust(world, at, (i % 2 == 0) ? TRUTH_PALE : THRUST_CYAN, DUST_SIZE_SUB);
        }
        //② 前冲短轨（0.4 → 1.2 格）
        for (double d = 0.4d; d <= 1.2d; d += 0.2d) {
            dust(world, eye.clone().add(forward.clone().multiply(d)), TRUTH_GOLD, DUST_SIZE_MAIN);
        }
        //③ 手部金闪 + 破空白星
        world.spawnParticle(Particle.END_ROD,
                eye.clone().add(forward.clone().multiply(0.6d)), 4, 0.12d, 0.12d, 0.12d, 0.02d);
        world.spawnParticle(Particle.CRIT,
                eye.clone().add(forward.clone().multiply(0.8d)), 8, 0.15d, 0.15d, 0.15d, 0.08d);
    }

    /**
     * **枪芒轨线（增强版）**：主芯金 / 青交替 + **两条平行侧刃**（做出枪身宽度）
     * + **枪尖收束锥** + 末端白星。比 {@link #thrustLine} 更厚、更像"一枪捅出去"。
     */
    public static void thrustLance(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 1.0E-6d) {
            dust(world, from, TRUTH_GOLD, DUST_SIZE_MAIN);
            return;
        }
        Vector dir = delta.normalize();
        Vector flat = new Vector(dir.getX(), 0d, dir.getZ());
        Vector side = flat.lengthSquared() < 1.0E-6d
                ? new Vector(1d, 0d, 0d)
                : new Vector(-flat.normalize().getZ(), 0d, flat.normalize().getX());
        //① 主芯 + 侧刃
        double spacing = 0.3d;
        int points = (int) Math.floor(length / spacing) + 1;
        for (int i = 0; i < points; i++) {
            Location at = from.clone().add(dir.clone().multiply(i * spacing));
            dust(world, at, (i % 2 == 0) ? TRUTH_GOLD : THRUST_CYAN, DUST_SIZE_SUB);
            if (i % 2 == 0) {
                dust(world, at.clone().add(side.clone().multiply(0.22d)), THRUST_CYAN, DUST_SIZE_SUB * 0.8f);
                dust(world, at.clone().add(side.clone().multiply(-0.22d)), THRUST_CYAN, DUST_SIZE_SUB * 0.8f);
            }
        }
        //② 枪尖收束锥（3 圈向端点收拢）
        for (int ring = 0; ring < 3; ring++) {
            double r = 0.18d * (3 - ring);
            for (int i = 0; i < 6; i++) {
                double angle = Math.PI * 2d * i / 6;
                Location at = to.clone()
                        .add(dir.clone().multiply(0.12d * ring))
                        .add(side.clone().multiply(Math.cos(angle) * r))
                        .add(0d, Math.sin(angle) * r, 0d);
                dust(world, at, TRUTH_PALE, DUST_SIZE_SUB);
            }
        }
        //③ 末端白星
        world.spawnParticle(Particle.END_ROD, to, 6, 0.15d, 0.15d, 0.15d, 0.03d);
    }

    /**
     * **命中爆发（力量感）**：横扫白弧 + 金色碎屑 + 青色刃光 + 水平冲击环 + 灵魂火星 + 白星。
     * <p>每命中一名敌人调一次（多目标 = 多处同时炸开）。
     *
     * @param axis 前向轴（只用于确定冲击环的朝向参考；{@code null} 也照画）
     */
    public static void thrustImpactBurst(World world, Location at, Vector axis) {
        if (world == null || at == null) {
            return;
        }
        //① 横扫白弧（"枪刃撕开"的那一下）
        world.spawnParticle(Particle.SWEEP_ATTACK, at, 1, 0d, 0d, 0d, 0d);
        //② 碎屑 / 刃光 / 火星
        world.spawnParticle(Particle.CRIT, at, 16, 0.45d, 0.45d, 0.45d, 0.22d);
        world.spawnParticle(Particle.DUST, at, 18, 0.5d, 0.5d, 0.5d, 0.02d,
                new Particle.DustOptions(TRUTH_GOLD, DUST_SIZE_MAIN));
        world.spawnParticle(Particle.DUST, at, 10, 0.35d, 0.35d, 0.35d, 0.02d,
                new Particle.DustOptions(THRUST_CYAN, DUST_SIZE_SUB));
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, at, 6, 0.3d, 0.3d, 0.3d, 0.02d);
        //③ 水平冲击环（金 / 白交替）
        int ring = 14;
        for (int i = 0; i < ring; i++) {
            double angle = Math.PI * 2d * i / ring;
            Location ringAt = at.clone().add(Math.cos(angle) * 0.75d, 0.1d, Math.sin(angle) * 0.75d);
            dust(world, ringAt, (i % 2 == 0) ? TRUTH_PALE : TRUTH_GOLD, DUST_SIZE_SUB);
        }
        //④ 白星收尾
        world.spawnParticle(Particle.END_ROD, at, 8, 0.3d, 0.4d, 0.3d, 0.04d);
    }

    /**
     * **瞬移尾迹（增强）**：起点 → 落点的一条青色虚线 + 落点金色收束环 + 头顶白星
     * （"人已经到身后了"的可读反馈）。
     */
    public static void thrustBlinkTrail(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length > 1.0E-6d) {
            Vector dir = delta.normalize();
            int points = (int) Math.floor(length / 0.5d) + 1;
            for (int i = 0; i < points; i++) {
                Location at = from.clone().add(dir.clone().multiply(i * 0.5d));
                dust(world, at, (i % 2 == 0) ? THRUST_CYAN : TRUTH_PALE, DUST_SIZE_SUB);
            }
        }
        int ring = 12;
        for (int i = 0; i < ring; i++) {
            double angle = Math.PI * 2d * i / ring;
            dust(world, to.clone().add(Math.cos(angle) * 0.6d, 0.1d, Math.sin(angle) * 0.6d),
                    TRUTH_GOLD, DUST_SIZE_SUB);
        }
        world.spawnParticle(Particle.END_ROD, to.clone().add(0d, 1d, 0d), 5, 0.2d, 0.3d, 0.2d, 0.02d);
    }

    /** **落空消散**：没打到人时，枪尖前方散掉的一小团白星（避免"技能像没放出来"）。 */
    public static void thrustWhiff(World world, Location end) {
        if (world == null || end == null) {
            return;
        }
        world.spawnParticle(Particle.END_ROD, end, 4, 0.25d, 0.25d, 0.25d, 0.01d);
        world.spawnParticle(Particle.CLOUD, end, 4, 0.3d, 0.2d, 0.3d, 0.02d);
    }

    // ══════════════════ 真理之刺重构（2026-11-15）：引导 / 60 格突进 / 错位菱形 + 旋转三角 ══════════════════

    /** 真理之刺的纯白（大型菱形 / 旋转三角的核心色）。 */
    public static final org.bukkit.Color TRUTH_WHITE = org.bukkit.Color.fromRGB(255, 255, 255);

    /** 三角放射线的条数。 */
    public static final int RAY_COUNT = 6;

    /**
     * **圆锥半角（度）**：需求「60 度圆锥体内随机」⇒ 全角 60° = 半角 30°。
     * <p>轴 = 命中方向（从攻击者穿过目标、指向目标背后）。
     */
    public static final double RAY_CONE_HALF_ANGLE_DEG = 30d;

    /**
     * **射线本体（尘点线）的最大长度（格）**：需求「缩短到 3 格」。
     * <p>★ 只截断**线**：三角形的飞行距离不封顶，继续向外飞（需求「但旋转三角形粒子继续飞行」）。
     */
    public static final double RAY_LINE_MAX = 3.0d;

    /**
     * **在圆锥内均匀随机取 {@code count} 个方向**（纯函数，可离线单测）。
     *
     * <p>采样口径：球冠面积均匀 ⇒ {@code cosθ} 在 {@code [cos(half), 1]} 上均匀、方位角在
     * {@code [0, 2π)} 上均匀；θ 是相对 {@code axis} 的夹角，因此**每个返回向量的夹角都 ≤ half**。
     *
     * <p>为什么方向必须"命中那一刻算一次"：本方法若每帧调一次，24 帧里射线会疯狂抖动；
     * 调用方（{@code TekTruthThrustSkill#impact}）只算一次并逐帧复用。
     *
     * @param axis         圆锥轴（零向量 ⇒ 退回 +Z）
     * @param count        要几条
     * @param halfAngleDeg 半角（度；夹到 0~180）
     * @param random       随机源（{@code null} ⇒ 新建一个）
     */
    public static List<Vector> coneDirections(Vector axis, int count, double halfAngleDeg, Random random) {
        List<Vector> out = new ArrayList<>(Math.max(0, count));
        if (count <= 0) {
            return out;
        }
        Vector a = unitOr(axis, new Vector(0d, 0d, 1d));
        Vector u = perpendicular(a);
        Vector v = a.clone().crossProduct(u).normalize();
        Random rnd = random == null ? new Random() : random;
        double half = Math.toRadians(Math.clamp(halfAngleDeg, 0d, 180d));
        double cosHalf = Math.cos(half);
        for (int i = 0; i < count; i++) {
            double cosT = 1d - rnd.nextDouble() * (1d - cosHalf);
            double sinT = Math.sqrt(Math.max(0d, 1d - cosT * cosT));
            double phi = rnd.nextDouble() * Math.PI * 2d;
            Vector dir = a.clone().multiply(cosT)
                    .add(u.clone().multiply(Math.cos(phi) * sinT))
                    .add(v.clone().multiply(Math.sin(phi) * sinT));
            out.add(dir.normalize());
        }
        return out;
    }

    /** 兜底扇形（旧的确定性水平扇：没有预生成方向时用，保证方法单独调用也有东西可画）。 */
    private static List<Vector> fallbackFan(Vector forward, int count) {
        List<Vector> out = new ArrayList<>(Math.max(0, count));
        for (int i = 0; i < count; i++) {
            double yaw = Math.toRadians(-55d + i * (110d / Math.max(1, count - 1)));
            out.add(rotateY(forward, yaw));
        }
        return out;
    }

    /**
     * **真理之刺 · 引导（0.3 秒 / 6 刻）**：
     * 脚下一圈<b>向内收拢</b>的白色真理尘 + 反向慢转的地面环 + 上升白星；
     * {@code progress} 从 0 → 1 时半径收缩、密度变高、颗粒变大 —— 一眼能看出"还剩多少"。
     *
     * @param progress 引导进度（0~1；超界夹住）
     * @param phase    相位（调用方每刻推进）
     */
    public static void truthChannel(World world, Location center, double progress, int phase) {
        if (world == null || center == null) {
            return;
        }
        double p = Math.max(0d, Math.min(1d, progress));
        double radius = 2.1d - 1.5d * p;
        int points = 10 + (int) Math.round(12d * p);
        for (int i = 0; i < points; i++) {
            double angle = phase * 0.55d + Math.PI * 2d * i / points;
            double y = 0.1d + 1.35d * p * (i / (double) points);
            Location at = center.clone().add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            dust(world, at, i % 3 == 0 ? TRUTH_WHITE : TRUTH_PALE,
                    DUST_SIZE_SUB + 0.35f * (float) p);
        }
        // 地面环：反向慢转（收束感）
        int ring = 18;
        for (int i = 0; i < ring; i++) {
            double angle = -phase * 0.4d + Math.PI * 2d * i / ring;
            Location at = center.clone().add(Math.cos(angle) * radius, 0.1d, Math.sin(angle) * radius);
            dust(world, at, i % 2 == 0 ? TRUTH_WHITE : TRUTH_GOLD, DUST_SIZE_SUB);
        }
        world.spawnParticle(Particle.END_ROD, center.clone().add(0d, 0.4d, 0d),
                1 + (int) Math.round(2d * p), radius * 0.45d, 0.5d, radius * 0.45d, 0.012d);
        if (p >= 0.999d) {
            world.spawnParticle(Particle.FLASH, center.clone().add(0d, 1.1d, 0d),
                    1, 0d, 0d, 0d, 0d, TRUTH_WHITE);
        }
    }

    /** **突进起手**：以眼前为中心的竖直白色枪环（撕开空气）+ 前冲轨 + 白星。 */
    public static void truthDashLaunch(World world, Location eye, Vector axis) {
        if (world == null || eye == null || axis == null) {
            return;
        }
        Vector flat = new Vector(axis.getX(), 0d, axis.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            return;
        }
        Vector forward = flat.normalize();
        Vector side = new Vector(-forward.getZ(), 0d, forward.getX());
        int ring = 20;
        for (int i = 0; i < ring; i++) {
            double angle = Math.PI * 2d * i / ring;
            Location at = eye.clone()
                    .add(side.clone().multiply(Math.cos(angle) * 0.9d))
                    .add(0d, Math.sin(angle) * 0.9d, 0d);
            dust(world, at, i % 3 == 0 ? TRUTH_WHITE : TRUTH_GOLD, DUST_SIZE_MAIN);
        }
        for (double d = 0.5d; d <= 2.4d; d += 0.25d) {
            dust(world, eye.clone().add(forward.clone().multiply(d)), TRUTH_WHITE, DUST_SIZE_SUB);
        }
        world.spawnParticle(Particle.END_ROD, eye.clone().add(forward.clone().multiply(1.2d)),
                10, 0.15d, 0.15d, 0.15d, 0.06d);
        world.spawnParticle(Particle.CRIT, eye.clone().add(forward.clone().multiply(1.4d)),
                14, 0.2d, 0.2d, 0.2d, 0.12d);
    }

    /**
     * **突进拖尾**：每刻从上一位置到当前位置画一道白色枪芒（主芯 + 两条青色侧刃），
     * 每隔一刻补一撮破空白星 —— 60 格 / 1 秒的高速突进看起来是一条被拉长的白线。
     */
    public static void truthDashTrail(World world, Location from, Location to, Vector dir, int tick) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        Vector forward = new Vector(dir == null ? 0d : dir.getX(), 0d, dir == null ? 0d : dir.getZ());
        if (forward.lengthSquared() < 1.0E-6d) {
            forward = length > 1.0E-6d ? delta.clone().normalize() : new Vector(1d, 0d, 0d);
        } else {
            forward.normalize();
        }
        Vector side = new Vector(-forward.getZ(), 0d, forward.getX());
        int points = Math.max(4, (int) Math.ceil(length * 6d));
        for (int i = 0; i <= points; i++) {
            double t = i / (double) points;
            Location at = from.clone().add(delta.clone().multiply(t));
            dust(world, at, i % 2 == 0 ? TRUTH_WHITE : TRUTH_PALE, DUST_SIZE_SUB);
            if (i % 2 == 0) {
                dust(world, at.clone().add(side.clone().multiply(0.24d)), THRUST_CYAN,
                        DUST_SIZE_SUB * 0.8f);
                dust(world, at.clone().add(side.clone().multiply(-0.24d)), THRUST_CYAN,
                        DUST_SIZE_SUB * 0.8f);
            }
        }
        if (tick % 2 == 0) {
            world.spawnParticle(Particle.END_ROD, to.clone().add(0d, 0.2d, 0d),
                    4, 0.18d, 0.18d, 0.18d, 0.02d);
            world.spawnParticle(Particle.CRIT, to, 6, 0.2d, 0.2d, 0.2d, 0.08d);
        }
    }

    /**
     * **命中瞬间的爆发**：白色闪光 + 横扫白弧 + 两圈垂直于击中方向的冲击环 + 碎光 / 白星。
     * <p>只画一帧（随后由 {@link #truthFinisherFrame} 接管"错位菱形 + 旋转三角"的余韵）。
     */
    public static void truthImpactBurst(World world, Location center, Vector dir) {
        if (world == null || center == null) {
            return;
        }
        Vector forward = unitOr(dir, new Vector(0d, 0d, 1d));
        Vector side = perpendicular(forward);
        Vector up = new Vector(0d, 1d, 0d);
        world.spawnParticle(Particle.FLASH, center, 1, 0d, 0d, 0d, 0d, TRUTH_WHITE);
        world.spawnParticle(Particle.SWEEP_ATTACK, center, 2, 0.25d, 0.15d, 0.25d, 0d);
        for (int ring = 0; ring < 2; ring++) {
            double r = 0.9d + ring * 0.75d;
            int points = 26;
            for (int i = 0; i < points; i++) {
                double a = Math.PI * 2d * i / points;
                Location at = center.clone()
                        .add(side.clone().multiply(Math.cos(a) * r))
                        .add(up.clone().multiply(Math.sin(a) * r))
                        .add(forward.clone().multiply(0.15d));
                dust(world, at, i % 2 == 0 ? TRUTH_WHITE : TRUTH_GOLD, DUST_SIZE_MAIN);
            }
        }
        world.spawnParticle(Particle.END_ROD, center, 20, 0.8d, 0.8d, 0.8d, 0.15d);
        world.spawnParticle(Particle.CRIT, center, 22, 0.6d, 0.6d, 0.6d, 0.2d);
        world.spawnParticle(Particle.EXPLOSION, center, 1, 0d, 0d, 0d, 0d);
    }

    /**
     * **命中后的余韵（逐帧驱动）** —— 需求逐条：
     * <ol>
     *   <li><b>3 个错位的大型白色菱形</b>：不同位置 / 不同平面 / 不同转速的菱形轮廓，
     *       前 4 帧从中心"炸开"到最终尺寸，之后缓慢旋转；</li>
     *   <li><b>几个快速飞转旋转的三角形</b>：{@value #RAY_COUNT} 条放射线，方向在**命中方向的 60° 圆锥内随机**
     *       （{@link #coneDirections}，命中那一刻算一次并复用），每条线上一个三角以 ~0.95 rad/刻高速自转；
     *       **射线本体只画到 {@value #RAY_LINE_MAX} 格**，而三角继续一路向外飞；</li>
     *   <li><b>缓缓消失</b>：帧数越靠后采样越稀、颗粒越小，最后一帧自然停笔；</li>
     *   <li>外扩冲击环 + 飘散白星，补足"力量感"。</li>
     * </ol>
     *
     * @param frame     当前帧（0 起；调用方每刻 +1）
     * @param lifeTicks 总生命（刻；建议 24 ⇒ 1.2 秒的余韵）
     * @param rayDirs   预生成的放射方向（命中那一刻算一次）；{@code null} / 空 ⇒ 退回旧的确定性水平扇形
     */
    /** 兼容重载：不传方向 ⇒ 用旧的确定性水平扇形。 */
    public static void truthFinisherFrame(World world, Location center, Vector dir,
                                          int frame, int lifeTicks) {
        truthFinisherFrame(world, center, dir, frame, lifeTicks, null);
    }

    public static void truthFinisherFrame(World world, Location center, Vector dir,
                                          int frame, int lifeTicks, List<Vector> rayDirs) {
        if (world == null || center == null) {
            return;
        }
        int life = Math.max(1, lifeTicks);
        int f = Math.max(0, Math.min(frame, life - 1));
        double p = f / (double) Math.max(1, life - 1);
        Vector forward = unitOr(dir, new Vector(0d, 0d, 1d));
        Vector side = perpendicular(forward);
        Vector up = new Vector(0d, 1d, 0d);

        // ① 三枚错位的大型白菱形（错位 = 位置 / 平面 / 转速全不同）
        double burstScale = Math.min(1d, (f + 1) / 4d);
        int samples = p < 0.5d ? 6 : p < 0.78d ? 4 : 2;
        float size = (float) (1.7d - 0.9d * p);
        diamondOutline(world, center.clone().add(0d, 0.55d, 0d), side, up,
                1.55d * burstScale, 0.96d * burstScale, f * 0.11d, samples, size);
        Location d1 = center.clone()
                .add(side.clone().multiply(1.05d))
                .add(0d, 1.45d, 0d)
                .add(forward.clone().multiply(-0.25d));
        diamondOutline(world, d1, side, forward,
                1.15d * burstScale, 0.82d * burstScale, -f * 0.17d, samples, size * 0.85f);
        Location d2 = center.clone()
                .add(side.clone().multiply(-0.9d))
                .add(0d, 1.05d, 0d)
                .add(forward.clone().multiply(0.8d));
        diamondOutline(world, d2, forward, up,
                0.95d * burstScale, 0.57d * burstScale, f * 0.21d, samples, size * 0.75f);

        // ② 高速自转的三角放射线：方向 = 命中方向的 60° 圆锥内随机（命中那一刻定死，不逐帧抖）
        List<Vector> rays = (rayDirs == null || rayDirs.isEmpty())
                ? fallbackFan(forward, RAY_COUNT) : rayDirs;
        for (int i = 0; i < rays.size(); i++) {
            Vector ray = rays.get(i);
            if (ray == null || ray.lengthSquared() < 1.0E-6d) {
                continue;
            }
            //三角的飞行距离：**不封顶**（需求：线缩短，但三角继续飞）
            double travel = 0.4d + f * 0.42d * (0.8d + 0.2d * ((i * 37) % 5) / 4d);
            double spin = f * 0.95d + i * 1.1d;
            double triRadius = 0.55d * (1d - 0.72d * p);
            if (triRadius <= 0.04d) {
                continue;
            }
            Vector u = perpendicular(ray);
            Vector v = ray.clone().crossProduct(u).normalize();
            Location triCenter = center.clone().add(ray.clone().multiply(travel));
            triangleOutline(world, triCenter, u, v, triRadius, spin, samples, size * 0.8f);
            // 射线本体：只画到 RAY_LINE_MAX 格（需求「缩短到 3 格」），稀疏尘点让"射线运动"读得出来
            double lineLen = Math.min(travel, RAY_LINE_MAX);
            for (int k = 1; k <= 4; k++) {
                Location at = center.clone().add(ray.clone().multiply(lineLen * k / 5d));
                dust(world, at, k % 2 == 0 ? TRUTH_WHITE : TRUTH_PALE, DUST_SIZE_SUB * 0.8f);
            }
        }

        // ③ 外扩冲击环（前 60% 生命）+ 缓慢飘散的白星
        if (p < 0.6d) {
            double ringR = 1.2d + p * 3.6d;
            int points = 30;
            for (int i = 0; i < points; i++) {
                double a = Math.PI * 2d * i / points;
                Location at = center.clone()
                        .add(side.clone().multiply(Math.cos(a) * ringR))
                        .add(up.clone().multiply(Math.sin(a) * ringR));
                dust(world, at, i % 2 == 0 ? TRUTH_WHITE : TRUTH_PALE, DUST_SIZE_SUB);
            }
        }
        if (f % 2 == 0) {
            world.spawnParticle(Particle.END_ROD, center, 2, 0.7d, 0.7d, 0.7d, 0.01d);
        }
    }

    /** 画一个菱形轮廓（错位用：中心 / 两平面基 / 旋转 / 采样数）。 */
    private static void diamondOutline(World world, Location center, Vector u, Vector v,
                                       double rx, double ry, double rotation, int samples, float size) {
        double cos = Math.cos(rotation);
        double sin = Math.sin(rotation);
        Vector ru = u.clone().multiply(cos).add(v.clone().multiply(sin));
        Vector rv = v.clone().multiply(cos).subtract(u.clone().multiply(sin));
        Vector[] verts = {
                rv.clone().multiply(ry),
                ru.clone().multiply(rx * 0.82d),
                rv.clone().multiply(-ry),
                ru.clone().multiply(-rx * 0.82d)
        };
        for (int e = 0; e < 4; e++) {
            Vector a = verts[e];
            Vector b = verts[(e + 1) % 4];
            for (int k = 0; k <= samples; k++) {
                double t = k / (double) samples;
                Location at = center.clone().add(a.clone().multiply(1d - t).add(b.clone().multiply(t)));
                dust(world, at, e % 2 == 0 ? TRUTH_WHITE : TRUTH_PALE, size);
            }
        }
    }

    /** 画一个旋转三角轮廓（三条边，采样数随生命衰减）。 */
    private static void triangleOutline(World world, Location center, Vector u, Vector v,
                                        double radius, double spin, int samples, float size) {
        Vector[] verts = new Vector[3];
        for (int k = 0; k < 3; k++) {
            double a = spin + k * (Math.PI * 2d / 3d);
            verts[k] = u.clone().multiply(Math.cos(a) * radius)
                    .add(v.clone().multiply(Math.sin(a) * radius));
        }
        for (int e = 0; e < 3; e++) {
            Vector a = verts[e];
            Vector b = verts[(e + 1) % 3];
            for (int k = 0; k <= samples; k++) {
                double t = k / (double) samples;
                Location at = center.clone().add(a.clone().multiply(1d - t).add(b.clone().multiply(t)));
                dust(world, at, e % 2 == 0 ? TRUTH_WHITE : THRUST_CYAN, size);
            }
        }
    }

    /** 单位化；零向量用兜底。 */
    private static Vector unitOr(Vector v, Vector fallback) {
        if (v == null || v.lengthSquared() < 1.0E-6d) {
            return fallback.clone();
        }
        return v.clone().normalize();
    }

    /** 水平垂直向量（y = 0 平面上与 dir 垂直的单位向量）。 */
    private static Vector perpendicular(Vector dir) {
        Vector side = new Vector(-dir.getZ(), 0d, dir.getX());
        if (side.lengthSquared() < 1.0E-6d) {
            side = new Vector(1d, 0d, 0d);
        }
        return side.normalize();
    }

    /** 绕 Y 轴旋转水平向量。 */
    private static Vector rotateY(Vector v, double radians) {
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return new Vector(v.getX() * cos - v.getZ() * sin, v.getY(), v.getX() * sin + v.getZ() * cos);
    }

    /** 装饰性抖动：给某个位置加一点点随机偏移（只动装饰，不影响判定）。 */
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
