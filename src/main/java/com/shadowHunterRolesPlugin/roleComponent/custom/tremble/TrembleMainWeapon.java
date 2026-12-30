package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.AttackSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastTrigger;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 「震颤」的主武器：**震颤**（下界合金铲）。
 *
 * <h2>需求逐条</h2>
 * <ol>
 *   <li>每次左键点击 ⇒ 立刻以自己为心做一次<b>震颤</b>（R=5 内敌人 2 点爆炸伤害；空挥也触发）；</li>
 *   <li>左键普攻命中敌人 ⇒ 对该敌人造成 <b>4 点物理伤害</b>（基础 10 × 0.4）
 *       + <b>4~6 点特殊值伤害</b>（基础特殊值 5 × 0.8~1.2，整数 roll），并挂「颤栗」；</li>
 *   <li>命中后 <b>0.3 秒</b>（{@value #DELAYED_TREMOR_TICKS} 刻）在<b>目标位置</b>再震颤一次；</li>
 *   <li>攻击 CD <b>0.7 秒</b>（{@value #ATTACK_COOLDOWN_TICKS} 刻）；</li>
 *   <li>过热 / 锁定（{@link TrembleStateComponent#isLocked()}）时不可用。</li>
 * </ol>
 *
 * <h2>入口口径</h2>
 * <ul>
 *   <li>空挥走 {@code MainWeaponListener} 的施放管道（{@link CastTrigger#LEFT_CLICK} ⇒ {@link #onCast}）；</li>
 *   <li>命中实体走同一 listener 的攻击管道 ⇒ {@link #onAttack}（<b>近战这一路 listener 不查 CD</b>，
 *       闸门必须由本方法自己把住；冷却中这一下完全不出伤）；</li>
 *   <li>两路都可能落在同一刻（实测少见但存在）：用 {@link #lastClickTick} 记录"本刻点击已被处理"，
 *       保证同一次点击只震颤一次、只扣一次 CD；再用 {@link #lastCastTick} 让"已被 onCast 消费的这一刻"
 *       在 onAttack 里不被刚启动的 CD 误挡（命中伤害不丢）。</li>
 * </ul>
 *
 * <p>震颤本身（R=5 / 2 点爆炸 / 强结晶加成 / 颤栗）唯一结算点是
 * {@link TrembleTremor#tremble}，本类只负责"何时、在哪个点触发"。
 *
 * <p>0.3 秒延迟震颤<b>不注册 Bukkit 任务</b>：记在本组件自己的 pending 列表里，
 * 由 {@link #update()} 逐刻推进；{@link #stop()} 清空，不残留。
 */
public class TrembleMainWeapon extends MainWeapon {

    /** 本组件的登记 id。 */
    public static final String ID = "tremble_main_weapon";

    /** 武器名（需求：主武器名 = 震颤）。 */
    public static final String WEAPON_NAME = "震颤";

    /** 攻击 CD（刻）——需求 0.7 秒 = 14 刻。 */
    public static final int ATTACK_COOLDOWN_TICKS = 14;

    /** 普攻物理伤害（需求："4 点物理伤害"；结算走 {@link #PHYSICAL_RATIO}）。 */
    public static final double PHYSICAL_DAMAGE = 4.0d;

    /** 普攻物理倍率：旧伤害 4 ⇒ 4/10。 */
    public static final double PHYSICAL_RATIO = 0.4d;

    /** 普攻特殊值伤害下限（需求："4~6 点特殊值伤害"）。 */
    public static final int SPECIAL_MIN = 4;

    /** 普攻特殊值伤害上限。 */
    public static final int SPECIAL_MAX = 6;

    /** 普攻特殊值倍率下限：旧特殊值 4 ⇒ 4/5。 */
    public static final double SPECIAL_RATIO_MIN = 0.8d;

    /** 特殊值倍率网格步长（每 +1 点旧特殊值 = +0.2 倍率）。 */
    public static final double SPECIAL_RATIO_STEP = 0.2d;

    /** 普攻特殊值倍率上限：旧特殊值 6 ⇒ 6/5（= {@link #SPECIAL_RATIO_MIN} + 2 × {@link #SPECIAL_RATIO_STEP}）。 */
    public static final double SPECIAL_RATIO_MAX = 1.2d;

    /** 命中后延迟震颤的等待刻数（需求：0.3 秒 = 6 刻）。 */
    public static final int DELAYED_TREMOR_TICKS = 6;

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private FactionComponent faction;
    private TrembleStateComponent state;

    /** 待触发的延迟震颤（到期刻 + 目标位置快照；由 {@link #update()} 推进，不注册任务）。 */
    private final List<PendingTremor> pendingTremors = new ArrayList<>();

    /** 本刻点击已被处理的刻号（= 同一条左键的 onCast / onAttack 只震颤一次 / 只扣一次 CD）。 */
    private int lastClickTick = Integer.MIN_VALUE;

    /** 本刻点击已由 {@link #onCast} 消费的刻号（= 同刻 onAttack 仍要结算命中伤害，不被 CD 误挡）。 */
    private int lastCastTick = Integer.MIN_VALUE;

    /**
     * 父类 {@link #buildItem()} 画出的**原件**（武器名 / lore / 三态材质 / 识别键都在里面）。
     * <p>本类不自己造 {@link ItemStack}；缓存只是为了"本组件画过的那一份"有据可查，
     * 并在 {@link #stop()} 时清掉引用。
     */
    private ItemStack originalItem;

    public TrembleMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 主武器描述符（栏位由装配点 {@code setSlot(0)} 指定；耗能由主武器类型恒为 0）。 */
    public static final class Specification extends MainWeapon.Specification<TrembleMainWeapon> {

        public Specification() {
            super(Component.text(WEAPON_NAME),
                    List.of(
                            Component.text("左键：以自身为心震颤，")
                                    .append(AttackPower.damageText("2 点爆炸伤害",
                                            AttackPower.Kind.EXPLOSION, TrembleTremor.BASE_RATIO))
                                    .append(Component.text("（R=5，空挥也触发）")),
                            Component.text("命中敌人：")
                                    .append(AttackPower.damageText("4 点物理伤害",
                                            AttackPower.Kind.PHYSICAL, PHYSICAL_RATIO))
                                    .append(Component.text(" + "))
                                    .append(AttackPower.damageText("4~6 点特殊值伤害",
                                            AttackPower.Kind.SPECIAL, SPECIAL_RATIO_MIN, SPECIAL_RATIO_MAX))
                                    .append(Component.text("，并挂颤栗")),
                            Component.text("0.3 秒后在目标位置再次震颤"),
                            Component.text("攻击 CD 0.7 秒；过热/锁定期间不可用")
                    ),
                    Material.NETHERITE_SHOVEL, ATTACK_COOLDOWN_TICKS);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(FactionComponent.class).requires(TrembleStateComponent.class);
        }

        @Override
        public TrembleMainWeapon create(String id, ComponentServicesPort services) {
            return new TrembleMainWeapon(id, services, this);
        }
    }

    // ───────── 生命周期 ─────────

    @Override
    public void start() {
        vitals = getComponent(VitalsComponent.class);
        sante = getComponent(SanTEComponent.class);
        faction = getComponent(FactionComponent.class);
        state = getComponent(TrembleStateComponent.class);
        pendingTremors.clear();
        lastClickTick = Integer.MIN_VALUE;
        lastCastTick = Integer.MIN_VALUE;
        originalItem = null;
    }

    @Override
    public void stop() {
        pendingTremors.clear();
        stopCooldown();
        lastClickTick = Integer.MIN_VALUE;
        lastCastTick = Integer.MIN_VALUE;
        originalItem = null;
        vitals = null;
        sante = null;
        faction = null;
        state = null;
    }

    /** 过热 / 锁定期间不可用（状态缓存自 {@link #start()}）。 */
    @Override
    protected boolean canUse() {
        return state != null && !state.isLocked();
    }

    // ───────── 施放入口：空挥（左键） ─────────

    @Override
    public void onCast(CastSignal signal) {
        if (signal == null || signal.trigger() != CastTrigger.LEFT_CLICK) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            return;
        }
        // listener 的 cast() 已预检冷却；这里自持兜底（同一状态源，不会误挡）
        if (isCoolingDown()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (now == lastClickTick) {
            return;     // 同刻 onAttack 已处理本次点击 ⇒ 不重复震颤 / 不重复扣 CD
        }
        if (!canUse()) {
            return;     // 过热 / 锁定
        }
        lastClickTick = now;
        lastCastTick = now;
        startCooldown(ATTACK_COOLDOWN_TICKS);
        // 空挥也震颤（需求）+ 一道短的影尘挥弧
        TrembleVfx.swingCrescent(owner.getWorld(), owner.getLocation(),
                owner.getEyeLocation().getDirection());
        trembleAt(owner, owner.getLocation().clone());
    }

    // ───────── 攻击入口：左键命中实体 ─────────

    @Override
    public void onAttack(AttackSignal signal) {
        Player owner = svc().self().player();
        Player victim = signal == null ? null : signal.victim();
        if (owner == null || victim == null || !owner.isOnline() || owner.isDead()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        // 同刻 onCast 已消费本次点击 ⇒ 即使 CD 刚启动，这一下命中伤害也不能丢
        boolean castHandledThisTick = now == lastCastTick;
        if (isCoolingDown() && !castHandledThisTick) {
            return;     // 0.7 秒自持闸门：冷却中这一下完全不出伤（listener 对近战不查 CD）
        }
        if (!canUse()) {
            return;     // 过热 / 锁定：主武器不可用
        }

        // ① 每次左键点击 ⇒ 以自己为心震颤一次（同刻 onCast 已做过则跳过）
        if (now != lastClickTick) {
            lastClickTick = now;
            trembleAt(owner, owner.getLocation().clone());
        }

        // ② 点击成功 ⇒ 扣 CD（同刻重复调用得到同一到期刻，不会叠加）
        startCooldown(ATTACK_COOLDOWN_TICKS);

        // ③ 友军不结算"命中敌人"这部分；点击震颤本身已在 TrembleTremor 内按阵营过滤
        if (faction != null && !faction.isHostileTo(victim.getUniqueId())) {
            return;
        }

        // ④ 4 点物理伤害（基础 10 × 0.4）
        if (vitals != null) {
            vitals.physicalDamage(victim, owner, AttackPower.physical(owner, PHYSICAL_RATIO));
        }
        // 命中表现：横穿目标身体的影尘弧 + 白热闪
        TrembleVfx.impactSlash(owner.getWorld(), victim.getLocation(),
                owner.getEyeLocation().getDirection());

        // ⑤ 4~6 点特殊值伤害（基础特殊值 5 × 0.8~1.2；整数 roll ⇒ 0.2 步长）
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(), AttackPower.special(owner, rollSpecialRatio()));
        }

        // ⑥ 每次成功伤害挂「颤栗」（震颤 utility 内部已做；命中伤害在这里补）
        TrembleChillPassive.chill(victim, owner);

        // ⑦ 0.3 秒后在目标位置再震颤一次（记 pending，update() 推进）
        scheduleDelayedTremor(victim.getLocation());
    }

    // ───────── 每刻：推进延迟震颤 ─────────

    @Override
    public void update() {
        if (pendingTremors.isEmpty()) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            pendingTremors.clear();     // 死亡 / 离线：不报错，也不残留
            return;
        }
        World ownerWorld = owner.getWorld();
        int now = Bukkit.getCurrentTick();
        Iterator<PendingTremor> iterator = pendingTremors.iterator();
        while (iterator.hasNext()) {
            PendingTremor pending = iterator.next();
            if (now < pending.dueTick()) {
                continue;
            }
            iterator.remove();
            Location center = pending.location();
            World world = center.getWorld();
            if (world == null || ownerWorld == null || !world.equals(ownerWorld)) {
                continue;               // 目标点已在别的世界 ⇒ 丢弃（不报错）
            }
            trembleAt(owner, center);
        }
    }

    // ───────── 外观：只用父类原件 ─────────

    /**
     * 主武器外观：<b>必须</b>走父类 {@link MainWeapon#buildItem()}（识别键 / 状态材质 / lore 都在那一步），
     * 本类不自己造 {@link ItemStack}。
     */
    @Override
    public ItemStack buildItem() {
        ItemStack original = super.buildItem();
        originalItem = original;
        return original;
    }

    /** 本组件画过的原件（供诊断 / 单测读取；未画过时为 {@code null}）。 */
    public ItemStack originalItem() {
        return originalItem;
    }

    // ───────── 内部 ─────────

    /** 在 {@code center} 触发一次震颤（唯一结算点是 {@link TrembleTremor}）。 */
    private void trembleAt(Player source, Location center) {
        TrembleTremor.tremble(source, center, state, faction);
    }

    /** 记一次"0.3 秒后在该位置震颤"（位置取目标当前位置的快照）。 */
    private void scheduleDelayedTremor(Location targetLocation) {
        if (targetLocation == null || targetLocation.getWorld() == null) {
            return;
        }
        int dueTick = Bukkit.getCurrentTick() + DELAYED_TREMOR_TICKS;
        pendingTremors.add(new PendingTremor(dueTick, targetLocation.clone()));
    }

    /** 特殊值倍率 roll：{@code 4~6} ⇒ {@code roll ∈ [0,2]}、倍率 {@code 0.8 + roll × 0.2}。 */
    private static double rollSpecialRatio() {
        int roll = ThreadLocalRandom.current().nextInt(SPECIAL_MAX - SPECIAL_MIN + 1);
        return SPECIAL_RATIO_MIN + roll * SPECIAL_RATIO_STEP;
    }

    /** 延迟震颤的一条待办（到期刻 + 目标位置快照，不可变）。 */
    private record PendingTremor(int dueTick, Location location) {
    }
}
