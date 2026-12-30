package com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekItems;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekSounds;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.passive.SeekGoldSlashPassive;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * 「寻我」技能之三：**存在与消亡**。
 *
 * <h2>需求逐条</h2>
 * <ol>
 *   <li><b>消耗一半当前的特殊值</b>（用户裁定：<b>无门槛</b>——消耗 = 当前值的一半、
 *       向下取整，当前为 0 时消耗 0，照样放得出）；</li>
 *   <li><b>引导 0.3 秒，期间缓慢 IV</b>，结束后刷新一、二技能并触发金色斩击；</li>
 *   <li>每次攻击命中敌人，剩余冷却减少 1 秒。同一击的多个目标和伤害类型合并计算。</li>
 *   <li>冷却 <b>24 秒</b>（引导结束那刻起算 = 完全结束口径）；</li>
 *   <li>★ <b>特效编排</b>（2026-11-24 需求原文 + 增补）：释放起手 ⇒ 释放位置<b>左右 3 格</b>
 *       各立 <b>3 层大中小正三角</b> + 三角中间一柄<b>剑尖指向释放位置的金剑实体</b>
 *       （{@code ItemDisplay}，非持久化）；引导 6 刻期间<b>错位旋转</b>（左正右逆、层间相位错开）；
 *       引导结束 ⇒ 三角与金剑<b>快速收束</b>（4 刻压向中心）⇒ <b>爆裂</b>（金剑收回、碎三角飞出）
 *       ⇒ 角色位置 <b>0.2 秒一闪的快速上升平面三角，持续 1 秒</b>（共 5 闪）。</li>
 * </ol>
 *
 * <h2>口径申报</h2>
 * <ol>
 *   <li>「消耗一半」的取整：<b>向下取整</b>（{@code current / 2}；少扣不占便宜方向）；</li>
 *   <li>引导被打断（死亡 / 掉线 / 切换世界 / 沉默或眩晕）⇒ 清理收工、<b>不起冷却</b>、已扣的特殊值不返还
 *       （照「神罚」的 abort 口径）；</li>
 *   <li>本技能也算一次「技能释放」⇒ 给被动充一手「金色斩击」
 *       （引导结束那刻给——引导中被打断则不给）。</li>
 * </ol>
 */
public class SeekExistAndVanishSkill extends Skill {

    /** **本组件的登记 id**。 */
    public static final String ID = "seek_skill_existAndVanish";

    // ───────── 数值口径 ─────────

    /** 引导时长（刻）：0.3 秒 = 6 刻。 */
    public static final int CHANNEL_TICKS = 6;

    /** Bukkit 增幅从 0 开始，缓慢 IV 对应 3。 */
    public static final int CHANNEL_SLOWNESS_AMPLIFIER = 3;
    public static final int HIT_REFUND_TICKS = 20;

    /** 冷却（刻）：24 秒。 */
    public static final int COOLDOWN_TICKS = 480;

    // ───────── 特效编排（2026-11-24 需求原文 + 我的增补）─────────

    /** 法阵侧翼距离（格）：释放位置左右 3 格。 */
    public static final double SIGIL_RADIUS = 3.0d;

    /** 收束时长（刻）：三角与金剑快速压向释放位置。 */
    public static final int CONVERGE_TICKS = 4;

    /** 闪升时长（刻）：1 秒。 */
    public static final int FLASH_TICKS = 20;

    /** 闪升节奏（刻）：0.2 秒一闪。 */
    public static final int FLASH_INTERVAL_TICKS = 4;

    /** 金剑悬浮高度（格，从脚底起算）。 */
    private static final double SWORD_HOVER_Y = 1.2d;

    /** 从展示实体中心到剑尖的距离，既用于剑尖提亮也用于收束落点。 */
    private static final double TIP_OFFSET = 0.55d;

    /** 金剑展示缩放（让实体在 3 格外也一眼可见）。 */
    private static final float SWORD_SCALE = 1.4f;

    // ───────── 协作组件 ─────────

    private SanTEComponent sante;
    private BuffComponent buff;
    private SeekDeathAndLifeSkill deathAndLife;
    private SeekReasonAndRightSkill reasonAndRight;
    private SeekGoldSlashPassive gold;

    // ───────── 运行期状态 ─────────

    /** 引导是否正在进行。 */
    private boolean channelling;

    /** 引导、刷新和收束共用角色逐刻更新，避免多个定时任务在第六刻争抢顺序。 */
    private int castTick;

    // ───────── 编舞状态（2026-11-24）─────────

    /** 法阵中心（施放位置快照；引导与收束期间不跟人走）。 */
    private Location sigilCenter;

    /** 左右基准方向（垂直于面向的水平单位向量）。 */
    private Vector sigilSideBase;

    /** 两柄金剑实体（施放时召唤、爆裂帧收回；非持久化 ⇒ 服务器重启也不残留）。 */
    private final List<ItemDisplay> swords = new ArrayList<>(2);

