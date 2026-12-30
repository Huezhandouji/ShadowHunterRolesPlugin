package com.shadowHunterRolesPlugin.roleComponent.builtin.attack;

/**
 * **持续性伤害的结算上下文**（2026-11-23 新增，配套「寻我·金色斩击」的闪金灵魂加成）。
 *
 * <h2>解决什么问题</h2>
 * 需求（寻我）：「友方对拥有<b>闪金</b>的目标攻击[技能，普攻，被动中<b>非持续性</b>造成伤害技能]
 * 将额外造成 1 点灵魂伤害」。伤害监听（{@code VitalsComponent.Hit}）能看到的只有一次次的结算实例，
 * 天然分不清「一记直击」与「同一跳 DoT 的第 N 跳」⇒ 需要伤害源头在结算时<b>自报</b>持续性。
 *
 * <h2>口径：什么算「持续性」</h2>
 * <b>源头自己按节拍、对同一目标反复结算的伤害</b>——典型即红的流血每跳
 * （{@code RedBleedPassive#settle}，本类目前唯一的生产打标点）。
 * 以下<b>不算</b>持续性、不打标：
 * <ul>
 *   <li>召唤物 / 连发的<b>独立攻击实例</b>（无人机的每一枪、双枪的每一发）——它们是离散的攻击；</li>
 *   <li>多段技能的<b>每一段</b>（连斩 / 三段击）——段与段之间是玩家动作，不是自动节拍；</li>
 *   <li><b>特殊值管线</b>（{@code SanTEComponent#decreaseSanTE}）——它根本不走 {@code Hit} 广播，
 *       闪金监听看不到，也就无需打标（如马提娜神罚窗口每跳）；</li>
 *   <li><b>系统自伤</b>（归零惩罚每跳真伤）——来源为空，监听按空来源排除，与本类无关。</li>
 * </ul>
 *
 * <h2>为什么用 ThreadLocal 上下文而不是加参数</h2>
 * 伤害原语（{@code physicalDamage / trueDamage / …}）的公开签名已冻结、全库 51 文件约 130 处调用；
 * 持续性只是<b>少数跳伤</b>的属性，为它改 20 个签名是拿大炮打蚊子。所有结算都在主线程同步完成
 * ⇒ 「设置 → 结算（原语内部把标志读进 {@code Hit}）→ finally 清除」的 ThreadLocal 是最小侵入。
 *
 * <h2>使用（唯一生产形态）</h2>
 * <pre>{@code
 * SustainedDamage.run(() ->
 *         vitals.physicalDamage(victim, caster, amount, 0d));
 * }</pre>
 * 嵌套安全（内层再次 {@code run} 只是重复置位）；异常安全（finally 清除，绝不泄漏到后续无关结算）。
 */
public final class SustainedDamage {

    private SustainedDamage() {
    }

    /** 主线程同步结算 ⇒ 一个 ThreadLocal 足够；null = 未打标（常态）。 */
    private static final ThreadLocal<Boolean> SUSTAINED = new ThreadLocal<>();

    /**
     * 在持续性口径下结算一段伤害：置位 → 执行 → finally 清除。
     *
     * <p>被包住的原语调用里广播的 {@code Hit} 会带上 {@code sustained = true}
     * （由 {@code VitalsComponent#broadcastHit} 在构造点读取，见那边的接线）。
     *
     * @param action 一次（或一跳）伤害结算；{@code null} 直接忽略
     */
    public static void run(Runnable action) {
        if (action == null) {
            return;
        }
        SUSTAINED.set(Boolean.TRUE);
        try {
            action.run();
        } finally {
            SUSTAINED.remove();
        }
    }

    /**
     * 当前结算是否处于持续性口径（供 {@code VitalsComponent} 在广播点读取；
     * 读取<b>不清除</b>——清除只发生在 {@link #run} 的 finally）。
     */
    public static boolean isSustained() {
        return Boolean.TRUE.equals(SUSTAINED.get());
    }
}
