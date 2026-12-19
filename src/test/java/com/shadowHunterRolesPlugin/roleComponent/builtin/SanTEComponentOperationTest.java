package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import org.junit.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 校验 {@code SanTEComponent} 的操作面动词、动态上下限配置、惩罚阈值与监听器列表语义。 */
public class SanTEComponentOperationTest {

    private static final int MAX = 100;

    private static final class RecordingListener implements Consumer<SanTEComponent.Change> {
        final List<SanTEComponent.Change> seen = new ArrayList<>();

        @Override
        public void accept(SanTEComponent.Change change) {
            seen.add(change);
        }
    }

    private static final class StubOwner extends RoleComponent {
        StubOwner() { super("stubOwner", new ComponentServicesPort(null, null, null)); }
    }

    private static final StubOwner SUBSCRIBER = new StubOwner();

    private static SanTEComponent newComponent(RecordingListener platform) {
        SanTEComponent sante = new SanTEComponent("sante", new ComponentServicesPort(null, null, null), MAX);
        sante.addListener(sante, platform);
        return sante;
    }

    private static SanTEComponent newComponent() {
        return new SanTEComponent("sante", new ComponentServicesPort(null, null, null), MAX);
    }

    // ===== 组件操作面与上下限 =====

    /** 写入动词返回写后值，读动词返回当前值。 */
    @Test
    public void writeVerbsReturnPostValueAndReadVerbsReturnCurrent() {
        RecordingListener platform = new RecordingListener();
        SanTEComponent sante = newComponent(platform);

        assertEquals("set 50 ⇒ 写后值", "50", sante.onOperationCommand("set 50"));
        assertEquals("set 后当前值", 50, sante.current());
        assertEquals("gain 5 ⇒ 写后值", "55", sante.onOperationCommand("gain 5"));
        assertEquals("current ⇒ 当前值", "55", sante.onOperationCommand("current"));
        assertEquals("max ⇒ 上限", Integer.toString(MAX), sante.onOperationCommand("max"));
        assertEquals("decrease 30 ⇒ 写后值", "25", sante.onOperationCommand("decrease 30"));
        assertTrue("平台侧通道被走到（零新增通道 ✓）", platform.seen.size() >= 3);
    }

    /** 上调上限时保持当前值不变并放宽写入边界。 */
    @Test
    public void setMaxRaisesCapAndKeepsCurrent() {
        SanTEComponent sante = newComponent();
        assertEquals("构造期满值", MAX, sante.current());
        sante.setMax(SanTEComponent.SANTE_MAX + 50);
        assertEquals("上限已抬高", 150, sante.max());
        assertEquals("current 不因抬上限而变化", MAX, sante.current());
        sante.set(150);
        assertEquals("新上限内可写满", 150, sante.current());
    }

    /** 下调上限时将当前值夹取到新上限并通知订阅者。 */
    @Test
    public void setMaxClampsCurrentAndNotifiesOnlyOnRealChange() {
        RecordingListener subscriber = new RecordingListener();
        SanTEComponent sante = newComponent();
        sante.addListener(SUBSCRIBER, subscriber);
        sante.set(80);
        subscriber.seen.clear();

        sante.setMax(60);
        assertEquals("上限已下调", 60, sante.max());
        assertEquals("current 夹回新上限", 60, sante.current());
        assertEquals("夹动 ⇒ 通知 1 次", 1, subscriber.seen.size());

        sante.setMax(120);
        assertEquals("上限上调不夹 current", 60, sante.current());
        assertEquals("current 未变 ⇒ 不再通知", 1, subscriber.seen.size());
    }

    /** 负上限按 0 归一处理。 */
    @Test
    public void setMaxTreatsNegativeAsZero() {
        SanTEComponent sante = newComponent();
        sante.setMax(-5);
        assertEquals("上限归零", 0, sante.max());
        assertEquals("current 夹到 0", 0, sante.current());
    }

    /** 未知动词或大小写不符返回 {@code null} 且不改状态。 */
    @Test
    public void unknownVerbIsRejected() {
        SanTEComponent sante = newComponent(new RecordingListener());
        sante.onOperationCommand("set 40");
        assertNull(sante.onOperationCommand("reset 1"));
        assertNull(sante.onOperationCommand("SET 40"));
        assertNull(sante.onOperationCommand("Current"));
        assertEquals("未知动词不得改状态", 40, sante.current());
    }

