package com.shadowHunterRolesPlugin.roleComponent.custom.lin.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinVfx;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * 「林」三技能「透骨钉」，发射射程 45 格、不穿墙的高速白色射线，命中造成 10 点物理伤害并在 0.3 秒内沿射线推进目标 8 格。
 * <p>推进途中撞墙会触发 2 秒眩晕、致盲与沉默并附带菱形围笼，未撞墙则施加 2 秒缓慢 IV 与致盲。持弓姿势仅在释放后的短脉冲窗口内维持，避免阻塞下一次交互输入。
 */
public class LinBoneNailSkill extends Skill {

    public static final String ID = "lin_skill_boneNail";

    public static final double MAX_RANGE = 45.0d;

    public static final double TRACE_STEP = 0.25d;

    public static final double HIT_PHYSICAL_DAMAGE = 10.0d;

    public static final double PUSH_DISTANCE = 8.0d;

    public static final int PUSH_TICKS = 6;

    public static final int BLOCKED_IMMOBILE_TICKS = 40;

    public static final int BLOCKED_BLIND_TICKS = 40;

    public static final int BLOCKED_SILENCE_TICKS = 40;

    public static final int FREE_SLOW_TICKS = 40;

    public static final int FREE_SLOW_AMPLIFIER = 3;

    public static final int FREE_BLIND_TICKS = 40;

    public static final int COOLDOWN_TICKS = 500;

    public static final int ENERGY_COST = 25;

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private EnergyComponent energy;
    private BuffComponent buff;

    // ===== 运行期状态 =====

    private LivingEntity pushTarget;

    private Vector pushDirection;

    private int pushRemaining;

    private boolean pushBlocked;

    private boolean pushPendingBlockedEffects;

    private int poseUntilTick = -1;

    private static final int POSE_PULSE_TICKS = 3;

    private float recoilRemainingPitch;

    private static final float RECOIL_TOTAL_PITCH = 6.0f;

    private static final int RECOIL_STEPS = 2;

    private static final float RECOIL_STEP_PITCH = RECOIL_TOTAL_PITCH / RECOIL_STEPS;

    private boolean wasReady;

    private int readyContractAtTick = -1;

    private int readyBlazeAtTick = -1;

    private LivingEntity pinnedTarget;

    private int pinnedRemaining;

    public LinBoneNailSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<LinBoneNailSkill> {

        public Specification() {
            super(Component.text("透骨钉"),
                    List.of(
                            Component.text("就绪持握时手部勾勒白灰科幻狙击枪，开火瞬间转为持弓动作"),
                            Component.text("释放一条每秒前进30格的白色螺旋射线，不穿透墙壁"),
                            Component.text("命中造成10点物理伤害，并将目标沿射线方向推动8格（0.3秒）"),
                            Component.text("若被墙壁阻挡：无法移动2秒、致盲2秒、沉默2秒"),
                            Component.text("若未被阻挡：缓慢IV与致盲，各2秒"),
                            Component.text("冷却：25秒；能量消耗：25")
                    ),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.NETHER_STAR);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(EnergyComponent.class).requires(BuffComponent.class);
        }

        @Override
        public LinBoneNailSkill create(String id, ComponentServicesPort services) {
            return new LinBoneNailSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        clearPush();
        clearPin();
        recoilRemainingPitch = 0f;
        /** 初始化就绪边沿标记，避免装配瞬间误播就绪提示音。 */
        Player owner = svc().self().player();
        wasReady = owner != null && isReadyHeld(owner);
        readyContractAtTick = -1;
        readyBlazeAtTick = -1;
    }

    /** 停用时收回持弓姿势并清空推动、钉墙与后坐力状态。 */
    @Override
    public void stop() {
        Player owner = svc().self().player();
        if (owner != null && owner.isHandRaised()) {
            owner.clearActiveItem();
        }
        poseUntilTick = -1;
        clearPush();
        clearPin();
        recoilRemainingPitch = 0f;
        wasReady = false;
        readyContractAtTick = -1;
        readyBlazeAtTick = -1;
    }

    /** 每刻推进后坐力、就绪三连延时音、钉墙围笼、推动状态机、持弓脉冲回收与手部狙击枪特效。 */
    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            clearPush();
            clearPin();
            poseUntilTick = -1;
            recoilRemainingPitch = 0f;
            wasReady = false;
            readyContractAtTick = -1;
            readyBlazeAtTick = -1;
            return;
        }
        int now = Bukkit.getCurrentTick();

        advanceRecoil(owner);

        if (readyContractAtTick >= 0 && now >= readyContractAtTick) {
            readyContractAtTick = -1;
            LinSound.boneNailReadyContractSound(owner.getWorld(), owner.getLocation());
        }
        if (readyBlazeAtTick >= 0 && now >= readyBlazeAtTick) {
            readyBlazeAtTick = -1;
            LinSound.boneNailReadyBlazeSound(owner.getWorld(), owner.getLocation());
        }

