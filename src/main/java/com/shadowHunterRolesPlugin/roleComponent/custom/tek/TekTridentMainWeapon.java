package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * 「特克」主武器「逆命天理」（三叉戟），左键造成 4 物理、4 真实伤害与 1 层真理（0.2 秒冷却，蓄力中禁攻），右键按住蓄力 0.8 秒松手发动 0.2 秒 6 格长枪突刺（3 秒冷却，对沿途每个敌人至多命中一次）。
 * <p>蓄力期间主动调用 {@code startUsingItem} 驱动举枪姿势并每 6 刻重置以拦截原版三叉戟投掷，同步检测 {@code isHandRaised()} 判定松手并在失效时降级为右键心跳间隙判定。
 */
public class TekTridentMainWeapon extends MainWeapon implements OperationProvider {

    public static final String ID = "tekTridentMainWeapon";

    // ===== 基础与蓄力参数 =====

    private static final double PHYSICAL_DAMAGE = 4d;

    private static final double TRUE_DAMAGE = 4d;

    private static final int ATTACK_COOLDOWN_TICKS = 4;

    private static final String ATTACK_COOLDOWN_SECONDS = "0.2";

    private static final double ATTACK_SPEED_VALUE = 100d;

    private static final NamespacedKey ATTACK_SPEED_KEY =
            KeyFactory.Registry.of("tek_trident_main_weapon_attack_speed");

    private static final int CHARGE_TICKS = 16;

    private static final String CHARGE_SECONDS = "0.8";

    /** 维持使用物品状态的刷新周期（6 刻，小于原版三叉戟 10 刻投掷阈值以阻断原版投出）。 */
    private static final int HOLD_REFRESH_AT_TICKS = 6;

    /** 降级路径下相邻两次右键事件的最大允许间隙（刻），超出则视为松手。 */
    private static final int RELEASE_GAP_TICKS = 8;

    /** 蓄满后持续按住的最大防呆时长（刻），超时强制突刺。 */
    private static final int CHARGE_MAX_TICKS = CHARGE_TICKS + 40;

    private static final int CHARGE_NOTE_INTERVAL_TICKS = 2;

    private static final int CHARGE_NOTE_COUNT = CHARGE_TICKS / CHARGE_NOTE_INTERVAL_TICKS;

    private static final double CHARGE_RING_OUTER_RADIUS = 1.7d;

    // ===== 突进参数 =====
    private static final double DASH_DISTANCE = 6d;

    private static final int DASH_FLIGHT_TICKS = 4;

    private static final String DASH_FLIGHT_SECONDS = "0.2";

    private static final int DASH_COOLDOWN_TICKS = 60;

    private static final String DASH_COOLDOWN_SECONDS = "3";

    private static final double DASH_HIT_RADIUS = 1.4d;

    private static final double DASH_SAMPLE_STEP = 1d;

    private static final double DASH_PHYSICAL_DAMAGE = PHYSICAL_DAMAGE;

    private static final double DASH_TRUE_DAMAGE = TRUE_DAMAGE;

    // ===== 协作组件 =====

    private VitalsComponent vitals;
    private BuffComponent buff;
    private TekDestinyPassive destiny;

    // ===== 运行期状态 =====

    private boolean charging;

    private int chargeTicks;

    private boolean chargeArmed;

    private int lastRightClickTick;

    private boolean holdReliable;

    private int rightClickCount;

    private int dashCooldownUntilTick;

    private int dashFlightRemaining;

    private final Vector dashDirection = new Vector(0d, 0d, 1d);

    private double dashPerTick;

    private final List<Player> dashHit = new ArrayList<>();

    private boolean dashReadyAnnounced;

