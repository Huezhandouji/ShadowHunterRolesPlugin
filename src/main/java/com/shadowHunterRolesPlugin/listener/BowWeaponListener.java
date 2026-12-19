package com.shadowHunterRolesPlugin.listener;

import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.platform.RolesContext;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.AttackSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastTrigger;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.BowWeapon;
import com.shadowHunterRolesPlugin.roleComponent.base.BowWeapon.ProjectileHitSignal;
import com.shadowHunterRolesPlugin.roleComponent.base.BowWeapon.ShootSignal;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

/**
 * 弓弩主武器的事件监听器，负责射击、弹射物命中、左键、近战与 Q 键丢弃分发，以及冷却期右键拦截和物品保护。
 */
public class BowWeaponListener implements Listener {

    protected final RoleManager roleManager;
    private final RolesContext context;

    public BowWeaponListener(RoleManager roleManager, RolesContext context) {
        this.roleManager = roleManager;
        this.context = context;
    }

    @EventHandler(ignoreCancelled = true)
    public void onShootBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player shooter)) return;

        ItemStack weapon = event.getBow();
        if (!BowWeapon.Utils.isBowWeapon(weapon)) return;

        if (!(event.getProjectile() instanceof Projectile projectile)) return;

        RoleInstance instance = roleManager.getRoleInstance(shooter);
        if (instance == null) return;

        String weaponId = BowWeapon.Utils.getWeaponId(weapon);
        if (weaponId == null) return;

        RoleComponent component = instance.componentRegistry().getById(weaponId);
        if (!(component instanceof BowWeapon bow)) return;

        BowWeapon.Utils.tagArrow(projectile, weaponId);

        instance.invokeComponentHook(component, "onShoot",
                () -> bow.onShoot(new ShootSignal(projectile, weapon, event.getForce())));
        requestRepaint(instance);
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (projectile == null) return;

        String ownerId = BowWeapon.Utils.arrowOwnerOf(projectile);
        if (ownerId == null) return;

        if (!(projectile.getShooter() instanceof Player shooter)) return;

        RoleInstance instance = roleManager.getRoleInstance(shooter);
        if (instance == null) return;

        RoleComponent component = instance.componentRegistry().getById(ownerId);
        if (!(component instanceof BowWeapon bow)) return;

        instance.invokeComponentHook(component, "onProjectileHit",
                () -> bow.onProjectileHit(new ProjectileHitSignal(
                        projectile, event.getHitEntity(), event.getHitBlock())));
        requestRepaint(instance);
    }

    @EventHandler
    public void onLeftClick(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        Action action = event.getAction();
        if (action != Action.LEFT_CLICK_AIR && action != Action.LEFT_CLICK_BLOCK) return;

        if (!BowWeapon.Utils.isBowWeapon(item)) return;

        RoleInstance instance = roleManager.getRoleInstance(player);
        if (instance == null) return;

        if (instance.isDropping()) return;

        String weaponId = BowWeapon.Utils.getWeaponId(item);
        if (weaponId == null) return;

        event.setCancelled(true);

        cast(instance, weaponId, CastTrigger.LEFT_CLICK);
    }

    /** 冷却期间取消右键以阻止拉弓或装填，其余情况保留原版交互。 */
    @EventHandler
    public void onRightClick(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        ItemStack item = event.getItem();
        if (!BowWeapon.Utils.isBowWeapon(item)) return;

        RoleInstance instance = roleManager.getRoleInstance(event.getPlayer());
        if (instance == null) return;

        String weaponId = BowWeapon.Utils.getWeaponId(item);
        if (weaponId == null) return;

        RoleComponent component = instance.componentRegistry().getById(weaponId);
        if (component instanceof ActiveComponent active && active.isCoolingDown()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onMeleeHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) return;

        ItemStack item = attacker.getInventory().getItemInMainHand();
        if (!BowWeapon.Utils.isBowWeapon(item)) return;

        RoleInstance instance = roleManager.getRoleInstance(attacker);
        if (instance == null) return;

        String weaponId = BowWeapon.Utils.getWeaponId(item);
        if (weaponId == null) return;

        RoleComponent component = instance.componentRegistry().getById(weaponId);
        if (!(component instanceof ActiveComponent active)) {
            context.logger().warning("[attack] " + attacker.getName() + " 手持弓弩主武器项 '" + weaponId
                    + "' 但当前角色实例里没有对应组件；已保留原版伤害（不再静默取消攻击）");
            return;
        }

        event.setCancelled(true);

        if (!(event.getEntity() instanceof Player victim)) return;
        instance.invokeComponentHook(component, "onAttack",
                () -> active.onAttack(new AttackSignal(victim)));
    }

    @EventHandler(ignoreCancelled = true)
    public void onQDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItemDrop().getItemStack();

        if (!BowWeapon.Utils.isBowWeapon(item)) return;

        event.setCancelled(true);

        RoleInstance instance = roleManager.getRoleInstance(player);
        if (instance == null) return;

        String weaponId = BowWeapon.Utils.getWeaponId(item);
        if (weaponId == null) return;

        // 抑制丢弃数据包附带触发的左键交互
        instance.setDroppingState(true);
        context.scheduler().runLater(() -> {
            instance.setDroppingState(false);
        }, 1L);

        cast(instance, weaponId, CastTrigger.DROP);
    }

    private boolean cast(RoleInstance instance, String weaponId, CastTrigger trigger) {
        RoleComponent component = instance.componentRegistry().getById(weaponId);
        if (!(component instanceof ActiveComponent active)) return false;
        if (active.isCoolingDown()) return false;
        instance.invokeComponentHook(component, "onCast", () -> active.onCast(new CastSignal(trigger)));
        requestRepaint(instance);
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;

        ItemStack clicked = event.getCurrentItem();
        if (BowWeapon.Utils.isBowWeapon(clicked)) {
            event.setCancelled(true);
            return;
        }

        ItemStack cursor = event.getCursor();
        if (BowWeapon.Utils.isBowWeapon(cursor)) {
            event.setCancelled(true);
        }
    }

    private void requestRepaint(RoleInstance instance) {
        RoleComponent render = instance.componentRegistry().getById(HotbarRenderComponent.ID);
        if (render instanceof HotbarRenderComponent hotbar) hotbar.markDirty();
    }
}
