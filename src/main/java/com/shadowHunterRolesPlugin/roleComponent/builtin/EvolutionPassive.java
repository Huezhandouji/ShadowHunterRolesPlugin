package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * 进化被动基类，订阅本实例的击杀事件以累计进化等级，并向订阅者广播升级通知。
 * <p>等级下限为 0，只有升级时派发 {@link LevelUp}，降级不触发升级通知。
 */
public abstract class EvolutionPassive extends PassiveSkill {

    /** 进化升级载荷，包含升级前后的等级。 */
    public record LevelUp(int previous, int current) {
    }

    /** 进化升级监听登记。 */
    public record EvolutionLevelUpListener(RoleComponent owner, Consumer<LevelUp> listener) {
    }

    private final List<EvolutionLevelUpListener> levelUpListeners = new ArrayList<>();

    private static final Logger LOG = Logger.getLogger("ShadowHunterRoles.evolution");

    private int evolutionLevel;

    private VitalsComponent vitals;

    private VitalsComponent.PlayerKilledListener killedEntry;

    protected EvolutionPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    // ===== 生命周期 =====

    /** 订阅生命组件的击杀事件，随后调用子类 {@link #onStart()}。 */
    @Override
    public final void start() {
        vitals = svc().components().get(VitalsComponent.class);
        if (vitals != null) {
            killedEntry = vitals.addPlayerKilledListener(this, event -> onPlayerKilled(event));
        }
        onStart();
    }

    /** 子类启动钩子，在击杀订阅完成后调用，可在此解析跨组件依赖并注册升级监听。 */
    protected void onStart() {
    }

    /** 撤销击杀订阅并清空升级监听名单，子类覆写须调用 {@code super.stop()}。 */
    @Override
    public void stop() {
        if (vitals != null && killedEntry != null) {
            vitals.removePlayerKilledListener(killedEntry);
        }
        vitals = null;
        killedEntry = null;
        levelUpListeners.clear();
    }

    // ===== 击杀与等级 =====

    /** 击杀玩家时默认使进化等级加 1，子类可覆写以收窄条件。 */
    protected void onPlayerKilled(VitalsComponent.PlayerKilledEvent event) {
        increaseEvolutionLevel();
    }

    /** 返回当前进化等级。 */
    public int getCurrentEvolutionLevel() {
        return evolutionLevel;
    }

    /** 进化等级加 1 并通知全部升级监听器。 */
    public int increaseEvolutionLevel() {
        int previous = evolutionLevel;
        evolutionLevel = previous + 1;
        notifyEvolutionLevelUpListeners(new LevelUp(previous, evolutionLevel));
        return evolutionLevel;
    }

    /** 进化等级减 1，下限为 0，不触发升级通知。 */
    public int decreaseEvolutionLevel() {
        if (evolutionLevel <= 0) {
            return 0;
        }
        evolutionLevel = evolutionLevel - 1;
        return evolutionLevel;
    }

    // ===== 升级订阅 =====

    /** 注册进化升级监听器，返回句柄供按引用移除。 */
    public EvolutionLevelUpListener addEvolutionLevelUpListener(RoleComponent owner, Consumer<LevelUp> listener) {
        if (owner == null || listener == null) {
            return null;
        }
        EvolutionLevelUpListener entry = new EvolutionLevelUpListener(owner, listener);
        if (!levelUpListeners.contains(entry)) {
            levelUpListeners.add(entry);
        }
        return entry;
    }

    /** 按引用移除进化升级监听器。 */
    public boolean removeEvolutionLevelUpListener(EvolutionLevelUpListener entry) {
        return entry != null && levelUpListeners.remove(entry);
    }

    public int evolutionLevelUpListenerCount() {
        return levelUpListeners.size();
    }

    /** 基于快照遍历升级监听登记。 */
    public void forEachEvolutionLevelUpListener(Consumer<EvolutionLevelUpListener> action) {
        if (action == null) {
            return;
        }
        for (EvolutionLevelUpListener entry : List.copyOf(levelUpListeners)) {
            action.accept(entry);
        }
    }

    /** 逐条隔离异常地通知全部进化升级监听器。 */
    public void notifyEvolutionLevelUpListeners(LevelUp levelUp) {
        if (levelUp == null) {
            return;
        }
        forEachEvolutionLevelUpListener(entry -> {
            try {
                entry.listener().accept(levelUp);
            } catch (RuntimeException listenerFailure) {
                LOG.warning("[evolution] levelUp listener failed (owner=" + entry.owner().getId() + "): "
                        + listenerFailure);
            }
        });
    }

    /** 进化被动描述符，统一声明对 {@link VitalsComponent} 的必需依赖。 */
    public abstract static class Specification<E extends EvolutionPassive> extends PassiveSkill.Specification<E> {

        protected Specification(Component displayName, List<Component> description) {
            super(displayName, description);
            requires(VitalsComponent.class);
        }
    }
}
