package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * 「特克」被动：**逆转天意**，兼「真理」层数的持有者与全局入口。
 *
 * <h2>需求逐条</h2>
 * <ol>
 *   <li><b>近战 / 突进命中敌人</b> ⇒ <b>减少 1 秒所有技能 CD</b>，并获得 <b>1 点能量</b>；</li>
 *   <li><b>当能量 ≥ {@value #SHIELD_ENERGY_THRESHOLD} 且自身生命 ≤ {@value #SHIELD_HEALTH_THRESHOLD}
 *       （= 4 颗心）</b> ⇒ 获得 <b>20 点伤害吸收</b>，持续 {@value #SHIELD_DURATION_TICKS} 刻（10 秒），
 *       并<b>消耗掉全部能量</b>。</li>
 * </ol>
 *
 * <h2>为什么本类同时是"真理"的门面</h2>
 * 真理的真值住在 {@link TekTruth}（静态账本，跨玩家实例可读）。本类只做**薄封装**：
 * 组件侧一律经 {@code TekDestinyPassive} 的公开方法读写真理，这样"这一族怎么记账"只有一个出处，
 * 以后要换存储也只改这里。
 *
 * <h2>「减少 1 秒所有技能 CD」怎么落地（口径申报）</h2>
 * 冷却由每个 {@code ActiveComponent} 自持。因此本类的做法 = 遍历本实例内所有 {@link ActiveComponent}
 * （技能 + 主武器），对每个"正在冷却"的组件调用框架的**唯一加速入口**
 * {@link ActiveComponent#refundCooldownTicks(int)}，参数 = {@value #COOLDOWN_RELIEF_TICKS} 刻。
 * <p>★ 为什么不再自己算 {@code startCooldown(remaining - 20)}：那是"私算剩余"的老写法，
 * 框架收敛后必须走 {@code refundCooldownTicks} —— 它同时把剩余刻数扣到位**并打开 0.3 秒的
 * 「冷却被加速过」展示窗口**（CD 文本画成橙色 {@code >>>x.xs<<<}，即 S11）。
 * 自己减就不会有那个窗口，玩家看不出"这一下打出去减了 CD"。
 * <p>扣到 0 由框架内部处理（剩余 ≤ 0 即正常结束冷却）。
 * <p>★ <b>不动框架</b>：全程只用 {@code ComponentLookupPort#getAll(Class)} 与
 * {@code ActiveComponent} 已有的公开方法，没有新增任何框架能力、没改任何框架文件。
 *
 * <h2>为什么"减少 CD"只对技能生效、不含自己</h2>
 * 需求写的是"减少一秒所有技能 CD"（不含主武器，也没有"连自己"的意思）。本类因此**排除主武器**
 * （{@code MainWeapon} 不是技能）且**排除本被动**（被动无冷却）。
 *
 * <h2>更新节拍</h2>
 * {@code update()}（20 Hz）分**两段**，段落之间以"特克本人是否活着"为界（★ 这是本类最要紧的一条结构）：
 * <ol>
 *   <li><b>第一段（无条件，特克本人死了也照跑）：维护真理账本</b> ——
 *       <b>敌人死亡 / 离线 ⇒ 其真理层数一并消失</b>。★ 之所以必须放在"本人存活"守卫**之前**：
 *       一旦特克自己被打死，{@code svc().self().player()} 会返回离线/死亡态，若守卫在前，
 *       整张账本就再也无人清扫 —— 这正是旧版"层数只是**概率**消失"的根因之一；</li>
 *   <li><b>第二段（本人活着才有意义）：绘制特效 + 护盾兜底</b> ——
 *       在携带真理的敌人身上画金环（起始高度 = 敌人坐标上方 {@value #TRUTH_ORBIT_BASE_HEIGHT} 格，
 *       层数越多环越高，但**层数到达 {@value #TRUTH_ORBIT_MAX_LAYERS} 就不再叠高**）、
 *       自己脚下一点金色底盘、兜底检查护盾阈值（命中的那条路径已经查过，
 *       这里保证"站着不动能量自然涨到 90"也能触发）。</li>
 * </ol>
 *
 * <h2>「敌人死亡 ⇒ 层数消失」为什么是**双通道**（这是修"概率消失"的关键）</h2>
 * 单靠 {@code update()} 轮询判定 {@code isDead()} / 血量 ≤ 0 是**有竞态**的：
 * 死亡界面那一瞬 {@code isDead()} 仍可能为 {@code false}，而重生又会把血量回满 ⇒
 * 轮询有几率**正好错过**死亡窗口（症状 = "层数有时不消"）。
 * 因此本类同时挂一条**事件驱动**的确定性通道：
 * <ol>
 *   <li><b>事件通道（确定性）</b>：{@link #start()} 里经
 *       {@link VitalsComponent#addPlayerKilledListener} 订阅"特克击杀玩家"，
 *       回调在 {@code PlayerDeathEvent}（主线程、{@code LOWEST} 优先级，早于清角色）里**恰好触发一次**
 *       ⇒ 特克亲手击杀的敌人，其真理**在同一刻就被清掉**，没有任何轮询窗口；</li>
 *   <li><b>轮询通道（兜底）</b>：敌人**不是**特克亲手所杀（被别的玩家 / 怪物 / 环境击杀、
 *       或中途离线）时，事件通道**不会**触发（本项目的击杀广播只投给"击杀者那一侧"）
 *       ⇒ 由第一段的账本清扫兜住。
 * </ol>
 * 两条通道清的都是同一个账本（{@link TekTruth}），先到先清、后到的 {@code clearOne} 是幂等 no-op
 * ⇒ 不需要去重，也不会漏。
 *
 * <p>另有两条**事件驱动**的行为（不在这里）：命中时减技能 CD / 加能量 / 叠真理，
 * 以及"某个敌人的真理跨过 {@value TekTruth#UNLOCK_THRESHOLD} 层时提示一次"（见 {@link #onHit}）。
 */
public class TekDestinyPassive extends PassiveSkill {

    /** 本组件的登记 id。 */
    public static final String ID = "tekDestinyPassive";

    // ───────── 数值口径（唯一修改点）─────────

    /** 每次命中给的能量（需求：获得 1 点能量）。 */
    private static final int ENERGY_ON_HIT = 1;

    /** 每次命中减免的冷却刻数（需求：减少 1 秒 = 20 刻）。 */
    private static final int COOLDOWN_RELIEF_TICKS = 20;

    /** 护盾触发的能量阈值（需求：能量大于等于 90）。 */
    private static final int SHIELD_ENERGY_THRESHOLD = 90;

    /** 护盾触发的生命阈值（需求：8 滴血及以下 = 4 颗心 = 4.0 点血量）。 */
    private static final double SHIELD_HEALTH_THRESHOLD = 8d / 2d;

    /** 护盾持续时间（需求：10 秒 = 200 刻）。 */
    private static final int SHIELD_DURATION_TICKS = 200;

    /** 伤害吸收增幅：4 ⇒ 吸收 V（原版每级 4 点吸收 ⇒ 4 级 = 20 点，与原版幅度对齐）。 */
    private static final int SHIELD_ABSORPTION_AMPLIFIER = 4;

    /** 环绕粒子：多少层画一颗（层数 / 该值 = 粒子数）。 */
    private static final int LAYERS_PER_PARTICLE = 2;

    /**
     * **真理特效的"叠高上限"层数**：层数到这么多以后**不再往上叠**（需求）。
     *
     * <p>需求原话："**当层数到达 10 就不再叠高**"。
     * <p>含义：环的高度只随"有效层数"增长，而有效层数 = {@code min(实际层数, 本值)}
     * ⇒ 10 层以上视觉上停在"10 层那么高"，不再继续往上长。
     * <p>★ 取值与 {@link TekTruth#UNLOCK_THRESHOLD}（= 10）相同 —— 需求说的"10"就是那个解锁阈值。
     * 这里刻意写成**独立常量**（而不是直接引用解锁阈值），让"渲染上限"与"解锁阈值"
     * 将来可以分别调整；`TekTruthFeedbackTest` 里有一条断言把"两者当前相等"钉住，
     * 因此谁要分开改，测试会提醒他这是**有意的**而不是手滑。
     */
    private static final int TRUTH_ORBIT_MAX_LAYERS = 10;

    /**
     * 环绕粒子最大颗数（防止高叠层把客户端刷爆）。
     * <p>它现在通常是**第二道**保险：{@link #TRUTH_ORBIT_MAX_LAYERS} / {@link #LAYERS_PER_PARTICLE}
     * = 5 已远小于本值。留着是为了"以后调高叠高上限或调小每颗代表层数"时不至于失控。
     */
    private static final int MAX_ORBIT_PARTICLES = 12;

    /** 环绕半径（格）。 */
    private static final double ORBIT_RADIUS = 0.85d;

    /** 每颗抬高的格数。 */
    private static final double ORBIT_STEP_Y = 0.16d;

    // ───────── 真理 HUD（actionbar，2026-10-31 需求）─────────

    /** HUD 最多显示几个携带真理的敌人（需求："最近的 3 个"）。 */
    static final int HUD_MAX_ENTRIES = 3;

    /** HUD 彩虹跳字的层数阈值：**严格大于**该值才彩虹（需求："大于 10 时"）。 */
    static final int HUD_RAINBOW_LAYERS = 10;

    /** HUD 头部「◤真理◢」的金色（与真理主题同色）。 */
    static final TextColor HUD_HEADER_COLOR = TextColor.color(0xFFD65C);

    /** HUD 分隔符 / 空状态文字的灰色。 */
    private static final TextColor HUD_SEP_COLOR = TextColor.color(0x8C8C8C);

    /**
     * **敌人身上真理特效的起始高度（格）** —— 相对**敌人自身坐标**往上抬这么多。
     *
     * <p>需求："敌人身上的'真理'特效应该在其坐标位置 0.7 格高显示……（就是保持原特效不变，
     * 将特效起始高度改为敌人坐标的 0.6 格高）"
     * <p>★ 口径申报：需求正文写 0.7、括注写 0.6，本实现按**括注的 0.6**
     * （括注以"就是……改为……"的方式复述，视作最终值）。要改用 0.7 只改这一个常量。
     * <p>层数越多环越高（由 {@link #ORBIT_STEP_Y} 逐颗抬高实现）；本常量只管**起始高度**。
     */
    private static final double TRUTH_ORBIT_BASE_HEIGHT = 0.6d;

    /**
     * 真理账本的维护节拍（刻）：每这么多刻扫一次账本（死亡清理 + 画环）。
     * <p>取 2（10 Hz）：死亡清理与粒子都不需要 20 Hz，减半能省一半客户端粒子量。
     */
    private static final int TRUTH_SCAN_INTERVAL_TICKS = 2;

    // ───────── 依赖（start() 里一次查好）─────────

    private EnergyComponent energy;
    private VitalsComponent vitals;
    private BuffComponent buff;

    /** 阵营组件：HUD 只列**敌对**的携带者（与刺霄的命中过滤同口径）。 */
    private FactionComponent faction;

    /** 真理 HUD 的彩虹跳字相位（每刻推进一次）。 */
    private int hudPhase;

    /** 粒子相位（每帧推进，让环绕转起来）。 */
    private double phase;

    /** 粒子节流计数（每 2 刻才画一次敌人身上的真理环）。 */
    private int phaseStep;

    /**
     * **账本清扫的节流计数**（静态：账本只有一张，全局节流天然自洽）。
     *
     * <p>★ 刻意**不**复用 {@link #phaseStep}：那个计数在"本人不在线"时会被跳过（守卫提前返回），
     * 而清扫必须在本人死亡/离线期间**照常推进** ⇒ 两者节拍必须各自独立，
     * 否则特克一死，清扫的相位就跟着停摆 —— 正是旧版的病根之一。
     */
    private static int reapStep;

    /** 护盾压制标志：刚给过护盾 ⇒ 能量没被消耗完之前不重复触发（双保险）。 */
    private boolean shieldGiven;

    /**
     * **击杀订阅（事件通道）**：特克亲手击杀的敌人 ⇒ 其真理**当刻**清空。
     *
     * <p>由 {@link VitalsComponent#addPlayerKilledListener} 返回、必须**按引用**存下来，
     * 否则 {@code stop()} 时无法撤销（{@code Consumer} 闭包没有身份 ⇒ 框架只能按引用移除）。
     * 见类注释"双通道"一节。
     */
    private VitalsComponent.PlayerKilledListener killedEntry;

    public TekDestinyPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 本组件的描述符（被动无栏位 ⇒ 不占热键栏）。 */
    public static final class Specification extends PassiveSkill.Specification<TekDestinyPassive> {

        public Specification() {
            super(Component.text("逆转天意"),
                    List.of(Component.text("普攻或突进命中敌人：减少 1 秒所有技能冷却，获得 1 点能量"),
                            Component.text("能量 ≥ 90 且生命 ≤ 4 颗心：获得 20 点伤害吸收，持续 10 秒，并清空全部能量"),
                            Component.text("每次命中叠加一层「真理」")));
            requires(EnergyComponent.class).requires(VitalsComponent.class).requires(BuffComponent.class)
                    .requires(FactionComponent.class);
        }

        @Override
        public TekDestinyPassive create(String id, ComponentServicesPort services) {
            return new TekDestinyPassive(id, services, this);
        }
    }

    /** 依赖只在 {@code start()} 取。 */
    @Override
    public void start() {
        energy = svc().components().get(EnergyComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        hudPhase = 0;

        //★ 事件通道：特克亲手击杀 ⇒ 被击杀者的真理当刻清空（见类注释"双通道"）。
        //  本名单挂在"击杀者那一侧"的组件上 ⇒ 只在特克自己击杀时被通知；
        //  事件在 PlayerDeathEvent（LOWEST，早于清角色）里投递，每次击杀恰好一次。
        if (vitals != null) {
            killedEntry = vitals.addPlayerKilledListener(this, event -> {
                if (event == null) {
                    return;
                }
                Player victim = event.getVictim();
                if (victim == null) {
                    return;
                }
                //双保险：本名单只会在"我是击杀者"时被通知（另：自杀不产生事件）
                Player self = svc().self().player();
                if (self != null && event.getKiller() != self) {
                    return;
                }
                TekTruth.clearOne(victim.getUniqueId());
            });
        }
    }

    @Override
    public void stop() {
        //★ 撤销击杀订阅（按引用；不撤会在角色卸载后留下悬挂监听 ⇒ 泄漏 + 误清）
        if (vitals != null && killedEntry != null) {
            vitals.removePlayerKilledListener(killedEntry);
        }
        killedEntry = null;
        shieldGiven = false;
        phase = 0d;
        phaseStep = 0;
    }

    // ─────────── 对外行为面：供主武器 / 技能在命中后调用 ───────────

    /**
     * **一次命中**（普攻 / 突进 / 技能命中敌人时统一走这里）。
     *
     * @param victim 被命中的敌人（{@code null} ⇒ 只做冷却与能量部分，不叠真理）
     * @return 本次叠加后该敌人的真理层数（{@code victim == null} ⇒ 0）
     */
    public int onHit(Player victim) {
        Player owner = svc().self().player();
        if (owner == null) {
            return 0;
        }

        //① 减少 1 秒所有技能 CD
        reduceAllSkillCooldowns(owner);

        //② +1 能量
        if (energy != null) {
            energy.increase(ENERGY_ON_HIT);
        }

        //③ 叠一层真理（挂在被击中的敌人身上）
        int layers = 0;
        if (victim != null) {
            UUID victimId = victim.getUniqueId();
            //★ 需求："当有一个敌人的真理层数到 10 时，就发出声音提示一次；
            //   即使他已经提醒过一次，但他再次达到时，也会提醒一次（一个敌人可以提示多次）"
            //   ⇒ 判据 = **跨越阈值的那一瞬**（用状态差，不是状态本身）：
            //     掉回 10 以下再涨上来会再次跨越 ⇒ 天然支持"多次提醒"，
            //     不需要额外维护"已提醒过"的名单。
            int before = TekTruth.layersOf(victimId);
            layers = TekTruth.addOne(victimId);
            if (crossesUnlockThreshold(before, layers)) {
                World alertWorld = owner.getWorld();
                if (alertWorld != null) {
                    TekSound.truthUnlockedAlertSound(alertWorld, owner.getLocation());
                }
            }
        }

        //④ 命中即顺手查一次护盾阈值（能量刚涨过 ⇒ 可能刚好到 90）
        tryTriggerShield(owner);

        World world = owner.getWorld();
        if (world != null) {
            TekSound.destinyTickSound(world, owner.getLocation());
        }
        return layers;
    }

    /**
     * **减少 1 秒所有技能 CD**（只看技能，不含主武器、不含被动）。
     *
     * <p>遍历本实例内全部 {@link ActiveComponent}，跳过非技能者（主武器不是"技能"），
     * 对每个正在冷却者把剩余刻数减 {@value #COOLDOWN_RELIEF_TICKS} 刻。
     *
     * <p>★ 走框架唯一加速入口 {@link ActiveComponent#refundCooldownTicks(int)}：
     * 它等于"扣剩余 + 打开展示窗口"（S11 橙色 {@code >>>x.xs<<<}），
     * 不再自己算 {@code startCooldown(remaining - 20)}（那样没有加速窗口）。
     */
    private void reduceAllSkillCooldowns(Player owner) {
        for (ActiveComponent active : svc().components().getAll(ActiveComponent.class)) {
            //主武器不是"技能"（需求：减少所有技能 CD）⇒ 跳过
            if (active instanceof com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon) {
                continue;
            }
            if (!active.isCoolingDown()) {
                continue;
            }
            //框架唯一加速入口：扣剩余 + 打开 0.3 秒橙色展示窗口
            active.refundCooldownTicks(COOLDOWN_RELIEF_TICKS);
        }
    }

    /**
     * **某敌人的真理"跨过解锁阈值"了吗**（纯函数 ⇒ 可离线单测）。
     *
     * <p>需求："真理层数到 10 时提示一次；再次达到时也会提醒一次（一个敌人可以提示多次）"
     * ⇒ 判据必须是**状态差（边沿）**，不是状态本身：
     * <ul>
     *   <li>9 → 10 ⇒ {@code true}（第一次达到，提示）；</li>
     *   <li>10 → 11、20 → 21 ⇒ {@code false}（已经在阈值之上，不重复提示）；</li>
     *   <li>掉回 9 后再 9 → 10 ⇒ {@code true}（再次达到 ⇒ **再提示一次**）；</li>
     *   <li>死亡清零后 0 → 10（一次加满，理论上不会）⇒ {@code true}。</li>
     * </ul>
     *
     * @param before 叠加前的层数
     * @param after  叠加后的层数
     */
    static boolean crossesUnlockThreshold(int before, int after) {
        return before < TekTruth.UNLOCK_THRESHOLD && after >= TekTruth.UNLOCK_THRESHOLD;
    }

    /**
     * **护盾判定**（需求：能量 ≥ 90 且生命 ≤ 8 滴血 ⇒ 20 点吸收 10 秒 + 清空能量）。
     *
     * <p>顺序很重要：**先确认能扣光能量**，再施加吸收，最后才 {code energy.set(0)} ——
     * 三件事必须原子地成功或都不做，否则会出现"扣了能量却没给盾"。
     */
    private void tryTriggerShield(Player owner) {
        if (energy == null || buff == null) {
            return;
        }
        int currentEnergy = energy.current();
        double health = owner.getHealth();
        if (currentEnergy < SHIELD_ENERGY_THRESHOLD || health > SHIELD_HEALTH_THRESHOLD) {
            //条件不满足 ⇒ 允许下次重新触发
            shieldGiven = false;
            return;
        }
        if (shieldGiven) {
            return;
        }
        shieldGiven = true;

        //20 点伤害吸收：原版吸收每级 4 点 ⇒ 增幅 4 = 20 点（对自己的药水 ⇒ 走 buff 的记账口是对的）
        buff.applyPotionEffect(PotionEffectType.ABSORPTION.createEffect(
                SHIELD_DURATION_TICKS, SHIELD_ABSORPTION_AMPLIFIER));
        //消耗全部能量（需求：消耗所有能量）
        energy.set(0);

        World world = owner.getWorld();
        if (world != null) {
            TekSound.destinyShieldSound(world, owner.getLocation());
        }
    }

    // ─────────── 真理的门面（组件侧一律经本类读写）───────────

    /** 叠一层真理（返回叠加后层数）。 */
    public int addTruth(UUID target) {
        return TekTruth.addOne(target);
    }

    /** 叠若干层真理（返回叠加后层数）。 */
    public int addTruth(UUID target, int amount) {
        return TekTruth.add(target, amount);
    }

    /** 读某目标的真理层数。 */
    public int truthOf(UUID target) {
        return TekTruth.layersOf(target);
    }

    /** 清空某目标的真理（返回被清掉的层数）。 */
    public int clearTruth(UUID target) {
        return TekTruth.clearOne(target);
    }

    /** 场上是否有真理 ≥ {@link TekTruth#UNLOCK_THRESHOLD} 的角色（「真理之刺」解锁条件）。 */
    public boolean isVerdictUnlocked() {
        return TekTruth.isUnlocked();
    }

    /** 清空全场真理（返回总层数）。 */
    public int clearAllTruth() {
        return TekTruth.clearAll();
    }

    /** 当前有真理的目标快照（供「真理之刺」挑最近的敌人）。 */
    public List<TekTruth.Target> truthSnapshot() {
        return TekTruth.snapshot();
    }

    // ─────────── 每 tick：环绕粒子 + 阈值兜底 ───────────

    @Override
    public void update() {
        //★ 第一段：账本维护 —— **无条件**（哪怕特克自己死了 / 离线也要清）。
        //  旧版把这一段写在"本人存活"守卫之后 ⇒ 特克一死，整张账本就无人清扫
        //  （只剩 3 分钟的惰性过期兜底）⇒ 症状 = "层数只是概率消失"。见类注释"双通道"。
        reapDeadCarriers();

        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            return;
        }
        phase += 0.32d;

        //① 真理层数的观感画在**携带真理的敌人身上**（层数越多、金环越高；
        //   但层数到 TRUTH_ORBIT_MAX_LAYERS 就不再叠高 —— 由 orbitsFor 封顶）。
        //   每 TRUTH_SCAN_INTERVAL_TICKS 刻一次。
        if (phaseStep % TRUTH_SCAN_INTERVAL_TICKS == 0) {
            for (TekTruth.Target entry : TekTruth.snapshot()) {
                Player carrier = org.bukkit.Bukkit.getPlayer(entry.playerId());
                if (carrier == null) {
                    continue;   // 死亡清理已由 reapDeadCarriers 负责，这里只管画
                }
                World carrierWorld = carrier.getWorld();
                if (carrierWorld == null) {
                    continue;
                }
                int particles = orbitsFor(entry.layers());
                if (particles <= 0) {
                    continue;
                }
                //★ 需求："特效起始高度改为敌人坐标的 0.6 格高"（见 TRUTH_ORBIT_BASE_HEIGHT）
                TekVfx.truthOrbit(carrierWorld,
                        carrier.getLocation().clone().add(0d, TRUTH_ORBIT_BASE_HEIGHT, 0d),
                        particles, phase, ORBIT_RADIUS, ORBIT_STEP_Y);
            }
        }
        phaseStep++;

        //② 自己脚下一点金色底盘（表示被动已生效；低成本常驻观感）
        World world = owner.getWorld();
        if (world != null) {
            Location feet = owner.getLocation().clone().add(0d, 0.05d, 0d);
            TekVfx.truthOrbit(world, feet, 3, phase, ORBIT_RADIUS, ORBIT_STEP_Y);
        }

        //③ 阈值兜底：站着不动、能量自然涨到 90 且残血时也应当触发
        tryTriggerShield(owner);

        //④ 真理 HUD（actionbar）：◤真理◢ + 最近 3 个携带真理的敌人（名字后 3 位 + 层数）
        renderTruthHud(owner);
    }

    /**
     * **账本清扫：把"已经不在场上"的携带者的真理一并清掉**（轮询通道；无条件执行）。
     *
     * <p>清除判据（**四选一即清**，见 {@link #isCarrierGone}）：
     * <ul>
     *   <li>{@code Bukkit.getPlayer(id) == null} —— 玩家**离线**（死亡后退出 / 掉线）；</li>
     *   <li>{@code !isOnline()} —— 离线兜底（{@code getPlayer} 仍返回对象但已断线）；</li>
     *   <li>{@code isDead()} —— 死亡；</li>
     *   <li>★ {@code getHealth() <= 0d} —— **血量判据不可省**：
     *       死亡界面那一瞬 {@code isDead()} 仍可能为 {@code false}，而血量归零是可靠的
     *       （与 {@code RedBleedPassive#canReceiveBleed} 同口径）。
     *       四项**取或**：任一成立即清，宁可多清不可漏清。</li>
     * </ul>
     *
     * <p>★ 本方法**不做**粒子、不发声音、不碰自己的状态 —— 它是幂等的（{@code clearOne} 清空条目，
     * 重复调用返回 0），因此与事件通道并发（同刻先清后清）都安全。
     * <p>节流到每 {@value #TRUTH_SCAN_INTERVAL_TICKS} 刻一次：死亡清理不需要 20 Hz，
     * 但**节流计数不能被"本人不在线"跳过**（否则相位会与 {@code phaseStep} 脱节）——
     * 故节流状态用独立的静态计数器（账本只有一张，全局节流天然自洽）。
     */
    private void reapDeadCarriers() {
        if (reapStep++ % TRUTH_SCAN_INTERVAL_TICKS != 0) {
            return;
        }
        for (TekTruth.Target entry : TekTruth.snapshot()) {
            Player carrier = org.bukkit.Bukkit.getPlayer(entry.playerId());
            if (isCarrierGone(carrier == null, carrier == null || !carrier.isOnline(),
                    carrier == null || carrier.isDead(),
                    carrier == null || carrier.getHealth() <= 0d)) {
                TekTruth.clearOne(entry.playerId());
            }
        }
    }

    /**
     * **携带者是否已离场**（纯函数 ⇒ 可离线单测）。
     *
     * <p>四个入参都是"已经算好的布尔"，把 {@code null} 检查拆在调用方
     * （测试因此不需要构造 {@code Player}）。
     * <p>④ 个条件**取或**：任何一条成立就清。★ 宁可多清不可漏清 ——
     * 漏清的代价是"层数残留"（用户报的正是这个），多清的代价只是"记分被提前归零"。
     * （"4 个条件取或" —— 离线 / 不在线 / 死亡 / 血量归零。）
     *
     * @param offline {@code Bukkit.getPlayer(id) == null}
     * @param notOnline {@code !player.isOnline()}
     * @param dead {@code player.isDead()}
     * @param healthZero {@code player.getHealth() <= 0}
     */
    static boolean isCarrierGone(boolean offline, boolean notOnline, boolean dead, boolean healthZero) {
        return offline || notOnline || dead || healthZero;
    }

    // ─────────── 真理 HUD（actionbar）───────────

    /**
     * **真理 HUD 的纯数据条目**（名字 + 层数；纯数据 ⇒ 离线单测不需要 {@code Player}）。
     */
    record HudEntry(String name, int stacks) { }

    /**
     * **刷新真理 HUD**（actionbar，每刻一次）。
     * <p>2026-10-31 需求：样式 {@code ◤真理◢ + 最近 3 个有真理层数的敌人的名字后 3 位 + 层数}；
     * 某个敌人的层数**大于 10** 时，头部「◤真理◢」与**这个人的名字**变成彩虹跳字
     * （复用 {@link TekRainbow}，相位每刻推进 ⇒ 颜色在字间流动）。
     */
    private void renderTruthHud(Player owner) {
        owner.sendActionBar(truthHud(collectHudEntries(owner), hudPhase++));
    }

    /**
     * **收集 HUD 条目**：同世界、存活、**敌对**、当前有真理的敌人，按距离升序取前
     * {@value #HUD_MAX_ENTRIES} 个。
     */
    private List<HudEntry> collectHudEntries(Player owner) {
        World ownerWorld = owner.getWorld();
        Location origin = owner.getLocation();
        List<Player> carriers = new ArrayList<>();
        for (TekTruth.Target target : TekTruth.snapshot()) {
            Player carrier = org.bukkit.Bukkit.getPlayer(target.playerId());
            if (carrier == null || !carrier.isOnline() || carrier.isDead() || carrier.getHealth() <= 0d) {
                continue;
            }
            if (ownerWorld == null || !ownerWorld.equals(carrier.getWorld())) {
                continue;
            }
            if (faction != null && !faction.isHostileTo(carrier.getUniqueId())) {
                continue;
            }
            carriers.add(carrier);
        }
        carriers.sort(Comparator.comparingDouble(carrier -> carrier.getLocation().distanceSquared(origin)));
        List<HudEntry> entries = new ArrayList<>();
        for (int i = 0; i < carriers.size() && i < HUD_MAX_ENTRIES; i++) {
            Player carrier = carriers.get(i);
            entries.add(new HudEntry(carrier.getName(), TekTruth.layersOf(carrier.getUniqueId())));
        }
        return entries;
    }

    /**
     * **名字最后 3 位**（按 code point 切，中文名字也按"字"算；不足 3 位返回全名；{@code null} ⇒ 空串）。
     */
    static String hudShortName(String name) {
        if (name == null || name.isEmpty()) {
            return "";
        }
        int[] codePoints = name.codePoints().toArray();
        int from = Math.max(0, codePoints.length - 3);
        return new String(codePoints, from, codePoints.length - from);
    }

    /** 该层数是否进入**彩虹跳字**档（需求：严格大于 {@value #HUD_RAINBOW_LAYERS}）。 */
    static boolean hudRainbowTier(int stacks) {
        return stacks > HUD_RAINBOW_LAYERS;
    }

    /**
     * **真理 HUD 的纯函数**（离线可测）：{@code ◤真理◢ 末影人 12层 ｜ 苦力怕 8层}。
     *
     * <p>规则（2026-10-31 需求逐条）：
     * <ol>
     *   <li>头部固定 {@code ◤真理◢}（金、加粗、不倾斜）；</li>
     *   <li>每个条目 = **名字最后 3 位** + 层数（{@code 12层}）；条目之间用灰色 {@code ｜} 分隔；</li>
     *   <li>**只要有一个条目层数 &gt; {@value #HUD_RAINBOW_LAYERS}**，头部变彩虹跳字；
     *       **该条目自己的名字**也变彩虹跳字，层数用红色警示；其余条目保持白色名字 + 金色层数；</li>
     *   <li>没有目标时显示灰色 {@code 无目标}（HUD 仍然可见，不会"整条消失"）。</li>
     * </ol>
     *
     * @param entries HUD 条目（可为 {@code null} / 空 ⇒ 空状态）
     * @param phase   彩虹跳字相位（调用方每刻推进 ⇒ 颜色流动）
     */
    static Component truthHud(List<HudEntry> entries, int phase) {
        boolean anyRainbow = false;
        if (entries != null) {
            for (HudEntry entry : entries) {
                if (entry != null && hudRainbowTier(entry.stacks())) {
                    anyRainbow = true;
                    break;
                }
            }
        }
        Component header = Component.text("◤真理◢", HUD_HEADER_COLOR, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false);
        Component hud = anyRainbow ? TekRainbow.animated(header, phase) : header;
        if (entries == null || entries.isEmpty()) {
            return hud.append(Component.text(" 无目标", HUD_SEP_COLOR)
                    .decoration(TextDecoration.ITALIC, false));
        }
        for (int i = 0; i < entries.size(); i++) {
            HudEntry entry = entries.get(i);
            if (entry == null) {
                continue;
            }
            hud = hud.append(i == 0
                    ? Component.text(" ")
                    : Component.text(" ｜ ").color(HUD_SEP_COLOR));
            Component name = Component.text(hudShortName(entry.name()), NamedTextColor.WHITE, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false);
            hud = hud.append(hudRainbowTier(entry.stacks())
                    ? TekRainbow.animated(name, phase)
                    : name);
            TextColor stackColor = hudRainbowTier(entry.stacks()) ? NamedTextColor.RED : HUD_HEADER_COLOR;
            hud = hud.append(Component.text(" " + entry.stacks() + "层", stackColor, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));
        }
        return hud;
    }

    // ─────────── 探针读口 ───────────

    /** 护盾是否刚给过（排障读口）。 */
    public boolean shieldActive() {
        return shieldGiven;
    }

    /**
     * **真理层数 → 环绕粒子颗数**（纯函数 ⇒ 可离线单测）。
     *
     * <p>三步（需求逐条）：
     * <ol>
     *   <li><b>层数封顶</b>：{@code min(实际层数, }{@value #TRUTH_ORBIT_MAX_LAYERS}{@code )}
     *       —— 需求"<b>当层数到达 10 就不再叠高</b>"；
     *       因为环的**高度**由颗数（逐颗抬高）决定 ⇒ 封住颗数 = 封住高度；</li>
     *   <li>每 {@value #LAYERS_PER_PARTICLE} 层画一颗；</li>
     *   <li>再过一道 {@value #MAX_ORBIT_PARTICLES} 的绝对上限（防止将来调参失控刷爆客户端）。</li>
     * </ol>
     *
     * <p>于是 {@code orbitsFor(10)} 与 {@code orbitsFor(50)} 得到**同一个值** —— 视觉上停在"10 层那么高"。
     * <p>负数按 0 处理（账本里不该有负数，但纯函数要自洽）。
     */
    public int orbitsFor(int layers) {
        int effectiveLayers = Math.min(Math.max(0, layers), TRUTH_ORBIT_MAX_LAYERS);
        return Math.min(MAX_ORBIT_PARTICLES, effectiveLayers / LAYERS_PER_PARTICLE);
    }

    /** 供子类/探针确认本组件已把依赖挂上（{@code null} 表示 start() 尚未跑）。 */
    RoleComponent dependencyProbe() {
        return energy;
    }

    /** 暴露给单测：真理特效的起始高度（需求 0.6 格）。 */
    static double truthOrbitBaseHeightForTest() {
        return TRUTH_ORBIT_BASE_HEIGHT;
    }

    /** 暴露给单测：每颗抬高量（层数越多环越高）。 */
    static double truthOrbitStepYForTest() {
        return ORBIT_STEP_Y;
    }

    /** 暴露给单测：叠高上限层数（层数到此不再叠高）。 */
    static int truthOrbitMaxLayersForTest() {
        return TRUTH_ORBIT_MAX_LAYERS;
    }

    /** 暴露给单测：多少层画一颗。 */
    static int layersPerParticleForTest() {
        return LAYERS_PER_PARTICLE;
    }
}
