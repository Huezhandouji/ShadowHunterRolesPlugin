package com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenVfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Random;

/**
 * 「绯红渡鸦」被动，统一管理浮空机动（3.5 秒滞空、免疫黑暗与失明、双击空格关闭、按蹲加速下落）、主动机动充能池、落地冲击与角色唯一的 ActionBar HUD。
 * <p>{@link #hoverActive} 是浮空状态的唯一真值，浮空环粒子与 HUD 状态均以此为准。落地冲击按本次悬停期间的峰值离地高度判定。
 */
public class RavenAirMobilityPassive extends PassiveSkill {

    public static final String ID = "raven_air_mobility_passive";

    // ===== 浮空机动参数 =====

    public static final int HOVER_DURATION_TICKS = 70;

    public static final double HOVER_HORIZONTAL_SPEED = 0.6d;

    public static final double HOVER_SPEED_MULTIPLIER = 3d;

    public static final double HOVER_RISE = 0.12d;

    public static final double HOVER_HOLD = 0d;

    public static final int DOUBLE_TAP_WINDOW_TICKS = 4;

    public static final double FAST_FALL_BASE_SINK = 0.35d;

    public static final double FAST_FALL_RAMP_PER_TICK = 0.06d;

    public static final double FAST_FALL_MAX_SINK = 2.0d;

    // ===== 落地与冲击参数 =====

    public static final int LANDING_SPEED_AMPLIFIER = 5;

    public static final int LANDING_SPEED_TICKS = 40;

    public static final double LANDING_IMPACT_MIN_HEIGHT = 1.5d;

    public static final double LANDING_IMPACT_RADIUS = 5.0d;

    public static final double LANDING_IMPACT_DAMAGE = 10d;

    public static final int LANDING_IMPACT_SANTE_MIN = 3;
    public static final int LANDING_IMPACT_SANTE_MAX = 6;

    public static final double LANDING_IMPACT_KNOCKBACK = 1.5d;

    public static final double TAKEOFF_GROUND_PROXIMITY = 1.5d;

    /** 触地离地高度阈值（格），覆盖半砖与雪层同时避免离地不足 1 格时误判落地。 */
    public static final double GROUND_TOUCH_HEIGHT = 0.6d;

    // ===== 主动机动充能 =====

    public static final int MAX_CHARGES = 3;

    public static final int CHARGE_REGEN_TICKS = 300;

    public static final int CHARGE_REGEN_ENERGY_COST = 10;

    public static final int AIR_DASH_INTERVAL_TICKS = 20;

    /** 击杀顺手充能后的标记有效窗（刻），供语音组件在同刻判定。 */
    private static final int KILL_CHARGE_MARKER_TICKS = 2;

    /** 瞄准模式，浮空时默认锁定，地面强制为单发。 */
    public enum AimMode {
        LOCK,
        SINGLE
    }

    // ===== HUD 参数 =====

    private static final int HUD_KEEPALIVE_TICKS = 10;

    public static final int HOVER_BAR_SEGMENTS = 3;

    private static final char HOVER_BAR_FILLED = '■';

    private static final char HOVER_BAR_EMPTY = '□';

    // ===== 协作组件 =====

    private EnergyComponent energy;
    private VitalsComponent vitals;
    private BuffComponent buff;

    private RavenFloatingTextComponent voice;
    private SanTEComponent sante;
    private FactionComponent faction;

    private VitalsComponent.PlayerKilledListener killEntry;

    private int lastKillChargeTick = NO_KILL_CHARGE;

    private final Random random = new Random();

    // ===== 悬停状态 =====

    private boolean hoverActive;

    private int hoverUntilTick;

    private boolean hoverGravityDisabled;

    private double hoverPeakHeight;

    private double armedFallHeight;

    private boolean wasOnGround;

    private boolean hoveredThisAirPhase;

    private boolean dashSuspended;

    private double phase;

    private boolean jumpWasHeld;

    private int lastJumpPressTick = -1;

    private int sneakHoldTicks;

    // ===== 瞄准与弹药读数 =====

    private AimMode aimMode = AimMode.SINGLE;
    private int charges = MAX_CHARGES;
    private int chargeTick;

