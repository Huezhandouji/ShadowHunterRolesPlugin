package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.AttackSignal;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Random;

/** 艾尔伯特主武器「构筑者铳剑」，近战命中积攒零件并在满 4 层时自动部署无人机，右键消耗弹匣发射命中扫描穿甲弹并标记目标。 */
public class AlbertMainWeapon extends MainWeapon {

    public static final String ID = "albert_mainWeapon_gunblade";

    private static final int ATTACK_COOLDOWN_TICKS = 8;

    private static final double ATTACK_SPEED_VALUE = 100d;

    private static final NamespacedKey ATTACK_SPEED_KEY =
            KeyFactory.Registry.of("albert_gunblade_attack_speed");

    // ===== 近战参数 =====

    public static final double MELEE_PHYSICAL_DAMAGE = 9d;

    public static final int MELEE_SANTE_MIN = 3;
    public static final int MELEE_SANTE_MAX = 6;

    // ===== 射击参数 =====

    public static final int MAGAZINE_SIZE = 6;

    public static final int SHOT_INTERVAL_TICKS = 2;

    public static final int AMMO_REGEN_TICKS = 100;

    public static final int AMMO_REGEN_ENERGY_COST = 2;

    public static final double SHOT_RANGE = 30.0d;

    public static final double SHOT_HIT_RADIUS = 0.95d;

    public static final double SHOT_PHYSICAL_DAMAGE = 9d;

    public static final int SHOT_SANTE_MIN = 3;
    public static final int SHOT_SANTE_MAX = 6;

    public static final int SHOT_SLOWNESS_AMPLIFIER = 1;
    public static final int SHOT_SLOWNESS_TICKS = 20;

    public static final int SHOT_POISON_AMPLIFIER = 0;
    public static final int SHOT_POISON_TICKS = 100;

    // ===== 运行期状态 =====

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private EnergyComponent energy;
    private AlbertLockOnPassive lockOn;
    private AlbertDroneSystem drones;
    private AlbertFloatingTextComponent floatingText;

    private final Random random = new Random();

    private int ammo = MAGAZINE_SIZE;

    private int nextShotTick;

    private int regenTick;

    public AlbertMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends MainWeapon.Specification<AlbertMainWeapon> {

        public Specification() {
            super(Component.text("构筑者铳剑"),
                    List.of(
                            Component.text("近战：9 点物理伤害 + 3~6 点特殊值伤害"),
                            Component.text("近战每命中一次积攒 1 层「零件」，满 4 层自动部署一架高斯无人机"),
                            Component.text("右键：发射亚音速穿甲弹，弹匣 6 发"),
                            Component.text("命中造成 9 点物理 + 3~6 点特殊值，附加缓慢 II 1 秒与中毒 5 秒"),
                            Component.text("命中标记对方为「猎杀目标」20 秒"),
                            Component.text("每 5 秒消耗 2 能量回复 1 发；攻击冷却 0.4 秒，每发间隔 0.1 秒")
                    ),
                    Material.IRON_SWORD,
                    ATTACK_COOLDOWN_TICKS);
            requires(VitalsComponent.class).requires(FactionComponent.class);
            requires(SanTEComponent.class);
            requires(BuffComponent.class);
            requires(EnergyComponent.class);
            requires(AlbertLockOnPassive.class);
            requires(AlbertDroneSystem.class);
            requires(AlbertFloatingTextComponent.class);
        }

        @Override
        public AlbertMainWeapon create(String id, ComponentServicesPort services) {
            return new AlbertMainWeapon(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        lockOn = svc().components().get(AlbertLockOnPassive.class);
        drones = svc().components().get(AlbertDroneSystem.class);
        floatingText = svc().components().get(AlbertFloatingTextComponent.class);
        ammo = MAGAZINE_SIZE;
        regenTick = 0;
    }

    @Override
    public void stop() {
        vitals = null;
        sante = null;
        buff = null;
        energy = null;
        lockOn = null;
        drones = null;
        floatingText = null;
    }

    // ===== 弹药回复与近战 =====

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            return;
        }
        regenTick++;
        if (regenTick >= AMMO_REGEN_TICKS) {
            regenTick = 0;
            tryRegenAmmo(owner);
        }
        if (drones != null) {
            drones.publishAmmo(ammo, MAGAZINE_SIZE);
        }
    }

    private void tryRegenAmmo(Player owner) {
        if (ammo >= MAGAZINE_SIZE) {
            return;
        }
        if (energy == null || !energy.tryConsume(AMMO_REGEN_ENERGY_COST)) {
            return;
        }
        ammo++;
        World world = owner.getWorld();
        if (world != null) {
            AlbertSound.reloadAlbertGunbladeMagazineSound(world, owner.getLocation());
        }
    }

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

