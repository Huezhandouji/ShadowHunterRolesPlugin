package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower.Kind;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.ChargeState;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * 「艾尔伯特」技能之三：**全功率推进**（末影珍珠）。
 *
 * <h2>需求逐条</h2>
 * <ol>
 *   <li>向指定方向<b>位移 8 格</b>（<b>无视 1 格厚的墙体</b>）；</li>
 *   <li>位移期间获得<b>抗性 4</b>；</li>
 *   <li>在<b>起点</b>留下一个<b>无人机诱饵</b>（不视为无人机点数）：存在 <b>4 秒</b>，
 *       敌人进入半径 {@value AlbertDroneSystem#DECOY_TRIGGER_RADIUS} 格时爆炸，
 *       造成 <b>10 点物理伤害</b>与 <b>2 秒缓慢 III</b> 和 <b>3~10 点特殊值伤害</b>；</li>
 *   <li><b>可储存 2 次</b>，<b>每 8 秒回复一次</b>【每回复一次消耗 6 能量】。</li>
 * </ol>
 *
 * <h2>★ 口径申报一：闸门 = "储存次数" + 0.5 秒释放间隔（两道）</h2>
 * 需求原文只给了"可储存 2 次 / 每 8 秒回复一次"，<b>没有给冷却</b>；但两次储存可以在同一瞬间
 * 连点放出 ⇒ 2026-10-06 按反馈补上 <b>0.5 秒</b>的释放间隔（声明冷却 =
 * {@value #RELEASE_INTERVAL_TICKS} 刻）。
 * <p>两道闸门的分工：
 * <ul>
 *   <li><b>储存次数</b>（{@link #chargeState}）—— 管"总共能放几次"；</li>
 *   <li><b>释放间隔</b>（声明冷却）—— 管"两次之间至少隔多久"。</li>
 * </ul>
 * 二者互不替代：只剩 1 次时也不会因为冷却而白等，满 2 次时也不能"一秒穿两次墙"。
 *
 * <h2>★★ 口径申报二：为什么必须"先跃起 0.5 格"（2026-10-06 修的真实缺陷）</h2>
 * 反馈原话："有概率在平地不能向前位移，应该是其方块宽度检测器的问题"。
 * <p><b>根因不在检测器，在走廊的高度</b>：突进的走廊是沿<b>视线方向</b>采样的，而视线带俯仰
 * ⇒ 只要瞄得<b>略低</b>（最平常的姿势），走廊几格之内就扎进地面，
 * {@link #dashDestination} 的 {@code isStandable} 把后面的采样点全判成"不合格"
 * ⇒ 终点退化成脚下附近 ⇒ <b>看起来就是"平地也突进不动"</b>。
 * <p>两道修法<b>缺一不可</b>：
 * <ol>
 *   <li><b>先向上跃起 {@value #DASH_LIFT} 格</b>（{@link #pinHop}）—— 走廊整体抬高到地面之上；</li>
 *   <li><b>把方向的向下分量夹成 0</b>（{@link #dashDirection}）—— 只抬不夹，瞄得越低头掉得越快，
 *       8 格内照样扎回地里。<b>向上的分量保留</b>（抬头向上突进是本技能的合法用法）。</li>
 * </ol>
 * <p>落地方式 = <b>两段式</b>：释放那一刻先钉住 {@value #HOP_TICKS} 刻的"跃起位"，
 * 之后由 {@link #advanceDash} 向前突进。不做成"同一 tick 连两次 teleport"是因为那样
 * 只有后一次可见 —— 玩家看到的只是"凭空出现在 8 格外"，起跳那一下被完全吃掉。
 *
 * <h2>★ 口径申报三：存储的 UI 全部走标准画法（本类不再写 {@code buildItem()}）</h2>
 * 需求："当次数耗尽时应该进入结构空位状态" —— 这一条现在由基类的**标准画法**天然满足：
 * <ul>
 *   <li>名后先 {@code X/2}（{@link #displayCount()} / {@link #displayMax()}）；</li>
 *   <li>未满仓 ⇒ 名末跟回复 CD（{@link #refillRemainingTicks()}），满仓不显示；</li>
 *   <li>回复中能量不足 ⇒ CD **冻结** + 灰名 + {@code ENERGYLACK}（{@link #refillStalled()}）；</li>
 *   <li>存量 0 且仍在回复 ⇒ 结构空位 + 灰名 + {@code 0/2} + 回复 CD（"次数耗尽"的等价表达）；</li>
 *   <li>被眩晕 / 沉默 ⇒ 红屏障 + {@code DISABLE}（优先级最高）。</li>
 * </ul>
 * ⇒ 原先"用物品堆叠数表示剩余次数 / 后缀写『次数耗尽』"的自绘口径已删除（标准不允许改堆叠数，
 * 且名字只能由基类拼）。
 *
 * <h2>★ 口径申报四："无视 1 格厚墙体"怎么落地</h2>
 * 做法 = <b>沿方向连续采样 {@value #DASH_STEP} 格步长，取最远的"人能站住"的点</b>：
 * <ol>
 *   <li>采样点若是实心（就是那堵墙）⇒ 跳过，但<b>不中断扫描</b>；</li>
 *   <li>穿墙之后的空位若合法 ⇒ 被记成新的候选终点（越远越优先）。</li>
 * </ol>
 * ⇒ 1 格厚的墙自然被"跨越"（墙这一格不合格、墙后那格合格）；
 * 而 <b>8 格厚的实心山体</b>不会有合格点 ⇒ 位移距离退化为 0（原地不动），不会把玩家埋进石头里。
 *
 * <h2>★ 口径申报五：位移自己吃掉摔落伤害</h2>
 * 工程既有铁律：<b>技能接管了玩家位置 ⇒ 必须自己吃掉摔落伤害</b>
 * ⇒ 跃起期与突进后都立即 {@code setFallDistance(0f)}
 * （否则"抬起 0.5 格后下落"与"穿墙后坠地"都会掉血）。
 */
public class AlbertThrustSkill extends Skill {

    /** 本组件的登记 id。 */
    public static final String ID = "albert_skill_thrust";

    /**
     * 两次释放之间的间隔（刻）= 0.5 秒。
     *
     * <p>声明为<b>公开</b>常量而不是私有：它是"两道闸门"里的一道，属于本技能对外的行为契约
     * （单测与文档都引用它），藏起来只会让"改了一处忘了另一处"重现。
     */
    public static final int RELEASE_INTERVAL_TICKS = 10;

    /** 能量消耗 = 0（耗能发生在"回复一次储存"那一步，需求原话"每回复一次消耗6能量"）。 */
    private static final int ENERGY_COST = 0;

    /** 位移距离（格，需求原话"位移 8 格"）。 */
    public static final double DASH_DISTANCE = 8.0d;

    /** 采样步长（格）：越小越精确、越贵；0.5 对 8 格位移足够。 */
    public static final double DASH_STEP = 0.5d;

    /**
     * ★ **释放时先向"视角上方"跃起的高度**（格）。
     *
     * <p>为什么必须抬这一下（2026-10-06 实测反馈的根因）：突进的走廊是沿<b>视线方向</b>采样的，
     * 而视线带俯仰 ⇒ 只要玩家瞄得**略低**，走廊几格之内就扎进地面，
     * {@code isStandable} 把后面的采样点全判掉 ⇒ <b>平地也突进不动</b>
     * （表面像"方块宽度检测器坏了"，其实是走廊高度掉了）。
     * <p>抬起 {@value #DASH_LIFT} 格以后，走廊整体高于地面 ⇒ 平地上恒有合法落点。
     * <p>同时把方向的**向下分量夹成 0**（见 {@link #dashDirection}）—— 两者缺一不可：
     * 只抬不夹，瞄得越低头掉得越快，8 格内照样扎进地里。
     */
    public static final double DASH_LIFT = 0.5d;

    /**
     * **跃起阶段持续刻数**：这段时间把玩家钉在"起点 + {@value #DASH_LIFT} 格"，
     * 之后才向前突进（需求原话"先跃起 0.5 格，随后再向前突进"）。
     * <p>3 刻 = 0.15 秒 —— 够看清"起跳"，又不至于让人悬空太久。
     */
    public static final int HOP_TICKS = 3;

    /** 储存上限（需求原话"可储存 2 次"）。 */
    public static final int MAX_CHARGES = 2;

    /** 储存回复周期（刻）：8 秒（需求原话"每 8 秒回复一次"）。 */
    public static final int CHARGE_REGEN_TICKS = 160;

    /** 每次回复储存的耗能（需求原话"每回复一次消耗6能量"）。 */
    public static final int CHARGE_REGEN_ENERGY_COST = 6;

    /** 位移期间的抗性（需求原话"获得抗性 4"）⇒ 增幅 3。 */
    public static final int DASH_RESISTANCE_AMPLIFIER = 3;

    /** 抗性持续（刻）：1.5 秒（够覆盖位移 + 落地）。 */
    public static final int DASH_RESISTANCE_TICKS = 30;

    private AlbertDroneSystem drones;
    private EnergyComponent energy;
    private BuffComponent buff;
    private VitalsComponent vitals;
    private AlbertFloatingTextComponent floatingText;

    /**
     * 渲染组件（**只用来请求重绘**）。
     *
     * <p>★ 为什么需要它：存储的**回复倒计时**是在<b>非冷却期</b>递减的，而框架只在"组件冷却中"
     * 才每刻自动刷 ⇒ 不加这一口，玩家看到的永远停在第一次画出来的那个秒数
     * （症状 = "秒数不动"）。工程既有先例：{@code MatinaMedicalShovelMainWeapon}。
     */
    private HotbarRenderComponent render;

    /**
     * **存储状态机**（S3/S4 的唯一真值来源；本类不再自己管 {@code charges / regenTick}）。
     *
     * <p>口径：上限 {@value #MAX_CHARGES} 次、每 {@value #CHARGE_REGEN_TICKS} 刻回复一次、
     * 每次回复扣 {@value #CHARGE_REGEN_ENERGY_COST} 能量、初始满仓。
     * <p>释放**不扣资源**（只扣存量）；资源不足时**冻结剩余**而不是清零重计；满仓即停（不扣能量）。
     */
    private final ChargeState chargeState =
            new ChargeState(MAX_CHARGES, CHARGE_REGEN_TICKS, CHARGE_REGEN_ENERGY_COST, true);

    /** 能量面（{@link ChargeState} 只需要"读当前 / 尝试扣"两件事；{@code null} 视为 0）。 */
    private final ChargeState.EnergyPort energyPort = new ChargeState.EnergyPort() {
        @Override
        public int current() {
            return energy != null ? energy.current() : 0;
        }

        @Override
        public boolean tryConsume(int amount) {
            return energy != null && energy.tryConsume(amount);
        }
    };

    /**
     * 跃起阶段的到期刻（{@code -1} = 没有进行中的突进）。
     * <p>用绝对刻而不是倒计时，是为了和 {@code Bukkit.getCurrentTick()} 同口径。
     */
    private int hopUntilTick = -1;

    /** 跃起的基准位置（= 释放那一刻的脚下位置）；跃起阶段每刻据它把玩家钉在原地正上方。 */
    private Location hopOrigin;

    public AlbertThrustSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 本组件的描述符。 */
    public static final class Specification extends Skill.Specification<AlbertThrustSkill> {

        public Specification() {
            super(Component.text("全功率推进"),
                    List.of(
                            Component.text("释放时先向视角上方跃起 0.5 格，随后向前突进 8 格（无视 1 格厚的墙体）"),
                            Component.text("位移期间获得抗性 4"),
                            Component.text("在起点留下无人机诱饵，存在 4 秒"),
                            Component.text("诱饵：敌人进入 4 格时爆炸，造成 ")
                                    .append(AttackPower.damageText(
                                            (int) AlbertDroneSystem.DECOY_PHYSICAL_DAMAGE + " 点物理伤害",
                                            Kind.PHYSICAL, AlbertDroneSystem.DECOY_PHYSICAL_RATIO))
                                    .append(Component.text("、2 秒缓慢 III 与 "))
                                    .append(AttackPower.damageText(
                                            AlbertDroneSystem.DECOY_SANTE_MIN + "~"
                                                    + AlbertDroneSystem.DECOY_SANTE_MAX + " 点特殊值伤害",
                                            Kind.SPECIAL,
                                            AlbertDroneSystem.DECOY_SANTE_RATIO_MIN,
                                            AlbertDroneSystem.DECOY_SANTE_RATIO_MAX)),
                            Component.text("可储存 2 次，每 8 秒回复一次（每回复一次消耗 6 能量；满 2 次后不再扣能量）"),
                            Component.text("未满仓时物品名称后缀显示下一次回复的倒计时"),
                            Component.text("两次释放之间间隔 0.5 秒；次数耗尽时图标进入结构空位")
                    ),
                    RELEASE_INTERVAL_TICKS,
                    ENERGY_COST,
                    Material.ENDER_PEARL);
            requires(AlbertDroneSystem.class).requires(EnergyComponent.class)
                    .requires(BuffComponent.class).requires(VitalsComponent.class)
                    .requires(AlbertFloatingTextComponent.class);
        }

        @Override
        public AlbertThrustSkill create(String id, ComponentServicesPort services) {
            return new AlbertThrustSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        drones = svc().components().get(AlbertDroneSystem.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        floatingText = svc().components().get(AlbertFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        //重选角色 / 新实例 ⇒ 回到满仓（状态机是每实例一份的）
        chargeState.resetFull();
        hopUntilTick = -1;
        hopOrigin = null;
    }

    /** 停用：清掉进行中的突进状态（否则下次启用会带着旧的跃起基准往前冲）。 */
    @Override
    public void stop() {
        hopUntilTick = -1;
        hopOrigin = null;
    }

    /**
     * 每刻：① 推进存储状态机（{@link ChargeState#tick(int, ChargeState.EnergyPort)}）；
     * ② 回复中 / 停滞时请求重绘（让名称里的回复倒计时动起来）；③ 推进突进第二段。
     *
     * <p>★ 存储口径全部交给 {@link ChargeState}：满仓即停（不扣能量）、资源不足**冻结剩余**
     * （不再"清零重计"，那会让玩家永远等不到下一次回复）、CD 转好时才扣 {@value #CHARGE_REGEN_ENERGY_COST}
     * 能量存一发。
     */
    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            return;
        }
        chargeState.tick(energyPort.current(), energyPort);
        // 未满仓（回复中）或停滞 ⇒ 名称里的倒计时每刻都在变，必须自己请求重绘
        if ((chargeState.refilling() || chargeState.stalled()) && render != null) {
            render.requestRepaint();
        }
        // ★ 突进第二段：跃起结束 ⇒ 向前突进（拆成两段见 advanceDash 的说明）
        advanceDash(owner);
    }

    /**
     * **是否应当消耗能量回复一次储存**（**纯函数**；口径 = 满仓时连能量都不该扣）。
     *
     * <p>★ 现在**生产路径不再调用本方法** —— 回复的节拍与扣费已归
     * {@link ChargeState#tick(int, ChargeState.EnergyPort)}（同一口径，且额外提供"资源不足冻结剩余"）。
     * 保留它有两个理由：① 单测（{@code AlbertRoleTest}）仍钉着这条语义；
     * ② 它把"满仓不扣能量"这条需求写成了可执行的一行，比读状态机实现更直观。
     *
     * @param charges    当前储存数
     * @param maxCharges 储存上限
     * @param energy     当前能量
     */
    public static boolean shouldRegenCharge(int charges, int maxCharges, int energy) {
        return charges < maxCharges && energy >= CHARGE_REGEN_ENERGY_COST;
    }

    /** 距离下一次储存回复还有多少刻（已满仓 ⇒ 0）。 */
    public int regenRemainingTicks() {
        return chargeState.refillRemaining();
    }

    /**
     * 施放（两道闸门 + 存储）：
     * <ol>
     *   <li>被眩晕 / 沉默（{@link #canUse()}）⇒ 不放；</li>
     *   <li>释放间隔（声明冷却 {@value #RELEASE_INTERVAL_TICKS} 刻 = 0.5 秒）⇒ 不放；</li>
     *   <li>**存量**（{@link ChargeState#tryConsumeCharge()}）不足 ⇒ 不放。</li>
     * </ol>
     * <p>★ 释放**不耗能**（需求：耗能发生在"回复一次储存"那一步）；成功施放才扣存量 + 起释放间隔冷却。
     */
    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || drones == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        // 第二道闸门：两次释放之间的 0.5 秒间隔（施放管道也查，这里是双保险）
        if (isCoolingDown()) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        // 第一道闸门：存量（不足 ⇒ 不释放，也不扣任何东西）
        if (!chargeState.tryConsumeCharge()) {
            return;
        }

        Location origin = owner.getLocation();
        //① 起点留诱饵（不视为无人机点数）
        drones.placeDecoy(origin);
        //② 抗性 4（覆盖"跃起 → 突进 → 落地"整段）
        owner.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,
                DASH_RESISTANCE_TICKS, DASH_RESISTANCE_AMPLIFIER, true, false, false));
        //③ 第一段：向视角上方跃起 0.5 格（钉住 HOP_TICKS 刻；第二段由 update() 推进）
        hopOrigin = origin.clone();
        hopUntilTick = org.bukkit.Bukkit.getCurrentTick() + HOP_TICKS;
        pinHop(owner);

        //④ 观感
        AlbertVfx.thrustAlbertOverdrive(world, origin, origin.clone().add(0d, DASH_LIFT, 0d));
        AlbertSound.riptideAlbertOverdriveDashSound(world, origin);
        AlbertSound.trapdoorAlbertDecoyPlaceSound(world, origin);

        if (floatingText != null) {
            floatingText.saySkill(owner, AlbertFloatingTextComponent.MOMENT_SKILL_3);
        }

        // 0.5 秒释放间隔（成功施放才起算）
        startCooldown();
    }

    /**
     * **突进的第二段**（跃起结束 ⇒ 向前突进；由 {@link #update()} 每刻推进）。
     *
     * <p>为什么拆成两段而不是"同一个 tick 里连做两次 teleport"：需求要的是
     * 「<b>先</b>跃起 0.5 格，<b>随后</b>再向前突进」—— 同一 tick 内两次 teleport 只有后一次可见，
     * 玩家看到的只是"凭空出现在 8 格外"，起跳那一下完全被吃掉。
     */
    private void advanceDash(Player owner) {
        if (hopUntilTick < 0) {
            return;
        }
        if (hopOrigin == null || hopOrigin.getWorld() == null
                || hopOrigin.getWorld() != owner.getWorld()) {
            // 跨世界 / 状态丢失 ⇒ 直接收工（不突进），避免把人传到错误的世界
            hopUntilTick = -1;
            hopOrigin = null;
            return;
        }
        if (!owner.isOnline() || owner.isDead()) {
            hopUntilTick = -1;
            hopOrigin = null;
            return;
        }
        if (org.bukkit.Bukkit.getCurrentTick() < hopUntilTick) {
            // 跃起阶段：每刻重新钉住 —— 否则重力会在 3 刻里把这一抬吃掉大半
            pinHop(owner);
            return;
        }

        // ── 跃起结束：向前突进 ──
        hopUntilTick = -1;
        Location from = owner.getLocation();
        hopOrigin = null;
        Vector direction = dashDirection(owner.getEyeLocation().getDirection());
        Location destination = dashDestination(from, direction, DASH_DISTANCE);
        if (destination != null && !destination.equals(from)) {
            owner.teleport(destination);
        }
        // 技能接管了玩家位置 ⇒ 必须自己吃掉摔落伤害
        owner.setFallDistance(0f);
        if (destination != null) {
            AlbertVfx.thrustAlbertOverdrive(owner.getWorld(), from, destination);
        }
    }

    /** 把玩家钉在"跃起基准 + {@value #DASH_LIFT} 格"（并持续清摔落距离）。 */
    private void pinHop(Player owner) {
        if (hopOrigin == null) {
            return;
        }
        owner.teleport(hopOrigin.clone().add(0d, DASH_LIFT, 0d));
        owner.setFallDistance(0f);
    }

    /**
     * ★ **突进方向**（**纯函数**）＝ 视线的水平分量 + **只保留向上的竖直分量**。
     *
     * <p>为什么要夹掉向下的分量（见 {@link #DASH_LIFT} 的说明）：走廊是沿视线采样的，
     * 瞄得越低走廊扎地越快。把"向下"夹成水平 ⇒ 无论怎么瞄，平地上都能稳定前进 8 格；
     * 而"向上"保留 ⇒ 抬头时仍可向上突进（这是本技能的合法用法，不该一起砍掉）。
     *
     * @param look 视线方向（未归一化也可）；{@code null} / 退化 ⇒ 退回 {@code +Z}
     * @return 单位向量
     */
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

    /**
     * **位移终点**：沿 {@code direction} 采样，取最远的"人能站住"的点（**纯逻辑**，可离线穷举）。
     *
     * <p>判定 = 脚那格与头那格都 {@code passable}（不会把玩家塞进方块里）。
     * 穿墙靠的是"不合格就跳过、继续往后采" —— 见类注释口径申报二。
     *
     * @param origin    起点
     * @param direction 方向（内部归一化）
     * @param distance  最大距离（格）
     * @return 终点（一个合格点都没有 ⇒ 返回起点）
     */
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
        for (double t = DASH_STEP; t <= distance + 1.0E-6d; t += DASH_STEP) {
            Location candidate = origin.clone().add(unit.clone().multiply(t));
            if (isStandable(candidate)) {
                best = candidate;
            }
        }
        return best;
    }

    /** 该位置能否站人：脚那格与头那格都得是可通过的。 */
    private static boolean isStandable(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Block feet = at.getBlock();
        Block head = at.clone().add(0d, 1d, 0d).getBlock();
        return feet.isPassable() && head.isPassable();
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }
    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    // ───────── 存储的展示钩子（画法归基类，这里只回答"数字是多少"）─────────

    /** 剩余储存次数（探针 / 单测读口）。 */
    public int charges() {
        return chargeState.charges();
    }

    /** 计数：{@code X/2}（名额后的第一段，CD 在其后）。 */
    @Override
    protected int displayCount() {
        return chargeState.charges();
    }

    /** 计数上限。 */
    @Override
    protected int displayMax() {
        return chargeState.max();
    }

    /**
     * 存储回复剩余刻（只在这一刻**确实在回复**时给值；满仓给 {@code -1}）。
     *
     * <p>为什么满仓必须回 {@code -1}：基类在就绪分支里"只要 {@code refill >= 0} 就画 CD"，
     * 满仓时给 0 会让满仓的技能永远挂着 {@code 0.0s}。
     */
    @Override
    protected int refillRemainingTicks() {
        return chargeState.refilling() ? chargeState.refillRemaining() : -1;
    }

    /** 回复是否停滞（能量不足 ⇒ 冻结剩余，基类画灰 + {@code ENERGYLACK}）。 */
    @Override
    protected boolean refillStalled() {
        return chargeState.stalled();
    }
}
