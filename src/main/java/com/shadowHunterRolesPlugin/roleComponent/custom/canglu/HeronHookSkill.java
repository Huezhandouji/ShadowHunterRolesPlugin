package com.shadowHunterRolesPlugin.roleComponent.custom.canglu;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower.Kind;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.ChargeState;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * 旋律选取（青金石，3 号位）：**双存储勾爪**（2026-10-25 重做）。
 *
 * <ul>
 *   <li>左键 / 右键 / Q 均可抛出勾爪（40 格/秒，最远 50 格），命中敌人 8 物理 + 4~6 特殊值</li>
 *   <li>再次释放 → 以 40 格/秒把自己拉过去，拉拽期间抗性 IV</li>
 *   <li>命中后最多附着 5 秒；附着期间**冰澜（音澜）只能使用右枪**</li>
 *   <li>存量 2 个，12 秒恢复一个，每个消耗 10 能量；**命中后才扣存量**；每次释放有 0.1 秒释放间隔
 *       （回复节拍见 {@link ChargeState}：满仓不计时不扣能、缺能冻结剩余、能量恢复后继续）</li>
 *   <li>绳索为白色粒子，飞行/附着时微微抛物线，拉拽时绷直</li>
 *   <li><b>拉拽最长 3 秒</b>（{@value #PULL_MAX_TICKS} 刻）：到点自动脱钩 —— 修 2026-10-30 反馈的
 *       "被移动目标/墙壁拖成无限拉拽"；</li>
 *   <li><b>0.15 秒内连按两次蹲下</b>（{@value #DOUBLE_SNEAK_WINDOW_TICKS} 刻）⇒ 主动取消当前勾爪
 *       （飞行 / 附着 / 拉拽都算），取消拉拽时会把速度清零；</li>
 * </ul>
 */
public class HeronHookSkill extends Skill {

    public static final String ID = "cangluMelodySelectionSkill";

    public static final int MAX_CHARGES = 2;
    public static final int CHARGE_TICKS = 240;
    public static final int CHARGE_ENERGY = 10;

    /** 释放间隔（刻）= 0.1 秒（S3：存储技能每次释放的固定间隔，与命中扣存量无关）。 */
    public static final int RELEASE_COOLDOWN_TICKS = 2;
    public static final double SPEED = 2.0d;
    public static final double MAX_DISTANCE = 50d;
    public static final double HIT_RADIUS = 1.5d;
    public static final int ATTACH_TICKS = 100;
    /** 勾爪物理倍率：旧伤害 8 ⇒ 8/10。 */
    private static final double HOOK_DAMAGE_RATIO = 0.8d;
    /** 特殊值区间（需求：4~6）；倍率 0.8~1.2，按 0.2 步长对应旧整数 roll。 */
    public static final int SANTE_MIN = 4;
    public static final int SANTE_MAX = 6;
    private static final double SPECIAL_RATIO_MIN = 0.8d;
    private static final double SPECIAL_RATIO_MAX = 1.2d;

    /** 拉拽的最长时间（刻）= 3 秒：超时自动脱钩，防止被移动目标/卡墙拖到无限久（2026-10-30 修复）。 */
    public static final int PULL_MAX_TICKS = 60;

    /** 双击蹲下的判定窗口（刻）= 0.15 秒：两次"蹲下按下"的间隔在此之内 ⇒ 取消当前勾爪。 */
    public static final int DOUBLE_SNEAK_WINDOW_TICKS = 3;

    private enum Mode {IDLE, FLYING, ATTACHED, PULLING}

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private SanTEComponent sante;
    private FactionComponent faction;
    private BuffComponent buff;
    private HeronFloatingTextComponent voice;

    private Mode mode = Mode.IDLE;
    private ItemDisplay display;
    private ItemDisplay display2;
    private Location hookPos;
    private Vector dir = new Vector(0, 0, 1);
    private double flown;
    private int attachTicks;
    private UUID stuckEntity;

    /**
     * 存储状态机（S3/S4）：存量、12 秒回复 CD、缺能停滞冻结、满则停、释放（命中）消费 1 个。
     * <p>旧实现是私有 {@code charges}/{@code chargeTimer}，缺能会丢掉整整一个周期；
     * 改由 {@link ChargeState} 承担后，缺能只是冻结剩余、能量恢复就继续。
     */
    private final ChargeState chargeState = new ChargeState(MAX_CHARGES, CHARGE_TICKS, CHARGE_ENERGY, true);

    /** {@link ChargeState} 的能量面：读当前 / 尝试扣（与其它角色的存储共用同一状态机）。 */
    private final ChargeState.EnergyPort energyPort = new ChargeState.EnergyPort() {
        @Override
        public int current() {
            return energy == null ? 0 : energy.current();
        }

        @Override
        public boolean tryConsume(int amount) {
            return energy != null && energy.tryConsume(amount);
        }
    };

    private int phase;
    private com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent render;
    private int redFlash;
    private Location pullTarget;
    private boolean chargeSpent;

    /** 本次拉拽已经持续的刻数（只在 {@link Mode#PULLING} 有意义；到 {@value #PULL_MAX_TICKS} 脱钩）。 */
    private int pullTicks;

    /** 上一刻是否按着蹲下（用来取"按下沿"）。 */
    private boolean wasSneaking;

    /** 上次蹲下按下的相位（{@link #phase}）；-1 = 还没按过 / 已消费。 */
    private int lastSneakPressPhase = -1;

    /** 同一 tick 的去重（可放置物品右键会补发一个 LEFT_CLICK ⇒ 一次输入只认一次）。 */
    private int lastTriggerTick = Integer.MIN_VALUE;

    public HeronHookSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<HeronHookSkill> {

        public Specification() {
            super(
                    Component.text("旋律选取"),
                    java.util.List.of(
                            Component.text("抛出勾爪（40 格/秒，最远 50 格）"),
                            Component.text("命中敌人：")
                                    .append(AttackPower.damageText("8 物理", Kind.PHYSICAL, HOOK_DAMAGE_RATIO))
                                    .append(Component.text(" + "))
                                    .append(AttackPower.damageText("4~6 特殊值", Kind.SPECIAL,
                                            SPECIAL_RATIO_MIN, SPECIAL_RATIO_MAX)),
                            Component.text("再次释放把自己拉过去（抗性 IV）"),
                            Component.text("双存储，12 秒恢复一个（10 能量；缺能则冻结）"),
                            Component.text("附着期间只能使用右枪")
                    ),
                    RELEASE_COOLDOWN_TICKS,
                    0,
                    Material.LAPIS_LAZULI
            );
            requires(VitalsComponent.class).requires(EnergyComponent.class).requires(SanTEComponent.class)
                    .requires(FactionComponent.class).requires(BuffComponent.class);
        }

        @Override
        public HeronHookSkill create(String id, ComponentServicesPort services) {
            return new HeronHookSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = getComponent(VitalsComponent.class);
        energy = getComponent(EnergyComponent.class);
        sante = getComponent(SanTEComponent.class);
        faction = getComponent(FactionComponent.class);
        buff = getComponent(BuffComponent.class);
        render = getComponent(com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent.class);
        voice = getComponent(HeronFloatingTextComponent.class);
        pullTicks = 0;
        wasSneaking = false;
        lastSneakPressPhase = -1;
    }

    @Override
    public void stop() {
        clearHook();
    }

    @Override
    public void onCast(CastSignal signal) {
        Player player = svc().self().player();
        if (player == null) {
            return;
        }
        int triggerTick = Bukkit.getCurrentTick();
        if (lastTriggerTick != Integer.MIN_VALUE && triggerTick - lastTriggerTick <= 1) {
            return;     // 同一次右键可能补发 LEFT_CLICK ⇒ 同一 tick 只认一次
        }
        lastTriggerTick = triggerTick;
        //S3/S10：冷却中 / 被沉默眩晕 ⇒ 真的不能放；存量只在"抛出新勾爪"时需要，
        //"已附着后再次释放拉拽"属二段释放，不占存量。
        if (isCoolingDown() || !canUse()) {
            return;
        }
        if (mode == Mode.IDLE && !chargeState.hasCharge()) {
            return;
        }
        //S3：每次释放固定 0.1 秒释放间隔；存量只在命中时扣（见 spendCharge）
        startCooldown(RELEASE_COOLDOWN_TICKS);
        if (mode == Mode.ATTACHED) {
            startPull(player);
        } else if (mode == Mode.IDLE) {
            launch(player);
        }
    }

    private void launch(Player player) {
        chargeSpent = false;
        Vector look = player.getEyeLocation().getDirection().normalize();
        Vector right = look.clone().crossProduct(new Vector(0, 1, 0));
        if(right.lengthSquared() < 1e-6){ right = new Vector(1, 0, 0); }
        right.normalize();
        //勾爪由**左手**发射（左手腹部高度，避免挡视野）
        hookPos = anchor(player).add(look.clone().multiply(0.8d));
        dir = look;
        mode = Mode.FLYING;
        flown = 0d;
        spawnDisplay(player);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_THROW, 0.9f, 1.3f);
    }

    private void spawnDisplay(Player player) {
        display = (ItemDisplay) player.getWorld().spawnEntity(hookPos, org.bukkit.entity.EntityType.ITEM_DISPLAY);
        display.setItemStack(new ItemStack(Material.DIAMOND_PICKAXE));
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        display.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
        display.setGravity(false);
        display.setInvulnerable(true);
        display.setPersistent(false);
        display.setSilent(true);
        display.setViewRange(1.5f);
        display.setRotation(player.getLocation().getYaw(), 0f);
        display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(0.45f), new Quaternionf(new AxisAngle4f((float) Math.PI / 4f, 0, 0, 1))));
        //第二把：与第一把 90° 错开（两把镐交错）
        display2 = (ItemDisplay) player.getWorld().spawnEntity(hookPos, org.bukkit.entity.EntityType.ITEM_DISPLAY);
        display2.setItemStack(new ItemStack(Material.DIAMOND_PICKAXE));
        display2.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        display2.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
        display2.setGravity(false);
        display2.setInvulnerable(true);
        display2.setPersistent(false);
        display2.setSilent(true);
        display2.setViewRange(1.5f);
        display2.setRotation(player.getLocation().getYaw(), 0f);
        display2.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(0.45f), new Quaternionf(new AxisAngle4f((float) Math.PI / 4f, 1, 0, 0))));
    }

    @Override
    public void update() {
        Player player = svc().self().player();
        if (player == null || !player.isOnline()) {
            clearHook();
            return;
        }
        phase++;
        //S3：每刻推进存储状态机（满则停 / 缺能冻结剩余 / 到点扣 10 能量 +1）
        chargeState.tick(energy == null ? 0 : energy.current(), energyPort);
        //★ 双击蹲下取消（2026-10-30）：只在"有勾爪"时判定。
        //  空闲期蹲下只是潜行移动键，不参与任何逻辑，也不留基准相位。
        if (mode == Mode.IDLE) {
            wasSneaking = player.isSneaking();
            lastSneakPressPhase = -1;
        } else if (detectDoubleSneak(player)) {
            cancelHookByDoubleSneak(player);
            return;
        }
        switch (mode) {
            case FLYING -> tickFlying(player);
            case ATTACHED -> tickAttached(player);
            case PULLING -> tickPulling(player);
            default -> {
            }
        }
        //★ 存储回复倒计时不是冷却（框架不会为它逐刻重绘）⇒ 回复中 / 停滞时自己请求重绘。
        //  改动存量（命中 / 回复成功）时另有一次 syncItem，保证"跳一格"也立刻可见。
        if (chargeState.refilling() || chargeState.stalled()) {
            syncItem();
        }
    }

    /**
     * **是否应当消耗能量回复一次存量**（**纯函数**，口径与 {@link ChargeState} 的回复条件一致）：
     * 未满仓 **且** 能量够付一次存储费。
     * <p>生产路径已改由 {@link ChargeState} 承担（满则停、缺能冻结剩余、到点扣费 +1）；
     * 保留该纯函数是因为本角色的离线测试 {@code HeronMechanicsTest} 仍在钉住同一口径。
     */
    public static boolean shouldRegenCharge(int charges, int maxCharges, int energy) {
        return charges < maxCharges && energy >= CHARGE_ENERGY;
    }

    private void tickFlying(Player player) {
        if (display == null || !display.isValid() || hookPos == null) {
            clearHook();
            return;
        }
        Location next = hookPos.clone().add(dir.clone().multiply(SPEED));
        flown += SPEED;
        RayTraceResult blockHit = hookPos.getWorld().rayTraceBlocks(hookPos, dir, SPEED,
                org.bukkit.FluidCollisionMode.NEVER, true);
        Player victim = findVictim(player, hookPos, next);
        if (victim != null) {
            hit(player, victim, next);
            return;
        }
        if (blockHit != null) {
            hookPos = blockHit.getHitPosition().toLocation(hookPos.getWorld())
                    .add(dir.clone().multiply(-0.1d));
            spendCharge();
            mode = Mode.ATTACHED;
            attachTicks = 0;
            redFlash = 3;
            display.teleport(hookPos);
            if (display2 != null && display2.isValid()) { display2.teleport(hookPos); }
            player.getWorld().playSound(hookPos, Sound.BLOCK_CHAIN_PLACE, 0.8f, 1.4f);
            return;
        }
        if (flown >= MAX_DISTANCE) {
            clearHook();
            return;
        }
        hookPos = next;
        display.teleport(hookPos);
        if (display2 != null && display2.isValid()) { display2.teleport(hookPos); }
        rope(player, hookPos, 0.5d, false);
        //每 0.25 秒一闪
        if (phase % 5 == 0) {
            player.getWorld().spawnParticle(Particle.DUST, hookPos, 8, 0.08d, 0.08d, 0.08d, 0d,
                    new Particle.DustOptions(Color.fromRGB(160, 220, 255), 1.2f));
        }
    }

    private void tickAttached(Player player) {
        if (hookPos == null || display == null || !display.isValid()) {
            clearHook();
            return;
        }
        if (stuckEntity != null) {
            Player target = org.bukkit.Bukkit.getPlayer(stuckEntity);
            if (target == null || !target.isOnline() || target.isDead()) {
                clearHook();
                return;
            }
            hookPos = target.getLocation().add(0d, 0.9d, 0d);
            display.teleport(hookPos);
            if (display2 != null && display2.isValid()) { display2.teleport(hookPos); }
        }
        rope(player, hookPos, 0.02d, redFlash > 0);
        if (redFlash > 0) { redFlash--; }
        if (++attachTicks >= ATTACH_TICKS
                || player.getLocation().distanceSquared(hookPos) > MAX_DISTANCE * MAX_DISTANCE) {
            clearHook();
        }
    }

    private void startPull(Player player) {
        mode = Mode.PULLING;
        pullTicks = 0;
        //拉拽终点：命中实体 ⇒ 实体脚下；命中方块 ⇒ 找一个能站人的位置（不往地里拉）
        Player target = stuckEntity == null ? null : org.bukkit.Bukkit.getPlayer(stuckEntity);
        pullTarget = (target != null && target.isOnline() && !target.isDead())
                ? target.getLocation().clone()
                : safeStand(hookPos);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 0.9f, 1.2f);
    }

    private void tickPulling(Player player) {
        if (hookPos == null || display == null || !display.isValid()) {
            clearHook();
            return;
        }
        //★ 最长拉拽 3 秒：任何原因（目标移动 / 卡墙 / 速度被清）导致拉不到，都到点脱钩
        if (shouldAbortPull(++pullTicks)) {
            timeOutPull(player);
            return;
        }
        Location dest = pullTarget != null ? pullTarget : hookPos;
        Location aim = dest.clone().add(0d, 1.0d, 0d);
        Vector delta = aim.toVector().subtract(player.getEyeLocation().toVector());
        double distance = delta.length();
        if (distance <= 1.6d) {
            //落点再做一次安全检查：脚/头两格可站立，否则往上找
            Location landing = safeStand(dest);
            //★★ `Player#teleport(Location)` 会把**视角**一起写成该 Location 的 yaw/pitch，
            //   而 safeStand() 造出来的是 `new Location(world, x, y, z)`（yaw=0 / pitch=0）；
            //   命中实体时 pullTarget 还是**目标**的 Location（yaw = 对方朝向）。
            //   ⇒ 到位瞬间角色会"突然转一下视角"（转向正南 / 转向敌人的朝向）。
            //   修法：把落点的朝向显式改成玩家**当前**朝向再做传送，位置变、视角不变。
            Location view = player.getLocation();
            landing.setYaw(view.getYaw());
            landing.setPitch(view.getPitch());
            player.teleport(landing);
            player.setVelocity(new Vector(0, 0, 0));
            player.setFallDistance(0f);
            clearHook();
            return;
        }
        Vector step = delta.normalize().multiply(Math.min(SPEED, Math.max(0.25d, distance - 1.2d)));
        player.setVelocity(step);
        player.setFallDistance(0f);
        player.getWorld().spawnParticle(Particle.DUST, player.getLocation().add(0d, 0.5d, 0d), 1,
                0.1d, 0.1d, 0.1d, 0d, new Particle.DustOptions(Color.fromRGB(200, 240, 255), 1f));
        buff.applyPotionEffect(PotionEffectType.RESISTANCE, 20, 3, true, false);
    }

    /** 从给定点向上找一个"两格空气 + 脚下实心"的落脚点，避免拉进地面卡住。 */
    private Location safeStand(Location at) {
        org.bukkit.World world = at.getWorld();
        int bx = at.getBlockX();
        int bz = at.getBlockZ();
        int startY = at.getBlockY();
        for (int dy = 0; dy <= 5; dy++) {
            int y = startY + dy;
            Location feet = new Location(world, bx + 0.5d, y, bz + 0.5d);
            boolean air = feet.getBlock().isPassable() && feet.clone().add(0d, 1d, 0d).getBlock().isPassable();
            boolean floor = feet.clone().add(0d, -1d, 0d).getBlock().getType().isSolid();
            if (air && floor) {
                return feet;
            }
        }
        return at.clone().add(0d, 1.2d, 0d);
    }

    private Player findVictim(Player shooter, Location from, Location to) {
        for (Player candidate : from.getNearbyPlayers(1.8d)) {
            if (candidate == null || candidate.equals(shooter) || !faction.isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            if (candidate.getLocation().add(0d, 0.9d, 0d).distanceSquared(to) <= HIT_RADIUS * HIT_RADIUS) {
                return candidate;
            }
        }
        return null;
    }

    private void hit(Player player, Player victim, Location at) {
        vitals.physicalDamage(victim, player, AttackPower.physical(player, HOOK_DAMAGE_RATIO));
        int specialRoll = java.util.concurrent.ThreadLocalRandom.current()
                .nextInt(SANTE_MAX - SANTE_MIN + 1);
        sante.decreaseSanTE(victim.getUniqueId(),
                AttackPower.special(player, SPECIAL_RATIO_MIN + specialRoll * 0.2d));
        stuckEntity = victim.getUniqueId();
        hookPos = victim.getLocation().add(0d, 0.9d, 0d);
        spendCharge();
        mode = Mode.ATTACHED;
        attachTicks = 0;
        redFlash = 3;
        display.teleport(hookPos);
        player.getWorld().playSound(at, Sound.ENTITY_ARROW_HIT, 0.9f, 0.8f);
        if (voice != null) { voice.sayMoment(player, HeronFloatingTextComponent.MOMENT_HOOK); }
        player.getWorld().spawnParticle(Particle.CRIT, at, 8, 0.2d, 0.2d, 0.2d, 0.1d);
    }

    /** 勾爪锚点：左手侧、腹部高度，离视线足够低，不挡视野。 */
    private Location anchor(Player player) {
        Vector look = player.getEyeLocation().getDirection().setY(0);
        if (look.lengthSquared() < 1e-6) { look = new Vector(0, 0, 1); }
        look.normalize();
        Vector right = look.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 1e-6) { right = new Vector(1, 0, 0); }
        right.normalize();
        return player.getLocation().add(0d, 1.0d, 0d)
                .add(right.multiply(-0.38d))
                .add(look.multiply(0.3d));
    }

    /** 绳索：飞行时向下垂的抛物线，附着后绷直；{@code red} = 命中瞬间的红闪。 */
    private void rope(Player player, Location point, double sag, boolean red) {
        Location from = anchor(player);
        Vector delta = point.toVector().subtract(from.toVector());
        int steps = Math.max(4, (int) (delta.length() * 2));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double wave = Math.sin(t * Math.PI) * sag;
            Location at = from.clone().add(delta.clone().multiply(t)).add(0d, -wave, 0d);
            player.getWorld().spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions(red ? Color.fromRGB(255, 70, 70)
                            : Color.fromRGB(245, 248, 255), red ? 1.1f : 0.8f));
        }
    }

    /** 命中（实体或方块）才扣一层，每次投掷最多扣一次。 */
    private void spendCharge() {
        if (chargeSpent) {
            return;
        }
        chargeSpent = true;
        if (chargeState.tryConsumeCharge()) {
            syncItem();
        }
    }

    /**
     * **双击蹲下的判定窗口**（纯函数）：两次"蹲下按下"的相位差 &lt;= {@value #DOUBLE_SNEAK_WINDOW_TICKS}
     * 刻（0.15 秒）⇒ 算双击。
     * <p>抽成纯函数的理由同存量闸门：0.15 秒是手感参数，写错不会报错、只会变成
     * "几乎触发不了"或"一蹲就断"。第二刻必须严格晚于第一刻（同一刻不可能按两次）。
     */
    public static boolean withinDoubleSneakWindow(int firstPressPhase, int secondPressPhase) {
        return secondPressPhase > firstPressPhase
                && secondPressPhase - firstPressPhase <= DOUBLE_SNEAK_WINDOW_TICKS;
    }

    /** **拉拽超时判定**（纯函数）：累计拉拽刻数达到 {@value #PULL_MAX_TICKS}（3 秒）⇒ 该脱钩了。 */
    public static boolean shouldAbortPull(int pullTicks) {
        return pullTicks >= PULL_MAX_TICKS;
    }

    /**
     * 检测"双击蹲下"：只在**按下沿**（false → true）计数；窗口外的一次按下只刷新基准。
     * <p>为什么轮询而不是挂事件：本仓先例 {@code RavenAirMobilityPassive} 的输入也是每 tick 读
     * {@link Player#isSneaking()}（组件不自挂监听器，输入统一走 update 节拍）。
     */
    private boolean detectDoubleSneak(Player player) {
        boolean sneaking = player.isSneaking();
        boolean pressed = sneaking && !wasSneaking;
        wasSneaking = sneaking;
        if (!pressed) {
            return false;
        }
        if (lastSneakPressPhase >= 0 && withinDoubleSneakWindow(lastSneakPressPhase, phase)) {
            lastSneakPressPhase = -1;
            return true;
        }
        lastSneakPressPhase = phase;
        return false;
    }

    /** 双击蹲下取消勾爪：主动取消拉拽时把速度清零（否则会带着拉拽速度继续飞出去）。 */
    private void cancelHookByDoubleSneak(Player player) {
        boolean pulling = mode == Mode.PULLING;
        clearHook();
        if (pulling) {
            player.setVelocity(new Vector(0, 0, 0));
            player.setFallDistance(0f);
        }
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.7f, 1.5f);
    }

    /** 拉拽 3 秒超时：脱钩 + 掐掉剩余速度，避免"卡墙后一直悬空被拖"。 */
    private void timeOutPull(Player player) {
        clearHook();
        player.setVelocity(new Vector(0, 0, 0));
        player.setFallDistance(0f);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_CHAIN_BREAK, 0.8f, 0.9f);
    }

    /** 是否有勾爪正附着（音澜据此禁用左枪）。 */
    public boolean isAttached() {
        return mode == Mode.ATTACHED;
    }

    private void clearHook() {
        if (display != null && display.isValid()) {
            display.remove();
        }
        if (display2 != null && display2.isValid()) {
            display2.remove();
        }
        display2 = null;
        display = null;
        hookPos = null;
        pullTarget = null;
        stuckEntity = null;
        pullTicks = 0;
        mode = Mode.IDLE;
    }

    // ───────── 物品画法（基类统一；角色只给存储读数） ─────────

    /** 存量 {@code X/2}（基类画成"技能名 + X/X + CD"；缺能/停滞由基类画灰 + ENERGYLACK）。 */
    @Override
    protected int displayCount() {
        return chargeState.count();
    }

    @Override
    protected int displayMax() {
        return MAX_CHARGES;
    }

    /**
     * **物品栏角标 = 当前存量**（用户 2026-11-14 需求：二技能物品数量显示存了几个勾爪）。
     * <p>{@code 0} 个时也回 1（Minecraft 物品数量 0 不可见且会消失；名字里的 {@code 0/2}
     * 仍由 {@link #displayCount()} 负责说明）。
     */
    @Override
    protected int displayStackAmount() {
        return Math.max(1, chargeState.count());
    }

    @Override
    protected int refillRemainingTicks() {
        //满仓不显示 CD；回复中显示剩余刻（缺能时被 ChargeState 冻结在原值）
        return chargeState.refilling() ? chargeState.refillRemaining() : -1;
    }

    @Override
    protected boolean refillStalled() {
        return chargeState.stalled();
    }

    private void syncItem() {
        if (render != null) {
            render.requestRepaint();
        }
    }

    @Override
    protected boolean canUse() {
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy == null ? 0 : energy.current();
    }
}