        vitals.physicalDamage(victim, owner, MELEE_PHYSICAL_DAMAGE);
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(),
                    rollInclusive(random, MELEE_SANTE_MIN, MELEE_SANTE_MAX));
        }
        applyMarkBonus(owner, victim);

        if (lockOn != null && lockOn.addPart() && drones != null) {
            if (drones.deployOne()) {
                World world = owner.getWorld();
                if (world != null) {
                    AlbertSound.beaconActivateAlbertAutoDeploySound(world,
                            owner.getLocation().clone().add(0d, 1.2d, 0d));
                }
            }
        } else if (lockOn != null) {
            World world = owner.getWorld();
            if (world != null) {
                AlbertSound.latchAlbertPartLoadedSound(world,
                        owner.getLocation().clone().add(0d, 1.2d, 0d));
            }
        }

        World world = owner.getWorld();
        if (world != null) {
            AlbertVfx.hitSparkAlbertGunbladeMelee(world, victim.getLocation().clone().add(0d, 1.0d, 0d));
            AlbertSound.ironGolemAttackAlbertGunbladeMeleeImpactSound(world,
                    victim.getLocation().clone().add(0d, 1.0d, 0d));
        }

        victim.setNoDamageTicks(0);

        if (floatingText != null) {
            floatingText.saySpecial(owner, AlbertFloatingTextComponent.MOMENT_MELEE_HIT);
        }

        startCooldown();
    }

    private void applyMarkBonus(Player owner, Player victim) {
        if (lockOn == null || vitals == null) {
            return;
        }
        if (lockOn.isMarked(victim.getUniqueId())) {
            vitals.trueDamage(victim, owner, AlbertLockOnPassive.MARK_TRUE_DAMAGE_BONUS);
        }
    }

    // ===== 右键射击 =====

    @Override
    public void onCast(CastSignal signal) {
        if (signal == null || signal.trigger() != CastTrigger.RIGHT_CLICK) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !canUse()) {
            return;
        }
        if (org.bukkit.Bukkit.getCurrentTick() < nextShotTick) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        if (ammo <= 0) {
            AlbertSound.clickEmptyAlbertGunbladeDryFireSound(world, owner.getLocation());
            nextShotTick = org.bukkit.Bukkit.getCurrentTick() + SHOT_INTERVAL_TICKS;
            return;
        }

        Location eye = owner.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        Player victim = hitscan(owner, eye, direction);

        ammo--;
        nextShotTick = org.bukkit.Bukkit.getCurrentTick() + SHOT_INTERVAL_TICKS;
        Location muzzle = eye.clone().add(direction.clone().multiply(1.0d));
        Location impact = victim != null
                ? victim.getLocation().clone().add(0d, 1.0d, 0d)
                : muzzle.clone().add(direction.clone().multiply(SHOT_RANGE));
        AlbertVfx.tracerAlbertGunbladeShot(world, muzzle, impact);
        AlbertSound.crossbowShootAlbertGunbladeShotSound(world, muzzle);

        if (victim != null) {
            resolveShot(owner, victim, impact);
        }

        if (drones != null) {
            drones.publishAmmo(ammo, MAGAZINE_SIZE);
        }
    }

    private void resolveShot(Player owner, Player victim, Location impact) {
        World world = owner.getWorld();
        if (vitals != null) {
            vitals.physicalDamage(victim, owner, SHOT_PHYSICAL_DAMAGE);
        }
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(),
                    rollInclusive(random, SHOT_SANTE_MIN, SHOT_SANTE_MAX));
        }
        victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                SHOT_SLOWNESS_TICKS, SHOT_SLOWNESS_AMPLIFIER, true, false, false));
        victim.addPotionEffect(new PotionEffect(PotionEffectType.POISON,
                SHOT_POISON_TICKS, SHOT_POISON_AMPLIFIER, true, false, false));

        boolean fresh = lockOn != null && lockOn.mark(victim);
        applyMarkBonus(owner, victim);
        victim.setNoDamageTicks(0);

        if (world != null) {
            AlbertSound.netheriteHitAlbertGunbladeShotImpactSound(world, impact);
            if (fresh) {
                AlbertSound.elderGuardianCurseAlbertHuntTargetSound(world, impact);
                AlbertVfx.markAlbertHuntTarget(world, impact.clone().add(0d, 1.2d, 0d));
            }
        }
        if (floatingText != null) {
            floatingText.saySpecial(owner, fresh
                    ? AlbertFloatingTextComponent.MOMENT_LOCK
                    : AlbertFloatingTextComponent.MOMENT_SHOT_HIT);
        }
    }

    private Player hitscan(Player owner, Location eye, Vector direction) {
        World world = owner.getWorld();
        if (world == null) {
            return null;
        }
        double limit = SHOT_RANGE;
        RayTraceResult blockHit = world.rayTraceBlocks(eye, direction, SHOT_RANGE,
                FluidCollisionMode.NEVER, true);
        if (blockHit != null && blockHit.getHitPosition() != null) {
            limit = Math.min(limit, blockHit.getHitPosition().distance(eye.toVector()));
        }
        Player best = null;
        double bestAlong = Double.MAX_VALUE;
        for (Player candidate : eye.getNearbyPlayers(SHOT_RANGE)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            Location chest = candidate.getLocation().clone().add(0d, 1.0d, 0d);
            Vector delta = chest.toVector().subtract(eye.toVector());
            double along = delta.dot(direction);
            if (along <= 0d || along > limit) {
                continue;
            }
            double lateral = delta.clone().subtract(direction.clone().multiply(along)).length();
            if (lateral > SHOT_HIT_RADIUS) {
                continue;
            }
            if (along < bestAlong) {
                bestAlong = along;
                best = candidate;
            }
        }
        return best;
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    @Override
    protected boolean canUse() {
        return buff == null || buff.canUseMainWeapon();
    }

    // ===== 物品属性与读口 =====

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        applyAttackSpeed(meta);
        stack.setItemMeta(meta);
        return stack;
    }

    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }

    public int ammo() {
        return ammo;
    }

    public int magazineSize() {
        return MAGAZINE_SIZE;
    }

    // ===== 纯函数 =====

    public static int rollInclusive(Random random, int min, int max) {
        if (random == null || max <= min) {
            return min;
        }
        return min + random.nextInt(max - min + 1);
    }

    public static boolean shouldRegenAmmo(int ammo, int capacity, int energy) {
        return ammo < capacity && energy >= AMMO_REGEN_ENERGY_COST;
    }

    public static boolean canFire(int ammo, int nowTick, int nextShotAt) {
        return ammo > 0 && nowTick >= nextShotAt;
    }
}