    private int hudAmmo = -1;
    private int hudAmmoMax = -1;
    private int hudTick;
    private String lastHudText = "";

    public RavenAirMobilityPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<RavenAirMobilityPassive> {

        public Specification() {
            super(Component.text("浮空机动"),
                    List.of(
                            Component.text("经技能或空中丢出主武器位移后若仍在空中，进入浮空机动 3.5 秒"),
                            Component.text("浮空期间：水平高速自由移动（3 倍）、按跳缓慢上升、按蹲加速下落"),
                            Component.text("浮空期间免疫黑暗与失明；武器为「锁定」模式，空中左键切换「锁定 / 自主」"),
                            Component.text("0.2 秒内双击空格 ⇒ 主动解除浮空开始下落（这是唯一的主动解除手段）"),
                            Component.text("空中丢出主武器：快装 2 发 + 0.2 秒内前冲 8 格并刷新浮空（耗 1 层机动，间隔 1 秒）"),
                            Component.text("机动充能：上限 3 层，每 15 秒消耗 10 能量充 1 层，击杀敌人立刻充 1 层"),
                            Component.text("落地冲击：从 ≥1.5 格高的浮空落地时，对 r5 内敌人造成伤害并击退"),
                            Component.text("无视坠落伤害；每次从浮空落地获得 2 秒速度 6"),
                            Component.text("actionbar 显示：浮空/地面（浮空时后跟 ■■■ 进度条）· 散华弹药 · 机动层数 · 锁定/自主")
                    ));
            requires(EnergyComponent.class).requires(VitalsComponent.class)
                    .requires(BuffComponent.class).requires(SanTEComponent.class)
                    .requires(FactionComponent.class)
                    .requires(RavenFloatingTextComponent.class);
        }

        @Override
        public RavenAirMobilityPassive create(String id, ComponentServicesPort services) {
            return new RavenAirMobilityPassive(id, services, this);
        }
    }

    // ===== 生命周期 =====

    /** 启动时缓存依赖、初始化地面状态并订阅击杀充能事件。 */
    @Override
    public void start() {
        energy = svc().components().get(EnergyComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        faction = svc().components().get(FactionComponent.class);
        voice = svc().components().get(RavenFloatingTextComponent.class);

        hoverActive = false;
        hoverUntilTick = 0;
        hoverPeakHeight = 0d;
        armedFallHeight = 0d;
        hoveredThisAirPhase = false;
        dashSuspended = false;
        phase = 0d;
        jumpWasHeld = false;
        lastJumpPressTick = -1;
        sneakHoldTicks = 0;
        aimMode = AimMode.SINGLE;
        charges = MAX_CHARGES;
        chargeTick = 0;
        hudAmmo = -1;
        hudAmmoMax = -1;
        hudTick = 0;
        lastHudText = "";
        lastKillChargeTick = NO_KILL_CHARGE;

        Player owner = self();
        wasOnGround = owner != null && isOnGround(owner);

        if (vitals != null) {
            killEntry = vitals.addPlayerKilledListener(this, event -> {
                if (event == null) {
                    return;
                }
                Player selfPlayer = self();
                if (selfPlayer != null && event.getKiller() != selfPlayer) {
                    return;     
                }
                int before = charges;
                grantCharge();
                if (charges > before) {
                    lastKillChargeTick = org.bukkit.Bukkit.getCurrentTick();
                }
            });
        }
    }

    /** 停用时撤销击杀订阅、恢复重力并清空空中状态与 HUD 读数。 */
    @Override
    public void stop() {
        if (vitals != null && killEntry != null) {
            vitals.removePlayerKilledListener(killEntry);
        }
        killEntry = null;
        releaseGravity(self());
        hoverActive = false;
        hoverUntilTick = 0;
        hoverPeakHeight = 0d;
        armedFallHeight = 0d;
        hoveredThisAirPhase = false;
        dashSuspended = false;
        wasOnGround = false;
        jumpWasHeld = false;
        lastJumpPressTick = -1;
        sneakHoldTicks = 0;
        charges = MAX_CHARGES;
        chargeTick = 0;
        aimMode = AimMode.SINGLE;
        hudAmmo = -1;
        hudAmmoMax = -1;
        lastHudText = "";
        lastKillChargeTick = NO_KILL_CHARGE;
        voice = null;
        energy = null;
        vitals = null;
        buff = null;
        sante = null;
        faction = null;
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        Player owner = self();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            releaseGravity(owner);
            hoverActive = false;
            hoveredThisAirPhase = false;
            armedFallHeight = 0d;
            hoverPeakHeight = 0d;
            wasOnGround = false;
            sneakHoldTicks = 0;
            return;
        }

        owner.setFallDistance(0f);
        phase += 0.35d;

        int now = org.bukkit.Bukkit.getCurrentTick();
        boolean onGround = isOnGround(owner);
        InputState input = readInput(owner);

        advanceHover(owner, input, onGround, now);

        if (input.jump && !jumpWasHeld) {
            lastJumpPressTick = now;
        }
        jumpWasHeld = input.jump;

        syncGravity(owner);

        advanceChargeRegen(owner);

        if (!wasOnGround && onGround) {
            onLand(owner);
        }
        wasOnGround = onGround;

        if (!hoverActive) {
            aimMode = AimMode.SINGLE;
        }

        publishHud(owner);
    }

