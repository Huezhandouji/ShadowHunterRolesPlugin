package com.shadowHunterRolesPlugin.roleComponent.custom.resist.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistFov;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistState;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistStrugglePassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistSwordSwing;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistVfx;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 「抗争」二技能「命运的征服」，引导 0.5 秒（缓慢 II、抗性 III、禁跳并锁定其它技能与主武器）后连续发动三段巨剑斩击，命中造成倍率剑气伤害、击退 2、0.1 秒高速下压击落、FOV 脉冲并增加 3 秒战斗时间，命中过任意目标收尾时赋予 1 秒速度 III。 */
public class ResistConquestSkill extends Skill {

    public static final String ID = "resist_conquest_skill";

    public static final int COOLDOWN_TICKS = 300;

    public static final int CHANNEL_TICKS = 10;

    public static final int GAP_1_TICKS = 8;

    public static final int GAP_2_TICKS = 14;

    public static final int FINISH_TICKS = 10;

    public static final double RADIUS = 8.0d;

    public static final double FINAL_RADIUS = 9.0d;

    public static final double VERTICAL_TOLERANCE = 3.5d;

    public static final double MULT_FIRST = 1.5d;
    public static final double MULT_FINAL = 2.0d;

    public static final double KNOCKBACK = 2.0d;

    public static final int SLAM_TICKS = 2;

    public static final double SLAM_VELOCITY = 4.0d;

    public static final int BATTLE_ADD = 3;

    public static final int SPEED_REWARD_TICKS = 20;

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private FactionComponent faction;
    private ResistStrugglePassive passive;
    private ResistFloatingTextComponent voice;
    private HotbarRenderComponent render;

    private int phase;
    private int timer;
    private int chargeTick;
    private boolean anyHit;
    private final List<UUID> slamTargets = new ArrayList<>();
    private final java.util.Map<UUID, Boolean> flightBefore = new java.util.HashMap<>();
    private int slamUntil;

    private ResistSwordSwing swing;

    public ResistConquestSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<ResistConquestSkill> {

        public Specification() {
            super(Component.text("命运的征服"),
                    List.of(
                            Component.text("引导 0.5 秒：期间缓慢 II、抗性 III、不可跳跃、禁用其它技能与主武器"),
                            Component.text("第一刀（右→左，r8）：1.5 倍剑气伤害 + 击退 2 + 击落"),
                            Component.text("0.4 秒后第二刀（左→右，r8）：同上"),
                            Component.text("0.7 秒后第三刀（上→下砸地，r9）：2.0 倍剑气伤害，命中触发 0.1 秒 FOV 放大"),
                            Component.text("每命中一人 +3 秒战斗时间；任意一刀命中 ⇒ 收尾获得速度 III 1 秒；冷却 15 秒")
                    ),
                    300, 0, Material.QUARTZ);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(BuffComponent.class).requires(FactionComponent.class)
                    .requires(ResistStrugglePassive.class);
        }

        @Override
        public ResistConquestSkill create(String id, ComponentServicesPort services) {
            return new ResistConquestSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        passive = svc().components().get(ResistStrugglePassive.class);
        voice = getComponent(ResistFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
    }

    @Override
    public void stop() {
        if (swing != null) {
            swing.remove();
            swing = null;
        }
        cleanupEffects();
        ResistState.unlock(svc().self().player());
        phase = 0;
        timer = 0;
        restoreFlight();
        vitals = null;
        sante = null;
        buff = null;
        faction = null;
        passive = null;
        voice = null;
        render = null;
    }

    @Override
    protected boolean canUse() {
        Player owner = svc().self().player();
        if (owner == null) {
            return false;
        }
        if (ResistState.isLocked(owner, Bukkit.getCurrentTick())) {
            return false;
        }
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return 0;
    }

    // ===== 施放与每刻推进 =====

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || !canUse() || isCoolingDown()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        startCooldown(COOLDOWN_TICKS);
        phase = 1;
        timer = CHANNEL_TICKS;
        chargeTick = 0;
        anyHit = false;
        slamTargets.clear();
        flightBefore.clear();
        slamUntil = 0;
        ResistState.lock(owner, now, CHANNEL_TICKS + GAP_1_TICKS + GAP_2_TICKS + FINISH_TICKS + 5);

        maintainControl(owner, now);
        World world = owner.getWorld();
        if (world != null) {
            ResistSound.conquestCharge(world, owner.getLocation(), 0);
            ResistVfx.conquestCharge(world, owner.getLocation(), 0);
        }
        if (voice != null) {
            voice.saySkill(owner, ResistFloatingTextComponent.MOMENT_SKILL_CONQUEST);
        }
        if (render != null) {
            render.requestRepaint();
        }
    }

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (phase == 0) {
            return;
        }
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            finish(false);
            return;
        }
        int now = Bukkit.getCurrentTick();
        maintainControl(owner, now);
        tickSlam(now);
        if (swing != null && !swing.tick()) {
            swing = null;
        }

