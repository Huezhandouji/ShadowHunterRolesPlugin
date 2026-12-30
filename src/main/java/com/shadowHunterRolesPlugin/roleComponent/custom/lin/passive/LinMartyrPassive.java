package com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinVfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.NamespacedKey;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 「林」被动之三：**殉道**。
 *
 * <h2>需求逐条</h2>
 * <ol>
 *   <li>当特殊值归零时，<b>林不受到特殊值惩罚</b>；</li>
 *   <li><b>永久扣除林 4 点生命上限</b>；</li>
 *   <li>同时<b>减少林 15 点血量</b>；</li>
 *   <li>actionbar 出现<b>红色加粗的「==殉道==」</b>字样；</li>
 *   <li><b>回复林的特殊值到 50</b>；</li>
 *   <li>林周身出现<b>爆炸粒子</b>，同时林身后出现<b>巨大的 4 格高白色十字架粒子</b>。</li>
 * </ol>
 *
 * <h2>★★ 口径申报一：默认归零惩罚已在装配点关闭（2026-10-31 修复）</h2>
 * 框架给**每个角色默认**装了 {@code DefaultSanTEZeroPunishment}（见
 * {@code registry/RoleLoader#withBuiltIns}），它同样是"特殊值归零"的订阅者：
 * 归零 ⇒ 施加 STUN + 恐惧标题 + 若干跳真伤。而需求第 1 条要的是"林**不受到**特殊值惩罚"。
 * <p>框架后来（2026-10-30）开放了**每角色 SanTE 配置**，其中
 * {@code SanTEComponent.Configuration#punishmentEnabled()} 可以关闭默认惩罚组件。
 * 因此林现在的做法是：<b>装配点直接声明 {@code punishmentEnabled(false)}</b> ——
 * 默认惩罚组件**根本不会被注册**，归零时只有本类的「殉道」生效。
 * <p>历史包袱说明：旧实现曾在 {@code update()} 里逐刻把特殊值拉回 ≥{@value #RESTORE_SANTE}
 * 来"压制"内建惩罚的钉值；该 workaround 已随配置能力上线而删除（否则它会把林的特殊值锁在 50 以上）。
 * <p>{@link #start()} 仍订阅 {@link SanTEComponent} 的变更：归零那一刻由本类执行殉道
 * （扣上限 / 扣血 / 回 50 / 表现）。
 *
 * <h2>★ 口径申报二：生命上限惩罚为什么"累积但换角色清零"</h2>
 * 需求"永久扣除林 4 点生命上限"里的"永久"，按用户当面确认的口径 =
 * <b>本次在役期间累计，换角色即清零</b>（不是跨局持久化）。
 * <p>实现：每次殉道把 {@link #martyrCount} +1，然后以**同一把键**
 * （{@link #MARTYRDOM_KEY}）调用 {@link VitalsComponent#applyHealthModifier} ——
 * 同键重写 ⇒ 上限恰好是 {@code 40 − 4 × 次数}（不会叠成一堆修饰符）；
 * {@link #stop()}（换角色 / 下线 / 清角色都会走到）里 {@code removeHealthModifier(同一把键)} ⇒ 清零。
 * <p>★ 为什么不用生命组件那把 {@code role_health_modifier}：那把是"角色上限"（40，恒在），
 * 本类这把是"殉道惩罚"。两把键互不覆盖（参考先例 {@code RedEvolutionPassive}）。
 *
 * <h2>★ 口径申报三：扣 15 点血不能用真伤</h2>
 * "减少林 15 点血量"若走真伤，会触发受击无敌帧 / 死亡判定 / 击杀归属等一串副作用
 * （而且林正好在 15 血以下时会直接被打死 —— 那不是"减血"，那是"自杀"）。
 * 正解 = 直接 {@code owner.setHealth(max(0.5, 当前血量 − 15))}：
 * 保留 0.5 血的下限，语义就是"扣 15 点血"本身，不夹带其它事件。
 */
public class LinMartyrPassive extends PassiveSkill {

    /** **本组件的登记 id**。 */
    public static final String ID = "lin_passive_martyr";

    /** 每次殉道扣除的生命上限（需求："永久扣除林4点生命上限"）。 */
    public static final double HEALTH_CAP_PENALTY = 4.0d;

    /** 每次殉道同时减少的血量（需求："减少林15点血量"）。 */
    public static final double HEALTH_LOSS = 15.0d;

    /** 殉道后特殊值回复到的值（需求："回复林的特殊值到50"）。 */
    public static final int RESTORE_SANTE = 50;

    /** 扣血后的血量下限（避免"减少 15 点血"把玩家直接抹死）。 */
    private static final double MIN_HEALTH_AFTER_LOSS = 0.5d;

    // ───────── 审判爆裂（2026-11-19 需求）：节奏常量（public ⇒ 离线测试可钉）─────────

    /** 蓄力段刻数：白色几何体自转成形。 */
    public static final int CHARGE_TICKS = 16;

    /** 十字架显形刻（必须落在蓄力段内）。 */
    public static final int CROSS_TICKS = 8;

    /** 蓄力逐级音的间隔刻。 */
    public static final int CHARGE_NOTE_INTERVAL_TICKS = 4;

    /** 铁剑外抬刻数。 */
    public static final int SWORD_RISE_TICKS = 6;

    /** 铁剑回插刻数（段末那刻 = 命中帧 = 爆裂瞬间）。 */
    public static final int SWORD_DASH_TICKS = 5;

    /** 消散段刻数（几何体外飞、十字架渐暗）。 */
    public static final int AFTERMATH_TICKS = 10;

    /** 铁剑把数。 */
    public static final int SWORD_COUNT = 5;

    /** 铁剑生成半径（格）。 */
    public static final double SWORD_RADIUS = 4.2d;

    /** 铁剑外抬距离（格）。 */
    public static final double SWORD_LIFT_BLOCKS = 0.9d;

    /** 铁剑体缩放。 */
    public static final double SWORD_SCALE = 1.3d;

    /**
     * **演出期间林获得的缓慢等级**（2026-11-20 需求："特殊值归零期间获得缓慢5"）。
     * "缓慢 5" = 缓慢 V ⇒ 药水增幅 4（增幅从 0 数起）。
     */
    public static final int MARTYR_SLOWNESS_AMPLIFIER = 4;

    /**
     * **演出期间林额外获得的抗性等级**（2026-11-20 需求追加："其期间额外获得抗性4"）。
     * "抗性 4" = 抗性 IV ⇒ 药水增幅 3；时长与缓慢同拍（都用 {@link #MARTYR_FX_TOTAL_TICKS}）。
     */
    public static final int MARTYR_RESISTANCE_AMPLIFIER = 3;

    /**
     * **演出总刻数** —— 缓慢的时长与它**严格一致**（"和动画一致时长"）：
     * 37 刻后动画收尾，缓慢同时到期，不多不少。
     */
    public static final int MARTYR_FX_TOTAL_TICKS =
            CHARGE_TICKS + SWORD_RISE_TICKS + SWORD_DASH_TICKS + AFTERMATH_TICKS;

    /**
     * **殉道生命上限修饰符的键**（本类私有 —— 与生命组件那把 {@code role_health_modifier} 是两把）。
     * <p>同键重写实现"累积但只有一条修饰符"，换角色时按同一把键精确摘除。
     */
    private static final NamespacedKey MARTYRDOM_KEY = KeyFactory.Registry.of("lin_martyrdom_penalty");

    private SanTEComponent sante;
    private VitalsComponent vitals;
    private BuffComponent buff;

    /** 本组件在 {@code SanTEComponent} 上的监听登记（{@code stop()} 按引用撤销）。 */
    private SanTEComponent.Listener santeListener;

    /** **真值：本次在役期间已殉道的次数**（上限惩罚 = 次数 × 4）。 */
    private int martyrCount;

    /** 防重入：归零回调与逐刻压制在同一次归零里只处理一次"殉道"。 */
    private boolean resolving;

    // ───────── 审判爆裂：表演状态（update() 推进，stop()/离线/死亡兜底回收）─────────

    /** 表演阶段（IDLE = 不在演出中 ⇒ {@code update()} 首行早退零开销）。 */
    private Phase fxPhase = Phase.IDLE;

    /** 当前阶段内已走过的刻数。 */
    private int fxTicks;

    /** 中心快照（胸口高度 +1；演出全程用这一份，不跟随玩家走动 ⇒ 场面稳定）。 */
    private Location fxCenter;

    /** 本次演出的剑基角（**触发时只随机一次** —— 逐帧重随机会让剑疯狂抖动）。 */
    private double[] fxSwordAngles;

    /** 铁剑阵列（展示实体 = 世界实体，不在框架资源表 ⇒ 兜底必须 {@code remove()}）。 */
    private LinMartyrSwords fxSwords;

    /** 上一帧各剑位置（回插段画拖尾用）。 */
    private List<Location> fxTrailFrom;

    /** 审判爆裂四阶段：蓄力 → 外抬 → 回插 → 消散。 */
    private enum Phase { IDLE, CHARGE, SWORD_RISE, SWORD_DASH, AFTERMATH }

    public LinMartyrPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 本组件的被动描述符（无栏位 ⇒ 天然不占热键栏）。 */
    public static final class Specification extends PassiveSkill.Specification<LinMartyrPassive> {

        public Specification() {
            super(Component.text("殉道"),
                    List.of(
                            Component.text("特殊值归零时不受到特殊值惩罚"),
                            Component.text("但永久扣除4点生命上限，同时减少15点血量"),
                            Component.text("回复特殊值到50，并留下白色十字架与爆炸粒子"),
                            Component.text("生命上限的扣除在本次在役期间累计，换角色即清零")
                    ));
            requires(SanTEComponent.class).requires(VitalsComponent.class).requires(BuffComponent.class);
        }

        @Override
        public LinMartyrPassive create(String id, ComponentServicesPort services) {
            return new LinMartyrPassive(id, services, this);
        }
    }

    @Override
    public void start() {
        sante = svc().components().get(SanTEComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        martyrCount = 0;
        resolving = false;
        if (sante != null) {
            santeListener = sante.addListener(this, this::onSanTEChange);
        }
    }

    /**
     * 停用：① 撤销监听；② **摘掉殉道带来的上限惩罚**（需求口径："换角色即清零"）；
     * ③ 复位本地计数。
     */
    @Override
    public void stop() {
        //★ 审判爆裂先收场：剑是展示实体（世界实体、不在框架资源表），漏删会永久残留
        abortMartyrFx();
        if (sante != null && santeListener != null) {
            sante.removeListener(santeListener);
            santeListener = null;
        }
        if (vitals != null) {
            vitals.removeHealthModifier(MARTYRDOM_KEY);
        }
        martyrCount = 0;
        resolving = false;
    }

    /**
     * **特殊值变更回调**：值归零 ⇒ 触发一次殉道。
     *
     * <p>★ 默认归零惩罚已在装配点关闭（{@code punishmentEnabled(false)}）⇒
     * 归零时**只有本组件**的殉道会执行，不存在"内建惩罚与本类抢着处理"的时序竞争。
     */
    public void onSanTEChange(SanTEComponent.Change change) {
        if (change == null || resolving) {
            return;
        }
        if (change.current() > 0) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            return;
        }
        resolving = true;
        try {
            runMartyrdom(owner);
        } finally {
            resolving = false;
        }
    }

    /**
     * **执行一次殉道**（需求逐条）。
     *
     * @param owner 林（必然在线且存活 —— 由调用方守卫）
     */
    private void runMartyrdom(Player owner) {
        // ① 累计殉道次数 ⇒ 上限惩罚 = 次数 × 4（同键重写，不叠修饰符）
        martyrCount++;
        if (vitals != null) {
            double cap = VitalsComponent.BASE_MAX_HEALTH - HEALTH_CAP_PENALTY * martyrCount;
            // applyHealthModifier 的入参是"上限总量"（内部算 cap − BASE_MAX_HEALTH）
            vitals.applyHealthModifier(MARTYRDOM_KEY, Math.max(1d, cap));
        }

        // ② 减少 15 点血量（直接写生命，不走真伤 —— 见口径申报三）
        double current = owner.getHealth();
        owner.setHealth(Math.max(MIN_HEALTH_AFTER_LOSS, current - HEALTH_LOSS));

        // ③ 回复特殊值到 50
        if (sante != null) {
            sante.set(RESTORE_SANTE);
        }

        // ④ actionbar：红色加粗的「==殉道==」
        owner.sendActionBar(Component.text("==殉道==", NamedTextColor.RED, TextDecoration.BOLD));

        // ⑤ 观感（2026-11-19 升级）：**审判爆裂序列** —— 白色几何体自转蓄力 →
        //    中心十字架显形 → 铁剑沿放射线外抬 → 高速回插中心、命中帧几何体同时爆开。
        //    原来的"同刻一次性爆点 + 身后十字架"由序列各阶段接管（触发音保留）。
        beginMartyrFx(owner);
    }

    // ───────── 审判爆裂：多阶段表演（全部由 update() 推进）─────────

    /**
     * **开演**：快照中心（胸口高度）、只随机一次剑基角、置 CHARGE。
     * 殉道在演出中再次归零 ⇒ 先回收旧剑再重开（幂等安全）。
     */
    private void beginMartyrFx(Player owner) {
        if (fxSwords != null) {
            fxSwords.remove();
        }
        Location at = owner.getLocation().clone().add(0d, 1d, 0d);
        fxSwordAngles = LinMartyrSwords.swordAngles(SWORD_COUNT,
                ThreadLocalRandom.current().nextDouble(Math.PI * 2d));
        fxCenter = at;
        fxTicks = 0;
        fxSwords = null;
        fxTrailFrom = null;
        fxPhase = Phase.CHARGE;
        LinSound.martyrSound(owner.getWorld(), at);
        //★ 2026-11-20 需求：演出期间林自身获得缓慢 V + 抗性 IV，时长都与动画严格一致。
        //  演出中再次殉道 ⇒ beginMartyrFx 重进 ⇒ 两效按覆盖语义各刷新一遍。
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SLOWNESS, MARTYR_FX_TOTAL_TICKS,
                    MARTYR_SLOWNESS_AMPLIFIER, true, false);
            buff.applyPotionEffect(PotionEffectType.RESISTANCE, MARTYR_FX_TOTAL_TICKS,
                    MARTYR_RESISTANCE_AMPLIFIER, true, false);
        }
    }

    /**
     * **表演推进**（每刻一拍；IDLE 早退零开销）。离线 / 死亡 ⇒ 中止回收 ——
     * 剑是展示实体，不能留在场上。
     */
    @Override
    public void update() {
        if (fxPhase == Phase.IDLE) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            abortMartyrFx();
            return;
        }
        World world = fxCenter != null ? fxCenter.getWorld() : owner.getWorld();
        switch (fxPhase) {
            case CHARGE -> tickCharge(world);
            case SWORD_RISE, SWORD_DASH -> tickSwords(world);
            case AFTERMATH -> tickAftermath(world);
            default -> {
            }
        }
    }

    /** 蓄力段：白菱形自转成形 + 逐级蓄力音 + 十字架显形；段末生成铁剑转外抬段。 */
    private void tickCharge(World world) {
        fxTicks++;
        if (fxTicks % 2 == 0 || fxTicks <= 2) {
            LinVfx.martyrChargeFrame(world, fxCenter, fxTicks, CHARGE_TICKS);
        }
        if (fxTicks % CHARGE_NOTE_INTERVAL_TICKS == 0) {
            LinSound.martyrChargeNote(world, fxCenter, fxTicks / CHARGE_NOTE_INTERVAL_TICKS);
        }
        if (fxTicks == CROSS_TICKS) {
            LinVfx.martyrJudgementCross(world, fxCenter, 1.0d, 1.0d);
            LinSound.martyrCrossRevealSound(world, fxCenter);
        }
        if (fxTicks >= CHARGE_TICKS) {
            fxSwords = LinMartyrSwords.spawn(world, fxCenter, fxSwordAngles, SWORD_RADIUS,
                    SWORD_LIFT_BLOCKS, SWORD_RISE_TICKS, SWORD_DASH_TICKS, SWORD_SCALE);
            fxTrailFrom = fxSwords.positions();
            LinSound.martyrSwordRiseSound(world, fxCenter);
            fxTicks = 0;
            fxPhase = Phase.SWORD_RISE;
        }
    }

    /**
     * 铁剑段（外抬 + 回插共用一个模型，刻数模型自管）：回插起手的**边沿**换破空音；
     * 回插每刻画拖尾；模型报告完成 ⇒ 命中帧 = 爆裂瞬间，转消散段。
     */
    private void tickSwords(World world) {
        if (fxSwords == null) {
            // 防御：模型意外缺席 ⇒ 不留悬空阶段，直接进消散
            impact(world);
            return;
        }
        fxTicks++;
        boolean wasDashing = fxSwords.isDashing();
        boolean alive = fxSwords.tick();
        if (!wasDashing && fxSwords.isDashing()) {
            fxPhase = Phase.SWORD_DASH;
            fxTicks = 0;
            LinSound.martyrSwordDashSound(world, fxCenter);
        }
        if (!alive) {
            // 终帧拖尾：上帧位置一路画到中心（positions() 保留终点读数）
            List<Location> end = fxSwords.positions();
            if (fxTrailFrom != null) {
                int pairs = Math.min(fxTrailFrom.size(), end.size());
                for (int i = 0; i < pairs; i++) {
                    LinVfx.martyrSwordTrail(world, fxTrailFrom.get(i), end.get(i));
                }
                fxTrailFrom = null;
            }
            impact(world);
            return;
        }
        if (fxSwords.isDashing()) {
            List<Location> now = fxSwords.positions();
            if (fxTrailFrom != null) {
                int pairs = Math.min(fxTrailFrom.size(), now.size());
                for (int i = 0; i < pairs; i++) {
                    LinVfx.martyrSwordTrail(world, fxTrailFrom.get(i), now.get(i));
                }
            }
            fxTrailFrom = now;
        }
    }

    /**
     * **命中帧**（剑插进中心消失的那一刻）：爆心 + 几何体爆开外推的**第 0 帧**
     * （需求口径："插向中心时也正好爆开"——两件事同一拍）+ 多层重击音，转消散段。
     */
    private void impact(World world) {
        LinVfx.martyrImpact(world, fxCenter);
        LinVfx.martyrBurstShapesFrame(world, fxCenter, 0, AFTERMATH_TICKS);
        LinSound.martyrImpactSound(world, fxCenter);
        fxTicks = 0;
        fxPhase = Phase.AFTERMATH;
    }

    /** 消散段：几何体外飞变稀变小、十字架渐暗；走完复位 IDLE。 */
    private void tickAftermath(World world) {
        fxTicks++;
        if (fxTicks % 2 == 0) {
            LinVfx.martyrBurstShapesFrame(world, fxCenter, fxTicks, AFTERMATH_TICKS);
            double brightness = Math.max(0d, 1d - fxTicks / (double) AFTERMATH_TICKS);
            if (fxTicks <= AFTERMATH_TICKS - 2) {
                LinVfx.martyrJudgementCross(world, fxCenter, 1.0d, brightness);
            }
        }
        if (fxTicks >= AFTERMATH_TICKS) {
            resetMartyrFx();
        }
    }

    /** 中止表演（停用 / 离线 / 死亡）：先回收剑再复位 —— 剑是世界实体，漏删会永久残留。 */
    private void abortMartyrFx() {
        if (fxSwords != null) {
            fxSwords.remove();
        }
        resetMartyrFx();
    }

    /** 复位表演状态（幂等）。 */
    private void resetMartyrFx() {
        fxPhase = Phase.IDLE;
        fxTicks = 0;
        fxCenter = null;
        fxSwordAngles = null;
        fxSwords = null;
        fxTrailFrom = null;
    }

    // ───────── 读口 / 纯函数（离线可验）─────────

    /** 本次在役期间已殉道的次数。 */
    public int martyrCount() {
        return martyrCount;
    }

    /**
     * ★ **某次殉道后的生命上限总量**（**纯函数** ⇒ 可离线穷举）。
     *
     * @param martyrCount 已殉道次数（负值按 0）
     * @return 上限总量（下限 1，避免归零/负上限）
     */
    public static double healthCapAfter(int martyrCount) {
        int times = Math.max(0, martyrCount);
        return Math.max(1d, VitalsComponent.BASE_MAX_HEALTH - HEALTH_CAP_PENALTY * times);
    }

    /**
     * ★ **某次殉道后的剩余血量**（**纯函数** ⇒ 可离线穷举）。
     *
     * @param currentHealth 扣血前的血量
     * @return 扣血后的血量（下限 {@value #MIN_HEALTH_AFTER_LOSS}）
     */
    public static double healthAfterLoss(double currentHealth) {
        return Math.max(MIN_HEALTH_AFTER_LOSS, currentHealth - HEALTH_LOSS);
    }

    /** 当前 tick（不参与纯函数，仅便于外部探针读取时统一口径）。 */
    static int currentTick() {
        return Bukkit.getCurrentTick();
    }
}
