package com.shadowHunterRolesPlugin.roleComponent.custom.raven.mainWeapon;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenAirMobilityPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenFloatingTextComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * 「绯红渡鸦」主武器「散华『改』」（弩），近战造成 12 点物理与 3 到 6 点特殊值伤害（0.4 秒冷却），地面右键发射全威力弹、丢出逐发换弹。
 * <p>浮空状态下左键切换锁定或单发模式，锁定模式右键蓄力 0.8 秒后轮流锁定视野内最多 3 名敌人连射，空中丢出则消耗 1 层机动快装 2 发并在 0.2 秒内前冲 8 格且刷新浮空。
 */
public class RavenRevolverMainWeapon extends MainWeapon {

    public static final String ID = "raven_revolver_main_weapon";

    // ===== 近战参数 =====

    public static final int MELEE_COOLDOWN_TICKS = 8;

    private static final double ATTACK_SPEED_VALUE = 100d;

    private static final NamespacedKey ATTACK_SPEED_KEY =
            KeyFactory.Registry.of("raven_revolver_attack_speed");

    public static final double MELEE_PHYSICAL_DAMAGE = 12d;

    public static final int MELEE_SANTE_MIN = 3;
    public static final int MELEE_SANTE_MAX = 6;

    public static final double MELEE_KNOCKBACK_STRENGTH = 2d;

    // ===== 射击参数 =====

    public static final int MAGAZINE_SIZE = 6;

    public static final int SHOT_COOLDOWN_TICKS = 14;

    public static final int AMMO_REGEN_TICKS = 40;

    public static final int AMMO_REGEN_ENERGY_COST = 3;

    public static final double BULLET_SPEED_BLOCKS_PER_TICK = 1.0d;

    public static final double BULLET_MAX_RANGE = 40.0d;

    public static final double BULLET_HIT_RADIUS = 0.75d;

    public static final double BULLET_PHYSICAL_DAMAGE = 10d;

    public static final int BULLET_SANTE_MIN = 3;
    public static final int BULLET_SANTE_MAX = 6;

    // ===== 换弹参数 =====

    public static final int RELOAD_TICKS_PER_BULLET = 10;

    public static final int RELOAD_ENERGY_PER_BULLET = 3;

    // ===== 空中机动 =====

    public static final double AIR_DASH_DISTANCE = 8.0d;

    public static final double AIR_DASH_STEP = 0.5d;

    public static final int AIR_DASH_STEPS = 4;

    public static final double AIR_DASH_STEP_PER_TICK = AIR_DASH_DISTANCE / AIR_DASH_STEPS;

    public static final int AIR_QUICK_LOAD_AMOUNT = 2;

    // ===== 锁定射击 =====

    public static final int LOCK_CHARGE_TICKS = 16;

    public static final int LOCK_SHOTS = 3;

    public static final int LOCK_SHOT_INTERVAL_TICKS = 2;

    public static final double LOCK_RANGE = 20.0d;

    public static final double LOCK_FOV_HALF_DEGREES = 50.0d;

    public static final int LOCK_BLINK_PERIOD_TICKS = 5;

    public static final int LOCK_BLINK_ON_TICKS = 2;

    // ===== 协作组件 =====

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private EnergyComponent energy;
    private FactionComponent faction;
    private RavenAirMobilityPassive flight;

    private RavenFloatingTextComponent voice;

    private HotbarRenderComponent render;

    private final Random random = new Random();

    // ===== 运行期状态 =====

    private int ammo = MAGAZINE_SIZE;

    private int nextShotTick;

    private int ammoRegenTick;

    private boolean reloading;

    private int reloadTick;

    private boolean charging;

    private int chargeUntilTick;

    private int volleyRemaining;

    private int volleyNextShotTick;

    private int volleyShotIndex;

    private List<Player> volleyTargets = List.of();

    private boolean volleyHealOnHit;

    private final List<Bullet> bullets = new ArrayList<>();

    private int nextAirDashTick;

    private int airDashRemaining;

    private Location airDashFrom;

    private Vector airDashStep = new Vector();

    private String lastRenderSignature = "";

    private static final class Bullet {
        private Location at;
        private final Vector direction;
        private double travelled;
        private final boolean healShooterOnHit;

