package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 「震颤」的被动：**地震**（无栏位）。
 *
 * <h2>需求</h2>
 * <ul>
 *   <li>在地面每行进 <b>{@value TrembleStateComponent#DEFAULT_QUAKE_DISTANCE} 格</b>，以自己为心震颤一次；</li>
 *   <li>所需距离读 {@link TrembleStateComponent#quakeDistance()}（强结晶期间默认 4 → 2，减半）；</li>
 *   <li>技能锁定期间（{@link TrembleStateComponent#isLocked()}）不累计、不触发；</li>
 *   <li>玩家死亡 / 离线 / 切换世界时不报错。</li>
 * </ul>
 *
 * <h2>实现口径</h2>
 * <p>地面水平位移在 {@link #update()} 里逐刻累积：{@code player.isOnGround()} 时累加
 * {@code hypot(dx, dz)}，离地清零；达到 {@code state.quakeDistance()} 就以自己为心调用
 * {@link TrembleTremor#tremble}（震颤的唯一结算点）并清零。
 *
 * <p><b>地震的震颤与主武器的震颤效果完全一致</b>（2 点爆炸 + 强结晶加成 + 颤栗）：
 * 唯一区别在伤害归属通道 —— {@link TrembleTremor} 走 {@link TrembleDamage}（无玩家归属），
 * 不会生成 {@code EntityDamageByEntityEvent}，因此不会被主武器 listener 当成一次普攻、
 * 也就不会"地震震一次、主武器又震一次"（2026-11-14 修复）。
 *
 * <p>本被动只声明依赖 {@link TrembleStateComponent}（共享状态）；判敌所需的
 * {@link FactionComponent} 由「内建段」（{@code withBuiltIns}）保证存在，这里按"可选协作方"取用：
 * 取不到时把 {@code null} 交给 {@link TrembleTremor}（它按契约安静返回 0）。
 *
 * <p>被动不占热键栏：{@link PassiveSkill.Specification} 没有 {@code setSlot}，栏位由类型封死。
 */
public class TrembleQuakePassive extends PassiveSkill {

    /** 本组件的登记 id。 */
    public static final String ID = "tremble_quake";

    private TrembleStateComponent state;
    private FactionComponent faction;

    /** 上一刻的地面位置（{@code null} = 无基准 / 刚重置：本刻只建立基准，不累计）。 */
    private Location lastGroundLocation;

    /** 当前累计的地面水平位移（格）。 */
    private double travelled;

    /** 上一个"脚步裂地印记"的落点（每约 0.9 格换一处 ⇒ 走路留下一串裂痕）。 */
    private Location lastFootprintLocation;

    /** 脚步印记的相位（每次递增 ⇒ 每个六边形朝向不同、半径微微长大）。 */
    private double footprintPhase;

    public TrembleQuakePassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 被动描述符（无栏位：{@link PassiveSkill.Specification} 没有 {@code setSlot}）。 */
    public static final class Specification extends PassiveSkill.Specification<TrembleQuakePassive> {

        public Specification() {
            super(Component.text("地震"),
                    List.of(
                            Component.text("在地面每行进 " + TrembleStateComponent.DEFAULT_QUAKE_DISTANCE
                                            + " 格，以自身为心震颤，")
                                    .append(AttackPower.damageText("2 点爆炸伤害",
                                            AttackPower.Kind.EXPLOSION, TrembleTremor.BASE_RATIO)),
                            Component.text("强结晶期间所需距离减半（2 格）；技能锁定期间不累积")
                    ));
            requires(TrembleStateComponent.class);
        }

        @Override
        public TrembleQuakePassive create(String id, ComponentServicesPort services) {
            return new TrembleQuakePassive(id, services, this);
        }
    }

    // ───────── 生命周期 ─────────

    @Override
    public void start() {
        state = getComponent(TrembleStateComponent.class);
        faction = getComponent(FactionComponent.class);
        resetTravel();
    }

    @Override
    public void stop() {
        resetTravel();
        state = null;
        faction = null;
    }

    // ───────── 每刻：累计地面位移，满距离就震颤 ─────────

    /**
     * 每刻推进一次。
     * <p>{@code Player#isOnGround()} 在 Bukkit 侧自 1.16.1 起被标记为过时（原版玩家的"落地"由客户端
     * 上报、偶尔抖动），但本被动就是需求指定的"以玩家地面状态为准的行走位移计"，这里显式抑制告警；
     * 换成服务端其它判定会偏离需求口径。
     */
    @Override
    @SuppressWarnings("deprecation")
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            resetTravel();      // 死亡 / 离线：不报错，也不残留位移
            return;
        }
        Location current = owner.getLocation();
        World world = current.getWorld();
        if (world == null) {
            resetTravel();
            return;
        }

        // 技能锁定期间不累计 / 不触发；基准仍跟随当前位置，避免解锁后把锁定期间的位移一次性补触发
        if (!canUse()) {
            lastGroundLocation = current.clone();
            return;
        }

        // 离地清零（需求：player.isOnGround() 时累加，离地清零）
        if (!owner.isOnGround()) {
            lastGroundLocation = current.clone();
            travelled = 0d;
            return;
        }

        // 切换世界 / 首次建立基准：本刻只重置，不累计
        if (lastGroundLocation == null || !world.equals(lastGroundLocation.getWorld())) {
            resetTravel();
            lastGroundLocation = current.clone();
            return;
        }

        double dx = current.getX() - lastGroundLocation.getX();
        double dz = current.getZ() - lastGroundLocation.getZ();
        lastGroundLocation = current.clone();
        travelled += Math.hypot(dx, dz);

        // 脚步印记：每约 0.9 格在落点画一个"正在扩张"的六边形裂纹
        // （★ 落点永远是新位置 ⇒ 不是同一处叠粒子，而是走路留下的一串地脉裂痕）
        if (lastFootprintLocation == null || !world.equals(lastFootprintLocation.getWorld())
                || lastFootprintLocation.distanceSquared(current) >= 0.81d) {
            footprintPhase += Math.PI / 6d;
            double footprintRadius = 0.5d + (footprintPhase % (Math.PI / 2d)) * 0.18d;
            TrembleVfx.quakeFootprint(world, current, footprintPhase, footprintRadius);
            lastFootprintLocation = current.clone();
        }

        double required = state.quakeDistance();
        if (travelled < required) {
            return;
        }
        travelled = 0d;     // 达到距离 ⇒ 清零（需求）
        TrembleTremor.tremble(owner, current.clone(), state, faction);
    }

    // ───────── 内部 ─────────

    /** 触发闸门：与主武器同口径 —— 缓存状态组件，锁定期间不可用。 */
    private boolean canUse() {
        return state != null && !state.isLocked();
    }

    /** 清空位移基准与累计值（死亡 / 离线 / 越界 / 卸载时用）。 */
    private void resetTravel() {
        lastGroundLocation = null;
        travelled = 0d;
        lastFootprintLocation = null;
        footprintPhase = 0d;
    }
}
