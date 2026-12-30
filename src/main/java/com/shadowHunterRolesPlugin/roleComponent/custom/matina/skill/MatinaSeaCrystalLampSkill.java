package com.shadowHunterRolesPlugin.roleComponent.custom.matina.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.MatinaDotTracker;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.MatinaRageVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaKuangPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaFloatingTextComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/**
 * 「狂躁牧师·马提娜」技能之一：**牧师本命 · 海晶灯**（图标 {@code SEA_LANTERN}）。
 *
 * <h2>行为（需求逐条）</h2>
 * <ul>
 *   <li><b>立刻</b>洒出药物，对 <b>r = {@value #EFFECT_RADIUS}</b> 的<b>同阵营</b>角色（<b>含施法者自己</b>）回复
 *       <b>{@value #ALLY_HEAL}</b> 生命、额外恢复 <b>{@value #ALLY_SANTE}</b> 点特殊值，并获得
 *       <b>3 秒速度 III</b>；</li>
 *   <li>被治疗对象身上：<b>爱心粒子</b> + <b>骨粉催熟特效</b>（原版 {@code HAPPY_VILLAGER}），
 *       并播放<b>升级音效</b>（{@code ENTITY_PLAYER_LEVELUP}）；</li>
 *   <li>对<b>不同阵营</b>角色：<b>3 秒</b>缓慢 II + 凋零 II + 虚弱 II，身上冒
 *       <b>村民愤怒粒子</b>与<b>旋转上升的紫色粒子</b>，并播放<b>僵尸村民转变音效（2 倍速）</b>；</li>
 *   <li><b>每有一名角色接受治疗</b>，增加 <b>1 点狂暴值</b>（治到自己也算一名角色）；
 *       <b>CD {@value #COOLDOWN_TICKS} 刻</b>（6 秒）、<b>能量消耗 {@value #ENERGY_COST}</b>。</li>
 *   <li><b>施放瞬间</b>，在一技能**正中心**生成<b>巨大粒子十字架</b>（{@value MatinaRageVfx#HOLY_CROSS_HEIGHT} 格高、
 *       总宽 {@code 2 × }{@value MatinaRageVfx#HOLY_CROSS_ARM} 格；白色 + 青色双层红石粉），
 *       <b>正面朝向施法者的视角</b> —— 2026-10-31 需求，见 {@link MatinaRageVfx#holyCross}。</li>
 * </ul>
 *
 * <h2>★ 2026-10-17 修复：施法者本人不在治疗名单里</h2>
 * 旧实现的循环开头是 {@code candidate.equals(caster) ⇒ continue}，等于"洒出的药永远绕过自己"。
 * 现在改为：<b>自己恒按同阵营处理</b>（连 {@code isHostileTo} 都不查，直接用 {@code equals} 短路），
 * 因此不会出现"把自己当敌人上三重减益"的极端情况。
 *
 * <h2>口径申报</h2>
 * <ol>
 *   <li><b>本技能没有第二个半径参数</b>：需求只给了"r = 8"。敌对光晕与治疗<b>共用
 *       r = 8</b>（这就是"洒出去的药物"的同一个范围），若日后要拆成两个半径，改
 *       {@link #ENEMY_RADIUS} 一处即可。</li>
 *   <li><b>"同阵营"的判据</b> = {@code !getComponent(FactionComponent.class).isHostileTo(uuid)}（未选角色的玩家按平台口径算敌对；★ 2026-10-07 上游把阵营搬进组件后，旧口 {@code roleInfo()} 已不再含阵营）。</li>
 *   <li><b>音效的"2 倍速"</b> = 原版 {@code ENTITY_ZOMBIE_VILLAGER_CONVERTED} 以
 *       {@code pitch 2.0} 播放（音高翻倍即 2 倍速的听感）。</li>
 *   <li><b>持续型药水效果的时长</b>：{@code 3 秒 = 60 刻}，按"能盖住 3 秒"给
 *       {@value #DEBUFF_DURATION_TICKS} 刻（多给 5 刻的冗余，避免刚好卡在最后一刻被判定过期）。</li>
 *   <li><b>物品栏的附魔光效</b>：<b>冷却已走完、只是能量不足</b>时，结构空位上的发光由
 *       基类 {@code buildItem()} 统一给出（S8）—— 角色侧不再覆写物品画法。</li>
 * </ol>
 */
