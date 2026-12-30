package com.shadowHunterRolesPlugin.roleComponent.custom.lin;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;

/**
 * 「林」的**纯粒子工具**（无状态、零组件依赖、零 YAML）。
 *
 * <p>职责单一：把需求的观感形状算成坐标并 spawn 出去。所有几何都是**纯函数**
 * （给相位 / 半径 / 点数 ⇒ 一组坐标），组件只负责"什么时候画、画在哪"。
 *
 * <p><b>为什么独立成类</b>：工程约定"组件需要专属类支持时，专属类放到与组件同级的文件夹下"
 * （照 {@code custom/tek/TekVfx} 的既有形态）⇒ 粒子几何不进组件、更不进框架。
 *
 * <p><b>边界</b>：不读玩家状态、不写任何状态、不注册任务、不调用组件；传入 {@code null} 一律静默返回。
 * 主题色集中在下面几个 {@code public static final} 常量里，要调色只改那一处。
 *
 * <p>命名规范（用户定的规矩）：{@code <主要形状> + Lin + <技能> + <阶段>}。
 */
public final class LinVfx {

    private LinVfx() {
    }

    // ───────── 主题色 ─────────

    /** 林的主色：紫（打击 / 镇压）。 */
    public static final Color LIN_PURPLE = Color.fromRGB(150, 60, 220);

    /** 亮紫（叠一层更亮的紫做层次）。 */
    public static final Color LIN_PURPLE_BRIGHT = Color.fromRGB(205, 130, 255);

    /** 殉道 / 十字架的白。 */
    public static final Color LIN_HOLY_WHITE = Color.fromRGB(255, 255, 255);

    /** 「开普勒装置」不死图腾的金绿（原版不死图腾的观感色）。 */
    public static final Color LIN_TOTEM_GREEN = Color.fromRGB(120, 230, 140);

    /** 「三重打击」石英白。 */
    public static final Color LIN_QUARTZ_WHITE = Color.fromRGB(245, 245, 235);

    /** 「透骨钉」狙击枪的白灰主色调。 */
    public static final Color LIN_RAIL_WHITE = Color.fromRGB(240, 242, 248);

    /** 「透骨钉」狙击枪的灰。 */
    public static final Color LIN_RAIL_GRAY = Color.fromRGB(140, 146, 158);

    /** 「透骨钉」手持圆环的蓝。 */
    public static final Color LIN_NAIL_BLUE = Color.fromRGB(70, 160, 255);

    /** 「透骨钉」手持圆环的亮蓝（外圈 / 中轴）。 */
    public static final Color LIN_NAIL_BLUE_BRIGHT = Color.fromRGB(150, 215, 255);

    private static final float SIZE_MAIN = 1.2f;
    private static final float SIZE_SUB = 0.9f;

    // ───────── ① 铁血镇压者：紫色打击粒子 ─────────

    /**
     * **紫色打击粒子**（需求："附带有紫色的打击粒子特效"）。
     *
     * <p>形状 = 命中点周围一圈向外扩散的紫色粉尘 + 一点亮紫，做出"被钝器砸中"的冲击感。
     *
     * @param world  世界（{@code null} ⇒ 静默）
     * @param at     命中位置（{@code null} ⇒ 静默）
     */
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

    // ───────── ② 开普勒装置：能量转化 / 踪迹 ─────────

