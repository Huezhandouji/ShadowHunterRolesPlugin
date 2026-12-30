package com.shadowHunterRolesPlugin.roleComponent.custom.canglu;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower.Kind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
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

import java.util.ArrayList;
import java.util.List;

/**
 * 湛蓝命运（末影水晶，4 号位）：**突进 + 领域**。
 *
 * <ul>
 *   <li>突进：0.15 秒内向前 8 格，抗性 IV、**10 点伤害吸收（持续 4 秒）**、回复 8 SanTE、叠 2 层创伤</li>
 *   <li>领域：半径 25 格、持续 20 秒；领域内本技能 CD 变为 4 秒且只生效突进</li>
 *   <li>领域内每次攻击额外 +1 真实伤害；离开领域即消失</li>
 *   <li>四把钻石巨剑固定在领域边缘：入场砸落后不再旋转/移动；平面始终朝向初始召唤位置；领域结束时下沉消失</li>
 *   <li>领域视觉：每 0.2 秒刷新的旋转三角形 / 正方形 / 六边形 / 三重圆底面，叠加多张大型立体平面图形与强边界</li>
 *   <li>领域结束后才进入 25 秒冷却</li>
 *   <li>显示：领域内 / 突进冷却中，物品名改为 <b>「湛蓝之袭」</b>（金色）</li>
 * </ul>
 *
 * <h2>★ 能量口径：<b>每一次使用（展开领域 / 领域内突进）都恰好消耗 {@value #ENERGY_COST} 能量</b></h2>
 * 三条入口（展开领域、领域内突进、以及"领域已结束但巨剑正在收场"的那段）**全部**走
 * {@link #spendEnergy(Player)} —— 它是唯一的扣能点：先硬判 {@code current() >= 10}，再
 * {@code tryConsume(10)}，两者都成立才算这次使用成功。任何一条路径都不允许"先出效果再判能量"。
 * <p>配套的三道闸门（缺一就会出现"某次使用不扣能"或"扣了能却没出效果"）：
 * <ol>
 *   <li>左键 / 右键 / Q 均可释放（同一 tick 只认一次：{@code END_CRYSTAL} 右键会补发 LEFT_CLICK）；</li>
 *   <li>{@code closing} 期间（领域已结束、巨剑正在收场）不许突进 —— 以前这 12 刻里
 *       {@code domainCenter} 还没清空，能再突进一次而图标显示的是 25 秒冷却；</li>
 *   <li>突进分支也要过 {@code isCoolingDown()} —— 领域结束时那 25 秒冷却对突进同样有效。</li>
 * </ol>
 */
public class HeronFateSkill extends Skill {

    public static final String ID = "cangluDestinySkill";

    public static final int ENERGY_COST = 10;
    public static final double DASH_DISTANCE = 8d;
    public static final int DASH_TICKS = 3;
    /** 每次突进获得 10 点伤害吸收，持续 {@value #ABSORPTION_TICKS} 刻 = 4 秒（与技能介绍一致）。 */
    public static final double ABSORPTION_AMOUNT = 10d;
    public static final int ABSORPTION_TICKS = 80;
    public static final double DOMAIN_RADIUS = 25d;
    public static final int DOMAIN_TICKS = 400;
    public static final int DASH_COOLDOWN_TICKS = 80;
    public static final int COOLDOWN_AFTER_DOMAIN = 500;

    /** 领域内攻击额外 +1 真实伤害的倍率：旧伤害 1 ⇒ 1/10（BASE_ONLY，伤害点在主武器）。 */
    private static final double DOMAIN_TRUE_RATIO = 0.1d;

