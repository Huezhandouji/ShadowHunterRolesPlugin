package com.shadowHunterRolesPlugin.roleComponent.custom.sayaka;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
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
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * 「芹泽沙耶香」主武器「影切」（下界合金剑），按 Q 切换拔刀与纳刀形态，右键消耗全部笼手充能与 5 点能量为武器充能（切换形态清零）。
 * <p>拔刀左键造成 8 物理、2 真伤与 2 失衡（0.1 秒自持冷却）。纳刀施加缓慢 IV、禁跳与抗性 I，0.3 秒准备后可通过受击防御或左键发动 8 格三维射线居合，3 层充能防御成功时获得 1 秒无敌，每次居合或切离主手后解除纳刀。
 */
public class SayakaBladeMainWeapon extends MainWeapon {

    public static final String ID = "sayaka_blade_main_weapon";

    // ===== 拔刀参数 =====

    public static final int MELEE_COOLDOWN_TICKS = 2;

    public static final double MELEE_PHYSICAL = 8d;

    public static final double MELEE_TRUE_DAMAGE = 2d;

    public static final int MELEE_IMBALANCE = 2;

    public static final double BURST_HIT_HEAL = 1d;

    private static final double ATTACK_SPEED_VALUE = 100d;

    private static final NamespacedKey ATTACK_SPEED_KEY =
            KeyFactory.Registry.of("sayaka_blade_attack_speed");

    // ===== 纳刀与居合参数 =====

    public static final int SHEATHE_PREP_TICKS = 6;

    /** 居合蓄力条从零到满的时长（0.3 秒），仅驱动屏幕提示与音效。 */
    public static final int IAI_CHARGE_TICKS = 6;

    public static final int IAI_CHARGE_SOUND_STEP_TICKS = 2;

    public static final double IAI_RANGE = 8.0d;

    /** 居合三维射线走廊的侧向半径（格），随准星俯仰判定。 */
    public static final double IAI_LATERAL = 1.6d;

    public static final double IAI_PHYSICAL = 8d;

    public static final int IAI_IMBALANCE = 5;

    public static final int IAI_COOLDOWN_TICKS = 8;

    public static final int SHEATHE_SLOW_AMPLIFIER = 3;

    public static final int SHEATHE_JUMP_AMPLIFIER = 128;

    // ===== 充能加成表 =====

    public static final int CHARGE_ENERGY_COST = 5;

    public static final int MAX_CHARGE_LEVEL = 3;

    public static final int[] DRAWN_BONUS_IMBALANCE = {5, 7, 9};

    public static final double[] DRAWN_BONUS_HEAL = {4d, 6d, 8d};

    public static final double[] DRAWN_BONUS_TRUE = {2d, 3d, 4d};

    public static final double DRAWN_BONUS_RADIUS = 4.0d;

    public static final int[] SHEATH_DEFENSE_BONUS_IMBALANCE = {9, 18, 30};

    public static final double[] SHEATH_DEFENSE_BONUS_TRUE = {2d, 3d, 4d};

    public static final int[] SHEATH_ACTIVE_BONUS_IMBALANCE = {5, 9, 15};

    public static final int IMMUNE_TICKS = 20;

    public static final int DEFENSE_WINDOW_TICKS = 100;

    public static final int LOCK_TICKS = 100;

    // ===== 协作组件 =====

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private BuffComponent buff;
    private FactionComponent faction;

    private VitalsComponent.DamagedListener damagedEntry;
    private SayakaGauntletPassive passive;
    private SayakaFloatingTextComponent voice;

    private HotbarRenderComponent render;

    // ===== 运行期状态 =====

    public enum Stance {
        DRAWN,
        SHEATHED
    }

    private Stance stance = Stance.DRAWN;

    private int prepRemainingTicks;

    private int iaiChargeTick;

    private boolean iaiReadyAnnounced;

    private int chargeLevel;

    private int nextAttackTick;

