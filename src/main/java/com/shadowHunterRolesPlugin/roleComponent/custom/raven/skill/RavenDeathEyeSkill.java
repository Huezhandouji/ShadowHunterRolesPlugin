package com.shadowHunterRolesPlugin.roleComponent.custom.raven.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.mainWeapon.RavenRevolverMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenAirMobilityPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenFloatingTextComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * 「林晨霜」二技能「死亡之眼」，瞬间按单价补齐弹药并锁定 20 格内敌人 0.5 秒后经主武器连发通道倾泻全部弹药，周围无敌人或归属窗口内击杀时刷新一技能冷却。
 * <p>地面形态先跃起 3 格并触发浮空与机动充能，浮空形态每发命中额外回复 2 点生命。击杀充能由被动统一处理，本技能仅负责刷新一技能。
 */
public class RavenDeathEyeSkill extends Skill {

    public static final String ID = "raven_death_eye_skill";

    public static final int COOLDOWN_TICKS = 400;

    private static final int ENERGY_COST = 0;

    public static final int RELOAD_ENERGY_PER_BULLET = 3;

    public static final double JUMP_HEIGHT = 3.0d;

    public static final int LOCK_TICKS = 10;

    public static final double LOCK_RANGE = 20.0d;

    public static final double LIFE_STEAL_HEAL = 2d;

    /** 连发结束后的击杀归属窗口（刻），用于判定是否刷新一技能冷却。 */
    public static final int KILL_ATTRIBUTION_TICKS = 60;

    private VitalsComponent vitals;
    private BuffComponent buff;
    private EnergyComponent energy;
    private RavenAirMobilityPassive flight;

    private RavenFloatingTextComponent voice;
    private RavenRevolverMainWeapon weapon;
    private RavenSkyStrikeSkill skyStrike;
    private HotbarRenderComponent render;

    private VitalsComponent.PlayerKilledListener killEntry;

    private int lockUntilTick;

    private List<Player> pendingTargets = List.of();

    private boolean pendingHealOnHit;

    private int killWindowUntilTick;

    public RavenDeathEyeSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<RavenDeathEyeSkill> {

        public Specification() {
            super(Component.text("死亡之眼"),
                    List.of(
                            Component.text("地面：0.2 秒内向上跃起 3 格，瞬间补齐子弹（每发 3 能量），"),
                            Component.text("      0.5 秒内锁定 r20 内所有敌人并轮流射出全部弹药（每发间隔 0.1 秒）"),
                            Component.text("地面使用后若处于空中：触发浮空机动、刷新机动 CD 间隔、存储一个主动机动"),
                            Component.text("浮空：快速装填并锁定 r20 内所有敌人齐射，每发命中额外回复自己 2 点生命"),
                            Component.text("周围无敌人 ⇒ 刷新一技能 CD；此技能击杀 ⇒ 刷新一技能 CD"),
                            Component.text("冷却 20 秒")
                    ),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.ENDER_EYE);
            requires(VitalsComponent.class).requires(BuffComponent.class)
                    .requires(EnergyComponent.class)
                    .requires(RavenAirMobilityPassive.class)
                    .requires(RavenRevolverMainWeapon.class).requires(RavenSkyStrikeSkill.class)
                    .requires(RavenFloatingTextComponent.class);
        }

        @Override
        public RavenDeathEyeSkill create(String id, ComponentServicesPort services) {
            return new RavenDeathEyeSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        flight = svc().components().get(RavenAirMobilityPassive.class);
        voice = svc().components().get(RavenFloatingTextComponent.class);
        weapon = svc().components().get(RavenRevolverMainWeapon.class);
        skyStrike = svc().components().get(RavenSkyStrikeSkill.class);
        render = getComponent(HotbarRenderComponent.class);
        lockUntilTick = 0;
        pendingTargets = List.of();
        pendingHealOnHit = false;
        killWindowUntilTick = 0;

        if (vitals != null) {
            killEntry = vitals.addPlayerKilledListener(this, event -> {
                if (event == null) {
                    return;
                }
                Player self = svc().self().player();
                if (self != null && event.getKiller() != self) {
                    return;
                }
                if (org.bukkit.Bukkit.getCurrentTick() > killWindowUntilTick) {
                    return;     
                }
                refreshSkyStrike();
            });
        }
    }

    @Override
    public void stop() {
        if (vitals != null && killEntry != null) {
            vitals.removePlayerKilledListener(killEntry);
        }
        killEntry = null;
        lockUntilTick = 0;
        pendingTargets = List.of();
        pendingHealOnHit = false;
        killWindowUntilTick = 0;
        vitals = null;
        buff = null;
        energy = null;
        flight = null;
        voice = null;
        weapon = null;
        skyStrike = null;
        render = null;
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        if (lockUntilTick <= 0) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            lockUntilTick = 0;
            pendingTargets = List.of();
            return;
        }
        int now = org.bukkit.Bukkit.getCurrentTick();
        if (RavenRevolverMainWeapon.isLockBlinkOn(now)) {
            for (Player target : pendingTargets) {
                if (target != null && target.isOnline() && !target.isDead()) {
                    RavenVfx.ravenLockMarker(owner.getWorld(), owner.getLocation(),
                            target.getLocation(), now * 0.4d);
                }
            }
        }
        if (now < lockUntilTick) {
            return;
        }
        lockUntilTick = 0;
        fireVolley(owner);
    }

