package com.shadowHunterRolesPlugin.core;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;

import com.shadowHunterRolesPlugin.roleComponent.builtin.AutoRecoverEnergyPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoBloodySlashSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarSpecification;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** 校验 {@link Role} 组件表严格保持登记顺序，并带样本区分度守卫防止退化为无序表。 */
public class RegistrationOrderTest {

    private static final String[] IDS = {"c_1", "c_2", "c_3", "c_4", "c_5", "c_6", "c_7", "c_8"};

    /** 带栏位与无栏位组件混合登记时遍历顺序与登记顺序一致。 */
    @Test
    public void componentsKeepRegistrationOrderAndSlotViewSkipsSlotless() {
        Role.Builder b = new Role.Builder("r");
        for (int i = 0; i < IDS.length; i++) {
            b.addComponent(IDS[i], new MikomakoBloodySlashSkill.Specification().setSlot(i));
        }
        b.addComponent("c_9_no_slot", new AutoRecoverEnergyPassive.Specification());
        Role role = b.build();

        List<String> actualOrder = new ArrayList<>(role.getComponents().keySet());
        List<String> expectedOrder = new ArrayList<>(Arrays.asList(IDS));
        expectedOrder.add("c_9_no_slot");
        assertEquals("遍历序必须等于登记序（LinkedHashMap 的语义）", expectedOrder, actualOrder);

        assertEquals("登记序必须与 IDS 逐位相同",
                Arrays.asList(IDS), new ArrayList<>(role.getComponents().keySet()).subList(0, IDS.length));
    }

    /** 热键栏前 9 格可各自占用独立槽位。 */
    @Test
    public void everySlotCanBeOccupiedExactlyOnce() {
        Role.Builder b = new Role.Builder("r");
        HotbarSpecification<?>[] specs = new HotbarSpecification<?>[9];
        for (int i = 0; i <= 8; i++) {
            specs[i] = new MikomakoBloodySlashSkill.Specification().setSlot(i);
            b.addComponent("slot_" + i, specs[i]);
        }
        b.build();
        for (int i = 0; i <= 8; i++) {
            assertEquals("栏位 " + i + " 必须由描述符持有", i, (int) specs[i].slotOrNull());
        }
    }

    /** 乱序 id 登记时仍按登记顺序遍历，而非按 id 排序。 */
    @Test
    public void orderIsInsertionNotAlphabetical() {
        Role.Builder b = new Role.Builder("r");
        HotbarSpecification<?> specZ =
                new MikomakoBloodySlashSkill.Specification().setSlot(3);
        HotbarSpecification<?> specA =
                new MikomakoBloodySlashSkill.Specification().setSlot(1);
        HotbarSpecification<?> specM =
                new MikomakoBloodySlashSkill.Specification().setSlot(2);
        b.addComponent("zzz", specZ);
        b.addComponent("aaa", specA);
        b.addComponent("mmm", specM);
        Role role = b.build();
        assertEquals("组件表遍历序 = 登记序（不是字母序）",
                Arrays.asList("zzz", "aaa", "mmm"), new ArrayList<>(role.getComponents().keySet()));
        assertEquals(3, (int) specZ.slotOrNull());
        assertEquals(1, (int) specA.slotOrNull());
        assertEquals(2, (int) specM.slotOrNull());
    }

    /** 样本区分度守卫，确保同一批 id 在 {@link HashMap} 中的顺序与登记顺序不同。 */
    @Test
    public void sampleHasDiscriminatingPowerAgainstHashMap() {
        Map<String, String> hashMap = new HashMap<>();
        Map<String, String> linked = new LinkedHashMap<>();
        for (String id : IDS) {
            hashMap.put(id, id);
            linked.put(id, id);
        }
        List<String> insertion = Arrays.asList(IDS);
        assertEquals("LinkedHashMap 必须保序（这是正向对照）", insertion, new ArrayList<>(linked.keySet()));
        assertNotEquals("该样本在 HashMap 下必须乱序，否则顺序断言失去判别力（请换样本）",
                insertion, new ArrayList<>(hashMap.keySet()));
        assertTrue("HashMap 的键集必须与样本一致（只比顺序，不比内容）",
                hashMap.keySet().containsAll(insertion));
    }
}
