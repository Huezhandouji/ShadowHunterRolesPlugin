package com.shadowHunterRolesPlugin.roleComponent.custom.lin.mainWeapon;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinAttackDebuff;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.skill.LinTripleStrikeSkill;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Random;

/**
 * 「林」主武器「铁血镇压者」，造成 8 点物理伤害与 4 到 10 点特殊值伤害并回复 1 点能量，命中附加 5 秒攻击削弱、紫色粒子与破碎音效，同时联动「三重打击」消耗强化层数。
 * <p>近战攻击冷却 0.2 秒由本组件在 {@link #onAttack} 入口自行拦截。
 */
public class LinIronBloodMainWeapon extends MainWeapon {

    public static final String ID = "lin_mainWeapon_ironBlood";

    public static final double ATTACK_DAMAGE = 8.0d;

    public static final int SANTE_MIN = 4;

    public static final int SANTE_MAX = 10;

    public static final int ENERGY_PER_HIT = 1;

    private static final double ATTACK_KNOCKBACK = 0.4d;

    public static final int ATTACK_COOLDOWN_TICKS = 4;

    private static final double ATTACK_SPEED_VALUE = 100d;

    private static final NamespacedKey ATTACK_SPEED_KEY =
            new NamespacedKey("shadowhunterroles", "lin_iron_blood_attack_speed");

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private EnergyComponent energy;
    private BuffComponent buff;

    private LinTripleStrikeSkill tripleStrike;

    private final Random random = new Random();

    public LinIronBloodMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends MainWeapon.Specification<LinIronBloodMainWeapon> {

        public Specification() {
            super(Component.text("铁血镇压者"),
                    List.of(
                            Component.text("每次攻击造成8点物理伤害和4~10点特殊值伤害"),
                            Component.text("每次攻击回复1点能量"),
                            Component.text("命中使目标主武器攻击力下降2，持续5秒"),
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

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        tripleStrike = getComponent(LinTripleStrikeSkill.class);
    }

    /** 处理近战命中，先检查 0.2 秒冷却闸门，再结算伤害、削弱、三重打击联动与回能。 */
    @Override
    public void onAttack(AttackSignal signal) {
        if (isCoolingDown()) {
            return;
        }

        Player attacker = svc().self().player();
        Player victim = signal.victim();
        if (attacker == null) {
            return;
        }

        if (victim != null) {
            vitals.physicalDamage(victim, attacker, ATTACK_DAMAGE, ATTACK_KNOCKBACK);

            int santeDamage = rollSanTEDamage(random.nextInt(SANTE_MAX - SANTE_MIN + 1));
            sante.decreaseSanTE(victim.getUniqueId(), santeDamage);

            LinAttackDebuff.apply(victim, Bukkit.getCurrentTick());

            if (tripleStrike != null) {
                tripleStrike.onBasicAttackLanded(attacker, victim);
            }

            LinVfx.ironBloodHit(victim.getWorld(), victim.getLocation().clone().add(0d, 1d, 0d));
            LinSound.ironBloodShatterSound(victim.getWorld(), victim.getLocation());
            LinSound.ironBloodImpactSound(victim.getWorld(), victim.getLocation());
        }

        if (energy != null) {
            energy.increase(ENERGY_PER_HIT);
        }

        startCooldown();
    }

    /** 将 {@code 0..(SANTE_MAX-SANTE_MIN)} 的随机值映射为闭区间内的特殊值伤害。 */
    public static int rollSanTEDamage(int roll) {
        int span = SANTE_MAX - SANTE_MIN + 1;
        int normalized = Math.floorMod(roll, span);
        return SANTE_MIN + normalized;
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canUseMainWeapon();
    }

    /** 构建主武器物品并统一将攻速修饰符设为 {@value #ATTACK_SPEED_VALUE}。 */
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
        stack.setItemMeta(meta);
        return stack;
    }

    /** 以固定键先移除再添加攻速修饰符，防止重复构建时叠加。 */
    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }
}