    private void fireVolley(Player owner) {
        if (weapon == null) {
            return;
        }
        List<Player> targets = pendingTargets;
        boolean heal = pendingHealOnHit;
        pendingTargets = List.of();
        pendingHealOnHit = false;
        if (targets.isEmpty()) {
            return;
        }
        int shots = weapon.ammo();      
        if (shots <= 0) {
            return;     
        }
        weapon.startVolley(targets, shots, heal);
        killWindowUntilTick = org.bukkit.Bukkit.getCurrentTick() + KILL_ATTRIBUTION_TICKS;
        RavenSound.ravenLockOnSound(owner.getWorld(), owner.getLocation());
    }

    // ===== 施放 =====

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || buff == null || !buff.canCastSkill() || weapon == null) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        boolean hovering = flight != null && flight.isHovering();

        int loaded = weapon.instantReload(RELOAD_ENERGY_PER_BULLET);
        if (hovering) {
            RavenSound.ravenAirQuickLoadSound(world, owner.getLocation());
            RavenVfx.ravenQuickLoad(world, owner.getLocation().clone().add(0d, 1d, 0d));
        } else {
            RavenSound.ravenDeathEyeReloadSound(world, owner.getLocation());
            RavenVfx.ravenFullReloadBurst(world, owner.getLocation().clone().add(0d, 1d, 0d));
        }
        if (loaded <= 0) {
            RavenSound.ravenRevolverDryFireSound(world, owner.getLocation());
        }

        if (!hovering) {
            Location origin = owner.getLocation();
            Location destination = origin.clone();
            destination.setY(jumpTargetY(origin.getY()));
            owner.teleport(destination);
            owner.setFallDistance(0f);
            RavenSound.ravenDeathEyeJumpSound(world, origin);
            RavenVfx.ravenDeathEyeJumpBurst(world, origin);
        }

        if (voice != null) {
            voice.saySkill(owner, RavenFloatingTextComponent.MOMENT_SKILL_DEADEYE);
        }

        List<Player> targets = weapon.lockTargetsInRange(owner, LOCK_RANGE);

        if (targets.isEmpty()) {
            refreshSkyStrike();
            RavenSound.ravenDeathEyeRefreshSound(world, owner.getLocation());
            startCooldown();
            return;
        }

        pendingTargets = targets;
        pendingHealOnHit = hovering;     
        lockUntilTick = org.bukkit.Bukkit.getCurrentTick() + LOCK_TICKS;
        for (Player target : targets) {
            RavenVfx.ravenLockConfirm(world, target.getLocation());
        }

        if (!hovering && flight != null) {
            flight.enterHover();
            flight.grantCharge();
            weapon.resetAirDashInterval();
        }
        startCooldown();
    }

    private void refreshSkyStrike() {
        if (skyStrike != null) {
            skyStrike.settleImmediately();
        }
        Player owner = svc().self().player();
        if (owner != null) {
            RavenSound.ravenDeathEyeRefreshSound(owner.getWorld(), owner.getLocation());
        }
    }

    @Override
    protected boolean canUse() {
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    // ===== 纯函数 =====

    /** 计算地面形态跃起 3 格后的目标 Y 坐标。 */
    public static double jumpTargetY(double originY) {
        return originY + JUMP_HEIGHT;
    }

    public static boolean lockExpired(int nowTick, int lockUntil) {
        return lockUntil > 0 && nowTick >= lockUntil;
    }
}
