package com.shadowHunterRolesPlugin.core;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;

import com.shadowHunterRolesPlugin.core.component.ComponentRegistry;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.core.ports.ComponentLookupPort;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.ports.RoleInfoPort;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.platform.RolesContext;
import com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.*;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * 单个玩家的运行期角色实例容器，管理组件注册表、两阶段激活、生命周期广播、SanTE 变更派发与故障隔离。
 */
public class RoleInstance {

    private final Player player;
    private final Role role;

    private boolean valid = true;
    private boolean activated = false;

    // 丢弃物品时服务端会附带挥手包，短暂置位以阻止 Q 键同时触发左键逻辑
    private boolean isDropping = false;
    public boolean isDropping() { return isDropping; }
    public void setDroppingState(boolean dropping) { isDropping = dropping; }

    private final RolesContext platform;

    private volatile boolean quarantined = false;
    private boolean tearingDown = false;
    private QuarantineRequest pendingQuarantine;
    private QuarantineHandler quarantineHandler;
    private final ComponentLookupPort componentLookup;

    private ScheduledHandle updateTask;

    private final ComponentRegistry componentRegistry = new ComponentRegistry();
    private final RoleInfoPort roleInfo = new RoleInfoImpl(this);
    private final Map<RoleComponent, ComponentServicesPort> componentServices = new HashMap<>();

    public RoleInstance(Player player, Role role, RolesContext platform){
        this.player = player;
        this.role = role;
        this.platform = platform;

        this.componentLookup = new ComponentLookupImpl(componentRegistry, this::createServices, platform.logger());

        initComponents();
        componentRegistry.freeze();
    }

    /**
     * 第二阶段激活，广播 awake、start 并启动每 tick 更新任务。幂等，已清理的实例不再激活。
     */
    public void activate(){
        if(activated) return;
        if(!valid) return;
        activated = true;

        triggerLifecycleAwake();
        triggerLifecycleStart();

        updateTask = platform.scheduler().runRepeating(
                this::triggerUpdate,
                1L,
                1L
        );
    }

    public RolesContext rolesContext() { return platform; }

    public ComponentRegistry componentRegistry() { return componentRegistry; }

    public RoleInfoPort roleInfo() { return roleInfo; }

    public <T> java.util.List<T> getAllByType(Class<T> type) {
        return componentRegistry.getAll(type);
    }

    public ComponentServicesPort servicesOf(String componentId){
        RoleComponent component = componentRegistry.getById(componentId);
        return component != null ? componentServices.get(component) : null;
    }

    private ComponentServicesPort createServices(String componentId){
        return new ComponentServicesPort(
                new SelfImpl(this),
                new ComponentLookupImpl(componentRegistry, this::createServices, platform.logger()),
                roleInfo
        );
    }

    private void registerCreated(RoleComponent component, ComponentServicesPort services, Role.ComponentEntry entry){
        componentServices.put(component, services);
        componentRegistry.register(component, new ComponentRegistry.Declaration(
                component.getId(), entry.getProvidedType(), entry.getRequiredTypes()));
    }

    private RoleComponent resolve(String id) {
        return componentRegistry.getById(id);
    }

    // ===== 钩子派发与生命周期 =====

    /** 受保护地执行单次组件钩子，退出后立即处理待执行的故障隔离。 */
    public void invokeComponentHook(RoleComponent component, String phase, Runnable action) {
        guardedCall(component, phase, action);
        runPendingQuarantine();
    }

    private void initComponents(){
        for(Map.Entry<String, Role.ComponentEntry> entry : role.getComponents().entrySet()){
            String componentId = entry.getKey();

            ComponentServicesPort services = createServices(componentId);
            RoleComponent component = role.createComponent(componentId, services);
            if(component == null) continue;

            registerCreated(component, services, entry.getValue());
        }
    }

    public Player getPlayer() { return player; }
    public Role getRole() { return role; }

    /** 修改当前实例的阵营，仅影响本实例。 */
    public boolean setFaction(Faction faction){
        FactionComponent component = factionComponent();
        if (component == null || faction == null) {
            return false;
        }
        component.set(faction);
        return true;
    }