    /** 空串、空白或 {@code null} 载荷返回 {@code null}。 */
    @Test
    public void emptyPayloadIsRejected() {
        SanTEComponent sante = newComponent(new RecordingListener());
        assertNull("null", sante.onOperationCommand(null));
        assertNull("空串", sante.onOperationCommand(""));
        assertNull("空白", sante.onOperationCommand("   "));
    }

    /** 非法参数返回 {@code null}。 */
    @Test
    public void malformedArgumentsAreRejected() {
        SanTEComponent sante = newComponent(new RecordingListener());
        assertNull("非数字", sante.onOperationCommand("set abc"));
        assertNull("负数", sante.onOperationCommand("gain -1"));
        assertNull("溢出", sante.onOperationCommand("set 999999999999"));
        assertNull("缺参", sante.onOperationCommand("set"));
        assertNull("多参", sante.onOperationCommand("set 1 2"));
        assertNull("只读动词带参", sante.onOperationCommand("current 1"));
    }

    /** 写入超上限时夹取并返回上限值。 */
    @Test
    public void setAboveMaxIsClampedByExistingPath() {
        SanTEComponent sante = newComponent(new RecordingListener());
        assertEquals("set 500 ⇒ clamp 到上限", Integer.toString(MAX), sante.onOperationCommand("set 500"));
        assertEquals(MAX, sante.current());
    }

    /** 扣减不足时夹取到有效下限并返回当前值。 */
    @Test
    public void decreaseBelowZeroStaysRecognisedAndClampsAtMin() {
        SanTEComponent sante = newComponent(new RecordingListener());
        sante.onOperationCommand("set 20");
        String after = sante.onOperationCommand("decrease 999");
        assertNotNull("已识别（非 null ✓）", after);
        assertEquals("set 20 后 decrease 999 ⇒ 20-999 = -979（夹在 min -999 之上）", -979, sante.current());
        assertTrue("不得低于 min", sante.current() >= SanTEComponent.SANTE_MIN);
    }

    /** 写入 0 为合法边界值。 */
    @Test
    public void zeroIsAValidWrite() {
        SanTEComponent sante = newComponent(new RecordingListener());
        assertEquals("0", sante.onOperationCommand("set 0"));
        assertEquals(0, sante.current());
        assertEquals("gain 3 ⇒ 3", "3", sante.onOperationCommand("gain 3"));
    }

    // ===== 监听器列表 =====

    /** 监听器按添加顺序收到与夹取结果一致的变更载荷。 */
    @Test
    public void listenersReceiveChangeWithPreviousAndCurrentInRegistrationOrder() {
        SanTEComponent sante = newComponent();
        RecordingListener first = new RecordingListener();
        RecordingListener second = new RecordingListener();
        sante.addListener(SUBSCRIBER, first);
        sante.addListener(SUBSCRIBER, second);

        assertEquals("添加两条监听", 2, sante.listenerCount());
        sante.set(40);                 
        sante.set(500);                

        assertEquals("第一条收到两次", 2, first.seen.size());
        assertEquals("第一条载荷 = 100→40", 100, first.seen.get(0).previous());
        assertEquals("第一条载荷 = 100→40", 40, first.seen.get(0).current());
        assertEquals("clamp 后载荷 = 40→100", 100, first.seen.get(1).current());
        assertEquals("第二条同样收到两次（无条件通知 ✓）", 2, second.seen.size());
        assertEquals("两条载荷逐条相同", first.seen.get(0).current(), second.seen.get(0).current());
    }

    /** 特殊值归零时必须向订阅者派发变更通知。 */
    @Test
    public void decreaseToZeroNotifiesSubscribers() {
        SanTEComponent sante = newComponent();
        RecordingListener subscriber = new RecordingListener();
        sante.addListener(SUBSCRIBER, subscriber);

        sante.set(10);                 
        sante.decrease(10);            

        assertEquals("写入两次 ⇒ 两条通知", 2, subscriber.seen.size());
        SanTEComponent.Change zeroing = subscriber.seen.get(subscriber.seen.size() - 1);
        assertEquals("归零那条的旧值 = 10", 10, zeroing.previous());
        assertEquals("归零那条的当前值 = 0", 0, zeroing.current());
    }

