package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarRenderer;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarSpecification;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 热键栏渲染组件，集中管理组件槽位登记、脏标记、提交式物品句柄与帧末统一刷新。
 * <p>组件只能经本组件请求重绘或提交物品，实际背包写入统一在 {@link HotbarRenderer} 中完成。
 */
public class HotbarRenderComponent extends RoleComponent {

    public static final String ID = "hotbarRender";

    private final HotbarRenderer hotbarRenderer;

    // ===== 身份键与状态 =====

    /** 热键栏物品实例的唯一 PDC 身份键。 */
    public static final NamespacedKey HOTBAR_ID_KEY = KeyFactory.Registry.of("hotbar_id");

    private static final Logger LOG = Logger.getLogger("ShadowHunterRoles.hotbar");

    private final Map<Integer, Submission> liveSubmissions = new LinkedHashMap<>();

    private final Map<Integer, Submission> retiredSubmissions = new LinkedHashMap<>();

    private boolean dirty = true;

    private boolean changed;

    private final Set<String> coolingLastFrame = new LinkedHashSet<>();

    private boolean firstFlushDone = false;

    private final List<Runnable> renderListeners = new CopyOnWriteArrayList<>();

    private Map<Integer, ItemStack> lastRendered;

    public HotbarRenderComponent(String id, ComponentServicesPort services) {
        super(id, services);
        this.hotbarRenderer = new HotbarRenderer(this::renderPlan);
    }

    public static final class Specification extends RoleComponent.Specification<HotbarRenderComponent> {

        public Specification() {
            super("HotbarRender");
        }

        @Override
        public HotbarRenderComponent create(String id, ComponentServicesPort services) {
            return new HotbarRenderComponent(id, services);
        }
    }

    /** 在已置脏或存在冷却中占槽组件时执行帧末刷新并通知渲染监听器，空闲 tick 不写入背包。 */
    public void flush() {
        markDirtyForFinishedCooldowns();
        if (!dirty && !hasCoolingTickingComponent()) {
            return;
        }
        renderNow();
        dirty = false;
        rememberCooling();
        if (consumeChanged()) {
            notifyRendered();
        }
    }

    /** 检查上一帧冷却而在本帧结束的组件，补做一次收尾置脏。 */
    private void markDirtyForFinishedCooldowns() {
        if (coolingLastFrame.isEmpty()) {
            return;
        }
        for (String id : coolingLastFrame) {
            RoleComponent component = svc().components() == null ? null : svc().components().getById(id);
            if (component instanceof ActiveComponent active && !active.isCoolingDown()) {
                dirty = true;                     
                return;
            }
        }
    }

    private void rememberCooling() {
        coolingLastFrame.clear();
        if (svc().components() == null) {
            return;
        }
        for (RoleComponent component : svc().components().all()) {
            if (component instanceof ActiveComponent active && active.isCoolingDown()) {
                coolingLastFrame.add(component.getId());
            }
        }
    }

    /** 立即同步执行一次完整刷新，忽略脏标记与冷却入口条件。 */
    public void firstFlush() {
        renderNow();
    }

    private void renderNow() {
        HotbarRenderer.Result result = hotbarRenderer.render(playerOrNull(), lastRendered);
        lastRendered = result.baseline();
        changed = result.changed();
    }

    private Player playerOrNull() {
        return (svc().self() == null) ? null : svc().self().player();
    }

    /** 读取并清除本帧是否发生实际变化的标记。 */
    public boolean consumeChanged() {
        boolean value = this.changed;
        this.changed = false;
        return value;
    }

    /** 标记需要重绘，同一 tick 内多次调用幂等。 */
    public void markDirty() {
        this.dirty = true;
    }

    // ===== 渲染回调 =====

    /** 注册本帧发生实际物品变化后的回调，返回同一引用供注销。 */
    public Runnable addRenderListener(Runnable listener) {
        if (listener != null) {
            renderListeners.add(listener);
        }
        return listener;
    }