        private Bullet(Location at, Vector direction, boolean healShooterOnHit) {
            this.at = at;
            this.direction = direction;
            this.healShooterOnHit = healShooterOnHit;
        }
    }

    public RavenRevolverMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 构建暗红「散华」与金黄「『改』」拼接的加粗斜体武器名称。 */
    public static Component weaponName() {
        return Component.text("散华")
                .color(NamedTextColor.DARK_RED)
                .decorate(TextDecoration.BOLD, TextDecoration.ITALIC)
                .append(Component.text("『改』")
                        .color(NamedTextColor.GOLD)
                        .decorate(TextDecoration.BOLD, TextDecoration.ITALIC));
    }

    public static final class Specification extends MainWeapon.Specification<RavenRevolverMainWeapon> {

        public Specification() {
            super(weaponName(),
                    List.of(
                            Component.text("近战：12 点物理伤害 + 3~6 点特殊值伤害，击退等级 2（冷却 0.4 秒）"),
                            Component.text("地面右键：发射全威力弹（10 点物理 + 3~6 点特殊值），弹匣 6 枚；每 2 秒消耗 3 能量回复 1 枚"),
                            Component.text("命中造成 10 点物理 + 3~6 点特殊值；子弹 20 格每秒，撞墙消失（击发间隔 0.7 秒）"),
                            Component.text("物品耐久条额外表达弹药量"),
                            Component.text("地面丢出武器：换弹，每发 0.5 秒 / 3 能量；换弹中不能射击，左键可打断"),
                            Component.text("浮空机动中：右键蓄力 0.8 秒锁定视野内 20 格的敌人，轮流射出 3 枚（间隔 0.1 秒）"),
                            Component.text("浮空机动中丢出：快装 2 发 + 0.2 秒内前冲 8 格并刷新浮空（耗 1 层机动，间隔 1 秒）"),
                            Component.text("空中左键：切换「锁定 / 单发」瞄准模式（经验球的叮声）"),
                            Component.text("击杀敌人立刻为主动机动充能一层；有层数时武器发光")
                    ),
                    Material.CROSSBOW,
                    MELEE_COOLDOWN_TICKS);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(BuffComponent.class).requires(EnergyComponent.class)
                    .requires(FactionComponent.class).requires(RavenAirMobilityPassive.class)
                    .requires(RavenFloatingTextComponent.class);
        }

