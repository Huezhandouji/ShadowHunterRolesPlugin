package com.shadowHunterRolesPlugin.listener;

import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.AttackSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastTrigger;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.core.util.DamageUtil;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.platform.FactionManager;
import com.shadowHunterRolesPlugin.platform.RolesContext;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

public class MainWeaponListener implements Listener {

    protected final RoleManager roleManager;
    private final RolesContext context;

    public MainWeaponListener(RoleManager roleManager, RolesContext context){
        this.roleManager = roleManager;
        this.context = context;
    }

    /** 空手命中：**正好 1 点物理伤害**（需求口径 ②，敌我一致）。 */
    private static final double FIST_DAMAGE = 1.0d;

    /** 空手命中的击退强度（原版空手本来有击退，接管伤害后在这里补回来）。 */
    private static final double FIST_KNOCKBACK = 0.4d;

    //攻击玩家时
    @EventHandler
    public void onAttackPlayer(EntityDamageByEntityEvent event){
        // 带有施加者的技能结算会同步发出同类事件，不能再次接管为近战普攻。
        if (DamageUtil.isPluginDamageInProgress()) return;
        if(!(event.getDamager() instanceof Player attacker)) return;
        if(!(event.getEntity() instanceof Player victim)) return;

        ItemStack item = attacker.getInventory().getItemInMainHand();

        //★ 2026-11-15 敌我门禁（需求："主武器不得打友军；空手保留 1 点物理"）
        //  三类分开处理：
        //   ① 空手 ⇒ **接管为正好 1 点物理**（敌我都一样，见 dealFistDamage）
        //   ② 杂项物品（木棍 / 方块 / 食物…）⇒ 只挡友军，敌人仍走原版
        //   ③ 本系统主武器 ⇒ 友军一律挡，除非该武器声明了 allowsFriendlyHit（马提娜的医疗铲）
        boolean bareHand = item == null || item.getType().isAir();
        if(bareHand){
            if(!dealFistDamage(attacker, victim)){
                return;     //攻击方没有角色实例 ⇒ 非角色玩家，保留原版互殴
            }
            event.setCancelled(true);
            return;
        }

        boolean hostile = FactionManager.isHostile(attacker.getUniqueId(), victim.getUniqueId());

        if(!MainWeapon.Utils.isMainWeapon(item)){
            if(!hostile){
                event.setCancelled(true);
            }
            return;
        }

        RoleInstance instance = roleManager.getRoleInstance(attacker);

        //如果没有角色返回
        if(instance == null) return;

        String weaponId = MainWeapon.Utils.getWeaponId(item);
        RoleComponent component = instance.componentRegistry().getById(weaponId);

        //★ 友军门禁（必须放在"没有组件"的兜底之前：过期武器的友军伤害也要挡掉）
        if(!hostile){
            boolean allowed = component instanceof MainWeapon weapon && weapon.allowsFriendlyHit();
            if(!allowed){
                event.setCancelled(true);
                return;
            }
        }

        //★ 2026-10-31「无法攻击」排查修复：**先查组件、再取消原版伤害**。
        //旧顺序（先 setCancelled 再查组件）在"手里是角色已换/过期的主武器、当前角色没有对应组件"时，
        //会把事件取消掉却没有任何伤害补上 ⇒ 玩家看到的是"左键完全打不中敌人"，且日志里没有任何异常。
        if(!(component instanceof ActiveComponent active)){
            context.logger().warning("[attack] " + attacker.getName() + " 手持主武器项 '" + weaponId
                    + "' 但当前角色实例里没有对应组件；已保留原版伤害（不再静默取消攻击）");
            return;
        }
        //取消原版事件
        event.setCancelled(true);
        //攻击管道归本 listener：按 id 取通用面 → 判类型 → 受保护调用 → 请求重绘
        instance.invokeComponentHook(component, "onAttack", () -> active.onAttack(new AttackSignal(victim)));
        requestRepaint(instance);
    }