    /** 写入路径无条件通知名单内全部监听器，包含无变化写入。 */
    @Test
    public void writePathNotifiesEveryListenerEntry() {
        RecordingListener platform = new RecordingListener();
        SanTEComponent sante = newComponent(platform);
        RecordingListener subscriber = new RecordingListener();
        sante.addListener(SUBSCRIBER, subscriber);

        sante.set(40);
        sante.set(40);

        assertEquals("平台侧收到两次（含无变化写入 ✓）", 2, platform.seen.size());
        assertEquals("平台侧载荷 = clamp 结果", 40, platform.seen.get(1).current());
        assertEquals("订阅者同样收到两次 ✓", 2, subscriber.seen.size());
        assertEquals("两边载荷一致", platform.seen.get(1).current(), subscriber.seen.get(1).current());
    }

    /** 按引用移除监听器后不再接收通知，移除未登记项为空操作。 */
    @Test
    public void removeListenerIsByReferenceAndIdempotent() {
        SanTEComponent sante = newComponent();
        RecordingListener kept = new RecordingListener();
        RecordingListener dropped = new RecordingListener();
        SanTEComponent.Listener keptEntry = sante.addListener(SUBSCRIBER, kept);
        SanTEComponent.Listener droppedEntry = sante.addListener(SUBSCRIBER, dropped);

        assertTrue("按引用移除命中 ⇒ true", sante.removeListener(droppedEntry));
        assertFalse("再移除同一条 ⇒ no-op ⇒ false", sante.removeListener(droppedEntry));
        assertEquals("名单只剩一条", 1, sante.listenerCount());

        sante.notifyListeners(new SanTEComponent.Change(100, 30));
        assertEquals("被移除者不再收到通知", 0, dropped.seen.size());
        assertEquals("留下者照常收到", 1, kept.seen.size());
        assertTrue("留下的登记仍可按引用移除", sante.removeListener(keptEntry));
        assertEquals("名单清空", 0, sante.listenerCount());
    }

    /** 相同 owner 与相同监听器实例重复登记时保持幂等。 */
    @Test
    public void addListenerIsIdempotentForTheSameInstance() {
        SanTEComponent sante = newComponent();
        RecordingListener once = new RecordingListener();
        SanTEComponent.Listener firstEntry = sante.addListener(SUBSCRIBER, once);
        SanTEComponent.Listener secondEntry = sante.addListener(SUBSCRIBER, once);

        assertEquals("同实例重复添加 ⇒ 只登记一次", 1, sante.listenerCount());
        assertEquals("两次添加回同一条登记（record 值相等 ✓）", firstEntry, secondEntry);

        sante.notifyListeners(new SanTEComponent.Change(100, 10));
        assertEquals("只收到一次通知（不是两次 ✓）", 1, once.seen.size());
    }

    /** 遍历期间增删监听器不抛出并发修改异常且不影响本次遍历。 */
    @Test
    public void mutatingListenersDuringIterationIsSafe() {
        SanTEComponent sante = newComponent();
        RecordingListener late = new RecordingListener();
        RecordingListener existing = new RecordingListener();
        SanTEComponent.Listener existingEntry = sante.addListener(SUBSCRIBER, existing);

        sante.forEachListener(entry -> {
            sante.removeListener(existingEntry);
            sante.addListener(SUBSCRIBER, late);
        });

        assertEquals("本趟后名单 = 新加的那一条（原有一条已被移除 ✓）", 1, sante.listenerCount());

        sante.notifyListeners(new SanTEComponent.Change(100, 5));
        assertEquals("被移除者本趟后不再收到", 0, existing.seen.size());
        assertEquals("新加者从下一趟起收到", 1, late.seen.size());
    }

    // ===== 每角色特殊值与惩罚配置 =====

    /** 默认配置下有效下界为 {@code min}，惩罚不再将数值钉死。 */
    @Test
    public void defaultConfigurationMatchesLegacyBehaviour() {
        SanTEComponent.Configuration config = SanTEComponent.Configuration.DEFAULT;
        assertEquals("默认上限", 100, config.max());
        assertEquals("默认下限", -999, config.min());
        assertEquals("默认惩罚阈值", 0, config.punishmentThreshold());
        assertTrue("默认启用惩罚", config.punishmentEnabled());
        assertEquals("2026-10-30 起有效下界 = min（惩罚不再钉值）", -999, config.effectiveFloor());

        SanTEComponent sante = newComponent();
        assertEquals("默认 max", 100, sante.max());
        assertEquals("默认 min", -999, sante.min());
        assertEquals("默认 threshold", 0, sante.punishmentThreshold());
        assertEquals("默认有效下界 = -999", -999, sante.floor());
    }