    /** 推进浮空状态与浮空环粒子，悬停期间无论是否被空中前冲挂起均保持粒子与状态一致。 */
    private void advanceHover(Player owner, InputState input, boolean onGround, int now) {
        if (!hoverActive) {
            sneakHoldTicks = 0;
            return;
        }
        hoveredThisAirPhase = true;
        boolean suspended = dashSuspended;

        boolean landed = !suspended && onGround;
        boolean expired = !suspended && now >= hoverUntilTick;
        boolean doubleTap = !suspended
                && isDoubleTapJump(now, lastJumpPressTick, input.jump, jumpWasHeld);
        if (landed || expired || doubleTap) {
            if (doubleTap && !landed) {
                RavenSound.ravenHoverDropSound(owner.getWorld(), owner.getLocation());
            }
            endHover(owner, !landed);     
            return;
        }

        if (!suspended) {
            applyHoverPhysics(owner, input);
        }
        hoverPeakHeight = Math.max(hoverPeakHeight, heightAboveGround(owner));
        applyHoverImmunity(owner);
        RavenVfx.ravenHoverRing(owner.getWorld(), owner.getLocation(), phase);
    }

    // ===== 悬停控制 =====

    public boolean isHovering() {
        return hoverActive;
    }

    /** 进入或刷新浮空机动，同时将瞄准模式复位为锁定，刷新时不重置峰值高度。 */
    public void enterHover() {
        Player owner = self();
        boolean wasActive = hoverActive;
        hoverActive = true;
        hoverUntilTick = org.bukkit.Bukkit.getCurrentTick() + HOVER_DURATION_TICKS;
        aimMode = AimMode.LOCK;
        resetPeakIfFresh(wasActive, owner);
        hoveredThisAirPhase = true;
        sneakHoldTicks = 0;
        if (owner != null) {
            World world = owner.getWorld();
            if (!wasActive) {
                RavenSound.ravenHoverEnterSound(world, owner.getLocation());
            }
            RavenVfx.ravenHoverEnterBurst(world, owner.getLocation());
        }
    }

    private void resetPeakIfFresh(boolean wasActive, Player owner) {
        if (wasActive) {
            return;
        }
        hoverPeakHeight = owner == null ? 0d : heightAboveGround(owner);
    }

    /** 仅刷新浮空剩余时间，保留当前瞄准模式与峰值高度，未悬停时等价于 {@link #enterHover()}。 */
    public void refreshHover() {
        if (!hoverActive) {
            enterHover();
            return;
        }
        hoverUntilTick = org.bukkit.Bukkit.getCurrentTick() + HOVER_DURATION_TICKS;
        fastFallActiveReset();
    }

    private void fastFallActiveReset() {
        sneakHoldTicks = 0;
    }

    /** 立即结束浮空机动并武装峰值落地冲击。 */
    public void endHover() {
        endHover(self(), true);
    }