        @Override
        public RavenRevolverMainWeapon create(String id, ComponentServicesPort services) {
            return new RavenRevolverMainWeapon(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        faction = svc().components().get(FactionComponent.class);
        flight = svc().components().get(RavenAirMobilityPassive.class);
        voice = svc().components().get(RavenFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        ammo = MAGAZINE_SIZE;
        resetTransientState();
    }

    @Override
    public void stop() {
        cancelAirDash(false);
        resetTransientState();
        vitals = null;
        sante = null;
        buff = null;
        energy = null;
        faction = null;
        flight = null;
        voice = null;
        render = null;
    }

    private void resetTransientState() {
        nextShotTick = 0;
        ammoRegenTick = 0;
        reloading = false;
        reloadTick = 0;
        charging = false;
        chargeUntilTick = 0;
        volleyRemaining = 0;
        volleyNextShotTick = 0;
        volleyShotIndex = 0;
        volleyTargets = List.of();
        volleyHealOnHit = false;
        bullets.clear();
        airDashRemaining = 0;
        airDashFrom = null;
        airDashStep = new Vector();
        lastRenderSignature = "";
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            reloading = false;
            charging = false;
            volleyRemaining = 0;
            bullets.clear();
            cancelAirDash(false);
            return;
        }
        advanceAirDash(owner);
        advanceAmmoRegen(owner);
        advanceReload(owner);
        advanceCharge(owner);
        advanceVolley(owner);
        advanceBullets(owner);
        if (flight != null) {
            flight.publishAmmo(ammo, MAGAZINE_SIZE);
        }
        requestRenderIfChanged();
    }

    /** 每 2 秒消耗能量自动回复 1 枚弹药，换弹期间暂停。 */
    private void advanceAmmoRegen(Player owner) {
        if (reloading) {
            ammoRegenTick = 0;
            return;
        }
        if (++ammoRegenTick < AMMO_REGEN_TICKS) {
            return;
        }
        ammoRegenTick = 0;
        int available = energy != null ? energy.current() : 0;
        if (!shouldRegenAmmo(ammo, MAGAZINE_SIZE, available)) {
            return;     
        }
        if (energy.tryConsume(AMMO_REGEN_ENERGY_COST)) {
            ammo++;
            RavenSound.ravenReloadClipSound(owner.getWorld(), owner.getLocation());
        }
    }

    /** 推进地面换弹节拍，每 0.5 秒消耗能量装填 1 发，能量不足时中止。 */
    private void advanceReload(Player owner) {
        if (!reloading) {
            return;
        }
        if (ammo >= MAGAZINE_SIZE) {
            finishReload(owner);
            return;
        }
        if (++reloadTick < RELOAD_TICKS_PER_BULLET) {
            return;
        }
        reloadTick = 0;
        int available = energy != null ? energy.current() : 0;
        if (available < RELOAD_ENERGY_PER_BULLET) {
            reloading = false;
            RavenSound.ravenReloadInterruptSound(owner.getWorld(), owner.getLocation());
            RavenVfx.ravenReloadInterrupt(owner.getWorld(), owner.getLocation().clone().add(0d, 1d, 0d));
            return;
        }
        if (energy.tryConsume(RELOAD_ENERGY_PER_BULLET)) {
            ammo++;
            Location mid = owner.getLocation().clone().add(0d, 1d, 0d);
            RavenSound.ravenReloadClipSound(owner.getWorld(), mid);
            RavenVfx.ravenReloadClip(owner.getWorld(), mid);
        }
        if (ammo >= MAGAZINE_SIZE) {
            finishReload(owner);
        }
    }

    private void finishReload(Player owner) {
        reloading = false;
        reloadTick = 0;
        RavenSound.ravenReloadFinishSound(owner.getWorld(), owner.getLocation());
    }

    /** 推进锁定蓄力进度环与目标闪烁标记，到期后结算锁定。 */
    private void advanceCharge(Player owner) {
        if (!charging) {
            return;
        }
        int now = org.bukkit.Bukkit.getCurrentTick();
        int total = Math.max(1, LOCK_CHARGE_TICKS);
        double progress = 1d - Math.max(0, chargeUntilTick - now) / (double) total;
        RavenVfx.ravenLockCharge(owner.getWorld(), owner.getLocation(), progress);

        if (isLockBlinkOn(now)) {
            for (Player target : collectLockTargets(owner)) {
                RavenVfx.ravenLockMarker(owner.getWorld(), owner.getLocation(), target.getLocation(),
                        progress * 6d);
            }
        }
        if (now >= chargeUntilTick) {
            resolveLockCharge(owner, collectLockTargets(owner));
        }
    }

    /** 结算蓄力锁定，有目标时排队三连发，无目标时仅提示落空且不消耗弹药。 */
    private void resolveLockCharge(Player owner, List<Player> candidates) {
        charging = false;
        chargeUntilTick = 0;
        World world = owner.getWorld();
        if (candidates.isEmpty()) {
            RavenSound.ravenLockNoTargetSound(world, owner.getLocation());
            if (voice != null) {
                voice.saySpecial(owner, RavenFloatingTextComponent.MOMENT_NO_TARGET);
            }
            return;             
        }
        RavenSound.ravenLockSuccessSound(world, owner.getLocation());
        for (Player target : candidates) {
            RavenVfx.ravenLockConfirm(world, target.getLocation());
        }
        startVolley(candidates, LOCK_SHOTS, false);
    }

    /** 按间隔推进连发队列，中途目标失效时改为沿准星直射。 */
    private void advanceVolley(Player owner) {
        if (volleyRemaining <= 0) {
            return;
        }
        int now = org.bukkit.Bukkit.getCurrentTick();
        if (now < volleyNextShotTick) {
            return;
        }
        volleyNextShotTick = now + LOCK_SHOT_INTERVAL_TICKS;
        if (ammo <= 0) {
            volleyRemaining = 0;
            RavenSound.ravenRevolverDryFireSound(owner.getWorld(), owner.getLocation());
            return;
        }
        int index = lockShotIndex(volleyShotIndex, volleyTargets.size());
        volleyShotIndex++;
        volleyRemaining--;
        if (index < 0) {
            fireSingleShot(owner);
            return;
        }
        Player target = volleyTargets.get(index);
        if (target == null || !isAlive(target) || !isHostile(target)) {
            fireSingleShot(owner);
            return;
        }
        Location eye = owner.getEyeLocation();
        Vector direction = target.getEyeLocation().toVector().subtract(eye.toVector());
        if (direction.lengthSquared() < 1.0E-6d) {
            direction = eye.getDirection();
        }
        ammo--;
        spawnBullet(eye, direction.normalize(), volleyHealOnHit);
        RavenSound.ravenLockVolleySound(owner.getWorld(), eye);
        Location chest = target.getLocation().clone().add(0d, 1d, 0d);
        RavenVfx.ravenLockBeam(owner.getWorld(), eye, chest);
        if (volleyRemaining <= 0) {
            volleyTargets = List.of();
            volleyHealOnHit = false;
        }
    }

    /** 推进在飞子弹的碰撞、命中结算与超程回收。 */
    private void advanceBullets(Player owner) {
        if (bullets.isEmpty()) {
            return;
        }
        World ownerWorld = owner.getWorld();
        Iterator<Bullet> iterator = bullets.iterator();
        while (iterator.hasNext()) {
            Bullet bullet = iterator.next();
            Location next = bullet.at.clone()
                    .add(bullet.direction.clone().multiply(BULLET_SPEED_BLOCKS_PER_TICK));
            bullet.at = next;
            bullet.travelled += BULLET_SPEED_BLOCKS_PER_TICK;

            World world = next.getWorld();
            if (world == null || world != ownerWorld) {
                iterator.remove();      
                continue;
            }
            Block block = next.getBlock();
            if (block.getBoundingBox().getVolume() > 0d) {
                RavenVfx.ravenBulletWall(world, next);
                RavenSound.ravenBulletWallSound(world, next);
                iterator.remove();
                continue;
            }
            Player victim = bulletVictim(owner, next);
            if (victim != null) {
                resolveBulletHit(owner, victim, bullet, next);
                iterator.remove();
                continue;
            }
            if (bullet.travelled >= BULLET_MAX_RANGE) {
                iterator.remove();
                continue;
            }
            RavenVfx.ravenBulletTrail(world, next);
        }
    }

    // ===== 空中前冲 =====

    /** 分 4 刻推进 8 格空中前冲，结束时恢复悬停物理并刷新浮空时长。 */
    private void advanceAirDash(Player owner) {
        if (airDashRemaining <= 0) {
            return;
        }
        if (airDashFrom == null || airDashFrom.getWorld() != owner.getWorld()) {
            cancelAirDash(false);
            return;
        }
        Location before = owner.getLocation();
        Location next = airDashFrom.clone().add(airDashStep.clone().multiply(
                AIR_DASH_STEPS - airDashRemaining + 1));
        owner.teleport(next);
        owner.setFallDistance(0f);
        RavenVfx.ravenAirDashTrail(owner.getWorld(), before, next);
        airDashRemaining--;
        if (airDashRemaining <= 0) {
            cancelAirDash(true);
        }
    }

    /** 结束或取消空中前冲，以被动侧 {@code isDashSuspended()} 为准恢复悬停物理。 */
    private void cancelAirDash(boolean refreshHover) {
        airDashRemaining = 0;
        airDashFrom = null;
        airDashStep = new Vector();
        if (flight != null && flight.isDashSuspended()) {
            flight.endAirDash(refreshHover);
        }
    }

    // ===== 近战与操作入口 =====

    /** 处理近战命中，先判冷却与闸门，打断换弹后结算伤害并启动冷却。 */
    @Override
    public void onAttack(AttackSignal signal) {
        if (isCoolingDown()) {
            return;
        }
        if (!canUse()) {
            return;
        }
        Player owner = svc().self().player();
        Player victim = signal == null ? null : signal.victim();
        if (owner == null || victim == null || vitals == null) {
            return;
        }
        if (reloading) {
            reloading = false;
            reloadTick = 0;
            RavenSound.ravenReloadInterruptSound(owner.getWorld(), owner.getLocation());
            RavenVfx.ravenReloadInterrupt(owner.getWorld(), owner.getLocation().clone().add(0d, 1d, 0d));
        }
        vitals.physicalDamage(victim, owner, MELEE_PHYSICAL_DAMAGE, MELEE_KNOCKBACK_STRENGTH);
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(),
                    rollInclusive(random, MELEE_SANTE_MIN, MELEE_SANTE_MAX));
        }
        victim.setNoDamageTicks(0);