    /** 四把钻石巨剑的入场砸落时长（刻）：8 刻 = 0.4 秒。 */
    private static final int SWORD_SLAM_TICKS = 8;
    /** 巨剑起始高度（相对领域地面，格）。 */
    private static final double SWORD_START_Y = 12.0d;
    /**
     * 巨剑落地后的**模型中心**高度（相对领域地面，格）。
     *
     * <p>6 倍缩放下模型半长 = **3 格**（同门参考：{@code ResistSwordSlam}「中心 3 格时剑尖正好触地」）
     * ⇒ 取本值时剑尖入地 0.3 格：**正插在地上**、剑身基本全露。
     * <p>旧值 0.5 会把 2.5 格剑身埋进地里，只剩剑柄与上半截（2026-11-15 修）。
     */
    private static final double SWORD_BASE_Y = 2.7d;
    /** 巨剑距离领域中心的半径（格）。 */
    private static final double SWORD_RADIUS = DOMAIN_RADIUS - 2.0d;
    /** 巨剑模型缩放。 */
    private static final float SWORD_SCALE = 6.0f;
    /** 领域结束时巨剑总下沉距离（格）：2026-11-15 需求改为 5 格。 */
    private static final double SWORD_SINK_DISTANCE = 5.0d;
    /** 巨剑每刻下沉的格数（保持原速度不变）。 */
    private static final double SWORD_SINK_STEP = 0.18d;
    /** 下沉总刻数 = 距离 / 速度（不改速度 ⇒ 时间自然变长）。 */
    private static final int SWORD_SINK_TICKS = (int) Math.ceil(SWORD_SINK_DISTANCE / SWORD_SINK_STEP);

    private static final Sound[] DISCS = {
            Sound.MUSIC_DISC_CAT, Sound.MUSIC_DISC_BLOCKS, Sound.MUSIC_DISC_CHIRP,
            Sound.MUSIC_DISC_FAR, Sound.MUSIC_DISC_MALL, Sound.MUSIC_DISC_STRAD
    };

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private SanTEComponent sante;
    private BuffComponent buff;
    private HeronTraumaPassive trauma;

    private Location domainCenter;
    private int domainTicks;
    private int dashCooldown;
    /** 伤害吸收的到期刻（{@code 0} = 没有我们在计时的那层吸收）。 */
    private int absorptionUntilTick;
    private final List<ItemDisplay> swords = new ArrayList<>();
    /** 四把钻石巨剑落地后的固定底座位置（与 {@link #swords} 同下标）。 */
    private final List<Location> swordBases = new ArrayList<>();
    private boolean closing;

    /** 同一 tick 的去重（可放置物品右键会补发一个 LEFT_CLICK ⇒ 一次输入只认一次）。 */
    private int lastTriggerTick = Integer.MIN_VALUE;
    private int closeTicks;
    private int swordAnim;
    private HeronFloatingTextComponent voice;