    /** 内部结束悬停、记录峰值高度、恢复重力并按需播放脱离特效。 */
    private void endHover(Player owner, boolean emitVfx) {
        if (!hoverActive) {
            return;
        }
        hoverActive = false;
        hoverUntilTick = 0;
        sneakHoldTicks = 0;
        armedFallHeight = Math.max(armedFallHeight, hoverPeakHeight);
        if (emitVfx && owner != null) {
            RavenSound.ravenHoverExitSound(owner.getWorld(), owner.getLocation());
            RavenVfx.ravenHoverExitBurst(owner.getWorld(), owner.getLocation());
        }
    }

    /** 空中主动机动开始时挂起悬停物理与结束判定，仍保持浮空环粒子绘制。 */
    public void beginAirDash() {
        dashSuspended = true;
    }

    public void endAirDash() {
        endAirDash(true);
    }

    /** 结束空中主动机动并恢复悬停物理，{@code refreshHover} 为 true 时刷新浮空时长。 */
    public void endAirDash(boolean refreshHover) {
        dashSuspended = false;
        if (refreshHover) {
            enterHover();
        }
    }

    public boolean isDashSuspended() {
        return dashSuspended;
    }

    // ===== 悬停物理与落地 =====

    private void applyHoverPhysics(Player owner, InputState input) {
        if (input.sneak) {
            sneakHoldTicks++;
        } else {
            sneakHoldTicks = 0;
        }
        double vy = hoverVerticalVelocity(input.jump, input.sneak, sneakHoldTicks);
        Vector horizontal = hoverHorizontalVelocity(input.forwardImpulse, input.strafeImpulse,
                owner.getLocation().getYaw(), HOVER_HORIZONTAL_SPEED);
        owner.setVelocity(new Vector(horizontal.getX(), vy, horizontal.getZ()));
        owner.setFallDistance(0f);
    }

    private void applyHoverImmunity(Player owner) {
        owner.removePotionEffect(PotionEffectType.BLINDNESS);
        owner.removePotionEffect(PotionEffectType.DARKNESS);
    }

    private void syncGravity(Player owner) {
        if (hoverActive) {
            if (!hoverGravityDisabled) {
                owner.setGravity(false);
                hoverGravityDisabled = true;
            }
        } else {
            releaseGravity(owner);
        }
    }

    private void releaseGravity(Player owner) {
        if (!hoverGravityDisabled) {
            return;
        }
        hoverGravityDisabled = false;
        if (owner != null) {
            owner.setGravity(true);
        }
    }

    // ===== 落地结算 =====

    private void onLand(Player owner) {
        double armed = armedFallHeight;
        boolean fromHover = hoveredThisAirPhase;
        armedFallHeight = 0d;
        hoverPeakHeight = 0d;
        hoveredThisAirPhase = false;
        sneakHoldTicks = 0;

        if (shouldImpactOnLanding(armed)) {
            resolveLandingImpact(owner);
        }
        if (fromHover) {
            grantLandingHaste(owner);
        }
    }

    private void resolveLandingImpact(Player owner) {
        World world = owner.getWorld();
        Location center = owner.getLocation();
        if (world == null || vitals == null) {
            return;
        }
        RavenSound.ravenLandingImpactSound(world, center);
        RavenVfx.ravenLandingImpact(world, center.clone().add(0d, 0.1d, 0d), LANDING_IMPACT_RADIUS);
        if (voice != null) {
            voice.saySpecial(owner, RavenFloatingTextComponent.MOMENT_LANDING);
        }

        for (Entity entity : owner.getNearbyEntities(LANDING_IMPACT_RADIUS, LANDING_IMPACT_RADIUS,
                LANDING_IMPACT_RADIUS)) {
            if (!(entity instanceof Player victim) || victim.equals(owner)) {
                continue;
            }
            if (victim.isDead() || !victim.isOnline()) {
                continue;
            }
            if (faction != null && !faction.isHostileTo(victim.getUniqueId())) {
                continue;
            }
            vitals.physicalDamage(victim, owner, LANDING_IMPACT_DAMAGE, LANDING_IMPACT_KNOCKBACK);
            if (sante != null) {
                sante.decreaseSanTE(victim.getUniqueId(),
                        rollInclusive(random, LANDING_IMPACT_SANTE_MIN, LANDING_IMPACT_SANTE_MAX));
            }
            victim.setNoDamageTicks(0);
        }
    }