    /** 按引用注销渲染变化回调。 */
    public boolean removeRenderListener(Runnable listener) {
        return listener != null && renderListeners.remove(listener);
    }

    public int renderListenerCount() {
        return renderListeners.size();
    }

    /** 逐条隔离异常地通知渲染变化回调。 */
    private void notifyRendered() {
        for (Runnable listener : renderListeners) {
            try {
                listener.run();
            } catch (RuntimeException listenerFailure) {
                LOG.warning("[hotbar] render listener failed: " + listenerFailure);
            }
        }
    }

    public boolean isDirty() {
        return dirty;
    }

    // ===== 生命周期 =====

    /** 订阅 buff 变更以触发重绘，首次实际渲染延迟到第一帧 {@link #update()} 执行，确保其余组件已完成启动。 */
    @Override
    public void start() {
        BuffComponent buffs = findComponent(BuffComponent.class);
        if(buffs != null){
            buffs.manager().onBuffRemoved(this::markDirty);
        }
    }

    /** 在每 tick 末尾执行帧末刷新。 */
    @Override
    public void update() {
        if (!firstFlushDone) {
            firstFlushDone = true;
            firstFlush();
            rememberCooling();
            return;
        }
        flush();
    }

    /** 清除脏标记，仅由帧末刷新流程调用。 */
    public void clearDirty() {
        this.dirty = false;
    }

    private final Map<String, Integer> slotByComponent = new LinkedHashMap<>();

    /** 登记组件占用的热键栏槽位，槽位冲突或越界时抛出异常，传 null 时撤销登记。 */
    public void registerSlot(RoleComponent component, Integer slot) {
        if (component == null) {
            return;
        }
        if (slot == null) {
            slotByComponent.remove(component.getId());
            return;
        }
        if (slot < 0 || slot > HotbarSpecification.MAX_SLOT) {
            throw new IllegalArgumentException("Slot must be between 0 and " + HotbarSpecification.MAX_SLOT
                    + ", got: " + slot);
        }
        for (Map.Entry<String, Integer> occupied : slotByComponent.entrySet()) {
            if (!occupied.getKey().equals(component.getId()) && occupied.getValue().equals(slot)) {
                throw new IllegalArgumentException("Slot " + slot + " is already occupied by '"
                        + occupied.getKey() + "'. (registration refused for '" + component.getId() + "')");
            }
        }
        slotByComponent.put(component.getId(), slot);
    }

    public Integer slotOf(String componentId) {
        return componentId == null ? null : slotByComponent.get(componentId);
    }

    public int registeredSlotCount() {
        return slotByComponent.size();
    }

    /** 按注册顺序组装本帧的拉取式与提交式渲染计划。 */
    private List<HotbarRenderer.Entry> renderPlan() {
        Map<Integer, ItemStack> bySlot = new LinkedHashMap<>();
        if (svc().components() != null) {
            for (RoleComponent component : svc().components().all()) {
                ItemStack item = buildItemOf(component);
                if (item == null) continue;
                Integer slot = slotByComponent.get(component.getId());
                if (slot == null) continue;
                bySlot.put(slot, item);
            }
        }
        for (Submission submission : liveSubmissions.values()) {
            ItemStack bound = bindIdentity(submission);
            if (bound != null) {
                bySlot.put(submission.slot, bound);
            }
        }
        List<HotbarRenderer.Entry> plan = new ArrayList<>(bySlot.size());
        for (Map.Entry<Integer, ItemStack> entry : bySlot.entrySet()) {
            plan.add(new HotbarRenderer.Entry(entry.getKey(), entry.getValue()));
        }
        return plan;
    }

    /** 检查是否存在正在冷却的占槽组件。 */
    private boolean hasCoolingTickingComponent() {
        if (svc().components() == null) {
            return false;
        }
        for (RoleComponent component : svc().components().all()) {
            if (slotByComponent.get(component.getId()) == null) continue;
            if (component instanceof ActiveComponent active && active.isCoolingDown()) return true;
        }
        return false;
    }

