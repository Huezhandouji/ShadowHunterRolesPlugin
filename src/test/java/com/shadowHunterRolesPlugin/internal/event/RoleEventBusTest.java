package com.shadowHunterRolesPlugin.internal.event;

import com.shadowHunterRolesPlugin.api.event.RoleClearEvent;
import com.shadowHunterRolesPlugin.api.event.RoleDeathEvent;
import com.shadowHunterRolesPlugin.api.event.RoleEvent;
import com.shadowHunterRolesPlugin.api.event.RoleSetEvent;
import org.bukkit.event.Event;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** 校验 {@link RoleEventBus} 的层级分发、订阅顺序、快照迭代、异常隔离与退订幂等语义。 */
public class RoleEventBusTest {

    private RoleEventBus bus;
    private UUID uuid;

    @Before
    public void freshBus() {
        bus = new RoleEventBus();
        uuid = UUID.randomUUID();
    }

    /** 订阅根事件类型时按发布顺序与原引用接收全部事件。 */
    @Test
    public void rootSubscriptionReceivesEveryEventInPublishOrder() {
        List<Event> received = new ArrayList<>();
        bus.subscribe(Event.class, received::add);

        RoleSetEvent set = new RoleSetEvent(uuid, "Mikomako");
        RoleClearEvent clear = new RoleClearEvent(uuid, "Mikomako");
        RoleDeathEvent death = new RoleDeathEvent(uuid, "Mikomako");
        bus.publish(set);
        bus.publish(clear);
        bus.publish(death);

        assertEquals(3, received.size());
        assertSame(set, received.get(0));
        assertSame(clear, received.get(1));
        assertSame(death, received.get(2));
    }

    /** 订阅具体事件类时仅接收对应类型且遵循先订阅先分发。 */
    @Test
    public void concreteSubscriptionReceivesOnlyThatTypeInSubscriptionOrder() {
        List<String> log = new ArrayList<>();
        bus.subscribe(RoleSetEvent.class, event -> log.add("first-subscribed"));
        bus.subscribe(RoleSetEvent.class, event -> log.add("second-subscribed"));
        List<Event> deaths = new ArrayList<>();
        bus.subscribe(RoleDeathEvent.class, deaths::add);

        bus.publish(new RoleSetEvent(uuid, "Mikomako"));
        bus.publish(new RoleClearEvent(uuid, "Mikomako"));
        RoleDeathEvent death = new RoleDeathEvent(uuid, "Mikomako");
        bus.publish(death);

        assertEquals(List.of("first-subscribed", "second-subscribed"), log);
        assertEquals(1, deaths.size());
        assertSame(death, deaths.get(0));
    }

    /** 订阅中间基类时接收全部子类事件，同次发布先具体类后基类。 */
    @Test
    public void intermediateBaseSubscriptionReceivesSubclasses_childLayerFirst() {
        List<String> order = new ArrayList<>();
        bus.subscribe(RoleEvent.class, event -> order.add("base"));
        bus.subscribe(RoleDeathEvent.class, event -> order.add("concrete"));

        bus.publish(new RoleDeathEvent(uuid, "Mikomako"));

        assertEquals(List.of("concrete", "base"), order);
    }

    /** 快照迭代下回调中退订不影响本次分发，新订阅不插队本次分发。 */
    @Test
    public void snapshotIterationSubscriptionChangesDoNotAffectCurrentDispatch() {
        List<String> log = new ArrayList<>();
        List<RoleEvent> earlySink = new ArrayList<>();
        RoleEventBus.Subscription early = bus.subscribe(RoleEvent.class, event -> {
            log.add("early");
            earlySink.add(event);
        });
        bus.subscribe(RoleEvent.class, event -> {
            log.add("second");
            early.unsubscribe();                                       
            bus.subscribe(RoleEvent.class, e -> log.add("newcomer"));  
        });

        bus.publish(new RoleSetEvent(uuid, "Mikomako"));   
        bus.publish(new RoleSetEvent(uuid, "red"));        

        assertEquals(List.of("early", "second", "second", "newcomer"), log);
        assertEquals(1, earlySink.size());                 
    }

    /** 单个处理器抛出异常或错误时隔离故障，不影响其余订阅者。 */
    @Test
    public void throwingHandlerDoesNotStarveOthers() {
        List<Event> received = new ArrayList<>();
        bus.subscribe(Event.class, event -> {
            throw new IllegalStateException("坏订阅者");
        });
        bus.subscribe(Event.class, received::add);
        bus.subscribe(Event.class, event -> {
            throw new AssertionError("Error 也应被隔离");
        });

        RoleSetEvent published = bus.publish(new RoleSetEvent(uuid, "Mikomako"));

        assertEquals(1, received.size());
        assertSame(published, received.get(0));
    }

    /** 退订操作幂等，退订后不再接收事件且允许重新订阅。 */
    @Test
    public void unsubscribeIsIdempotentAndStopsFutureDelivery() {
        List<Event> received = new ArrayList<>();
        RoleEventBus.Subscription token = bus.subscribe(Event.class, received::add);

        bus.publish(new RoleSetEvent(uuid, "Mikomako"));
        token.unsubscribe();
        token.unsubscribe();                                        
        assertTrue(token.isUnsubscribed());
        bus.publish(new RoleClearEvent(uuid, "Mikomako"));

        assertEquals(1, received.size());

        bus.subscribe(Event.class, received::add);                  
        bus.publish(new RoleDeathEvent(uuid, "Mikomako"));
        assertEquals(2, received.size());
    }

    /** 清空全部订阅幂等且生效。 */
    @Test
    public void unsubscribeAllClearsEverySubscription() {
        List<Event> received = new ArrayList<>();
        bus.subscribe(Event.class, received::add);
        bus.subscribe(RoleEvent.class, received::add);

        bus.unsubscribeAll();
        bus.unsubscribeAll();
        bus.publish(new RoleSetEvent(uuid, "Mikomako"));

        assertTrue(received.isEmpty());
    }

    /** 事件载荷只读且按原引用分发。 */
    @Test
    public void eventsAreReadOnlyPayloadsAndPublishReturnsSameInstance() {
        UUID other = UUID.randomUUID();
        RoleSetEvent set = new RoleSetEvent(other, "Mikomako");
        assertEquals(other, set.getPlayerUuid());
        assertEquals("Mikomako", set.getRoleId());
        assertTrue(set instanceof Event);

        assertSame(set, bus.publish(set));
    }

    /** 空参数入参一律抛出 {@link IllegalArgumentException}。 */
    @Test
    public void nullArgumentsAreRejected() {
        try {
            bus.subscribe(null, event -> { });
            fail("eventType 为 null 必须拒绝");
        } catch (IllegalArgumentException expected) { }
        try {
            bus.subscribe(Event.class, null);
            fail("handler 为 null 必须拒绝");
        } catch (IllegalArgumentException expected) { }
        try {
            bus.publish(null);
            fail("event 为 null 必须拒绝");
        } catch (IllegalArgumentException expected) { }
    }

    /** 无订阅者时发布事件为空操作并原样返回事件。 */
    @Test
    public void publishWithoutSubscribersIsNoOp() {
        RoleDeathEvent death = new RoleDeathEvent(uuid, "Mikomako");
        assertSame(death, bus.publish(death));
    }
}
