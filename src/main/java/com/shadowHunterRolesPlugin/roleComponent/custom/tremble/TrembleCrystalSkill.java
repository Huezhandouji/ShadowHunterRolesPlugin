package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackModifiers;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 「震颤」技能之三：**强结晶**（紫水晶簇图标）。
 *
 * <h2>行为（需求逐条）</h2>
 * <ol>
 *   <li>左键 / 右键 / Q：引导 {@value #CHANNEL_TICKS} 刻（2 秒），引导期间从自身向外扩散粒子场；</li>
 *   <li>随后在自身周围展开 r={@value #RADIUS} 影尘粒子场，持续 {@value #FIELD_TICKS} 刻（20 秒）；</li>
 *   <li>场内的友军（**自己也算**）：受到伤害最终倍率 −15%（护甲增幅，
 *       {@link AttackModifiers.Type#INCOMING_FINAL_RATIO} 且 {@code kind = null} ＝所有 HP 伤害类型），
 *       每 {@value #REFRESH_INTERVAL_TICKS} 刻刷新约 {@value #ARMOR_DURATION_TICKS} 刻；
 *       每秒回复 {@value #SANTE_REGEN_PER_SECOND} 点特殊值；</li>
 *   <li>自身：缓慢 2（持续 20 秒，刷新）；主武器震颤伤害额外 +1 与地震距离减半分别由
 *       {@code TrembleStateComponent#trembleBonusRatio()} / {@code #quakeDistance()} 自动读取，
 *       本组件只需在激活时 {@code state.activateCrystal(200)}；</li>
 *   <li>激活时**仅一次**减少一、二技能 CD 5 秒（{@code consumeCrystalCooldownRefund()} + 两个技能
 *       的 {@code refundCooldownTicks(100)}，用 {@code findComponent} 防 null）；</li>
 *   <li>结束：{@code state.endCrystal()}，然后才 {@code startCooldown(60 秒)}。</li>
 * </ol>
 *
 * <h2>口径申报</h2>
 * <ul>
 *   <li><b>不占技能锁</b>：需求只要求哭嚎 / 猛冲锁技能与主武器；强结晶引导与场维持期间
 *       玩家仍可用其它组件 ⇒ 本技能**不调用** {@code state.lockFor}，只用自己的 {@code phase}
 *       挡重复施放（冷却要等技能结束才起，没有第二道闸门）；</li>
 *   <li><b>场跟随施法者</b>：需求原文"在自身周围形成 r=15 场"，因此每次刷新都以施法者
 *       当前坐标取半径（施法者自身带缓慢 2，移动有限）；</li>
 *   <li><b>护甲增幅用 {@code kind = null}</b>：表示对所有 HP 伤害类型生效（含特殊值以外的
 *       物理 / 爆炸 / 弹射物 / 真实通道；{@link AttackModifiers} 的 {@code null} 语义即"所有类型"）；</li>
 *   <li><b>一次退 CD 只一次</b>：{@code consumeCrystalCooldownRefund()} 由共享状态保证；</li>
 *   <li><b>中途死亡 / 掉线</b>：引导阶段 ⇒ 直接收工不给冷却；场已展开 ⇒ 结束场并给冷却
 *       （技能确实已经生效过）。</li>
 * </ul>
 */
public class TrembleCrystalSkill extends Skill {

    /** 本组件的登记 id（装配点 {@code RoleLoader} 读它）。 */
    public static final String ID = "tremble_crystal";

    /** 冷却（刻）—— 需求 60 秒，**技能结束后**才起算。 */
    public static final int COOLDOWN_TICKS = 1200;

    /** 引导时长（刻）—— 需求 2 秒。 */
    public static final int CHANNEL_TICKS = 40;

    /** 影尘场持续时间（刻）—— 需求 20 秒。 */
    public static final int FIELD_TICKS = 400;

    /** 场半径（需求 r=15）。 */
    public static final double RADIUS = 15.0d;

    /** 友军护甲增幅刷新间隔（需求每 20 刻刷新约 30 刻）。 */
    public static final int REFRESH_INTERVAL_TICKS = 20;

    /** 友军护甲增幅的持续时长（需求约 30 刻）。 */
    public static final int ARMOR_DURATION_TICKS = 30;

    /** 友军护甲增幅 = 受击方最终倍率 −15%（负号 = 少受伤害）。 */
    public static final double ARMOR_RATIO = -0.15d;

    /** 友军每秒回复的特殊值（需求 2 点）。 */
    public static final int SANTE_REGEN_PER_SECOND = 2;

    /** 自身缓慢等级（需求缓慢 2 ⇒ amplifier 1）。 */
    public static final int SELF_SLOWNESS_AMPLIFIER = 1;

    /** 场粒子刷新间隔（需求每 10 刻）。 */
    public static final int FIELD_PARTICLE_INTERVAL_TICKS = 10;

    /** 引导粒子扩散间隔（需求每秒 / 每 5 刻增大半径的环）。 */
    public static final int CHANNEL_PARTICLE_INTERVAL_TICKS = 5;

    /** 激活时给哭嚎 / 猛冲各退的冷却刻数（需求 5 秒）。 */
    public static final int COOLDOWN_REFUND_TICKS = 100;

    /** 友军护甲增幅的来源键（固定 ⇒ 刷新不叠层）。 */
    public static final String SOURCE_KEY_ARMOR = "tremble_crystal_armor";

    private static final int PHASE_IDLE = 0;
    private static final int PHASE_CHANNEL = 1;
    private static final int PHASE_FIELD = 2;

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private FactionComponent faction;
    private TrembleStateComponent state;
    private BuffComponent buff;

    /** 0 空闲 / 1 引导 / 2 场展开。 */
    private int phase;

    /** 同一 tick 的去重（可放置物品右键会补发一个 LEFT_CLICK ⇒ 一次输入只认一次）。 */
    private int lastTriggerTick = Integer.MIN_VALUE;

    /** 引导已过刻数。 */
    private int channelTicks;

    /** 场已展开刻数。 */
    private int fieldTicks;

    public TrembleCrystalSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 技能描述符（无参构造，栏位由装配点 {@code setSlot(3)} 指定）。 */
    public static final class Specification extends Skill.Specification<TrembleCrystalSkill> {

        public Specification() {
            super(Component.text("强结晶"),
                    List.of(
                            Component.text("引导 2 秒，在自身周围展开 15 格影尘场，持续 20 秒"),
                            Component.text("场内的友军（含自己）：受到伤害最终倍率 −15%（护甲增幅）"),
                            Component.text("场内友军每秒回复 2 点特殊值"),
                            Component.text("自身：缓慢 2；主武器震颤伤害 +1；地震触发距离减半"),
                            Component.text("激活时一次性使哭嚎 / 猛冲的冷却各减少 5 秒"),
                            Component.text("冷却 60 秒（技能结束后开始）")
                    ),
                    COOLDOWN_TICKS,
                    0,
                    Material.AMETHYST_CLUSTER);
            requires(VitalsComponent.class)
                    .requires(SanTEComponent.class)
                    .requires(FactionComponent.class)
                    .requires(TrembleStateComponent.class);
        }

        @Override
        public TrembleCrystalSkill create(String id, ComponentServicesPort services) {
            return new TrembleCrystalSkill(id, services, this);
        }
    }

    // ───────── 生命周期 ─────────

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        faction = svc().components().get(FactionComponent.class);
        state = svc().components().get(TrembleStateComponent.class);
        // 需求未把 buff 列为必需依赖 ⇒ 用 findComponent 防 null（只用于给自己刷缓慢）
        buff = findComponent(BuffComponent.class);
    }

    @Override
    public void stop() {
        if (state != null && state.isCrystalActive()) {
            state.endCrystal();
        }
        clearSelfSlowness();
        phase = PHASE_IDLE;
        channelTicks = 0;
        fieldTicks = 0;
        vitals = null;
        sante = null;
        faction = null;
        state = null;
        buff = null;
    }

    /** 现在允许施放吗？引导 / 场展开中由 {@code phase} 挡；技能锁由共享状态给。 */
    @Override
    protected boolean canUse() {
        if (phase != PHASE_IDLE) {
            return false;
        }
        if (state != null && state.isLocked()) {
            return false;
        }
        return buff == null || buff.canCastSkill();
    }

    /** 引导那 2 秒显示青「引导中」。 */
    @Override
    public boolean isChannelling() {
        return phase == PHASE_CHANNEL && (buff == null || buff.canCastSkill());
    }

    /** 影尘场那 20 秒显示金「使用中 + 倒计时」。 */
    @Override
    public boolean isActivePhase() {
        return phase == PHASE_FIELD && (buff == null || buff.canCastSkill());
    }

    @Override
    public int activeRemainingTicks() {
        return Math.max(0, FIELD_TICKS - fieldTicks);
    }

    /** 本技能 0 耗能。 */
    @Override
    protected int currentEnergy() {
        return 0;
    }

    // ───────── 施放 ─────────

    @Override
    public void onCast(CastSignal signal) {
        if (signal == null) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || state == null || !canUse() || isCoolingDown()) {
            return;
        }
        int triggerTick = Bukkit.getCurrentTick();
        if (lastTriggerTick != Integer.MIN_VALUE && triggerTick - lastTriggerTick <= 1) {
            return;     // 同一次右键可能补发 LEFT_CLICK ⇒ 同一 tick 只认一次
        }
        lastTriggerTick = triggerTick;
        phase = PHASE_CHANNEL;
        channelTicks = 0;
        fieldTicks = 0;
        World world = owner.getWorld();
        if (world != null) {
            world.playSound(owner.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1.1f, 0.7f);
            world.playSound(owner.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.0f, 0.8f);
            spawnChannelWave(world, owner.getLocation(), Bukkit.getCurrentTick(), 0d);
        }
    }

    // ───────── 每刻 ─────────

    @Override
    public void update() {
        if (phase == PHASE_IDLE) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            if (phase == PHASE_FIELD) {
                endField(owner);
            } else {
                phase = PHASE_IDLE;
                channelTicks = 0;
                fieldTicks = 0;
            }
            return;
        }
        if (phase == PHASE_CHANNEL) {
            tickChannel(owner);
        } else {
            tickField(owner);
        }
    }

    /** 引导 2 秒：双螺旋尘柱随进度长高 + 扩散环从脚下外推。 */
    private void tickChannel(Player owner) {
        channelTicks++;
        World world = owner.getWorld();
        if (world != null && channelTicks % CHANNEL_PARTICLE_INTERVAL_TICKS == 0) {
            double progress = Math.min(1d, channelTicks / (double) CHANNEL_TICKS);
            spawnChannelWave(world, owner.getLocation(), Bukkit.getCurrentTick(), progress);
            world.playSound(owner.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.45f,
                    0.8f + (float) progress * 0.8f);
        }
        if (channelTicks >= CHANNEL_TICKS) {
            activate(owner);
        }
    }

    /**
     * 引导完成 = 场展开：激活共享状态（震颤 +1 / 地震减半由它自动提供）、退一次一二技能 CD、
     * 给自身缓慢 2，并放出影尘场。
     */
    private void activate(Player owner) {
        phase = PHASE_FIELD;
        fieldTicks = 0;
        // 共享状态：震颤额外 +1、地震距离减半都由 state 自动读，本组件只负责激活
        state.activateCrystal(FIELD_TICKS);
        refundSiblingCooldowns();
        applySelfSlowness(owner);
        // 场展开第一刻只给护甲增幅（+2 特殊值回复只按每秒节拍发，避免多发一次）
        refreshFriends(owner, false);
        World world = owner.getWorld();
        if (world != null) {
            world.playSound(owner.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.2f, 0.7f);
            world.playSound(owner.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f, 0.7f);
            world.playSound(owner.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 1.4f);
            // 展开瞬间：向心塌缩 + 晶紫爆发 + 螺旋柱 kick
            TrembleVfx.crystalActivate(world, owner.getLocation());
            spawnFieldVfx(world, owner.getLocation(), 0);
        }
    }

    /** 激活时仅一次：哭嚎 / 猛冲各退 5 秒（两技能不 required ⇒ findComponent 防 null）。 */
    private void refundSiblingCooldowns() {
        if (!state.consumeCrystalCooldownRefund()) {
            return;
        }
        TrembleHowlSkill howl = findComponent(TrembleHowlSkill.class);
        if (howl != null) {
            howl.refundCooldownTicks(COOLDOWN_REFUND_TICKS);
        }
        TrembleChargeSkill charge = findComponent(TrembleChargeSkill.class);
        if (charge != null) {
            charge.refundCooldownTicks(COOLDOWN_REFUND_TICKS);
        }
    }

    /** 场展开每刻：每 20 刻刷新友军护甲增幅 + 特殊值回复，每 10 刻刷粒子，到期收工。 */
    private void tickField(Player owner) {
        fieldTicks++;
        if (fieldTicks % REFRESH_INTERVAL_TICKS == 0) {
            applySelfSlowness(owner);
            refreshFriends(owner, true);
        }
        World world = owner.getWorld();
        if (world != null && fieldTicks % FIELD_PARTICLE_INTERVAL_TICKS == 0) {
            spawnFieldVfx(world, owner.getLocation(), fieldTicks);
        }
        if (fieldTicks >= FIELD_TICKS) {
            endField(owner);
        }
    }

    /**
     * 刷新场内友军（含自己）：护甲增幅 −15% 最终承伤（所有伤害类型）；
     * {@code includeSante} 为 true 时再按每秒节拍回复 2 点特殊值。
     */
    private void refreshFriends(Player owner, boolean includeSante) {
        Location center = owner.getLocation();
        if (center.getWorld() == null) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        int until = now + ARMOR_DURATION_TICKS;
        Set<UUID> handled = new HashSet<>();
        for (Player friend : center.getNearbyPlayers(RADIUS)) {
            if (!isOnlineAlive(friend) || owner.equals(friend)) {
                continue;
            }
            if (faction != null && faction.isHostileTo(friend.getUniqueId())) {
                continue;
            }
            grantFriendBuff(friend, until, includeSante);
            handled.add(friend.getUniqueId());
        }
        // 自己也算友军（范围内列表通常也含自己，这里做兜底去重）
        if (!handled.contains(owner.getUniqueId())) {
            grantFriendBuff(owner, until, includeSante);
        }
    }

    /** 给一个友军写护甲增幅（固定 sourceKey ⇒ 刷新覆盖）并按需回复特殊值。 */
    private void grantFriendBuff(Player friend, int until, boolean includeSante) {
        UUID id = friend.getUniqueId();
        AttackModifiers.set(id, SOURCE_KEY_ARMOR, AttackModifiers.Type.INCOMING_FINAL_RATIO,
                null, ARMOR_RATIO, until);
        if (includeSante && sante != null) {
            sante.increaseSanTE(id, SANTE_REGEN_PER_SECOND);
        }
    }

    /** 自身缓慢 2：持续到期刻数（激活时按整段 20 秒给，之后每 20 刻续到同一终点）。 */
    private void applySelfSlowness(Player owner) {
        int remain = Math.max(FIELD_TICKS - fieldTicks, 0) + REFRESH_INTERVAL_TICKS;
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SLOWNESS, remain, SELF_SLOWNESS_AMPLIFIER);
            return;
        }
        owner.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, remain,
                SELF_SLOWNESS_AMPLIFIER, false, true, true));
    }

    /** 结束：收掉结晶共享状态、摘掉自身缓慢、起正式冷却（60 秒）。 */
    private void endField(Player owner) {
        if (state != null) {
            state.endCrystal();
        }
        phase = PHASE_IDLE;
        channelTicks = 0;
        fieldTicks = 0;
        clearSelfSlowness();
        World world = owner == null ? null : owner.getWorld();
        if (world != null) {
            world.playSound(owner.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1.2f, 0.7f);
            world.playSound(owner.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 1.2f);
            // 消散：满场碎屑回落 + 晶紫向心收拢 + 最后一圈环
            TrembleVfx.fieldCollapse(world, owner.getLocation(), RADIUS);
            world.spawnParticle(Particle.EXPLOSION_EMITTER, owner.getLocation().clone().add(0d, 1d, 0d), 1);
        }
        // 需求：技能结束后才进 CD
        startCooldown(COOLDOWN_TICKS);
    }

    // ───────── 表现（全部走地脉 TrembleVfx：几何随刻演化，不原地叠粒） ─────────

    /**
     * 引导期：双螺旋尘柱随进度长高 + 从脚下向外推的扩散环。
     *
     * @param progress 0 → 1 的引导进度
     */
    private static void spawnChannelWave(World world, Location center, int tick, double progress) {
        TrembleVfx.crystalChannelWave(world, center, tick, progress);
    }

    /**
     * 场展开期：头顶自转晶格核心 + 满场「角度/半径/高度都是 tick 函数」的浮尘 +
     * 场缘旋转刻度 —— 每一刻每一颗粒子都在新的位置。
     */
    private static void spawnFieldVfx(World world, Location center, int tick) {
        TrembleVfx.fieldMotes(world, center, tick, RADIUS);
        if (tick % 40 == 0) {
            world.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.5f, 0.6f);
        }
    }

    private void clearSelfSlowness() {
        if (buff != null) {
            buff.removePotionEffect(PotionEffectType.SLOWNESS);
        }
    }

    // ───────── 工具 ─────────

    /** 在线且活着（创造 / 旁观者不参与增益）。 */
    private static boolean isOnlineAlive(Player player) {
        return player != null
                && player.isOnline()
                && !player.isDead()
                && player.getHealth() > 0d
                && player.getGameMode() != org.bukkit.GameMode.CREATIVE
                && player.getGameMode() != org.bukkit.GameMode.SPECTATOR;
    }
}