    /**
     * **空手命中 ⇒ 正好 1 点物理伤害**（需求口径 ②：不再走原版，敌我一致）。
     *
     * <p>为什么接管而不是放行原版：原版空手会吃暴击（跳跃暴击 1.5）、力量药水、并且**不产生伤害数字**；
     * 接管后走框架物理原语 ⇒ 数值恒为 1、照常吃护甲 / 受击倍率，还会飘一条灰色 {@code ＊1}
     * （<2 一律灰，正好符合既有显示口径）。
     *
     * @return 是否已接管（{@code false} ⇒ 攻击方没有角色实例 / 没有生命组件，交回原版）
     */
    private boolean dealFistDamage(Player attacker, Player victim){
        RoleInstance instance = roleManager.getRoleInstance(attacker);
        if(instance == null) return false;
        RoleComponent component = instance.componentRegistry().getById(VitalsComponent.ID);
        if(!(component instanceof VitalsComponent vitals)) return false;
        instance.invokeComponentHook(component, "onFist", () ->
                vitals.physicalDamage(victim, attacker, FIST_DAMAGE, FIST_KNOCKBACK));
        return true;
    }

    /**
     * 施放管道（归本 listener）。
     * <p>读物品 id → 按 id 取通用面 → 判「声明了主动入口」→ 判冷却 → 受保护调用 → 请求重绘。
     *
     * @return 是否真的施放了（未命中 / 未声明主动入口 / 冷却中则 {@code false}）
     */
    private boolean cast(RoleInstance instance, String weaponId, CastTrigger trigger){
        RoleComponent component = instance.componentRegistry().getById(weaponId);
        if(!(component instanceof ActiveComponent active)) return false;
        if(active.isCoolingDown()) return false;
        instance.invokeComponentHook(component, "onCast", () -> active.onCast(new CastSignal(trigger)));
        requestRepaint(instance);
        return true;
    }

    /** 请求热键栏重绘（按 id 取渲染组件后调它的通用面；容器不代劳）。 */
    private void requestRepaint(RoleInstance instance){
        //渲染组件由本 listener 自己按 id 取（容器不持有它、也不认识它）
        RoleComponent render = instance.componentRegistry().getById(HotbarRenderComponent.ID);
        if(render instanceof HotbarRenderComponent hotbar) hotbar.markDirty();
    }

    @EventHandler
    public void onLeftClick(PlayerInteractEvent event){
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        Action action = event.getAction();
        if(action != Action.LEFT_CLICK_AIR && action != Action.LEFT_CLICK_BLOCK) return;


        if(!MainWeapon.Utils.isMainWeapon(item)) return;

        RoleInstance instance = roleManager.getRoleInstance(player);
        if(instance == null) return;

        if(instance.isDropping()) return;


        String weaponId = MainWeapon.Utils.getWeaponId(item);

        event.setCancelled(true);

        cast(instance, weaponId, CastTrigger.LEFT_CLICK);
    }

    @EventHandler
    public void onRightClick(PlayerInteractEvent event){
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        Action action = event.getAction();
        if(action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        if(!MainWeapon.Utils.isMainWeapon(item)) return;

        RoleInstance instance = roleManager.getRoleInstance(player);
        if(instance == null) return;

        String weaponId = MainWeapon.Utils.getWeaponId(item);

        event.setCancelled(true);

        cast(instance, weaponId, CastTrigger.RIGHT_CLICK);
    }

    //ignoreCancelled：已取消的丢弃不重复取消、也不触发施法
    @EventHandler(ignoreCancelled = true)
    public void onQDrop(PlayerDropItemEvent event){
        Player player = event.getPlayer();
        ItemStack item = event.getItemDrop().getItemStack();

        if(!MainWeapon.Utils.isMainWeapon(item)) return;

        //取消事件
        event.setCancelled(true);

        RoleInstance instance = roleManager.getRoleInstance(player);
        if(instance == null) return;

        String weaponId = MainWeapon.Utils.getWeaponId(item);

        //设置标记
        instance.setDroppingState(true);
        //1tick后清除标记
        context.scheduler().runLater(() -> {
            instance.setDroppingState(false);
        }, 1L);


        cast(instance, weaponId, CastTrigger.DROP);

    }

    //ignoreCancelled：已取消的点击不重复取消
    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event){
        if(!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack clicked = event.getCurrentItem();
        if(MainWeapon.Utils.isMainWeapon(clicked)){
            event.setCancelled(true);
            return;
        }

        ItemStack cursor = event.getCursor();
        if(MainWeapon.Utils.isMainWeapon(cursor)){
            event.setCancelled(true);
            return;
        }
    }
}