    private void grantLandingHaste(Player owner) {
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SPEED, LANDING_SPEED_TICKS, LANDING_SPEED_AMPLIFIER,
                    true, false);
        }
        World world = owner.getWorld();
        RavenSound.ravenLandingHasteSound(world, owner.getLocation());
        RavenVfx.ravenLandingHasteBurst(world, owner.getLocation());
    }

    // ===== 充能池 =====

    public int charges() {
        return charges;
    }

    public int chargeRegenRemainingTicks() {
        return charges >= MAX_CHARGES ? 0 : Math.max(0, CHARGE_REGEN_TICKS - chargeTick);
    }

    public boolean hasCharge() {
        return charges > 0;
    }

    /** 消耗一层主动机动，层数不足时返回 false。 */
    public boolean consumeCharge() {
        if (charges <= 0) {
            return false;
        }
        charges--;
        return true;
    }

    public void grantCharge() {
        if (charges >= MAX_CHARGES) {
            return;
        }
        charges++;
        Player owner = self();
        if (owner != null) {
            grantChargeFeedback(owner, false);
        }
    }

    private void advanceChargeRegen(Player owner) {
        if (charges >= MAX_CHARGES) {
            chargeTick = 0;
            return;
        }
        chargeTick++;
        if (chargeTick < CHARGE_REGEN_TICKS) {
            return;
        }
        chargeTick = 0;
        int available = energy != null ? energy.current() : 0;
        if (!shouldRegenCharge(charges, MAX_CHARGES, available)) {
            return;     
        }
        if (energy.tryConsume(CHARGE_REGEN_ENERGY_COST)) {
            charges++;
            grantChargeFeedback(owner, true);
        }
    }

    private void grantChargeFeedback(Player owner, boolean fromRegen) {
        World world = owner.getWorld();
        Location mid = owner.getLocation().clone().add(0d, 1d, 0d);
        if (fromRegen) {
            RavenSound.ravenChargeStoredSound(world, owner.getLocation());
            RavenVfx.ravenChargeStored(world, mid);
        } else {
            RavenSound.ravenChargeFromKillSound(world, owner.getLocation());
            RavenVfx.ravenChargeFromKill(world, mid);
        }
    }

    // ===== 瞄准模式 =====

    public AimMode aimMode() {
        return aimMode;
    }

    public boolean isAimingLock() {
        return aimMode == AimMode.LOCK;
    }

    public AimMode toggleAimMode() {
        aimMode = aimMode == AimMode.LOCK ? AimMode.SINGLE : AimMode.LOCK;
        Player owner = self();
        if (owner != null) {
            RavenSound.ravenAimModeToggleSound(owner.getWorld(), owner.getLocation(), aimMode == AimMode.LOCK);
        }
        return aimMode;
    }

    // ===== ActionBar HUD =====

    /** 接收主武器推送的当前弹药读数，由本组件统一输出 ActionBar。 */
    public void publishAmmo(int current, int max) {
        this.hudAmmo = current;
        this.hudAmmoMax = max;
    }

    private void publishHud(Player owner) {
        String text = hudPlainText(hoverActive, aimMode);
        if (!text.equals(lastHudText)) {
            lastHudText = text;
            hudTick = 0;
            owner.sendActionBar(hudComponent());
            return;
        }
        if (++hudTick >= HUD_KEEPALIVE_TICKS) {
            hudTick = 0;
            owner.sendActionBar(hudComponent());
        }
    }

    private Component hudComponent() {
        NamedTextColor stateColor = hoverActive ? NamedTextColor.AQUA : NamedTextColor.GRAY;
        boolean lock = aimMode == AimMode.LOCK;
        Component head = Component.text(stateName(hoverActive), stateColor)
                .decorate(TextDecoration.BOLD);
        if (hoverActive) {
            head = head.append(Component.text(" ")).append(
                    Component.text(hoverBar(hoverRemainingTicks())).color(NamedTextColor.AQUA));
        }
        return head
                .append(Component.text(" | ").color(NamedTextColor.DARK_GRAY))
                .append(Component.text("散华 ").color(NamedTextColor.DARK_RED))
                .append(Component.text(ammoText()).color(NamedTextColor.RED))
                .append(Component.text(" | ").color(NamedTextColor.DARK_GRAY))
                .append(Component.text("机动 ").color(NamedTextColor.GOLD))
                .append(Component.text(chargeText()).color(NamedTextColor.YELLOW))
                .append(Component.text(" | ").color(NamedTextColor.DARK_GRAY))
                .append(Component.text(lock ? "锁定" : "自主",
                        lock ? NamedTextColor.RED : NamedTextColor.WHITE));
    }

    /** 构建用于变化比对的 HUD 纯文本签名，包含浮空进度条。 */
    private String hudPlainText(boolean hovering, AimMode mode) {
        String bar = hovering ? hoverBar(hoverRemainingTicks()) : "";
        return stateName(hovering) + bar + "|" + ammoText() + "|" + chargeText() + "|" + mode.name();
    }

    public int hoverRemainingTicks() {
        if (!hoverActive) {
            return 0;
        }
        return Math.max(0, hoverUntilTick - org.bukkit.Bukkit.getCurrentTick());
    }

    /** 按整秒分段构建 3 格浮空剩余时间进度条。 */
    public static String hoverBar(int remainingTicks) {
        int seconds = Math.max(0, remainingTicks) / 20;
        int filled = Math.min(HOVER_BAR_SEGMENTS, seconds);
        StringBuilder bar = new StringBuilder(HOVER_BAR_SEGMENTS);
        for (int i = 0; i < HOVER_BAR_SEGMENTS; i++) {
            bar.append(i < filled ? HOVER_BAR_FILLED : HOVER_BAR_EMPTY);
        }
        return bar.toString();
    }

    private static String stateName(boolean hovering) {
        return hovering ? "浮空" : "地面";
    }

    private String ammoText() {
        if (hudAmmo < 0 || hudAmmoMax < 0) {
            return "—";
        }
        return hudAmmo + "/" + hudAmmoMax;
    }

    private String chargeText() {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < MAX_CHARGES; i++) {
            builder.append(i < charges ? '●' : '○');
        }
        return builder.toString();
    }

    // ===== 技能协作读口 =====

    public double hoverPeakHeight() {
        return hoverPeakHeight;
    }

    public double currentHeightAboveGround() {
        Player owner = self();
        return owner == null ? Double.MAX_VALUE : heightAboveGround(owner);
    }

    /** 显式以当前离地高度武装落地冲击，供三技能在浮空形态下联动触发。 */
    public void armLandingImpactForCurrentHeight() {
        armedFallHeight = Math.max(armedFallHeight, Math.max(hoverPeakHeight, currentHeightAboveGround()));
    }

    /** 返回本次击杀是否刚触发击杀充能，依赖本组件早于语音组件注册。 */
    public boolean killChargeJustGranted() {
        return org.bukkit.Bukkit.getCurrentTick() - lastKillChargeTick <= KILL_CHARGE_MARKER_TICKS;
    }

    public boolean isAirborneNow() {
        Player owner = self();
        return owner != null && !isTouchingGround(heightAboveGround(owner));
    }

    /** 判断身下 1.5 格内是否存在方块以允许起跳，为技能一与技能三共用口径。 */
    public boolean canTakeOffHere() {
        Player owner = self();
        if (owner == null) {
            return false;
        }
        Location at = owner.getLocation();
        boolean feetSolid = at.getBlock().getBoundingBox().getVolume() > 0d;
        return canTakeOff(feetSolid, heightAboveGround(owner));
    }

    // ===== 纯函数与输入读取 =====

    /** 计算悬停垂直速度，按蹲加速下落优先于按跳上升。 */
    public static double hoverVerticalVelocity(boolean jump, boolean sneak, int sneakHoldTicks) {
        if (sneak) {
            return -fastFallSink(sneakHoldTicks);
        }
        return jump ? HOVER_RISE : HOVER_HOLD;
    }

    /** 按当前输入与朝向计算无状态的悬停水平速度向量。 */
    public static Vector hoverHorizontalVelocity(int forwardImpulse, int strafeImpulse,
                                                 double yawDegrees, double speed) {
        int forward = Integer.signum(forwardImpulse);
        int strafe = Integer.signum(strafeImpulse);
        if (forward == 0 && strafe == 0) {
            return new Vector(0d, 0d, 0d);
        }
        double radians = Math.toRadians(yawDegrees);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        Vector direction = new Vector(strafe * cos - forward * sin, 0d, forward * cos + strafe * sin);
        if (direction.lengthSquared() < 1.0E-9d) {
            return new Vector(0d, 0d, 0d);
        }
        return direction.normalize().multiply(Math.max(0d, speed));
    }

    public static double fastFallSink(int heldTicks) {
        double ramp = FAST_FALL_BASE_SINK + FAST_FALL_RAMP_PER_TICK * Math.max(0, heldTicks);
        return Math.min(FAST_FALL_MAX_SINK, ramp);
    }

    public static boolean isDoubleTapJump(int nowTick, int lastPressTick, boolean jumpHeld, boolean jumpWasHeld) {
        if (!jumpHeld || jumpWasHeld) {
            return false;       
        }
        if (lastPressTick < 0) {
            return false;       
        }
        return nowTick - lastPressTick <= DOUBLE_TAP_WINDOW_TICKS;
    }

    public static boolean shouldImpactOnLanding(double armedFallHeight) {
        return armedFallHeight >= LANDING_IMPACT_MIN_HEIGHT;
    }

    public static boolean shouldRegenCharge(int charges, int maxCharges, int energy) {
        return charges < maxCharges && energy >= CHARGE_REGEN_ENERGY_COST;
    }

    /** 判断脚格为空且离地高度不超过 {@value #TAKEOFF_GROUND_PROXIMITY} 时允许起跳。 */
    public static boolean canTakeOff(boolean feetBlockSolid, double heightAboveGround) {
        return !feetBlockSolid && heightAboveGround <= TAKEOFF_GROUND_PROXIMITY;
    }

    public static int rollInclusive(Random random, int min, int max) {
        if (random == null || max <= min) {
            return min;
        }
        return min + random.nextInt(max - min + 1);
    }

    public static double groundLevelY(int startBlockY, int minY, java.util.function.IntPredicate solidAt) {
        for (int by = startBlockY; by >= minY; by--) {
            if (solidAt.test(by)) {
                return by + 1d;
            }
        }
        return minY;
    }

    public static boolean isTouchingGround(double heightAboveGround) {
        return heightAboveGround <= GROUND_TOUCH_HEIGHT;
    }

    // ===== 内部状态与工具 =====

    private static final int NO_KILL_CHARGE = -1000;

    private record InputState(boolean jump, boolean sneak, int forwardImpulse, int strafeImpulse) {
    }

    /** 读取玩家当前按键输入，不可用时退化为仅读取潜行状态。 */
    private static InputState readInput(Player owner) {
        try {
            Input input = owner.getCurrentInput();
            if (input != null) {
                int forward = (input.isForward() ? 1 : 0) - (input.isBackward() ? 1 : 0);
                int strafe = (input.isLeft() ? 1 : 0) - (input.isRight() ? 1 : 0);
                return new InputState(input.isJump(), input.isSneak(), forward, strafe);
            }
        } catch (RuntimeException ignored) {
        }
        return new InputState(false, owner.isSneaking(), 0, 0);
    }

    private Player self() {
        return svc().self() == null ? null : svc().self().player();
    }

    private static boolean isOnGround(Player owner) {
        return isTouchingGround(heightAboveGround(owner));
    }

    private static double heightAboveGround(Player owner) {
        Location at = owner.getLocation();
        World world = at.getWorld();
        if (world == null) {
            return 0d;
        }
        int bx = at.getBlockX();
        int bz = at.getBlockZ();
        double ground = groundLevelY(at.getBlockY() - 1, world.getMinHeight(),
                by -> world.getBlockAt(bx, by, bz).getBoundingBox().getVolume() > 0d);
        return at.getY() - ground;
    }
}
