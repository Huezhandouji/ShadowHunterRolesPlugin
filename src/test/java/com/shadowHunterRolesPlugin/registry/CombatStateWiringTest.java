package com.shadowHunterRolesPlugin.registry;

import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验注册表中每个角色都装配了内建战斗状态组件且未残留旧自动恢复组件。 */
public class CombatStateWiringTest {

    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    private static RoleLoader loader() {
        return new RoleLoader(Logger.getLogger("CombatStateWiringTest"));
    }

    /** 每个角色恰好挂载一个 {@code combatState} 组件。 */
    @Test
    public void everyRoleGetsCombatStateAndLegacyAutoRecoverIsGone() {
        Set<String> checked = new LinkedHashSet<>();
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            String roleId = definition.id();
            Role role = definition.builder().get().build();
            role.verifyDependencies();

            Set<String> present = role.getComponents().keySet();
            assertTrue(roleId + " 缺战斗状态组件 combatState，实际 = " + present,
                    present.contains("combatState"));
            assertFalse(roleId + " 仍注册旧的 autoRecoverSanTEPassive（会与脱战恢复双重回血），实际 = " + present,
                    present.contains("autoRecoverSanTEPassive"));
            assertTrue(roleId + " 的必需依赖不完整: " + role.missingRequiredDependencies(),
                    role.missingRequiredDependencies().isEmpty());

            checked.add(roleId);
        }
        assertEquals("注册表角色数变了：战斗状态覆盖也要同步", 14, checked.size());
        assertTrue("示例角色也必须挂战斗状态（framework demo 同样吃框架）",
                checked.contains("self_update_example"));
    }
}