    /** 将当前实例阵营复位为角色模板声明的默认阵营。 */
    public boolean resetFaction(){
        FactionComponent component = factionComponent();
        if (component == null) {
            return false;
        }
        component.reset();
        return true;
    }

    private FactionComponent factionComponent(){
        RoleComponent component = componentRegistry.getById(FactionComponent.ID);
        return component instanceof FactionComponent faction ? faction : null;
    }

    private void triggerLifecycleAwake(){
        if(player == null ) return;
        withinIterationWindow(() -> {
            for(RoleComponent component : componentRegistry.all()){
                guardedCall(component, "awake", component::awake);
            }
        });
    }

    private void triggerLifecycleStart(){
        if(player == null ) return;
        withinIterationWindow(() -> {
            for(RoleComponent component : componentRegistry.all()){
                guardedCall(component, "start", component::start);
            }
        });
    }

    private void triggerLifecycleStop(){
        if(player == null ) return;
        withinIterationWindow(() -> {
            for(RoleComponent component : componentRegistry.all()){
                guardedCall(component, "stop", component::stop);
            }
        });
    }

    private boolean sanTEDispatching = false;
    private int sanTEPendingValue = Integer.MIN_VALUE;

    /** 派发 SanTE 变更，重入写入时仅保留末次值合并补发，防止嵌套广播。 */
    private void dispatchSanTEChange(int preSanTE, int newSanTE){
        if(player == null ) return;
        if(preSanTE == newSanTE) return;

        if(sanTEDispatching){
            sanTEPendingValue = newSanTE;
            return;
        }

        sanTEDispatching = true;
        try{
            int notified = newSanTE;
            broadcastSanTEChange(preSanTE, newSanTE);

            while(sanTEPendingValue != Integer.MIN_VALUE){
                int target = sanTEPendingValue;
                sanTEPendingValue = Integer.MIN_VALUE;
                if(notified != target){
                    broadcastSanTEChange(notified, target);
                    notified = target;
                }
            }
        }
        finally{
            sanTEDispatching = false;
        }
    }

    public record ChangeDelivery(RoleComponent owner, Runnable action) {
    }

    public interface ChangeListenerSource {

        void forEachChangeListener(int previous, int current, Consumer<ChangeDelivery> delivery);
    }

    private void broadcastSanTEChange(int preSanTE, int newSanTE){
        List<ChangeListenerSource> providers = new ArrayList<>();
        for (RoleComponent candidate : componentRegistry.all()) {
            if (candidate instanceof ChangeListenerSource source) {
                providers.add(source);
            }
        }
        if (providers.isEmpty()) {
            return;
        }
        withinIterationWindow(() -> {
            for (ChangeListenerSource source : providers) {
                source.forEachChangeListener(preSanTE, newSanTE,
                        entry -> guardedCall(entry.owner(), "onSanTEChange", entry.action()));
            }
        });
    }

    private void triggerUpdate(){
        if(player == null ) return;
        if(quarantined) return;

        withinIterationWindow(() -> {
            for(RoleComponent component : componentRegistry.all()){
                guardedCall(component, "update", component::update);
            }
        });
    }

    // ===== 故障隔离与清理 =====

    public interface QuarantineHandler {

        void onQuarantined(RoleInstance instance, String componentId, String phase, Throwable failure);
    }

    private record QuarantineRequest(String componentId, String phase, Throwable failure) {
    }

    public void bindQuarantineHandler(QuarantineHandler handler) {
        this.quarantineHandler = handler;
    }

    public boolean isQuarantined() {
        return quarantined;
    }

    /** 受保护地调用组件逻辑，首次异常会记入待隔离请求，后续异常只记日志。 */
    private void guardedCall(RoleComponent component, String phase, Runnable action) {
        if (component == null || action == null) {
            return;
        }
        try {
            action.run();
        } catch (Throwable failure) {
            if (tearingDown || quarantined || pendingQuarantine != null) {
                logQuarantineSuppressed(component, phase, failure);
                return;
            }
            pendingQuarantine = new QuarantineRequest(component.getId(), phase, failure);
        }
    }

