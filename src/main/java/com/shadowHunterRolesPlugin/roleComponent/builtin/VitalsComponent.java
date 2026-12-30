package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.core.util.DamageUtil;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.DamageKind;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackModifiers;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.SustainedDamage;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 生命组件：生命 / 治疗 / 伤害的持有者（每角色实例一个）。
 *
 * <h2>状态归属</h2>
 * 生命的真值是 Bukkit 玩家属性（`player.getHealth()` / `Attribute.MAX_HEALTH`），属外部平台状态。
 * 本组件不复制一份生命字段（那会与真实生命值不同步，属"会撒谎的值"）。
 *
 * <h2>行为归属</h2>
 * clamp 策略（`min(当前 + amount, Attribute.MAX_HEALTH)`）的唯一实现，以及四个伤害原语
 * （伤害与生命只有一个持有者）。
 * <p>可以直调静态工具（如 {@code DamageUtil}）：它属真正外部（不依赖服务集、也不藏"谁提供能力"）。
 *
 * <h2>两个统一入口</h2>
 * <ul>
 *   <li>{@link #damage(Player, double)} / {@link #heal(Player, double)}：自己也是一种目标 ——
 *       传自己的 player 即"伤害 / 治疗自己"；</li>
 *   <li>不提供 `healSelf` / `healOther` / `damageSelf` / `damageOther` 四个组合入口
 *       （理由：组合爆炸 —— 将来加"群体治疗"还要再加方法）；</li>
 *   <li>`target` 类型 = {@link Player}（不是 `LivingEntity`）：与平台既有惯例一致，且只有 `Player`
 *       能保证找到角色实例。</li>
 * </ul>
 *
 * <h2>边界</h2>
 * `damage` / `heal` 只做结算：不投递回调 —— 受伤 / 受治疗由
 * {@code listener/hook/DamageHookListener} 在平台事件面派发给本组件的承受方订阅名单
 * （见 {@link #addDamagedListener(RoleComponent, Consumer)} /
 * {@link #addHealedListener(RoleComponent, Consumer)}）。
 *
 * <h2>击杀订阅面</h2>
 * 「玩家被玩家击杀」也由本组件广播（见 {@link #addPlayerKilledListener(RoleComponent, Consumer)}）：
 * 本组件是"死亡"这条链的终点（生命的唯一写入者），而**要发增益的是击杀者** ⇒ 投递对象 =
 * **击杀者那一侧的**本组件。检测与投递写在 {@code listener/hook/PlayerKilledHookListener}
 * （击杀者经原版 {@code LivingEntity#getKiller()} 定出）；本组件只持有名单与载荷。
 */
public class VitalsComponent extends RoleComponent {

    /**
     * 本组件的登记 id（知识归属：组件自己 —— 谁是什么 id 由谁说了算）。
     * <p>容器在装配期只读这个 id 与工厂（{@code Role.ComponentEntry}），不点名组件类。
     */
    public static final String ID = "vitals";

    /**
     * 玩家未装角色时的原版生命上限（= 既有实现里那个字面量 {@code 20} 的命名化）。
     * <p>它不是"角色配置"，而是平台基线：上限修饰符的值 = {@code cap - BASE_MAX_HEALTH}，
     * 因此本常量变则所有人的上限一起变 —— 只在这里出现一次，不得散落。
     */
    public static final double BASE_MAX_HEALTH = 20d;

    /**
     * 角色的生命上限（组件侧配置 · 占位值）。
     *
     * <p>真值应来自角色配置；本值是在「角色模板不再持有 HP/SanTE/Energy」之后，为不丢失既有行为
     * 而落的占位（可玩的 {@code Mikomako} 与 {@code red} 的声明值都是 40）。
     * 逐角色差异（见 {@link #applyHealthModifier} 的行为申报）需由组件侧配置另行恢复。
     *
     * <p><b>为什么常量落在组件而不是容器</b>：上限的持有权已归本组件（生命的唯一持有者）；
     * 落在容器会让"上限"重新出现两个持有者。
     */
    public static final double ROLE_HEALTH_CAP = 40d;

    /**
     * 本组件自己的上限修饰符键（自己的状态自己管）。
     *
     * <p><b>为什么键归本组件</b>：上限修饰符是本组件的状态（上限的唯一持有者就是本组件）；
     * 由本组件自持后，容器不必认识它。
     *
     * <p><b>键值逐字不变</b>（`"role_health_modifier"`）：既有的属性修饰符仍被同一个键识别与移除。
     */
    public static final NamespacedKey HEALTH_MODIFIER_KEY =
            KeyFactory.Registry.of("role_health_modifier");

    public VitalsComponent(String id, ComponentServicesPort services) {
        super(id, services);
    }

    /** 本组件的装配描述符（与技能/被动同规；不带栏位、无额外依赖）。 */
    public static final class Specification extends RoleComponent.Specification<VitalsComponent> {

        public Specification() {
            super("Vitals");
        }

        @Override
        public VitalsComponent create(String id, ComponentServicesPort services) {
            return new VitalsComponent(id, services);
        }
    }

    /**
     * 开始生效：把生命上限装到玩家身上（本组件自己实现）。
     *
     * <p><b>为什么放在 {@code start()} 而不是 {@code awake()}</b>：写上限是玩家可见的副作用，
     * 而 `awake()` 的契约是"不得改动任何玩家可见状态"，因此只能放这里。
     *
     * <p><b>时序安全性（已核）</b>：`start()` 由 `RoleInstance.activate()` 广播，而
     * `RoleManager.selectRole` 的次序是「构造（不可见）→ 清旧角色 → `activate()`」，
     * 因此本方法写入时旧实例已被清完，不会重新踩上「旧实例按共享键误伤新实例」那三条坑
     * （逐条：① 上限修饰符 ② 热键栏 ③ 同类型药水）。
     */
    @Override
    public void start() {
        Player target = self();
        if (target == null) {
            return;
        }
        applyHealthModifier(HEALTH_MODIFIER_KEY, ROLE_HEALTH_CAP);
        //就地读属性（同一读数，行为逐字不变）—— 写入经本组件（生命的唯一持有者）
        restoreFull(target);
    }

    /**
     * 停止生效：把生命上限修饰符摘下来（本组件自己回收自己的状态）。
     *
     * <p><b>时序</b>：`stop()` 由 `RoleInstance.clear()` 经 `triggerLifecycleStop()` 广播
     * （`clear()` 的既有语句，本组件不新增任何框架侧调用点），与"实例被销毁"同一时机、与既有行为逐字一致。
     *
     * <p>只移除本组件自己登记的那把键（值逐字不变），不会误伤别人的修饰符。
     */
    @Override
    public void stop() {
        Player target = self();
        if (target == null) {
            return;
        }
        removeHealthModifier(HEALTH_MODIFIER_KEY);
    }

    /** 本组件的"自己"（= 生命真值所在的那个玩家）。 */
    private Player self() {
        return svc().self().player();
    }

    // ───────────── 承受方订阅面（受伤 / 受治疗；SanTE 形状的监听器列表）─────────────

    /**
     * 一次受伤的载荷（record，不是接口）。
     *
     * <h2>为什么需要它</h2>
     * 一次受伤带两个值（来源玩家 / 已结算伤害量）；本组件的监听器列表用 JDK {@code Consumer}，
     * 需要一个载体把这两个值一起交出去（与 {@link PlayerKilledEvent} 同一理由）。
     *
     * <h2>语义</h2>
     * 本记录只承载值、不带任何行为：{@code source} 可为 {@code null}（非玩家源 —— 实现方必须自己判空）；
     * {@code amount} 已结算（只读：改它不影响结果）。
     */
    public record Damaged(Player source, double amount) {
    }

    /**
     * 一次受治疗的载荷（record，不是接口）。
     * <p>单值也用 record 而不是裸 {@code Double}：与 {@link Damaged} 同形（订阅面只有一种载荷形态），
     * 且字段有名（{@code amount}）—— lambda 参数带着语义，而不是一个裸数字。
     *
     * @param amount   实际治疗量
     * @param platform {@code true} = 来自原版 {@code EntityRegainHealthEvent}（自然恢复 / 再生药水 /
     *                 金苹果等）；{@code false} = 插件自己的 {@link #heal(Player, double)} 等入口。
     *                 伤害数字组件据此放行「原版单次 1 点恢复」，同时继续过滤插件自身每秒 1 点的恢复。
     */
    public record Healed(double amount, boolean platform) {
    }

    /**
     * **一次"我们系统发起"的伤害结算快照**（2026-11-14 新增，供伤害数字组件用）。
     *
     * <h2>与 {@link Damaged} 的分工</h2>
     * {@code Damaged} 来自**平台事件**（{@code EntityDamageEvent}）：覆盖面广（原版/其它插件也进），
     * 但**没有类型**，且 {@code amount} 是减免前的值，真伤还会被拆成 0.0001 + 静默扣血。
     * <p>本记录只从**本组件的伤害原语**里广播（{@code physicalDamage / trueDamage / explosionDamage /
     * projectileDamage / damage}），因此天然带得上 {@link DamageKind}，且两条数值都是"真的发生过"的：
     * <ul>
     *   <li>{@code intended} —— 进入结算的伤害量（已含受击方 {@code INCOMING_FINAL_RATIO}，未含护甲/抗性）；</li>
     *   <li>{@code dealt} —— **实际扣掉的血量**（结算前后生命差，含护甲 / 抗性 / 吸收的全部影响）。</li>
     * </ul>
     *
     * @param victim   被打的人（★ 载荷自带 ⇒ 订阅者不必靠"我是谁"猜受害者，
     *                 数字 / 提示永远挂在真正的受击方身上）
     * @param source   施加者（可为 {@code null}：无归属爆炸 / 环境）
     * @param kind     伤害类型
     * @param intended 进入结算的伤害量
     * @param dealt    实际扣血量（{@code >= 0}）
     * @param lethal   这一下是否把目标打到 {@code <= 0}
     * @param sustained 这一下是否处于<b>持续性口径</b>（2026-11-23 新增：源头跳伤用
     *                  {@code SustainedDamage.run(...)} 包住结算 ⇒ 此处为 {@code true}；
     *                  离散攻击 / 技能直击一律 {@code false}。消费者：「闪金」灵魂加成监听
     *                  据此跳过 DoT 每跳——见 {@code SeekGoldSlashPassive}）
     */
    public record Hit(Player victim, Player source, DamageKind kind, double intended, double dealt,
                      boolean lethal, boolean sustained) {
    }

    /**
     * 一条「结算快照」监听登记（与 {@link DamagedListener} 同形）。
     */
    public record HitListener(RoleComponent owner, Consumer<Hit> listener) {
    }

    /**
     * 一条受伤监听登记：{@code owner}（谁订阅）+ {@code listener}（怎么通知）成对持有
     * （与 {@link PlayerKilledListener} / {@code SanTEComponent.Listener} 同形）。
     *
     * <h2>为什么把 owner 一起登记</h2>
     * 投递纪律是「逐个经 {@code RoleInstance#deliverHook} 调用」：某个监听器抛异常时只隔离抛异常的
     * 那一个、其余照常收到。这条纪律需要每一条登记都知道自己属于哪个组件，而 {@code Consumer} 闭包
     * 没有身份 ⇒ 由注册方在 {@link #addDamagedListener(RoleComponent, Consumer)} 里显式给出。
     * <p>record 不是接口（不违反"不新增自定义接口"）。
     */
    public record DamagedListener(RoleComponent owner, Consumer<Damaged> listener) {
    }

    /**
     * 一条受治疗监听登记（与 {@link DamagedListener} 同形；受伤与受治疗是两条独立名单 ——
     * 订阅者只订阅自己关心的那一条，不再有"为实现接口而写的空 {@code onHealed}"）。
     */
    public record HealedListener(RoleComponent owner, Consumer<Healed> listener) {
    }

    /** 受伤监听名单 —— 顺序 = 添加先后（迭代序稳定，因此"按装配序通知"可复现）。 */
    private final List<DamagedListener> damagedListeners = new ArrayList<>();

    /** 受治疗监听名单（与 {@link #damagedListeners} 同规）。 */
    private final List<HealedListener> healedListeners = new ArrayList<>();

    /** 「结算快照」监听名单（与 {@link #damagedListeners} 同规）。 */
    private final List<HitListener> hitListeners = new ArrayList<>();

    /**
     * 添加「受伤监听」—— 唯一的订阅入口。
     *
     * <h2>投给谁、什么时候投</h2>
     * 名单挂在**本组件所属的那一个角色实例**上，通知的是**承受方那一侧**：该实例的玩家受伤时
     * （平台 {@code EntityDamageEvent} 已结算、未被取消），由 {@code listener/hook/DamageHookListener}
     * 逐条经 {@code RoleInstance#deliverHook} 投递 —— "先结算、后通知"（量已定，回调改不了）。
     * 写法（与 {@code SanTEComponent} 同形）：在订阅组件自己的 {@code start()} 里
     * <pre>{@code
     * VitalsComponent vitals = getComponent(VitalsComponent.class);
     * damagedEntry = vitals.addDamagedListener(this, event -> onDamaged(event.source(), event.amount()));
     * }</pre>
     * 并在 {@code stop()} 里用 {@link #removeDamagedListener(DamagedListener)} 成对移除。
     *
     * <h2>幂等与移除</h2>
     * 同一 {@code owner} + 同一 {@code listener} 重复添加不重复登记；{@code owner} 或 {@code listener}
     * 为 {@code null} 则忽略（回 {@code null}）。返回值 = 本次登记对应的 {@link DamagedListener}，
     * 撤销时按引用移除（{@code Consumer} 闭包没有身份标识，"按身份移除"在类型上不可表达）。
     */
    public DamagedListener addDamagedListener(RoleComponent owner, Consumer<Damaged> listener) {
        if (owner == null || listener == null) {
            return null;
        }
        DamagedListener entry = new DamagedListener(owner, listener);
        if (!damagedListeners.contains(entry)) {
            damagedListeners.add(entry);
        }
        return entry;
    }

    /**
     * 添加「受治疗监听」—— 唯一的订阅入口（与 {@link #addDamagedListener(RoleComponent, Consumer)} 同规；
     * 载荷 = {@link Healed}，平台 {@code EntityRegainHealthEvent} 结算后投递）。
     */
    public HealedListener addHealedListener(RoleComponent owner, Consumer<Healed> listener) {
        if (owner == null || listener == null) {
            return null;
        }
        HealedListener entry = new HealedListener(owner, listener);
        if (!healedListeners.contains(entry)) {
            healedListeners.add(entry);
        }
        return entry;
    }

    /**
     * 移除受伤监听（按引用相等；不在名单里则 no-op 且返回 {@code false}）——
     * 调用方必须持有同一个 {@link DamagedListener} 实例（把
     * {@link #addDamagedListener(RoleComponent, Consumer)} 的返回值存进私有字段即可）。
     */
    public boolean removeDamagedListener(DamagedListener entry) {
        return entry != null && damagedListeners.remove(entry);
    }

    /** 移除受治疗监听（与 {@link #removeDamagedListener(DamagedListener)} 同规）。 */
    public boolean removeHealedListener(HealedListener entry) {
        return entry != null && healedListeners.remove(entry);
    }

    /** 当前受伤监听数（诊断读口；供探针与运行级取证使用）。 */
    public int damagedListenerCount() {
        return damagedListeners.size();
    }

    /** 当前受治疗监听数（诊断读口；与 {@link #damagedListenerCount()} 同规）。 */
    public int healedListenerCount() {
        return healedListeners.size();
    }

    /**
     * 逐个把受伤登记交给调用方（"逐监听器故障隔离"的承载面）—— 投递方（
     * {@code listener/hook/DamageHookListener}）用它把每一条套进
     * {@code RoleInstance#deliverHook}：某个监听器抛异常时只隔离那一个、其余照常收到。
     * <p>本方法不替调用方做派发决策，只提供遍历。遍历前对名单取快照（{@code List.copyOf}）⇒
     * 遍历途中添加 / 移除监听器既不抛 {@code ConcurrentModificationException}，也不影响本趟。
     */
    public void forEachDamagedListener(Consumer<DamagedListener> action) {
        if (action == null) {
            return;
        }
        for (DamagedListener entry : List.copyOf(damagedListeners)) {
            action.accept(entry);
        }
    }

    /** 逐个把受治疗登记交给调用方（与 {@link #forEachDamagedListener(Consumer)} 同规）。 */
    public void forEachHealedListener(Consumer<HealedListener> action) {
        if (action == null) {
            return;
        }
        for (HealedListener entry : List.copyOf(healedListeners)) {
            action.accept(entry);
        }
    }

    /**
     * 通知全部受伤监听（一趟直调）。
     * <p><b>生产路径不走它</b>：真实投递在 {@code listener/hook/DamageHookListener} 里，
     * 逐条经 {@code RoleInstance#deliverHook}（"逐监听器故障隔离"的唯一实现点）。本方法的存在理由是
     * 给"没有容器"的离线单元测试一条与生产同源的派发路径。
     * <p>与 {@code SanTEComponent#notifyListeners} 同规：逐条 try/catch，某个监听器抛异常时只记日志并继续。
     * <p><b>不是第二条变更通道</b>：本方法只读名单并调监听器，不改任何状态、不产生事件。
     */
    public void notifyDamagedListeners(Damaged event) {
        if (event == null) {
            return;
        }
        forEachDamagedListener(entry -> {
            try {
                entry.listener().accept(event);
            } catch (RuntimeException listenerFailure) {
                LOG.warning("[vitals] damaged listener failed (owner=" + entry.owner().getId() + "): "
                        + listenerFailure);
            }
        });
    }

    /** 通知全部受治疗监听（与 {@link #notifyDamagedListeners(Damaged)} 同规）。 */
    public void notifyHealedListeners(Healed event) {
        if (event == null) {
            return;
        }
        forEachHealedListener(entry -> {
            try {
                entry.listener().accept(event);
            } catch (RuntimeException listenerFailure) {
                LOG.warning("[vitals] healed listener failed (owner=" + entry.owner().getId() + "): "
                        + listenerFailure);
            }
        });
    }

    // ───────────── 「结算快照」订阅面（2026-11-14 新增；给伤害数字组件用）─────────────

    /**
     * 添加「结算快照」监听 —— 唯一的订阅入口（与 {@link #addDamagedListener} 同规）。
     * <p>**只在本组件的伤害原语里广播**（不走平台事件）：因此带得上类型与"实际扣血量"。
     * <p>注：这是**第二条**受伤通道，与 {@link #addDamagedListener} 并存 ——
     * 前者是"我们系统结算了什么"，后者是"平台结算了什么"；两者语义不同，都会触发。
     */
    public HitListener addHitListener(RoleComponent owner, Consumer<Hit> listener) {
        if (owner == null || listener == null) {
            return null;
        }
        HitListener entry = new HitListener(owner, listener);
        if (!hitListeners.contains(entry)) {
            hitListeners.add(entry);
        }
        return entry;
    }

    /** 移除「结算快照」监听（按引用相等；不在名单里则 no-op）。 */
    public boolean removeHitListener(HitListener entry) {
        return entry != null && hitListeners.remove(entry);
    }

    /** 当前「结算快照」监听数（诊断读口）。 */
    public int hitListenerCount() {
        return hitListeners.size();
    }

    /** 逐个把「结算快照」监听交给调用方（与 {@link #forEachDamagedListener} 同规）。 */
    public void forEachHitListener(Consumer<HitListener> action) {
        if (action == null) {
            return;
        }
        for (HitListener entry : List.copyOf(hitListeners)) {
            action.accept(entry);
        }
    }

    /** 通知全部「结算快照」监听（逐条 try/catch；与 {@link #notifyDamagedListeners} 同规）。 */
    public void notifyHitListeners(Hit event) {
        if (event == null) {
            return;
        }
        forEachHitListener(entry -> {
            try {
                entry.listener().accept(event);
            } catch (RuntimeException listenerFailure) {
                LOG.warning("[vitals] hit listener failed (owner=" + entry.owner().getId() + "): "
                        + listenerFailure);
            }
        });
    }

    /**
     * 伤害原语的统一收尾：只对**玩家**受击广播一次快照（角色组件只存在于玩家身上）。
     * <p>{@code dealt <= 0} 不广播（被完全吸收 / 无敌 / 已死亡）："扣了 0 血"没有显示价值。
     *
     * <p>★★ <b>广播投递到受击方</b>：调用 `vitals.physicalDamage(victim, …)` 的 `vitals`
     * 是**攻击方**的组件实例。若在 `this` 上通知，订阅者（伤害数字等）拿到的"自己"
     * 就是出手的人 ⇒ 数字会挂在攻击者头上（2026-11-14 实测：Lin 打人完全看不到数字，
     * 因为数字生成在自己身体里）。因此这里按受害者 UUID 取**他自己的** `VitalsComponent`
     * 再通知；取不到（受害者没有角色实例）或自伤时退回本实例。
     */
    private void broadcastHit(LivingEntity victim, LivingEntity source, DamageKind kind,
                              double intended, double dealt) {
        if (!(victim instanceof Player victimPlayer) || dealt <= 0d) {
            return;
        }
        Hit event = new Hit(victimPlayer, source instanceof Player player ? player : null, kind,
                intended, dealt, victimPlayer.getHealth() <= 0d, SustainedDamage.isSustained());
        VitalsComponent victimVitals = of(victimPlayer.getUniqueId());
        if (victimVitals != null) {
            if (victimVitals != this) {
                victimVitals.notifyHitListeners(event);
            } else {
                notifyHitListeners(event);
            }
            return;
        }
        //★ 2026-11-14：受害者没有角色实例（非选取阵营 / 未选角色）时也要显示数字。
        //  原逻辑会退回攻击方实例 ⇒ 数字挂到出手的人身上；现在统一走无组件兜底。
        DamageNumberComponent.showExternalHit(victimPlayer,
                source instanceof Player player ? player : null, kind, dealt,
                victimPlayer.getHealth() <= 0d);
    }

    /**
     * **绕过本组件原语的伤害补广播**：`DamageUtil.dealtXxx(...)` 被直接调用时（例：震颤系的
     * 无归属爆炸 {@code dealtExplosionDamageUnattributed}），调用方补一次快照 ⇒ 伤害数字不漏。
     *
     * <p>与私有 {@link #broadcastHit} 的差别：这里**只投给受害者**（调用方不是本组件实例，
     * 没有"自己的名单"可退），因此找不到受害者的 `VitalsComponent` 时就静默丢弃。
     *
     * @param victim   受击者（非玩家 ⇒ 丢弃；角色组件只存在于玩家身上）
     * @param source   伤害来源（非玩家 ⇒ 数字没有"从哪来"的方向，按空源处理）
     * @param kind     伤害类型（数字的颜色 / 符号由它决定；{@code null} ⇒ 丢弃）
     * @param intended 结算前的意图伤害（只用于"破甲前"的对比展示）
     * @param dealt    实际扣血量（{@code <= 0} ⇒ 丢弃）
     */
    public static void broadcastExternalHit(LivingEntity victim, LivingEntity source, DamageKind kind,
                                            double intended, double dealt) {
        broadcastExternalHit(victim, source, kind, intended, dealt,
                victim instanceof Player player && player.getHealth() <= 0d);
    }

    /**
     * 同 {@link #broadcastExternalHit(LivingEntity, LivingEntity, DamageKind, double, double)}，
     * 但由调用方给出**致死判定**（原版弹射物事件发生在扣血之前，不能等 {@code getHealth()<=0}）。
     */
    public static void broadcastExternalHit(LivingEntity victim, LivingEntity source, DamageKind kind,
                                            double intended, double dealt, boolean lethal) {
        if (!(victim instanceof Player victimPlayer) || kind == null || dealt <= 0d) {
            return;
        }
        VitalsComponent victimVitals = of(victimPlayer.getUniqueId());
        if (victimVitals == null) {
            //无角色受击者：走无组件兜底（Lethe 箭矢 / 震颤爆炸等非选取阵营玩家也能看到数字）
            DamageNumberComponent.showExternalHit(victimPlayer,
                    source instanceof Player player ? player : null, kind, dealt, lethal);
            return;
        }
        victimVitals.notifyHitListeners(new Hit(victimPlayer,
                source instanceof Player player ? player : null, kind,
                intended, dealt, lethal, SustainedDamage.isSustained()));
    }

    /**
     * 按玩家 UUID 取他的 `VitalsComponent`（与 {@code SanTEComponent#of} 同一个查法：
     * 插件 → 角色实例 → 组件注册表）。
     *
     * @return 没有角色实例 / 组件未装配 ⇒ {@code null}
     */
    private static VitalsComponent of(UUID target) {
        if (target == null) {
            return null;
        }
        ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
        if (plugin == null) {
            return null;
        }
        RoleInstance instance = plugin.roleInstanceOf(target);
        if (instance == null) {
            return null;
        }
        RoleComponent component = instance.componentRegistry().getById(ID);
        return component instanceof VitalsComponent vitals ? vitals : null;
    }

    // ───────────── 两个统一入口（结算；含伤害类型与钩子）─────────────

    /**
     * 造成伤害（按 {@link DamageKind} 选原语；含 {@link DamageUtil} 击杀归属与守卫）。
     * <p>语义：{@code victim = target}、{@code source = 本组件所属玩家}；走既有 {@code DamageUtil}
     * 路径，与合并前逐字等价（{@code PHYSICAL} → {@code dealtPhysicalDamage}；
     * {@code TRUE} → {@code dealtTrueDamage}；{@code EXPLOSION} → {@code dealtExplosionDamage}；
     * {@code PROJECTILE} → {@code dealtProjectileDamage}）。
     * <p><b>本入口只负责结算</b>：它不自己投递回调 —— 承受方的受伤订阅
     * （{@link #addDamagedListener(RoleComponent, Consumer)}）由 {@code listener/hook/DamageHookListener}
     * 在平台事件（{@code EntityDamageEvent}）里按目标实例派发
     * （这样"一切真实伤害"都触发，而不只是走本入口的那部分）。
     * <p>用法（四例）：{@code damage(self(), 5, DamageKind.TRUE)}（对自己，真伤）/
     * {@code damage(otherPlayer, 14, DamageKind.PHYSICAL)}（对他人，物伤）/
     * {@code damage(otherPlayer, 12, DamageKind.EXPLOSION)}（爆炸：受爆炸保护减免）/
     * {@code damage(otherPlayer, 6, DamageKind.PROJECTILE)}（弹射物：受弹射物保护减免）。
     *
     * @param target 承受方玩家（可为自己）
     * @param amount 伤害量
     * @param kind   伤害类型（{@link DamageKind#PHYSICAL} / {@link DamageKind#TRUE} /
     *               {@link DamageKind#EXPLOSION} / {@link DamageKind#PROJECTILE}）
     */
    public void damage(Player target, double amount, DamageKind kind) {
        if (target == null || kind == null) {
            return;
        }
        double dealt = 0d;
        switch (kind) {
            case PHYSICAL -> dealt = DamageUtil.dealtPhysicalDamage(target, self(), amount);
            case TRUE -> dealt = DamageUtil.dealtTrueDamage(target, self(), amount);
            case EXPLOSION -> dealt = DamageUtil.dealtExplosionDamage(target, self(), amount);
            case PROJECTILE -> dealt = DamageUtil.dealtProjectileDamage(target, self(), amount);
        }
        broadcastHit(target, self(), kind, amount, dealt);
    }

    /**
     * 两参签名的兼容入口（保留不破公开面）：逐字等价于
     * {@code damage(target, amount, DamageKind.TRUE)}。
     * <p>保留理由：它已作为公开面发布，删它属 API 收缩；而它的语义（真伤）与 {@code TRUE}
     * 完全一致，委托即可，没有第二套实现。
     *
     * @deprecated 改用 {@link #damage(Player, double, DamageKind)}（显式写出伤害类型）。
     */
    @Deprecated
    public void damage(Player target, double amount) {
        damage(target, amount, DamageKind.TRUE);
    }

    /**
     * 治疗（内部按目标自己的最大生命 clamp）。
     * <p>语义：{@code target} 可为自己（= {@link #heal(double)} 的行为，clamp 语义不变）或他人。
     * <p><b>本入口只负责结算</b>：承受方的受治疗订阅
     * （{@link #addHealedListener(RoleComponent, Consumer)}）由
     * {@code listener/hook/DamageHookListener} 在平台事件（{@code EntityRegainHealthEvent}）里派发。
     * <p>用法（两例）：{@code heal(self(), 4)}（对自己）/ {@code heal(otherPlayer, 4)}（对他人）。
     *
     * @param target 受治疗方玩家（可为自己）
     * @param amount 治疗量
     */
    public void heal(Player target, double amount) {
        if (target == null) {
            return;
        }
        double before = target.getHealth();
        double newHealth = Math.min(before + amount,
                target.getAttribute(Attribute.MAX_HEALTH).getValue());
        target.setHealth(newHealth);
        //★ 2026-11-14：`setHealth` 不触发原版 RegainHealthEvent ⇒ 这里补一次"实际治疗量"广播
        //  （两个通道互斥：走 setHealth 的不会再有事件，走事件的也不经过本方法，不会重复）
        double healed = Math.max(0d, target.getHealth() - before);
        if (healed > 0d) {
            //★ 同 broadcastHit 的口径：投递到**被治疗者**的实例（否则数字挂在治疗者头上）
            VitalsComponent healedVitals = of(target.getUniqueId());
            if (healedVitals != null && healedVitals != this) {
                healedVitals.notifyHealedListeners(new Healed(healed, false));
            } else {
                notifyHealedListeners(new Healed(healed, false));
            }
        }
    }

    // ───────────── 单参入口（= target 为自己）─────────────

    //本方法保留为本组件自己的公开口：消费者直接持有强类型 VitalsComponent 调它（与 heal(Player, double) 同源）。

    /**
     * 治疗自己（内部按最大生命 clamp）—— 与 {@link #heal(Player, double)} 同源。
     */
    public void heal(double amount) {
        heal(self(), amount);
    }

    /**
     * 恢复满血（把当前生命置为 {@code Attribute.MAX_HEALTH} 的当前值）。
     * <p>语义 = 激活期「把新上限就地应用给当前生命」那一步（原实现直接调 Bukkit 的 {@code setHealth}，
     * 生命的写入点越过了组件）。现收进本组件：生命的一切写入（治疗 / 恢复满血 / 伤害）
     * 只有本组件一个持有者。
     * <p>读的是属性当前值（而非角色模板声明值），与既有行为逐字一致：上限的修改由调用方
     * 在此之前经 {@code AttributeModifier} 施加，本入口只负责"读到什么就设成什么"。
     * @param target 目标玩家；{@code null} 则无操作
     */
    public void restoreFull(Player target) {
        if (target == null) {
            return;
        }
        target.setHealth(target.getAttribute(Attribute.MAX_HEALTH).getValue());
    }

    /**
     * 角色的生命上限修饰符（= 既有 {@code role_health_modifier}）—— 由本组件负责施加与移除。
     *
     * <p><b>为什么归本组件</b>：本组件的职责是「生命的一切写入与上限」。原先这一段住在
     * {@code RoleInstance#activate()} 里、且上限值取自角色模板（当时写作"模板上限 − 20"）；
     * 角色模板不再持有生命上限后，若把常量留在容器侧，上限的持有权就仍在容器，与已定的
     * 「上限归组件」相反。故连键带应用/移除一起收进本组件。
     *
     * <p><b>作用对象 = 本组件自己的玩家</b>（{@link #self()}）—— 不接 {@code Player} 参数：
     * 上限永远只作用在"本实例的那个玩家"身上，传入可变目标会开一个「给别人的上限加修正」的口子
     * （既有调用点也只传 {@code player} 且从不传别人）。
     *
     * <p><b>值语义（与既有行为逐字相同）</b>：{@code mod = cap - BASE_MAX_HEALTH}，
     * 口径 = {@code ADD_NUMBER} 加在上限上；{@code BASE_MAX_HEALTH} = 玩家未装角色时的原版上限
     * （既有实现里那个字面量 {@code 20} 就是它的旧写法，现在给它一个名字）。
     *
     * <p><b>一处已变更的行为（如实申报）</b>：上限值不再来自角色模板。可玩的三个角色里
     * {@code Mikomako}=40 / {@code red}=40 / {@code selfUpdateExample}=20；统一取
     * {@link #ROLE_HEALTH_CAP} 后，前两者行为逐字不变，而 {@code selfUpdateExample} 的 {@code mod}
     * 由 {@code 0} 变为 {@code 20}（满血 20 → 40）。该角色是演示角色（唯一目的 = 给「组件可请求
     * 重绘」一个生产使用点），故按「统一上限」处理；若日后要恢复逐角色上限，须由组件侧配置
     * 重新引入（不得回到角色模板字段）。
     *
     * @param key 上限修饰符的键（容器侧经平台 keys 生成，与既有实现同一个键名）
     * @param cap 角色生命上限（当前 = {@link #ROLE_HEALTH_CAP}）
     */
    public void applyHealthModifier(NamespacedKey key, double cap) {
        Player target = self();
        if (target == null || key == null) {
            return;
        }
        AttributeModifier am = new AttributeModifier(
                key,
                cap - BASE_MAX_HEALTH,
                AttributeModifier.Operation.ADD_NUMBER
        );
        target.getAttribute(Attribute.MAX_HEALTH).removeModifier(am);
        target.getAttribute(Attribute.MAX_HEALTH).addModifier(am);
    }

    /**
     * 移除角色的生命上限修饰符（= 既有 {@code RoleInstance#clear()} 里那一处）。
     *
     * <p>与 {@link #applyHealthModifier} 同属「上限」这一件事，一并归本组件，
     * 使「上限的施加与撤销」不再分散在容器与本组件两处。
     */
    public void removeHealthModifier(NamespacedKey key) {
        Player target = self();
        if (target == null || key == null) {
            return;
        }
        target.getAttribute(Attribute.MAX_HEALTH).removeModifier(key);
    }

    // ───────────── 八个伤害原语（四种类型 × 带/不带击退；与生命同属本组件）─────────────

    /** 真实伤害（无视护甲；先由物理伤害补写击杀归属）。 */
    public void trueDamage(LivingEntity victim, LivingEntity source, double amount) {
        double intended = applyIncomingFinalRatio(victim, amount, AttackPower.Kind.TRUE);
        double dealt = DamageUtil.dealtTrueDamage(victim, source, intended);
        broadcastHit(victim, source, DamageKind.TRUE, intended, dealt);
    }

    /**
     * **原始真实伤害**（2026-11-20 需求：SanTE 归零惩罚的每跳真伤豁免受击方倍率）。
     *
     * <p>与 {@link #trueDamage(LivingEntity, LivingEntity, double)} 逐字同构 —— PDC 记账 /
     * 清无敌帧 / 伤害数字广播全保留 —— 唯一差别：**跳过受击方最终结算倍率**
     * （{@code applyIncomingFinalRatio}）。语义 = <b>系统自伤不吃受击方修正</b>：
     * 惩罚跳的大小由惩罚组件自己钉死（默认每次 10% 最大生命），不随受害者身上的
     * 破甲 / 增伤条目漂移；其它来源的真伤仍走 {@link #trueDamage}，照常吃到倍率。
     */
    public void trueDamageUnscaled(LivingEntity victim, LivingEntity source, double amount) {
        double dealt = DamageUtil.dealtTrueDamage(victim, source, amount);
        broadcastHit(victim, source, DamageKind.TRUE, amount, dealt);
    }

    /** 真实伤害 + 击退强度。 */
    public void trueDamage(LivingEntity victim, LivingEntity source, double amount, double knockbackStrength) {
        double intended = applyIncomingFinalRatio(victim, amount, AttackPower.Kind.TRUE);
        double dealt = DamageUtil.dealtTrueDamage(victim, source, intended, knockbackStrength);
        broadcastHit(victim, source, DamageKind.TRUE, intended, dealt);
    }

    /** 物理伤害（走护甲/减伤）。 */
    public void physicalDamage(LivingEntity victim, LivingEntity source, double amount) {
        double intended = applyIncomingFinalRatio(victim, amount, AttackPower.Kind.PHYSICAL);
        double dealt = DamageUtil.dealtPhysicalDamage(victim, source, intended);
        broadcastHit(victim, source, DamageKind.PHYSICAL, intended, dealt);
    }

    /** 物理伤害 + 击退强度。 */
    public void physicalDamage(LivingEntity victim, LivingEntity source, double amount, double knockbackStrength) {
        double intended = applyIncomingFinalRatio(victim, amount, AttackPower.Kind.PHYSICAL);
        double dealt = DamageUtil.dealtPhysicalDamage(victim, source, intended, knockbackStrength);
        broadcastHit(victim, source, DamageKind.PHYSICAL, intended, dealt);
    }

    /**
     * 爆炸伤害（2026-10-31 新增）：走原版 {@code minecraft:explosion} 伤害类型。
     * <p>与 {@link #physicalDamage} 的差别：护甲 + **爆炸保护**按原版伤害类型标签减免，
     * 死亡信息为爆炸口径；伤害源携带施加者，结算前清无敌帧。
     */
    public void explosionDamage(LivingEntity victim, LivingEntity source, double amount) {
        double intended = applyIncomingFinalRatio(victim, amount, AttackPower.Kind.EXPLOSION);
        double dealt = DamageUtil.dealtExplosionDamage(victim, source, intended);
        broadcastHit(victim, source, DamageKind.EXPLOSION, intended, dealt);
    }

    /** 爆炸伤害 + 击退强度。 */
    public void explosionDamage(LivingEntity victim, LivingEntity source, double amount, double knockbackStrength) {
        double intended = applyIncomingFinalRatio(victim, amount, AttackPower.Kind.EXPLOSION);
        double dealt = DamageUtil.dealtExplosionDamage(victim, source, intended, knockbackStrength);
        broadcastHit(victim, source, DamageKind.EXPLOSION, intended, dealt);
    }

    /**
     * 弹射物伤害（2026-10-31 新增）：走原版 {@code minecraft:arrow} 伤害类型。
     * <p>与 {@link #physicalDamage} 的差别：护甲 + **弹射物保护**按原版伤害类型标签减免，
     * 死亡信息为弹射物口径；伤害源携带施加者，结算前清无敌帧。
     */
    public void projectileDamage(LivingEntity victim, LivingEntity source, double amount) {
        double intended = applyIncomingFinalRatio(victim, amount, AttackPower.Kind.PROJECTILE);
        double dealt = DamageUtil.dealtProjectileDamage(victim, source, intended);
        broadcastHit(victim, source, DamageKind.PROJECTILE, intended, dealt);
    }

    /** 弹射物伤害 + 击退强度。 */
    public void projectileDamage(LivingEntity victim, LivingEntity source, double amount, double knockbackStrength) {
        double intended = applyIncomingFinalRatio(victim, amount, AttackPower.Kind.PROJECTILE);
        double dealt = DamageUtil.dealtProjectileDamage(victim, source, intended, knockbackStrength);
        broadcastHit(victim, source, DamageKind.PROJECTILE, intended, dealt);
    }

    /**
     * **受击方最终结算倍率**（震颤的破甲 / 护甲增幅）：
     * 在攻击方公式已经算完之后，对"这个受害者"再乘一次；没有修正时原样返回。
     */
    private static double applyIncomingFinalRatio(LivingEntity victim, double amount, AttackPower.Kind kind) {
        if (victim == null || amount <= 0d) {
            return amount;
        }
        double ratio = AttackModifiers.incomingFinalRatio(victim.getUniqueId(), kind);
        return ratio == 1d ? amount : amount * ratio;
    }

    // ───────────── 击杀订阅面（玩家被玩家击杀）─────────────

    /**
     * 「玩家被玩家击杀」的载荷（**自定义 Bukkit 事件**）—— 订阅者（JDK {@code Consumer}）收到的那一个对象。
     *
     * <h2>为什么用事件承载</h2>
     * 一次击杀天然带四个值（两个玩家引用 + 两个角色 id），摊成四个入参就没法塞进一个 {@code Consumer}；
     * 用事件承载则一次交清，访问器名也沿用 Bukkit 惯例（{@code getKiller()} / {@code getVictim()}）。
     *
     * <h2>它<b>不</b>进 Bukkit 事件总线（与工程口径一致）</h2>
     * 本插件**不再发布 Bukkit 事件**（组件自己的监听器列表是唯一的变更通道）⇒ 本对象只经
     * {@link #addPlayerKilledListener(RoleComponent, Consumer)} 的名单直接交给订阅者，
     * **不会**被 {@code Bukkit.getPluginManager().callEvent(...)} 广播；{@link #getHandlers()} 那条
     * HandlerList 因此空转（留着只是让它仍是一个合法的 {@code Event}）。若日后确要"供别的插件监听"，
     * 那是「发布平台事件」这个决定本身，得另行裁定 —— 不在这里顺手 callEvent。
     *
     * <h2>字段口径</h2>
     * <ul>
     *   <li>{@code killer} —— 原版 {@code getKiller()} 定出的击杀者（本系统无来源伤害由
     *       {@code DamageUtil} 施加前用 {@code setKiller} 补写，原版玩家伤害原版自己会记）；</li>
     *   <li>{@code victim} —— 死者（{@code PlayerDeathEvent} 的承受方，取值时其角色实例尚未被清）；</li>
     *   <li>{@code killerRoleId} —— 击杀者当时所装角色的登记 id（如 {@code "red"}）；</li>
     *   <li>{@code victimRoleId} —— 被杀者当时所装角色的 id；被杀者当时**没有**角色则为 {@code null}。</li>
     * </ul>
     * 四个字段一律不可变、且没有 setter（要改口径就在生产处改，不在载荷上开写口）。
     */
    public static final class PlayerKilledEvent extends Event {

        /** 本事件的 HandlerList（只为满足 {@link Event} 的抽象面；本事件不上总线，故它空转）。 */
        private static final HandlerList HANDLERS = new HandlerList();

        private final Player killer;
        private final Player victim;
        private final String killerRoleId;
        private final String victimRoleId;

        /**
         * @param killer       击杀者（不得为 {@code null} —— 没有击杀者就不会产生本事件）
         * @param victim       被杀者（不得为 {@code null}）
         * @param killerRoleId 击杀者所装角色的 id
         * @param victimRoleId 被杀者所装角色的 id；被杀者无角色时为 {@code null}
         */
        public PlayerKilledEvent(Player killer, Player victim, String killerRoleId, String victimRoleId) {
            this.killer = killer;
            this.victim = victim;
            this.killerRoleId = killerRoleId;
            this.victimRoleId = victimRoleId;
        }

        /** 击杀者（原版 {@code getKiller()} 定出，本系统无来源伤害由 {@code DamageUtil} 补写）。 */
        public Player getKiller() {
            return killer;
        }

        /** 被杀者。 */
        public Player getVictim() {
            return victim;
        }

        /** 击杀者所装角色的登记 id。 */
        public String getKillerRoleId() {
            return killerRoleId;
        }

        /** 被杀者所装角色的登记 id；被杀者当时无角色则为 {@code null}。 */
        public String getVictimRoleId() {
            return victimRoleId;
        }

        @Override
        public HandlerList getHandlers() {
            return HANDLERS;
        }

        /** 与 {@link #getHandlers()} 同源（Bukkit 事件类的惯例；本事件不上总线，故当前无消费者）。 */
        public static HandlerList getHandlerList() {
            return HANDLERS;
        }
    }

    /**
     * 一条击杀监听登记：{@code owner}（谁订阅）+ {@code listener}（怎么通知）成对持有
     * （与 {@link EnergyComponent.Listener} / {@link SanTEComponent.Listener} 同形）。
     *
     * <h2>为什么把 owner 一起登记</h2>
     * 投递纪律是「逐个经 {@code RoleInstance#deliverHook} 调用」：某个监听器抛异常时只隔离抛异常的
     * 那一个、其余照常收到。这条纪律需要每一条登记都知道自己属于哪个组件，而 {@code Consumer} 闭包
     * 没有身份 ⇒ 由注册方在 {@link #addPlayerKilledListener(RoleComponent, Consumer)} 里显式给出。
     * <p>record 不是接口（不违反"不新增自定义接口"）。
     */
    public record PlayerKilledListener(RoleComponent owner, Consumer<PlayerKilledEvent> listener) {
    }

    /** 击杀监听名单 —— 顺序 = 添加先后（迭代序稳定，因此"按装配序通知"可复现）。 */
    private final List<PlayerKilledListener> playerKilledListeners = new ArrayList<>();

    /** 逐条故障隔离的日志（与 SanTE 组件同规：报出是谁抛了）。 */
    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger("ShadowHunterRoles.vitals");

    /**
     * 添加「击杀监听」—— 唯一的订阅入口。
     *
     * <h2>投给谁（本挂载点最容易误解的一点）</h2>
     * 名单挂在**本组件所属的那一个角色实例**上，而投递对象 = **击杀者那一侧**的本组件：
     * 击杀者 K 杀了人 ⇒ 通知的是 **K 自己实例**里的这条名单（不是死者的）。
     * 因此"杀人就给自己增益"的写法是：在**击杀者角色**的组件里（通常在它自己的 {@code start()} 里）
     * <pre>{@code
     * VitalsComponent vitals = getComponent(VitalsComponent.class);
     * killedEntry = vitals.addPlayerKilledListener(this, event -> {
     *     if (event.getKiller() != self()) return;     // 双保险：本名单只会在"我是击杀者"时被通知
     *     heal(4);                                     // 例：击杀回血
     * });
     * }</pre>
     * （被杀者一侧不会收到：那个实例在同一个 tick 里就被 {@code PlayerListener#onPlayerDeath} 清掉了，
     * 通知它没有意义；"我被谁杀了"请自行挂 {@code PlayerDeathEvent}。）
     *
     * <h2>时机与线程</h2>
     * 投递发生在 {@code PlayerDeathEvent}（主线程、优先级 {@code LOWEST} ⇒ 早于清角色）里，
     * 每次击杀**恰好一次**（自杀 / 无击杀者 / 击杀者无角色 / 击杀者不是玩家都不产生通知）。
     *
     * <h2>幂等与移除</h2>
     * 同一 {@code owner} + 同一 {@code listener} 重复添加不重复登记；{@code owner} 或 {@code listener}
     * 为 {@code null} 则忽略（回 {@code null}）。返回值 = 本次登记对应的 {@link PlayerKilledListener}，
     * 需要撤销时把它存进私有字段、用 {@link #removePlayerKilledListener(PlayerKilledListener)} 按引用移除
     * （{@code Consumer} 闭包没有身份标识，故"按身份移除"在类型上不可表达）。
     */
    public PlayerKilledListener addPlayerKilledListener(RoleComponent owner, Consumer<PlayerKilledEvent> listener) {
        if (owner == null || listener == null) {
            return null;
        }
        PlayerKilledListener entry = new PlayerKilledListener(owner, listener);
        if (!playerKilledListeners.contains(entry)) {
            playerKilledListeners.add(entry);
        }
        return entry;
    }

    /**
     * 移除击杀监听（按引用相等；不在名单里则 no-op 且返回 {@code false}）——
     * 调用方必须持有同一个 {@link PlayerKilledListener} 实例（把
     * {@link #addPlayerKilledListener(RoleComponent, Consumer)} 的返回值存进私有字段即可）。
     */
    public boolean removePlayerKilledListener(PlayerKilledListener entry) {
        return entry != null && playerKilledListeners.remove(entry);
    }

    /** 当前击杀监听数（诊断读口；供探针与运行级取证使用）。 */
    public int playerKilledListenerCount() {
        return playerKilledListeners.size();
    }

    /**
     * 逐个把击杀登记交给调用方（"逐监听器故障隔离"的承载面）—— 投递方（
     * {@code listener/hook/PlayerKilledHookListener}）用它把每一条套进
     * {@code RoleInstance#deliverHook}：某个监听器抛异常时只隔离那一个、其余照常收到。
     *
     * <p>本方法不替调用方做派发决策，只提供遍历。遍历前对名单取快照（{@code List.copyOf}）⇒
     * 遍历途中添加 / 移除监听器既不抛 {@code ConcurrentModificationException}，也不影响本趟
     * （本次通知的接受集在进入时已定，新加的从下一趟起收到）。
     */
    public void forEachPlayerKilledListener(Consumer<PlayerKilledListener> action) {
        if (action == null) {
            return;
        }
        for (PlayerKilledListener entry : List.copyOf(playerKilledListeners)) {
            action.accept(entry);
        }
    }

    /**
     * 通知全部击杀监听（一趟直调）。
     * <p><b>生产路径不走它</b>：真实投递在 {@code listener/hook/PlayerKilledHookListener} 里，
     * 逐条经 {@code RoleInstance#deliverHook}（"逐监听器故障隔离"的唯一实现点）。本方法的存在理由是
     * 给"没有容器"的离线单元测试一条与生产同源的派发路径（否则测试只能自己写循环，验的就成了测试自己的循环）。
     * <p>与 {@code SanTEComponent#notifyListeners} 同规：逐条 try/catch，某个监听器抛异常时只记日志并继续。
     * <p><b>不是第二条变更通道</b>：本方法只读名单并调监听器，不改任何状态、不产生事件。
     */
    public void notifyPlayerKilledListeners(PlayerKilledEvent event) {
        if (event == null) {
            return;
        }
        forEachPlayerKilledListener(entry -> {
            try {
                entry.listener().accept(event);
            } catch (RuntimeException listenerFailure) {
                LOG.warning("[vitals] playerKilled listener failed (owner=" + entry.owner().getId() + "): "
                        + listenerFailure);
            }
        });
    }
}