    public TekTridentMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends MainWeapon.Specification<TekTridentMainWeapon> {

        public Specification() {
            super(Component.text("逆命天理"),
                    List.of(Component.text("每次攻击造成 " + (int) PHYSICAL_DAMAGE + " 点物理伤害与 "
                                    + (int) TRUE_DAMAGE + " 点真实伤害，并附加一层「真理」"),
                            Component.text("攻击间隔 " + ATTACK_COOLDOWN_SECONDS + " 秒"),
                            Component.text("按住右键蓄力 " + CHARGE_SECONDS + " 秒，松开右键向前刺出："
                                    + DASH_FLIGHT_SECONDS + " 秒内突击 " + (int) DASH_DISTANCE + " 格"),
                            Component.text("突进沿途命中敌人：造成伤害、叠加真理、减少所有技能冷却、获得能量"),
                            Component.text("一次突进对同一名目标只造成一次伤害"),
                            Component.text("蓄力未满即松手则不出手；蓄力过程中无法攻击"),
                            Component.text("突进冷却 " + DASH_COOLDOWN_SECONDS + " 秒（冷却期间无法蓄力）")),
                    Material.TRIDENT,
                    ATTACK_COOLDOWN_TICKS);
            requires(VitalsComponent.class).requires(BuffComponent.class).requires(TekDestinyPassive.class).requires(FactionComponent.class);
        }

        @Override
        public TekTridentMainWeapon create(String id, ComponentServicesPort services) {
            return new TekTridentMainWeapon(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        destiny = svc().components().get(TekDestinyPassive.class);
    }

    @Override
    public void stop() {
        endUseState(svc().self().player());
        charging = false;
        chargeTicks = 0;
        chargeArmed = false;
        holdReliable = false;
        rightClickCount = 0;
        lastRightClickTick = 0;
        dashFlightRemaining = 0;
        dashCooldownUntilTick = 0;
        dashReadyAnnounced = false;
        dashHit.clear();
    }

    // ===== 物品外观 =====

    /** 构建主武器物品，统一攻速为 100 并在突进冷却就绪时附加常亮附魔光效。 */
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
        applyAttackSpeed(meta);
        if (isDashReady() && canUse()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }

    // ===== 近战攻击 =====

    @Override
    public void onAttack(AttackSignal signal) {
        if (charging) {
            return;
        }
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

        vitals.physicalDamage(victim, owner, PHYSICAL_DAMAGE);
        vitals.trueDamage(victim, owner, TRUE_DAMAGE);
        victim.setNoDamageTicks(0);
        if (destiny != null) {
            destiny.onHit(victim);
        } else {
            TekTruth.addOne(victim.getUniqueId());
        }

        World world = owner.getWorld();
        if (world != null) {
            TekSound.tridentHitSound(world, victim.getLocation());
            TekSound.tridentTrueHitSound(world, victim.getLocation());
        }
        startCooldown();
    }

    // ===== 右键蓄力与松手判定 =====

    /** 处理右键按下与按住心跳，突进冷却中直接忽略，首次按下时启用使用物品状态并探测 {@code isHandRaised()} 可用性。 */
    @Override
    public void onCast(CastSignal signal) {
        if (signal == null || signal.trigger() != CastTrigger.RIGHT_CLICK) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !canUse()) {
            return;
        }
        if (!isDashReady()) {
            return;
        }

        lastRightClickTick = org.bukkit.Bukkit.getCurrentTick();

        if (charging) {
            rightClickCount++;
            return;
        }

        startCharge(owner);
    }

    private void startCharge(Player owner) {
        charging = true;
        chargeArmed = false;
        chargeTicks = 0;
        rightClickCount = 1;

        owner.startUsingItem(org.bukkit.inventory.EquipmentSlot.HAND);
        holdReliable = owner.isHandRaised();

        World world = owner.getWorld();
        if (world != null) {
            TekSound.chargeStartSound(world, owner.getLocation());
        }
    }

    /** 结束玩家的使用物品状态，清除残留举枪姿势。 */
    private void endUseState(Player owner) {
        if (owner != null && owner.isHandRaised()) {
            owner.clearActiveItem();
        }
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            charging = false;
            dashFlightRemaining = 0;
            return;
        }

        if (dashFlightRemaining > 0) {
            advanceDash(owner);
            return;
        }

        if (!charging) {
            maybePlayReadySound(owner);
            return;
        }

        if (!isDashReady()) {
            abortCharge(owner);
            return;
        }

        if (!isHoldingWeapon(owner)) {
            abortCharge(owner);
            return;
        }

        chargeTicks++;
        int now = org.bukkit.Bukkit.getCurrentTick();
        long gap = now - lastRightClickTick;

        if (holdReliable) {
            if (owner.getActiveItemUsedTime() >= HOLD_REFRESH_AT_TICKS) {
                owner.clearActiveItem();
                owner.startUsingItem(org.bukkit.inventory.EquipmentSlot.HAND);
            }
        }

        if (!chargeArmed && chargeTicks >= CHARGE_TICKS) {
            chargeArmed = true;
            World world = owner.getWorld();
            if (world != null) {
                TekSound.chargeArmedSound(world, owner.getLocation());
            }
        }

        chargeFeedback(owner, gap);

        boolean released;
        if (holdReliable) {
            released = !owner.isHandRaised();
        } else {
            released = releaseDetectable() && gap > RELEASE_GAP_TICKS;
        }

        ChargeDecision decision = decideCharge(chargeTicks, chargeArmed, released);
        if (decision == ChargeDecision.FIRE) {
            charging = false;
            chargeArmed = false;
            chargeTicks = 0;
            endUseState(owner);
            launchDash(owner);
        } else if (decision == ChargeDecision.ABORT) {
            abortCharge(owner);
        }
    }

