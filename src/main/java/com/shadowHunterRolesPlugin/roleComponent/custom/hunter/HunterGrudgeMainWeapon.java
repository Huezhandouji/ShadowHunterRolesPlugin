package com.shadowHunterRolesPlugin.roleComponent.custom.hunter;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.AttackSignal;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Random;

/**
 * 猎手的主武器「遗愤」，一把下界合金剑。
 * 每次攻击回复自己 4 点生命，造成 6 到 10 点随机物理伤害和 4 到 10 点随机 SanTE 伤害，攻击冷却 0.3 秒。
 * 普攻被标记的敌人会先取走标记，再额外造成 10 点真伤，物品名字色随场上有没有被标记的敌人切换。
 */
public class HunterGrudgeMainWeapon extends MainWeapon {

    public static final String ID = "hunter_mainWeapon_grudge";

    private static final int ATTACK_COOLDOWN_TICKS = 6;

    /** 攻速修饰符的值，用来压掉原版约 12.5 刻的攻击前摇。 */
    private static final double ATTACK_SPEED_VALUE = 100d;

    /** 攻速修饰符的键，先移除再加，反复重绘不叠加。 */
    private static final NamespacedKey ATTACK_SPEED_KEY =
            KeyFactory.Registry.of("hunter_grudge_attack_speed");

    private static final TextColor MARKED_NAME_COLOR = TextColor.color(0xFF55FF);

    public static final int PHYSICAL_DAMAGE_MIN = 6;

    public static final int PHYSICAL_DAMAGE_MAX = 10;

    public static final int SANTE_DAMAGE_MIN = 4;

    public static final int SANTE_DAMAGE_MAX = 10;

    private static final double SELF_HEAL = 4d;

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private HunterPreyPassive prey;
    private HunterEvolutionPassive evolution;
    private HunterStealthSkill stealth;

    /** 只在标记状态变化时用它请求重绘。 */
    private HotbarRenderComponent render;

    /** 上一刻场上是否有被标记的敌人，只在变化时请求重绘。 */
    private boolean lastMarkedState;

    private final Random random = new Random();

    public HunterGrudgeMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 描述符，下界合金剑，说明五行对应攻击效果。 */
    public static final class Specification extends MainWeapon.Specification<HunterGrudgeMainWeapon> {

        public Specification() {
            super(Component.text("遗愤"),
                    List.of(
                            Component.text("每次攻击回复 4 点生命"),
                            Component.text("造成 6~10 点随机物理伤害"),
                            Component.text("造成 4~10 点随机特殊值伤害"),
                            Component.text("普攻被标记的敌人额外造成 10 点灵魂伤害，并消耗掉该标记"),
                            Component.text("攻击冷却 0.3 秒")
                    ),
                    Material.NETHERITE_SWORD,
                    ATTACK_COOLDOWN_TICKS);
            requires(VitalsComponent.class);
            requires(SanTEComponent.class);
            requires(BuffComponent.class);
            requires(HunterPreyPassive.class);
            requires(HunterEvolutionPassive.class);
            requires(HunterStealthSkill.class);
        }

        @Override
        public HunterGrudgeMainWeapon create(String id, ComponentServicesPort services) {
            return new HunterGrudgeMainWeapon(id, services, this);
        }
    }

    // ===== 生命周期 =====