    public HeronFateSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<HeronFateSkill> {

        public Specification() {
            super(
                    Component.text("湛蓝命运"),
                    List.of(
                            Component.text("突进 8 格（抗性 IV / 10 点吸收 4 秒 / 回 8 SanTE / 2 层创伤）"),
                            Component.text("展开半径 25 格、持续 20 秒的领域"),
                            Component.text("领域内本技能 CD 4 秒，只能突进"),
                            Component.text("领域内攻击额外 +")
                                    .append(AttackPower.baseOnlyDamageText("1 真实伤害", Kind.TRUE, DOMAIN_TRUE_RATIO)),
                            Component.text("每次使用消耗 10 能量"),
                            Component.text("领域结束后进入 25 秒冷却")
                    ),
                    COOLDOWN_AFTER_DOMAIN,
                    ENERGY_COST,
                    Material.END_CRYSTAL
            );
            requires(VitalsComponent.class).requires(EnergyComponent.class).requires(SanTEComponent.class)
                    .requires(BuffComponent.class).requires(HeronTraumaPassive.class);
        }

        @Override
        public HeronFateSkill create(String id, ComponentServicesPort services) {
            return new HeronFateSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = getComponent(VitalsComponent.class);
        energy = getComponent(EnergyComponent.class);
        sante = getComponent(SanTEComponent.class);
        buff = getComponent(BuffComponent.class);
        trauma = getComponent(HeronTraumaPassive.class);
        voice = getComponent(HeronFloatingTextComponent.class);
    }

    @Override
    public void stop() {
        //S2：领域生效中（含收场动画期）被异常停掉时也要补一次冷却，避免白嫖 25 秒
        if ((domainCenter != null || closing) && !isCoolingDown()) {
            startCooldown(COOLDOWN_AFTER_DOMAIN);
        }
        removeSwords();
        //停掉后不再保留领域状态（防止同一实例被重新启用时继续画领域 / 卡在 closing）
        domainCenter = null;
        closing = false;
        //本组件没了就没人收尾吸收 ⇒ 只清"我们自己给的那一层"（别人给得更多时不动）
        Player player = svc().self().player();
        if (absorptionUntilTick > 0 && player != null && player.getAbsorptionAmount() <= ABSORPTION_AMOUNT) {
            player.setAbsorptionAmount(0d);
        }
        absorptionUntilTick = 0;
    }

    @Override
    public void onCast(CastSignal signal) {
        Player player = svc().self().player();
        if (player == null || !buff.canCastSkill()) {
            return;
        }
        int triggerTick = Bukkit.getCurrentTick();
        if (lastTriggerTick != Integer.MIN_VALUE && triggerTick - lastTriggerTick <= 1) {
            return;     // 同一次右键可能补发 LEFT_CLICK ⇒ 同一 tick 只认一次
        }
        lastTriggerTick = triggerTick;
        //★ 领域已结束、巨剑正在收场的那 12 刻：既不能重开领域也不能突进
        if (closing) {
            return;
        }
        if (domainCenter == null) {
            //展开领域：冷却 / 能量两道闸门都在扣能**之前**
            if (isCoolingDown() || !spendEnergy(player)) {
                return;
            }
            openDomain(player);
            dash(player);
            return;
        }
        if (dashCooldown > 0 || isCoolingDown() || !spendEnergy(player)) {
            return;
        }
        dash(player);
        dashCooldown = DASH_COOLDOWN_TICKS;
        //领域内 CD 4 秒：图标也走真实冷却
        startCooldown(DASH_COOLDOWN_TICKS);
    }

    /**
     * **唯一扣能点**：硬判"够不够 10"再扣，返回这次使用是否被允许。
     *
     * <p>{@code EnergyComponent#tryConsume} 本身已经是"不足则 {@code false} 且不扣"，
     * 这里显式再读一次 {@code current()} 是为了让"能量不足"这条分支**永远不产生效果**，
     * 且能顺手给玩家一个失败音（不占 actionbar —— 那条通道归创伤被动）。
     * <p>调用点只有三处（展开领域 / 领域内突进 / 未来新增入口），**不要在别处再写一次扣能**。
     */
    private boolean spendEnergy(Player player) {
        if (energy == null) {
            return false;
        }
        if (energy.current() < ENERGY_COST || !energy.tryConsume(ENERGY_COST)) {
            if (player != null) {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.6f);
            }
            return false;
        }
        return true;
    }

