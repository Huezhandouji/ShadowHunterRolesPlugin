package com.shadowHunterRolesPlugin.roleComponent;

import com.shadowHunterRolesPlugin.roleComponent.base.BowWeapon;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarSpecification;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** 热键栏系统物品的识别与清理工具，扫描范围覆盖 {@code 0} 到 {@link HotbarSpecification#MAX_SLOT}。 */
public final class HotbarItems {

    private HotbarItems() {
    }

    /** 判断物品是否带有本系统任一组件家族的识别键。 */
    public static boolean isSystemItem(ItemStack item) {
        return Skill.Utils.isSkillItem(item)
                || MainWeapon.Utils.isMainWeapon(item)
                || BowWeapon.Utils.isBowWeapon(item);
    }

    /** 清除玩家物品栏内所有带本系统识别键的物品。 */
    public static void clearFrom(Player player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i <= HotbarSpecification.MAX_SLOT; i++) {
            if (isSystemItem(inv.getItem(i))) {
                inv.setItem(i, null);
            }
        }
    }
}
