package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

/**
 * 「震颤」的粒子工具箱：**地脉（The Leyline）**（2026-11-11 需求）。
 *
 * <h2>设计哲学：让地面回答他</h2>
 * 震颤是影都的地震巨物 —— 它的表现不是"空中飘着的装饰"，而是<b>力在地面里的传播</b>。
 * 因此整个工具箱只讲一种语言：<b>波</b>。
 * <ul>
 *   <li>地面冲击环（{@link #seismicRing}）—— 真实的向外扩散波前，每刻半径都在长大；</li>
 *   <li>塌缩壳（{@link #convergeShell}）—— 反向的波：粒子从外圈向中心收拢（吸气 / 汇聚）；</li>
 *   <li>天降碎屑（{@link #debrisFall}）—— 大地被抛起又砸回去的岩屑，每刻高度<b>下降</b>；</li>
 *   <li>螺旋尘柱（{@link #spiralColumns}）—— 绕中心旋转上升的双螺旋；</li>
 *   <li>行进尘墙（{@link #dustWave}）—— 沿路径推进的一面弧形尘墙（冲刺拖尾）；</li>
 *   <li>晶格骨架（{@link #crystalLattice}）—— 绕 Y 轴自转、缓慢呼吸的八面体线框。</li>
 * </ul>
 *
 * <h2>★ 为什么"不靠同一位置堆粒子"</h2>
 * 本类的每一个核心形状都是<b>几何随刻演化</b>的：
 * 调用方传入 {@code tick} / {@code phase} / 递增的 {@code radius}，
 * 粒子被放在<b>形状这一刻的新位置</b>上（环在长大、螺旋在转、碎屑在落、晶格在自转）——
 * 同一位置绝不重复出粒，丰富度全部来自<b>形状的运动</b>而不是在原地叠密度。
 *
 * <h2>配色（地脉三阶）</h2>
 * <ul>
 *   <li><b>影尘</b>（{@link #ASH_GRAY} / {@link #DEEP_CHARCOAL}）：主体的灰紫 —— 影都的土；</li>
 *   <li><b>地火</b>（{@link #EMBER_RED}）：力量时刻的红 —— 岩层深处的热；</li>
 *   <li><b>幽响</b>（{@link #SOUL_CYAN}）：哭嚎的青 —— 从地底传上来的声音；</li>
 *   <li><b>晶紫</b>（{@link #AMETHYST}）：强结晶的紫 —— 影尘结晶后的共振；</li>
 *   <li><b>曜黑</b>（{@link #VOID_BLACK} / {@link #INK_SLATE}）：伤害范围圈的黑 —— 边界的宣告（2026-11-15）。</li>
 * </ul>
 *
 * <p>纯静态（唯一例外：{@link #tremorRangeMark} 自带一个 6 刻自取消的短命任务）、传 {@code null} 一律静默返回；
 * 所有带 data 的粒子（{@code DUST} / {@code FLASH} / {@code DUST_COLOR_TRANSITION}）
 * 都在末位显式传 data（由 {@code ParticleDataContractTest} 兜底）。
 */
public final class TrembleVfx {

    private TrembleVfx() {
    }

    // ───────── 配色（地脉四阶） ─────────

    /** 影尘 · 主灰紫（主体尘粒）。 */
    public static final Particle.DustOptions ASH_GRAY =
            new Particle.DustOptions(Color.fromRGB(72, 66, 82), 1.15f);

    /** 影尘 · 深层（贴地重尘，比主色暗一档）。 */
    public static final Particle.DustOptions DEEP_CHARCOAL =
            new Particle.DustOptions(Color.fromRGB(44, 40, 54), 1.45f);

    /** 地火 · 红橙（力量时刻：撞击 / 破甲 / 晶体爆发）。 */
    public static final Particle.DustOptions EMBER_RED =
            new Particle.DustOptions(Color.fromRGB(216, 72, 44), 1.3f);

    /** 幽响 · 青（哭嚎：地底传上来的声音）。 */
    public static final Particle.DustOptions SOUL_CYAN =
            new Particle.DustOptions(Color.fromRGB(86, 160, 178), 1.05f);

    /** 晶紫 · 紫水晶（强结晶）。 */
    public static final Particle.DustOptions AMETHYST =
            new Particle.DustOptions(Color.fromRGB(168, 98, 226), 1.15f);

    /** 白热 · 闪光尘（冲击一瞬）。 */
    public static final Particle.DustOptions WHITE_HOT =
            new Particle.DustOptions(Color.fromRGB(242, 238, 228), 0.95f);

    /** FLASH 的 data：白热。 */
    public static final Color FLASH_WHITE = Color.fromRGB(242, 238, 228);

    /** FLASH 的 data：地火红。 */
    public static final Color FLASH_RED = Color.fromRGB(200, 70, 50);

    /** 地火 → 影尘 的过渡尘（撞击后的余烬冷却）。 */
    public static final Particle.DustTransition EMBER_TO_ASH =
            new Particle.DustTransition(Color.fromRGB(216, 72, 44), Color.fromRGB(72, 66, 82), 1.25f);

    /** 晶紫 → 幽响 的过渡尘（晶体消散时的"放电"感）。 */
    public static final Particle.DustTransition AMETHYST_TO_CYAN =
            new Particle.DustTransition(Color.fromRGB(168, 98, 226), Color.fromRGB(86, 160, 178), 1.2f);

    // ───────── 曜黑（伤害范围圈专用，2026-11-15 需求） ─────────

    /** 曜黑 · 主黑：范围圈边界（近纯黑，但留一格灰阶以免在暗处完全隐形）。 */
    public static final Particle.DustOptions VOID_BLACK =
            new Particle.DustOptions(Color.fromRGB(8, 8, 10), 1.3f);

