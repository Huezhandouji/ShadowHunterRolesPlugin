package com.shadowHunterRolesPlugin.roleComponent;

import com.shadowHunterRolesPlugin.core.util.DamageUtil;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/** 校验 {@link DamageKind} 枚举值与 {@code DamageUtil}、{@code VitalsComponent} 对应伤害原语签名一致。 */
public class DamageKindTest {

    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    /** 枚举取值集合与声明顺序保持稳定。 */
    @Test
    public void damageKindsAreExactlyTheFourSupportedOnes() {
        List<String> names = new ArrayList<>();
        for (DamageKind kind : DamageKind.values()) {
            names.add(kind.name());
        }
        assertEquals("DamageKind 取值集合变了就必须同步改本测试（并确认全部原语已落地）",
                List.of("PHYSICAL", "TRUE", "EXPLOSION", "PROJECTILE"), names);
    }

    /** 每个伤害类型枚举值都对应 {@code DamageUtil} 与 {@code VitalsComponent} 的完整重载。 */
    @Test
    public void everyKindHasMatchingDamagePrimitives() throws Exception {
        for (DamageKind kind : DamageKind.values()) {
            String pascal = pascalCase(kind);
            String utilMethod = "dealt" + pascal + "Damage";
            String vitalsMethod = pascal.toLowerCase(Locale.ROOT) + "Damage";

            assertNotNull("DamageUtil 缺 " + utilMethod + "（DamageKind." + kind + " 无原语）",
                    DamageUtil.class.getMethod(utilMethod, LivingEntity.class, LivingEntity.class, double.class));
            assertNotNull("VitalsComponent 缺 " + vitalsMethod + "（三参）",
                    VitalsComponent.class.getMethod(vitalsMethod, LivingEntity.class, LivingEntity.class, double.class));
            assertNotNull("VitalsComponent 缺 " + vitalsMethod + "（四参：带击退强度）",
                    VitalsComponent.class.getMethod(vitalsMethod, LivingEntity.class, LivingEntity.class, double.class, double.class));
        }
    }

    /** 统一伤害入口接受枚举、目标玩家与伤害量三参签名。 */
    @Test
    public void unifiedDamageEntryStillAcceptsDamageKind() throws Exception {
        assertNotNull("统一入口 VitalsComponent.damage(Player, double, DamageKind) 不见了",
                VitalsComponent.class.getMethod("damage", Player.class, double.class, DamageKind.class));
    }

    private static String pascalCase(DamageKind kind) {
        String lower = kind.name().toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }
}