    /** 自定义上下限按 {@code min} 夹取，阈值仅决定惩罚触发点。 */
    @Test
    public void customBoundsAndThresholdAreHonoured() {
        SanTEComponent.Configuration config = new SanTEComponent.Configuration(150, -500, -100, true);
        SanTEComponent sante = new SanTEComponent("sante", new ComponentServicesPort(null, null, null), config);

        assertEquals("构造期满 SanTE", 150, sante.current());
        assertEquals("有效下界 = min（-500，与阈值无关）", -500, sante.floor());

        sante.set(-9999);
        assertEquals("低于有效下界 ⇒ 夹到 -500", -500, sante.current());
        sante.set(9999);
        assertEquals("高于上限 ⇒ 夹到 150", 150, sante.current());

        sante.set(150);
        sante.setMax(120);
        assertEquals("setMax 后 current 夹到 120", 120, sante.current());
        assertEquals("上限 120", 120, sante.max());
    }

    /** 默认下限允许特殊值降至负数。 */
    @Test
    public void punishmentDisabledAllowsNegativeDownToMin() {
        SanTEComponent.Configuration config = SanTEComponent.Configuration.DEFAULT
                .withPunishmentEnabled(false);
        SanTEComponent sante = new SanTEComponent("sante", new ComponentServicesPort(null, null, null), config);

        assertEquals("关闭惩罚 ⇒ 有效下界 = min", -999, sante.floor());
        assertFalse("punishmentEnabled 反映配置", sante.punishmentEnabled());

        sante.set(-5000);
        assertEquals("夹到下限 -999", -999, sante.current());
        sante.set(-300);
        assertEquals("允许写负数", -300, sante.current());
        sante.increase(100);
        assertEquals("从负数往上加", -200, sante.current());
    }

    /** 描述符链式配置仅覆写显式设置项。 */
    @Test
    public void specificationFluentSettersCompose() {
        SanTEComponent.Specification defaults = new SanTEComponent.Specification();
        assertEquals("默认配置", SanTEComponent.Configuration.DEFAULT, defaults.configuration());

        SanTEComponent.Specification custom = new SanTEComponent.Specification()
                .setMax(180).setMin(-600).setPunishmentThreshold(-60).setPunishmentEnabled(false);
        SanTEComponent.Configuration config = custom.configuration();
        assertEquals(180, config.max());
        assertEquals(-600, config.min());
        assertEquals(-60, config.punishmentThreshold());
        assertFalse(config.punishmentEnabled());

        SanTEComponent created = custom.create("sante", new ComponentServicesPort(null, null, null));
        assertEquals("描述符 create 走同一份配置", 180, created.max());
        assertEquals("有效下界 = min（惩罚关闭）", -600, created.floor());
    }

    /** 操作面支持读取上下限与阈值，并允许在有效下界内写入负数。 */
    @Test
    public void operationExposesBoundsAndAllowsNegativeSet() {
        SanTEComponent defaultComponent = newComponent(new RecordingListener());
        assertEquals("min 读口", "-999", defaultComponent.onOperationCommand("min"));
        assertEquals("threshold 读口", "0", defaultComponent.onOperationCommand("threshold"));
        assertEquals("floor 读口（默认 -999）", "-999", defaultComponent.onOperationCommand("floor"));
        assertEquals("默认配置下 set -50 直接生效", "-50", defaultComponent.onOperationCommand("set -50"));

        SanTEComponent negative = new SanTEComponent("sante",
                new ComponentServicesPort(null, null, null), SanTEComponent.Configuration.DEFAULT.withPunishmentEnabled(false));
        assertEquals("关闭惩罚后 set -50 生效", "-50", negative.onOperationCommand("set -50"));
        assertEquals("floor 读口 = -999", "-999", negative.onOperationCommand("floor"));
        assertNull("gain 的方向参数仍必须非负", negative.onOperationCommand("gain -1"));
    }