    /** 单刻蓄力状态机决策结果。 */
    enum ChargeDecision {
        CONTINUE,
        FIRE,
        ABORT
    }

    /** 根据累计蓄力刻数、满蓄标志与松手状态决定继续蓄力、出手突刺或作废。 */
    static ChargeDecision decideCharge(int chargeTicks, boolean armed, boolean released) {
        if (released) {
            return armed ? ChargeDecision.FIRE : ChargeDecision.ABORT;
        }
        if (armed && chargeTicks >= CHARGE_MAX_TICKS) {
            return ChargeDecision.FIRE;
        }
        return ChargeDecision.CONTINUE;
    }

    static int chargeTicksForTest() {
        return CHARGE_TICKS;
    }

    static int releaseGapTicksForTest() {
        return RELEASE_GAP_TICKS;
    }

    static int chargeMaxTicksForTest() {
        return CHARGE_MAX_TICKS;
    }

    static int holdRefreshAtTicksForTest() {
        return HOLD_REFRESH_AT_TICKS;
    }

    /** 判断降级路径是否已收到至少两次右键事件，避免单次点击后误判松手。 */
    private boolean releaseDetectable() {
        return rightClickCount >= 2;
    }

    private void chargeFeedback(Player owner, long gap) {
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        double progress = Math.min(1d, chargeTicks / (double) CHARGE_TICKS);
        Location center = owner.getLocation().clone();

        double phase = chargeTicks * 0.45d;
        TekVfx.chargeConverge(world, center, progress, phase, CHARGE_RING_OUTER_RADIUS);

        if (!chargeArmed
                && chargeTicks % CHARGE_NOTE_INTERVAL_TICKS == 0
                && gap <= RELEASE_GAP_TICKS) {
            int index = chargeTicks / CHARGE_NOTE_INTERVAL_TICKS;
            TekSound.chargeUpNote(world, center, index, CHARGE_NOTE_COUNT);
        }
    }

    private void abortCharge(Player owner) {
        boolean wasArmed = chargeArmed;
        charging = false;
        chargeArmed = false;
        chargeTicks = 0;
        endUseState(owner);
        if (!wasArmed && owner != null) {
            World world = owner.getWorld();
            if (world != null) {
                TekSound.chargeAbortSound(world, owner.getLocation());
            }
        }
    }

    private static boolean isHoldingWeapon(Player owner) {
        ItemStack held = owner.getInventory().getItemInMainHand();
        return held != null && !held.getType().isAir() && Utils.isMainWeapon(held)
                && ID.equals(Utils.getWeaponId(held));
    }

    // ===== 长枪突进 =====

    /** 沿当前水平视线发起 0.2 秒 6 格长枪突刺并启动 3 秒突进冷却。 */
    private void launchDash(Player owner) {
        if (!isDashReady()) {
            return;
        }
        Vector look = owner.getEyeLocation().getDirection();
        Vector flat = new Vector(look.getX(), 0d, look.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            Vector body = owner.getLocation().getDirection();
            flat = new Vector(body.getX(), 0d, body.getZ());
        }
        if (flat.lengthSquared() < 1.0E-6d) {
            flat = new Vector(0d, 0d, 1d);
        }
        dashDirection.copy(flat.normalize());
        dashHit.clear();
        dashPerTick = DASH_DISTANCE / Math.max(1, DASH_FLIGHT_TICKS);
        dashFlightRemaining = DASH_FLIGHT_TICKS;
        dashCooldownUntilTick = org.bukkit.Bukkit.getCurrentTick() + DASH_COOLDOWN_TICKS;

        World world = owner.getWorld();
        if (world != null) {
            TekSound.dashLaunchSound(world, owner.getLocation());
        }
    }

