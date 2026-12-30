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
 * 「狂躁牧师·马提娜」的**纯粒子工具**（无状态、零组件依赖、零 YAML）。
 *
 * <p>本类只做一件事：把需求里那些"看着华丽"的粒子形状算成坐标并 spawn 出去 ——
 * 所有几何都是**纯函数**（给相位 / 半径 / 点数 ⇒ 一组 {@link Location}），
 * 因此组件侧只负责"什么时候画、画在哪"，形状细节全在这里。
 *
 * <p><b>为什么独立成类</b>：工程约定"组件需要专属类支持时，专属类放到与组件同级的文件夹下"
 * （照 {@code custom/sinThorn/SinThornVfx} 的既有形态）⇒ 粒子几何不进组件、更不进框架。
 *
 * <p><b>边界</b>：不读玩家状态、不写任何状态、不注册任务、不调用组件；传入 {@code null} 一律静默返回。
 *
 * <p>★ <b>像素画魔法阵的粒子种类</b>（{@link #pixelCircle}）：一律用**白色末地烛**
 * （{@link Particle#END_ROD}），位置取自外部「pixelart 粒子画」数据包，**颜色不取画里的 RGB**。
 */
public final class MatinaRageVfx {

    private MatinaRageVfx() {
    }

    /** 狂暴层数的环绕粒子颜色（红石红）。 */
    public static final Color RAGE_RED = Color.fromRGB(200, 30, 30);

    /** 「神罚」魔法阵的白色（带一点冷调，在夜晚也清楚）。 */
    public static final Color HOLY_WHITE = Color.fromRGB(240, 245, 255);

    /** 一技能十字架的青色泛光（海晶主题；与 {@link #HOLY_WHITE} 叠出"美丽"层次）。 */
    public static final Color HOLY_CYAN = Color.fromRGB(120, 235, 255);

    // ───────── 通用：一个点上的单颗粒子 ─────────

    /** 在某一格放一颗**红石粉**（{@code DUST}）粒子。 */
    public static void dust(World world, Location at, Color color, float size) {
        if (world == null || at == null || color == null) {
            return;
        }
        world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, new Particle.DustOptions(color, size));
    }

    /**
     * **狂暴层数的环绕粒子**（2026-11-23 需求：简化 + 压低 —— 不再逐颗叠高）。
     *
     * <p>旧形态是"脚底起逐颗抬高的阶梯"（30 层满配爬到 2 格）；现改为
     * <b>腰部以下的单层旋转环</b>：所有粒子同一高度、等分一圈、整圈一起转 ——
     * 层数只体现在<b>环上点数</b>（每 2 层 1 颗、30 层封顶 15 颗），不再体现为高度。
     *
     * @param layers  要画的**粒子数**（&le; 0 ⇒ 不画）——由调用方把层数折算好
     *                （{@code min(kuang, 30) / 2}），本方法只认"画几颗"
     * @param phase   当前相位（弧度；调用方每帧推进 ⇒ 整圈一起转）
     * @param radius  环绕半径（格）
     * @param height  环所在高度（格，从 {@code center} 起算）—— 腰及以下 ⇒ 传 ≤ 0.9
     */
    public static void rageOrbit(World world, Location center, int layers, double phase,
                                 double radius, double height) {
        if (world == null || center == null || layers <= 0) {
            return;
        }
        for (int i = 0; i < layers; i++) {
            double angle = phase + i * (Math.PI * 2d / Math.max(1, layers));
            Location at = center.clone().add(
                    Math.cos(angle) * radius,
                    height,
                    Math.sin(angle) * radius);
            dust(world, at, RAGE_RED, 0.9f);
        }
    }

    // ───────── 左手白色闪电（2026-11-23 需求：常驻，不随狂暴值）─────────

    /** 左手锚点相对身体中轴的侧向偏移（格）。 */
    public static final double LEFT_HAND_SIDE = 0.55d;

    /** 左手高度（格，从脚底起算 —— 玩家模型手臂位）。 */
    public static final double LEFT_HAND_HEIGHT = 1.35d;

    /** 闪电环绕半径（格）。 */
    public static final double LEFT_HAND_SPARK_RADIUS = 0.22d;

    /** 每帧闪电点数（三点小旋 + 锚点一粒 ⇒ 观感是"绕着手炸细电"）。 */
    private static final int LEFT_HAND_SPARK_POINTS = 3;

    /**
     * **"玩家左手"那一侧的水平单位向量**（纯函数 ⇒ 离线可测）。
     *
     * <p>推导：右向量 = 视线 × 上 ⇒ 左 = 取反 = {@code (look.z, 0, −look.x)}；
     * 竖直 / 空视线退回世界 +z（常驻效果不因视线朝天而消失）。
     */
    public static Vector leftHandSide(Vector look) {
        if (look == null) {
            return new Vector(0d, 0d, 1d);
        }
        Vector left = new Vector(look.getZ(), 0d, -look.getX());
        if (left.lengthSquared() < 1.0E-6d) {
            return new Vector(0d, 0d, 1d);
        }
        return left.normalize();
    }

    /**
     * **左手白色闪电**（2026-11-23 需求：常驻）：白色 {@code ELECTRIC_SPARK}
     * 三点绕左手锚点小旋 + 锚点自旋一粒 —— 不随狂暴值、不进任何判定，
     * 纯粹的"她在场"标识（电火花短命 ⇒ 调用方每刻重铺即成常驻）。
     *
     * @param feet  玩家脚底位置（{@code getLocation()} 即可）
     * @param look  视线方向（决定哪边是左手）
     * @param phase 相位（调用方每刻推进 ⇒ 电弧绕手转）
     */
    public static void leftHandSpark(World world, Location feet, Vector look, double phase) {
        if (world == null || feet == null) {
            return;
        }
        Vector left = leftHandSide(look);
        Location hand = feet.clone().add(left.getX() * LEFT_HAND_SIDE, LEFT_HAND_HEIGHT,
                left.getZ() * LEFT_HAND_SIDE);
        for (int i = 0; i < LEFT_HAND_SPARK_POINTS; i++) {
            double angle = phase + Math.PI * 2d * i / LEFT_HAND_SPARK_POINTS;
            world.spawnParticle(Particle.ELECTRIC_SPARK, hand.clone().add(
                    Math.cos(angle) * LEFT_HAND_SPARK_RADIUS,
                    Math.sin(angle) * LEFT_HAND_SPARK_RADIUS * 0.6d,
                    Math.sin(angle) * LEFT_HAND_SPARK_RADIUS), 1, 0d, 0d, 0d, 0.02d);
        }
        world.spawnParticle(Particle.ELECTRIC_SPARK, hand, 1, 0d, 0d, 0d, 0.03d);
    }

    // ───────── 环 / 圆 / 魔法阵 ─────────

    /** 水平**圆环**（{@code points} 个点；半径 {@code radius}）。 */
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

    /** 水平**红石圆环**（半径与相位可调 ⇒ 连续几帧即是"旋转的环"）。 */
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

    /**
     * **大型魔法阵**（需求：整个技能变成一个大型魔法阵，旋转变换，魔法阵边缘就是技能边缘）。
     *
     * <p>阵面由四层同心结构拼出"华丽"：
     * <ol>
     *   <li><b>外缘</b>（= 技能半径本身）—— 白色 {@code END_ROD} 点阵，标出"边缘就是技能边缘"；</li>
     *   <li><b>次外环</b>（0.86r）与<b>内环</b>（0.34r）—— 白色红石自转环；</li>
     *   <li><b>符线</b>—— 两条互相垂直的直径 + 两条对角线，从中心拉到外缘；</li>
     *   <li><b>节点</b>—— 三圈上的白色爆点（{@code END_ROD}），渲染"阵眼"。</li>
     * </ol>
     *
     * @param phase       自转相位（弧度；调用方每帧推进 ⇒ "旋转变换"）
     * @param pointBudget 点阵预算（决定细腻度；内部按预算分配各圈点数）
     */
    public static void magicCircle(World world, Location center, double radius,
                                   double phase, int pointBudget) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        int budget = Math.max(48, pointBudget);

        // ① 外缘（白色的"技能边缘"）
        int outerPoints = budget;
        for (int i = 0; i < outerPoints; i++) {
            double angle = Math.PI * 2d * i / outerPoints;
            world.spawnParticle(Particle.END_ROD, center.clone().add(
                    Math.cos(angle) * radius, 0d, Math.sin(angle) * radius), 1, 0d, 0d, 0d, 0d);
        }

        // ② 次外环 / 内环（白色红石，自转）
        dustRing(world, center, radius * 0.86d, Math.max(24, budget / 2), phase, HOLY_WHITE, 1.1f);
        dustRing(world, center, radius * 0.55d, Math.max(16, budget / 3), -phase * 1.6d, HOLY_WHITE, 0.9f);
        dustRing(world, center, radius * 0.34d, Math.max(12, budget / 4), phase * 2.2d, HOLY_WHITE, 0.8f);

        // ③ 符线：两条直径 + 两条对角线（从中心拉到外缘）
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

        // ④ 节点：三圈上的白色爆点（阵眼）
        nodeRing(world, center, radius, phase, 8);
        nodeRing(world, center, radius * 0.86d, -phase * 1.6d, 6);
        nodeRing(world, center, radius * 0.34d, phase * 2.2d, 4);
    }

    /** 某一圈上等分的**爆点节点**（每个节点一颗 {@code END_ROD} + 一点微小抖动）。 */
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

    /**
     * **向上旋转的白色螺旋**（需求：自己周身环绕白色旋转向上 10 格粒子）。
     *
     * @param height    螺旋总高度（格；"10 格"由此参数给出）
     * @param radius    基础半径（格）
     * @param phase     相位（每帧推进 ⇒ 越转越高的观感）
     * @param points    采样点（每点一颗粒子）
     */
    public static void holySpiralUp(World world, Location base, double height, double radius,
                                    double phase, int points) {
        if (world == null || base == null || points <= 0 || height <= 0d) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double t = (double) i / points;
            double angle = phase + t * Math.PI * 4d;      // 两圈
            double y = t * height;
            double r = radius * (1d - 0.45d * t);          // 越高越收
            Location at = base.clone().add(Math.cos(angle) * r, y, Math.sin(angle) * r);
            world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            if (i % 3 == 0) {
                dust(world, at, HOLY_WHITE, 0.7f);
            }
        }
    }

    // ───────── 治疗 / 敌意 / 无人机 ─────────

    /**
     * **短暂的竖直白色光柱**（需求：引导成功后，内部所有受到技能影响的人都会冒出竖直白色光柱粒子）。
     *
     * <p>形态 = 一列**严格竖直**的白色光柱（每点一颗，不抖动 ⇒ 柱体不散）。
     *
     * <p>★ **"短暂"的落点**：柱体的主粒子用 {@code DUST}（红石系粒子，存活约 0.5–1 秒即散）
     * 而不是 {@code END_ROD}（原版存活最久的白粒子之一，会在空中滞留十几秒）⇒ 观感是
     * <b>"一闪即散的光柱"</b>，配合每 0.5 秒一次的伤害跳刷新，读起来就是一次次脉冲，
     * 而不是一根长期杵在那里的实体柱子。
     * <p>只在柱顶附近点缀极少数 {@code END_ROD}（占比 1/6）保留"白得发亮"的尖端，
     * 其余全部走短命粒子。
     *
     * @param base   柱底（一般取目标脚底）
     * @param height 柱高（格）
     * @param points 采样点数（每点一颗粒子）
     */
    public static void whitePillar(World world, Location base, double height, int points) {
        if (world == null || base == null || points <= 0 || height <= 0d) {
            return;
        }
        for (int i = 0; i <= points; i++) {
            double t = (double) i / points;
            Location at = base.clone().add(0d, t * height, 0d);
            //主粒子 = 短命的白色红石；只有靠近柱顶的那几点才用长命的 END_ROD 提亮
            if (t >= 0.8d && i % 3 == 0) {
                world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            }
            dust(world, at, HOLY_WHITE, 0.7f);
        }
    }

    // ───────── 一技能：巨大粒子十字架（2026-10-31 需求）─────────

    /** 十字架竖杆高度（格）——"巨大"：5 格高。 */
    public static final double HOLY_CROSS_HEIGHT = 5.0d;

    /** 横杆半长（格；总宽 = 2 × 本值 = 4 格）。 */
    public static final double HOLY_CROSS_ARM = 2.0d;

    /** 横杆高度占竖杆全高的比例（0.62 ⇒ 上臂短、下臂长，是"十字"而不是"加号"）。 */
    public static final double HOLY_CROSS_ARM_RATIO = 0.62d;

    /** 采样步长（格）：步长越小粒子越密、也越贵。 */
    private static final double HOLY_CROSS_STEP = 0.2d;

    /** 十字架沿视线前移的距离（格）：避免与施法者眼位共面 ⇒ 第一人称也能看到正面。 */
    private static final double HOLY_CROSS_FORWARD = 1.5d;

    /**
     * **十字架在自身平面内的采样偏移**（纯函数 ⇒ 离线可测）：{@code (x, y)} 分别对应
     * "横杆方向 / 世界竖直"，平面法线由调用方另行决定。
     * <p>竖杆：{@code y ∈ [−H/2, +H/2]}，每 {@value #HOLY_CROSS_STEP} 格一点；
     * 横杆：{@code y = H × (ratio − 0.5)} 一行、{@code x ∈ [−arm, +arm]}；交点只算一次。
     */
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
                continue;   // 交点已由竖杆给出，不重复画
            }
            points.add(new Vector(i * HOLY_CROSS_STEP, armY, 0d));
        }
        return points;
    }

    /**
     * **一技能正中心的巨大粒子十字架**（需求 2026-10-31：使用一技能时在正中心生成巨大美丽十字架，
     * 正面朝向施法者的视角）。
     *
     * <p><b>朝向</b>：十字架所在平面 = **竖直平面**，平面法线 = 施法者的**水平视线方向**
     * ⇒ 从施法者视角看过去，十字架是正对镜头的"正面"，而不是斜的投影。
     * <p><b>位置</b>：一技能中心 = 施法位置；十字架**底部中心落在该点**（竖杆向上 5 格），
     * 并沿视线前移 {@value #HOLY_CROSS_FORWARD} 格 —— 若正好与眼位共面，第一人称会看不到正面。
     * <p><b>形态</b>：白色 + 青色双层红石粉（{@link #HOLY_WHITE} / {@link #HOLY_CYAN}）铺满整条轮廓，
     * 顶端与两臂端头补白色末地烛收边。
     *
     * @param world       世界（{@code null} ⇒ 静默返回）
     * @param skillCenter 一技能中心（施法者位置；{@code null} ⇒ 静默返回）
     * @param look        施法者的视线方向（{@code null} / 竖直 ⇒ 退回世界 −Z）
     */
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
        // 顶端 + 两臂端头：末地烛收边，让"巨大"的轮廓在远处也看得清
        double armY = HOLY_CROSS_HEIGHT * (HOLY_CROSS_ARM_RATIO - 0.5d);
        spawnCrossTip(world, center.clone().add(0d, HOLY_CROSS_HEIGHT / 2d, 0d));
        spawnCrossTip(world, center.clone().add(side.clone().multiply(HOLY_CROSS_ARM)).add(0d, armY, 0d));
        spawnCrossTip(world, center.clone().add(side.clone().multiply(-HOLY_CROSS_ARM)).add(0d, armY, 0d));
    }

    /** 端头收边：一簇白色末地烛。 */
    private static void spawnCrossTip(World world, Location at) {
        world.spawnParticle(Particle.END_ROD, at, 5, 0.06d, 0.06d, 0.06d, 0.01d);
    }

    /** 水平单位视线（{@code null} / 竖直视线 ⇒ 世界 −Z，保证十字架永远"立得正"）。 */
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

    /** **爱心粒子**（治疗落在谁身上就在谁头上冒；也用来当无人机的"持续生成的爱心"）。 */
    public static void hearts(World world, Location at, int count, double spread) {
        if (world == null || at == null || count <= 0) {
            return;
        }
        world.spawnParticle(Particle.HEART, at, count, spread, spread * 0.5d, spread, 0d);
    }

    /**
     * **骨粉催熟特效**（需求：被治疗对象身上冒出爱心粒子和骨粉催熟特效）。
     * <p>粒子形态 = 原版"骨粉催熟"的 {@code HAPPY_VILLAGER}（绿色小十字）。
     */
    public static void boneMeal(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.HAPPY_VILLAGER, at, 14, 0.45d, 0.6d, 0.45d, 0d);
    }

    /** **村民愤怒粒子**（需求：被伤害对象身上会冒出村民愤怒粒子）。 */
    public static void villagerAngry(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.spawnParticle(Particle.ANGRY_VILLAGER, at, 10, 0.45d, 0.6d, 0.45d, 0d);
    }

    /** **旋转上升的紫色粒子**（需求：被伤害对象身上的第二条特效）。 */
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

    /**
     * **无人机本体的粒子**（需求：无人机用持续生成的爱心替代）。
     *
     * @param core   无人机当前位置
     * @param mode   模式标记：{@code true} = 派出（红石粉），{@code false} = 召回（白糖）
     * @param phase  相位（用于模式标记的小幅环绕）
     */
    public static void drone(World world, Location core, boolean mode, double phase) {
        if (world == null || core == null) {
            return;
        }
        //本体 = 持续生成的爱心
        world.spawnParticle(Particle.HEART, core, 2, 0.15d, 0.15d, 0.15d, 0d);
        //模式标记：红石粉 = 派出，白糖 = 召回
        if (mode) {
            dust(world, core.clone().add(0d, 0.35d, 0d), RAGE_RED, 1.0f);
        } else {
            world.spawnParticle(Particle.ITEM, core, 2, 0.12d, 0.12d, 0.12d, 0d,
                    new ItemStack(org.bukkit.Material.SUGAR));
        }
        //一点尾迹，让飞行有方向感
        world.spawnParticle(Particle.ELECTRIC_SPARK, core.clone().add(
                Math.cos(phase) * 0.25d, -0.15d, Math.sin(phase) * 0.25d), 1, 0d, 0d, 0d, 0d);
    }

    // ───────── 几何小工具（给无人机用） ─────────

    /**
     * **把"相对玩家视角"的偏移转成世界坐标**：右向量 = 视线 × 世界上方。
     *
     * <p>需求里的"角色视角右上角"在世界空间里只能这样表达：以<b>视线方向</b>为前方算出右手方向，
     * 再把无人机放在"右上、稍前"的位置 ⇒ 玩家转头时它跟着转（观感上贴着视角）。
     *
     * @param player  参照玩家
     * @param right   向右偏移（格）
     * @param up      向上偏移（格）
     * @param forward 向前偏移（格；负数 = 稍后）
     */
    public static Location viewOffset(Player player, double right, double up, double forward) {
        if (player == null) {
            return null;
        }
        Vector look = player.getEyeLocation().getDirection();
        Vector flat = new Vector(look.getX(), 0d, look.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            //视线几乎垂直 ⇒ 用水平朝向兜底（否则叉积退化）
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

    /** 点到点的**单位方向**（零长度 ⇒ 全零向量，调用方自行判）。 */
    public static Vector direction(Location from, Location to) {
        if (from == null || to == null) {
            return new Vector();
        }
        return to.toVector().subtract(from.toVector());
    }

    // ───────── 像素画魔法阵（数据源：外部「pixelart 粒子画」数据包）─────────

    /**
     * **一张已归一化的像素画**（纯数据容器；本类不缓存任何东西，由调用方持有并复用）。
     *
     * <p>{@code localX/localY} 是**归一化局部坐标**（−0.5 ~ +0.5，两轴同除以最大边
     * ⇒ 长宽比与源画一致）；{@code colors} 与它们一一对应。
     * <p>为什么做成 record 由调用方持有：本类的契约是"纯几何、零状态"
     * （见类注释的边界申报）⇒ 资源读取与缓存归组件，本类只负责把坐标算出来并 spawn。
     *
     * <p>★ {@code colors} 目前**只用于保留源画数据**：{@link #pixelCircle} 一律走白色末地烛，
     * 不读颜色（需求指定）。留着它是因为资源格式本来就带 RGB 列，且将来想切回红石画法时
     * 无需重新解析。
     */
    public record PixelArt(float[] localX, float[] localY, Color[] colors) {

        /** 点数（三数组等长；空画回 0）。 */
        public int size() {
            return localX == null ? 0 : localX.length;
        }
    }

    /**
     * 像素画每颗点的 **dust 尺寸**（源数据包用的是 0.2）。
     *
     * <p>★ <b>现已不使用</b>：那张画统一改用**白色末地烛**（{@link Particle#END_ROD}）渲染，
     * 而末地烛**没有尺寸参数**（它不是红石系粒子）。常量保留是为了不破坏既有读口与文档，
     * 也让"想切回红石画法"时有个现成的默认值。
     *
     * <p>历史：源画按 0.2 格间距密排，要把它**铺满整个技能直径**（放大 ≈2 倍）
     * ⇒ 点间距变宽，沿用 0.2 会让画面显得稀疏发暗 ⇒ 曾取 0.5 补偿。
     */
    public static final float PIXEL_DUST_SIZE = 0.5f;

    /** 像素画各点的**末地烛爆点抖动**（末地烛自带一点速度 ⇒ 0 才是一颗静止的亮点）。 */
    private static final double PIXEL_END_ROD_SPREAD = 0d;

    /**
     * **像素画魔法阵**：把一张像素画**平铺在脚下**，替换原来的几何魔法阵。
     *
     * <h2>粒子种类（★ 2026-10-03 起）</h2>
     * 各点一律用**白色末地烛**（{@link Particle#END_ROD}）—— 这是需求方明确指定的：
     * 位置取自外部粒子画，颜色不取画里的 RGB，而是"全部白色末地烛"。
     * ⇒ 参数里的 {@code art} 只贡献**坐标**（{@code localX/localY}）与**点数**；
     * {@code colors} 与 {@code dustSize} 在此路径下**不参与绘制**（保留形参是为了
     * 不破坏既有签名与 {@code PixelArt} 的数据完整性，也便于将来切回红石画法）。
     *
     * <p>为什么这样换反而更好看：末地烛是原版里"亮白、细长、拖尾"的粒子，
     * 存活期比 dust 长 ⇒ 按片绘制时**残影叠得更自然**，整幅画看上去更"发光"。
     *
     * <h2>铺法与朝向</h2>
     * <ul>
     *   <li>画的局部 {@code x} 轴 → 世界 {@code +x}；画的局部 {@code y} 轴（源里 +y 朝上）
     *       → 世界 <b>−z</b>（俯视时"上"= 北）⇒ 从上方看是正立的；</li>
     *   <li>再整体绕 Y 轴旋转 {@code phase} 弧度 ⇒ 与几何魔法阵一样**自转**；</li>
     *   <li>{@code diameter} 决定铺多大：局部坐标最大边 1.0 映射到 {@code diameter} 格。</li>
     * </ul>
     *
     * <h2>★ 为什么按"片"画（sliceIndex / sliceCount）</h2>
     * 这张画有一千多个点，**每刻全画 ≈ 2 万粒子/秒**，会把客户端刷爆。
     * 而粒子有存活期 ⇒ 只要**每隔几刻把同一个点重画一次**，玩家看到的就是连续的画。
     * 因此本方法每刻只画"第 {@code sliceIndex} 片"（共 {@code sliceCount} 片），
     * 由调用方逐刻递增下标 ⇒ 每刻的粒子数与"画全一遍所需刻数"成反比。
     * <p>例：{@code sliceCount = 10} ⇒ 每刻约百来颗粒子（**与替换前的几何魔法阵同量级**），
     * 每个点每 10 刻（0.5 秒）重画一次。
     *
     * @param center     地面圆心（调用方给的位置就是阵面所在高度）
     * @param diameter   阵面直径（格）—— 想铺满技能范围就传 {@code 2 × 技能半径}
     * @param phase      自转相位（弧度）
     * @param sliceIndex 本刻画第几片（内部取模，负数也安全）
     * @param sliceCount 共分几片（≤ 0 ⇒ 当作 1 片，即整幅一次画完）
     * @param art        像素画数据（{@code null} / 空 ⇒ 静默不画）；只用到它的坐标
     * @param dustSize   历史参数（现路径不读，见上文"粒子种类"）
     */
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

        //★ 交错：只画 start, start+slices, start+2*slices … —— 每刻换个起手点，几刻内铺满一遍
        for (int i = start; i < n; i += slices) {
            double px = lx[i] * diameter;
            double py = ly[i] * diameter;
            // 绕 Y 轴旋转 + 把画的上方向映射到 −z
            double dx = px * cos - py * sin;
            double dz = px * sin + py * cos;
            //★ 一律白色末地烛（需求指定；位置来自画，颜色不取画的 RGB）
            world.spawnParticle(Particle.END_ROD, center.clone().add(dx, 0d, dz), 1,
                    0d, 0d, 0d, PIXEL_END_ROD_SPREAD);
        }
    }

    // ───────── 神罚大阵 v2：程序化「十字架 + 多层环 + 科幻线条」（2026-11-20 需求）─────────

    /**
     * **神罚大阵各层环的半径比例**（外 → 内；实际半径 = 比例 × 传入半径）。
     *
     * <p>① {@code 1.000} 边缘主环 + {@code 0.976} 边缘副环（双主环 = 厚重外框）
     * ③ {@code 0.90} 刻度环 ④ {@code 0.76} 断弧环 ⑤ {@code 0.60} 节点连线环
     * ⑥ {@code 0.42} 十字内环（十字架四臂正好伸到这里 ⇒ 中心图案与环层咬合）。
     * <p>★ 首环恒为 1.0 —— "魔法阵边缘就是技能边缘"这条既有需求的落点；
     * 共 6 环 ⇒ 满足"至少 5 层圆环"的需求。
     */
    public static final double[] JUDGMENT_RING_RATIOS =
            {1.00d, 0.976d, 0.90d, 0.76d, 0.60d, 0.42d};

    /** 中心十字架相邻采样点的目标间距（格）：越小越密、也越贵。 */
    public static final double JUDGMENT_CROSS_STEP = 0.35d;

    /** 刻度环上的刻度总数（步进一格 = 2π/本值 ⇒ 刻度永远落回刻度位上，不会糊）。 */
    public static final int JUDGMENT_TICK_COUNT = 48;

    /** 断弧环的弧段数。 */
    public static final int JUDGMENT_ARC_COUNT = 8;

    /** 节点连线环上的节点数（节点间直线弦构成内接八边形）。 */
    public static final int JUDGMENT_NODE_COUNT = 8;

    /**
     * 展开动画的步数：每刻画完一层组（外框 → 刻度/断弧 → 节点/弦线 → 内环/十字）；
     * 传入的 {@code revealStep ≥ } 本值 = 全部展开。有限步 ⇒ 动画有终点。
     */
    public static final int JUDGMENT_REVEAL_STEPS = 4;

    /**
     * 各层静态点数（预算常量）：绘制循环与 {@link #judgmentStaticPointCount} 同源，
     * 避免两处口径漂移。改任何一层先改这里，预算测试会拦住"顺手加量"。
     */
    private static final int JUDGMENT_OUTER_POINTS = 100;
    private static final int JUDGMENT_OUTER2_POINTS = 80;
    private static final int JUDGMENT_ARC_POINTS = 96;      // 8 段 × 12
    private static final int JUDGMENT_ARC_TIP_POINTS = 16;  // 8 段 × 两端各 1
    private static final int JUDGMENT_NODE_CLUSTERS = 24;   // 8 节点 × 3（中心 + 切向对称两点）
    private static final int JUDGMENT_CHORD_POINTS = 80;    // 8 弦 × 10 个内点
    private static final int JUDGMENT_INNER_POINTS = 36;
    private static final int JUDGMENT_CROSS_TIPS = 20;      // 四臂端头 × 5（复用 spawnCrossTip）

    /** 冲击波每一帧的环上点数（只在波内存在 ⇒ 平摊后每刻 ≈ 本值）。 */
    private static final int JUDGMENT_PULSE_WAVE_POINTS = 40;

    /**
     * **中心十字架的本地采样点**（俯视平面，纯函数 ⇒ 离线可测）。
     *
     * <p>四臂沿 {@code ±x / ±z} 轴伸出、臂长 = {@code armLength}；每臂按
     * {@value #JUDGMENT_CROSS_STEP} 的近似间距均分采样（端点必达）。
     * 顺序按"距离档"交错（每档依次 +x、−x、+z、−z）⇒ 按片绘制时每片都看得到四臂的进度，
     * 展开动画不会出现"先扫完一臂再画下一臂"的扫臂感。
     *
     * @param armLength 臂长（≤ 0 ⇒ 空列表）
     */
    public static List<Vector> judgmentCrossOffsets(double armLength) {
        List<Vector> points = new ArrayList<>();
        if (armLength <= 0d) {
            return points;
        }
        int steps = Math.max(1, (int) Math.round(armLength / JUDGMENT_CROSS_STEP));
        for (int i = 1; i <= steps; i++) {
            double d = armLength * i / steps;
            points.add(new Vector(d, 0d, 0d));
            points.add(new Vector(-d, 0d, 0d));
            points.add(new Vector(0d, 0d, d));
            points.add(new Vector(0d, 0d, -d));
        }
        return points;
    }

    /**
     * **神罚大阵 v2（脚下）**：程序化绘制的"十字架 + 六层环 + 科幻线条"大型法阵，
     * 取代 2026-10 的像素画路径（像素画加载器仍在、随时可切回，见组件侧说明）。
     *
     * <h2>层次（半径 = {@link #JUDGMENT_RING_RATIOS} × radius，从外到内）</h2>
     * <ol>
     *   <li><b>边缘双主环</b> —— 白色 {@code END_ROD}，静止（长命粒子 + 不动 ⇒ 永不糊）；</li>
     *   <li><b>刻度环</b> —— 48 根白 dust 短径向刻度（科幻表盘），**随伤害脉冲步进一格**
     *       （机械充能的咔哒感）；步进角是整圆等分 ⇒ 刻度永远落回刻度位；</li>
     *   <li><b>断弧环</b> —— 8 段白 dust 弧 + 段端亮点，**反向步进**；</li>
     *   <li><b>节点连线环</b> —— 8 个白色 {@code END_ROD} 节点簇 + 节点间直线弦
     *       （内接八边形 = 科幻几何）；</li>
     *   <li><b>十字内环</b> —— 细白 dust 环；</li>
     *   <li><b>中心十字架</b> —— 四臂白色 {@code END_ROD} + 每 3 点一颗**海晶青 dust 光晕**
     *       （与她一技能十字架的白青语言同源）+ 四臂端头亮点簇。</li>
     * </ol>
     *
     * <h2>动与静的分工（★ 不糊的两条铁律，像素画教训的落地）</h2>
     * 静止层用<b>长命 {@code END_ROD}</b>（位置永不变化 ⇒ 残影即本体）；
     * 步进层只用<b>短命 dust</b>（旧位置 1 秒内自灭 ⇒ 最多两档淡淡的过渡残影，读作"充能"而非糊影）。
     * 本阵没有任何连续旋转 —— "阵是活的"全部来自离散步进 + 组件侧的脉冲三件套。
     *
     * <h2>绘制预算</h2>
     * 静态约 700 点（见 {@link #judgmentStaticPointCount}），按 {@code sliceCount} 片交错，
     * 每点每 {@code sliceCount} 刻重画一次 —— 与旧像素画同一套"分片呼吸"口径，点数还更少。
     *
     * @param center     阵面圆心（调用方给的高度就是阵面高度）
     * @param radius     阵面半径（= 技能半径 ⇒ 阵缘即技能边缘）
     * @param sliceIndex 本刻画第几片（内部取模，负数也安全）
     * @param sliceCount 共分几片（≤ 0 ⇒ 当作 1 片）
     * @param pulseStep  已发生的伤害脉冲数（决定刻度环 / 断弧环的步进角）
     * @param revealStep 展开进度（0 = 只画外框；≥ {@value #JUDGMENT_REVEAL_STEPS} = 全展开）
     */
    public static void judgmentCircle(World world, Location center, double radius,
                                      int sliceIndex, int sliceCount, int pulseStep, int revealStep) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        int slices = Math.max(1, sliceCount);
        int start = Math.floorMod(sliceIndex, slices);
        //★ 全层共用的交错游标：idx 恒推进（被展开遮罩的层也照样走位）⇒ 切片映射与展开进度解耦
        int idx = 0;

        // ① 边缘主环 + ② 边缘副环（层组 0：无展开条件 —— 阵缘最先立起来）
        for (int i = 0; i < JUDGMENT_OUTER_POINTS; i++) {
            if ((idx++ % slices) == start) {
                double a = Math.PI * 2d * i / JUDGMENT_OUTER_POINTS;
                world.spawnParticle(Particle.END_ROD, center.clone().add(
                        Math.cos(a) * radius * JUDGMENT_RING_RATIOS[0], 0d,
                        Math.sin(a) * radius * JUDGMENT_RING_RATIOS[0]), 1, 0d, 0d, 0d, 0d);
            }
        }
        for (int i = 0; i < JUDGMENT_OUTER2_POINTS; i++) {
            if ((idx++ % slices) == start) {
                double a = Math.PI * 2d * i / JUDGMENT_OUTER2_POINTS;
                world.spawnParticle(Particle.END_ROD, center.clone().add(
                        Math.cos(a) * radius * JUDGMENT_RING_RATIOS[1], 0d,
                        Math.sin(a) * radius * JUDGMENT_RING_RATIOS[1]), 1, 0d, 0d, 0d, 0d);
            }
        }

        // ③ 刻度环（层组 1）：48 根径向短刻度，步进角 = 整圆 48 等分
        double tickPhase = pulseStep * (Math.PI * 2d / JUDGMENT_TICK_COUNT);
        double tickInner = radius * (JUDGMENT_RING_RATIOS[2] - 0.02d);
        double tickOuter = radius * (JUDGMENT_RING_RATIOS[2] + 0.02d);
        for (int k = 0; k < JUDGMENT_TICK_COUNT; k++) {
            double a = tickPhase + Math.PI * 2d * k / JUDGMENT_TICK_COUNT;
            if ((idx++ % slices) == start && revealStep >= 1) {
                dust(world, center.clone().add(Math.cos(a) * tickInner, 0d, Math.sin(a) * tickInner),
                        HOLY_WHITE, 0.85f);
            }
            if ((idx++ % slices) == start && revealStep >= 1) {
                dust(world, center.clone().add(Math.cos(a) * tickOuter, 0d, Math.sin(a) * tickOuter),
                        HOLY_WHITE, 0.85f);
            }
        }

        // ④ 断弧环（层组 1）：8 段弧（占各自槽位的 70%，留 30% 缺口）+ 段端亮点，反向步进
        double arcPhase = -pulseStep * (Math.PI / 8d) + Math.PI / 8d;
        double arcRadius = radius * JUDGMENT_RING_RATIOS[3];
        double arcSpan = (Math.PI * 2d / JUDGMENT_ARC_COUNT) * 0.7d;
        int perArc = JUDGMENT_ARC_POINTS / JUDGMENT_ARC_COUNT;
        for (int k = 0; k < JUDGMENT_ARC_COUNT; k++) {
            double arcCenter = arcPhase + Math.PI * 2d * k / JUDGMENT_ARC_COUNT;
            for (int j = 0; j < perArc; j++) {
                double a = arcCenter - arcSpan / 2d + arcSpan * (j + 0.5d) / perArc;
                if ((idx++ % slices) == start && revealStep >= 1) {
                    dust(world, center.clone().add(Math.cos(a) * arcRadius, 0d, Math.sin(a) * arcRadius),
                            HOLY_WHITE, 1.0f);
                }
            }
            for (int end = 0; end < 2; end++) {
                double a = arcCenter + (end == 0 ? -arcSpan / 2d : arcSpan / 2d);
                if ((idx++ % slices) == start && revealStep >= 1) {
                    dust(world, center.clone().add(Math.cos(a) * arcRadius, 0d, Math.sin(a) * arcRadius),
                            HOLY_WHITE, 1.25f);
                }
            }
        }

        // ⑤ 节点连线环（层组 2）：8 节点簇（END_ROD）+ 节点间直线弦（白 dust，内接八边形）
        double nodeRadius = radius * JUDGMENT_RING_RATIOS[4];
        int perNode = JUDGMENT_NODE_CLUSTERS / JUDGMENT_NODE_COUNT;
        int perChord = JUDGMENT_CHORD_POINTS / JUDGMENT_NODE_COUNT;
        for (int k = 0; k < JUDGMENT_NODE_COUNT; k++) {
            double a = Math.PI * 2d * k / JUDGMENT_NODE_COUNT;
            double nx = Math.cos(a) * nodeRadius;
            double nz = Math.sin(a) * nodeRadius;
            for (int c = 0; c < perNode; c++) {
                if ((idx++ % slices) == start && revealStep >= 2) {
                    //簇 = 中心一颗 + 沿切向对称的两颗 ⇒ 远看是一个"节点"而不是单点
                    double t = (c - 1) * 0.18d;
                    world.spawnParticle(Particle.END_ROD, center.clone().add(
                            nx - Math.sin(a) * t, 0d, nz + Math.cos(a) * t), 1, 0d, 0d, 0d, 0d);
                }
            }
            double a2 = Math.PI * 2d * (k + 1) / JUDGMENT_NODE_COUNT;
            double x2 = Math.cos(a2) * nodeRadius;
            double z2 = Math.sin(a2) * nodeRadius;
            for (int j = 0; j < perChord; j++) {
                if ((idx++ % slices) == start && revealStep >= 2) {
                    //弦只取内点（端点交给节点本身，不重复画）
                    double t = (j + 0.5d) / perChord;
                    dust(world, center.clone().add(nx + (x2 - nx) * t, 0d, nz + (z2 - nz) * t),
                            HOLY_WHITE, 0.7f);
                }
            }
        }

        // ⑥ 十字内环（层组 3）
        double innerRadius = radius * JUDGMENT_RING_RATIOS[5];
        for (int i = 0; i < JUDGMENT_INNER_POINTS; i++) {
            if ((idx++ % slices) == start && revealStep >= 3) {
                double a = Math.PI * 2d * i / JUDGMENT_INNER_POINTS;
                dust(world, center.clone().add(Math.cos(a) * innerRadius, 0d, Math.sin(a) * innerRadius),
                        HOLY_WHITE, 0.8f);
            }
        }

        // ⑦ 中心十字架（层组 3）：白 END_ROD 骨架 + 每 3 点一颗海晶青光晕
        List<Vector> cross = judgmentCrossOffsets(innerRadius);
        int crossIdx = 0;
        for (Vector offset : cross) {
            if ((idx++ % slices) == start && revealStep >= 3) {
                Location at = center.clone().add(offset.getX(), 0d, offset.getZ());
                world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
                if (crossIdx % 3 == 0) {
                    dust(world, at, HOLY_CYAN, 1.1f);
                }
            }
            crossIdx++;
        }
        // 四臂端头亮点（收边；同表"阵眼"）
        for (int tip = 0; tip < 4; tip++) {
            if ((idx++ % slices) == start && revealStep >= 3) {
                double a = Math.PI * 2d * tip / 4d;
                spawnCrossTip(world, center.clone().add(
                        Math.cos(a) * innerRadius, 0.05d, Math.sin(a) * innerRadius));
            }
        }
    }

    /**
     * **神罚大阵静态层的总点数**（预算读口：供测试钉住"适度"的上下限）。
     * <p>固定层点数 + 按半径折算的十字点数与其青色光晕（每 3 点 1 颗）。
     *
     * @param radius 阵面半径（十字臂长 = 0.42 × radius，点数随之变化）
     */
    public static int judgmentStaticPointCount(double radius) {
        int crossPoints = judgmentCrossOffsets(radius * JUDGMENT_RING_RATIOS[5]).size();
        return JUDGMENT_OUTER_POINTS + JUDGMENT_OUTER2_POINTS
                + JUDGMENT_TICK_COUNT * 2
                + JUDGMENT_ARC_POINTS + JUDGMENT_ARC_TIP_POINTS
                + JUDGMENT_NODE_CLUSTERS + JUDGMENT_CHORD_POINTS
                + JUDGMENT_INNER_POINTS + crossPoints + JUDGMENT_CROSS_TIPS
                + crossPoints / 3;
    }

    /**
     * **伤害脉冲的一拍**（组件在每 0.5 秒的结算刻调用）：十字四臂端头、八个节点、阵心
     * 各闪一小簇白 dust —— 短命粒子一闪即散，与步进/冲击波合读成"整阵在呼吸"。
     */
    public static void judgmentPulse(World world, Location center, double radius) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        double innerRadius = radius * JUDGMENT_RING_RATIOS[5];
        for (int tip = 0; tip < 4; tip++) {
            double a = Math.PI * 2d * tip / 4d;
            judgmentFlash(world, center.clone().add(
                    Math.cos(a) * innerRadius, 0.05d, Math.sin(a) * innerRadius));
        }
        double nodeRadius = radius * JUDGMENT_RING_RATIOS[4];
        for (int k = 0; k < JUDGMENT_NODE_COUNT; k++) {
            double a = Math.PI * 2d * k / JUDGMENT_NODE_COUNT;
            judgmentFlash(world, center.clone().add(
                    Math.cos(a) * nodeRadius, 0.05d, Math.sin(a) * nodeRadius));
        }
        judgmentFlash(world, center.clone().add(0d, 0.05d, 0d));
    }

    /** 脉冲闪点：一小簇白色 dust（两颗错开一点 ⇒ 读出"亮了一拍"而不是单点噪声）。 */
    private static void judgmentFlash(World world, Location at) {
        dust(world, at, HOLY_WHITE, 1.35f);
        dust(world, at.clone().add(0.06d, 0.05d, 0.06d), HOLY_WHITE, 1.35f);
    }

    /**
     * **冲击波**：从阵心向阵缘扩散的一圈白 dust 环（力量感的主载体）。
     * 一个波的生命 = {@code life} 刻，每刻按进度画一圈、走完即灭；
     * 组件按伤害间隔发新波 ⇒ 上一波刚到边缘，下一波已在路上（连续呼吸而不空转刷屏）。
     *
     * @param tick  波内进度（0 ~ life−1；越界静默返回）
     * @param life  波的总刻数（≤ 0 按 1）
     */
    public static void judgmentShockwave(World world, Location center, double radius, int tick, int life) {
        if (world == null || center == null || radius <= 0d || tick < 0) {
            return;
        }
        int safeLife = Math.max(1, life);
        if (tick >= safeLife) {
            return;
        }
        double progress = (tick + 1d) / safeLife;
        double waveRadius = 1.5d + (radius - 1.5d) * progress;
        dustRing(world, center, waveRadius, JUDGMENT_PULSE_WAVE_POINTS, 0d, HOLY_WHITE, 1.3f);
    }

    /**
     * **神罚大阵 v2（上方小阵）**：脚下大阵同一套设计语言的缩小版，持续自转。
     *
     * <p>层次：外环（白 END_ROD，<b>静止</b>）、海晶青表盘刻度环（随相位旋转）、
     * 内侧白 dust 环（反向旋转）、十字架（白 END_ROD 静止 + 每 5 点一颗青光晕）、四臂端头亮点。
     * <p>★ 自转只发生在<b>短命 dust 层</b> —— END_ROD 长命，一转就糊（像素画时代的教训），
     * 所以"旋转变换"这条需求由 dust 层的连续旋转承担，长命层保持清晰的骨架。
     *
     * @param phase 自转相位（弧度；调用方每帧推进）
     */
    public static void judgmentSkyCircle(World world, Location center, double radius, double phase) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        // ① 外环（静止 END_ROD ⇒ 清晰）
        ring(world, center, radius, 40, Particle.END_ROD);
        // ② 海晶青表盘（旋转）—— 科幻感 + 与一技能十字架的青色同源
        dustRing(world, center, radius * 0.88d, 20, phase * 2d, HOLY_CYAN, 0.8f);
        // ③ 内侧白环（反向旋转）
        dustRing(world, center, radius * 0.70d, 24, -phase * 1.6d, HOLY_WHITE, 0.9f);
        // ④ 十字架（静止 END_ROD + 每 5 点青光晕）
        List<Vector> cross = judgmentCrossOffsets(radius * 0.70d);
        int crossIdx = 0;
        for (Vector offset : cross) {
            Location at = center.clone().add(offset.getX(), 0d, offset.getZ());
            world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            if (crossIdx++ % 5 == 0) {
                dust(world, at, HOLY_CYAN, 1.0f);
            }
        }
        // ⑤ 四臂端头亮点
        for (int tip = 0; tip < 4; tip++) {
            double a = Math.PI * 2d * tip / 4d;
            spawnCrossTip(world, center.clone().add(
                    Math.cos(a) * radius * 0.70d, 0.05d, Math.sin(a) * radius * 0.70d));
        }
    }

    /**
     * **上方小阵的总点数**（预算读口：钉住"换新不加价"—— 不高于旧几何画法的 206 点/刻）。
     *
     * @param radius 小阵半径
     */
    public static int judgmentSkyPointCount(double radius) {
        int crossPoints = judgmentCrossOffsets(radius * 0.70d).size();
        return 40 + 20 + 24 + crossPoints + 20 /* 四臂端头 4 × 5 */ + crossPoints / 5;
    }
}