        World world = owner.getWorld();
        if (world != null) {
            Location chest = victim.getLocation().clone().add(0d, 1d, 0d);
            world.spawnParticle(org.bukkit.Particle.SWEEP_ATTACK, chest, 1, 0d, 0d, 0d, 0d);
            world.spawnParticle(org.bukkit.Particle.CRIT, chest, 10, 0.3d, 0.3d, 0.3d, 0.1d);
            RavenVfx.ravenBulletHit(world, chest);
            RavenSound.ravenBulletHitSound(world, chest);
        }
        startCooldown();
        if (voice != null) {
            voice.saySpecial(owner, RavenFloatingTextComponent.MOMENT_MELEE_HIT);
        }
    }

    @Override
    public void onCast(CastSignal signal) {
        if (signal == null) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !canUse()) {
            return;
        }
        switch (signal.trigger()) {
            case RIGHT_CLICK -> onRightClick(owner);
            case LEFT_CLICK -> onLeftClick(owner);
            case DROP -> onDrop(owner);
        }
    }

    /** 处理右键，锁定模式下进入蓄力并忽略重复点击，单发或地面模式下直接射击。 */
    private void onRightClick(Player owner) {
        if (reloading) {
            return;     
        }
        boolean lockMode = flight != null && flight.isHovering() && flight.isAimingLock();
        if (lockMode) {
            if (charging) {
                return;     
            }
            if (ammo <= 0) {
                RavenSound.ravenRevolverDryFireSound(owner.getWorld(), owner.getLocation());
                return;
            }
            charging = true;
            chargeUntilTick = org.bukkit.Bukkit.getCurrentTick() + LOCK_CHARGE_TICKS;
            RavenSound.ravenLockChargeSound(owner.getWorld(), owner.getLocation());
            return;
        }
        if (org.bukkit.Bukkit.getCurrentTick() < nextShotTick) {
            return;
        }
        if (ammo <= 0) {
            RavenSound.ravenRevolverDryFireSound(owner.getWorld(), owner.getLocation());
            nextShotTick = org.bukkit.Bukkit.getCurrentTick() + SHOT_COOLDOWN_TICKS;
            return;
        }
        fireSingleShot(owner);
    }

    /** 处理左键，打断换弹或在浮空中切换锁定与单发瞄准模式。 */
    private void onLeftClick(Player owner) {
        if (reloading) {
            reloading = false;
            reloadTick = 0;
            RavenSound.ravenReloadInterruptSound(owner.getWorld(), owner.getLocation());
            RavenVfx.ravenReloadInterrupt(owner.getWorld(), owner.getLocation().clone().add(0d, 1d, 0d));
        }
        if (flight != null && flight.isHovering()) {
            flight.toggleAimMode();
        }
    }

    /** 处理丢弃键，浮空中触发主动机动，地面上启动换弹。 */
    private void onDrop(Player owner) {
        if (flight != null && flight.isHovering()) {
            tryAirDash(owner);
            return;
        }
        startReload(owner);
    }

    private void startReload(Player owner) {
        if (charging) {
            return;     
        }
        if (ammo >= MAGAZINE_SIZE) {
            RavenSound.ravenReloadFinishSound(owner.getWorld(), owner.getLocation());
            return;
        }
        reloading = true;
        reloadTick = 0;
        RavenSound.ravenReloadStartSound(owner.getWorld(), owner.getLocation());
    }

    /** 尝试消耗 1 层机动执行空中快装与前冲，受 1 秒使用间隔限制。 */
    private void tryAirDash(Player owner) {
        if (flight == null || airDashRemaining > 0) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        if (org.bukkit.Bukkit.getCurrentTick() < nextAirDashTick) {
            return;     
        }
        if (!flight.consumeCharge()) {
            RavenSound.ravenRevolverDryFireSound(world, owner.getLocation());
            return;
        }
        if (voice != null) {
            voice.saySpecial(owner, RavenFloatingTextComponent.MOMENT_SKILL_MOBILITY);
        }
        nextAirDashTick = org.bukkit.Bukkit.getCurrentTick() + RavenAirMobilityPassive.AIR_DASH_INTERVAL_TICKS;

        ammo = Math.min(MAGAZINE_SIZE, ammo + AIR_QUICK_LOAD_AMOUNT);
        Location mid = owner.getLocation().clone().add(0d, 1d, 0d);
        RavenSound.ravenAirQuickLoadSound(world, mid);
        RavenVfx.ravenQuickLoad(world, mid);

        Location from = owner.getLocation();
        Vector direction = dashDirection(owner.getEyeLocation().getDirection());
        Location destination = dashDestination(from, direction, AIR_DASH_DISTANCE);
        Location target = destination != null ? destination : from;
        airDashFrom = from.clone();
        airDashStep = target.toVector().subtract(from.toVector()).multiply(1d / AIR_DASH_STEPS);
        airDashRemaining = AIR_DASH_STEPS;

        flight.beginAirDash();
        RavenSound.ravenAirDashSound(world, from);
        advanceAirDash(owner);      
    }

    private void fireSingleShot(Player owner) {
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        if (ammo <= 0) {
            RavenSound.ravenRevolverDryFireSound(world, owner.getLocation());
            return;
        }
        Location eye = owner.getEyeLocation();
        Vector direction = eye.getDirection();
        if (direction.lengthSquared() < 1.0E-6d) {
            return;
        }
        ammo--;
        nextShotTick = org.bukkit.Bukkit.getCurrentTick() + SHOT_COOLDOWN_TICKS;
        spawnBullet(eye, direction.normalize(), false);
        RavenSound.ravenRevolverShotSound(world, eye);
        RavenVfx.ravenMuzzleFlash(world, eye, direction);
    }

    // ===== 对外读口与技能协作 =====

    public int ammo() {
        return ammo;
    }

    public int magazineSize() {
        return MAGAZINE_SIZE;
    }

    public boolean reloading() {
        return reloading;
    }

    public boolean chargingLock() {
        return charging;
    }

    /** 按指定单价消耗能量瞬间补齐弹匣，返回实际装填发数。 */
    public int instantReload(int perBulletEnergyCost) {
        int loaded = 0;
        while (ammo < MAGAZINE_SIZE) {
            if (energy == null || !energy.tryConsume(Math.max(0, perBulletEnergyCost))) {
                break;
            }
            ammo++;
            loaded++;
        }
        return loaded;
    }

    /** 返回半径内按离准心角度升序排列的敌对候选列表。 */
    public List<Player> lockTargetsInRange(Player owner, double range) {
        if (owner == null) {
            return List.of();
        }
        return collectLockTargets(owner, range);
    }

    /** 启动一轮连发队列，与锁定射击和死亡之眼共用同一通道。 */
    public void startVolley(List<Player> targets, int shots, boolean healOnHit) {
        if (shots <= 0) {
            return;
        }
        volleyTargets = targets == null ? List.of() : List.copyOf(targets);
        volleyRemaining = shots;
        volleyShotIndex = 0;
        volleyHealOnHit = healOnHit;
        volleyNextShotTick = org.bukkit.Bukkit.getCurrentTick();
    }

    /** 清除空中主动机动的 1 秒间隔闸门，使下次空中前冲立即可用。 */
    public void resetAirDashInterval() {
        nextAirDashTick = 0;
    }

    // ===== 弹道与索敌 =====

    private void spawnBullet(Location eye, Vector direction, boolean healOnHit) {
        Location muzzle = eye.clone().add(direction.clone().multiply(1.0d));
        bullets.add(new Bullet(muzzle, direction.clone(), healOnHit));
    }

    private Player bulletVictim(Player owner, Location at) {
        World world = at.getWorld();
        if (world == null) {
            return null;
        }
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player candidate : world.getNearbyPlayers(at, BULLET_HIT_RADIUS)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate) || !isHostile(candidate)) {
                continue;
            }
            double distance = candidate.getLocation().clone().add(0d, 1d, 0d).distanceSquared(at);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private void resolveBulletHit(Player owner, Player victim, Bullet bullet, Location at) {
        World world = at.getWorld();
        if (vitals != null) {
            vitals.physicalDamage(victim, owner, BULLET_PHYSICAL_DAMAGE);
        }
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(),
                    rollInclusive(random, BULLET_SANTE_MIN, BULLET_SANTE_MAX));
        }
        victim.setNoDamageTicks(0);
        if (world != null) {
            RavenVfx.ravenBulletHit(world, at);
            RavenSound.ravenBulletHitSound(world, at);
        }
        if (voice != null) {
            voice.saySpecial(owner, RavenFloatingTextComponent.MOMENT_SHOT_HIT);
        }
        if (bullet.healShooterOnHit && vitals != null) {
            vitals.heal(owner, DEATH_EYE_LIFE_STEAL_HEAL);
            if (world != null) {
                RavenVfx.ravenLifeSteal(world, victim.getLocation(), owner.getLocation());
                RavenSound.ravenDeathEyeLifeStealSound(world, owner.getLocation());
            }
        }
    }

    public static final double DEATH_EYE_LIFE_STEAL_HEAL = 2d;

    private List<Player> collectLockTargets(Player owner) {
        return collectLockTargets(owner, LOCK_RANGE);
    }

    /** 收集视野与半径内的存活敌对玩家，并按与准心夹角升序排序。 */
    private List<Player> collectLockTargets(Player owner, double range) {
        List<Player> result = new ArrayList<>();
        Location eye = owner.getEyeLocation();
        Vector look = eye.getDirection();
        if (look.lengthSquared() < 1.0E-6d) {
            return result;
        }
        Vector unitLook = look.clone().normalize();
        World world = owner.getWorld();
        if (world == null) {
            return result;
        }
        for (Player candidate : world.getNearbyPlayers(eye, range)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate) || !isHostile(candidate)) {
                continue;
            }
            Location chest = candidate.getLocation().clone().add(0d, 1d, 0d);
            Vector delta = chest.toVector().subtract(eye.toVector());
            if (delta.lengthSquared() < 1.0E-6d) {
                continue;
            }
            double angle = Math.toDegrees(Math.acos(Math.max(-1d, Math.min(1d,
                    delta.clone().normalize().dot(unitLook)))));
            if (withinLockFov(angle)) {
                result.add(candidate);
            }
        }
        result.sort(Comparator.comparingDouble(candidate -> {
            Location chest = candidate.getLocation().clone().add(0d, 1d, 0d);
            Vector delta = chest.toVector().subtract(eye.toVector());
            return Math.acos(Math.max(-1d, Math.min(1d, delta.clone().normalize().dot(unitLook))));
        }));
        return result;
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    private boolean isHostile(Player player) {
        return faction == null || faction.isHostileTo(player.getUniqueId());
    }

    // ===== 外观与重绘 =====

    @Override
    protected boolean canUse() {
        return buff == null || buff.canUseMainWeapon();
    }

    /** 构建主武器物品，统一攻速为 100，按机动层数控制附魔光效，并以耐久条表达剩余弹药。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        applyAttackSpeed(meta);
        applyAmmoDurability(meta, stack.getType());
        meta.setEnchantmentGlintOverride(flight != null && flight.hasCharge());
        meta.displayName(weaponName().append(stateSuffix()));
        stack.setItemMeta(meta);
        return stack;
    }

    private Component stateSuffix() {
        if (!canUse()) {
            return Component.text(" DISABLED").color(NamedTextColor.RED).decorate(TextDecoration.BOLD);
        }
        if (isCoolingDown()) {
            return Component.text(" " + String.format("%.1f", remainingCooldownTicks() / 20f) + "s")
                    .color(NamedTextColor.GRAY).decorate(TextDecoration.BOLD);
        }
        if (reloading) {
            return Component.text(" 换弹中").color(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD);
        }
        if (ammo <= 0) {
            return Component.text(" 空仓").color(NamedTextColor.GRAY).decorate(TextDecoration.BOLD);
        }
        return Component.empty();
    }

    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }

    private void applyAmmoDurability(ItemMeta meta, Material material) {
        int maxDurability = material == null ? 0 : material.getMaxDurability();
        if (maxDurability <= 1) {
            return;     
        }
        if (!(meta instanceof Damageable damageable)) {
            return;
        }
        damageable.setDamage(ammoDamage(ammo, MAGAZINE_SIZE, maxDurability));
    }

    /** 外观签名变化时主动请求热键栏重绘，更新非冷却期的弹药、换弹与耐久显示。 */
    private void requestRenderIfChanged() {
        if (render == null) {
            return;
        }
        String signature = ammo + "/" + reloading + "/" + charging
                + "/" + (flight != null ? flight.charges() : -1)
                + "/" + (flight != null && flight.hasCharge());
        if (!signature.equals(lastRenderSignature)) {
            lastRenderSignature = signature;
            render.requestRepaint();
        }
    }

    // ===== 纯函数与几何工具 =====

    /** 将剩余弹药线性映射为耐久伤害值，空仓保留 1 点余量以防物品损毁。 */
    public static int ammoDamage(int ammo, int magazineSize, int maxDurability) {
        if (maxDurability <= 1 || magazineSize <= 0) {
            return 0;
        }
        int clampedAmmo = Math.max(0, Math.min(ammo, magazineSize));
        int span = maxDurability - 1;
        double ratio = 1d - clampedAmmo / (double) magazineSize;
        return Math.max(0, Math.min(span, (int) Math.round(span * ratio)));
    }

    public static int lockShotIndex(int shotIndex, int candidateCount) {
        if (candidateCount <= 0) {
            return -1;
        }
        int index = shotIndex % candidateCount;
        return index < 0 ? index + candidateCount : index;
    }

    public static boolean withinLockFov(double angleDegrees) {
        return angleDegrees <= LOCK_FOV_HALF_DEGREES;
    }

    /** 判断指定刻是否处于锁定标记 0.25 秒闪烁周期的点亮窗口内。 */
    public static boolean isLockBlinkOn(int tick) {
        return Math.floorMod(tick, LOCK_BLINK_PERIOD_TICKS) < LOCK_BLINK_ON_TICKS;
    }

    public static boolean shouldRegenAmmo(int ammo, int capacity, int energy) {
        return ammo < capacity && energy >= AMMO_REGEN_ENERGY_COST;
    }

    public static boolean canFire(int ammo, int nowTick, int nextShotAt) {
        return ammo > 0 && nowTick >= nextShotAt;
    }

    public static int shotsAffordable(int requested, int ammo) {
        return Math.max(0, Math.min(requested, ammo));
    }

    /** 计算空中前冲方向，将视线向下分量夹为 0 而保留向上分量。 */
    public static Vector dashDirection(Vector look) {
        if (look == null) {
            return new Vector(0d, 0d, 1d);
        }
        Vector flat = new Vector(look.getX(), Math.max(0d, look.getY()), look.getZ());
        if (flat.lengthSquared() < 1.0E-9d) {
            return new Vector(0d, 0d, 1d);
        }
        return flat.normalize();
    }

    public static int rollInclusive(Random random, int min, int max) {
        if (random == null || max <= min) {
            return min;
        }
        return min + random.nextInt(max - min + 1);
    }

    // ===== 位移采样 =====

    private Location dashDestination(Location origin, Vector direction, double distance) {
        if (origin == null || origin.getWorld() == null || direction == null) {
            return origin;
        }
        Vector unit = direction.clone();
        if (unit.lengthSquared() < 1.0E-9d) {
            return origin;
        }
        unit.normalize();
        Location best = origin.clone();
        for (double t = AIR_DASH_STEP; t <= distance + 1.0E-6d; t += AIR_DASH_STEP) {
            Location candidate = origin.clone().add(unit.clone().multiply(t));
            if (isStandable(candidate)) {
                best = candidate;
            }
        }
        return best;
    }

    private static boolean isStandable(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Block feet = at.getBlock();
        Block head = at.clone().add(0d, 1d, 0d).getBlock();
        return feet.isPassable() && head.isPassable();
    }
}