    /** 曜黑 · 板岩灰：内衬环 / 边界次级笔触。 */
    public static final Particle.DustOptions INK_SLATE =
            new Particle.DustOptions(Color.fromRGB(30, 28, 36), 1.0f);

    /** 曜黑 → 影尘 的过渡尘：波前的"黑出生、灰燃尽"尾迹。 */
    public static final Particle.DustTransition VOID_FADE =
            new Particle.DustTransition(Color.fromRGB(8, 8, 10), Color.fromRGB(44, 40, 54), 1.25f);

    /** FLASH 的 data：曜黑（收尾的"虚空一瞬"）。 */
    public static final Color FLASH_VOID = Color.fromRGB(10, 10, 12);

    // ══════════════════ 六个核心形状（几何随刻演化） ══════════════════

    /**
     * **① 地面冲击环**：在半径 {@code radius} 的圆周上铺一圈影尘，
     * 并带 3~5 条从圆心伸向环缘的"裂纹辐条"（角度由 {@code rotation} 派生 ⇒ 每次调用都在转）。
     *
     * <p>调用方每刻传<b>更大的 radius</b> ⇒ 一个真实向外传播的地震波前。
     * 这是震颤的<b>签名形状</b>：主武器震颤 / 地震被动 / 撞墙 / 各技能的地面脉冲全用它。
     *
     * @param rotation 相位（建议传 {@code tick * 0.4d} 之类 ⇒ 辐条缓慢旋转，波前不是死圆）
     */
    public static void seismicRing(World world, Location center, double radius, double rotation) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        Location ground = center.clone().add(0d, 0.12d, 0d);
        int points = Math.max(14, (int) (radius * 7d));
        for (int i = 0; i < points; i++) {
            double angle = rotation + (Math.PI * 2d * i / points);
            Location at = ground.clone().add(Math.cos(angle) * radius, 0d, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                    i % 3 == 0 ? DEEP_CHARCOAL : ASH_GRAY);
        }
        // 裂纹辐条：条数固定、角度随 rotation 转 ⇒ 同一角度永不重复
        int spokes = 4;
        for (int s = 0; s < spokes; s++) {
            double angle = rotation * 1.7d + s * (Math.PI * 2d / spokes) + 0.35d;
            Vector dir = new Vector(Math.cos(angle), 0d, Math.sin(angle));
            for (int k = 2; k <= 5; k++) {
                double r = radius * k / 5.5d;
                Location at = ground.clone().add(dir.clone().multiply(r));
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, ASH_GRAY);
            }
        }
    }

    /**
     * **② 塌缩壳**：半径 {@code radius} 的一圈粒子向中心<b>收拢</b>的视觉
     * （每颗粒子生成在环上、贴着环的内侧带一点向心散布 ⇒ 看起来正在被吸进去）。
     *
     * <p>调用方每刻传<b>更小的 radius</b> ⇒ 真实的坍缩。用于引导（吸气）与汇聚时刻。
     */
    public static void convergeShell(World world, Location center, double radius, double rotation) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        Location core = center.clone().add(0d, 0.9d, 0d);
        int points = Math.max(12, (int) (radius * 6d));
        for (int i = 0; i < points; i++) {
            double angle = rotation + (Math.PI * 2d * i / points);
            Vector on = new Vector(Math.cos(angle), 0d, Math.sin(angle));
            Location at = core.clone().add(on.clone().multiply(radius * 0.94d));
            at.add(0d, Math.sin(angle * 3d) * 0.18d, 0d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                    i % 4 == 0 ? SOUL_CYAN : ASH_GRAY);
        }
        // 壳内侧的"吸入尾迹"：比壳更靠内的一圈稀疏粒子
        for (int i = 0; i < points / 2; i++) {
            double angle = -rotation * 1.3d + (Math.PI * 2d * i / (points / 2d));
            Location at = core.clone().add(Math.cos(angle) * radius * 0.72d, 0d,
                    Math.sin(angle) * radius * 0.72d);
            world.spawnParticle(Particle.ASH, at, 1, 0d, 0d, 0d, 0.004d);
        }
    }

    /**
     * **③ 天降碎屑**：大地被抛起又砸回去的岩屑柱。
     * 每根柱的高度 = {@code 起始高度 − 下落进度}，下落进度由 {@code tick} 驱动 ⇒
     * <b>每刻整片碎屑都在变低</b>；柱的方位角也随 tick 缓慢旋转 ⇒ 落点在漂移。
     *
     * @param tick   Bukkit 当前刻（驱动下落与旋转）
     * @param radius 碎屑盘半径
     * @param count  柱数（10~16 合适）
     */
    public static void debrisFall(World world, Location center, int tick, double radius, int count) {
        if (world == null || center == null || count <= 0) {
            return;
        }
        double topY = 5.2d;
        double fallSpan = 4.4d;
        for (int i = 0; i < count; i++) {
            // 方位角：黄金角分布 + 每刻整体缓转 ⇒ 每刻都是新的一组落点
            double angle = i * 2.399963d + tick * 0.13d;
            double r = (0.25d + ((i * i * 7) % 13) / 13d * 0.75d) * radius;
            double progress = ((tick * 0.42d) + (i * 0.377d)) % 1.0d;
            double y = topY - progress * fallSpan;
            Location at = center.clone().add(Math.cos(angle) * r, y, Math.sin(angle) * r);
            // 柱体：碎屑本体（烟）+ 前缘（火星）
            world.spawnParticle(Particle.LARGE_SMOKE, at, 1, 0.06d, 0.1d, 0.06d, 0.01d);
            if (i % 2 == 0) {
                world.spawnParticle(Particle.ELECTRIC_SPARK, at.clone().add(0d, -0.22d, 0d),
                        1, 0d, 0d, 0d, 0.02d);
            }
            // 已落地者：砸起一小蓬尘
            if (progress > 0.92d) {
                world.spawnParticle(Particle.DUST, at.clone().add(0d, -(y - 0.15d), 0d),
                        2, 0.18d, 0.04d, 0.18d, 0d, DEEP_CHARCOAL);
            }
        }
    }

    /**
     * **④ 螺旋尘柱**：绕中心旋转上升的双螺旋（两条相位差 π 的链）。
     * 角度 = {@code tick * ω + y × 每格扭角 + 链相位} ⇒ <b>每刻整根螺旋都在转</b>。
     *
     * @param tick   驱动旋转
     * @param height 柱高（1.8~3.2 合适）
     */
    public static void spiralColumns(World world, Location center, int tick, double height) {
        if (world == null || center == null || height <= 0d) {
            return;
        }
        double twistPerBlock = 1.05d;
        double rotation = tick * 0.32d;
        int steps = (int) Math.max(6, height * 4d);
        for (int strand = 0; strand < 2; strand++) {
            double strandPhase = strand * Math.PI;
            for (int i = 0; i <= steps; i++) {
                double y = height * i / steps;
                double angle = rotation + y * twistPerBlock + strandPhase;
                double r = 0.55d + Math.sin(y * 1.6d + strandPhase) * 0.12d;
                Location at = center.clone().add(Math.cos(angle) * r, y, Math.sin(angle) * r);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                        strand == 0 ? ASH_GRAY : EMBER_RED);
                if (i == steps) {
                    world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0.01d);
                }
            }
        }
    }

    /**
     * **⑤ 行进尘墙**：沿 {@code from → to} 推进的一面弧形尘墙（冲刺拖尾）。
     * 墙的截面是竖直弧线（顶点高度随行进正弦起伏），且每一步带一个随 {@code phase} 旋转的
     * 横向偏移 ⇒ <b>拖尾是"翻滚着"向前走的</b>，不是一串静止的烟。
     */
    public static void dustWave(World world, Location from, Location to, double phase) {
        if (world == null || from == null || to == null || !from.getWorld().equals(to.getWorld())) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 0.2d) {
            return;
        }
        Vector dir = delta.clone().normalize();
        Vector side = perpendicularHorizontal(dir);
        int steps = Math.max(4, (int) (length * 4d));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            Location base = from.clone().add(dir.clone().multiply(length * t));
            double bulge = Math.sin(t * Math.PI) * 1.15d;
            double roll = Math.sin(phase + t * 3.5d) * 0.3d;
            for (int k = 0; k <= 3; k++) {
                double y = bulge * k / 3d;
                Location at = base.clone().add(side.clone().multiply(roll * (1d - k / 3d)))
                        .add(0d, y, 0d);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                        k == 3 ? EMBER_RED : DEEP_CHARCOAL);
            }
            if (i % 2 == 0) {
                world.spawnParticle(Particle.CRIT, base.clone().add(0d, bulge * 0.5d, 0d),
                        2, 0.1d, 0.1d, 0.1d, 0.04d);
            }
        }
    }

    /**
     * **⑥ 晶格骨架**：一个绕 Y 轴自转、缓慢"呼吸"（半径 ±7%）的八面体线框。
     * 顶 / 底 / 四个赤道顶点用 {@code END_ROD}，棱线铺晶紫尘 —— 强结晶的"核心"。
     * 每刻旋转角前进 ⇒ <b>骨架永远在转</b>，同一位置不重复出粒。
     */
    public static void crystalLattice(World world, Location center, int tick, double radius) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        double breath = radius * (0.93d + 0.07d * Math.sin(tick * 0.11d));
        double yaw = tick * 0.09d;
        // 八面体 6 顶点（top/bottom/四赤道），赤道四点绕 Y 旋转
        Vector top = new Vector(0d, breath, 0d);
        Vector bottom = new Vector(0d, -breath, 0d);
        Vector[] equator = new Vector[4];
        for (int i = 0; i < 4; i++) {
            double a = yaw + i * (Math.PI / 2d);
            equator[i] = new Vector(Math.cos(a) * breath, 0d, Math.sin(a) * breath);
        }
        Location mid = center.clone().add(0d, 1.6d, 0d);
        // 顶点亮星
        world.spawnParticle(Particle.END_ROD, mid.clone().add(top), 1, 0d, 0d, 0d, 0.008d);
        world.spawnParticle(Particle.END_ROD, mid.clone().add(bottom), 1, 0d, 0d, 0d, 0.008d);
        for (Vector v : equator) {
            world.spawnParticle(Particle.END_ROD, mid.clone().add(v), 1, 0d, 0d, 0d, 0.008d);
        }
        // 棱线：top→四赤道、bottom→四赤道、赤道方环
        for (int i = 0; i < 4; i++) {
            edge(world, mid, top, equator[i]);
            edge(world, mid, bottom, equator[i]);
            edge(world, mid, equator[i], equator[(i + 1) % 4]);
        }
        // 呼吸到最大时：顶点一闪
        if (Math.sin(tick * 0.11d) > 0.985d) {
            world.spawnParticle(Particle.FLASH, mid.clone().add(top), 1, 0d, 0d, 0d, 0d, FLASH_RED);
        }
    }

    // ══════════════════ 组合时刻（按技能细节逐个编排） ══════════════════

    /**
     * **震颤本体**（{@code TrembleTremor} 的每一次结算）：
     * 一圈小号冲击环（会由调用方逐刻放大）+ 地面爆点 + 碎屑一小把 + 疾风。
     */
    public static void tremorBurst(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        int tick = nowTick();
        seismicRing(world, center, 1.1d, tick * 0.4d);
        world.spawnParticle(Particle.EXPLOSION, center.clone().add(0d, 0.25d, 0d), 1);
        world.spawnParticle(Particle.DUST, center.clone().add(0d, 0.3d, 0d),
                6, 0.5d, 0.12d, 0.5d, 0d, EMBER_TO_ASH);
        world.spawnParticle(Particle.SMALL_GUST, center.clone().add(0d, 0.3d, 0d),
                2, 0.4d, 0.05d, 0.4d, 0.02d);
    }

    /** 震颤伤害范围圈的留存刻数（2026-11-15 需求：0.3 秒 = 6 刻）。 */
    public static final int TREMOR_MARK_TICKS = 6;

    /**
     * **⑦ 震颤伤害范围圈 · 曜黑界环**（2026-11-15 需求）：
     * 只在震颤结算的瞬间出现、留存 {@value #TREMOR_MARK_TICKS} 刻（0.3 秒）的黑色伤害边界。
     *
     * <h2>四层同时运动 —— 动感全部来自"形状在演化"，不在原地堆密度</h2>
     * <ol>
     *   <li><b>边界双环</b>：主环钉死在 {@code radius}（伤害边界一寸不让 —— 与判定逐字一致），
     *       近纯黑与板岩灰双色交错出"双描边"；内衬环在 {@code radius − 0.3} 随 sin 呼吸 ——
     *       <b>边界是死的，衬线是活的</b>；</li>
     *   <li><b>旋转刻度盘</b>：12 道黑色径向短划，每刻转 ~35° ⇒ 0.3 秒内表盘转过大半圈，
     *       像一台被拧起来的地震仪；</li>
     *   <li><b>上升黑栅</b>：沿边界一圈黑烟（LARGE_SMOKE）逐刻长高到 ~1.4 格，
     *       后半程在栅顶溅 SQUID_INK —— 一圈"黑栅栏"从地里立起来；</li>
     *   <li><b>外推波前</b>：一条"黑出生、灰燃尽"的过渡尘环（DUST_COLOR_TRANSITION）
     *       从 0.9 格线性外推，<b>最后一刻恰好撞上主环</b> —— 像给边界点火。</li>
     * </ol>
     * 收尾一瞬（最后一帧）：中心一记曜黑 FLASH（虚空一眨眼）+ 边界一圈墨汁飞溅 +
     * 把主环加描一遍极黑 —— 全部粒子随后自然过期，正好 0.3 秒。
     *
     * <h2>生命周期（★ 只在震颤发动时出现）</h2>
     * 第 0 帧<b>同步立即</b>画（震颤落地的同一刻就能看见边界），第 1..5 帧由
     * <b>自取消</b>的 {@link BukkitRunnable} 逐刻推进（离线 / 插件未启用时退化为只画第 0 帧）。
     * 由 {@link TrembleTremor#tremble} 的唯一结算入口调用 ⇒ 主武器 / 地震 / 撞墙三种来源全部生效。
     *
     * @param radius 伤害半径（传 {@link TrembleTremor#RADIUS}，视觉边界与判定逐字一致）
     */
    public static void tremorRangeMark(World world, Location center, double radius) {
        if (world == null || center == null || radius <= 0d) {
            return;
        }
        tremorRangeFrame(world, center, radius, 0);
        try {
            ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
            if (plugin == null) {
                return; // 离线（单测）/ 插件未启用：只留第 0 帧静态圈
            }
            final int[] frame = {1};
            new BukkitRunnable() {
                @Override
                public void run() {
                    tremorRangeFrame(world, center, radius, frame[0]);
                    if (++frame[0] >= TREMOR_MARK_TICKS) {
                        cancel();
                    }
                }
            }.runTaskTimer(plugin, 1L, 1L);
        } catch (RuntimeException ignored) {
            // 插件停机途中：第 0 帧已画过，不再追帧（表现层失败不该影响结算）
        }
    }

    /** 范围圈的单帧：{@code frame ∈ [0, TREMOR_MARK_TICKS)}，四层几何随 frame 演化。 */
    private static void tremorRangeFrame(World world, Location center, double radius, int frame) {
        double progress = (frame + 1d) / TREMOR_MARK_TICKS;
        Location ground = center.clone().add(0d, 0.15d, 0d);

        // ① 边界双环：主环 = 伤害半径（判定与视觉逐字一致），双色黑交错 ⇒ 双描边
        int points = Math.max(22, (int) (radius * 9d));
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2d * i / points;
            Location at = ground.clone().add(Math.cos(a) * radius, 0d, Math.sin(a) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                    i % 2 == 0 ? VOID_BLACK : INK_SLATE);
        }
        // 内衬环：radius − 0.3，随刻呼吸（活的衬线），隔一点出粒 ⇒ 稀疏不抢主环
        double innerBreath = 0.3d + 0.06d * Math.sin(frame * 1.9d);
        for (int i = 0; i < points; i += 2) {
            double a = Math.PI * 2d * i / points + frame * 0.31d;
            double r = radius - innerBreath;
            Location at = ground.clone().add(Math.cos(a) * r, 0d, Math.sin(a) * r);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, INK_SLATE);
        }

        // ② 旋转刻度盘：12 道径向短划，每刻 +0.62 rad（~35°）⇒ 0.3 秒转过大半圈
        int marks = 12;
        double dial = frame * 0.62d;
        for (int m = 0; m < marks; m++) {
            double a = dial + m * (Math.PI * 2d / marks);
            Vector dir = new Vector(Math.cos(a), 0d, Math.sin(a));
            for (int k = 0; k <= 2; k++) {
                Location at = ground.clone().add(dir.clone().multiply(radius + 0.1d + k * 0.22d));
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, VOID_BLACK);
            }
        }

        // ③ 上升黑栅：沿边界一圈黑烟逐刻长高（0.25 → ~1.4 格）；后半程栅顶溅墨
        double cageHeight = 0.25d + progress * 1.15d;
        int cage = 14;
        for (int i = 0; i < cage; i++) {
            double a = Math.PI * 2d * i / cage + frame * 0.18d;
            Location at = ground.clone().add(Math.cos(a) * radius, cageHeight, Math.sin(a) * radius);
            world.spawnParticle(Particle.LARGE_SMOKE, at, 1, 0.04d, 0.06d, 0.04d, 0.015d);
            if (frame >= TREMOR_MARK_TICKS / 2 && i % 3 == 0) {
                world.spawnParticle(Particle.SQUID_INK, at, 1, 0.05d, 0.02d, 0.05d, 0.006d);
            }
        }

        // ④ 外推波前：黑→灰燃尽的过渡尘环，0.9 → radius 线性外推，最后一刻撞上主环
        double wave = 0.9d + progress * (radius - 0.9d);
        int wavePoints = Math.max(16, (int) (radius * 8d));
        for (int i = 0; i < wavePoints; i++) {
            double a = Math.PI * 2d * i / wavePoints - frame * 0.4d;
            Location at = ground.clone().add(Math.cos(a) * wave, 0.1d, Math.sin(a) * wave);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, at, 1, 0d, 0d, 0d, 0d, VOID_FADE);
            } else {
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, VOID_BLACK);
            }
            if (i % 5 == 0) {
                world.spawnParticle(Particle.ASH, at.clone().add(0d, 0.25d, 0d),
                        1, 0d, 0d, 0d, 0.004d);
            }
        }

        // 收尾：虚空一眨眼 + 边界溅墨 + 主环最后加描一遍极黑
        if (frame == TREMOR_MARK_TICKS - 1) {
            world.spawnParticle(Particle.FLASH, center.clone().add(0d, 0.7d, 0d), 1,
                    0d, 0d, 0d, 0d, FLASH_VOID);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * 2d * i / 8d;
                Location at = ground.clone().add(Math.cos(a) * radius, 0.35d, Math.sin(a) * radius);
                world.spawnParticle(Particle.SQUID_INK, at, 2, 0.12d, 0.05d, 0.12d, 0.01d);
            }
            for (int i = 0; i < points; i++) {
                double a = Math.PI * 2d * i / points;
                Location at = ground.clone().add(Math.cos(a) * radius, 0d, Math.sin(a) * radius);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, VOID_BLACK);
            }
        }
    }

    /** 主武器空挥：一道短的影尘弧（从手前扫过）。 */
    public static void swingCrescent(World world, Location from, Vector facing) {
        if (world == null || from == null || facing == null) {
            return;
        }
        Vector flat = new Vector(facing.getX(), 0d, facing.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            flat = new Vector(1d, 0d, 0d);
        }
        flat.normalize();
        Vector side = perpendicularHorizontal(flat);
        Location hand = from.clone().add(flat.clone().multiply(0.4d)).add(0d, 1.0d, 0d);
        for (int i = 0; i <= 7; i++) {
            double k = i / 7d - 0.5d;
            Location at = hand.clone().add(side.clone().multiply(k * 1.7d))
                    .add(0d, -Math.abs(k) * 0.35d, 0d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, ASH_GRAY);
        }
        world.spawnParticle(Particle.SWEEP_ATTACK, hand, 1, 0.1d, 0.05d, 0.1d, 0d);
    }

    /** 主武器命中：横穿目标身体的一道影尘弧 + 一点白热闪。 */
    public static void impactSlash(World world, Location at, Vector facing) {
        if (world == null || at == null) {
            return;
        }
        Vector flat = facing == null ? new Vector(1d, 0d, 0d) : facing.clone().setY(0d);
        if (flat.lengthSquared() < 1.0E-6d) {
            flat = new Vector(1d, 0d, 0d);
        }
        flat.normalize();
        Vector side = perpendicularHorizontal(flat);
        Location body = at.clone().add(0d, 0.8d, 0d);
        for (int i = 0; i <= 8; i++) {
            double k = i / 8d - 0.5d;
            Location p = body.clone().add(side.clone().multiply(k * 2.1d))
                    .add(flat.clone().multiply(-Math.abs(k) * 0.4d));
            world.spawnParticle(Particle.DUST, p, 1, 0d, 0d, 0d, 0d,
                    Math.abs(k) > 0.3d ? DEEP_CHARCOAL : WHITE_HOT);
        }
        world.spawnParticle(Particle.CRIT, body, 5, 0.2d, 0.25d, 0.2d, 0.06d);
        world.spawnParticle(Particle.FLASH, body, 1, 0d, 0d, 0d, 0d, FLASH_WHITE);
    }

    /**
     * 引导（哭嚎 / 强结晶共用）：**呼吸式塌缩** ——
     * 半径随 {@code sin(tick × 0.28)} 一收一放，像大地在吸气和呼气。
     */
    public static void channelBreath(World world, Location center, int tick, double baseRadius) {
        if (world == null || center == null) {
            return;
        }
        double radius = baseRadius * (0.68d + 0.32d * Math.sin(tick * 0.28d));
        convergeShell(world, center, radius, tick * 0.38d);
        if (tick % 4 == 0) {
            world.spawnParticle(Particle.SOUL, center.clone().add(0d, 1.3d, 0d),
                    2, radius * 0.3d, 0.2d, radius * 0.3d, 0.006d);
        }
    }

    /**
     * 哭嚎锥在「前向距离 {@code distance}」处的半宽。
     * <p><b>视觉与判定共用</b>：{@link #howlCone} 画截面用这个公式，技能判"是否在锥内"也用它
     * （否则会出现"看着在声波里却不吃缓慢 3"）。
     */
    public static double howlConeHalfWidth(double distance) {
        return 0.5d + Math.max(0d, distance) * 0.24d;
    }

    /**
     * 某点是否落在哭嚎的**定向锥**内（与 {@link #howlCone} 同一几何）。
     *
     * <p>只判水平锥 + 高度容差：视觉锥的纵向厚度在近距离只有 ±0.6 格，而站立的敌人脚底
     * 天然比嘴部低 1.1 格，若照搬视觉厚度会把贴脸敌人误判成"锥外"。
     *
     * @param mouth             施动者脚下位置（与 {@link #howlCone} 的 {@code mouth} 同口径）
     * @param facing            朝向（Y 会被忽略）
     * @param point             待判定的位置（通常取敌人脚下）
     * @param range             锥长
     * @param verticalTolerance 高度容差（格）
     */
    public static boolean inHowlCone(Location mouth, Vector facing, Location point,
                                     double range, double verticalTolerance) {
        if (mouth == null || facing == null || point == null) {
            return false;
        }
        World mouthWorld = mouth.getWorld();
        World pointWorld = point.getWorld();
        if (mouthWorld != null && pointWorld != null && !mouthWorld.equals(pointWorld)) {
            return false;
        }
        Vector dir = facing.clone().setY(0d);
        if (dir.lengthSquared() < 1.0E-6d) {
            dir = new Vector(1d, 0d, 0d);
        }
        dir.normalize();
        double dx = point.getX() - mouth.getX();
        double dz = point.getZ() - mouth.getZ();
        double forward = dx * dir.getX() + dz * dir.getZ();
        if (forward < 0d || forward > range) {
            return false;
        }
        double perp = Math.hypot(dx - dir.getX() * forward, dz - dir.getZ() * forward);
        if (perp > howlConeHalfWidth(forward)) {
            return false;
        }
        return Math.abs(point.getY() - mouth.getY()) <= verticalTolerance;
    }

    /**
     * **哭嚎的定向波前**：朝 {@code facing} 张开的锥形声波，
     * 截面半径随距离增大、每个截面还带自转（corkscrew）⇒ 波是<b>拧着</b>向前推的。
     */
    public static void howlCone(World world, Location mouth, Vector facing, int tick, double range) {
        if (world == null || mouth == null || facing == null) {
            return;
        }
        Vector dir = facing.clone().setY(0d);
        if (dir.lengthSquared() < 1.0E-6d) {
            dir = new Vector(1d, 0d, 0d);
        }
        dir.normalize();
        Location from = mouth.clone().add(0d, 1.1d, 0d);
        int sections = 5;
        for (int s = 1; s <= sections; s++) {
            double d = range * s / sections;
            double r = howlConeHalfWidth(d);
            double spin = tick * 0.55d + d * 0.4d;
            int pts = 5 + s * 2;
            for (int i = 0; i < pts; i++) {
                double a = spin + (Math.PI * 2d * i / pts);
                Location on = from.clone().add(dir.clone().multiply(d))
                        .add(perpendicularHorizontal(dir).clone().multiply(Math.cos(a) * r))
                        .add(0d, Math.sin(a) * r * 0.6d, 0d);
                world.spawnParticle(Particle.DUST, on, 1, 0d, 0d, 0d, 0d, SOUL_CYAN);
            }
        }
        // 声压环：三个沿方向垂直的扁环，间距随 tick 前移 ⇒ 波前在推进
        double push = (tick % 6d) / 6d;
        for (int ring = 0; ring < 3; ring++) {
            double d = (ring + push) * (range / 3.4d);
            Location ringCenter = from.clone().add(dir.clone().multiply(d));
            int pts = 9;
            for (int i = 0; i < pts; i++) {
                double a = Math.PI * 2d * i / pts + tick * 0.2d;
                Location on = ringCenter.clone()
                        .add(perpendicularHorizontal(dir).clone().multiply(Math.cos(a) * 0.8d))
                        .add(0d, Math.sin(a) * 0.5d + 0.2d, 0d);
                world.spawnParticle(Particle.SOUL, on, 1, 0d, 0d, 0d, 0.01d);
            }
        }
    }

    /** 哭嚎每跳的地面脉冲：一圈从脚下向外跑的幽响环（半径由调用方随跳数递增）。 */
    public static void howlRingPulse(World world, Location center, int tick, double radius) {
        if (world == null || center == null) {
            return;
        }
        Location ground = center.clone().add(0d, 0.15d, 0d);
        int points = Math.max(16, (int) (radius * 5d));
        for (int i = 0; i < points; i++) {
            double a = tick * 0.5d + (Math.PI * 2d * i / points);
            Location at = ground.clone().add(Math.cos(a) * radius, 0d, Math.sin(a) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, SOUL_CYAN);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.SCULK_SOUL, at.clone().add(0d, 0.25d, 0d),
                        1, 0d, 0d, 0d, 0.008d);
            }
        }
    }

    /** 友军共鸣（哭嚎给增益的瞬间）：头顶三颗绕转的幽响尘。 */
    public static void allyResonance(World world, Location at, int tick) {
        if (world == null || at == null) {
            return;
        }
        Location head = at.clone().add(0d, 2.1d, 0d);
        for (int i = 0; i < 3; i++) {
            double a = tick * 0.6d + i * (Math.PI * 2d / 3d);
            Location on = head.clone().add(Math.cos(a) * 0.45d, 0d, Math.sin(a) * 0.45d);
            world.spawnParticle(Particle.DUST, on, 1, 0d, 0d, 0d, 0d, SOUL_CYAN);
        }
    }

    /** 哭嚎收尾：三层塌缩壳 + 白热闪 + 最后一个大号地面环。 */
    public static void howlFinale(World world, Location center, double radius) {
        if (world == null || center == null) {
            return;
        }
        int tick = nowTick();
        for (double scale : new double[]{1.0d, 0.66d, 0.36d}) {
            convergeShell(world, center, radius * scale, tick * 0.6d + scale);
        }
        world.spawnParticle(Particle.FLASH, center.clone().add(0d, 1.2d, 0d), 1,
                0d, 0d, 0d, 0d, FLASH_WHITE);
        seismicRing(world, center, radius, tick * 0.4d);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, center.clone().add(0d, 0.5d, 0d), 1);
    }

    /** 猛冲刺尾：一截翻滚的尘墙 + 落地火花。 */
    public static void chargeTrail(World world, Location from, Location to, int tick) {
        dustWave(world, from, to, tick * 0.55d);
        if (tick % 3 == 0) {
            world.spawnParticle(Particle.ELECTRIC_SPARK, to.clone().add(0d, 0.15d, 0d),
                    2, 0.3d, 0.05d, 0.3d, 0.04d);
        }
    }

    /**
     * 猛冲撞击（以目标为心的重击）：
     * 地火色定向扇（击退方向）+ 地面裂纹 + 天降碎屑 + 白热内环 + 疾风。
     */
    public static void impactSlam(World world, Location center, Vector direction) {
        if (world == null || center == null) {
            return;
        }
        int tick = nowTick();
        // ① 定向扇：击退方向 ±60° 的地火尘弧
        Vector flat = direction == null ? new Vector(1d, 0d, 0d) : direction.clone().setY(0d);
        if (flat.lengthSquared() < 1.0E-6d) {
            flat = new Vector(1d, 0d, 0d);
        }
        flat.normalize();
        Location core = center.clone().add(0d, 0.5d, 0d);
        for (int i = 0; i <= 10; i++) {
            double spread = (i / 10d - 0.5d) * (Math.PI / 1.5d);
            double d = 1.2d + Math.cos(spread) * 1.6d;
            Vector v = rotateY(flat, spread).multiply(d);
            Location at = core.clone().add(v).add(0d, Math.abs(spread) * 0.5d, 0d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, EMBER_RED);
        }
        // ② 地面裂纹：4 条从中心放射的白色细裂
        fractureLines(world, center, tick, 4);
        // ③ 天降碎屑 + 白热内环 + 疾风
        debrisFall(world, center, tick, 2.4d, 10);
        seismicRing(world, center, 1.6d, tick * 0.4d);
        world.spawnParticle(Particle.DUST, core, 4, 0.35d, 0.2d, 0.35d, 0d, WHITE_HOT);
        world.spawnParticle(Particle.GUST, center.clone().add(0d, 0.4d, 0d), 1, 0d, 0.05d, 0d, 0d);
        world.spawnParticle(Particle.FLASH, core, 1, 0d, 0d, 0d, 0d, FLASH_RED);
    }

    /** 破甲定身落地：脚下收拢一圈深影（像被地面咬住）。 */
    public static void rootGrip(World world, Location feet) {
        if (world == null || feet == null) {
            return;
        }
        int tick = nowTick();
        convergeShell(world, feet.clone().add(0d, -0.7d, 0d), 0.9d, tick * 0.7d);
        world.spawnParticle(Particle.SQUID_INK, feet.clone().add(0d, 0.15d, 0d),
                3, 0.25d, 0.05d, 0.25d, 0.01d);
    }

    /** 强结晶引导：双螺旋尘柱 + 从脚下向外跑的多层扩散环（引导的"正在充能"）。 */
    public static void crystalChannelWave(World world, Location center, int tick, double progress) {
        if (world == null || center == null) {
            return;
        }
        spiralColumns(world, center, tick, 1.6d + progress * 1.4d);
        // 扩散环：半径 = 已引导进度 × 目标半径，环身随刻外推
        double waveRadius = 0.8d + progress * 3.2d;
        seismicRing(world, center, waveRadius, tick * 0.45d);
        if (tick % 5 == 0) {
            world.spawnParticle(Particle.DUST, center.clone().add(0d, 1.8d, 0d),
                    1, 0d, 0d, 0d, 0d, AMETHYST);
        }
    }

    /** 强结晶激活瞬间：向心塌缩 + 晶紫爆发 + 螺旋柱kick + 疾风。 */
    public static void crystalActivate(World world, Location center) {
        if (world == null || center == null) {
            return;
        }
        int tick = nowTick();
        for (double scale : new double[]{1.0d, 0.65d, 0.35d}) {
            convergeShell(world, center, 2.4d * scale, tick * 0.5d + scale);
        }
        world.spawnParticle(Particle.FLASH, center.clone().add(0d, 1.4d, 0d), 1,
                0d, 0d, 0d, 0d, FLASH_RED);
        world.spawnParticle(Particle.DUST, center.clone().add(0d, 1.2d, 0d),
                10, 0.8d, 0.5d, 0.8d, 0d, AMETHYST_TO_CYAN);
        spiralColumns(world, center, tick, 2.8d);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, center.clone().add(0d, 0.8d, 0d), 1);
    }

    /**
     * 强结晶场内：旋转的晶格核心（头顶小八面体）+ 满场漂浮的影尘 / 晶紫浮尘。
     * 浮尘的位置 = (角度(tick), 半径(黄金散布 + 慢漂), 高度(循环上升)) ——
     * <b>每刻每一颗浮尘都在动</b>，绝不原地叠粒。
     */
    public static void fieldMotes(World world, Location center, int tick, double radius) {
        if (world == null || center == null) {
            return;
        }
        // ① 核心晶格：头顶一个小号八面体（自转 + 呼吸）
        crystalLattice(world, center.clone().add(0d, 1.0d, 0d), tick, 0.85d);
        // ② 满场浮尘：角度 / 半径 / 高度三者都是 tick 的函数
        int motes = 22;
        for (int j = 0; j < motes; j++) {
            double angle = j * 2.399963d + tick * 0.055d;
            double r = Math.sqrt(((j * 0.6180339887d + tick * 0.012d) % 1.0d)) * radius;
            double y = 0.25d + (((j * 0.377d + tick * 0.042d) % 1.0d)) * 2.6d;
            Location at = center.clone().add(Math.cos(angle) * r, y, Math.sin(angle) * r);
            Particle p = j % 5 == 0 ? Particle.SCULK_SOUL
                    : j % 3 == 0 ? Particle.ASH : Particle.SOUL;
            world.spawnParticle(p, at, 1, 0d, 0d, 0d, 0.006d);
            if (j % 6 == 0) {
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, AMETHYST);
            }
        }
        // ③ 场缘一圈稀疏的旋转刻度（每 5 刻转一格，像表盘）
        int marks = 12;
        double markAngle = (tick / 5d) * (Math.PI * 2d / marks);
        for (int m = 0; m < marks; m++) {
            double a = markAngle + m * (Math.PI * 2d / marks);
            Location at = center.clone().add(Math.cos(a) * radius, 0.2d, Math.sin(a) * radius);
            world.spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0.004d);
        }
    }

    /** 强结晶消散：满场碎屑回落 + 晶紫向心收拢 + 最后一圈环。 */
    public static void fieldCollapse(World world, Location center, double radius) {
        if (world == null || center == null) {
            return;
        }
        int tick = nowTick();
        debrisFall(world, center, tick, radius * 0.75d, 14);
        for (double scale : new double[]{1.0d, 0.7d, 0.4d}) {
            convergeShell(world, center.clone().add(0d, 0.8d, 0d), radius * 0.4d * scale,
                    tick * 0.5d + scale);
        }
        world.spawnParticle(Particle.DUST, center.clone().add(0d, 1.0d, 0d),
                8, radius * 0.25d, 0.5d, radius * 0.25d, 0d, AMETHYST_TO_CYAN);
        seismicRing(world, center, radius * 0.5d, tick * 0.4d);
    }

    /**
     * 被动「地震」的脚步印记：在脚步落点画一个<b>正在扩张</b>的六边形裂纹
     * （半径由调用方传入递增值 ⇒ 每一步留下的印都在长大半拍后消散）。
     */
    public static void quakeFootprint(World world, Location at, double phase, double radius) {
        if (world == null || at == null) {
            return;
        }
        Location ground = at.clone().add(0d, 0.1d, 0d);
        for (int i = 0; i < 6; i++) {
            double a = phase + i * (Math.PI / 3d);
            Location on = ground.clone().add(Math.cos(a) * radius, 0d, Math.sin(a) * radius);
            world.spawnParticle(Particle.DUST, on, 1, 0d, 0d, 0d, 0d, ASH_GRAY);
        }
        world.spawnParticle(Particle.CRIT, ground, 2, 0.12d, 0.04d, 0.12d, 0.03d);
    }

    // ══════════════════ 地面裂纹（撞击的"碎地"细节） ══════════════════

    /**
     * 从 {@code center} 放射的 {@code count} 条地面裂纹（白色细线 + 影尘）。
     * 角度由 {@code seed} 派生 ⇒ 同一次撞击内每条角度不同，且每次调用都换一组。
     */
    public static void fractureLines(World world, Location center, int seed, int count) {
        if (world == null || center == null || count <= 0) {
            return;
        }
        Location ground = center.clone().add(0d, 0.08d, 0d);
        for (int f = 0; f < count; f++) {
            double base = hashAngle(seed, f);
            double len = 1.2d + hash01(seed, f * 31 + 7) * 1.1d;
            Vector dir = new Vector(Math.cos(base), 0d, Math.sin(base));
            Vector side = perpendicularHorizontal(dir);
            int pts = 5;
            for (int i = 0; i < pts; i++) {
                double t = (i + 1) / (double) pts;
                double wobble = (hash01(seed, f * 13 + i) - 0.5d) * 0.35d * t;
                Location at = ground.clone()
                        .add(dir.clone().multiply(len * t))
                        .add(side.clone().multiply(wobble));
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                        i < 2 ? WHITE_HOT : ASH_GRAY);
            }
        }
    }

    // ───────── 内部工具 ─────────

    /** 画一条从 a 到 b 的晶紫棱线（4 粒）。 */
    private static void edge(World world, Location mid, Vector a, Vector b) {
        for (int i = 1; i <= 4; i++) {
            double t = i / 4d;
            Vector v = a.clone().multiply(1d - t).add(b.clone().multiply(t));
            world.spawnParticle(Particle.DUST, mid.clone().add(v), 1, 0d, 0d, 0d, 0d, AMETHYST);
        }
    }

    /** 水平垂直向量（y = 0 平面上与 dir 垂直的单位向量）。 */
    private static Vector perpendicularHorizontal(Vector dir) {
        return new Vector(-dir.getZ(), 0d, dir.getX()).normalize();
    }

    /** 把水平向量绕 Y 轴转 {@code radians}。 */
    private static Vector rotateY(Vector v, double radians) {
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return new Vector(v.getX() * cos - v.getZ() * sin, v.getY(), v.getX() * sin + v.getZ() * cos);
    }

    /** 由 seed + index 派生一个稳定伪随机角度（不依赖全局随机 ⇒ 可测试）。 */
    private static double hashAngle(int seed, int index) {
        double h = Math.sin((seed * 127 + index * 311) * 0.0174533d) * 43758.5453d;
        return (h - Math.floor(h)) * Math.PI * 2d;
    }

    /** 由 seed + index 派生一个稳定伪随机 [0,1)。 */
    private static double hash01(int seed, int index) {
        double h = Math.sin((seed * 269 + index * 183) * 0.0174533d) * 43758.5453d;
        return h - Math.floor(h);
    }

    /** 当前刻（无服务器上下文时回 0，仅供相位用）。 */
    private static int nowTick() {
        try {
            return org.bukkit.Bukkit.getCurrentTick();
        } catch (Throwable ignored) {
            return 0;
        }
    }
}