    /** 惩罚阈值判定为纯函数，当前值不高于阈值即触发。 */
    @Test
    public void punishmentTriggerUsesConfiguredThreshold() {
        assertTrue("默认：降到 0 触发", DefaultSanTEZeroPunishment.triggersPunishment(0, 0));
        assertTrue("默认：降到负数也触发", DefaultSanTEZeroPunishment.triggersPunishment(0, -5));
        assertFalse("默认：still above 0 不触发", DefaultSanTEZeroPunishment.triggersPunishment(0, 1));
        assertTrue("自定义阈值 -50：到 -50 触发", DefaultSanTEZeroPunishment.triggersPunishment(-50, -50));
        assertFalse("自定义阈值 -50：-49 还不触发", DefaultSanTEZeroPunishment.triggersPunishment(-50, -49));
    }

    /** 惩罚周期、跳数与伤害比例支持自定义并保持合理默认值。 */
    @Test
    public void punishmentSpecificationDefaultsAndTunables() {
        DefaultSanTEZeroPunishment.Specification defaults =
                new DefaultSanTEZeroPunishment.Specification();
        assertEquals("默认眩晕 100 刻", 100, defaults.stunTicks());
        assertEquals("默认 3 跳", 3, defaults.beats());
        assertEquals("默认每跳 10% 最大生命", 10d, defaults.damagePerBeatPercentOfMaxHealth(), 0.0001d);

        DefaultSanTEZeroPunishment.Specification custom =
                new DefaultSanTEZeroPunishment.Specification()
                        .setStunTicks(60).setBeats(5).setDamagePerBeatPercentOfMaxHealth(6.5d);
        assertEquals(60, custom.stunTicks());
        assertEquals(5, custom.beats());
        assertEquals(6.5d, custom.damagePerBeatPercentOfMaxHealth(), 0.0001d);

        DefaultSanTEZeroPunishment.Specification normalized =
                new DefaultSanTEZeroPunishment.Specification()
                        .setStunTicks(0).setBeats(-3).setDamagePerBeatPercentOfMaxHealth(-1d);
        assertEquals(1, normalized.stunTicks());
        assertEquals(1, normalized.beats());
        assertEquals(0d, normalized.damagePerBeatPercentOfMaxHealth(), 0.0001d);
    }

    /** 惩罚组件不再每刻强制改写特殊值，阈值不影响有效下界。 */
    @Test
    public void punishmentNoLongerPinsSanTe() {
        for (Method method : DefaultSanTEZeroPunishment.class.getDeclaredMethods()) {
            assertFalse("惩罚组件不得再逐 tick 钉 SanTE：发现了 update()",
                    method.getName().equals("update"));
        }
        assertEquals("阈值只决定触发点，不影响下界",
                -999, SanTEComponent.Configuration.DEFAULT.withPunishmentThreshold(-100).effectiveFloor());
    }

    /** 空 owner 或空监听器安全忽略。 */
    @Test
    public void nullInputsAreIgnored() {
        SanTEComponent sante = newComponent();
        assertNull("null owner", sante.addListener(null, change -> { }));
        assertNull("null listener", sante.addListener(sante, null));
        assertEquals("两条都被忽略 ⇒ 名单为空", 0, sante.listenerCount());
        assertFalse("移除 null ⇒ false（no-op ✓）", sante.removeListener(null));
        assertFalse("移除一条从未登记的 ⇒ false", sante.removeListener(new SanTEComponent.Listener(sante, change -> { })));
    }

    /** 校验已废弃的旧订阅接口与单播字段不再存在。 */
    @Test
    public void legacySubscriberSurfaceIsGone() {
        for (Class<?> nested : SanTEComponent.class.getDeclaredClasses()) {
            String nestedName = nested.getSimpleName();
            assertFalse("旧嵌套接口 Subscriber 必须已删除：发现了 " + nestedName,
                    nestedName.equals("Subscriber"));
            assertFalse("旧嵌套接口 ChangeSink 必须已删除：发现了 " + nestedName,
                    nestedName.equals("ChangeSink"));
        }
        for (Method method : SanTEComponent.class.getDeclaredMethods()) {
            String name = method.getName();
            assertFalse("旧订阅入口必须已删除：" + name,
                    name.equals("subscribe") || name.equals("unsubscribe")
                            || name.equals("subscriberCount") || name.equals("forEachSubscriber"));
            assertFalse("旧单播入口必须已删除：" + name, name.equals("onSanTEChanged"));
        }
    }
}
