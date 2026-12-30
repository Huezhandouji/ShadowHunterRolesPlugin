package com.shadowHunterRolesPlugin.roleComponent.builtin.attack;

import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.registry.RoleLoader;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.logging.Logger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 背包展示物品的**离线可测部分**（2026-11-11 需求）。
 *
 * <p>离线环境构造 {@code ItemStack} 会触发 Paper 的 RegistryAccess（无服务器上下文），
 * 因此这里只钉"描述符声明值 + 全角色装配"：材质 / 数量 / 名称 / lore 非空，
 * 以及 {@code withBuiltIns} 是否真的把两个展示组件装进所有角色。
 * 真正的物品外观与槽位占用行为由进服验证。
 */
public class AttackPowerDisplayItemTest {

    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    @Test
    public void everyRoleShipsBothAttackPowerDisplays() {
        RoleLoader loader = new RoleLoader(Logger.getLogger("AttackPowerDisplayItemTest"));
        for (RoleLoader.Definition definition : loader.defaultDefinitions()) {
            Role role = definition.builder().get().build();
            assertTrue("角色 " + definition.id() + " 缺基础攻击力展示组件",
                    role.getComponents().containsKey(AttackPowerDisplayComponent.BASE_ID));
            assertTrue("角色 " + definition.id() + " 缺基础特殊值攻击力展示组件",
                    role.getComponents().containsKey(AttackPowerDisplayComponent.SPECIAL_ID));
        }
    }

    @Test
    public void baseAttackDisplayIsRedDyeWithCountTen() {
        AttackPowerDisplayComponent.BaseSpecification spec =
                new AttackPowerDisplayComponent.BaseSpecification();
        assertEquals(Material.RED_DYE, spec.material());
        assertEquals("数量 = 基础攻击力", 10, spec.amount());
        assertNotNull(spec.getItemName());
        assertTrue("必须有 red 名称/说明", !spec.getItemLore().isEmpty());
    }

    @Test
    public void specialAttackDisplayIsPurpleDyeWithCountFive() {
        AttackPowerDisplayComponent.SpecialSpecification spec =
                new AttackPowerDisplayComponent.SpecialSpecification();
        assertEquals(Material.PURPLE_DYE, spec.material());
        assertEquals("数量 = 基础特殊值攻击力", 5, spec.amount());
        assertNotNull(spec.getItemName());
        assertTrue("必须有 purple 名称/说明", !spec.getItemLore().isEmpty());
    }
}
