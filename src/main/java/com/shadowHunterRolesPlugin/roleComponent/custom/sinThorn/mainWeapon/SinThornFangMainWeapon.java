package com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.mainWeapon;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive.LawWordPassive;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.List;

/** 「罪棘」主武器「罪棘之牙」（下界合金斧），攻击冷却 0.5 秒，攻速统一压到 100，命中造成 8 点物理伤害（带击退）并经 {@link LawWordPassive#applyLaw} 挂上「律法之言」罪罚。 */
public class SinThornFangMainWeapon extends MainWeapon {

    public static final String ID = "sinThorn_mainWeapon_fang";

    private static final double ATTACK_DAMAGE = 8.0;

    private static final double ATTACK_KNOCKBACK = 1.0;

    private static final int ATTACK_COOLDOWN_TICKS = 10;

    private static final double ATTACK_SPEED_VALUE = 100d;

    private static final NamespacedKey ATTACK_SPEED_KEY =
            KeyFactory.Registry.of("sinThorn_fang_attack_speed");

    private VitalsComponent vitals;
    private BuffComponent buff;

    private LawWordPassive lawWord;

    public SinThornFangMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends MainWeapon.Specification<SinThornFangMainWeapon> {

        public Specification() {
            super(Component.text("罪棘之牙"),
                    List.of(
                            Component.text("召唤者的尖牙：攻击造成8点物理伤害，并施加「律法之言」——15秒内每0.5秒削减目标1点特殊值"),
                            Component.text("=============================="),
                            Component.text("进化:"),
                            Component.text("1-你负以荆棘,获得抗性1"),
                            Component.text("2-你负以罪孽,[罪棘]每次被动攻击获得1秒生命恢复4"),
                            Component.text("3-你负以善良,[律法之言]攻击力上升"),
                            Component.text("4-你负以丑恶,[罪恶的辩护]使用时回复16点生命"),
                            Component.text("5-你负以公正,[审判孤刺]上升10点伤害可以直接处决30血以下目标"),
                            Component.text("=============================="),
                            Component.text("被动:"),
                            Component.text("罪棘: 7格内的敌人每1.5秒被召唤者尖牙撕咬,受到6点伤害并损失4点特殊值"),
                            Component.text("律法之言: 每次攻击附加15秒罪罚,每0.5秒削减目标1点特殊值")
                    ),
                    Material.NETHERITE_AXE,
                    ATTACK_COOLDOWN_TICKS);
            requires(VitalsComponent.class).requires(BuffComponent.class).requires(LawWordPassive.class);
        }

        @Override
        public SinThornFangMainWeapon create(String id, ComponentServicesPort services) {
            return new SinThornFangMainWeapon(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        lawWord = svc().components().get(LawWordPassive.class);
    }

    /** 处理近战命中，先判 0.5 秒冷却闸门，再结算伤害、挂上罪罚并启动冷却。 */
    @Override
    public void onAttack(AttackSignal signal) {
        if (isCoolingDown()) {
            return;
        }

        Player attacker = svc().self().player();
        Player victim = signal.victim();

        if (victim != null) {
            vitals.physicalDamage(victim, attacker, ATTACK_DAMAGE, ATTACK_KNOCKBACK);

            if (lawWord != null) {
                lawWord.applyLaw(victim.getUniqueId());
            }

            victim.spawnParticle(Particle.DUST,
                    victim.getLocation().clone().add(0, 1, 0), 8, 0.4, 0.4, 0.4,
                    new Particle.DustOptions(Color.fromRGB(90, 20, 40), 1f));
        }

        attacker.getWorld().playSound(attacker.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 1.8f);

        startCooldown();
    }

    @Override
    protected boolean canUse() {
        return buff.canUseMainWeapon();
    }

    /** 构建主武器物品并统一将攻速修饰符设为 {@value #ATTACK_SPEED_VALUE}。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        applyAttackSpeed(meta);
        stack.setItemMeta(meta);
        return stack;
    }

    /** 以固定键先移除再添加攻速修饰符，避免重复构建时叠加。 */
    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }
}