    /** 在主线程遍历窗口内向目标组件投递事件钩子，非主线程调用会记日志并跳过。 */
    public void deliverHook(RoleComponent component, String phase, Runnable action) {
        if (component == null || action == null) {
            return;
        }
        if (!Bukkit.isPrimaryThread()) {
            platform.logger().severe("Role '" + role.getId() + "' received hook '" + phase
                    + "' OFF the primary thread; delivery SKIPPED (hooks mutate player state and must run "
                    + "on the main thread). This is a loud failure, not a silent drop.");
            return;
        }
        withinIterationWindow(() -> guardedCall(component, phase, action));
    }

    private void logQuarantineSuppressed(RoleComponent component, String phase, Throwable failure) {
        platform.logger().log(Level.SEVERE,
                "Role '" + role.getId() + "' component '" + (component == null ? "?" : component.getId())
                        + "' threw in " + phase + " while the instance was already "
                        + (quarantined ? "quarantined" : "being torn down")
                        + "; logged only, no recursive quarantine.", failure);
    }

    /** 在遍历窗口内执行广播，窗口关闭后立刻触发待执行的隔离处理。 */
    private void withinIterationWindow(Runnable body) {
        componentRegistry.beginIteration();
        try {
            body.run();
        } finally {
            componentRegistry.endIteration();
            runPendingQuarantine();
        }
    }

    private void runPendingQuarantine() {
        QuarantineRequest request = pendingQuarantine;
        if (request == null || quarantined) {
            return;
        }
        pendingQuarantine = null;
        quarantine(request);
    }

    private void quarantine(QuarantineRequest request) {
        if (quarantined) {
            return;
        }
        quarantined = true;

        int terminated = terminateAllQuietly();
        int removed = removeAllComponents();
        platform.logger().log(Level.SEVERE,
                "Role '" + role.getId() + "' (player " + playerName() + ") was QUARANTINED: component '"
                        + request.componentId() + "' threw in " + request.phase()
                        + ". Terminated " + terminated + " component(s), removed " + removed
                        + " component(s); the player's role is cleared.", request.failure());
        if (quarantineHandler != null) {
            try {
                quarantineHandler.onQuarantined(this, request.componentId(), request.phase(), request.failure());
            } catch (Throwable notifierFailure) {
                platform.logger().log(Level.SEVERE,
                        "Role '" + role.getId() + "' quarantine notification failed (the isolation itself is complete).",
                        notifierFailure);
            }
        }
    }

    private int terminateAllQuietly() {
        int terminated = 0;
        for (RoleComponent component : componentRegistry.all()) {
            try {
                component.stop();
                terminated++;
            } catch (Throwable failure) {
                platform.logger().log(Level.SEVERE,
                        "Role '" + role.getId() + "' component '" + component.getId()
                                + "' threw while terminating during quarantine; the remaining components are still terminated.",
                        failure);
            }
        }
        return terminated;
    }

    private int removeAllComponents() {
        int removed = 0;
        int guard = 0;
        while (guard++ < 512) {
            RoleComponent pick = null;
            for (RoleComponent component : componentRegistry.all()) {
                if (componentRegistry.requiredBy(component).isEmpty()) {
                    pick = component;
                    break;
                }
            }
            if (pick == null) {
                break;
            }
            try {
                if (componentLookup.remove(pick.getId())) {
                    removed++;
                }
            } catch (Throwable failure) {
                platform.logger().log(Level.SEVERE,
                        "Role '" + role.getId() + "' could not remove component '" + pick.getId()
                                + "' through the dynamic-removal path during quarantine (P2 delete guard or a throwing stop()); "
                                + "forcing the removal so that no residue is left.", failure);
                if (componentRegistry.remove(pick)) {
                    removed++;
                }
            }
        }
        return removed;
    }

    private String playerName() {
        return player == null || player.getName() == null ? "<unknown>" : player.getName();
    }

    /** 销毁实例，停止全部组件并回收定时器与更新任务。 */
    public void clear(){
        tearingDown = true;
        valid = false;

        triggerLifecycleStop();
        componentRegistry.cancelAllAndClear();

        if(updateTask != null){
            updateTask.cancel();
            updateTask = null;
        }
    }

}