    private void openDomain(Player player) {
        domainCenter = player.getLocation().clone();
        domainTicks = 0;
        closing = false;
        //开场冲击波先于巨剑出现，让领域展开有"砸下来"的层次感
        HeronFateVfx.openingBurst(player.getWorld(), domainCenter);
        //立刻画出第 0 帧（正三角形底面 + 中心立体图 + 边界），后续每 4 刻由 VFX 层自己刷新
        HeronFateVfx.domainEdge(player.getWorld(), domainCenter, 0);
        HeronFateVfx.domainFloor(player.getWorld(), domainCenter, 0);
        HeronFateVfx.domainCore(player.getWorld(), domainCenter, 0);
        spawnSwords(player);
        if (voice != null) { voice.sayMoment(player, HeronFloatingTextComponent.MOMENT_DOMAIN); }
        player.getWorld().playSound(player.getLocation(), DISCS[java.util.concurrent.ThreadLocalRandom.current().nextInt(DISCS.length)],
                1.0f, 1.0f);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1f, 0.7f);
    }

    private void dash(Player player) {
        Vector dir = player.getEyeLocation().getDirection().setY(0).normalize();
        Location target = player.getLocation().clone();
        RayTraceResult hit = player.getWorld().rayTraceBlocks(player.getEyeLocation(), dir, DASH_DISTANCE,
                org.bukkit.FluidCollisionMode.NEVER, true);
        double distance = hit == null ? DASH_DISTANCE
                : Math.max(0d, player.getEyeLocation().toVector().distance(hit.getHitPosition()) - 1d);
        target.add(dir.clone().multiply(distance));
        player.teleport(target);
        player.setFallDistance(0f);
        buff.applyPotionEffect(PotionEffectType.RESISTANCE, 20, 3, true, false);
        applyAbsorption(player);
        sante.increase(8);
        if (trauma != null) {
            trauma.requestAddStackCount(2);
        }
        for (int i = 0; i < 20; i++) {
            Location at = player.getLocation().add(0d, 0.4d + i * 0.08d, 0d)
                    .add(dir.clone().multiply(-i * 0.25d));
            player.getWorld().spawnParticle(Particle.DUST, at, 1, 0.1d, 0.1d, 0.1d, 0d,
                    new Particle.DustOptions(Color.fromRGB(120, 200, 255), 1.1f));
        }
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.4f);
    }

    /**
     * **4 秒的 10 点伤害吸收**（需求："每次使用获得 4S 的 10 点伤害吸收，和技能介绍一致"）。
     *
     * <p>为什么不用原版 {@code ABSORPTION} 效果：那一档是 4 点一跳（0 级 4 / 1 级 8 / 2 级 12），
     * 拼不出正好 10 点。所以走 {@code setAbsorptionAmount(10)} + 自己计时到期清零 ——
     * 数值精确 10，时长精确 {@value #ABSORPTION_TICKS} 刻，重复施放只是刷新计时（不叠加）。
     */
    private void applyAbsorption(Player player) {
        player.setAbsorptionAmount(ABSORPTION_AMOUNT);
        absorptionUntilTick = org.bukkit.Bukkit.getCurrentTick() + ABSORPTION_TICKS;
    }

    /**
     * 吸收到期收尾：只清"我们自己给的那一层" —— 若此刻吸收量 > 10（别的来源给的更多），
     * 说明玩家身上叠了更大的护盾，不动它，避免把别人的效果一起抹掉。
     */
    private void tickAbsorption() {
        if (absorptionUntilTick <= 0 || org.bukkit.Bukkit.getCurrentTick() < absorptionUntilTick) {
            return;
        }
        absorptionUntilTick = 0;
        Player player = svc().self().player();
        if (player != null && player.getAbsorptionAmount() <= ABSORPTION_AMOUNT) {
            player.setAbsorptionAmount(0d);
        }
    }

    @Override
    public void update() {
        if (dashCooldown > 0) {
            dashCooldown--;
        }
        //★ 4 秒吸收的到期必须**先于**"领域还在不在"的判据：领域结束/玩家死亡时
        //  领域分支会直接 return，吸收就永远没人收了。
        tickAbsorption();
        if (domainCenter == null) {
            return;
        }
        //★ 收场必须能自己推进，且**排在所有"玩家还活着吗"的判据之前**：
        //  旧顺序是先判 isDead()→结束领域，结束一进来就把 closing 置 true；
        //  下一刻又因为玩家还死着直接 return ⇒ tickClose 永远不跑 ⇒ 巨剑永留、domainCenter 永不清空，
        //  大招从此只能突进、再也开不出领域。
        if (closing) {
            tickClose();
            return;
        }
        Player player = svc().self().player();
        if (player == null || !player.isOnline() || player.isDead()) {
            //S2：死亡 / 掉线等异常结束也算领域结束 —— 补一次冷却（见 endDomain）
            endDomain();
            return;
        }
        if (++domainTicks >= DOMAIN_TICKS) {
            endDomain();
            return;
        }
        if (player.getWorld() != domainCenter.getWorld()
                || player.getLocation().distanceSquared(domainCenter) > DOMAIN_RADIUS * DOMAIN_RADIUS) {
            endDomain();
            return;
        }
        //三层领域视觉：边界 / 底面 / 中心立体几何图（VFX 层自己按 0.2 秒节拍刷新）
        HeronFateVfx.domainEdge(player.getWorld(), domainCenter, domainTicks);
        HeronFateVfx.domainFloor(player.getWorld(), domainCenter, domainTicks);
        HeronFateVfx.domainCore(player.getWorld(), domainCenter, domainTicks);
        animateSwords(player);
    }

    private void spawnSwords(Player player) {
        removeSwords();
        swordAnim = 0;
        if (domainCenter == null) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            double angle = Math.toRadians(i * 90d);
            Location base = domainCenter.clone().add(
                    Math.cos(angle) * SWORD_RADIUS, SWORD_BASE_Y, Math.sin(angle) * SWORD_RADIUS);
            //★ 朝向必须与"施法那一刻看哪"无关：清掉从 domainCenter 继承来的 yaw/pitch
            //  （teleport 会把落点朝向写回实体 ⇒ 不清的话剑面会跟着施法者朝向转）
            base.setYaw(0f);
            base.setPitch(0f);
            Location spawnAt = base.clone().add(0d, SWORD_START_Y, 0d);
            ItemDisplay sword = (ItemDisplay) player.getWorld().spawnEntity(
                    spawnAt, org.bukkit.entity.EntityType.ITEM_DISPLAY);
            sword.setItemStack(new ItemStack(Material.DIAMOND_SWORD));
            sword.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            sword.setBillboard(Display.Billboard.FIXED);
            sword.setGravity(false);
            sword.setInvulnerable(true);
            sword.setPersistent(false);
            sword.setSilent(true);
            sword.setViewRange(3f);
            sword.setTeleportDuration(1);
            sword.setInterpolationDuration(2);
            sword.setInterpolationDelay(0);

            //★ Display 的合成顺序是 **right → scale → left**（right 先作用于模型）：
            //  ⇒ "竖直（剑尖朝下）"必须放 **rightRotation**、"朝向（绕世界 Y）"放 leftRotation。
            //    旧写法把两者放反了 ⇒ 先 yaw 再拉斜 ⇒ 只要有 yaw 剑就是斜的（2026-11-15 修）。
            //  竖直：FIXED 模型原生 +45°（剑尖右上），再 -135° ⇒ 45-135 = -90°（正下方）。
            //  朝向：让"模型正面(+Z)"指向领域中心。剑在角度 a 处 ⇒ 中心方向 = (-cos a, 0, -sin a)
            //        ⇒ yaw = atan2(-cos a, -sin a) = -a - 90°。
            float yaw = (float) (-Math.toDegrees(angle) - 90d);
            sword.setTransformation(new Transformation(
                    new Vector3f(),
                    new Quaternionf(new AxisAngle4f((float) Math.toRadians(yaw), 0f, 1f, 0f)),
                    new Vector3f(SWORD_SCALE),
                    new Quaternionf(new AxisAngle4f((float) Math.toRadians(-135d), 0f, 0f, 1f))));
            swords.add(sword);
            swordBases.add(base);
        }
    }

    /**
     * 巨剑入场动画：**从高空直接砸下 → 落地冲击 → 此后完全静止**。
     *
     * <p>落地后不再改位置、不再改朝向、不再绕圈；每 4 刻只在剑底座补一圈微光，
     * 让四把剑在领域存续期间保持"钉死在边缘"的压迫感。
     */
    private void animateSwords(Player player) {
        if (swords.isEmpty() || domainCenter == null) {
            return;
        }
        swordAnim++;
        if (swordAnim <= SWORD_SLAM_TICKS) {
            double t = swordAnim / (double) SWORD_SLAM_TICKS;
            double eased = t * t; // 加速砸落
            double y = SWORD_START_Y - (SWORD_START_Y - SWORD_BASE_Y) * eased;
            for (int i = 0; i < swords.size(); i++) {
                ItemDisplay sword = swords.get(i);
                if (sword == null || !sword.isValid() || i >= swordBases.size()) {
                    continue;
                }
                sword.teleport(swordBases.get(i).clone().add(0d, y, 0d));
            }
            if (swordAnim == SWORD_SLAM_TICKS) {
                World world = player.getWorld();
                for (Location base : swordBases) {
                    HeronFateVfx.swordImpact(world, base);
                }
                world.playSound(player.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.85f, 0.62f);
                world.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.7f, 0.65f);
            }
            return;
        }
        //落地后：模型绝对不动，只做底座微光
        if ((swordAnim - SWORD_SLAM_TICKS) % 8 == 0) {
            World world = player.getWorld();
            for (Location base : swordBases) {
                HeronFateVfx.swordGlow(world, base);
            }
        }
    }

    /**
     * 领域结束（S2）：四把巨剑在 {@value #SWORD_SINK_TICKS} 刻内**持续下沉 5 格**，随后移除并进入冷却。
     * <p>正常到期 / 离开范围 / 死亡 / 掉线都走这里 —— 冷却只在未起 CD 时补一次，
     * 因此「死亡或掉线白嫖 25 秒」与「重复起 CD」两种错误都被堵住。
     */
    private void endDomain() {
        if (closing) {
            return;
        }
        closing = true;
        closeTicks = 0;
        if (!isCoolingDown()) {
            startCooldown(COOLDOWN_AFTER_DOMAIN);
        }
        if (domainCenter != null) {
            HeronFateVfx.closingBurst(domainCenter.getWorld(), domainCenter);
        }
    }

    private void tickClose() {
        closeTicks++;
        //领域结束后：四把巨剑逐刻下沉，沉入地面后消失
        for (ItemDisplay sword : swords) {
            if (sword != null && sword.isValid()) {
                sword.teleport(sword.getLocation().subtract(0d, SWORD_SINK_STEP, 0d));
            }
        }
        if (closeTicks >= SWORD_SINK_TICKS) {
            removeSwords();
            domainCenter = null;
            closing = false;
        }
    }

    private void removeSwords() {
        for (ItemDisplay sword : swords) {
            if (sword != null && sword.isValid()) {
                sword.remove();
            }
        }
        swords.clear();
        swordBases.clear();
    }

    /** 目标是否站在领域内（主武器 +1 真伤判定）。 */
    public boolean isInDomain(Player target) {
        return domainCenter != null && target != null
                && target.getWorld() == domainCenter.getWorld()
                && target.getLocation().distanceSquared(domainCenter) <= DOMAIN_RADIUS * DOMAIN_RADIUS;
    }

    // ───────── 「湛蓝之袭」显示口径（领域内 / 突进冷却中） ─────────

    /** 是否处于「湛蓝之袭」形态：领域展开中（含消退期）或突进冷却尚未结束。 */
    private boolean azureRaidForm() {
        return domainCenter != null || dashCooldown > 0;
    }

    @Override
    protected Component rawDisplayName() {
        return azureRaidForm() ? Component.text("湛蓝之袭") : super.rawDisplayName();
    }

    @Override
    protected NamedTextColor cooldownColor() {
        return azureRaidForm() ? NamedTextColor.GOLD : super.cooldownColor();
    }

    /** 该形态下就绪名也是橙色加粗（默认是阵营绿）。 */
    @Override
    protected Component readyName(Component rawName) {
        if (azureRaidForm()) {
            return rawName.color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD);
        }
        return super.readyName(rawName);
    }

    /**
     * 「放行」只回答**闸门**（眩晕 / 沉默），**不含能量**。
     * <p>★ 这是全仓技能的统一口径（先例 `SayakaGrenadeSkill` / `TekTruthThrustSkill`）：
     * 能量维度由框架的 {@code IconState.of(ready, canUse, currentEnergy, getEnergyCost())}
     * 单独判 —— 顺序是「冷却 → 禁用 → **能量不足** → 就绪」。
     * <p>旧写法把 `energy.current() >= ENERGY_COST` 也塞进本方法 ⇒ 能量不足时会先命中
     * `!canUse` 那一档，图标变成**红色屏障 DISABLED**（"被眩晕"的样子），
     * 与其它角色的**结构空位 ENERGY LACK**不一致。改回只判闸门即可。
     */
    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        //与其它技能同形：取不到组件时回"恰好够"，避免误显示能量不足
        return energy != null ? energy.current() : getEnergyCost();
    }
}