    private int nextIaiTick;

    private int invulnUntilTick;

    private boolean invulnApplied;

    private boolean slowApplied;

    private boolean resistanceApplied;

    private int defenseWindowUntil;

    private boolean defenseWindowUsed;

    private java.util.UUID lockedEnemyId;

    private int lockedUntilTick;

    private boolean stormActive;

    private Stance stanceBeforeStorm = Stance.DRAWN;

    private String lastRenderSignature = "";

    public SayakaBladeMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static Component weaponName() {
        return Component.text("影切").color(NamedTextColor.DARK_RED).decorate(TextDecoration.BOLD);
    }

    public static final class Specification extends MainWeapon.Specification<SayakaBladeMainWeapon> {

        public Specification() {
            super(weaponName(),
                    List.of(
                            Component.text("丢出武器（Q）：切换「拔刀 / 纳刀」形态（actionbar 显示）"),
                            Component.text("右键：武器充能——消耗全部笼手充能注入影切（每次 5 能量）；切换形态立即损失充能层数"),
                            Component.text("拔刀 · 左键：8 点物理 + 2 点真实伤害，积累 2 点失衡（近战 CD 0.1 秒）；对失衡爆发的敌人额外回复自身 1 生命"),
                            Component.text("拔刀 · 充能兑现：额外失衡 +5/7/9；回复 4/6/8 生命；周围 4 格敌人 2/3/4 真实伤害（层数越高特效越华丽）"),
                            Component.text("纳刀：0.3 秒准备（期间缓慢 4）；纳刀后缓慢 4 并持抗性 I；0.3 秒斜杠蓄力条 + 递增音效"),
                            Component.text("纳刀 · 居合：对路径 8 米敌人 5 失衡 + 8 物理（被敌人攻击 / 左键触发）；蓄满提示「居合准备完毕」"),
                            Component.text("纳刀 · 一次居合后 / 把主武器换到其他格子，都会立刻解除纳刀"),
                            Component.text("纳刀 · 充能兑现（防御触发）：额外 9/18/30 失衡与 2/3/4 真伤；（主动触发）：额外 5/9/15 失衡"),
                            Component.text("3 层充能的纳刀防御成功后：免疫任何攻击 1 秒")
                    ),
                    Material.NETHERITE_SWORD,
                    MELEE_COOLDOWN_TICKS);
            requires(VitalsComponent.class)
                    .requires(EnergyComponent.class).requires(BuffComponent.class)
                    .requires(FactionComponent.class).requires(SayakaGauntletPassive.class)
                    .requires(SayakaFloatingTextComponent.class);
        }