    /** 逐刻传送推进突进位移并沿途采样命中敌人。 */
    private void advanceDash(Player owner) {
        World world = owner.getWorld();
        if (world == null) {
            dashFlightRemaining = 0;
            return;
        }
        Location from = owner.getLocation().clone();
        Location to = from.clone().add(dashDirection.clone().multiply(dashPerTick));

        double travelled = dashPerTick;
        for (double d = 0d; d <= travelled; d += DASH_SAMPLE_STEP) {
            Location sample = from.clone().add(dashDirection.clone().multiply(d));
            hitAround(owner, sample);
        }

        owner.teleport(to);
        TekVfx.dashTrail(world, from, 0.35d);
        dashFlightRemaining--;
        if (dashFlightRemaining <= 0) {
            dashFlightRemaining = 0;
            dashHit.clear();
        }
    }

    /** 结算突进沿途半径内的未命中敌人，造成伤害并触发被动。 */
    private void hitAround(Player owner, Location at) {
        if (vitals == null) {
            return;
        }
        for (Player candidate : at.getNearbyPlayers(DASH_HIT_RADIUS)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (dashHit.contains(candidate)) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            dashHit.add(candidate);

            vitals.physicalDamage(candidate, owner, DASH_PHYSICAL_DAMAGE);
            vitals.trueDamage(candidate, owner, DASH_TRUE_DAMAGE);

            if (destiny != null) {
                destiny.onHit(candidate);
            } else {
                TekTruth.addOne(candidate.getUniqueId());
            }

            World world = at.getWorld();
            if (world != null) {
                TekSound.dashImpactSound(world, candidate.getLocation());
                TekVfx.truthStripped(world, candidate.getLocation().clone().add(0d, 1d, 0d),
                        TekTruth.layersOf(candidate.getUniqueId()));
            }
        }
    }

    // ===== 读口与操作面 =====

    public boolean isDashReady() {
        return dashFlightRemaining <= 0 && org.bukkit.Bukkit.getCurrentTick() >= dashCooldownUntilTick;
    }

    public int dashRemainingTicks() {
        return Math.max(0, dashCooldownUntilTick - org.bukkit.Bukkit.getCurrentTick());
    }

    public boolean isCharging() {
        return charging;
    }

    public boolean isChargeArmed() {
        return chargeArmed;
    }

    public int chargeTicks() {
        return chargeTicks;
    }

    public boolean isReleaseDetectable() {
        return charging && releaseDetectable();
    }

    public boolean isDashing() {
        return dashFlightRemaining > 0;
    }

    private void maybePlayReadySound(Player owner) {
        if (!isDashReady() || !canUse()) {
            dashReadyAnnounced = false;
            return;
        }
        if (dashReadyAnnounced) {
            return;
        }
        dashReadyAnnounced = true;
        World world = owner.getWorld();
        if (world != null) {
            TekSound.dashReadySound(world, owner.getLocation());
        }
    }

    /** 组件操作面，支持 {@code state} 状态查询与 {@code ready} 清空突进冷却。 */
    @Override
    public String onOperationCommand(String payload) {
        if (payload == null) {
            return null;
        }
        String[] tokens = payload.trim().split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) {
            return null;
        }
        switch (tokens[0]) {
            case "state" -> {
                return tokens.length == 1 ? stateText() : null;
            }
            case "ready" -> {
                if (tokens.length != 1) {
                    return null;
                }
                dashCooldownUntilTick = 0;
                return stateText();
            }
            default -> {
                return null;
            }
        }
    }

    private String stateText() {
        Player owner = svc().self().player();
        return "charging=" + charging
                + " charge=" + chargeTicks + "/" + CHARGE_TICKS
                + " armed=" + chargeArmed
                + " holdReliable=" + holdReliable
                + " held=" + (owner != null && owner.isHandRaised())
                + " clicks=" + rightClickCount
                + " gapThresh=" + RELEASE_GAP_TICKS
                + " dashReady=" + isDashReady()
                + " dashCd=" + dashRemainingTicks()
                + " flying=" + isDashing();
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canUseMainWeapon();
    }

    VitalsComponent dependencyProbe() {
        return vitals;
    }
}