        boolean ready = isReadyHeld(owner);
        if (ready && !wasReady) {
            LinSound.boneNailReadyShiftSound(owner.getWorld(), owner.getLocation());
            readyContractAtTick = now + LinSound.READY_CONTRACT_DELAY_TICKS;
            readyBlazeAtTick = now + LinSound.READY_BLAZE_DELAY_TICKS;
        }
        wasReady = ready;

        advancePin();

        if (pushRemaining > 0) {
            advancePush();
            return;
        }

        if (poseUntilTick >= 0 && now >= poseUntilTick) {
            poseUntilTick = -1;
            if (owner.isHandRaised()) {
                owner.clearActiveItem();
            }
        }

        if (ready) {
            World world = owner.getWorld();
            if (world != null) {
                LinVfx.boneNailRifle(world, owner.getEyeLocation(), owner.getEyeLocation().getDirection());
            }
        }
    }

    /** 分步抬升视角俯仰角模拟后坐力，保持水平偏航角不变。 */
    private void advanceRecoil(Player owner) {
        if (recoilRemainingPitch <= 0f) {
            return;
        }
        float step = Math.min(RECOIL_STEP_PITCH, recoilRemainingPitch);
        recoilRemainingPitch -= step;
        Location loc = owner.getLocation();
        float newPitch = clampPitch(loc.getPitch() - step);
        Location rotated = loc.clone();
        rotated.setPitch(newPitch);
        owner.teleport(rotated);
    }

    /** 将俯仰角限制在原版合法区间 {@code [-90, 90]} 内。 */
    public static float clampPitch(float pitch) {
        return Math.max(-90f, Math.min(90f, pitch));
    }

    /** 释放透骨钉，同刻完成射线追踪、伤害与推动结算、整条光束绘制及短暂持弓脉冲。 */
    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        if (energy == null || energy.current() < ENERGY_COST) {
            return;
        }

        Location eye = owner.getEyeLocation();
        Vector direction = eye.getDirection().clone();
        if (direction.lengthSquared() < 1.0E-9d) {
            return;
        }
        direction.normalize();

        energy.decrease(ENERGY_COST);

        Impact impact = traceImpact(eye, direction, MAX_RANGE, owner.getUniqueId());
        Location end = impact.point();

        LinSound.boneNailShotSound(world, eye);
        LinVfx.boneNailMuzzleFlash(world, eye, direction);
        LinVfx.boneNailBeam(world, eye, end, 0d);
        startRecoil();

        if (impact.victim() instanceof LivingEntity living) {
            if (vitals != null) {
                vitals.physicalDamage(living, owner, HIT_PHYSICAL_DAMAGE);
            }
            Location body = living.getLocation().clone().add(0d, 1d, 0d);
            LinVfx.boneNailImpact(world, body);
            LinVfx.boneNailCopperSpark(world, body);
            LinVfx.boneNailPierce(world, body, direction);
            LinSound.boneNailHitSound(world, living.getLocation());
            beginPush(living, direction);
        }

        owner.startUsingItem(EquipmentSlot.HAND);
        poseUntilTick = Bukkit.getCurrentTick() + POSE_PULSE_TICKS;

        startCooldown();
    }

    private void startRecoil() {
        recoilRemainingPitch = RECOIL_TOTAL_PITCH;
    }

    // ===== 推动与钉墙状态机 =====

    /** 启动或刷新目标的 0.3 秒 8 格推动状态。 */
    private void beginPush(LivingEntity target, Vector direction) {
        pushTarget = target;
        pushDirection = direction.clone();
        pushRemaining = PUSH_TICKS;
        pushBlocked = false;
        pushPendingBlockedEffects = true;
    }

    private void clearPush() {
        pushTarget = null;
        pushDirection = null;
        pushRemaining = 0;
        pushBlocked = false;
        pushPendingBlockedEffects = false;
    }

    /** 推进单刻目标位移，撞墙时立即中断并结算钉墙控制，推完全程则结算未阻挡效果。 */
    private void advancePush() {
        LivingEntity target = pushTarget;
        if (target == null || target.isDead() || !target.isValid() || pushDirection == null) {
            clearPush();
            return;
        }
        World world = target.getWorld();
        if (world == null) {
            clearPush();
            return;
        }

        double step = PUSH_DISTANCE / PUSH_TICKS;
        Location from = target.getLocation();
        Location next = from.clone().add(pushDirection.clone().multiply(step));

        if (!isPassable(next)) {
            pushRemaining = 0;
            applyBlockedEffects(target);
            LinSound.boneNailWallStopSound(world, from);
            LinVfx.boneNailPinBurst(world, target.getLocation().clone().add(0d, 1d, 0d));
            beginPin(target);
            clearPush();
            return;
        }

        target.teleport(next);
        target.setFallDistance(0f);
        pushRemaining--;

        if (pushRemaining <= 0) {
            applyFreeEffects(target);
            clearPush();
        }
    }

    /** 结算撞墙控制，对玩家施加眩晕、致盲与沉默，对非玩家施加缓慢与致盲。 */
    private void applyBlockedEffects(LivingEntity target) {
        if (buff == null || !(target instanceof Player player)) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                    BLOCKED_IMMOBILE_TICKS, 6, true, false, false));
            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,
                    BLOCKED_BLIND_TICKS, 0, true, false, false));
            return;
        }
        buff.addTo(player, BuffType.STUN, BLOCKED_IMMOBILE_TICKS);
        target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,
                BLOCKED_BLIND_TICKS, 0, true, false, false));
    }

    /** 结算未撞墙效果，施加 2 秒缓慢 IV 与致盲。 */
    private void applyFreeEffects(LivingEntity target) {
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                FREE_SLOW_TICKS, FREE_SLOW_AMPLIFIER, true, false, false));
        target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,
                FREE_BLIND_TICKS, 0, true, false, false));
    }

    /** 进入 2 秒钉墙围笼状态，每刻在目标周围绘制 3 个平面菱形。 */
    private void beginPin(LivingEntity target) {
        pinnedTarget = target;
        pinnedRemaining = BLOCKED_IMMOBILE_TICKS;
    }

    private void clearPin() {
        pinnedTarget = null;
        pinnedRemaining = 0;
    }

    /** 推进钉墙围笼特效并在到期或目标失效时清理状态。 */
    private void advancePin() {
        if (pinnedRemaining <= 0) {
            return;
        }
        LivingEntity target = pinnedTarget;
        if (target == null || target.isDead() || !target.isValid()) {
            clearPin();
            return;
        }
        World world = target.getWorld();
        if (world == null) {
            clearPin();
            return;
        }
        double phase = pinnedRemaining * 0.08d;
        LinVfx.boneNailPinDiamonds(world, target.getLocation().clone().add(0d, 1d, 0d), phase);
        pinnedRemaining--;
        if (pinnedRemaining <= 0) {
            clearPin();
        }
    }

    // ===== 射线追踪 =====

    /** 射线追踪结果，包含终点坐标与命中实体。 */
    public record Impact(Location point, Entity victim) { }

    /** 沿射线按步长追踪首个命中的敌对实体或阻挡方块，未命中时返回最大射程点。 */
    public Impact traceImpact(Location origin, Vector dir, double range, java.util.UUID shooter) {
        if (origin == null || origin.getWorld() == null || dir == null) {
            return new Impact(origin, null);
        }
        Vector unit = dir.clone();
        if (unit.lengthSquared() < 1.0E-9d) {
            return new Impact(origin, null);
        }
        unit.normalize();
        World world = origin.getWorld();
        Location last = origin.clone();
        for (double t = 0d; t <= range + 1.0E-6d; t += TRACE_STEP) {
            Location point = origin.clone().add(unit.clone().multiply(t));
            Entity victim = firstEntityAt(world, point, shooter);
            if (victim != null) {
                return new Impact(point, victim);
            }
            if (!isPassable(point)) {
                return new Impact(last, null);
            }
            last = point;
        }
        return new Impact(origin.clone().add(unit.clone().multiply(range)), null);
    }

    private Entity firstEntityAt(World world, Location point, java.util.UUID shooter) {
        if (world == null) {
            return null;
        }
        for (Entity entity : world.getNearbyEntities(point, 0.6d, 0.9d, 0.6d)) {
            if (!(entity instanceof LivingEntity) || entity.isDead() || !entity.isValid()) {
                continue;
            }
            if (shooter != null && entity.getUniqueId().equals(shooter)) {
                continue;
            }
            return entity;
        }
        return null;
    }

    private static boolean isPassable(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Block feet = at.getBlock();
        Block head = at.clone().add(0d, 1d, 0d).getBlock();
        return feet.isPassable() && head.isPassable();
    }

    // ===== 就绪判定与外观 =====

    private boolean isReadyHeld(Player owner) {
        if (owner == null || isCoolingDown() || !canUse()) {
            return false;
        }
        ItemStack main = owner.getInventory().getItemInMainHand();
        return main != null && getId().equals(Skill.Utils.getSkillId(main));
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    /** 构建技能物品，就绪或仅缺能量时附加附魔光效以区分冷却状态。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (stack == null) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (!isCoolingDown() && canUse() && currentEnergy() >= getEnergyCost()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
            return stack;
        }
        if (!isCoolingDown() && canUse() && currentEnergy() < getEnergyCost()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    // ===== 状态读口 =====

    public boolean pushing() {
        return pushRemaining > 0;
    }

    public int pushRemainingTicks() {
        return Math.max(0, pushRemaining);
    }

    static int currentTick() {
        return Bukkit.getCurrentTick();
    }
}