        World world = owner.getWorld();
        if (world == null) {
            finish(false);
            return;
        }

        switch (phase) {
            case 1 -> {
                chargeTick++;
                if (chargeTick % 2 == 0) {
                    ResistVfx.conquestCharge(world, owner.getLocation(), chargeTick);
                }
                if (chargeTick % 4 == 0) {
                    ResistSound.conquestCharge(world, owner.getLocation(), chargeTick / 4);
                }
                if (--timer <= 0) {
                    slash(owner, 1);
                    phase = 2;
                    timer = GAP_1_TICKS;
                }
            }
            case 2 -> {
                if (chargeTick++ % 2 == 0) {
                    ResistVfx.conquestCharge(world, owner.getLocation(), chargeTick);
                }
                if (--timer <= 0) {
                    slash(owner, 2);
                    phase = 3;
                    timer = GAP_2_TICKS;
                }
            }
            case 3 -> {
                if (chargeTick++ % 2 == 0) {
                    ResistVfx.conquestCharge(world, owner.getLocation(), chargeTick);
                }
                if (--timer <= 0) {
                    slash(owner, 3);
                    phase = 4;
                    timer = FINISH_TICKS;
                }
            }
            default -> {
                if (--timer <= 0) {
                    finish(anyHit);
                }
            }
        }
    }

    // ===== 斩击与击落 =====

    private void slash(Player owner, int stage) {
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        Location eye = owner.getEyeLocation();
        Vector flat = horizontal(eye.getDirection());
        double radius = stage >= 3 ? FINAL_RADIUS : RADIUS;
        double mult = stage >= 3 ? MULT_FINAL : MULT_FIRST;
        double physical = (passive != null ? passive.swordQiPhysical() : ResistStrugglePassive.SWORD_QI_PHYSICAL) * mult;

        ResistVfx.conquestSlash(world, eye, flat, stage);
        ResistSound.conquestSlash(world, eye, stage);

        if (swing != null) {
            swing.remove();
        }
        swing = ResistSwordSwing.spawn(world, eye, flat, stage);

        Vector side = new Vector(-flat.getZ(), 0d, flat.getX());   
        double pushSign = stage == 2 ? -1d : 1d;                    
        for (Player target : world.getNearbyPlayers(eye, radius + 2.0d)) {
            if (target == null || target.equals(owner) || !isAlive(target) || !isHostile(target)) {
                continue;
            }
            Location center = target.getLocation().clone().add(0d, 1d, 0d);
            Vector delta = center.toVector().subtract(eye.toVector());
            Vector flatDelta = new Vector(delta.getX(), 0d, delta.getZ());
            if (flatDelta.length() > radius) {
                continue;
            }
            if (flatDelta.dot(flat) <= 0d) {
                continue;   
            }
            if (Math.abs(delta.getY()) > VERTICAL_TOLERANCE) {
                continue;
            }

            if (vitals != null) {
                vitals.physicalDamage(target, owner, physical);
            }
            if (sante != null) {
                int special = passive != null ? passive.rollSpecial() : 3;
                sante.decreaseSanTE(target.getUniqueId(), (int) Math.round(special * mult));
            }
            target.setNoDamageTicks(0);

            flightBefore.put(target.getUniqueId(), target.getAllowFlight());
            target.setAllowFlight(false);
            target.setFlying(false);
            target.setGliding(false);
            Vector push = stage >= 3 ? flat : side;
            target.setVelocity(push.clone().multiply(pushSign * KNOCKBACK).setY(-SLAM_VELOCITY));
            slamTargets.add(target.getUniqueId());
            slamUntil = Bukkit.getCurrentTick() + SLAM_TICKS;

            ResistFov.punch(owner, Bukkit.getCurrentTick(), 2);

            ResistVfx.conquestHit(world, target.getLocation(), stage);
            ResistSound.conquestHit(world, target.getLocation());
            if (passive != null) {
                passive.addBattleSeconds(owner, BATTLE_ADD, Bukkit.getCurrentTick());
            }
            anyHit = true;
        }
    }

    private void tickSlam(int now) {
        if (slamTargets.isEmpty()) {
            return;
        }
        if (now >= slamUntil) {
            restoreFlight();
            return;
        }
        for (UUID id : slamTargets) {
            Player target = Bukkit.getPlayer(id);
            if (target == null || !target.isOnline() || target.isDead()) {
                continue;
            }
            target.setFallDistance(0f);
            Vector current = target.getVelocity();
            target.setVelocity(new Vector(current.getX(), -SLAM_VELOCITY, current.getZ()));
        }
    }

    // ===== 控制与收尾 =====

    private void maintainControl(Player owner, int now) {
        if (buff == null) {
            return;
        }
        buff.applyPotionEffect(PotionEffectType.SLOWNESS, 10, 1);     
        buff.applyPotionEffect(PotionEffectType.RESISTANCE, 10, 2);   
        buff.applyPotionEffect(PotionEffectType.JUMP_BOOST, 10, 128); 
        ResistState.lock(owner, now, 4);                              
        ResistState.protectBuffs(owner, now, 10);                     
    }

    private void finish(boolean rewardSpeed) {
        Player owner = svc().self().player();
        if (swing != null) {
            swing.remove();
            swing = null;
        }
        phase = 0;
        timer = 0;
        restoreFlight();
        cleanupEffects();
        ResistState.unlock(owner);
        if (owner != null && rewardSpeed && buff != null) {
            buff.applyPotionEffect(PotionEffectType.SPEED, SPEED_REWARD_TICKS, 2);   
            ResistState.protectBuffs(owner, Bukkit.getCurrentTick(), SPEED_REWARD_TICKS + 5);
        }
    }

    private void restoreFlight() {
        for (UUID id : slamTargets) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline() && Boolean.TRUE.equals(flightBefore.get(id))) {
                player.setAllowFlight(true);
            }
        }
        slamTargets.clear();
        flightBefore.clear();
    }

    private void cleanupEffects() {
        if (buff != null) {
            buff.removePotionEffect(PotionEffectType.SLOWNESS);
            buff.removePotionEffect(PotionEffectType.RESISTANCE);
            buff.removePotionEffect(PotionEffectType.JUMP_BOOST);
        }
    }

    // ===== 工具与读口 =====

    private static Vector horizontal(Vector vector) {
        if (vector == null) {
            return new Vector(0d, 0d, 1d);
        }
        Vector flat = new Vector(vector.getX(), 0d, vector.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            return new Vector(0d, 0d, 1d);
        }
        return flat.normalize();
    }

    private boolean isHostile(Player other) {
        return faction != null && faction.isHostileTo(other.getUniqueId());
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d
                && player.getGameMode() != org.bukkit.GameMode.CREATIVE
                && player.getGameMode() != org.bukkit.GameMode.SPECTATOR;
    }

    public int phase() {
        return phase;
    }
}
