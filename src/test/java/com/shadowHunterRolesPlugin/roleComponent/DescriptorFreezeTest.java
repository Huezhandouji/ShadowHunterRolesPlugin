package com.shadowHunterRolesPlugin.roleComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;

import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarSpecification;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoBloodySlashSkill;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/** 校验 {@code RoleComponent.Specification} 的栏位范围校验、冻结约束与装配期快速失败。 */
public class DescriptorFreezeTest {

    private static HotbarSpecification<?> fresh() {
        return new MikomakoBloodySlashSkill.Specification();
    }

    /** 描述符 id 初始为 null，绑定后可重复幂等绑定。 */
    @Test
    public void idIsBoundAtAssemblyTime() {
        HotbarSpecification<?> spec = fresh();
        assertEquals("未装配的描述符不得自报 id", null, spec.getId());
        spec.bindId("bound_id");
        assertEquals("bindId 后 id 必须与注册处同值", "bound_id", spec.getId());
        spec.bindId("bound_id"); 
        assertEquals("bound_id", spec.getId());
    }

    /** 未设置栏位时 {@code hasSlot()} 为 false 且读取 {@code slot()} 抛出异常。 */
    @Test
    public void missingSlotIsAbsenceNotSentinel() {
        HotbarSpecification<?> spec = fresh();
        assertFalse(spec.hasSlot());
        assertThrows(IllegalStateException.class, spec::slot);
    }

    /** 设置栏位后正确反映在描述符与快照中。 */
    @Test
    public void slotIsReadableAfterSetAndInSnapshot() {
        HotbarSpecification<?> spec = fresh();
        spec.setSlot(4);
        assertTrue(spec.hasSlot());
        assertEquals(4, spec.slot());
        RoleComponent.Specification.Snapshot snapshot = spec.freeze();
        assertNotNull(snapshot);
        assertNotNull("快照必须带工厂（装配表只持有它）", snapshot.getFactory());
    }

    /** 栏位越界时抛出 {@link IllegalArgumentException}。 */
    @Test
    public void slotOutOfRangeThrows() {
        assertThrows(IllegalArgumentException.class, () -> fresh().setSlot(-1));
        assertThrows(IllegalArgumentException.class, () -> fresh().setSlot(HotbarSpecification.MAX_SLOT + 1));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> fresh().setSlot(HotbarSpecification.MAX_SLOT + 1));
        assertEquals("Slot must be between 0 and " + HotbarSpecification.MAX_SLOT + ", got: "
                + (HotbarSpecification.MAX_SLOT + 1), e.getMessage());
    }

    /** 栏位上界 {@value HotbarSpecification#MAX_SLOT} 为闭区间，覆盖玩家背包全部槽位。 */
    @Test
    public void slotBoundaryIsInclusive() {
        HotbarSpecification<?> spec = fresh();
        spec.setSlot(HotbarSpecification.MAX_SLOT);
        assertTrue("上界本身必须可设（闭区间）", spec.hasSlot());
        assertEquals(HotbarSpecification.MAX_SLOT, spec.slot());

        assertEquals("上界冻住：41 个背包槽位 ⇒ 合法索引 0..40", 40, HotbarSpecification.MAX_SLOT);
        assertThrows(IllegalArgumentException.class,
                () -> fresh().setSlot(HotbarSpecification.MAX_SLOT + 1));
    }

    /** 重复修改栏位到不同位置时抛出 {@link IllegalStateException}。 */
    @Test
    public void slotCannotBeMovedSilently() {
        HotbarSpecification<?> spec = fresh();
        spec.setSlot(1);
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> spec.setSlot(2));
        assertTrue("文案要点名旧位置", e.getMessage().contains("already assigned to 1"));
    }

    /** 描述符冻结后再修改属性时抛出 {@link IllegalStateException}。 */
    @Test
    public void frozenSpecificationRejectsFurtherChanges() {
        HotbarSpecification<?> spec = fresh();
        spec.setSlot(1);
        spec.freeze();
        IllegalStateException a = assertThrows(IllegalStateException.class, () -> spec.setSlot(2));
        IllegalStateException b = assertThrows(IllegalStateException.class, () -> spec.bindId("other_id"));
        assertTrue(a.getMessage().contains("frozen"));
        assertTrue(b.getMessage().contains("frozen"));
    }

    /** 热键栏描述符未设置栏位即冻结时抛出 {@link IllegalStateException}。 */
    @Test
    public void freezeWithoutSlotThrows() {
        HotbarSpecification<?> spec = fresh();
        IllegalStateException e = assertThrows(IllegalStateException.class, spec::freeze);
        assertTrue("文案要点名必须先 setSlot", e.getMessage().contains("must be given a slot"));
    }

    /** 冻结后描述符仍保留原栏位值，仅封锁写入口。 */
    @Test
    public void descriptorKeepsTheSlotValueThatWasSetBeforeFreeze() {
        HotbarSpecification<?> spec = fresh();
        spec.setSlot(3);
        RoleComponent.Specification.Snapshot snapshot = spec.freeze();
        assertEquals("冻结后描述符仍持有栏位 3", 3, spec.slot());
        assertNotNull("快照必须带工厂（装配表只持有它）", snapshot.getFactory());
    }
}
