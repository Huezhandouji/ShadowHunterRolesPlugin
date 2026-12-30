package com.shadowHunterRolesPlugin.roleComponent.builtin.damagenumber;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 一条伤害 / 恢复数字的**独立渲染体** —— 每个落点 1 个 {@link TextDisplay}，承载**整行**文本。
 * 当前用法 = 一个伤害只挂 **1 个落点**（受击方靠近攻击源的一侧）；接口仍支持多落点同步。
 *
 * <h2>为什么自己写，而不是用 {@code TextUtil}</h2>
 * {@code TextUtil} 是"台词"用的通用工具箱：逐字一实体、观感由 {@code Style} 表固定
 * （出现 8 刻、消失 15 刻）、受 {@code MAX_CHARS} 与 {@code Pool.MAX_SEGMENTS=5} 限制。
 * 伤害数字要的是完全相反的东西：
 * <ul>
 *   <li><b>快</b>：弹出 2 刻（0.1 秒）到位，整条 15 刻（0.75 秒）结束；</li>
 *   <li><b>狠</b>：从 0.5 倍冲到 1.18 倍再回弹 1.0（过冲），配合阴影 + 穿透显示；</li>
 *   <li><b>省实体</b>：整行 1 个实体（台词是逐字 1 个，4 字就 4 个）⇒ 同样的实体预算能显示 4~6 倍条数；</li>
 *   <li><b>必须挪到体外</b>：放在躯体中心会被护甲层挡住（展示实体没有提高渲染层的公开能力）
 *       ⇒ 落点由组件算在受击方**靠近攻击源的一侧**，见 {@code DamageNumberComponent#damageAnchor}；</li>
 *   <li><b>不受工具箱上限约束</b>：不吃 {@code MAX_CHARS} / {@code Pool} 名额，条数由组件自己管。</li>
 * </ul>
 *
 * <h2>时间线（纯函数 {@link #frameAt(int, int)}，逐刻由组件调 {@link #advance()} 应用）</h2>
 * <pre>
 *   age 0       生成：缩到 0.50 倍、透明度 0（玩家看不到"凭空出现一格"）
 *   age 1       显形：透明度拉满，缩放目标 1.18 倍（客户端插值 2 刻）
 *   age 3       回弹：缩放目标 1.00 倍（插值 2 刻）
 *   age 5..     停留（可读窗口 holdTicks，伤害默认 6 刻）
 *   age ..      消失：3 刻内放大到 1.22 倍并压透明度，最后一刻直接移除（不留半透明残影）
 * </pre>
 * 插值用客户端 {@code interpolationDuration}：服务端只改"目标值"，帧间平滑由客户端补
 * ⇒ 每刻一个数据包，观感仍然顺。
 */
public final class DamageNumberRender {

    /** 弹出刻数（从起始倍数冲到过冲倍数）。 */
    public static final int IN_TICKS = 2;
    /** 回弹刻数（过冲倍数回到 1.0）。 */
    public static final int SETTLE_TICKS = 2;
    /** 生成瞬间的起始倍数（小 → 有"蹦出来"的体积感）。 */
    public static final float IN_START = 0.50f;
    /** 过冲倍数（> 1 ⇒ 先大一点再回弹，比线性放大更"脆"）。 */
    public static final float IN_OVERSHOOT = 1.18f;
    /** 消失阶段额外放大的比例（"被打散"而不是慢慢淡成糊）。 */
    public static final float OUT_GROW = 0.22f;
    /** 消失刻数。 */
    public static final int OUT_TICKS = 3;
    /** 视距倍率（展示实体的相对倍率；越大越远可见，8 = 工具箱同值）。 */
    private static final float VIEW_RANGE = 8f;

    /**
     * 某一刻的**目标状态**（纯数据；不碰 Bukkit ⇒ 可离线穷举时间线）。
     *
     * @param scale       缩放倍数（相对基准字号；{@code <= 0} 表示"本刻不改"）
     * @param opacity     文本透明度 0..255
     * @param interpTicks 客户端插值刻数（0 = 立刻到位）
     * @param alive       {@code false} ⇒ 本刻结束、移除实体
     */
    public record Frame(float scale, int opacity, int interpTicks, boolean alive) {
    }

    private final java.util.List<TextDisplay> displays;
    private final float baseScale;
    private int holdTicks;

    private int age;
    private boolean dead;
    private float appliedScale;
    private int appliedOpacity = -1;
    /** 当前整行文本（累计伤害增长时要原地改字，不新建实体）。 */
    private Component component;

    private DamageNumberRender(java.util.List<TextDisplay> displays, float baseScale, int holdTicks) {
        this.displays = displays;
        this.baseScale = baseScale;
        this.holdTicks = Math.max(0, holdTicks);
    }

    /**
     * 生成一条数字（当前只挂 1 个落点；接口支持多落点同步）。
     *
     * <p>为什么要多份：文本实体放在躯体中心时会被**护甲层**挡住（实测），而展示实体没有
     * "只对某些玩家渲染 / 提高渲染层"的公开能力 ⇒ 只能把字挪到**体外两侧**，
     * 两侧各一份可以保证无论从哪个角度看，总有一份不被身体挡住。
     *
     * @param anchors   文本中心列表（每项一个实体；{@code Billboard.CENTER} ⇒ 不需要朝向）
     * @param text      已经组装好的整行文本（含前缀 / 符号）
     * @param rgb       颜色 {@code 0xRRGGBB}
     * @param bold      是否加粗
     * @param scale     整体缩放（相对默认字号；配合组件自己的基准倍数）
     * @param holdTicks 停留刻数
     * @return 渲染体；所有位置都非法时返回 {@code null}
     */
    public static DamageNumberRender spawn(java.util.List<Location> anchors, String text, int rgb,
                                           boolean bold, float scale, int holdTicks) {
        if (anchors == null || anchors.isEmpty() || text == null || text.isBlank()) {
            return null;
        }
        float effScale = scale <= 0f ? 1f : scale;
        Component component = Component.text(text, TextColor.color(rgb & 0xFFFFFF))
                .decoration(TextDecoration.BOLD, bold);
        java.util.List<TextDisplay> spawned = new java.util.ArrayList<>(anchors.size());
        for (Location at : anchors) {
            if (at == null || at.getWorld() == null) {
                continue;
            }
            try {
                TextDisplay display = at.getWorld().spawn(at, TextDisplay.class, entity -> {
                    entity.text(component);
                    entity.setBillboard(Display.Billboard.CENTER);
                    entity.setAlignment(TextDisplay.TextAlignment.CENTER);
                    entity.setLineWidth(200);
                    //无灰底（需求：去掉灰色底）+ 穿透显示（隔着方块也看得到数字）
                    entity.setDefaultBackground(false);
                    entity.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                    entity.setSeeThrough(true);
                    //阴影：彩色字在亮背景（雪地 / 天空）上也读得清 —— "更明显"的一半来自这里
                    entity.setShadowed(true);
                    entity.setViewRange(VIEW_RANGE);
                    entity.setTextOpacity((byte) 0);
                    entity.setInterpolationDuration(0);
                    entity.setInterpolationDelay(0);
                    entity.setTransformation(transformation(effScale, IN_START));
                });
                if (display != null) {
                    spawned.add(display);
                }
            } catch (RuntimeException ignored) {
                //单点生成失败不影响另一侧 —— 能显示一份就比没有强
            }
        }
        if (spawned.isEmpty()) {
            return null;
        }
        DamageNumberRender render = new DamageNumberRender(spawned, effScale, holdTicks);
        render.component = component;
        render.appliedScale = IN_START;
        render.appliedOpacity = 0;
        return render;
    }

    /**
     * **原地改字**（累计伤害在 4 刻窗口内逐渐上升时用）：不创建新实体，只改每个 display 的文本。
     * <p>颜色 / 加粗允许随样式重算（例如累计值跨过阈值时前缀变化）。
     */
    public void updateText(String text, int rgb, boolean bold) {
        if (dead || text == null || text.isBlank()) {
            return;
        }
        Component next = Component.text(text, TextColor.color(rgb & 0xFFFFFF))
                .decoration(TextDecoration.BOLD, bold);
        component = next;
        for (TextDisplay display : displays) {
            if (display != null && display.isValid()) {
                display.text(next);
            }
        }
    }

    /**
     * **结束累计窗口**：停止"永久停留"，按正常时间线收尾（回弹 → 停留 → 放大淡出）。
     *
     * @param holdTicks 收尾后的可读停留刻数（伤害 6 刻）
     */
    public void release(int holdTicks) {
        if (dead) {
            return;
        }
        this.holdTicks = Math.max(0, holdTicks);
        // 回到"刚完成回弹"的年龄 ⇒ 下一批 advanced 帧会按新 hold 正常走停留/淡出
        this.age = Math.min(this.age, 3);
    }

    /** 单个位置的便捷重载。 */
    public static DamageNumberRender spawn(Location at, String text, int rgb, boolean bold,
                                           float scale, int holdTicks) {
        return spawn(java.util.List.of(at), text, rgb, bold, scale, holdTicks);
    }

    /**
     * 时间线（**纯函数**）：第 {@code age} 刻应有的目标缩放 / 透明度 / 插值刻数。
     *
     * <p>节奏口径（需求："更加干脆利落"）：
     * <ul>
     *   <li>{@code age 0}：0.50 倍、全透明（还没露面）；</li>
     *   <li>{@code age 1}：1.18 倍（过冲）+ 满透明度，**客户端 2 刻插值** ⇒ 0.1 秒内"蹦"出来；</li>
     *   <li>{@code age 3}：回弹 1.00 倍（2 刻插值）；</li>
     *   <li>停留 {@code holdTicks} 刻（伤害 6 刻 ⇒ 整条 15 刻 = 0.75 秒）；</li>
     *   <li>最后 3 刻：放大到 1.22 倍并逐刻压透明度，然后结束（不留残影）。</li>
     * </ul>
     *
     * @param age       刻数（0 = 生成瞬间）
     * @param holdTicks 停留刻数（{@code < 0} ⇒ 0）
     */
    public static Frame frameAt(int age, int holdTicks) {
        int hold = Math.max(0, holdTicks);
        if (age <= 0) {
            return new Frame(IN_START, 0, 0, true);
        }
        if (age == 1) {
            return new Frame(IN_OVERSHOOT, 255, IN_TICKS, true);
        }
        int settleAt = 1 + IN_TICKS;
        if (age <= settleAt) {
            //插值途中：本刻不改目标（避免每刻重发同一个目标）
            return new Frame(0f, 255, 0, true);
        }
        if (age == settleAt + 1) {
            return new Frame(1f, 255, SETTLE_TICKS, true);
        }
        int fadeStart = settleAt + 1 + SETTLE_TICKS + hold;
        if (age < fadeStart) {
            return new Frame(0f, 255, 0, true);
        }
        int step = age - fadeStart;
        if (step >= OUT_TICKS) {
            return new Frame(0f, 0, 0, false);
        }
        double t = (step + 1d) / OUT_TICKS;
        return new Frame((float) (1d + OUT_GROW * t),
                (int) Math.max(0, Math.round(255d * (1d - t))), 0, true);
    }

    /** 渲染体是否还在推进（未结束 / 未被移除）。 */
    public boolean isAlive() {
        return !dead;
    }

    /**
     * 推进一刻（所有落点一起推进，保证多落点动画严格同步）。
     *
     * @return {@code true} 仍在显示；{@code false} 已结束（实体已移除，调用方应丢弃本对象）
     */
    public boolean advance() {
        if (dead) {
            return false;
        }
        displays.removeIf(display -> display == null || !display.isValid());
        if (displays.isEmpty()) {
            dead = true;
            return false;
        }
        Frame frame = frameAt(++age, holdTicks);
        if (!frame.alive()) {
            remove();
            return false;
        }
        boolean opacityChanged = frame.opacity() != appliedOpacity;
        boolean scaleChanged = frame.scale() > 0f && Math.abs(frame.scale() - appliedScale) > 1e-4f;
        if (!opacityChanged && !scaleChanged) {
            return true;
        }
        for (TextDisplay display : displays) {
            if (opacityChanged) {
                display.setTextOpacity((byte) frame.opacity());
            }
            if (scaleChanged) {
                display.setInterpolationDuration(Math.max(0, frame.interpTicks()));
                display.setInterpolationDelay(0);
                display.setTransformation(transformation(baseScale, frame.scale()));
            }
        }
        if (opacityChanged) {
            appliedOpacity = frame.opacity();
        }
        if (scaleChanged) {
            appliedScale = frame.scale();
        }
        return true;
    }

    /** 立刻移除（组件 {@code stop()} / 超限丢最旧时调用）。 */
    public void remove() {
        if (dead) {
            return;
        }
        dead = true;
        for (TextDisplay display : displays) {
            if (display != null && display.isValid()) {
                display.remove();
            }
        }
        displays.clear();
    }

    private static Transformation transformation(float baseScale, float multiplier) {
        float s = baseScale * multiplier;
        return new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(s, s, s), new Quaternionf());
    }
}
