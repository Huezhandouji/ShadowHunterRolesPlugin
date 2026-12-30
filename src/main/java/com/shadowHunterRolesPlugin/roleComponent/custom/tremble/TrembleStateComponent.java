package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;

import java.util.List;

/**
 * 「震颤」的**共享状态**（2026-11-11 新角色需求）：
 * 技能锁 / 强结晶生效期 / 强结晶一次性减 CD 标记。
 *
 * <p>职责单一：只持有"此刻震颤能不能动、结晶在不在"，不结算伤害、不播粒子。
 * 主武器 / 被动 / 三个技能都读这一份状态，避免每个组件各存一份而互相看不见。
 */
public class TrembleStateComponent extends PassiveSkill {

    /** 本组件的登记 id。 */
    public static final String ID = "tremble_state";

    /** 被动「地震」默认每走多少格触发一次震颤。 */
    public static final int DEFAULT_QUAKE_DISTANCE = 4;

    /** 强结晶期间的震颤额外伤害（+1，基础攻击力口径 ⇒ 0.1 倍率）。 */
    public static final double CRYSTAL_TREMBLE_BONUS_RATIO = 0.1d;

    /** 技能锁到期刻（绝对刻；{@code now < lockUntilTick} 即锁定）。 */
    private int lockUntilTick;

    /** 强结晶到期刻。 */
    private int crystalUntilTick;

    /** 本次强结晶是否已经退过一/二技能 CD（只退一次）。 */
    private boolean crystalCooldownRefunded;

    public TrembleStateComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    @Override
    public void start() {
        lockUntilTick = 0;
        crystalUntilTick = 0;
        crystalCooldownRefunded = false;
    }

    // ───────── 技能锁 ─────────

    /** 锁定技能与主武器 {@code ticks} 刻。 */
    public void lockFor(int ticks) {
        lockUntilTick = Math.max(lockUntilTick, now() + Math.max(0, ticks));
    }

    /** 立即解锁。 */
    public void unlock() {
        lockUntilTick = 0;
    }

    public boolean isLocked() {
        return now() < lockUntilTick;
    }

    // ───────── 强结晶 ─────────

    public void activateCrystal(int durationTicks) {
        crystalUntilTick = now() + Math.max(0, durationTicks);
        crystalCooldownRefunded = false;
    }

    public void endCrystal() {
        crystalUntilTick = 0;
    }

    public boolean isCrystalActive() {
        return now() < crystalUntilTick;
    }

    /** 震颤伤害额外倍率（强结晶期间 +0.1）。 */
    public double trembleBonusRatio() {
        return isCrystalActive() ? CRYSTAL_TREMBLE_BONUS_RATIO : 0d;
    }

    /** 被动「地震」所需格数（强结晶期间减半）。 */
    public double quakeDistance() {
        return isCrystalActive() ? DEFAULT_QUAKE_DISTANCE / 2.0d : DEFAULT_QUAKE_DISTANCE;
    }

    /**
     * 尝试取得"本次强结晶只退一次一二技能 CD"的许可。
     *
     * @return 本次强结晶第一次调用 → {@code true}；之后 → {@code false}
     */
    public boolean consumeCrystalCooldownRefund() {
        if (crystalCooldownRefunded) {
            return false;
        }
        crystalCooldownRefunded = true;
        return true;
    }

    private static int now() {
        try {
            return Bukkit.getCurrentTick();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** 描述符（隐藏状态组件：无热键栏，不占槽）。 */
    public static final class Specification extends PassiveSkill.Specification<TrembleStateComponent> {

        public Specification() {
            super(Component.text("震颤·状态"),
                    List.of(Component.text("内部状态：技能锁 / 强结晶 / 地震距离"),
                            Component.text("不占热键栏，不参与任何主动操作")));
        }

        @Override
        public TrembleStateComponent create(String id, ComponentServicesPort services) {
            return new TrembleStateComponent(id, services, this);
        }
    }
}
