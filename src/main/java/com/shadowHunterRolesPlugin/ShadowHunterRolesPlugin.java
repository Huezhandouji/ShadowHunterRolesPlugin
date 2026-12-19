package com.shadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.listener.hook.HotbarItemProtectionListener;
import com.shadowHunterRolesPlugin.listener.hook.DamageHookListener;
import com.shadowHunterRolesPlugin.listener.hook.ImmunePotionListener;
import com.shadowHunterRolesPlugin.listener.hook.PlayerKilledHookListener;

import com.shadowHunterRolesPlugin.api.RoleAPI;
import com.shadowHunterRolesPlugin.command.RoleCommand;
import com.shadowHunterRolesPlugin.config.ConfigurationManager;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.internal.api.RoleAPIImpl;
import com.shadowHunterRolesPlugin.internal.event.RoleEventBus;
import com.shadowHunterRolesPlugin.listener.*;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.platform.BukkitSchedulerAdapter;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.platform.RolesContext;
import com.shadowHunterRolesPlugin.registry.RoleLoader;
import com.shadowHunterRolesPlugin.registry.RoleRegistry;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public final class ShadowHunterRolesPlugin extends JavaPlugin {

    private static ShadowHunterRolesPlugin instance;
    private RoleManager roleManager;
    private RolesContext rolesContext;
    private RoleEventBus eventBus;

    private RoleAPI roleAPI;


    @Override
    public void onEnable() {

        instance = this;

        // 首次启动落盘默认 config.yml
        saveDefaultConfig();
        ConfigurationManager.install(new ConfigurationManager(this));

        KeyFactory keys = key -> new NamespacedKey(this, key);
        KeyFactory.Registry.install(keys);

        rolesContext = new RolesContext(this, getLogger(), new BukkitSchedulerAdapter(this), keys);

        RoleRegistry roleRegistry = new RoleRegistry();
        RoleLoader roleLoader = new RoleLoader(getLogger());
        int loadedRoles = roleLoader.loadInto(roleRegistry);
        if (loadedRoles == 0) {
            getLogger().severe("No role templates were registered; /role and SHDF role selection will be unavailable.");
        }

        eventBus = new RoleEventBus();
        roleManager = new RoleManager(rolesContext, roleRegistry, eventBus);
        roleAPI = new RoleAPIImpl(roleManager, roleRegistry, eventBus);

        PluginCommand roleCommand = getCommand("role");
        if(roleCommand == null){
            getLogger().warning("Command 'role' is not declared in plugin.yml; /role is unavailable.");
        }
        else{
            roleCommand.setExecutor(new RoleCommand(roleManager, roleRegistry, roleAPI));
        }

        Bukkit.getPluginManager().registerEvents(new SkillListener(roleManager, rolesContext), this);
        Bukkit.getPluginManager().registerEvents(new MainWeaponListener(roleManager, rolesContext), this);
        Bukkit.getPluginManager().registerEvents(new BowWeaponListener(roleManager, rolesContext), this);
        Bukkit.getPluginManager().registerEvents(new PlayerListener(roleManager, eventBus), this);
        Bukkit.getPluginManager().registerEvents(new CombatStateListener(), this);
        Bukkit.getPluginManager().registerEvents(new RoleEventListener(), this);
        Bukkit.getPluginManager().registerEvents(new DamageHookListener(roleManager), this);
        // 须早于 PlayerListener 的死亡清角色逻辑执行
        Bukkit.getPluginManager().registerEvents(new PlayerKilledHookListener(roleManager), this);
        Bukkit.getPluginManager().registerEvents(new HotbarItemProtectionListener(), this);
        Bukkit.getPluginManager().registerEvents(new ImmunePotionListener(roleManager), this);

        Bukkit.getServicesManager().register(RoleAPI.class, roleAPI, this, ServicePriority.Normal);

        getLogger().info("ShadowHunter Character System enabled.");

    }

    @Override
    public void onDisable() {

        if(roleManager != null){
            // 先清角色再清空订阅，保证清理事件可送达当前订阅者
            roleManager.clearAllPlayersRole();
        }

        if(eventBus != null){
            eventBus.unsubscribeAll();
        }


        getLogger().info("ShadowHunter Character System disabled.");

    }

    public static ShadowHunterRolesPlugin getInstance(){
        return instance;
    }

    public RoleAPI getRoleAPI(){
        return roleAPI;
    }

    /** 按玩家 UUID 查询当前角色实例，无角色时返回 null。 */
    public RoleInstance roleInstanceOf(java.util.UUID uuid){
        return roleManager != null ? roleManager.getRoleInstance(uuid) : null;
    }

}