        @Override
        public SayakaBladeMainWeapon create(String id, ComponentServicesPort services) {
            return new SayakaBladeMainWeapon(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        passive = svc().components().get(SayakaGauntletPassive.class);
        voice = svc().components().get(SayakaFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        if (vitals != null && damagedEntry == null) {
            damagedEntry = vitals.addDamagedListener(this, event -> onDamaged(event.source(), event.amount()));
        }
        resetRuntime();
    }

    @Override
    public void stop() {
        if (damagedEntry != null && vitals != null) {
            vitals.removeDamagedListener(damagedEntry);
        }
        damagedEntry = null;
        Player owner = svc().self().player();
        releaseOwnerEffects(owner);
        resetRuntime();
        vitals = null;
        energy = null;
        buff = null;
        faction = null;
        passive = null;
        voice = null;
        render = null;
    }

    private void resetRuntime() {
        stance = Stance.DRAWN;
        prepRemainingTicks = 0;
        iaiChargeTick = 0;
        iaiReadyAnnounced = false;
        chargeLevel = 0;
        nextAttackTick = 0;
        nextIaiTick = 0;
        invulnUntilTick = 0;
        invulnApplied = false;
        slowApplied = false;
        resistanceApplied = false;
        defenseWindowUntil = 0;
        defenseWindowUsed = false;
        lockedEnemyId = null;
        lockedUntilTick = 0;
        stormActive = false;
        stanceBeforeStorm = Stance.DRAWN;
        lastRenderSignature = "";
    }

    private void releaseOwnerEffects(Player owner) {
        if (owner == null) {
            invulnApplied = false;
            slowApplied = false;
            resistanceApplied = false;
            return;
        }
        if (invulnApplied) {
            owner.setInvulnerable(false);
            invulnApplied = false;
        }
        if (slowApplied) {
            owner.removePotionEffect(PotionEffectType.SLOWNESS);
            owner.removePotionEffect(PotionEffectType.JUMP_BOOST);
            slowApplied = false;
        }
        if (resistanceApplied) {
            if (buff != null) {
                buff.removePotionEffect(PotionEffectType.RESISTANCE);
            } else {
                owner.removePotionEffect(PotionEffectType.RESISTANCE);
            }
            resistanceApplied = false;
        }
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        Player owner = svc().self().player();
        int now = Bukkit.getCurrentTick();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            if (owner != null && owner.isOnline()) {
                releaseOwnerEffects(owner);
            } else {
                invulnApplied = false;
                slowApplied = false;
                resistanceApplied = false;
            }
            prepRemainingTicks = 0;
            iaiChargeTick = 0;
            iaiReadyAnnounced = false;
            stanceBeforeStorm = Stance.DRAWN;
            if (!stormActive) {
                stance = Stance.DRAWN;
            }
            if (passive != null) {
                passive.publishIai(false, 0d, false);   
            }
            return;
        }
        if (!isHoldingMainWeapon(owner)) {
            cancelSheathe(owner);
        }
        if (prepRemainingTicks > 0 && --prepRemainingTicks == 0) {
            stance = Stance.SHEATHED;
            SayakaSound.sheathed(owner.getWorld(), owner.getLocation());
            requestRepaint();
        }
        advanceIaiCharge(owner, now);
        if (invulnApplied && now >= invulnUntilTick) {
            owner.setInvulnerable(false);
            invulnApplied = false;
        }
        maintainStanceEffects(owner, now);
        if (passive != null) {
            passive.publishBladeState(hudLabel(), chargeLevel);
            boolean charging = iaiCharging();
            passive.publishIai(charging, iaiChargeProgress(iaiChargeTick), isIaiReady(now));
        }
        requestRenderIfChanged();
    }

    /** 维持纳刀与蓄势期间的缓慢 IV、禁跳与抗性 I，大招风暴期间跳过减速与自身抗性。 */
    private void maintainStanceEffects(Player owner, int now) {
        boolean locked = (stance == Stance.SHEATHED && !stormActive) || prepRemainingTicks > 0;
        if (locked) {
            owner.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 10,
                    SHEATHE_SLOW_AMPLIFIER, true, false, false));
            owner.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 10,
                    SHEATHE_JUMP_AMPLIFIER, true, false, false));
            slowApplied = true;
        } else if (slowApplied) {
            owner.removePotionEffect(PotionEffectType.SLOWNESS);
            owner.removePotionEffect(PotionEffectType.JUMP_BOOST);
            slowApplied = false;
        }
        boolean wantResistance = stance == Stance.SHEATHED && prepRemainingTicks == 0 && !stormActive;
        if (wantResistance) {
            if (!resistanceApplied || now % 10 == 0) {
                if (buff != null) {
                    buff.applyPotionEffect(PotionEffectType.RESISTANCE, 40, 0);
                }
            }
            resistanceApplied = true;
        } else if (resistanceApplied) {
            if (buff != null) {
                buff.removePotionEffect(PotionEffectType.RESISTANCE);
            }
            resistanceApplied = false;
        }
    }

    // ===== 居合蓄力提示 =====

    private boolean iaiCharging() {
        return !stormActive && (stance == Stance.SHEATHED || prepRemainingTicks > 0);
    }

    private boolean isIaiReady(int now) {
        return iaiCharging() && prepRemainingTicks == 0
                && iaiChargeComplete(iaiChargeTick) && now >= nextIaiTick;
    }

    /** 推进纳刀蓄力条、环绕影尘与递增复合音，蓄满且闸门就绪时播报就绪提示。 */
    private void advanceIaiCharge(Player owner, int now) {
        if (!iaiCharging()) {
            iaiChargeTick = 0;
            iaiReadyAnnounced = false;
            return;
        }
        if (iaiChargeTick < IAI_CHARGE_TICKS) {
            iaiChargeTick++;
            if (iaiChargeTick % IAI_CHARGE_SOUND_STEP_TICKS == 0) {
                SayakaSound.iaiChargeTick(owner.getWorld(), owner.getLocation(),
                        iaiChargeSoundStep(iaiChargeTick));
            }
        }
        if (now % 2 == 0) {
            SayakaVfx.iaiCharge(owner.getWorld(), owner.getLocation(),
                    iaiChargeProgress(iaiChargeTick), now);
        }
        if (!iaiReadyAnnounced && isIaiReady(now)) {
            iaiReadyAnnounced = true;
            SayakaVfx.iaiReady(owner.getWorld(), owner.getLocation());
            SayakaSound.iaiReady(owner.getWorld(), owner.getLocation());
        }
    }

    /** 主动居合后解除纳刀并播放拔刀反馈，大招风暴期间不解除。 */
    private void releaseSheathe(Player owner) {
        if (stance != Stance.SHEATHED || stormActive) {
            return;
        }
        dropSheatheState(owner, true);
    }

    /** 主手切离影切时静默解除纳刀并清理状态与药水。 */
    private void cancelSheathe(Player owner) {
        if (stormActive || (stance != Stance.SHEATHED && prepRemainingTicks <= 0)) {
            return;
        }
        dropSheatheState(owner, false);
    }

    private void dropSheatheState(Player owner, boolean withFeedback) {
        stance = Stance.DRAWN;
        prepRemainingTicks = 0;
        iaiChargeTick = 0;
        iaiReadyAnnounced = false;
        if (owner != null) {
            if (slowApplied) {
                owner.removePotionEffect(PotionEffectType.SLOWNESS);
                owner.removePotionEffect(PotionEffectType.JUMP_BOOST);
                slowApplied = false;
            }
            if (resistanceApplied) {
                if (buff != null) {
                    buff.removePotionEffect(PotionEffectType.RESISTANCE);
                } else {
                    owner.removePotionEffect(PotionEffectType.RESISTANCE);
                }
                resistanceApplied = false;
            }
            if (withFeedback) {
                SayakaSound.drawn(owner.getWorld(), owner.getLocation());
                SayakaVfx.stanceToggle(owner.getWorld(), owner.getLocation(), false);
            }
        }
        requestRepaint();
    }

    /** 通过 {@link MainWeapon.Utils#getWeaponId} 判断玩家主手是否仍持有影切。 */
    private boolean isHoldingMainWeapon(Player owner) {
        return getId().equals(MainWeapon.Utils.getWeaponId(owner.getInventory().getItemInMainHand()));
    }

    // ===== 拔刀近战 =====

    /** 处理拔刀左键命中，先判自持冷却与蓄势状态，再结算物理、真伤、失衡、爆发回血与充能加成。 */
    @Override
    public void onAttack(AttackSignal signal) {
        Player owner = svc().self().player();
        Player victim = signal == null ? null : signal.victim();
        if (owner == null || victim == null || vitals == null) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (!canUse()) {
            return;
        }
        if (prepRemainingTicks > 0) {
            return;     
        }
        if (stance == Stance.SHEATHED) {
            resolveIai(owner, aimDirection(owner, victim.getLocation()), false, null);
            return;
        }
        if (now < nextAttackTick) {
            return;     
        }
        nextAttackTick = now + MELEE_COOLDOWN_TICKS;

        vitals.physicalDamage(victim, owner, MELEE_PHYSICAL);
        vitals.trueDamage(victim, owner, MELEE_TRUE_DAMAGE);
        SayakaImbalance.add(victim.getUniqueId(), MELEE_IMBALANCE, now, owner.getUniqueId());
        if (SayakaImbalance.isBursting(victim.getUniqueId(), now)) {
            vitals.heal(owner, BURST_HIT_HEAL);
        }
        int lvl = chargeLevel;
        if (lvl > 0) {
            chargeLevel = 0;
            SayakaImbalance.add(victim.getUniqueId(), drawnBonusImbalance(lvl), now, owner.getUniqueId());
            vitals.heal(owner, drawnBonusHeal(lvl));
            applyDrawnChargeAoe(owner, victim, lvl);
            SayakaVfx.chargeConsumed(owner.getWorld(), victim.getLocation().clone().add(0d, 1d, 0d), lvl);
            SayakaSound.chargeConsumed(owner.getWorld(), victim.getLocation());
            requestRepaint();
        }
        victim.setNoDamageTicks(0);
        World world = owner.getWorld();
        if (world != null) {
            SayakaVfx.drawnSlash(world, victim.getLocation().clone().add(0d, 1d, 0d), lvl);
            SayakaSound.meleeHit(world, victim.getLocation());
            SayakaVfx.imbalanceHit(world, victim.getLocation().clone().add(0d, 1.2d, 0d));
            SayakaSound.imbalanceHit(world, victim.getLocation());
        }
        if (voice != null) {
            voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_WEAPON_HIT);
        }
    }

    private void applyDrawnChargeAoe(Player owner, Player primary, int level) {
        World world = primary.getWorld();
        if (world == null || vitals == null) {
            return;
        }
        double damage = drawnBonusTrue(level);
        for (Player other : world.getNearbyPlayers(primary.getLocation(), DRAWN_BONUS_RADIUS)) {
            if (other == null || other.equals(owner) || other.equals(primary)
                    || !isAlive(other) || !isHostile(other)) {
                continue;
            }
            vitals.trueDamage(other, owner, damage);
            other.setNoDamageTicks(0);
        }
        SayakaVfx.aoeCleave(world, primary.getLocation(), DRAWN_BONUS_RADIUS, level);
    }

    // ===== 操作入口 =====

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

    private void onRightClick(Player owner) {
        if (stormActive || prepRemainingTicks > 0) {
            return;
        }
        if (passive == null) {
            return;
        }
        if (passive.charges() <= 0) {
            SayakaSound.chargeDenied(owner.getWorld(), owner.getLocation());
            return;
        }
        if (energy == null || !energy.tryConsume(CHARGE_ENERGY_COST)) {
            SayakaSound.chargeDenied(owner.getWorld(), owner.getLocation());   
            if (voice != null) {
                voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_ENERGY_OUT);
            }
            return;
        }
        int taken = passive.takeAllCharges();
        if (taken <= 0) {
            SayakaSound.chargeDenied(owner.getWorld(), owner.getLocation());
            return;
        }
        chargeLevel = Math.min(MAX_CHARGE_LEVEL, taken);
        Location mid = owner.getLocation().clone().add(0d, 1d, 0d);
        SayakaVfx.chargeLoad(owner.getWorld(), mid, owner.getEyeLocation().getDirection(), chargeLevel);
        SayakaSound.chargeLoad(owner.getWorld(), owner.getLocation(), chargeLevel);
        requestRepaint();
    }

    private void onLeftClick(Player owner) {
        if (stormActive) {
            return;
        }
        if (stance == Stance.SHEATHED && prepRemainingTicks == 0) {
            resolveIai(owner, aimDirection(owner, null), false, null);
        }
    }

    private void onDrop(Player owner) {
        if (stormActive) {
            return;
        }
        if (prepRemainingTicks > 0) {
            prepRemainingTicks = 0;
            SayakaSound.drawn(owner.getWorld(), owner.getLocation());
            requestRepaint();
            return;
        }
        if (stance == Stance.DRAWN) {
            prepRemainingTicks = SHEATHE_PREP_TICKS;
            chargeLevel = 0;    
            iaiChargeTick = 0;
            iaiReadyAnnounced = false;
            SayakaSound.sheathePrep(owner.getWorld(), owner.getLocation());
            SayakaVfx.stanceToggle(owner.getWorld(), owner.getLocation(), true);
        } else {
            stance = Stance.DRAWN;
            chargeLevel = 0;
            iaiChargeTick = 0;
            iaiReadyAnnounced = false;
            SayakaSound.drawn(owner.getWorld(), owner.getLocation());
            SayakaVfx.stanceToggle(owner.getWorld(), owner.getLocation(), false);
        }
        requestRepaint();
    }

    // ===== 居合结算 =====

    /** 执行防御或主动居合，沿 8 格三维射线结算伤害、失衡、充能加成与 3 层防御无敌。 */
    private void resolveIai(Player owner, Vector axis, boolean defensive, Player attacker) {
        int now = Bukkit.getCurrentTick();
        if (now < nextIaiTick) {
            return;     
        }
        if (axis == null) {
            axis = aimDirection(owner, null);
        }
        if (axis == null) {
            return;
        }
        int lvl = chargeLevel;
        chargeLevel = 0;
        List<Player> hits = collectCorridorHits(owner, axis, IAI_RANGE);
        int imbalance = IAI_IMBALANCE + (defensive ? defenseBonusImbalance(lvl) : activeBonusImbalance(lvl));
        double bonusTrue = defensive ? defenseBonusTrue(lvl) : 0d;
        for (Player victim : hits) {
            if (vitals != null) {
                vitals.physicalDamage(victim, owner, IAI_PHYSICAL);
                if (bonusTrue > 0d) {
                    vitals.trueDamage(victim, owner, bonusTrue);
                }
            }
            SayakaImbalance.add(victim.getUniqueId(), imbalance, now, owner.getUniqueId());
            victim.setNoDamageTicks(0);
            SayakaVfx.iaiHit(victim.getWorld(), victim.getLocation().clone().add(0d, 1.0d, 0d), lvl);
        }
        nextIaiTick = now + IAI_COOLDOWN_TICKS;
        World world = owner.getWorld();
        if (world != null) {
            Location from = owner.getLocation().clone();
            Location to = from.clone().add(axis.clone().multiply(IAI_RANGE));
            SayakaVfx.iaiSlash(world, from, to, defensive, lvl);
            SayakaSound.iai(world, owner.getLocation(), defensive);
            if (lvl > 0) {
                SayakaSound.chargeConsumed(world, owner.getLocation());
            }
        }
        if (grantsImmunity(defensive, lvl)) {
            owner.setInvulnerable(true);
            invulnApplied = true;
            invulnUntilTick = now + IMMUNE_TICKS;
            SayakaVfx.immuneShield(world, owner.getLocation(), now);
            SayakaSound.immuneShield(world, owner.getLocation());
        }
        if (defensive && defenseWindowUntil > now) {
            defenseWindowUsed = true;
            if (attacker != null) {
                lockedEnemyId = attacker.getUniqueId();
                lockedUntilTick = now + LOCK_TICKS;
            }
        }
        if (!defensive && !hits.isEmpty() && voice != null) {
            voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_WEAPON_HIT);
        }
        releaseSheathe(owner);
        if (lvl > 0) {
            requestRepaint();
        }
    }

    /** 按三维点到射线距离收集居合走廊内的敌对目标。 */
    private List<Player> collectCorridorHits(Player owner, Vector axis, double range) {
        List<Player> hits = new ArrayList<>();
        Location eye = owner.getEyeLocation();
        if (eye.getWorld() == null) {
            return hits;
        }
        for (Player candidate : eye.getWorld().getNearbyPlayers(eye, range + 2.0d)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate) || !isHostile(candidate)) {
                continue;
            }
            Location body = candidate.getLocation().clone().add(0d, 1.0d, 0d);
            if (insideIaiCorridor(body.getX() - eye.getX(), body.getY() - eye.getY(), body.getZ() - eye.getZ(),
                    axis.getX(), axis.getY(), axis.getZ())) {
                hits.add(candidate);
            }
        }
        return hits;
    }

    // ===== 受伤订阅 =====

    /** 受伤回调，纳刀中受到敌对玩家攻击且居合闸门就绪时触发防御居合。 */
    private void onDamaged(Player source, double amount) {
        if (source == null) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            return;
        }
        if (!isHostile(source)) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        boolean sheathedReady = stance == Stance.SHEATHED && prepRemainingTicks == 0;
        boolean windowActive = defenseWindowUntil > now && !defenseWindowUsed;
        if (!sheathedReady && !windowActive) {
            return;
        }
        if (now < nextIaiTick) {
            return;
        }
        resolveIai(owner, aimDirection(owner, source.getLocation()), true, source);
    }

    // ===== 技能与大招协作 =====

    public void armDefenseWindow(int nowTick) {
        defenseWindowUntil = nowTick + DEFENSE_WINDOW_TICKS;
        defenseWindowUsed = false;
    }

    public Player lockedEnemy(int nowTick) {
        if (lockedEnemyId == null || nowTick > lockedUntilTick) {
            lockedEnemyId = null;
            return null;
        }
        Player target = Bukkit.getPlayer(lockedEnemyId);
        if (target == null || !target.isOnline() || target.isDead() || target.getHealth() <= 0d) {
            lockedEnemyId = null;
            return null;
        }
        return target;
    }

    public void beginStorm() {
        if (stormActive) {
            return;
        }
        stormActive = true;
        stanceBeforeStorm = stance;
        stance = Stance.SHEATHED;
        prepRemainingTicks = 0;
        chargeLevel = 0;
        iaiChargeTick = 0;
        iaiReadyAnnounced = false;
        Player owner = svc().self().player();
        if (owner != null) {
            owner.removePotionEffect(PotionEffectType.SLOWNESS);
            owner.removePotionEffect(PotionEffectType.JUMP_BOOST);
            slowApplied = false;
        }
    }

    public void endStorm() {
        if (!stormActive) {
            return;
        }
        stormActive = false;
        stance = stanceBeforeStorm == null ? Stance.DRAWN : stanceBeforeStorm;
        prepRemainingTicks = 0;
        Player owner = svc().self().player();
        if (owner != null && buff != null) {
            buff.removePotionEffect(PotionEffectType.RESISTANCE);
            resistanceApplied = false;
        }
        requestRepaint();
    }

    public boolean isStormActive() {
        return stormActive;
    }

    // ===== 外观与重绘 =====

    @Override
    protected boolean canUse() {
        return buff == null || buff.canUseMainWeapon();
    }

    private String hudLabel() {
        if (stormActive) {
            return "剑刃风暴";
        }
        if (prepRemainingTicks > 0) {
            return "纳刀·蓄势";
        }
        return stance == Stance.SHEATHED ? "纳刀" : "拔刀";
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
        meta.setEnchantmentGlintOverride(chargeLevel > 0);
        Component suffix = Component.text(" 「" + hudLabel() + "」").color(NamedTextColor.GRAY).decorate(TextDecoration.BOLD);
        if (chargeLevel > 0) {
            suffix = suffix.append(Component.text(" 充能x" + chargeLevel, NamedTextColor.RED, TextDecoration.BOLD));
        }
        meta.displayName(weaponName().append(suffix));
        stack.setItemMeta(meta);
        return stack;
    }

    private void requestRenderIfChanged() {
        if (render == null) {
            return;
        }
        String signature = stance + "/" + prepRemainingTicks + "/" + chargeLevel + "/" + stormActive;
        if (!signature.equals(lastRenderSignature)) {
            lastRenderSignature = signature;
            render.requestRepaint();
        }
    }

    private void requestRepaint() {
        lastRenderSignature = "";
        if (render != null) {
            render.requestRepaint();
        }
    }

    // ===== 纯函数与几何工具 =====

    public static int drawnBonusImbalance(int level) {
        return tableOf(DRAWN_BONUS_IMBALANCE, level);
    }

    public static double drawnBonusHeal(int level) {
        return tableOf(DRAWN_BONUS_HEAL, level);
    }

    public static double drawnBonusTrue(int level) {
        return tableOf(DRAWN_BONUS_TRUE, level);
    }

    public static int defenseBonusImbalance(int level) {
        return tableOf(SHEATH_DEFENSE_BONUS_IMBALANCE, level);
    }

    public static double defenseBonusTrue(int level) {
        return tableOf(SHEATH_DEFENSE_BONUS_TRUE, level);
    }

    public static int activeBonusImbalance(int level) {
        return tableOf(SHEATH_ACTIVE_BONUS_IMBALANCE, level);
    }

    public static boolean grantsImmunity(boolean defensive, int level) {
        return defensive && level >= MAX_CHARGE_LEVEL;
    }

    public static double iaiChargeProgress(int elapsedTicks) {
        if (elapsedTicks <= 0) {
            return 0d;
        }
        return Math.min(1d, elapsedTicks / (double) IAI_CHARGE_TICKS);
    }

    public static boolean iaiChargeComplete(int elapsedTicks) {
        return elapsedTicks >= IAI_CHARGE_TICKS;
    }

    public static int iaiChargeSoundStep(int elapsedTicks) {
        if (elapsedTicks < IAI_CHARGE_SOUND_STEP_TICKS) {
            return 0;
        }
        return Math.min(2, elapsedTicks / IAI_CHARGE_SOUND_STEP_TICKS - 1);
    }

    /** 判断目标是否落在眼睛沿准星方向 8 格、侧向半径 {@value #IAI_LATERAL} 的三维圆柱走廊内。 */
    public static boolean insideIaiCorridor(double dx, double dy, double dz,
                                            double axisX, double axisY, double axisZ) {
        double along = dx * axisX + dy * axisY + dz * axisZ;
        if (along < 0d || along > IAI_RANGE + 1.0E-6d) {
            return false;
        }
        double perpX = dx - axisX * along;
        double perpY = dy - axisY * along;
        double perpZ = dz - axisZ * along;
        double perpendicular = Math.sqrt(perpX * perpX + perpY * perpY + perpZ * perpZ);
        return perpendicular <= IAI_LATERAL;
    }

    private static int tableOf(int[] table, int level) {
        if (table == null || level <= 0) {
            return 0;
        }
        return table[Math.min(level, table.length) - 1];
    }

    private static double tableOf(double[] table, int level) {
        if (table == null || level <= 0) {
            return 0d;
        }
        return table[Math.min(level, table.length) - 1];
    }

    // ===== 方向与目标判定 =====

    /** 计算居合三维方向，优先指向目标身体中心以保留俯仰分量，无目标时取准星视线。 */
    private static Vector aimDirection(Player owner, Location target) {
        Location eye = owner.getEyeLocation();
        if (target != null) {
            Vector delta = target.toVector().add(new Vector(0d, 1.0d, 0d)).subtract(eye.toVector());
            if (delta.lengthSquared() > 1.0E-6d) {
                return delta.normalize();
            }
        }
        Vector look = eye.getDirection();
        if (look.lengthSquared() > 1.0E-6d) {
            return look.clone().normalize();
        }
        return new Vector(0d, 0d, 1d);
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    private boolean isHostile(Player player) {
        return faction == null || faction.isHostileTo(player.getUniqueId());
    }
}