    public SeekExistAndVanishSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 本组件的**描述符**（栏位由装配点 {@code setSlot} 指定）。 */
    public static final class Specification extends Skill.Specification<SeekExistAndVanishSkill> {

        public Specification() {
            super(Component.text("存在与消亡"),
                    List.of(SeekItems.line("消耗当前特殊值的一半，引导 0.3 秒"),
                            SeekItems.note("引导期间获得缓慢 IV"),
                            SeekItems.line("立即刷新「死与生」与「理与义」"),
                            SeekItems.line("下一剑获得金色斩击"),
                            SeekItems.note("冷却 24 秒，每次命中减 1 秒，同一击只计一次")),
                    COOLDOWN_TICKS,
                    0,
                    Material.ECHO_SHARD);
            requires(SanTEComponent.class).requires(BuffComponent.class)
                    .requires(SeekDeathAndLifeSkill.class).requires(SeekReasonAndRightSkill.class)
                    .requires(SeekGoldSlashPassive.class);
        }

        @Override
        public SeekExistAndVanishSkill create(String id, ComponentServicesPort services) {
            return new SeekExistAndVanishSkill(id, services, this);
        }
    }

    // ───────── 生命周期 ─────────

    @Override
    public void start() {
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        deathAndLife = svc().components().get(SeekDeathAndLifeSkill.class);
        reasonAndRight = svc().components().get(SeekReasonAndRightSkill.class);
        gold = svc().components().get(SeekGoldSlashPassive.class);
        resetState();
    }

    @Override
    public void stop() {
        resetState();
        sante = null;
        buff = null;
        deathAndLife = null;
        reasonAndRight = null;
        gold = null;
    }

    /** 施放被打断、重置或结束时统一清理。 */
    private void resetState() {
        removeSwords();
        sigilCenter = null;
        sigilSideBase = null;
        castTick = 0;
        channelling = false;
    }

    // ───────── 施放 ─────────

    /** 从每次攻击的结算处调用一次，避免逐伤害包、逐目标重复减冷却。 */
    public static void onAttackHit(ComponentServicesPort services) {
        SeekExistAndVanishSkill skill = services.components().get(SeekExistAndVanishSkill.class);
        if (skill != null && skill.isCoolingDown()) {
            skill.refundCooldownTicks(HIT_REFUND_TICKS);
            skill.repaint();
        }
    }