    /**
     * **能量转化时喷出的不死图腾粒子**（需求："慢慢喷出不死图腾的粒子"）。
     *
     * <p>"慢慢"= 每次只给稀疏的几颗、且带一点上升速度 ⇒ 看上去是缓缓升腾而不是爆开。
     *
     * @param world 世界
     * @param at    玩家脚下
     */
    public static void keplerConvert(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, at.clone().add(0d, 0.2d, 0d),
                2, 0.25d, 0.05d, 0.25d, 0.012d);
    }

    /**
     * **脚下少量不死图腾踪迹粒子**（需求："当能量到达一定值时，林脚下出现少量不死图腾的踪迹粒子"）。
     *
     * <p>沿脚下一小圈铺几颗，刻意做得比 {@link #keplerConvert} 更"贴地、更稀" ——
     * 它的语义是"状态标记"，不是"施法特效"。
     *
     * @param world 世界
     * @param at    玩家脚下
     * @param phase 相位（由组件每刻推进 ⇒ 缓慢绕行）
     */
    public static void keplerFootprint(World world, Location at, double phase) {
        if (world == null || at == null) {
            return;
        }
        final int points = 3;
        final double radius = 0.70d;
        for (int i = 0; i < points; i++) {
            double angle = phase + (Math.PI * 2d / points) * i;
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            world.spawnParticle(Particle.TOTEM_OF_UNDYING,
                    at.clone().add(x, 0.08d, z), 1, 0d, 0d, 0d, 0d);
        }
    }

    // ───────── ③ 殉道：爆炸 + 巨大白色十字架 ─────────

    /**
     * **殉道：周身爆炸粒子 + 身后巨大 4 格高白色十字架**（需求逐字：）。
     *
     * <p>十字架画法 = 以玩家为中心、在**朝向后方的竖直平面**上画一个"竖杆 + 横杆"的十字：
     * <ul>
     *   <li>竖杆：从脚下向上 {@link #CROSS_HEIGHT} 格，位于玩家身后 {@code CROSS_DISTANCE} 格；</li>
     *   <li>横杆：竖杆的 0.62 高度处左右各 {@code CROSS_ARM} 格。</li>
     * </ul>
     * 平面取"玩家朝向的侧向 × 世界竖直"⇒ 无论玩家朝哪，十字都端正地立在身后，
     * 而不是变成一个斜的投影。
     *
     * @param world  世界
     * @param center 玩家位置
     * @param facing 玩家水平朝向（可为 {@code null} ⇒ 退回世界 -Z）
     */
    public static void martyrCross(World world, Location center, Vector facing) {
        if (world == null || center == null) {
            return;
        }
        Vector forward = horizontalUnit(facing);
        Vector back = forward.clone().multiply(-1d);
        Vector side = new Vector(-forward.getZ(), 0d, forward.getX());

        Location base = center.clone().add(back.clone().multiply(CROSS_DISTANCE));

        // 竖杆（自脚下向上 CROSS_HEIGHT 格）
        for (double y = 0d; y <= CROSS_HEIGHT; y += CROSS_STEP) {
            Location point = base.clone().add(0d, y, 0d);
            world.spawnParticle(Particle.DUST, point, 2, 0.06d, 0.06d, 0.06d, 0d,
                    new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_MAIN));
        }
        // 横杆（竖杆 62% 高度处，左右各 CROSS_ARM 格）
        double armY = CROSS_HEIGHT * CROSS_ARM_RATIO;
        for (double x = -CROSS_ARM; x <= CROSS_ARM; x += CROSS_STEP) {
            Location point = base.clone().add(side.clone().multiply(x)).add(0d, armY, 0d);
            world.spawnParticle(Particle.DUST, point, 2, 0.06d, 0.06d, 0.06d, 0d,
                    new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_MAIN));
        }
        // 整体轮廓再铺一层"泛光"（末端烛光让白色更亮）
        world.spawnParticle(Particle.END_ROD, base.clone().add(0d, CROSS_HEIGHT, 0d), 6, 0.1d, 0.1d, 0.1d, 0.01d);
    }

    /** 殉道瞬间：周身爆炸粒子（需求："林周身出现爆炸粒子"）。 */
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

    /** 十字架高度（格，需求原话"巨大的4格高"）。 */
    public static final double CROSS_HEIGHT = 4.0d;

    /** 十字架到玩家的水平距离（格）：站在身后一点点，不与人重叠。 */
    private static final double CROSS_DISTANCE = 0.8d;

    /** 横杆半长（格）。 */
    private static final double CROSS_ARM = 1.2d;

    /** 横杆高度占竖杆全高的比例。 */
    private static final double CROSS_ARM_RATIO = 0.62d;

    /** 十字架描点步长（格）。 */
    private static final double CROSS_STEP = 0.22d;

    // ───────── ③+ 殉道：审判爆裂序列（2026-11-19 需求）─────────

    /**
     * **蓄力帧**：4 面大尺寸倾斜白菱形在中心四周**绕自身各异速旋转**（蓄力的"电荷感"），
     * 前 6 帧从 30% 放大到成形；地面白环缓慢转动；中心 END_ROD 光柱随进度加高。
     *
     * <p>★ 旋转口径：**基向量对旋转**（先例 {@code TekVfx.diamondOutline} —— 平面转 = 给
     * {@code (right, up)} 两个基向量同转一个角度）。勿照抄 {@code boneNailPinDiamonds}
     * 的 {@code phase * 0.0d} —— 这里的相位是**活的**，每帧都真转。
     * up 轴向外倾 0.35（先例 {@code LetheVfx.reshapeShard}：不是一块直立的纸）。
     *
     * @param world  世界（{@code null} ⇒ 静默）
     * @param center 中心（胸口高度快照）
     * @param frame  当前帧（0 起）
     * @param totalFrames 总帧数（只用来算进度柱高）
     */
    public static void martyrChargeFrame(World world, Location center, int frame, int totalFrames) {
        if (world == null || center == null) {
            return;
        }
        double grow = 0.3d + 0.7d * Math.min(1d, frame / 6d);
        for (int i = 0; i < MARTYR_SHAPE_COUNT; i++) {
            double angle = martyrShapeAngle(i);
            Vector outward = new Vector(Math.cos(angle), 0d, Math.sin(angle));
            Vector side = new Vector(-Math.sin(angle), 0d, Math.cos(angle));
            Vector up = new Vector(outward.getX() * 0.35d, 1d, outward.getZ() * 0.35d).normalize();

            double spin = frame * martyrShapeSpinRate(i);
            Vector spinRight = side.clone().multiply(Math.cos(spin)).add(up.clone().multiply(Math.sin(spin)));
            Vector spinUp = up.clone().multiply(Math.cos(spin)).subtract(side.clone().multiply(Math.sin(spin)));

            Location shapeCenter = center.clone().add(outward.clone().multiply(1.7d));
            double halfWidth = 1.1d * grow;
            double halfHeight = 1.5d * grow;
            Vector right = spinRight.clone().multiply(halfWidth);
            Vector left = spinRight.clone().multiply(-halfWidth);
            Vector top = spinUp.clone().multiply(halfHeight);
            Vector bottom = spinUp.clone().multiply(-halfHeight);
            drawEdge(world, shapeCenter, right, top, 12);
            drawEdge(world, shapeCenter, top, left, 12);
            drawEdge(world, shapeCenter, left, bottom, 12);
            drawEdge(world, shapeCenter, bottom, right, 12);
            world.spawnParticle(Particle.END_ROD, shapeCenter, 1, 0.05d, 0.05d, 0.05d, 0d);
        }
        // 地面白环（随帧缓慢转动）
        Location ground = center.clone().subtract(0d, 1d, 0d);
        for (int i = 0; i < 40; i++) {
            double ringAngle = (Math.PI * 2d / 40d) * i + frame * 0.05d;
            world.spawnParticle(Particle.DUST,
                    ground.clone().add(Math.cos(ringAngle) * 2.2d, 0.1d, Math.sin(ringAngle) * 2.2d),
                    1, 0d, 0d, 0d, 0d, new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_SUB));
        }
        // 中心光柱（随进度加高）
        double progress = totalFrames <= 0 ? 1d : Math.min(1d, (double) frame / totalFrames);
        double columnHeight = 0.8d + 2.2d * progress;
        for (double y = 0d; y <= columnHeight; y += 0.35d) {
            world.spawnParticle(Particle.END_ROD,
                    center.clone().add(0d, y, 0d), 1, 0.04d, 0.02d, 0.04d, 0.01d);
        }
    }

    /**
     * **中心十字架**（审判爆裂版，立在 {@code center} 正中 —— 与"身后十字架"
     * {@link #martyrCross} 是两个观感：这个是序列的视觉锚点）。
     *
     * <p>竖杆取世界竖直、横杆取世界 X 轴 ⇒ 任何视角看都端正。
     * {@code brightness >= 0.99} 视为"揭幕帧"，额外打一发 {@code FLASH}
     * （★ FLASH 必须带 {@link Color} data 且放末位 —— 漏 data 会把整角色隔离下线）。
     *
     * @param scale      整体缩放（1.0 = 竖杆约 3.7 格高）
     * @param brightness 亮度 0..1（越低描点越稀、粒径越小、端点烛光熄灭）
     */
    public static void martyrJudgementCross(World world, Location center, double scale, double brightness) {
        if (world == null || center == null) {
            return;
        }
        double s = Math.max(0.1d, scale);
        double b = Math.min(1d, Math.max(0d, brightness));
        boolean bright = b > 0.6d;
        float size = bright ? SIZE_MAIN : Math.max(0.5f, SIZE_SUB * (float) b);

        double topY = center.getY() + 1.5d * s;
        double bottomY = center.getY() - 2.2d * s;
        for (double y = bottomY; y <= topY; y += CROSS_STEP) {
            world.spawnParticle(Particle.DUST, new Location(world, center.getX(), y, center.getZ()),
                    bright ? 2 : 1, 0.05d, 0.05d, 0.05d, 0d,
                    new Particle.DustOptions(LIN_HOLY_WHITE, size));
        }
        double armY = center.getY() + 0.45d * s;
        double armHalf = 1.05d * s;
        for (double x = -armHalf; x <= armHalf; x += CROSS_STEP) {
            world.spawnParticle(Particle.DUST, new Location(world, center.getX() + x, armY, center.getZ()),
                    bright ? 2 : 1, 0.05d, 0.05d, 0.05d, 0d,
                    new Particle.DustOptions(LIN_HOLY_WHITE, size));
        }
        if (b > 0.4d) {
            world.spawnParticle(Particle.END_ROD, new Location(world, center.getX(), topY, center.getZ()),
                    3, 0.1d, 0.1d, 0.1d, 0.01d);
            world.spawnParticle(Particle.END_ROD, new Location(world, center.getX() + armHalf, armY, center.getZ()),
                    2, 0.1d, 0.1d, 0.1d, 0.01d);
            world.spawnParticle(Particle.END_ROD, new Location(world, center.getX() - armHalf, armY, center.getZ()),
                    2, 0.1d, 0.1d, 0.1d, 0.01d);
            world.spawnParticle(Particle.END_ROD, new Location(world, center.getX(), bottomY, center.getZ()),
                    2, 0.1d, 0.1d, 0.1d, 0.01d);
        }
        if (b >= 0.99d) {
            world.spawnParticle(Particle.FLASH, center, 1, 0d, 0d, 0d, 0d, LIN_HOLY_WHITE);
        }
    }

    /**
     * **铁剑回插拖尾**：从上一帧剑位到当前剑位连一行白尘，剑尖处补几点电火花。
     */
    public static void martyrSwordTrail(World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return;
        }
        for (int i = 0; i <= 8; i++) {
            double t = (double) i / 8;
            double x = from.getX() + (to.getX() - from.getX()) * t;
            double y = from.getY() + (to.getY() - from.getY()) * t;
            double z = from.getZ() + (to.getZ() - from.getZ()) * t;
            world.spawnParticle(Particle.DUST, new Location(world, x, y, z),
                    1, 0d, 0d, 0d, 0d, new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_SUB));
        }
        world.spawnParticle(Particle.ELECTRIC_SPARK, to, 3, 0.1d, 0.1d, 0.1d, 0.08d);
    }

    /**
     * **命中爆裂帧**（剑插进中心的那一瞬）：白闪 + 双爆心 + 三重地面冲击环 +
     * 8 向放射白尘 + END_ROD 泛光 —— 整套序列的力量落点，一发画完。
     */
    public static void martyrImpact(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        Location at = center.clone();
        Location ground = center.clone().subtract(0d, 1d, 0d);

        world.spawnParticle(Particle.FLASH, at, 1, 0d, 0d, 0d, 0d, LIN_HOLY_WHITE);
        world.spawnParticle(Particle.EXPLOSION, at, 2, 0.3d, 0.3d, 0.3d, 0d);
        world.spawnParticle(Particle.SWEEP_ATTACK, at, 2, 0.3d, 0.2d, 0.3d, 0d);

        double[] radii = {1.0d, 1.8d, 2.6d};
        for (int ring = 0; ring < radii.length; ring++) {
            int points = 22 + ring * 6;
            for (int i = 0; i < points; i++) {
                double ringAngle = (Math.PI * 2d / points) * i + ring * 0.35d;
                world.spawnParticle(Particle.DUST,
                        ground.clone().add(Math.cos(ringAngle) * radii[ring], 0.15d, Math.sin(ringAngle) * radii[ring]),
                        1, 0d, 0d, 0d, 0d,
                        new Particle.DustOptions(LIN_HOLY_WHITE, ring == 0 ? SIZE_MAIN : SIZE_SUB));
            }
        }
        for (int i = 0; i < 8; i++) {
            double spokeAngle = (Math.PI / 4d) * i;
            for (int step = 1; step <= 6; step++) {
                double spokeRadius = 0.6d + step * 0.45d;
                world.spawnParticle(Particle.DUST,
                        at.clone().add(Math.cos(spokeAngle) * spokeRadius, 0d, Math.sin(spokeAngle) * spokeRadius),
                        1, 0d, 0d, 0d, 0d, new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_MAIN));
            }
        }
        world.spawnParticle(Particle.END_ROD, at, 16, 0.6d, 0.7d, 0.6d, 0.12d);
        world.spawnParticle(Particle.DUST, at, 30, 0.5d, 0.6d, 0.5d, 0.08d,
                new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_MAIN));
    }

    /**
     * **几何体爆开外推帧**（命中后）：4 面菱形沿各自放射方向**急速外飞**并逐帧
     * 变稀变小消散（先例 {@code TekVfx.truthFinisherFrame} 的采样衰减手法）。
     *
     * @param frame       当前帧（0 = 爆开起点，与命中帧同拍）
     * @param totalFrames 总帧数
     */
    public static void martyrBurstShapesFrame(World world, Location center, int frame, int totalFrames) {
        if (world == null || center == null) {
            return;
        }
        int f = Math.max(0, frame);
        double t = Math.min(1d, (double) f / Math.max(1, totalFrames));
        double travel = martyrBurstTravel(f, totalFrames);
        float size = Math.max(0.5f, SIZE_MAIN - 0.07f * f);
        int steps = Math.max(3, 12 - f);
        for (int i = 0; i < MARTYR_SHAPE_COUNT; i++) {
            double angle = martyrShapeAngle(i);
            Vector outward = new Vector(Math.cos(angle), 0d, Math.sin(angle));
            Vector side = new Vector(-Math.sin(angle), 0d, Math.cos(angle));
            Vector up = new Vector(outward.getX() * 0.35d, 1d, outward.getZ() * 0.35d).normalize();

            double spin = f * martyrShapeSpinRate(i) + 0.6d * i;
            Vector spinRight = side.clone().multiply(Math.cos(spin)).add(up.clone().multiply(Math.sin(spin)));
            Vector spinUp = up.clone().multiply(Math.cos(spin)).subtract(side.clone().multiply(Math.sin(spin)));

            Location shapeCenter = center.clone().add(outward.clone().multiply(travel)).add(0d, 0.3d * t, 0d);
            double halfWidth = 1.1d + 0.5d * t;
            double halfHeight = 1.5d + 0.5d * t;
            Vector right = spinRight.clone().multiply(halfWidth);
            Vector left = spinRight.clone().multiply(-halfWidth);
            Vector top = spinUp.clone().multiply(halfHeight);
            Vector bottom = spinUp.clone().multiply(-halfHeight);
            drawEdge(world, shapeCenter, right, top, steps, size);
            drawEdge(world, shapeCenter, top, left, steps, size);
            drawEdge(world, shapeCenter, left, bottom, steps, size);
            drawEdge(world, shapeCenter, bottom, right, steps, size);
        }
        if (f <= 4) {
            world.spawnParticle(Particle.END_ROD, center, 2, 1.2d, 0.8d, 1.2d, 0.05d);
        }
    }

    /** 审判爆裂的几何体面数。 */
    public static final int MARTYR_SHAPE_COUNT = 4;

    /** 爆开外推的最大行程（格）。 */
    public static final double MARTYR_BURST_TRAVEL_BLOCKS = 3.5d;

    /**
     * ★ **第 i 面几何体的方位角**（弧度；45° 起步均分 90° —— **纯函数** ⇒ 可离线穷举）。
     */
    public static double martyrShapeAngle(int index) {
        int i = ((index % MARTYR_SHAPE_COUNT) + MARTYR_SHAPE_COUNT) % MARTYR_SHAPE_COUNT;
        return Math.toRadians(45d + 90d * i);
    }

    /**
     * ★ **第 i 面几何体的自转角速度**（弧度/帧；正负交错 ⇒ 各自转各自的，
     * **纯函数** ⇒ 离线可钉"方向恒定"）。
     */
    public static double martyrShapeSpinRate(int index) {
        int i = ((index % MARTYR_SHAPE_COUNT) + MARTYR_SHAPE_COUNT) % MARTYR_SHAPE_COUNT;
        double[] rates = {0.13d, -0.17d, 0.21d, -0.11d};
        return rates[i];
    }

    /**
     * ★ **爆开外推行程**（ease-out：开头极快、之后漂移；**纯函数** ⇒ 可离线穷举）。
     */
    public static double martyrBurstTravel(int frame, int totalFrames) {
        int total = Math.max(1, totalFrames);
        double t = Math.min(1d, Math.max(0d, (double) frame / total));
        return MARTYR_BURST_TRAVEL_BLOCKS * (1d - (1d - t) * (1d - t));
    }

    // ───────── ④ 三重打击：白色爆炸粒子 ─────────

    /**
     * **三重打击命中：暴击粒子**（需求 2026-10-08 改版："去掉林身上的爆炸粒子，改成暴击粒子"）。
     *
     * <p>★ 改动口径：原实现是"白色爆炸粒子"（{@code EXPLOSION} + 白尘 + {@code FLASH}），
     * 现改为<b>原版暴击星芒</b>（{@code CRIT}）—— 它是"会心一击"的通用视觉语言，
     * 与"强化过的三次普攻"语义更贴，也不再触发爆炸的"大招感"。
     * 周围的白色石英尘保留（否则只有星芒会显得太素、看不出"白色"这一层要求）。
     *
     * <p>★ {@code FLASH} 已**移除**：它正是 2026-10-08 那起
     * {@code missing required data class org.bukkit.Color} 崩溃的源头（漏传 data ⇒ 整个角色被下线）。
     * 本方法不再使用它，也就不会再踩那个坑。若将来要用，务必走**带 data 的泛型重载**。
     */
    public static void tripleStrikeBurst(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        // 暴击星芒（主视觉）
        world.spawnParticle(Particle.CRIT, at, 18, 0.35d, 0.35d, 0.35d, 0.12d);
        // 白色石英尘（衬底，保住"白色"这一层要求）
        world.spawnParticle(Particle.DUST, at, 12, 0.35d, 0.35d, 0.35d, 0.04d,
                new Particle.DustOptions(LIN_QUARTZ_WHITE, SIZE_MAIN));
    }

    /**
     * **三重打击施放：在林身体中间生成不死图腾爆炸粒子**（需求 2026-10-08：
     * "于林的身体中间生成不死图腾爆炸粒子"）。
     *
     * <p>"身体中间" = 玩家位置向上 1 格（脚与头之间，约命中心口）——
     * 直接取 {@code getLocation()} 会落在脚底，观感是"地上冒图腾"而不是"身上炸图腾"。
     *
     * @param world  世界
     * @param bodyMid 玩家身体中部（调用方已抬高 1 格）
     */
    public static void tripleStrikeTotemBurst(World world, Location bodyMid) {
        if (world == null || bodyMid == null) {
            return;
        }
        // 图腾金绿的一团"爆炸式"扩散（用速度偏差做出向外炸开的形状）
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, bodyMid, 40, 0.5d, 0.6d, 0.5d, 0.35d);
        // 内层再垫一圈更密的小范围图腾粒子 ⇒ 中心有"实心感"
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, bodyMid, 18, 0.2d, 0.25d, 0.2d, 0.08d);
    }

    // ───────── ⑤ 影袭：横向紫色螺旋 ─────────

    /**
     * **影袭留下的横向紫色螺旋粒子**（需求："留下由跃进点开始到结束点的横向紫色螺旋粒子"）。
     *
     * <p>螺旋 = 沿跃进路径前进的同时绕轴旋转：{@code 角度 = t * TURNS * 2π + phaseOf(t)}。
     * 半径做一点收放（中间粗、两端细）⇒ 看上去像一道被拉开的紫电。
     *
     * @param world 世界
     * @param from  跃进点
     * @param to    结束点
     */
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
            // 半径做"中间粗、两端细"的收放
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

    // ───────── ⑤-2 影袭：2026-11-10「更惊艳、更丰富、有力量感」的追加层 ─────────

    /**
     * **影袭：横向螺旋地纹**（需求："横向螺旋纹，要有力量感"）。
     *
     * <p>水平面上的多臂螺旋 + 外圈虚线环 + 中心冲击点：作为跃进起手/落点的"力量印记"。
     * 一份在地面展开的横向螺旋纹，视觉上像"脚下的立场被踩开"。
     *
     * @param world     世界（{@code null} ⇒ 静默）
     * @param center    中心（通常是玩家脚下）
     * @param maxRadius 最大半径（格，建议 2.4~3.4）
     * @param phase     相位（弧度；两份地纹错开时使用）
     */
    public static void shadowRaidHorizontalSpiral(World world, Location center, double maxRadius, double phase) {
        if (world == null || center == null || maxRadius <= 0d) {
            return;
        }
        final int arms = 3;
        final int samples = 30;
        Location base = center.clone().add(0d, 0.12d, 0d);
        for (int arm = 0; arm < arms; arm++) {
            double armOffset = phase + (Math.PI * 2d / arms) * arm;
            for (int i = 0; i <= samples; i++) {
                double t = (double) i / samples;
                double radius = 0.35d + maxRadius * t;
                double angle = armOffset + t * Math.PI * 3.2d;
                Location point = base.clone().add(
                        Math.cos(angle) * radius,
                        0.10d * t + 0.03d * Math.sin(angle * 3d),
                        Math.sin(angle) * radius);
                Particle.DustOptions options = (i % 3 == 0)
                        ? new Particle.DustOptions(LIN_PURPLE_BRIGHT, SIZE_MAIN)
                        : new Particle.DustOptions(LIN_PURPLE, SIZE_SUB);
                world.spawnParticle(Particle.DUST, point, 1, 0d, 0d, 0d, 0d, options);
            }
        }
        // 外圈虚线环：把"力量边界"定住
        final int ringPoints = 24;
        for (int i = 0; i < ringPoints; i += 2) {
            double angle = phase + Math.PI * 2d * i / ringPoints;
            Location point = base.clone().add(Math.cos(angle) * maxRadius, 0.02d, Math.sin(angle) * maxRadius);
            world.spawnParticle(Particle.DUST, point, 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions(LIN_QUARTZ_WHITE, SIZE_SUB));
        }
        world.spawnParticle(Particle.END_ROD, base, 4, 0.08d, 0.05d, 0.08d, 0d);
        world.spawnParticle(Particle.CRIT, base, 10, 0.35d, 0.10d, 0.35d, 0.06d);
    }

    /**
     * **影袭：跃进路径的强化拖尾**（需求："更加惊艳的丰富特效…要有力量感"）。
     *
     * <p>叠加四层：① 双股螺旋（一粗一细、相位差 π）；② 沿路径的横向圆环（每圈 16 点）；
     * ③ 贴地紫色残影；④ 中轴亮白芯 + 起终点水平冲击环 + 起手上扬力量条。
     *
     * @param world     世界
     * @param from      跃进起点
     * @param to        跃进终点（撞墙/原地时也会退化出一段短拖尾）
     * @param direction 跃进方向（{@code to == from} 时作为退化方向）
     */
    public static void shadowRaidDashTrail(World world, Location from, Location to, Vector direction) {
        if (world == null || from == null || to == null) {
            return;
        }
        Vector path = to.toVector().subtract(from.toVector());
        if (path.lengthSquared() < 1.0E-9d) {
            Vector fallback = (direction == null || direction.lengthSquared() < 1.0E-9d)
                    ? new Vector(0d, 0d, -1d)
                    : new Vector(direction.getX(), 0d, direction.getZ());
            if (fallback.lengthSquared() < 1.0E-9d) {
                fallback = new Vector(0d, 0d, -1d);
            }
            path = fallback.normalize().multiply(2.0d);
        }
        Vector axis = path.clone().normalize();
        Vector side = perpendicularUnit(axis);
        Vector up = axis.clone().crossProduct(side).normalize();

        // ① 双股螺旋
        final int samples = 48;
        for (int i = 0; i <= samples; i++) {
            double t = (double) i / samples;
            double angle = t * Math.PI * 4.0d;
            double radius = 0.12d + 0.42d * Math.sin(Math.PI * t);
            Vector offsetA = side.clone().multiply(Math.cos(angle) * radius)
                    .add(up.clone().multiply(Math.sin(angle) * radius));
            Vector offsetB = side.clone().multiply(Math.cos(angle + Math.PI) * radius * 0.72d)
                    .add(up.clone().multiply(Math.sin(angle + Math.PI) * radius * 0.72d));
            Location base = from.clone().add(path.clone().multiply(t));
            world.spawnParticle(Particle.DUST, base.clone().add(offsetA), 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions((i % 2 == 0) ? LIN_PURPLE_BRIGHT : LIN_PURPLE, SIZE_MAIN));
            world.spawnParticle(Particle.DUST, base.clone().add(offsetB), 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions((i % 3 == 0) ? LIN_QUARTZ_WHITE : LIN_PURPLE_BRIGHT, SIZE_SUB));
            if (i % 6 == 0) {
                world.spawnParticle(Particle.END_ROD, base.clone().add(offsetA), 1, 0d, 0d, 0d, 0d);
            }
        }
        // ② 沿路径的横向圆环（水平圆 = "横向螺旋纹"的筋骨）
        final int ringCount = 7;
        for (int k = 0; k < ringCount; k++) {
            double t = (k + 0.5d) / ringCount;
            Location center = from.clone().add(path.clone().multiply(t)).add(0d, 0.10d, 0d);
            double ringRadius = 0.85d + 0.25d * Math.sin(Math.PI * t);
            for (int i = 0; i < 16; i += 2) {
                double angle = Math.PI * 2d * i / 16d;
                Location point = center.clone().add(Math.cos(angle) * ringRadius, 0d, Math.sin(angle) * ringRadius);
                world.spawnParticle(Particle.DUST, point, 1, 0d, 0d, 0d, 0d,
                        new Particle.DustOptions(LIN_PURPLE_BRIGHT, SIZE_SUB));
            }
        }
        // ③ 贴地残影
        final int trailPoints = Math.max(6, (int) (path.length() / 0.35d));
        for (int i = 0; i <= trailPoints; i++) {
            double t = (double) i / trailPoints;
            Location point = from.clone().add(path.clone().multiply(t)).add(0d, 0.08d, 0d);
            world.spawnParticle(Particle.DUST, point, 1, 0.12d, 0.02d, 0.12d, 0d,
                    new Particle.DustOptions(LIN_PURPLE, SIZE_SUB));
        }
        // ④ 中轴亮白芯 + 起终点冲击环 + 起手上扬力量条
        for (int i = 0; i <= 12; i++) {
            double t = (double) i / 12d;
            world.spawnParticle(Particle.END_ROD, from.clone().add(path.clone().multiply(t)),
                    1, 0.01d, 0.01d, 0.01d, 0d);
        }
        shadowRaidGroundRing(world, from, 1.9d);
        shadowRaidGroundRing(world, to, 1.35d);
        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2d * i / 12d;
            Vector outward = new Vector(Math.cos(angle), 0d, Math.sin(angle));
            double height = 0.6d + 0.5d * Math.abs(Math.sin(angle * 3d));
            world.spawnParticle(Particle.END_ROD, from.clone().add(outward.clone().multiply(0.7d))
                    .add(0d, 0.2d, 0d), 1, outward.getX() * 0.08d, height * 0.18d, outward.getZ() * 0.08d, 0d);
            world.spawnParticle(Particle.CRIT, from.clone().add(outward.clone().multiply(1.1d))
                    .add(0d, 0.15d, 0d), 1, 0d, 0.12d, 0d, 0.02d);
        }
    }

    /** 影袭：水平地面冲击环（亮紫 + 白色虚线的双层环）。 */
    private static void shadowRaidGroundRing(World world, Location center, double radius) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        Location base = center.clone().add(0d, 0.10d, 0d);
        final int points = 20;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2d * i / points;
            Location point = base.clone().add(Math.cos(angle) * radius, 0d, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, point, 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions((i % 2 == 0) ? LIN_PURPLE_BRIGHT : LIN_QUARTZ_WHITE, SIZE_SUB));
        }
    }

    /**
     * **影袭：命中星芒**（每个被撕裂的目标一发：8 向放射 + 中心爆闪，强调"力量感"）。
     *
     * @param world     世界
     * @param center    命中点（目标身体中部）
     * @param direction 跃进方向（用于取"面向"；{@code null} ⇒ 退回世界 -Z）
     */
    public static void shadowRaidImpactStar(World world, Location center, Vector direction) {
        if (world == null || center == null) {
            return;
        }
        Vector look = horizontalUnit(direction);
        Vector side = new Vector(-look.getZ(), 0d, look.getX());
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2d * i / 8d;
            Vector dir = side.clone().multiply(Math.cos(angle))
                    .add(new Vector(0d, 1d, 0d).multiply(Math.sin(angle)));
            for (int j = 1; j <= 4; j++) {
                world.spawnParticle(Particle.DUST, center.clone().add(dir.clone().multiply(0.22d * j)),
                        1, 0d, 0d, 0d, 0d,
                        new Particle.DustOptions((j % 2 == 0) ? LIN_PURPLE_BRIGHT : LIN_QUARTZ_WHITE, SIZE_SUB));
            }
        }
        world.spawnParticle(Particle.END_ROD, center, 8, 0.15d, 0.20d, 0.15d, 0.05d);
        world.spawnParticle(Particle.ELECTRIC_SPARK, center, 16, 0.25d, 0.30d, 0.25d, 0.12d);
        world.spawnParticle(Particle.CRIT, center, 12, 0.20d, 0.20d, 0.20d, 0.08d);
    }

    // ───────── ⑥ 透骨钉：手部科幻狙击枪 + 射线 ─────────

    /**
     * **手部勾勒的科幻狙击枪**（2026-11-10：按需求恢复；白灰为主色调）。
     *
     * <p>画法 = 在"持弓动作"的手部位置，沿视线方向拉出一条**细长的白灰枪管**，
     * 并在枪身中段加一个"瞄准镜"小环。整体随玩家朝向走 ⇒ 看上去像是真的端着一把枪。
     *
     * @param world  世界
     * @param eye    玩家眼睛位置
     * @param facing 视线方向
     */
    public static void boneNailRifle(World world, Location eye, Vector facing) {
        if (world == null || eye == null) {
            return;
        }
        Vector forward = horizontalUnit(facing);
        Vector right = new Vector(-forward.getZ(), 0d, forward.getX());
        Vector up = new Vector(0d, 1d, 0d);

        // 枪口基准：右前方一点、略低于视线（像端在手上）
        Location stock = eye.clone().add(forward.clone().multiply(0.35d))
                .add(right.clone().multiply(0.28d)).add(0d, -0.32d, 0d);

        // 枪管：沿视线向前 1.6 格（白点用短寿命电火花，灰色 DUST 做稀疏骨架）
        final double barrel = 1.6d;
        final int tubePoints = 12;
        for (int i = 0; i <= tubePoints; i++) {
            double t = (double) i / tubePoints;
            Location point = stock.clone().add(forward.clone().multiply(barrel * t));
            if (i % 4 == 0) {
                world.spawnParticle(Particle.DUST, point, 1, 0.01d, 0.01d, 0.01d, 0d,
                        new Particle.DustOptions(LIN_RAIL_GRAY, SIZE_SUB * 0.75f));
            } else {
                world.spawnParticle(Particle.ELECTRIC_SPARK, point, 1, 0.01d, 0.01d, 0.01d, 0d);
            }
        }
        // 瞄准镜：枪管中段的一个小竖环（短寿命粒子，5 点即可读出形状）
        Location scopeBase = stock.clone().add(forward.clone().multiply(barrel * 0.45d)).add(0d, 0.12d, 0d);
        for (int i = 0; i < 5; i++) {
            double angle = Math.PI * 2d * i / 5d;
            Location point = scopeBase.clone()
                    .add(right.clone().multiply(Math.cos(angle) * 0.08d))
                    .add(up.clone().multiply(Math.sin(angle) * 0.08d));
            world.spawnParticle(Particle.ELECTRIC_SPARK, point, 1, 0d, 0d, 0d, 0d);
        }
        // 枪口焰：末端一颗亮白
        world.spawnParticle(Particle.END_ROD,
                stock.clone().add(forward.clone().multiply(barrel)), 1, 0d, 0d, 0d, 0d);
    }

    /**
     * **透骨钉右下中轴上的 3 个呼吸闪动蓝色圆环**（2026-11-10 需求）。
     *
     * <p>3 个圆环沿枪管中轴**分段排布**（{@code 0.30 / 0.55 / 0.80} 处，各有间距），
     * 围绕枪身右下侧的中轴；半径与亮度按 tick 做**规律呼吸**（三相相位互差 120°），
     * 并缓慢绕轴旋转 ⇒ 看上去像"枪身周围的能量环在呼吸"。
     *
     * @param world  世界（{@code null} ⇒ 静默）
     * @param eye    玩家眼睛位置
     * @param facing 视线方向
     * @param tick   当前刻（驱动呼吸/旋转相位）
     */
    public static void boneNailRings(World world, Location eye, Vector facing, long tick) {
        if (world == null || eye == null) {
            return;
        }
        Vector forward = horizontalUnit(facing);
        Vector right = new Vector(-forward.getZ(), 0d, forward.getX());
        Vector up = new Vector(0d, 1d, 0d);
        // 与狙击枪同一基准：右下方枪身
        Location stock = eye.clone().add(forward.clone().multiply(0.35d))
                .add(right.clone().multiply(0.28d)).add(0d, -0.32d, 0d);
        final double barrel = 1.6d;
        final double[] along = {0.30d, 0.55d, 0.80d};
        final double[] radii = {0.12d, 0.14d, 0.16d};
        final int[] counts = {14, 16, 18};
        for (int ring = 0; ring < along.length; ring++) {
            double pulse = 0.5d + 0.5d * Math.sin(tick * 0.28d + ring * Math.PI * 2d / 3d);
            double radius = radii[ring] * (0.82d + 0.36d * pulse);
            double angle0 = tick * 0.10d + ring * Math.PI * 2d / 3d;
            Location center = stock.clone().add(forward.clone().multiply(barrel * along[ring]));
            int points = Math.max(8, (int) (counts[ring] * (0.60d + 0.40d * pulse)));
            for (int i = 0; i < points; i++) {
                double angle = angle0 + Math.PI * 2d * i / points;
                Vector offset = right.clone().multiply(Math.cos(angle) * radius)
                        .add(up.clone().multiply(Math.sin(angle) * radius));
                Particle.DustOptions options = (pulse > 0.55d)
                        ? new Particle.DustOptions(LIN_NAIL_BLUE_BRIGHT, SIZE_SUB)
                        : new Particle.DustOptions(LIN_NAIL_BLUE, SIZE_SUB * 0.85f);
                world.spawnParticle(Particle.DUST, center.clone().add(offset), 1, 0d, 0d, 0d, 0d, options);
            }
        }
    }

    /**
     * **透骨钉射出的螺旋白色射线**（需求："发射出一条每秒前进30格的大威力白色射线，伴随螺旋状粒子"）。
     *
     * <p>由组件沿射线逐段推进并每段调本方法；这里只画"从 {@code from} 到 {@code to} 这一段"的螺旋。
     *
     * @param world    世界
     * @param from     这一段起点
     * @param to       这一段终点
     * @param phase    螺旋相位（由组件推进 ⇒ 每段接得上）
     */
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

        final int samples = 16;
        final int coreSamples = 12;
        for (int i = 0; i <= samples; i++) {
            double t = (double) i / samples;
            double angle = phase + t * Math.PI * 2.4d;
            double radius = 0.22d + 0.06d * Math.sin(Math.PI * t);
            Vector offsetA = side.clone().multiply(Math.cos(angle) * radius)
                    .add(up.clone().multiply(Math.sin(angle) * radius));
            Vector offsetB = side.clone().multiply(Math.cos(angle + Math.PI) * radius * 0.74d)
                    .add(up.clone().multiply(Math.sin(angle + Math.PI) * radius * 0.74d));
            Location base = from.clone().add(path.clone().multiply(t));
            // 主螺旋：白灰两色交错的粗粒子
            world.spawnParticle(Particle.DUST, base.clone().add(offsetA), 1, 0.02d, 0.02d, 0.02d, 0d,
                    new Particle.DustOptions((i % 2 == 0) ? LIN_RAIL_WHITE : LIN_RAIL_GRAY, SIZE_MAIN));
            // 副螺旋（相位差 π）：细亮白，做出"双股绞线"的雷光感
            world.spawnParticle(Particle.DUST, base.clone().add(offsetB), 1, 0.01d, 0.01d, 0.01d, 0d,
                    new Particle.DustOptions(LIN_RAIL_WHITE, SIZE_SUB));
            // 外层光晕：稀疏的大颗粒，让射线"发光"而不是一条细线
            if (i % 4 == 0) {
                Vector halo = side.clone().multiply(Math.cos(angle + Math.PI / 2d) * radius * 2.2d)
                        .add(up.clone().multiply(Math.sin(angle + Math.PI / 2d) * radius * 2.2d));
                world.spawnParticle(Particle.DUST, base.clone().add(halo), 1, 0.02d, 0.02d, 0.02d, 0d,
                        new Particle.DustOptions(LIN_RAIL_GRAY, SIZE_SUB));
            }
        }
        // 中轴亮白芯：让射线"有骨"、更有贯穿力
        for (int i = 0; i <= coreSamples; i++) {
            double t = (double) i / coreSamples;
            world.spawnParticle(Particle.END_ROD, from.clone().add(path.clone().multiply(t)),
                    1, 0.01d, 0.01d, 0.01d, 0d);
        }
        // 射线穿过"横向圆环"：三道垂直于射线的亮环，强化速度感/力量感
        for (int ring = 1; ring <= 3; ring++) {
            double t = ring / 4.0d;
            Location ringCenter = from.clone().add(path.clone().multiply(t));
            double ringRadius = 0.30d + 0.05d * ring;
            int ringPoints = 10;
            for (int i = 0; i < ringPoints; i++) {
                double angle = phase + Math.PI * 2d * i / ringPoints;
                Vector offset = side.clone().multiply(Math.cos(angle) * ringRadius)
                        .add(up.clone().multiply(Math.sin(angle) * ringRadius));
                world.spawnParticle(Particle.ELECTRIC_SPARK, ringCenter.clone().add(offset), 1, 0d, 0d, 0d, 0d);
            }
        }
        // 枪口冲击双环（垂直于射线）
        Location muzzle = from.clone();
        for (int ring = 0; ring < 2; ring++) {
            double ringRadius = 0.34d + 0.18d * ring;
            int ringPoints = 12 + ring * 4;
            for (int i = 0; i < ringPoints; i++) {
                double angle = phase + Math.PI * 2d * i / ringPoints;
                Vector offset = side.clone().multiply(Math.cos(angle) * ringRadius)
                        .add(up.clone().multiply(Math.sin(angle) * ringRadius));
                world.spawnParticle(Particle.END_ROD, muzzle.clone().add(offset), 1, 0d, 0d, 0d, 0d);
            }
        }
        // 命中端星芒：8 向白刺 + 少量电火花
        Location tip = to.clone();
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2d * i / 8d;
            Vector ray = side.clone().multiply(Math.cos(angle) * 0.55d)
                    .add(up.clone().multiply(Math.sin(angle) * 0.55d))
                    .subtract(axis.clone().multiply(0.25d));
            world.spawnParticle(Particle.END_ROD, tip.clone().add(ray), 1, 0d, 0d, 0d, 0d);
        }
        world.spawnParticle(Particle.ELECTRIC_SPARK, tip, 8, 0.12d, 0.12d, 0.12d, 0.05d);
    }

    /** 透骨钉命中时的白色爆点。 */
    public static void boneNailImpact(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.EXPLOSION, at, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.DUST, at, 18, 0.35d, 0.35d, 0.35d, 0.06d,
                new Particle.DustOptions(LIN_RAIL_WHITE, SIZE_MAIN));
    }

    /**
     * **透骨钉开火瞬间的枪口爆炸粒子**（需求 2026-10-08："在射出时在枪口位置出现单个爆炸粒子"）。
     *
     * <p>枪口位置 = 眼睛沿视线向前 {@value #MUZZLE_AHEAD} 格、略下（与
     * {@link #boneNailRifle} 里枪管末端同一处）⇒ 观感是"枪口喷了一下"。
     *
     * <p>★ "单个"按需求取字面语义：{@code EXPLOSION} 只发 <b>1 颗</b>、且无扩散偏差。
     *
     * @param world  世界
     * @param eye    玩家眼睛位置
     * @param facing 视线方向
     */
    public static void boneNailMuzzleFlash(World world, Location eye, Vector facing) {
        if (world == null || eye == null) {
            return;
        }
        Location muzzle = muzzleLocation(eye, facing);
        world.spawnParticle(Particle.EXPLOSION, muzzle, 1, 0d, 0d, 0d, 0d);
    }

    /** 枪口位置（纯函数 ⇒ 组件与测试共用同一口径）。 */
    public static Location muzzleLocation(Location eye, Vector facing) {
        if (eye == null) {
            return null;
        }
        Vector forward = horizontalUnit(facing);
        return eye.clone().add(forward.multiply(MUZZLE_AHEAD)).add(0d, -0.32d, 0d);
    }

    /** 枪口到眼睛的前方距离（格）：与 {@link #boneNailRifle} 的枪管末端对齐。 */
    private static final double MUZZLE_AHEAD = 1.6d;

    /**
     * **命中敌人：白色闪电击中铜块的粒子**（需求 2026-10-08：
     * "敌人被击中会附带白色的闪电击中铜块粒子"）。
     *
     * <p>★ 为什么用 {@code ELECTRIC_SPARK}：1.21.11 的 {@code Particle} 枚举里
     * **没有**"铜块被闪电击中"这个独立粒子（那是 {@code Sound.BLOCK_COPPER_BREAK} 的听觉事件）。
     * 视觉上最贴切的就是 {@code ELECTRIC_SPARK}（原版电火花，闪电击铜块时周围迸的那种）——
     * 白色由粒子自身的亮白观感给出，无需 data。
     *
     * @param world  世界
     * @param at     敌人身体中部
     */
    public static void boneNailCopperSpark(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.ELECTRIC_SPARK, at, 28, 0.4d, 0.55d, 0.4d, 0.22d);
    }

    /**
     * **白色穿刺特效**（需求 2026-10-08："白色的穿刺特效"）。
     *
     * <p>形状 = 沿射线方向的一根**细长白色刺**：从命中点沿入射方向向前后各伸一段，
     * 用密集的白尘点串出来，末端加一颗亮白 ⇒ 看上去像一根钉穿过去的锥。
     *
     * @param world  世界
     * @param at     命中点（敌人身体中部）
     * @param axis   入射方向（射线方向；{@code null} ⇒ 退回世界 -Z）
     */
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
            // 越靠尖端越细：用半径随 |t| 收缩来表达"刺"
            float size = (float) (SIZE_SUB * (1.0d - 0.5d * Math.abs(t) / halfLength));
            world.spawnParticle(Particle.DUST, point, 1, 0.02d, 0.02d, 0.02d, 0d,
                    new Particle.DustOptions(LIN_HOLY_WHITE, Math.max(0.3f, size)));
        }
        // 尖端亮白
        world.spawnParticle(Particle.END_ROD, at.clone().add(dir.clone().multiply(halfLength)),
                3, 0.04d, 0.04d, 0.04d, 0.01d);
        world.spawnParticle(Particle.END_ROD, at.clone().add(dir.clone().multiply(-halfLength)),
                3, 0.04d, 0.04d, 0.04d, 0.01d);
    }

    /**
     * **被钉墙控制期间的"3 个平面菱形围住敌人身体"**（需求 2026-10-08）。
     *
     * <p>三个菱形等分绕竖直轴摆放（相位 0 / 120° / 240°），每个菱形都是**竖直平面**里的一个
     * 四点闭合框（上尖 / 下尖 / 左右角）⇒ 合起来是一个"围笼"，且都是平面图形（不是立体环）。
     *
     * @param world  世界
     * @param center 敌人身体中部
     * @param phase  相位（组件每刻推进 ⇒ 菱形缓慢升降 / 呼吸）
     */
    public static void boneNailPinDiamonds(World world, Location center, double phase) {
        if (world == null || center == null) {
            return;
        }
        final int faces = 3;
        final int stepsPerEdge = 6;
        final double halfWidth = 0.72d;
        final double halfHeight = 1.05d;
        for (int f = 0; f < faces; f++) {
            double yaw = phase * 0.0d + (Math.PI * 2d / faces) * f;
            // 该菱形所在竖直平面的"横向"单位向量（水平面里绕竖直轴旋转）
            Vector side = new Vector(Math.cos(yaw), 0d, Math.sin(yaw));
            // 四个顶点：右角 / 上尖 / 左角 / 下尖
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

    /** 从 {@code a} 到 {@code b} 连一条白色尘线（供 {@link #boneNailPinDiamonds} 描菱形边）。 */
    private static void drawEdge(World world, Location center, Vector a, Vector b, int steps) {
        drawEdge(world, center, a, b, steps, SIZE_SUB);
    }

    /** 同上，粒径可调（供审判爆裂的消散段越飞越小）。 */
    private static void drawEdge(World world, Location center, Vector a, Vector b, int steps, float size) {
        if (steps <= 0) {
            return;
        }
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Vector offset = a.clone().multiply(1.0d - t).add(b.clone().multiply(t));
            world.spawnParticle(Particle.DUST, center.clone().add(offset), 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions(LIN_HOLY_WHITE, size));
        }
    }

    /** 钉墙瞬间的再次爆点（需求 2026-10-08："当敌人被钉到墙面上时，则再次播放爆炸粒子"）。 */
    public static void boneNailPinBurst(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.EXPLOSION, at, 1, 0d, 0d, 0d, 0d);
        world.spawnParticle(Particle.DUST, at, 20, 0.45d, 0.45d, 0.45d, 0.1d,
                new Particle.DustOptions(LIN_HOLY_WHITE, SIZE_MAIN));
        world.spawnParticle(Particle.ELECTRIC_SPARK, at, 14, 0.4d, 0.5d, 0.4d, 0.2d);
    }

    // ───────── 内部几何 ─────────

    /** 水平单位向量（{@code null} 或退化 ⇒ 退回世界 -Z）。 */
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

    /** 取一条与 {@code axis} 垂直的单位向量（确定性 ⇒ 可复现）。 */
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
