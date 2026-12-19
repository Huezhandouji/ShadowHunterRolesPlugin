package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/**
 * 冷识的被动「如影随形」，提供常驻的跳跃提升 II 和速度 II，并有侵蚀光环。
 * 增益靠短时长加每秒刷新维持，因为死亡会清空药水效果。光环让半径 12 格内的敌对角色玩家每 3 秒扣 1 点特殊值，
 * 同阵营和友军不受影响。
 */
public class LetheShadowsPassive extends PassiveSkill {

    public static final String ID = "lethe_shadows_passive";

    // ===== 常驻增益 =====

    /** 跳跃提升 II 的增幅值，增幅从 0 起算。 */
    private static final int JUMP_AMPLIFIER = 1;

    /** 速度 II 的增幅值，增幅从 0 起算。 */
    private static final int SPEED_AMPLIFIER = 1;

    /** 每次刷新给的药水时长，是刷新间隔的 3 倍，卡掉一两拍也不会断。 */
    private static final int BUFF_DURATION_TICKS = 60;

    private static final int BUFF_REFRESH_INTERVAL_TICKS = 20;

    // ===== 侵蚀光环 =====

    private static final double AURA_RADIUS = 12d;

    private static final int AURA_INTERVAL_TICKS = 60;

    private static final int AURA_SANTE_DRAIN = 1;

    // ===== 协作组件 =====

    /** 药水账本，常驻增益的施加和移除都走它。 */
    private BuffComponent buff;

    /** 特殊值组件的跨实例入口，扣的是别人的特殊值。 */
    private SanTEComponent sante;

    /** 阵营组件，光环只伤敌人的依据。 */
    private FactionComponent faction;

    private int buffRefreshCountdown;
    private int auraCountdown;

    public LetheShadowsPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 描述符，显示名「如影随形」。 */
    public static final class Specification extends PassiveSkill.Specification<LetheShadowsPassive> {

        public Specification() {
            super(Component.text("如影随形"),
                    List.of(
                            Component.text("永久跳跃提升 II、永久速度 II"),
                            Component.text("身边半径 12 格内的敌对角色玩家，每 3 秒被扣除 1 点特殊值"),
                            Component.text("光环只伤敌人：同阵营 / 友军不受影响")
                    ));
            requires(BuffComponent.class).requires(SanTEComponent.class).requires(FactionComponent.class);
        }

        @Override
        public LetheShadowsPassive create(String id, ComponentServicesPort services) {
            return new LetheShadowsPassive(id, services, this);
        }
    }

    // ===== 生命周期 =====

    /** 取协作组件并立刻施加一次常驻增益，不等第一个刷新节拍。 */
    @Override
    public void start() {
        buff = svc().components().get(BuffComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        faction = svc().components().get(FactionComponent.class);
        buffRefreshCountdown = 0;
        auraCountdown = 0;
        if (selfPlayer() != null) {
            refreshPermanentBuffs();
        }
    }

    /** 摘掉两条常驻增益，再清引用和计数。玩家已下线时只清引用。 */
    @Override
    public void stop() {
        if (selfPlayer() != null && buff != null) {
            buff.removePotionEffect(PotionEffectType.JUMP_BOOST);
            buff.removePotionEffect(PotionEffectType.SPEED);
        }
        buff = null;
        sante = null;
        faction = null;
        buffRefreshCountdown = 0;
        auraCountdown = 0;
    }

    // ===== 每刻 =====

    /** 每刻推进两条节拍，每秒刷一次增益，每 3 秒结一次光环。 */

    @Override
    public void update() {
        Player self = selfPlayer();
        if (self == null || self.isDead() || !self.isOnline()) {
            return;
        }
        if (++buffRefreshCountdown >= BUFF_REFRESH_INTERVAL_TICKS) {
            buffRefreshCountdown = 0;
            refreshPermanentBuffs();
        }
        if (++auraCountdown >= AURA_INTERVAL_TICKS) {
            auraCountdown = 0;
            pulseAura(self);
        }
    }

    /** 覆盖式刷新两条常驻增益，不冒药水粒子。 */
    private void refreshPermanentBuffs() {
        if (buff == null) {
            return;
        }
        buff.applyPotionEffect(PotionEffectType.JUMP_BOOST, BUFF_DURATION_TICKS, JUMP_AMPLIFIER, true, false);
        buff.applyPotionEffect(PotionEffectType.SPEED, BUFF_DURATION_TICKS, SPEED_AMPLIFIER, true, false);
    }

    /** 一拍光环。先播心跳，再逐个侵蚀半径内的敌对玩家，球形范围，取不到阵营组件时整拍跳过。 */
    private void pulseAura(Player self) {
        if (sante == null || faction == null) {
            return;
        }
        World world = self.getWorld();
        Location center = self.getLocation();
        // 没扣到人也照播心跳，玩家才看得见光环还在
        LetheVfx.auraTick(world, center);

        double radiusSquared = AURA_RADIUS * AURA_RADIUS;
        for (Entity entity : self.getNearbyEntities(AURA_RADIUS, AURA_RADIUS, AURA_RADIUS)) {
            if (!(entity instanceof Player victim) || victim.equals(self)) {
                continue;
            }
            if (victim.isDead() || !victim.isOnline()) {
                continue;
            }
            if (victim.getLocation().distanceSquared(center) > radiusSquared) {
                continue;
            }
            if (!faction.isHostileTo(victim.getUniqueId())) {
                continue;
            }
            // 对方没有角色实例或特殊值组件时它自己返回 0，不用再判
            sante.decreaseSanTE(victim.getUniqueId(), AURA_SANTE_DRAIN);
        }
    }

    /** 本实例的玩家，离线或服务集未绑定时返回 {@code null}。 */
    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }
}