public class MatinaSeaCrystalLampSkill extends Skill {

    /** **本组件的登记 id**（★ 知识归属：组件自己）。 */
    public static final String ID = "matina_skill_seaCrystalLamp";

    /** 洒药范围（格）：治疗与敌意效果共用。 */
    public static final double EFFECT_RADIUS = 8.0d;

    /** 敌对光晕范围（格）：需求未给第二半径 ⇒ 与治疗同半径。 */
    public static final double ENEMY_RADIUS = EFFECT_RADIUS;

    /** 对同阵营回复的生命。 */
    private static final double ALLY_HEAL = 10.0d;

    /** 对同阵营额外恢复的特殊值（2026-11-15 需求：15 点）。 */
    private static final int ALLY_SANTE = 15;

    /** 对同阵营额外给予的速度 III，持续 3 秒 = 60 刻。 */
    private static final int ALLY_SPEED_TICKS = 60;
    private static final int ALLY_SPEED_AMPLIFIER = 2;

    /** 敌方减益的等级：II（增幅 1）。 */
    private static final int DEBUFF_AMPLIFIER = 1;

    /** 敌方减益时长（单位：秒）—— 需求原话 3 秒。 */
    private static final int DEBUFF_SECONDS = 3;

    /** 敌方减益时长（刻；含 5 刻冗余）。 */
    private static final int DEBUFF_DURATION_TICKS = DEBUFF_SECONDS * 20 + 5;

    /** 冷却：6 秒 = 120 刻。 */
    private static final int COOLDOWN_TICKS = 120;

    /** 能量消耗：15。 */
    private static final int ENERGY_COST = 15;

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private SanTEComponent sante;
    private BuffComponent buff;
    private MatinaKuangPassive kuang;
    /** 施法台词（砸地风格）；装配期声明依赖 ⇒ 这里直接取。 */
    private MatinaFloatingTextComponent floatingText;

    public MatinaSeaCrystalLampSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /**
     * 本组件的**描述符**（栏位由装配点 {@code setSlot} 指定）。
     */
    public static final class Specification extends Skill.Specification<MatinaSeaCrystalLampSkill> {

        public Specification() {
            super(Component.text("牧师本命·海晶灯"),
                    List.of(Component.text("立刻洒出药物：8 格内同阵营角色（含自己）回复 10 点生命"),
                            Component.text("同阵营额外恢复 15 点特殊值，并获得 3 秒速度 III"),
                            Component.text("不同阵营角色获得 3 秒缓慢 II、凋零 II 与虚弱 II"),
                            Component.text("每治疗一名角色增加 1 点狂暴值（治到自己也算）")),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.SEA_LANTERN);
            requires(VitalsComponent.class).requires(EnergyComponent.class)
                    .requires(SanTEComponent.class).requires(BuffComponent.class)
                    .requires(MatinaKuangPassive.class)
                    .requires(MatinaFloatingTextComponent.class).requires(FactionComponent.class);
        }

        @Override
        public MatinaSeaCrystalLampSkill create(String id, ComponentServicesPort services) {
            return new MatinaSeaCrystalLampSkill(id, services, this);
        }
    }

