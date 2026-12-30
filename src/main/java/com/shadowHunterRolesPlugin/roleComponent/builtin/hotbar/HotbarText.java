package com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.Locale;

/**
 * 技能热键栏文本的统一组装（纯函数；只产出 {@link Component}，不碰 Bukkit 物品与玩家）。
 *
 * <p>口径来自用户《技能 CD 冷却制作标准》：
 * <ul>
 *   <li>CD 显示在技能名末尾；秒数最多两位整数 + 一位小数（上限 {@code 99.9s}）；</li>
 *   <li>存储/叠加显示 {@code X/X}（在技能名之后、CD 之前）；</li>
 *   <li>资源缺失：技能名整体变灰（保留原有装饰），名末追加灰色斜体大写 {@code ENERGYLACK}
 *       或 {@code <资源名>LACK}（无空格、无括号）；</li>
 *   <li>禁用：斜体亮红 {@code DISABLE}；</li>
 *   <li>加速：CD 文本橙色，窗口内显示 {@code >>>XX.X<<<} 并带"涌动"效果（箭头/数字按 tick 变色）。</li>
 * </ul>
 *
 * <p>把"文本长什么样"集中在这里，是为了让 {@code Skill#buildItem()} 与角色侧只决定
 * "什么时候显示什么"，不各写一份格式串。
 */
public final class HotbarText {

    /** 加速窗口：0.3 秒 = 6 刻。 */
    public static final int ACCELERATED_WINDOW_TICKS = 6;

    /** CD 配色：HUNTER = 绿。 */
    public static final NamedTextColor HUNTER_COOLDOWN = NamedTextColor.GREEN;

    /** CD 配色：SHADOW = 亮黄。 */
    public static final NamedTextColor SHADOW_COOLDOWN = NamedTextColor.YELLOW;

    /** 停滞/资源缺失用的灰。 */
    public static final NamedTextColor LACK_GRAY = NamedTextColor.GRAY;

    /** 加速橙色。 */
    public static final NamedTextColor ACCELERATED_GOLD = NamedTextColor.GOLD;

    /** 引导态配色（青色，与阵营 CD 色区分）。 */
    public static final NamedTextColor CHANNEL_AQUA = NamedTextColor.AQUA;

    /** 使用态配色（金色，2026-11-14 需求：引导结束后"长期使用"的那一段换金色）。 */
    public static final NamedTextColor ACTIVE_GOLD = NamedTextColor.GOLD;

    /** 使用态脉动副色（金 ↔ 亮黄，每 2 刻一帧）。 */
    public static final NamedTextColor ACTIVE_GOLD_ALT = NamedTextColor.YELLOW;

    /** 引导中标记的 4 帧旋转三角（每 2 刻一帧）。 */
    private static final String[] CHANNEL_FRAMES = {"▶", "▼", "◀", "▲"};

    private HotbarText() {
    }

    /** 秒数字符串：{@code 0.0s}..{@code 99.9s}（超过 99.9 秒一律封顶）。 */
    public static String seconds(int ticks) {
        double value = Math.max(0, ticks) / 20.0d;
        if (value > 99.9d) {
            value = 99.9d;
        }
        return String.format(Locale.ROOT, "%.1fs", value);
    }

    /** 技能名 + {@code X/X} 计数（计数颜色由角色自定义）。 */
    public static Component withCount(Component name, String countText, NamedTextColor countColor) {
        if (countText == null || countText.isEmpty()) {
            return name;
        }
        return name.append(Component.text(" " + countText,
                countColor == null ? NamedTextColor.WHITE : countColor));
    }

    /** 技能名 + CD 文本（阵营色；加速时橙色 {@code >>>XX.X<<<} 并随 tick 涌动）。 */
    public static Component withCooldown(Component name, int remainingTicks, NamedTextColor color,
                                         boolean accelerated, long tick) {
        if (accelerated) {
            return name.append(acceleratedText(remainingTicks, tick));
        }
        return name.append(Component.text(" " + seconds(remainingTicks),
                color == null ? LACK_GRAY : color));
    }

    /**
     * **引导态名称**：{@code ▶ 技能名 · 引导中}（2026-11-14 需求）。
     *
     * <p>"独特 UI 标识 + 动感" = 三角每 2 刻旋转一帧（{@code ▶▼◀▲}），
     * 颜色在青 / 白之间脉动；渲染组件在引导期间逐刻重绘，因此看起来在转。
     * 名字整体青色加粗，和阵营 CD 色（HUNTER 绿 / SHADOW 亮黄）区分开。
     */
    public static Component channelling(Component rawName, String countText, NamedTextColor countColor,
                                        long tick) {
        int frame = (int) Math.floorMod(tick / 2, CHANNEL_FRAMES.length);
        NamedTextColor phase = (frame % 2 == 0) ? CHANNEL_AQUA : NamedTextColor.WHITE;
        Component core = rawName.color(CHANNEL_AQUA).decoration(TextDecoration.BOLD, true);
        core = withCount(core, countText, countColor);
        return Component.text(CHANNEL_FRAMES[frame] + " ", phase)
                .decoration(TextDecoration.BOLD, true)
                .append(core)
                .append(Component.text(" · 引导中", phase).decoration(TextDecoration.BOLD, true));
    }

