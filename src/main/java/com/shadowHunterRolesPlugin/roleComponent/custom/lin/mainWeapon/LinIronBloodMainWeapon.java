package com.shadowHunterRolesPlugin.roleComponent.custom.lin.mainWeapon;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinAttackDebuff;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.skill.LinTripleStrikeSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Random;

/**
 * 「林」的主武器：**铁血镇压者**（铁剑）。
 *
 * <h2>需求逐条</h2>
 * <ol>
 *   <li>模型为<b>铁剑</b>；</li>
 *   <li>每次攻击造成 <b>8 点物理伤害</b>与 <b>4~10 点特殊值伤害</b>；</li>
 *   <li>每次攻击<b>回复 1 点能量</b>；</li>
 *   <li>击中敌人带有<b>武器破碎音效</b>；</li>
 *   <li>并使其<b>主武器攻击力下降 2 持续 5 秒</b>；</li>
 *   <li>附带<b>紫色的打击粒子特效</b>；</li>
 *   <li>主武器攻击 <b>CD 0.2 秒</b>。</li>
 * </ol>
 *
 * <h2>★ 口径申报一：攻击状态刷新由主武器承担</h2>
 * 需求"每一次攻击将刷新所有层数消失时间"（见技能「三重打击」）——
 * <b>层数的持有者是技能</b>，但"攻击发生了"这一事实只有主武器收得到
 * （插件只把攻击事件投递给主武器组件）⇒ 主武器持有一个对技能的引用，
 * 在命中后调 {@link LinTripleStrikeSkill#onBasicAttackLanded} 把窗刷新。
 * <p>依赖方向：主武器 → 技能（单向，不成环）。三重打击<b>不</b>反向依赖主武器，
 * 它只暴露"消耗一层并回答是否是强化击"的读口，由主武器来问。
 *
 * <h2>★ 口径申报二：为什么是 0.2 秒而不是更快</h2>
 * 攻速属性被统一压到 {@value #ATTACK_SPEED_VALUE}（= 100 ⇒ 原版冷却趋近 0），
 * 玩家因此可以"每秒点十几次"；真正的节流全靠本组件自己的冷却
 * （{@value #ATTACK_COOLDOWN_TICKS} 刻 = 0.2 秒）。
 * <p>★ 且 {@code MainWeaponListener} 在**近战**这一路<b>不查冷却</b>
 * （它只在 {@code cast()} 里查，那是技能 / 右键的路）⇒
 * 这道闸门<b>必须</b>由 {@link #onAttack} 自己在最开头把住。
 */
public class LinIronBloodMainWeapon extends MainWeapon {

    /** **本组件的登记 id**（知识归属：组件自己）。 */
    public static final String ID = "lin_mainWeapon_ironBlood";

    /** 普攻物理伤害（需求："8点物理伤害"；旧数值，结算已走 {@link #ATTACK_PHYSICAL_RATIO}）。 */
    public static final double ATTACK_DAMAGE = 8.0d;

    /** 普攻物理倍率：旧伤害 8 ⇒ 8/10。 */
    public static final double ATTACK_PHYSICAL_RATIO = 0.8d;

    /** 普攻特殊值伤害下限（需求："4~10点的特殊值伤害"；旧整数 roll 的下限）。 */
    public static final int SANTE_MIN = 4;

    /** 普攻特殊值伤害上限。 */
    public static final int SANTE_MAX = 10;

    /** 普攻特殊值倍率下限：旧特殊值 4 ⇒ 4/5。 */
    public static final double SANTE_RATIO_MIN = 0.8d;

    /** 普攻特殊值倍率上限：旧特殊值 10 ⇒ 10/5。 */
    public static final double SANTE_RATIO_MAX = 2.0d;

    /** 特殊值倍率网格步长（每 +1 点旧特殊值 = +0.2 倍率）。 */
    public static final double SANTE_RATIO_STEP = 0.2d;

    /** 每次攻击回复的能量（需求："回复1点能量"）。 */
    public static final int ENERGY_PER_HIT = 1;

    /** 普攻击退强度。 */
    private static final double ATTACK_KNOCKBACK = 0.4d;

    /**
     * **普攻冷却：0.2 秒 = 4 刻**（需求原话"主武器攻击CD:0.2S"）。
     *
     * <p>声明值同时决定两件事：① 快捷栏图标在这段时间里显示"冷却中"；
     * ② {@link #onAttack} 用它挡住冷却期内的攻击（冷却中攻击不出伤）。
     */
    public static final int ATTACK_COOLDOWN_TICKS = 4;