    /** 按约定依赖只在这里取，不在构造器或 {@code awake()} 里取。 */
    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        prey = svc().components().get(HunterPreyPassive.class);
        evolution = svc().components().get(HunterEvolutionPassive.class);
        stealth = svc().components().get(HunterStealthSkill.class);
        render = getComponent(HotbarRenderComponent.class);
        lastMarkedState = hasMarkedPrey();
    }

    /** 与 {@link #start()} 对称，清掉依赖引用。 */
    @Override
    public void stop() {
        vitals = null;
        sante = null;
        buff = null;
        prey = null;
        evolution = null;
        stealth = null;
        render = null;
        lastMarkedState = false;
    }

    /** 场上有没有被标记的敌人发生变化时请求一次重绘，框架只在冷却中逐刻重绘，不请求的话名字色会停在旧状态。 */
    @Override
    public void update() {
        boolean marked = hasMarkedPrey();
        if (marked != lastMarkedState) {
            lastMarkedState = marked;
            if (render != null) {
                render.requestRepaint();
            }
        }
    }

    /** 场上是否有被标记的敌人，标记的真值在 {@link HunterPreyPassive}。 */
    private boolean hasMarkedPrey() {
        return prey != null && prey.markedCount() > 0;
    }

    // ===== 攻击 =====

    /**
     * 普攻命中一名玩家。冷却中时完全不出伤，不结算也不重绘。
     * 先取走被标记敌人的标记再结算，额外伤害取真伤，最后清掉受击无敌帧并启动冷却。
     */
    @Override
    public void onAttack(AttackSignal signal) {
        // 派发侧不替主武器挡冷却，必须先自判
        if (isCoolingDown()) {
            return;
        }
        if (!canUse()) {
            return;
        }
        Player owner = svc().self().player();
        Player victim = signal == null ? null : signal.victim();
        if (owner == null || victim == null || vitals == null) {
            return;
        }

        // 攻击会中断遁形
        if (stealth != null) {
            stealth.breakStealth();
        }

        // 6 到 10 点随机整数物理伤害
        int physical = rollInclusive(random, PHYSICAL_DAMAGE_MIN, PHYSICAL_DAMAGE_MAX);
        vitals.physicalDamage(victim, owner, physical);

        // 4 到 10 点随机整数 SanTE 伤害，扣的是对方的 SanTE
        if (sante != null) {
            int santeDamage = rollInclusive(random, SANTE_DAMAGE_MIN, SANTE_DAMAGE_MAX);
            sante.decreaseSanTE(victim.getUniqueId(), santeDamage);
        }

        // 被标记的敌人先被取走标记，取到就额外造成 10 点真伤并播重特效，否则只是轻量粒子
        boolean markConsumed = prey != null && prey.consumeMark(victim.getUniqueId());
        World world = owner.getWorld();
        Location victimChest = victim.getLocation().clone().add(0d, 1.0d, 0d);
        if (world != null) {
            if (markConsumed) {
                HunterVfx.consumeBurstHunterGrudgeMarkedHit(world, victimChest, victim.getLocation());
                HunterSound.zombieVillagerCureFastHunterGrudgeMarkedHitSound(world, victimChest);
            } else {
                HunterVfx.hitSoulHunterGrudgeAttack(world, victimChest);
            }
        }
        if (markConsumed) {
            vitals.trueDamage(victim, owner, HunterPreyPassive.SOUL_BONUS_DAMAGE);
        }

        vitals.heal(owner, SELF_HEAL);

        // 4 级进化起攻击回复自身 TE
        if (evolution != null && sante != null) {
            int restore = evolution.grudgeSanTERestore();
            if (restore > 0) {
                sante.increase(restore);
            }
        }

        // 扣血后再清一次受击无敌帧，否则目标被其它来源打中时下一击会被吞
        victim.setNoDamageTicks(0);

        startCooldown();
    }

    /** 被眩晕时主武器不可用。 */
    @Override
    protected boolean canUse() {
        return buff == null || buff.canUseMainWeapon();
    }

    // ===== 外观 =====

    /** 在基类成品上压攻速并按标记状态改名字样式，识别键在基类那一步写入。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        applyAttackSpeed(meta);
        applyMarkNameStyle(meta);
        stack.setItemMeta(meta);
        return stack;
    }

    /** 名字色随场上是否有被标记的敌人切换，没有时灰色倾斜，有时亮紫正体。 */
    private void applyMarkNameStyle(ItemMeta meta) {
        Component base = meta.displayName() != null ? meta.displayName() : getDisplayName();
        if (base == null) {
            return;
        }
        boolean marked = hasMarkedPrey();
        meta.displayName(base
                .color(marked ? MARKED_NAME_COLOR : NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, !marked));
    }

    /** 先移除再加攻速修饰符，{@link #buildItem()} 会被反复调用，不去重会叠加。 */
    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }

    /** 闭区间 {@code [min, max]} 的随机整数，两端都含。入参非法时返回 {@code min}。 */
    public static int rollInclusive(Random random, int min, int max) {
        if (random == null || max <= min) {
            return min;
        }
        return min + random.nextInt(max - min + 1);
    }
}
