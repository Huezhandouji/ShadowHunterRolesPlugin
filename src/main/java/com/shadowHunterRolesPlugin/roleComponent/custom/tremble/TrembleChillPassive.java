package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackModifiers;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/**
 * 被动「颤栗」：每次成功造成伤害 ⇒ 目标 2 秒缓慢 2 + 基础攻击力/基础特殊值攻击力各 −1。
 *
 * <p>伤害来源（主武器、震颤、三个技能）统一调用 {@link #chill(Player, Player)}；
 * 本类自身不判定"是否命中"——调用点就是"这次伤害已经结算成功"的事实。
 * <p>攻击力削减写入 {@link AttackModifiers}（目标下次出手时读取），重复命中只刷新时长。
 */
public class TrembleChillPassive extends PassiveSkill {

    /** 本组件的登记 id。 */
    public static final String ID = "tremble_chill";

    /** 减益持续时间（刻）——需求 2 秒。 */
    public static final int DURATION_TICKS = 40;

    /** 缓慢等级（缓慢 2 ⇒ amplifier 1）。 */
    public static final int SLOWNESS_AMPLIFIER = 1;

    /** 基础攻击力 / 基础特殊值攻击力削减量（需求各 −1）。 */
    public static final double ATTACK_REDUCTION = 1.0d;

    /** 攻击力修正账本的来源键（同源刷新不叠层）。 */
    public static final String SOURCE_KEY_PHYSICAL = "tremble_chill_physical";
    public static final String SOURCE_KEY_SPECIAL = "tremble_chill_special";

    public TrembleChillPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 给被震颤命中的目标挂上「颤栗」减益。 */
    public static void chill(Player target, Player source) {
        if (target == null || target.isDead() || !target.isOnline()) {
            return;
        }
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                DURATION_TICKS, SLOWNESS_AMPLIFIER, false, true, true));
        int now = Bukkit.getCurrentTick();
        int until = now + DURATION_TICKS;
        AttackModifiers.set(target.getUniqueId(), SOURCE_KEY_PHYSICAL,
                AttackModifiers.Type.ATTACK_MODIFIER, AttackPower.Kind.PHYSICAL,
                -ATTACK_REDUCTION, until);
        AttackModifiers.set(target.getUniqueId(), SOURCE_KEY_SPECIAL,
                AttackModifiers.Type.ATTACK_MODIFIER, AttackPower.Kind.SPECIAL,
                -ATTACK_REDUCTION, until);
    }

    /** 描述符。 */
    public static final class Specification extends PassiveSkill.Specification<TrembleChillPassive> {

        public Specification() {
            super(Component.text("颤栗"),
                    List.of(Component.text("每次成功造成伤害：目标 2 秒缓慢 2"),
                            Component.text("并使其基础攻击力、基础特殊值攻击力各 −1（2 秒，刷新不叠层）")));
        }

        @Override
        public TrembleChillPassive create(String id, ComponentServicesPort services) {
            return new TrembleChillPassive(id, services, this);
        }
    }
}