    /** 扣费后立即开始引导。缓慢自然到期，避免清掉其他技能的减速。 */
    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || !canUse() || isCoolingDown()) {
            return;
        }
        // 消耗在引导开始时结算。外部刷新允许提前重放，先收起上一轮尚未结束的演出。
        if (sante == null || !sante.tryConsume(costOf(sante.current()))) {
            return;
        }
        resetState();
        channelling = true;
        castTick = Bukkit.getCurrentTick();
        buff.applyPotionEffect(PotionEffectType.SLOWNESS, CHANNEL_TICKS, CHANNEL_SLOWNESS_AMPLIFIER);

        // 只按水平朝向确定两翼。展示实体不继承玩家的俯仰和偏航，避免叠加旋转。
        sigilCenter = owner.getLocation();
        sigilCenter.setPitch(0f);
        Vector facing = sigilCenter.getDirection();
        sigilCenter.setYaw(0f);
        sigilSideBase = new Vector(-facing.getZ(), 0d, facing.getX());
        SeekSounds.channelStart(sigilCenter);
        for (int side = -1; side <= 1; side += 2) {
            Vector aim = sigilSideBase.clone().multiply(-side);
            swords.add(spawnGoldenSword(owner.getWorld(), swordPosition(side, SIGIL_RADIUS), aim));
        }
        drawSigils(SIGIL_RADIUS, 0d);
        repaint();
    }

    /** 第六刻立即解锁两个技能，双剑收束和闪升均不延长操作等待时间。 */
    @Override
    public void update() {
        if (sigilCenter == null) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getWorld() != sigilCenter.getWorld()
                || (channelling && !isChannelling())) {
            resetState();
            repaint();
            return;
        }
        int elapsed = Bukkit.getCurrentTick() - castTick;
        if (elapsed <= 0) {
            return;     // 施放当刻已画首帧
        }
        if (elapsed < CHANNEL_TICKS) {
            // 两翼镜像蓄势，转速逐步提升；剑尖的白光与阵列同步。
            double progress = elapsed / (double) CHANNEL_TICKS;
            drawSigils(SIGIL_RADIUS, elapsed * (0.24d + 0.16d * progress));
            for (int side = -1; side <= 1; side += 2) {
                SeekVfx.warmWhite(owner.getWorld(), swordPosition(side, SIGIL_RADIUS - TIP_OFFSET),
                        (float) (0.52d + 0.36d * progress));
            }
            return;
        }
        if (channelling) {
            finish(owner);
        }
        int phase = elapsed - CHANNEL_TICKS;
        if (phase < CONVERGE_TICKS) {
            // 每刻向客户端送下一帧剑位。收束加速，最后两剑剑尖在阵心接触。
            double t = (phase + 1d) / CONVERGE_TICKS;
            double radius = SIGIL_RADIUS - (SIGIL_RADIUS - TIP_OFFSET) * t * t;
            drawSigils(radius, CHANNEL_TICKS * 0.40d + phase * (0.56d + 0.16d * t));
            for (int i = 0; i < swords.size(); i++) {
                ItemDisplay sword = swords.get(i);
                if (sword.isValid()) {
                    sword.teleport(swordPosition(i == 0 ? -1 : 1, radius));
                }
            }
            return;
        }
        int flashTick = phase - CONVERGE_TICKS;
        if (!swords.isEmpty()) {
            removeSwords();
            SeekVfx.sigilDetonate(owner.getWorld(), sigilCenter);
            SeekSounds.refreshBurst(sigilCenter);
        }
        if (flashTick > 0 && flashTick % FLASH_INTERVAL_TICKS == 0 && flashTick <= FLASH_TICKS) {
            SeekVfx.flashRiseTriangles(owner.getWorld(), owner.getLocation().add(0d, 0.1d, 0d), flashTick);
        }
        if (flashTick >= FLASH_TICKS) {
            resetState();
        }
    }

    private void finish(Player owner) {
        channelling = false;
        startCooldown(COOLDOWN_TICKS);
        if (deathAndLife != null) {
            deathAndLife.refresh();
        }
        if (reasonAndRight != null) {
            reasonAndRight.stopCooldown();
        }
        if (gold != null) {
            gold.onSkillCast(owner);
        }
        SeekSounds.channelRelease(owner.getLocation());
        repaint();
    }

    private Location swordPosition(int side, double radius) {
        return sigilCenter.clone().add(sigilSideBase.getX() * side * radius, SWORD_HOVER_Y,
                sigilSideBase.getZ() * side * radius);
    }

    private void drawSigils(double radius, double angle) {
        double base = Math.atan2(sigilSideBase.getZ(), sigilSideBase.getX());
        for (int side = -1; side <= 1; side += 2) {
            SeekVfx.sigilTriangleSet(sigilCenter.getWorld(), sigilCenter, sigilSideBase,
                    side, radius, base - side * angle);
        }
    }

    /** 收回全部金剑实体（幂等）。 */
    private void removeSwords() {
        for (ItemDisplay sword : swords) {
            if (sword != null && sword.isValid()) {
                sword.remove();
            }
        }
        swords.clear();
    }

    /**
     * **召唤一柄金剑实体**（{@link ItemDisplay}，非持久化 ⇒ 任何收尾路径没走到也不会残留），
     * 剑尖指向 {@code aim}（朝释放位置）。
     *
     * <p>沿用 ResistSwordSwing 的 FIXED 剑模型朝向：先绕 Z 转 −45°，让剑尖指向局部 +X，
     * 再绕 Y 转到朝向阵心的方向。
     */
    private static ItemDisplay spawnGoldenSword(World world, Location at, Vector aim) {
        float yaw = (float) Math.atan2(-aim.getZ(), aim.getX());
        Quaternionf orientation = new Quaternionf()
                .rotationY(yaw).rotateZ((float) (-Math.PI / 4d));
        return world.spawn(at, ItemDisplay.class, display -> {
            display.setItemStack(new ItemStack(Material.GOLDEN_SWORD));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setBillboard(Display.Billboard.FIXED);
            display.setGravity(false);
            display.setSilent(true);
            display.setTeleportDuration(1);
            display.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    orientation,
                    new Vector3f(SWORD_SCALE, SWORD_SCALE, SWORD_SCALE),
                    new Quaternionf()));
            display.setInvulnerable(true);
            display.setPersistent(false);
            display.setBrightness(new Display.Brightness(15, 15));
        });
    }

    // ───────── 纯函数（离线可测）─────────

    /**
     * **消耗量**（纯函数）：当前特殊值的一半、<b>向下取整</b>（0 ⇒ 0；用户裁定无门槛）。
     */
    public static int costOf(int currentSanTE) {
        return Math.max(0, currentSanTE) / 2;
    }

    // ───────── 闸门 / 外观 ─────────

    /** 闸门：沉默 / 眩晕不放行；<b>引导中不放行</b>（S10 真闸门）。 */
    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill() && !channelling;
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();     //不耗能（声明 0；本技能的真实代价是特殊值，非能量）
    }

    @Override
    public ItemStack buildItem() {
        return SeekItems.skill(super.buildItem(), "引导  ·  刷新", isChannelling());
    }

    /** 引导那 0.3 秒显示青「引导中」。 */
    @Override
    public boolean isChannelling() {
        return channelling && buff != null && buff.canCastSkill();
    }

    // ───────── 内部 ─────────

    /** 请求热键栏重绘。 */
    private void repaint() {
        com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent render =
                svc().components().get(com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent.class);
        if (render != null) {
            render.requestRepaint();
        }
    }
}
