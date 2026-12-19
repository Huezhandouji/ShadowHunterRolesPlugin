package com.shadowHunterRolesPlugin.core;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;

import com.shadowHunterRolesPlugin.roleComponent.builtin.AutoRecoverEnergyPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoBloodySlashSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoCircleSlashSkill;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/** 校验 {@link Role.Builder} 装配期的空 id、跨类型重复 id 校验与不可变快照行为。 */
public class AssemblyValidationTest {

    private static Role.Builder builder(String id) {
        return new Role.Builder(id);
    }

    /** 角色 id 为空时抛出 {@link IllegalArgumentException}。 */
    @Test
    public void roleIdMustNotBeEmpty() {
        assertThrows(IllegalArgumentException.class, () -> new Role.Builder(""));
        assertThrows(IllegalArgumentException.class, () -> new Role.Builder("   "));
        assertThrows(IllegalArgumentException.class, () -> new Role.Builder(null));
    }

    /** 组件 id 为空时抛出 {@link IllegalArgumentException}。 */
    @Test
    public void componentIdMustNotBeEmpty() {
        Role.Builder b = builder("r");
        assertThrows(IllegalArgumentException.class,
                () -> b.addComponent("", new MikomakoBloodySlashSkill.Specification().setSlot(1)));
    }

    /** 技能与被动共用命名空间，跨类型重复 id 时抛出异常。 */
    @Test
    public void duplicateIdIsRejectedAcrossFamilies() {
        Role.Builder b = builder("r");
        b.addComponent("c_a", new MikomakoBloodySlashSkill.Specification().setSlot(1));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> b.addComponent("c_a", new MikomakoCircleSlashSkill.Specification().setSlot(2)));
        assertEquals("Skill already registered: c_a", e.getMessage());

        Role.Builder b2 = builder("r2");
        b2.addComponent("c_a", new AutoRecoverEnergyPassive.Specification());
        assertThrows(IllegalArgumentException.class,
                () -> b2.addComponent("c_a", new MikomakoBloodySlashSkill.Specification().setSlot(1)));
    }

    /** 栏位冲突不在装配期拒绝，交由热键栏渲染组件在登记期仲裁。 */
    @Test
    public void assemblyNoLongerRejectsDuplicateSlots() {
        Role.Builder b = builder("r");
        MikomakoBloodySlashSkill.Specification specA = new MikomakoBloodySlashSkill.Specification();
        specA.setSlot(1);
        MikomakoCircleSlashSkill.Specification specB = new MikomakoCircleSlashSkill.Specification();
        specB.setSlot(1);

        b.addComponent("c_a", specA);
        b.addComponent("c_b", specB);

        assertEquals(1, (int) specA.slotOrNull());
        assertEquals(1, (int) specB.slotOrNull());
    }

    /** 正常装配成功并保留描述符栏位与组件数量。 */
    @Test
    public void validAssemblySucceeds() {
        Role.Builder b = builder("r");
        MikomakoBloodySlashSkill.Specification specA = new MikomakoBloodySlashSkill.Specification();
        specA.setSlot(1);
        MikomakoCircleSlashSkill.Specification specB = new MikomakoCircleSlashSkill.Specification();
        specB.setSlot(2);
        b.addComponent("c_a", specA);
        b.addComponent("c_b", specB);
        Role role = b.build();
        assertNotNull(role);
        assertEquals(2, role.getComponents().size());
        assertEquals(1, (int) specA.slotOrNull());
        assertEquals(2, (int) specB.slotOrNull());
        assertTrue(role.getSkillIds().contains("c_a"));
        assertTrue(role.getSkillIds().contains("c_b"));
    }

    /** 同一描述符被多个角色共享时，后续修改不影响已构建角色。 */
    @Test
    public void sharedSpecificationIsFrozenAtFirstAssembly() {
        MikomakoCircleSlashSkill.Specification spec = new MikomakoCircleSlashSkill.Specification();
        spec.setSlot(5);
        Role r1 = builder("r1").addComponent("c_x", spec).build();
        assertThrows(IllegalStateException.class, () -> spec.setSlot(6));
        assertEquals(5, (int) spec.slotOrNull());
    }
}
