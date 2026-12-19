package com.shadowHunterRolesPlugin.internal.api;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** 校验 {@code RoleAPIImpl.dispatchOperation} 的组件定位、0 基下标消歧、转发与异常隔离。 */
public class ComponentOperationDispatchTest {

    private static ComponentServicesPort inertServices() {
        return new ComponentServicesPort(null, null, null);
    }

    private static final class ProviderStub extends RoleComponent implements OperationProvider {
        ProviderStub(String id) {
            super(id, inertServices());
        }

        @Override
        public String onOperationCommand(String payload) {
            return "ok:" + payload;
        }
    }

    private static final class PlainStub extends RoleComponent {
        PlainStub(String id) {
            super(id, inertServices());
        }
    }

    private static final class ExplodingStub extends RoleComponent implements OperationProvider {
        ExplodingStub(String id) {
            super(id, inertServices());
        }

        @Override
        public String onOperationCommand(String payload) {
            throw new IllegalStateException("boom");
        }
    }

    private static final class EmptyValueStub extends RoleComponent implements OperationProvider {
        EmptyValueStub(String id) {
            super(id, inertServices());
        }

        @Override
        public String onOperationCommand(String payload) {
            return "";
        }
    }

    private static EnergyComponent energyComponent() {
        return new EnergyComponent("energy", inertServices(), 100, null);
    }

    // ===== 定位失败与消歧 =====

    /** 未知组件 id 返回 {@code null}。 */
    @Test
    public void unknownComponentIdYieldsNull() {
        List<RoleComponent> components = List.of(energyComponent());
        assertNull("命中 0 份 ⇒ 拒绝", RoleAPIImpl.dispatchOperation(components, "nope", "add 5"));
        assertNull("空 id ⇒ 语法不合法", RoleAPIImpl.dispatchOperation(components, "", "add 5"));
    }

    /** 同 id 多份且未给下标时返回 {@code null}。 */
    @Test
    public void duplicateIdWithoutIndexIsRefused() {
        List<RoleComponent> components = List.of(new ProviderStub("dup"), new ProviderStub("dup"));
        assertNull("同 id 两份且未给下标 ⇒ 拒绝",
                RoleAPIImpl.dispatchOperation(components, "dup", "x"));
    }

    /** 同 id 多份时通过 0 基下标精确分发。 */
    @Test
    public void indexDisambiguatesDuplicates() {
        List<RoleComponent> components = List.of(
                new PlainStub("dup"),          
                new ProviderStub("dup"));      
        assertNull("下标 0 = 非 provider ⇒ null", RoleAPIImpl.dispatchOperation(components, "dup#0", "x"));
        assertEquals("下标 1 = provider ⇒ 原样返回", "ok:x", RoleAPIImpl.dispatchOperation(components, "dup#1", "x"));
    }

    /** 下标越界、非数字或为负时返回 {@code null}。 */
    @Test
    public void malformedOrOutOfRangeIndexYieldsNull() {
        List<RoleComponent> components = List.of(new ProviderStub("one"));
        assertEquals("#0 合法（单份也能显式指定 ✓）", "ok:x", RoleAPIImpl.dispatchOperation(components, "one#0", "x"));
        assertNull("越界", RoleAPIImpl.dispatchOperation(components, "one#5", "x"));
        assertNull("非数字", RoleAPIImpl.dispatchOperation(components, "one#abc", "x"));
        assertNull("负数", RoleAPIImpl.dispatchOperation(components, "one#-1", "x"));
        assertNull("空 id + 下标（'#0'）⇒ 语法不合法", RoleAPIImpl.dispatchOperation(components, "#0", "x"));
    }

    // ===== 能力校验与异常隔离 =====

    /** 目标未实现 {@link OperationProvider} 时返回 {@code null}。 */
    @Test
    public void componentWithoutOperationSurfaceYieldsNull() {
        List<RoleComponent> components = List.of(new PlainStub("plain"));
        assertNull("未实现操作面 ⇒ null", RoleAPIImpl.dispatchOperation(components, "plain", "add 5"));
    }

    /** 组件内部抛出异常时捕获并返回 {@code null}。 */
    @Test
    public void componentFailureIsCaughtAndYieldsNull() {
        List<RoleComponent> components = List.of(new ExplodingStub("boom"));
        assertNull("组件抛异常 ⇒ 捕获、回 null（不逃出 ✓）",
                RoleAPIImpl.dispatchOperation(components, "boom", "add 5"));
    }

    /** 返回空字符串表示已识别无回值，与 {@code null} 区分。 */
    @Test
    public void emptyValueIsDistinctFromNull() {
        List<RoleComponent> components = List.of(new EmptyValueStub("quiet"));
        assertEquals("已识别无回值 ⇒ 空串（不是 null ✓）",
                "", RoleAPIImpl.dispatchOperation(components, "quiet", "write-only"));
    }

    // ===== 真实组件分发 =====

    /** 能量组件执行写操作后返回写入后的数值字符串。 */
    @Test
    public void energyComponentHappyPathReturnsValue() {
        List<RoleComponent> components = List.of(energyComponent());
        assertEquals("写操作 ⇒ 回写后状态", "42", RoleAPIImpl.dispatchOperation(components, "energy", "set 42"));
        assertEquals("读操作 ⇒ 回值本身", "42", RoleAPIImpl.dispatchOperation(components, "energy", "current"));
        assertNull("未识别动词 ⇒ null", RoleAPIImpl.dispatchOperation(components, "energy", "frobnicate"));
    }
}