    /** 请求在下一帧末刷新热键栏，同一 tick 内幂等。 */
    public void requestRepaint() {
        markDirty();
    }

    /** 句柄交互键类型。 */
    public enum HotbarKey { LEFT, RIGHT, DROP, ATTACK }

    /** 热键栏提交物品句柄，用于注册交互回调、查询身份或替换释放。 */
    public interface HotbarItemHandle {

        HotbarItemHandle onLeftClick(Runnable callback);

        HotbarItemHandle onRightClick(Runnable callback);

        HotbarItemHandle onDrop(Runnable callback);

        HotbarItemHandle onAttackVictim(Runnable callback);

        OptionalInt slot();

        String uuid();

        void release();

        HotbarItemHandle replace(ItemStack item);
    }

    private final class Submission {
        private final int slot;
        private final String componentId;
        private final String uuid;
        private final ItemStack base;
        private Runnable leftClick;
        private Runnable rightClick;
        private Runnable drop;
        private Runnable attackVictim;
        private volatile boolean live = true;

        private Submission(int slot, String componentId, String uuid, ItemStack base) {
            this.slot = slot;
            this.componentId = componentId;
            this.uuid = uuid;
            this.base = base;
        }

        private Runnable callbackFor(HotbarKey key) {
            return switch (key) {
                case LEFT -> leftClick;
                case RIGHT -> rightClick;
                case DROP -> drop;
                case ATTACK -> attackVictim;
            };
        }

        private HotbarItemHandle handle() {
            return new Handle(this);
        }

        private void retire() {
            HotbarRenderComponent.this.retireSubmission(this);
        }

        private HotbarItemHandle replaceWith(ItemStack item) {
            return HotbarRenderComponent.this.replaceSubmission(this, item);
        }
    }

    private static final class Handle implements HotbarItemHandle {
        private final Submission submission;

        private Handle(Submission submission) {
            this.submission = submission;
        }

        @Override public HotbarItemHandle onLeftClick(Runnable callback) { submission.leftClick = callback; return this; }
        @Override public HotbarItemHandle onRightClick(Runnable callback) { submission.rightClick = callback; return this; }
        @Override public HotbarItemHandle onDrop(Runnable callback) { submission.drop = callback; return this; }
        @Override public HotbarItemHandle onAttackVictim(Runnable callback) { submission.attackVictim = callback; return this; }

        @Override public OptionalInt slot() {
            return submission.live ? OptionalInt.of(submission.slot) : OptionalInt.empty();
        }

        @Override public String uuid() {
            return submission.uuid;
        }

        @Override public void release() {
            submission.retire();
        }

        @Override public HotbarItemHandle replace(ItemStack item) {
            return submission.replaceWith(item);
        }
    }

    /** 向指定槽位提交物品并绑定唯一身份键，同槽位旧句柄会被替换失效。 */
    public HotbarItemHandle submit(int slot, String componentId, ItemStack item) {
        if (slot < 0 || slot > HotbarSpecification.MAX_SLOT) {
            throw new IllegalArgumentException("Slot must be between 0 and " + HotbarSpecification.MAX_SLOT
                    + ", got: " + slot);
        }
        if (componentId == null || componentId.isEmpty()) {
            throw new IllegalArgumentException("[hotbar] componentId must not be null/empty");
        }
        if (item == null) {
            throw new IllegalArgumentException("[hotbar] item must not be null");
        }
        Submission previous = liveSubmissions.get(slot);
        if (previous != null) {
            retireSubmission(previous);
        }
        Submission submission = new Submission(slot, componentId, UUID.randomUUID().toString(), item.clone());
        liveSubmissions.put(slot, submission);
        markDirty();
        return submission.handle();
    }

    /** 返回指定槽位当前是否存在活跃句柄。 */
    public boolean hasLiveHandle(int slot) {
        Submission submission = liveSubmissions.get(slot);
        return submission != null && submission.live;
    }

