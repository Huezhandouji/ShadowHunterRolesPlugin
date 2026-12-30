package com.shadowHunterRolesPlugin.roleComponent.custom.seek;

import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.registry.RoleLoader;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.mainWeapon.SeekVanishBladeMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.passive.SeekEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.passive.SeekGoldSlashPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekDeathAndLifeSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekExistAndVanishSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekReasonAndRightSkill;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.logging.Logger;

import static org.junit.Assert.*;

public class SeekLoadoutTest {
    private static Role seek;
    private static final ComponentServicesPort SERVICES = new ComponentServicesPort(null, null, null);

    @BeforeClass
    public static void load() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
        seek = new RoleLoader(Logger.getAnonymousLogger()).defaultDefinitions().stream()
                .filter(def -> def.id().equals("seek")).findFirst().orElseThrow().builder().get().build();
    }

    @Test
    public void 装备作为独立被动注册并保留金色斩击() {
        seek.verifyDependencies();
        assertTrue(seek.getPassiveSkillIds().contains(SeekGoldSlashPassive.ID));
        assertTrue(seek.getPassiveSkillIds().contains(SeekEquipmentsPassive.ID));
        assertTrue(seek.createComponent(SeekEquipmentsPassive.ID, SERVICES) instanceof SeekEquipmentsPassive);
    }

    @Test
    public void 快捷栏顺序与图标_突进不能作为弓箭弹药() {
        assertSlot(0, SeekVanishBladeMainWeapon.ID, Material.GOLDEN_SWORD);
        assertSlot(1, SeekDeathAndLifeSkill.ID, Material.GOLD_NUGGET);
        assertSlot(2, SeekReasonAndRightSkill.ID, Material.FEATHER);
        assertSlot(3, SeekExistAndVanishSkill.ID, Material.ECHO_SHARD);
    }

    private static void assertSlot(int slot, String id, Material icon) {
        var spec = ((ActiveComponent) seek.createComponent(id, SERVICES)).specification();
        assertEquals(slot, spec.slot());
        assertEquals(icon, spec.getIcon());
    }
}
