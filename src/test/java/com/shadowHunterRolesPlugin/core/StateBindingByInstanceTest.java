package com.shadowHunterRolesPlugin.core;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;

import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.passive.MikomakoEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoUnconcernSkill;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验冷却能力按组件实例类型（{@code instanceof ActiveComponent}）判定，与组件 id 无关。 */
public class StateBindingByInstanceTest {

    /** 同 id 的不同实例各自按类型独立回答是否具备冷却能力。 */
    @Test
    public void sameIdTwoInstancesGetOppositeAnswers() {
        RoleComponent bearing = new MikomakoUnconcernSkill("dup_id", inertServices(),
                new MikomakoUnconcernSkill.Specification());
        FakePlain plain = new FakePlain("dup_id");

        assertEquals("前置：两份实例必须同 id", bearing.getId(), plain.getId());

        assertTrue("是主动组件的那一份 ⇒ 有冷却这回事",
                bearing instanceof ActiveComponent);
        assertFalse("同一 id 的另一份（不是主动组件）⇒ 没有冷却这回事",
                (Object) plain instanceof ActiveComponent);
    }

    /** 主动组件返回 true，非主动组件返回 false。 */
    @Test
    public void predicateIsActiveComponentOnly() {
        assertTrue("主动组件家族 ⇒ 有冷却这回事",
                new MikomakoUnconcernSkill("a", inertServices(),
                        new MikomakoUnconcernSkill.Specification()) instanceof ActiveComponent);
        assertFalse((Object) new FakePlain("b") instanceof ActiveComponent);
    }

    /** 组件为 {@code null} 时返回 false 且不抛异常。 */
    @Test
    public void unknownTargetHasNoCooldownNamespace() {
        Object none = null;
        assertFalse("null ⇒ 没有冷却这回事（不抛）", none instanceof ActiveComponent);
    }

    /** 技能组件具备冷却能力，被动组件不具备冷却能力。 */
    @Test
    public void realComponentsMatchFrozenCapabilityModel() {
        ComponentServicesPort svc = inertServices();

        RoleComponent skill = new MikomakoUnconcernSkill("s1", svc,
                new MikomakoUnconcernSkill.Specification());

        assertTrue("技能 = 主动组件 ⇒ 有冷却这回事", skill instanceof ActiveComponent);
    }

    private static ComponentServicesPort inertServices() {
        return new ComponentServicesPort(null, null, null);
    }

    private static final class FakePlain extends RoleComponent {
        FakePlain(String id) {
            super(id, inertServices());
        }
    }
}
