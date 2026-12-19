package com.shadowHunterRolesPlugin.internal.event;

import org.bukkit.event.Event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 插件内部事件总线，按事件继承层级从子类到父类同步分发。
 * <p>发布前对整条分发链取快照，回调中增删订阅不影响本次分发。单个处理器抛出异常只记日志，不中断其余订阅者。
 * 非线程安全，须在服务器主线程使用。
 */
public final class RoleEventBus {

    private static final Logger LOGGER = Logger.getLogger(RoleEventBus.class.getName());

    private final Map<Class<?>, List<Consumer<?>>> listeners = new HashMap<>();

    public RoleEventBus() {
    }

    /**
     * 订阅指定事件类型及其所有子类事件。
     *
     * @throws IllegalArgumentException eventType 或 handler 为 null
     */
    public <T extends Event> Subscription subscribe(final Class<T> eventType, final Consumer<? super T> handler) {
        if (eventType == null) {
            throw new IllegalArgumentException("eventType must not be null (RoleEventBus.subscribe)");
        }
        if (handler == null) {
            throw new IllegalArgumentException("handler must not be null (RoleEventBus.subscribe)");
        }
        final List<Consumer<?>> list = listeners.computeIfAbsent(eventType, k -> new ArrayList<>());
        list.add(handler);
        return new Subscription(eventType, handler);
    }

    /**
     * 按继承链先子后父同步发布事件，返回入参事件本身。
     *
     * @throws IllegalArgumentException event 为 null
     */
    public <T extends Event> T publish(final T event) {
        if (event == null) {
            throw new IllegalArgumentException("event must not be null (RoleEventBus.publish)");
        }
        // 一次性取全链快照，避免回调内增删订阅影响本次分发
        final List<Consumer<?>> dispatchList = new ArrayList<>();
        for (Class<?> type = event.getClass(); Event.class.isAssignableFrom(type); type = type.getSuperclass()) {
            final List<Consumer<?>> handlers = listeners.get(type);
            if (handlers != null) {
                dispatchList.addAll(handlers);
            }
        }
        for (final Consumer<?> handler : dispatchList) {
            dispatch(event, handler);
        }
        return event;
    }

    @SuppressWarnings("unchecked")
    private void dispatch(final Event event, final Consumer<?> handler) {
        try {
            ((Consumer<Event>) handler).accept(event);
        } catch (final Throwable t) {
            // 隔离单个处理器异常，保证其余订阅者继续执行
            LOGGER.log(Level.SEVERE, "[ShadowHunterRoles:event-bus] handler for event "
                + event.getClass().getName() + " threw, continuing dispatch", t);
        }
    }

    private void unsubscribe(final Class<?> eventType, final Consumer<?> handler) {
        final List<Consumer<?>> list = listeners.get(eventType);
        if (list == null) {
            return;
        }
        list.remove(handler);
        if (list.isEmpty()) {
            listeners.remove(eventType);
        }
    }

    /** 清空全部订阅，在插件停用时调用。 */
    public void unsubscribeAll() {
        listeners.clear();
    }

    /** 订阅令牌，{@link #unsubscribe()} 幂等。 */
    public final class Subscription {

        private final Class<?> eventType;
        private final Consumer<?> handler;
        private boolean unsubscribed = false;

        private Subscription(final Class<?> eventType, final Consumer<?> handler) {
            this.eventType = eventType;
            this.handler = handler;
        }

        public void unsubscribe() {
            if (!unsubscribed) {
                RoleEventBus.this.unsubscribe(eventType, handler);
                unsubscribed = true;
            }
        }

        public boolean isUnsubscribed() {
            return unsubscribed;
        }
    }
}
