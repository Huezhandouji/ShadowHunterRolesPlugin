package com.shadowHunterRolesPlugin.core;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ComponentDependencyException;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/** 校验 {@link Role#verifyDependencies()} 允许组件间环形依赖，同时保持自环与缺必需依赖的失败校验。 */
public class ComponentCycleAllowedTest {

    public static final class CycleComponentA extends RoleComponent {
        public CycleComponentA(String id, ComponentServicesPort services) {
            super(id, services);
        }
    }

    public static final class CycleComponentB extends RoleComponent {
        public CycleComponentB(String id, ComponentServicesPort services) {
            super(id, services);
        }
    }

    public static final class SpecA extends RoleComponent.Specification<CycleComponentA> {
        public SpecA(boolean requireB) {
            super("CycleA");
            if (requireB) requires(CycleComponentB.class);
        }

        @Override
        public CycleComponentA create(String id, ComponentServicesPort services) {
            throw new AssertionError("assembly-time check must not create instances (A)");
        }
    }

    public static final class SpecB extends RoleComponent.Specification<CycleComponentB> {
        public SpecB(boolean requireA) {
            super("CycleB");
            if (requireA) requires(CycleComponentA.class);
        }

        @Override
        public CycleComponentB create(String id, ComponentServicesPort services) {
            throw new AssertionError("assembly-time check must not create instances (B)");
        }
    }

    private static Role onlyARequiringB() {
        return new Role.Builder("r_cycle_missing").addComponent("c_a", new SpecA(true)).build();
    }

    // ===== 互环与缺依赖校验 =====

    /** 两组件互相声明为必需依赖时装配校验通过。 */
    @Test
    public void mutualCycleAssemblesSuccessfully() {
        Role role = new Role.Builder("r_cycle_mutual")
                .addComponent("c_a", new SpecA(true))
                .addComponent("c_b", new SpecB(true))
                .build();

        role.verifyDependencies();
        assertTrue("互环的缺依赖清单必须为空，实际 = " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());

        assertEquals(2, role.getComponents().size());
        assertTrue(role.getComponents().containsKey("c_a"));
        assertTrue(role.getComponents().containsKey("c_b"));
    }

    // ===== 自环与缺依赖 =====

    /** 组件依赖自身时按缺必需依赖失败并点名缺失类型。 */
    @Test
    public void selfCycleStillFailsAsMissingDependency() {
        Role role = new Role.Builder("r_cycle_self")
                .addComponent("c_a", new SpecA(false).requires(CycleComponentA.class))
                .build();

        ComponentDependencyException e = assertThrows(ComponentDependencyException.class, role::verifyDependencies);
        assertTrue("消息必须点名组件 id，实际 = " + e.getMessage(), e.getMessage().contains("'c_a'"));
        assertTrue("消息必须点名缺的类型，实际 = " + e.getMessage(),
                e.getMessage().contains(CycleComponentA.class.getName()));
        assertTrue("消息必须仍是'缺必需依赖'的形态（不得出现环字样），实际 = " + e.getMessage(),
                e.getMessage().contains("requires missing component type"));
        assertEquals("自环必须恰好报一条，实际 = " + role.missingRequiredDependencies(),
                1, role.missingRequiredDependencies().size());
    }

    // ===== 缺失必需依赖 =====

    /** 缺少必需依赖时抛出异常并点名缺失类型。 */
    @Test
    public void missingRequiredDependencyStillFails() {
        Role role = onlyARequiringB();

        ComponentDependencyException e = assertThrows(ComponentDependencyException.class, role::verifyDependencies);
        assertTrue("消息必须点名缺的类型，实际 = " + e.getMessage(),
                e.getMessage().contains(CycleComponentB.class.getName()));
        assertTrue("消息必须点名角色 id，实际 = " + e.getMessage(), e.getMessage().contains("'r_cycle_missing'"));
        assertTrue("消息必须点名组件 id，实际 = " + e.getMessage(), e.getMessage().contains("'c_a'"));
        assertEquals(1, role.missingRequiredDependencies().size());
    }

    /** 补齐依赖后装配校验通过。 */
    @Test
    public void sameRoleSucceedsOnceTheDependencyIsPresent() {
        Role role = new Role.Builder("r_cycle_missing")
                .addComponent("c_a", new SpecA(true))
                .addComponent("c_b", new SpecB(false))
                .build();

        role.verifyDependencies();
        assertTrue(role.missingRequiredDependencies().isEmpty());
    }

    /** 确认 {@link Role} 不再暴露独立的环检测公共入口。 */
    @Test
    public void cycleDetectorEntryPointIsGone() {
        boolean present = false;
        for (java.lang.reflect.Method m : Role.class.getMethods()) {
            if (m.getName().equals("dependencyCycles")) present = true;
        }
        assertTrue("Role.dependencyCycles() 应已随 t68 删除（环已允许，留着它只会误导读者）", !present);
    }
}