    // ───────── 三重打击层数 UI（2026-11-10 需求）─────────

    /**
     * 「三重打击」层数 ⇒ **武器耐久条刻度**：每层 3300 点、只留 {@value #DURABILITY_HEADROOM} 点余量，
     * 因此 3 层 = 满条、0 层 = **几乎看不见红条**（0.6% ≈ 视觉上就是 0 耐久）。
     *
     * <p>★ 余量虽小但够用：每次攻击前后都会把已损值刷回层数刻度，原版单次耐久消耗（1 点）
     * 来不及把武器打碎；同时 {@code setUnbreakable(false)} 才会画耐久条。
     */
    private static final int DURABILITY_PER_STACK = 3300;
    private static final int DURABILITY_HEADROOM = 60;
    private static final int DURABILITY_MAX =
            LinTripleStrikeSkill.MAX_STACKS * DURABILITY_PER_STACK + DURABILITY_HEADROOM;

    /** 满条也留 1 点已损：耐久条只在"受损"时显示，0 已损会被原版隐藏。 */
    private static final int DURABILITY_FULL_DAMAGE = 1;

    /** 「三重打击」层数符号：紫色 ◇（白色菱形轮廓），三层连在一起（如 {@code ◇◇◇}）。 */
    private static final String TRIPLE_STRIKE_MARK = "◇";

    /** 层数符号的紫色（与 {@code LinVfx.LIN_PURPLE} 同色）。 */
    private static final TextColor TRIPLE_STRIKE_MARK_COLOR = TextColor.color(150, 60, 220);

    /** **攻速属性统一压到 100**（工程规范：先摘后加，避免叠加）。 */
    private static final double ATTACK_SPEED_VALUE = 100d;

    /** 攻速修饰符的键（固定名，同一把武器反复 {@code buildItem()} 时靠它去重）。 */
    private static final NamespacedKey ATTACK_SPEED_KEY =
            new NamespacedKey("shadowhunterroles", "lin_iron_blood_attack_speed");

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private EnergyComponent energy;
    private BuffComponent buff;

    /** 「三重打击」技能（同角色内的另一个组件）；拿不到时按 {@code null} 容忍。 */
    private LinTripleStrikeSkill tripleStrike;

    /** 纯随机数源（仅用于 4~10 的区间取值；不碰任何状态）。 */
    private final Random random = new Random();

    public LinIronBloodMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 本组件的描述符（主武器耗能由类型恒为 0；栏位由装配点 {@code setSlot} 指定）。 */
    public static final class Specification extends MainWeapon.Specification<LinIronBloodMainWeapon> {

        public Specification() {
            super(Component.text("铁血镇压者"),
                    List.of(
                            Component.text("每次攻击造成")
                                    .append(AttackPower.damageText("8点物理伤害",
                                            AttackPower.Kind.PHYSICAL, ATTACK_PHYSICAL_RATIO))
                                    .append(Component.text("和"))
                                    .append(AttackPower.damageText("4~10点特殊值伤害",
                                            AttackPower.Kind.SPECIAL, SANTE_RATIO_MIN, SANTE_RATIO_MAX)),
                            Component.text("每次攻击回复1点能量"),
                            Component.text("命中使目标主武器攻击力下降2，持续5秒"),
                            Component.text("三重打击层数：耐久条（3 层=满条，0 层=空条）+ 紫色 ◇ 符号，命中一次少一个"),
                            Component.text("主武器攻击冷却：0.2秒")
                    ),
                    Material.IRON_SWORD,
                    ATTACK_COOLDOWN_TICKS);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(EnergyComponent.class).requires(BuffComponent.class);
        }

        @Override
        public LinIronBloodMainWeapon create(String id, ComponentServicesPort services) {
            return new LinIronBloodMainWeapon(id, services, this);
        }
    }

