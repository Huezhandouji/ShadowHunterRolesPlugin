package com.shadowHunterRolesPlugin.command;
import com.shadowHunterRolesPlugin.command.ComponentOperationDispatcher;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** 校验 {@link ComponentOperationDispatcher#resolve(List, String)} 的组件定位、0 基下标消歧与拒绝分类。 */
public class ComponentOperationDispatcherTest {

    private static ComponentServicesPort inertServices() {
        return new ComponentServicesPort(null, null, null);
    }

    private static final class Stub extends RoleComponent {
        Stub(String id) {
            super(id, inertServices());
        }
    }

    private static List<RoleComponent> components(String... ids) {
        return java.util.Arrays.stream(ids).map(Stub::new).map(RoleComponent.class::cast).toList();
    }

    // ===== 唯一定位 =====

    /** 单份组件未给下标时返回 {@code OK} 并命中该组件。 */
    @Test
    public void singleMatchWithoutIndexIsOk() {
        List<RoleComponent> list = components("energy", "sanTE");
        ComponentOperationDispatcher.Resolution r = ComponentOperationDispatcher.resolve(list, "energy");
        assertEquals(ComponentOperationDispatcher.Resolution.Kind.OK, r.kind());
        assertSame("目标 = 命中那一份", list.get(0), r.target());
        assertEquals("id", "energy", r.id());
        assertNull("未给下标 ⇒ index 为 null", r.index());
        assertEquals("可用 id 按首次出现顺序去重", List.of("energy", "sanTE"), r.availableIds());
    }

    /** 单份组件显式指定 {@code #0} 时合法命中。 */
    @Test
    public void singleMatchWithExplicitZeroIndexIsOk() {
        List<RoleComponent> list = components("energy");
        ComponentOperationDispatcher.Resolution r = ComponentOperationDispatcher.resolve(list, "energy#0");
        assertEquals(ComponentOperationDispatcher.Resolution.Kind.OK, r.kind());
        assertSame(list.get(0), r.target());
        assertEquals("0 基下标", Integer.valueOf(0), r.index());
    }

    // ===== 拒绝分类 =====

    /** 命中 0 份时返回 {@code NO_SUCH_ID} 并附带可用组件 id 列表。 */
    @Test
    public void unknownIdIsRefusedWithAvailableIds() {
        ComponentOperationDispatcher.Resolution r =
                ComponentOperationDispatcher.resolve(components("energy", "sanTE"), "nope");
        assertEquals(ComponentOperationDispatcher.Resolution.Kind.NO_SUCH_ID, r.kind());
        assertNull("回绝 ⇒ 无目标", r.target());
        assertEquals("列出可用 id", List.of("energy", "sanTE"), r.availableIds());
    }

    /** 空 id 或仅含 {@code #0} 时按未知 id 拒绝。 */
    @Test
    public void emptyIdIsRefused() {
        ComponentOperationDispatcher.Resolution r = ComponentOperationDispatcher.resolve(components("energy"), "#0");
        assertEquals(ComponentOperationDispatcher.Resolution.Kind.NO_SUCH_ID, r.kind());
        assertTrue("可用 id 仍被列出", r.availableIds().contains("energy"));
    }

    /** 同 id 多份且未给下标时返回 {@code AMBIGUOUS}。 */
    @Test
    public void duplicateIdWithoutIndexIsAmbiguous() {
        ComponentOperationDispatcher.Resolution r =
                ComponentOperationDispatcher.resolve(components("dup", "dup"), "dup");
        assertEquals(ComponentOperationDispatcher.Resolution.Kind.AMBIGUOUS, r.kind());
        assertNull("歧义 ⇒ 无目标", r.target());
        assertEquals("命中份数（供 0 基提示）", 2, r.matches());
    }

    /** 同 id 多份并指定 0 基下标时精确定位到对应实例。 */
    @Test
    public void indexDisambiguatesDuplicates() {
        List<RoleComponent> list = components("dup", "dup", "energy");
        ComponentOperationDispatcher.Resolution first = ComponentOperationDispatcher.resolve(list, "dup#0");
        ComponentOperationDispatcher.Resolution second = ComponentOperationDispatcher.resolve(list, "dup#1");
        assertEquals(ComponentOperationDispatcher.Resolution.Kind.OK, first.kind());
        assertEquals(ComponentOperationDispatcher.Resolution.Kind.OK, second.kind());
        assertSame("0 基 = 第一份", list.get(0), first.target());
        assertSame("0 基 = 第二份", list.get(1), second.target());
    }

    /** 下标非数字、为负或越界时返回 {@code BAD_INDEX}。 */
    @Test
    public void malformedIndexIsRefused() {
        List<RoleComponent> list = components("energy");
        for (String bad : List.of("energy#abc", "energy#-1", "energy#1", "energy#")) {
            ComponentOperationDispatcher.Resolution r = ComponentOperationDispatcher.resolve(list, bad);
            assertEquals("'" + bad + "' 必须回绝", ComponentOperationDispatcher.Resolution.Kind.BAD_INDEX, r.kind());
            assertNull("回绝 ⇒ 无目标", r.target());
        }
    }

    /** 以最后一个 {@code #} 作为下标分隔符。 */
    @Test
    public void lastHashIsTheSeparator() {
        ComponentOperationDispatcher.Resolution r =
                ComponentOperationDispatcher.resolve(components("energy"), "energy#0#1");
        assertEquals("'energy#0' 不是已知 id ⇒ 未知 id", ComponentOperationDispatcher.Resolution.Kind.NO_SUCH_ID, r.kind());
        assertEquals("id 取最后一个 # 之前的部分", "energy#0", r.id());
    }

    /** 可用 id 列表去重并保持首次出现顺序。 */
    @Test
    public void availableIdsAreDeduplicatedInOrder() {
        assertEquals(List.of("a", "b"), ComponentOperationDispatcher.availableIds(components("a", "b", "a")));
        assertEquals("空容器 ⇒ 空表（不抛 ✓）", List.of(), ComponentOperationDispatcher.availableIds(List.of()));
    }
}
