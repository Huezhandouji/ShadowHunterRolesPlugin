package com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar;

/**
 * 存储类技能的纯状态机（S3/S4）：存量、回复 CD、资源不足停滞（冻结剩余）、满则停。
 *
 * <p>只做"数与状态"的判定，不碰 Bukkit 物品；由角色技能在 {@code update()} 里
 * 传入当前能量并调用 {@link #tick(int, EnergyPort)}，在 {@code onCast} 里调
 * {@link #tryConsumeCharge()} 消费存量；UI 读 {@link #charges()} / {@link #refillRemaining()}
 * / {@link #stalled()} 等读数（{@code Skill} 基类会画成 {@code X/X} 与 CD）。
 *
 * <p>口径（用户标准）：
 * <ul>
 *   <li>资源在**存储成功（+1）时**扣；释放不扣资源；</li>
 *   <li>未满时回复 CD 递减；资源不足 ⇒ **冻结剩余**（不欠账、不重计），资源恢复后从冻结值继续；</li>
 *   <li>CD 转好 ⇒ 尝试扣资源存 1 个；扣费失败（并发消耗）则本刻不存，下一 tick 重试；</li>
 *   <li>满 ⇒ 停止计时与扣费；消费一个后从完整回复期重新起算。</li>
 * </ul>
 */
public final class ChargeState {

    /** 能量面：只需要"读当前 / 尝试扣"两件事，便于离线单测。 */
    public interface EnergyPort {
        int current();

        boolean tryConsume(int amount);
    }

    private final int max;
    private final int refillTicks;
    private final int refillCost;

    private int charges;
    private int refillRemaining;
    private boolean stalled;

    public ChargeState(int max, int refillTicks, int refillCost, boolean startFull) {
        if (max <= 0) {
            throw new IllegalArgumentException("max charges must be > 0");
        }
        if (refillTicks < 0) {
            throw new IllegalArgumentException("refill ticks must be >= 0");
        }
        if (refillCost < 0) {
            throw new IllegalArgumentException("refill cost must be >= 0");
        }
        this.max = max;
        this.refillTicks = refillTicks;
        this.refillCost = refillCost;
        this.charges = startFull ? max : 0;
        this.refillRemaining = this.charges >= max ? 0 : refillTicks;
    }

    public int charges() {
        return charges;
    }

    public int max() {
        return max;
    }

    public int refillTicks() {
        return refillTicks;
    }

    public int refillCost() {
        return refillCost;
    }

    /** 距离下一次存储还有多少刻；满仓或不可回复时为 0。 */
    public int refillRemaining() {
        return charges >= max ? 0 : Math.max(0, refillRemaining);
    }

    /** 是否因资源不足而停滞（CD 冻结）。 */
    public boolean stalled() {
        return stalled;
    }

    /** 是否在回复中（未满）。 */
    public boolean refilling() {
        return charges < max;
    }

    /** 存量是否足够释放。 */
    public boolean hasCharge() {
        return charges > 0;
    }

    /**
     * 每刻推进。
     *
     * @param availableEnergy 当前可用资源量（能量）
     * @param energy          扣费入口；{@code null} 视为没有资源（停滞）
     */
    public void tick(int availableEnergy, EnergyPort energy) {
        if (charges >= max) {
            refillRemaining = 0;
            stalled = false;
            return;
        }
        if (energy == null || availableEnergy < refillCost) {
            stalled = true;
            return;
        }
        stalled = false;
        if (refillRemaining <= 0) {
            refillRemaining = refillTicks;
        }
        refillRemaining--;
        if (refillRemaining > 0) {
            return;
        }
        if (refillCost == 0 || energy.tryConsume(refillCost)) {
            charges++;
            if (charges < max) {
                refillRemaining = refillTicks;
            } else {
                refillRemaining = 0;
            }
        } else {
            stalled = true;
            refillRemaining = 0;
        }
    }

    /**
     * 释放时消费一个存量（释放不扣资源）。
     *
     * @return 是否真的消费（存量不足返回 {@code false}，调用方不应释放）
     */
    public boolean tryConsumeCharge() {
        if (charges <= 0) {
            return false;
        }
        charges--;
        if (refillRemaining <= 0) {
            refillRemaining = refillTicks;
        }
        return true;
    }

    /** 回满（重选角色/换实例初始化用）。 */
    public void resetFull() {
        charges = max;
        refillRemaining = 0;
        stalled = false;
    }

    /** 读口：当前存量（含 0）。 */
    public int count() {
        return charges;
    }
}