    /** **开始生效**：协作组件一次查好缓存进字段（只在 {@code start()} 取）。 */
    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        // 三重打击是可选协作方：查不到（理论上不会，同角色内必有）也不影响普攻
        tripleStrike = getComponent(LinTripleStrikeSkill.class);
    }

    /**
     * **攻击路径**（由 {@code MainWeaponListener} 在近战命中时投递）。
     *
     * <p>★ <b>冷却闸门在第一行</b>：主武器攻击 CD 0.2 秒，冷却中这一下<b>完全不出伤</b>
     * （也不进账本、不回能量、不放特效）——
     * 因为派发侧对近战不查冷却，这道闸门只能自己把住（见类注释口径申报二）。
     */
    @Override
    public void onAttack(AttackSignal signal) {
        Player attacker = svc().self().player();
        if (attacker == null) {
            return;
        }
        // 每次攻击把手持武器的耐久刻度刷回"层数 UI"（同时防止原版耐久累积把武器打碎）
        syncDurabilityGauge(attacker);

        // 冷却中则这一下攻击完全不出伤（也不回能量、不放特效）
        if (isCoolingDown()) {
            return;
        }

        Player victim = signal.victim();

        if (victim != null) {
            // ① 8 点物理伤害（统一攻击力框架：基础 10 × 0.8）
            vitals.physicalDamage(victim, attacker,
                    AttackPower.physical(attacker, ATTACK_PHYSICAL_RATIO), ATTACK_KNOCKBACK);

            // ② 4~10 点特殊值伤害（区间取值 ⇒ 纯函数 rollSanTEDamage 决定整数 roll，再换成倍率）
            int santeRoll = rollSanTEDamage(random.nextInt(SANTE_MAX - SANTE_MIN + 1));
            sante.decreaseSanTE(victim.getUniqueId(),
                    AttackPower.special(attacker, santeRatioForRoll(santeRoll)));

            // ③ 使目标主武器攻击力下降 2，持续 5 秒（跨实例账本）
            LinAttackDebuff.apply(victim, Bukkit.getCurrentTick());

            // ④ 三重打击：问技能"这一下是不是强化击"，是则消耗一层并追加效果
            if (tripleStrike != null) {
                tripleStrike.onBasicAttackLanded(attacker, victim);
            }

            // ⑤ 观感：紫色打击粒子 + 武器破碎音效
            LinVfx.ironBloodHit(victim.getWorld(), victim.getLocation().clone().add(0d, 1d, 0d));
            LinSound.ironBloodShatterSound(victim.getWorld(), victim.getLocation());
            LinSound.ironBloodImpactSound(victim.getWorld(), victim.getLocation());
        }

        // ⑥ 每次攻击回复 1 点能量（需求："每次攻击回复1点能量"）
        if (energy != null) {
            energy.increase(ENERGY_PER_HIT);
        }

        // 冷却由本组件在攻击成功处按声明值启动
        startCooldown();
        // 攻击后原版可能还会扣 1 点耐久 ⇒ 再刷一次，保证条永远按层数走
        syncDurabilityGauge(attacker);
    }

    /**
     * **每刻节拍**（2026-11-11 统一攻击力框架）：把攻击力削弱的到期 / 死亡 / 离线清理接回来。
     *
     * <p>改造前 {@link LinAttackDebuff#sweepExpired(int)} 没有调用方（原版属性 −2 的修饰符
     * 到期其实摘不掉，属既有 bug）；本框架的 {@code AttackModifiers} 账本读取时会惰性过期，
     * 但属性修饰符必须主动清理 —— 因此在这里补一次每刻 sweep，两份账本同一刻到期。
     */
    @Override
    public void update() {
        LinAttackDebuff.sweepExpired(Bukkit.getCurrentTick());
    }

    /**
     * **特殊值伤害取值**（**纯函数** ⇒ 可离线穷举边界）。
     *
     * @param roll 已抽好的 {@code 0..(SANTE_MAX-SANTE_MIN)} 整数
     * @return {@code [SANTE_MIN, SANTE_MAX]} 闭区间内的值
     */
    public static int rollSanTEDamage(int roll) {
        int span = SANTE_MAX - SANTE_MIN + 1;
        int normalized = Math.floorMod(roll, span);
        return SANTE_MIN + normalized;
    }

    /**
     * **旧整数 roll → 特殊值倍率**（**纯函数**；统一攻击力框架的区间随机换算）。
     *
     * <p>特殊值按 0.2 步长换算：{@code 4→0.8, 5→1.0, …, 10→2.0}，
     * 因为特殊值基础攻击力是 5 ⇒ {@code 5 × ratio} 与旧整数逐点一致。
     *
     * @param rolled {@code [SANTE_MIN, SANTE_MAX]} 内的旧整数值
     */
    public static double santeRatioForRoll(int rolled) {
        int clamped = Math.max(SANTE_MIN, Math.min(SANTE_MAX, rolled));
        return SANTE_RATIO_MIN + (clamped - SANTE_MIN) * SANTE_RATIO_STEP;
    }

    /** **闸门放行？**（基类不查容器，由本组件用自己的 {@code buff} 字段判）。 */
    @Override
    protected boolean canUse() {
        return buff != null && buff.canUseMainWeapon();
    }

    // ───────── 外观：在役 + 攻速统一 100 ─────────

    /**
     * 基类默认画法 + **攻速属性压到 {@value #ATTACK_SPEED_VALUE}**。
     *
     * <p>★ 先 {@code super.buildItem()}：识别键是在基类那一步写进去的，
     * 漏了这步会导致点击无反应、物品残留。
     */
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
        // ★ 三重打击层数 UI（2026-11-10）：
        //   ① 耐久条 = 层数刻度（3 层满条 / 0 层近空条）；
        //   ② 名字后追加紫色 ۞ ×层数（命中一次少一个，由技能层数变化触发重绘）。
        int stacks = tripleStrike != null ? tripleStrike.stacks() : 0;
        if (meta instanceof Damageable damageable) {
            applyStackGauge(damageable, stacks);
        }
        applyTripleStrikeMarks(meta, stacks);
        stack.setItemMeta(meta);
        return stack;
    }

    /**
     * **层数 → 已损耐久**（纯函数，供 UI 与离线测试）。
     *
     * <p>3 层 = 满条（仍留 {@value #DURABILITY_FULL_DAMAGE} 点已损，否则原版会隐藏耐久条）；
     * 0 层 = 已损 99.4% 的**近空条**（只剩 {@value #DURABILITY_HEADROOM} 点真实耐久，视觉上就是 0）。
     */
    public static int durabilityDamageForStacks(int stacks) {
        int clamped = Math.max(0, Math.min(LinTripleStrikeSkill.MAX_STACKS, stacks));
        int damage = DURABILITY_FULL_DAMAGE
                + (LinTripleStrikeSkill.MAX_STACKS - clamped) * DURABILITY_PER_STACK;
        return Math.min(DURABILITY_MAX - 1, Math.max(0, damage));
    }

    /** 把已损耐久写成"层数量表"（不毁物品为 false 才会画耐久条）。 */
    private static void applyStackGauge(Damageable damageable, int stacks) {
        damageable.setUnbreakable(false);
        damageable.setMaxDamage(DURABILITY_MAX);
        damageable.setDamage(durabilityDamageForStacks(stacks));
    }

    /** 名字后追加紫色 ◇ 符号：三层**连在一起**（无空格），仅加粗、不倾斜。 */
    private void applyTripleStrikeMarks(ItemMeta meta, int stacks) {
        if (stacks <= 0) {
            return;
        }
        Component base = meta.displayName() != null ? meta.displayName() : getDisplayName();
        Component marks = Component.text(" " + TRIPLE_STRIKE_MARK.repeat(stacks))
                .color(TRIPLE_STRIKE_MARK_COLOR)
                .decoration(TextDecoration.BOLD, true)
                .decoration(TextDecoration.ITALIC, false);
        meta.displayName(base.append(marks));
    }

    /**
     * 把手持本武器的耐久刻度刷回"层数 UI"。
     *
     * <p>★ 安全阀：原版挥剑仍会扣真实耐久，若不管，0 层时那点余量会被慢慢啃到 0。
     * 每次攻击前后各刷一次（只改已损值，不改材质/识别键）。
     */
    private void syncDurabilityGauge(Player player) {
        if (player == null) {
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || hand.getType().isAir()
                || !MainWeapon.Utils.isMainWeapon(hand)
                || !getId().equals(MainWeapon.Utils.getWeaponId(hand))) {
            return;
        }
        ItemMeta meta = hand.getItemMeta();
        if (!(meta instanceof Damageable damageable)) {
            return;
        }
        applyStackGauge(damageable, tripleStrike != null ? tripleStrike.stacks() : 0);
        hand.setItemMeta(meta);
    }

    /**
     * **攻速属性统一压到 100**：先 {@code removeAttributeModifier} 再 add ——
     * {@link #buildItem()} 会被反复调用，同一把键不去重就会叠加成 100/200/300…
     */
    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }
}
