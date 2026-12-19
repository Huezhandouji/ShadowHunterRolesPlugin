package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 战斗状态与脱战恢复组件。
 * <p>周围 {@value #ENEMY_RANGE} 格内存在敌对玩家、受到敌方攻击或给敌方施加状态时进入战斗，最后一次刷新后经过 {@value #COMBAT_MEMORY_TICKS} 刻脱战。脱战后每秒恢复属性，猎影人回复 4 SanTE、4 生命、5 能量，影都回复 5 SanTE、4 生命。受到伤害性方块伤害后进入 {@value #HEALING_INTERVAL_TICKS} 刻回血间隔期。
 */
public class CombatStateComponent extends PassiveSkill {

    public static final String ID = "combatState";

    /** 敌对玩家判定半径。 */
    public static final double ENEMY_RANGE = 4.0d;

    /** 脱战判定记忆时长，120 刻即 6 秒。 */
    public static final int COMBAT_MEMORY_TICKS = 120;

    /** 方块伤害后的回血间隔期，60 刻即 3 秒。 */
    public static final int HEALING_INTERVAL_TICKS = 60;

    /** 脱战恢复周期，20 刻即 1 秒。 */
    public static final int REGEN_PERIOD_TICKS = 20;

    private static final Map<UUID, CombatStateComponent> ACTIVE = new ConcurrentHashMap<>();

    private EnergyComponent energy;
    private SanTEComponent sante;
    private VitalsComponent vitals;
    private FactionComponent faction;

    private int tickCounter;

    private int lastCombatRefreshTick = -COMBAT_MEMORY_TICKS;

    private int healingIntervalUntilTick;

    private int regenCounter;

    public CombatStateComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<CombatStateComponent> {

        public Specification() {
            super(Component.text("战斗状态"),
                    List.of(
                            Component.text("周围 4 格有敌人 / 给敌人上状态 / 受敌方攻击 ⇒ 进入战斗"),
                            Component.text("6 秒无以上刷新 ⇒ 脱战；被伤害性方块伤害不进入战斗"),
                            Component.text("脱战恢复/秒：猎影人 4 SanTE + 4 生命 + 5 能量；影都 5 SanTE + 4 生命"),
                            Component.text("回血间隔期 3 秒：期间不触发脱战恢复")
                    ));
            requires(EnergyComponent.class).requires(SanTEComponent.class)
                    .requires(VitalsComponent.class).requires(FactionComponent.class);
        }

        @Override
        public CombatStateComponent create(String id, ComponentServicesPort services) {
            return new CombatStateComponent(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        energy = getComponent(EnergyComponent.class);
        sante = getComponent(SanTEComponent.class);
        vitals = getComponent(VitalsComponent.class);
        faction = getComponent(FactionComponent.class);

        tickCounter = 0;
        lastCombatRefreshTick = -COMBAT_MEMORY_TICKS;
        healingIntervalUntilTick = 0;
        regenCounter = 0;

        Player self = selfPlayer();
        if (self != null) {
            ACTIVE.put(self.getUniqueId(), this);
        }
    }

    @Override
    public void stop() {
        Player self = selfPlayer();
        if (self != null) {
            ACTIVE.remove(self.getUniqueId(), this);
        }
        energy = null;
        sante = null;
        vitals = null;
        faction = null;
        tickCounter = 0;
        lastCombatRefreshTick = -COMBAT_MEMORY_TICKS;
        healingIntervalUntilTick = 0;
        regenCounter = 0;
    }

    @Override
    public void update() {
        Player self = selfPlayer();
        if (self == null || !self.isOnline() || self.isDead()) {
            return;
        }
        tickCounter++;

        if (faction != null && faction.hasEnemyInRange(ENEMY_RANGE)) {
            refreshCombat();
        }

        if (inCombat() || healingIntervalActive()) {
            regenCounter = 0;
            return;
        }
        if (++regenCounter < REGEN_PERIOD_TICKS) {
            return;
        }
        regenCounter = 0;
        applyOutOfCombatRegen(self);
    }

    // ===== 状态查询与刷新 =====

    /** 返回当前是否处于战斗状态。 */
    public boolean inCombat() {
        return combatFromIdleTicks(idleTicks());
    }

    /** 返回距离上次战斗刷新的已过刻数。 */
    public int idleTicks() {
        return tickCounter - lastCombatRefreshTick;
    }

    /** 返回当前是否处于回血间隔期。 */
    public boolean healingIntervalActive() {
        return tickCounter < healingIntervalUntilTick;
    }

    /** 刷新战斗状态。 */
    public void refreshCombat() {
        lastCombatRefreshTick = tickCounter;
    }

    /** 进入或重置回血间隔期。 */
    public void beginHealingInterval() {
        healingIntervalUntilTick = tickCounter + HEALING_INTERVAL_TICKS;
    }

    /** 返回当前阵营，无阵营组件时为 {@link Faction#UNKNOWN}。 */
    public Faction factionValue() {
        return faction == null ? Faction.UNKNOWN : faction.faction();
    }

    public static boolean combatFromIdleTicks(int idleTicks) {
        return idleTicks < COMBAT_MEMORY_TICKS;
    }

    /** 返回指定阵营的每秒脱战恢复量。 */
    public static Regen regenFor(Faction faction) {
        return switch (faction == null ? Faction.UNKNOWN : faction) {
            case HUNTER -> new Regen(4, 4, 5);
            case SHADOW -> new Regen(5, 4, 0);
            default -> new Regen(0, 0, 0);
        };
    }

    /** 每秒脱战恢复量。 */
    public record Regen(int sante, int health, int energy) {
        public boolean any() {
            return sante > 0 || health > 0 || energy > 0;
        }
    }

    // ===== 跨实例入口 =====

    /** 刷新指定玩家的战斗状态，无角色实例时无操作。 */
    public static void refreshFor(UUID uuid) {
        CombatStateComponent component = uuid == null ? null : ACTIVE.get(uuid);
        if (component != null) {
            component.refreshCombat();
        }
    }

    /** 使指定玩家进入回血间隔期，无角色实例时无操作。 */
    public static void beginHealingIntervalFor(UUID uuid) {
        CombatStateComponent component = uuid == null ? null : ACTIVE.get(uuid);
        if (component != null) {
            component.beginHealingInterval();
        }
    }

    /** 查询指定玩家是否处于战斗状态，无角色实例时返回 false。 */
    public static boolean inCombatFor(UUID uuid) {
        CombatStateComponent component = uuid == null ? null : ACTIVE.get(uuid);
        return component != null && component.inCombat();
    }

    private void applyOutOfCombatRegen(Player self) {
        Regen regen = regenFor(factionValue());
        if (!regen.any()) {
            return;
        }
        if (sante != null && regen.sante() > 0) {
            sante.increase(regen.sante());
        }
        if (vitals != null && regen.health() > 0) {
            vitals.heal(self, regen.health());
        }
        if (energy != null && regen.energy() > 0) {
            energy.increase(regen.energy());
        }
    }

    private Player selfPlayer() {
        try {
            return svc().self() == null ? null : svc().self().player();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
