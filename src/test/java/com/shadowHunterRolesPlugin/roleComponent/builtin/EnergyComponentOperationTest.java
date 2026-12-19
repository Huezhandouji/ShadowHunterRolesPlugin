package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;
import org.junit.Test;

import java.lang.reflect.Method;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 校验 {@code EnergyComponent} 的操作面动词解析、返回值约定、接口形状与监听器列表语义。 */
public class EnergyComponentOperationTest {

    private static final int MAX = 100;

    private static EnergyComponent energy() {
        return new EnergyComponent("energy", new ComponentServicesPort(null, null, null), MAX, null);
    }

    private static final class RecordingListener implements java.util.function.Consumer<EnergyComponent.Change> {
        final java.util.List<EnergyComponent.Change> seen = new java.util.ArrayList<>();

        @Override
        public void accept(EnergyComponent.Change change) {
            seen.add(change);
        }
    }

    // ===== 合法动词 =====

    /** 增加能量返回写入后的当前值。 */
    @Test
    public void addIncreasesEnergy() {
        EnergyComponent energy = energy();
        assertEquals("前置 set 50 ⇒ 回写后值", "50", energy.onOperationCommand("set 50"));
        assertEquals("add 5 ⇒ 回写后值", "55", energy.onOperationCommand("add 5"));
        assertEquals("add 5 后当前能量", 55, energy.current());
    }

    /** 消耗能量返回写入后的当前值。 */
    @Test
    public void consumeDecreasesEnergy() {
        EnergyComponent energy = energy();
        assertEquals("consume 30 ⇒ 回写后值", "70", energy.onOperationCommand("consume 30"));
        assertEquals("consume 30 后当前能量", 70, energy.current());
    }

    /** 设置能量返回写入后的当前值。 */
    @Test
    public void setWritesExactValue() {
        EnergyComponent energy = energy();
        assertEquals("set 42 ⇒ 回写后值", "42", energy.onOperationCommand("set 42"));
        assertEquals("set 42 后当前能量", 42, energy.current());
    }

    /** 读取当前能量无副作用。 */
    @Test
    public void currentIsReadOnly() {
        EnergyComponent energy = energy();
        assertEquals("current ⇒ 回当前值", "100", energy.onOperationCommand("current"));
        assertEquals("只读动词不得改动状态", MAX, energy.current());
    }

    // ===== 非法输入与边界 =====

    /** 未知动词或大小写不符返回 {@code null}。 */
    @Test
    public void unknownVerbIsRejected() {
        EnergyComponent energy = energy();
        assertNull("未知动词必须拒绝（null）", energy.onOperationCommand("frobnicate 1"));
        assertNull("本片试点只接四个动词 ⇒ max 未识别（null）", energy.onOperationCommand("max"));
        assertNull("动词大小写敏感 ⇒ Add 未识别（null）", energy.onOperationCommand("Add 5"));
        assertEquals("拒绝路径不得改动状态", MAX, energy.current());
    }

    /** 空串、空白或 {@code null} 载荷返回 {@code null}。 */
    @Test
    public void emptyPayloadIsRejected() {
        EnergyComponent energy = energy();
        assertNull("null ⇒ 未识别（null）", energy.onOperationCommand(null));
        assertNull("空串 ⇒ 未识别（null）", energy.onOperationCommand(""));
        assertNull("纯空白 ⇒ 未识别（null）", energy.onOperationCommand("   "));
        assertEquals("拒绝路径不得改动状态", MAX, energy.current());
    }

    /** 语法错误、缺参、多参、非数字或负数返回 {@code null}。 */
    @Test
    public void malformedArgumentsAreRejected() {
        EnergyComponent energy = energy();
        assertNull("缺参", energy.onOperationCommand("add"));
        assertNull("非数字", energy.onOperationCommand("add abc"));
        assertNull("多参", energy.onOperationCommand("add 1 2"));
        assertNull("负数", energy.onOperationCommand("add -1"));
        assertNull("只读动词带参", energy.onOperationCommand("current 5"));
        assertNull("set 缺参", energy.onOperationCommand("set"));
        assertEquals("拒绝路径不得改动状态", MAX, energy.current());
    }

    /** 整数溢出返回 {@code null} 且不改状态。 */
    @Test
    public void numericOverflowIsRejected() {
        EnergyComponent energy = energy();
        assertNull("溢出必须拒绝（null）", energy.onOperationCommand("add 99999999999"));
        assertEquals("拒绝路径不得改动状态", MAX, energy.current());
    }

    /** 写操作超界时由组件夹取并返回夹取后的值。 */
    @Test
    public void writesAreClampedByComponent() {
        EnergyComponent energy = energy();
        assertEquals("set 超上限 ⇒ 回 clamp 后的值", "100", energy.onOperationCommand("set 999"));
        assertEquals("set 超上限 ⇒ clamp 到 max", MAX, energy.current());
        assertEquals("add 超上限 ⇒ 回 clamp 后的值", "100", energy.onOperationCommand("add 999"));
        assertEquals("add 超上限 ⇒ clamp 到 max", MAX, energy.current());
    }

    /** 能量不足时消耗操作返回未变的当前值而非 {@code null}。 */
    @Test
    public void insufficientConsumeIsRecognizedButChangesNothing() {
        EnergyComponent energy = energy();
        assertEquals("已识别 ⇒ 回未变的当前值（非 null）",
                "100", energy.onOperationCommand("consume 999"));
        assertEquals("能量不足 ⇒ 不扣、不产生变更", MAX, energy.current());
    }