    /** 返回指定槽位活跃句柄的身份 UUID。 */
    public String identityOf(int slot) {
        Submission submission = liveSubmissions.get(slot);
        return (submission != null && submission.live) ? submission.uuid : null;
    }

    /** 按槽位反查占用该槽位的组件 id。 */
    public String componentIdAtSlot(List<RoleComponent> components, int slot) {
        if (components == null) {
            return null;
        }
        for (RoleComponent component : components) {
            if (component == null) {
                continue;
            }
            Integer registered = slotByComponent.get(component.getId());
            if (registered != null && registered == slot) {
                return component.getId();
            }
        }
        return null;
    }

    public int liveHandleCount() {
        return liveSubmissions.size();
    }

    /** 向指定槽位的活跃句柄派发交互键回调，逐句柄隔离异常。 */
    public boolean dispatch(int slot, HotbarKey key) {
        Submission submission = liveSubmissions.get(slot);
        if (submission == null || !submission.live) {
            Submission retired = retiredSubmissions.get(slot);
            if (retired != null) {
                LOG.log(Level.WARNING, "[hotbar] handle expired but slot clicked slot=" + slot
                        + " key=" + key + " by=" + retired.componentId);
            } else {
                LOG.log(Level.FINE, "[hotbar] no live handle slot=" + slot + " key=" + key);
            }
            return false;
        }
        Runnable callback = submission.callbackFor(key);
        if (callback == null) {
            LOG.log(Level.WARNING, "[hotbar] no-callback slot=" + slot + " key=" + key + " by=" + submission.componentId);
            return true;
        }
        try {
            callback.run();
        } catch (RuntimeException ex) {
            LOG.log(Level.WARNING, "[hotbar] callback threw slot=" + slot + " key=" + key
                    + " by=" + submission.componentId, ex);
        }
        return true;
    }

    /** 注销指定组件提交的全部句柄。 */
    public void releaseHandlesOf(String componentId) {
        for (Submission submission : List.copyOf(liveSubmissions.values())) {
            if (submission.componentId.equals(componentId)) {
                retireSubmission(submission);
            }
        }
    }

    /** 注销全部活跃句柄。 */
    public void releaseAllHandles() {
        for (Submission submission : List.copyOf(liveSubmissions.values())) {
            retireSubmission(submission);
        }
    }

    private void retireSubmission(Submission submission) {
        if (!submission.live) {
            return;
        }
        submission.live = false;
        liveSubmissions.remove(submission.slot, submission);
        retiredSubmissions.put(submission.slot, submission);
        markDirty();
    }

    private HotbarItemHandle replaceSubmission(Submission old, ItemStack item) {
        int slot = old.slot;
        String componentId = old.componentId;
        retireSubmission(old);
        return submit(slot, componentId, item);
    }

    /** 克隆物品并写入句柄身份键，单次 {@code setItemMeta} 完成。 */
    private ItemStack bindIdentity(Submission submission) {
        ItemStack bound = submission.base.clone();
        ItemMeta meta = bound.getItemMeta();
        if (meta == null) {
            return null;
        }
        meta.getPersistentDataContainer().set(HOTBAR_ID_KEY, PersistentDataType.STRING, submission.uuid);
        bound.setItemMeta(meta);
        return bound;
    }

    // ===== 热键栏组件读口 =====

    /** 读取主动组件的 {@link HotbarSpecification}，非主动组件返回 null。 */
    public static HotbarSpecification<?> specificationOf(RoleComponent component) {
        return component instanceof ActiveComponent active ? active.specification() : null;
    }

    /** 读取组件当前帧产出的热键栏物品，非主动组件返回 null。 */
    public static ItemStack buildItemOf(RoleComponent component) {
        return component instanceof ActiveComponent active ? active.buildItem() : null;
    }

    /** 返回组件外观是否依赖活状态，非主动组件返回 false。 */
    public static boolean dependsOnLiveStateOf(RoleComponent component) {
        return component instanceof ActiveComponent active && active.dependsOnLiveState();
    }
}