    /**
     * **引导态 lore**：{@code 引导中 ■□□□□□□□}，方块头每 2 刻前移一格（循环）。
     * <p>与名称的旋转三角同一节拍，给"技能确实在走"的第二处动效。
     */
    public static Component channellingLore(long tick) {
        int cells = 8;
        int head = (int) Math.floorMod(tick / 2, cells);
        StringBuilder bar = new StringBuilder("引导中 ");
        for (int i = 0; i < cells; i++) {
            bar.append(i == head ? '■' : '□');
        }
        return Component.text(bar.toString(), CHANNEL_AQUA).decoration(TextDecoration.BOLD, true);
    }

    /**
     * **使用态名称**：{@code ◆ 技能名 [状态] · 使用中 12.3s}（2026-11-14 需求）。
     *
     * <p>引导结束后的"长期使用"段（嚎叫 2 秒 / 影尘场 20 秒 / 遁形 15 秒 / 无人机 15 秒…）不再沿用
     * 「引导中」措辞：名字换金色、去掉引导词缀、补上剩余倒计时；菱形标识每 2 刻在金 / 亮黄之间脉动。
     * <p>{@code remainingTicks < 0} = 该技能没有固定时长（过载 / 天降 / 猛冲）⇒ 只写「使用中」不带秒。
     * <p>{@code statusText} 是角色自定义的状态词（无人机「派出 / 跟随 / 召回」），null = 不显示。
     */
    public static Component active(Component rawName, String countText, NamedTextColor countColor,
                                   String statusText, int remainingTicks, long tick) {
        NamedTextColor phase = (Math.floorMod(tick / 2, 2) == 0) ? ACTIVE_GOLD : ACTIVE_GOLD_ALT;
        Component core = rawName.color(ACTIVE_GOLD).decoration(TextDecoration.BOLD, true);
        core = withCount(core, countText, countColor);
        Component tail = Component.empty();
        if (statusText != null && !statusText.isBlank()) {
            tail = tail.append(Component.text(" " + statusText.trim(), ACTIVE_GOLD_ALT)
                    .decoration(TextDecoration.BOLD, true));
        }
        tail = tail.append(Component.text(
                        " · 使用中" + (remainingTicks >= 0 ? " " + seconds(remainingTicks) : ""), phase)
                .decoration(TextDecoration.BOLD, true));
        return Component.text("◆ ", phase)
                .decoration(TextDecoration.BOLD, true)
                .append(core)
                .append(tail);
    }

    /**
     * **使用态 lore**：{@code 使用中 ■□□□□□□□}，方块头每 2 刻前移一格（金色，与名称菱形同节拍）。
     */
    public static Component activeLore(long tick) {
        int cells = 8;
        int head = (int) Math.floorMod(tick / 2, cells);
        StringBuilder bar = new StringBuilder("使用中 ");
        for (int i = 0; i < cells; i++) {
            bar.append(i == head ? '■' : '□');
        }
        return Component.text(bar.toString(), ACTIVE_GOLD).decoration(TextDecoration.BOLD, true);
    }

    /** 技能名 + 灰色斜体大写 {@code ENERGYLACK}（名整体灰）。 */
    public static Component energyLack(Component name) {
        return withResourceLack(name, "ENERGY");
    }

    /** 技能名 + 灰色斜体大写 {@code <RESOURCE>LACK}（名整体灰）。 */
    public static Component withResourceLack(Component name, String resourceName) {
        Component gray = name.color(LACK_GRAY);
        return gray.append(Component.text(" " + lackWord(resourceName), LACK_GRAY)
                .decoration(TextDecoration.ITALIC, true));
    }

    /** 灰色斜体大写 {@code DISABLE}（名整体亮红斜体）。 */
    public static Component disabled(Component name) {
        return disabled(name, null);
    }

    /**
     * 屏障物品的名字：{@code 技能名 <label>}（红色斜体加粗）。
     *
     * <p>{@code label} 为 null / 空白时落到默认的 {@code DISABLE}；角色可给更具体的状态词
     * （如音澜「两把枪同时换弹」时屏障上写 {@code 换弹中....}），形状仍是同一套"斜体亮红"。
     */
    public static Component disabled(Component name, String label) {
        String word = (label == null || label.isBlank()) ? "DISABLE" : label.trim();
        Component red = name.color(NamedTextColor.RED).decoration(TextDecoration.ITALIC, true);
        return red.append(Component.text(" " + word, NamedTextColor.RED)
                .decoration(TextDecoration.ITALIC, true)
                .decoration(TextDecoration.BOLD, true));
    }

    /** 资源缺词：{@code ENERGYLACK} / {@code TRUTHLACK}（无空格、无括号）。 */
    public static String lackWord(String resourceName) {
        String name = (resourceName == null || resourceName.isBlank()) ? "ENERGY" : resourceName.trim();
        return name.toUpperCase(Locale.ROOT) + "LACK";
    }

    /**
     * 加速 CD 文本：{@code >>>XX.X<<<}。
     *
     * <p>"涌动"效果 = 按 tick 相位切换箭头/数字的亮色（橙 → 黄 → 白 → 黄），
     * 并加粗；框架在冷却中每 tick 重绘，因此看起来在流动。
     */
    public static Component acceleratedText(int remainingTicks, long tick) {
        NamedTextColor[] palette = {
                ACCELERATED_GOLD,
                NamedTextColor.YELLOW,
                NamedTextColor.WHITE,
                NamedTextColor.YELLOW
        };
        NamedTextColor color = palette[(int) Math.floorMod(tick, palette.length)];
        return Component.text(">>>" + seconds(remainingTicks) + "<<<", color)
                .decoration(TextDecoration.BOLD, true);
    }
}