    /** 校验 {@link OperationProvider} 为独立单方法接口且返回类型为 {@code String}。 */
    @Test
    public void operationProviderIsTopLevelAndFrozenAsSingleMethod() {
        assertNull("OperationProvider 必须是**独立顶层接口**（不内嵌）",
                OperationProvider.class.getEnclosingClass());

        Method[] declared = OperationProvider.class.getDeclaredMethods();
        assertEquals("**冻结为单方法**：不得再加方法 / 默认实现", 1, declared.length);
        assertEquals("返回类型（阶段 13 · t124：布尔换成字符串 ⇒ 组件能把值交出来）",
                String.class, declared[0].getReturnType());
        assertEquals("方法名", "onOperationCommand", declared[0].getName());
        assertEquals("参数个数（v2 定案：只有一个 payload 字符串）", 1, declared[0].getParameterCount());
        assertEquals("参数类型", "java.lang.String", declared[0].getParameterTypes()[0].getName());
        assertFalse("冻结为单方法 ⇒ 不得是默认方法", declared[0].isDefault());

        assertTrue("能量组件必须**选择实现**该接口（试点 ✓）", energy() instanceof OperationProvider);
    }

    // ===== 监听器列表 =====

    /** 监听器按添加顺序收到与夹取结果一致的变更载荷。 */
    @Test
    public void listenersReceiveChangeWithPreviousCurrentAndMaxInRegistrationOrder() {
        EnergyComponent energy = new EnergyComponent("energy", new ComponentServicesPort(null, null, null), MAX, null);
        RecordingListener first = new RecordingListener();
        RecordingListener second = new RecordingListener();
        energy.addListener(energy, first);
        energy.addListener(energy, second);

        assertEquals("添加两条监听", 2, energy.listenerCount());
        energy.set(40);                 
        energy.set(500);                

        assertEquals("第一条收到两次", 2, first.seen.size());
        assertEquals("第一条载荷 = 100→40", 100, first.seen.get(0).previous());
        assertEquals("第一条载荷 = 100→40", 40, first.seen.get(0).current());
        assertEquals("载荷带 max（与旧三参 lambda 逐字相同）", MAX, first.seen.get(0).max());
        assertEquals("clamp 后载荷 = 40→100", 100, first.seen.get(1).current());
        assertEquals("第二条同样收到两次（无条件通知 ✓）", 2, second.seen.size());
        assertEquals("两条载荷逐条相同", first.seen.get(0).current(), second.seen.get(0).current());
    }

    /** 按引用移除监听器后不再接收通知，移除未登记项为空操作。 */
    @Test
    public void removeListenerIsByReferenceAndIdempotent() {
        EnergyComponent energy = new EnergyComponent("energy", new ComponentServicesPort(null, null, null), MAX, null);
        RecordingListener kept = new RecordingListener();
        RecordingListener dropped = new RecordingListener();
        EnergyComponent.Listener keptEntry = energy.addListener(energy, kept);
        EnergyComponent.Listener droppedEntry = energy.addListener(energy, dropped);

        assertTrue("按引用移除命中 ⇒ true", energy.removeListener(droppedEntry));
        assertFalse("再移除同一条 ⇒ no-op ⇒ false", energy.removeListener(droppedEntry));
        assertEquals("名单只剩一条", 1, energy.listenerCount());

        energy.set(30);
        assertEquals("被移除者不再收到通知", 0, dropped.seen.size());
        assertEquals("留下者照常收到", 1, kept.seen.size());
        assertTrue("留下的登记仍可按引用移除", energy.removeListener(keptEntry));
        assertEquals("名单清空", 0, energy.listenerCount());
    }

    /** 遍历期间增删监听器不抛出并发修改异常且不影响本次遍历。 */
    @Test
    public void mutatingListenersDuringIterationIsSafe() {
        EnergyComponent energy = new EnergyComponent("energy", new ComponentServicesPort(null, null, null), MAX, null);
        RecordingListener late = new RecordingListener();
        RecordingListener existing = new RecordingListener();
        EnergyComponent.Listener existingEntry = energy.addListener(energy, existing);

        energy.forEachListener(entry -> {
            energy.removeListener(existingEntry);
            energy.addListener(energy, late);
        });

        assertEquals("本趟后名单 = 新加的那一条（原有一条已被移除 ✓）", 1, energy.listenerCount());

        energy.set(5);
        assertEquals("被移除者本趟后不再收到", 0, existing.seen.size());
        assertEquals("新加者从下一趟起收到", 1, late.seen.size());
    }

    /** 校验已废弃的旧订阅接口与单播字段不再存在。 */
    @Test
    public void legacyChangeSinkSurfaceIsGone() {
        for (Class<?> nested : EnergyComponent.class.getDeclaredClasses()) {
            assertFalse("旧嵌套接口 ChangeSink 必须已删除：发现了 " + nested.getSimpleName(),
                    nested.getSimpleName().equals("ChangeSink"));
            assertFalse("空转类型 EnergyCosting 必须已删除：发现了 " + nested.getSimpleName(),
                    nested.getSimpleName().equals("EnergyCosting"));
        }
        for (Method method : EnergyComponent.class.getDeclaredMethods()) {
            assertFalse("旧单播入口必须已删除：" + method.getName(),
                    method.getName().equals("onEnergyChanged"));
        }
    }
}