    /** **开始生效**：协作组件一次查好缓存进字段（依赖只在 {@code start()} 取）。 */
    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        kuang = svc().components().get(MatinaKuangPassive.class);
        floatingText = svc().components().get(MatinaFloatingTextComponent.class);
    }

    @Override
    public void onCast(CastSignal signal) {
        Player caster = svc().self().player();
        if (caster == null || buff == null || !buff.canCastSkill()) {
            return;
        }

        //★ 顺序修复（契约 §2-B）：先判世界 / 取落点，**再**扣能量。
        //  旧顺序是"先把 15 点能量扣掉，再判 world == null 早退"⇒ 世界无效时白扣能量、
        //  技能什么也没做、还不进冷却（玩家看见"按了、能量没了、没冷却"）。
        World world = caster.getWorld();
        Location center = caster.getLocation().clone();
        if (world == null) {
            return;
        }

        //能量门槛（声明耗能由 currentEnergy() 读出；不足 ⇒ 不施放、不进冷却）
        if (energy != null && !energy.tryConsume(ENERGY_COST)) {
            return;
        }

        // ★ 施法台词：一次吐 1~3 句（砸地风格 + 泛光白 + 颤抖），间隔约 0.35 秒
        if (floatingText != null) {
            floatingText.onCast(caster);
        }

        //★ 2026-10-31 需求：一技能正中心生成巨大的粒子十字架，正面朝向施法者的视角
        MatinaRageVfx.holyCross(world, center, caster.getEyeLocation().getDirection());

        //① 施放本身的场面：药光 + 海晶灯的音效
        MatinaRageVfx.dustRing(world, center.clone().add(0d, 0.2d, 0d), EFFECT_RADIUS,
                64, 0d, MatinaRageVfx.HOLY_WHITE, 0.9f);
        MatinaRageVfx.boneMeal(world, center.clone().add(0d, 1.2d, 0d));
        world.playSound(center, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.6f);

        int healedCount = 0;

        //② 范围内逐个判定阵营：同阵营（**含施法者自己**）⇒ 治疗；不同阵营 ⇒ 三重减益
        //   ★ 2026-10-17 修复：旧实现第一行就 `candidate.equals(caster) → continue`，
        //     把施法者自己排除在治疗名单外 ⇒ 「洒药」永远治不到自己。
        //     现在自己按**同阵营**处理（且用 equals 短路，绝不走 afflict 分支）。
        for (Player candidate : center.getNearbyPlayers(EFFECT_RADIUS)) {
            if (candidate == null || !isAlive(candidate)) {
                continue;
            }
            boolean self = candidate.equals(caster);
            boolean hostile = !self
                    && svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId());
            if (isHealTarget(self, hostile)) {
                if (heal(world, candidate)) {
                    healedCount++;
                }
            } else {
                afflict(world, candidate);
            }
        }

        //③「每有一名角色接受治疗，增加 1 点狂暴值」
        if (kuang != null && healedCount > 0) {
            kuang.addKuang(healedCount);
        }

        //④ 冷却由本组件在施放成功处按声明值启动（组件自持冷却）
        startCooldown();
    }

    /**
     * **目标分类**（纯函数 ⇒ 离线可测）：{@code true} = 治疗，{@code false} = 三重减益。
     *
     * <p>两条规则，顺序即语义：
     * <ol>
     *   <li><b>自己恒为治疗</b>（{@code self ⇒ true}）—— 满足「可以给自己回复生命」，
     *       同时是一道<b>自伤屏障</b>：即使阵营判定把自家人算成敌对，也绝不会给自己上毒；</li>
     *   <li>其余按阵营：非敌对 ⇒ 治疗；敌对 ⇒ 减益。</li>
     * </ol>
     */
    public static boolean isHealTarget(boolean self, boolean hostile) {
        return self || !hostile;
    }

    /**
     * **【同阵营形态】治疗一名同阵营角色**：回血 + 爱心 + 骨粉 + 升级音效；返回是否真的结算了治疗。
     * <p>★ **本形态只给加成、不给任何负面效果**（需求：对同阵营的只会给与加成而不会给予负面效果）
     * —— 负面效果一律走 {@link #afflict(World, Player)}，两条分支互斥。
     */
    private boolean heal(World world, Player ally) {
        if (vitals == null) {
            return false;
        }
        vitals.heal(ally, ALLY_HEAL);
        //★ 2026-11-15 需求：同阵营额外恢复 15 点特殊值 + 3 秒速度 III
        if (sante != null) {
            Player self = svc().self().player();
            if (self != null && self.equals(ally)) {
                sante.increase(ALLY_SANTE);
            } else {
                sante.increaseSanTE(ally.getUniqueId(), ALLY_SANTE);
            }
        }
        ally.addPotionEffect(PotionEffectType.SPEED.createEffect(ALLY_SPEED_TICKS, ALLY_SPEED_AMPLIFIER));

        Location base = ally.getLocation().clone();
        MatinaRageVfx.hearts(world, base.clone().add(0d, 2.2d, 0d), 4, 0.4d);
        MatinaRageVfx.boneMeal(world, base.clone().add(0d, 1.0d, 0d));
        world.playSound(base, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
        return true;
    }

    /**
     * **【敌方形态】对一名不同阵营角色施加三重减益**（缓慢 II / 凋零 II / 虚弱 II，各 3 秒）
     * + 两条敌方特效。
     *
     * <p>★ **本形态只给负面、不给任何增益**（需求：对敌人只会给与负面效果而没有增益）。
     *
     * <p><b>★ 修复记录 —— 减益曾经全部落在施法者自己身上</b>：
     * 旧实现走 {@code buff.applyPotionEffect(...)}，而 {@link BuffComponent} 的
     * {@code applyPotionEffect} 是**只作用于自己**的口（内部写死
     * {@code svc().self().player().addPotionEffect(...)}，**没有目标重载**）⇒
     * 这三条减益实际加在**马提娜自己**身上，敌人一点都没吃到。
     * 表现正是"对同阵营的（自己）被给了负面效果、对敌人的却没有负面效果"。
     * <p>对**他人**施药的既有写法 = 直接 {@code target.addPotionEffect(...)}
     * （先例：{@code RedEvilShockSkill} / {@code SinThornEntangleSkill}）—— 本方法照此改。
     * 另：不经 {@code buff} 也就**不会**把敌人的减益记进**自己**的药水账本
     * （{@code clearAppliedPotionEffects} 只会清自己身上的），语义更干净。
     */
    private void afflict(World world, Player enemy) {
        //★ 落在【敌人】身上：直接用目标自身的 addPotionEffect（不能用 buff 那个"只作用自己"的口）
        enemy.addPotionEffect(PotionEffectType.SLOWNESS.createEffect(DEBUFF_DURATION_TICKS, DEBUFF_AMPLIFIER));
        enemy.addPotionEffect(PotionEffectType.WITHER.createEffect(DEBUFF_DURATION_TICKS, DEBUFF_AMPLIFIER));
        //★ 2026-11-14：登记"凋零期间清受击无敌帧"，否则凋零跳会留下长时间无敌帧吞掉普攻
        MatinaDotTracker.track(enemy, DEBUFF_DURATION_TICKS);
        enemy.addPotionEffect(PotionEffectType.WEAKNESS.createEffect(DEBUFF_DURATION_TICKS, DEBUFF_AMPLIFIER));

        Location base = enemy.getLocation().clone();
        //村民愤怒粒子 + 旋转上升的紫色粒子
        MatinaRageVfx.villagerAngry(world, base.clone().add(0d, 1.8d, 0d));
        MatinaRageVfx.purpleRising(world, base.clone().add(0d, 0.2d, 0d), 2.2d, 0d, 14);
        //僵尸村民转变音效（2 倍速）
        world.playSound(base, Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 1f, 2f);
    }

    /** 存活判定（死亡 / 死亡界面 / 已下线一律排除）。 */
    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    /** **闸门放行？**（基类不查容器 ⇒ 用本组件自己的字段判）。 */
    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    /** **当前能量**：本组件参与能量维度（声明耗能 15）⇒ 读能量组件的真值。 */
    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    //契约 §2-B：原来那个"缺能时给结构空位补附魔光效"的 buildItem() 覆写已删除 ——
    //  基类 buildItem() 的"资源缺失"分支本来就会给结构空位加发光（S8），角色侧不必重复画。
}
