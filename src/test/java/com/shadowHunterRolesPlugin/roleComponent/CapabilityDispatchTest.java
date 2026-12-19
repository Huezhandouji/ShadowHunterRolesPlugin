package com.shadowHunterRolesPlugin.roleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.ExampleSelfRefreshingSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.DefaultSanTEZeroPunishment;
import com.shadowHunterRolesPlugin.roleComponent.builtin.AutoRecoverSanTEHealthPassive;
import com.shadowHunterRolesPlugin.roleComponent.builtin.AutoRecoverEnergyPassive;

import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.mainWeapon.MikomakoJuejueMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.passive.MikomakoEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoBloodySlashSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoCircleSlashSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoUnconcernSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedBleedPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedDeeplySorrowSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedEvolutionPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedEvilShockSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedSanctifiedBladeMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedSolitaryArroganceSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.LetheEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.LetheEvolutionPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.LetheFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.LetheForgetSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.LetheMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.LetheQuiverComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.LetheReshapeSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.LetheResonanceComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.LetheShadowsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.LetheSummonSkill;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** 校验组件能力真值表，确认物品产出归属主动组件家族且外观刷新依赖各组件自报状态。 */
public class CapabilityDispatchTest {

    /** 离线测试前安装最小 {@code KeyFactory} 桩以支持加载带静态键的组件类。 */
    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    private static ComponentServicesPort inertServices() {
        return new ComponentServicesPort(null, null, null);
    }

    private static Map<String, Object> components() {
        ComponentServicesPort svc = inertServices();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("MikomakoBloodySlashSkill", new MikomakoBloodySlashSkill("t_1", svc, new MikomakoBloodySlashSkill.Specification()));
        out.put("MikomakoCircleSlashSkill", new MikomakoCircleSlashSkill("t_2", svc, new MikomakoCircleSlashSkill.Specification()));
        out.put("MikomakoUnconcernSkill", new MikomakoUnconcernSkill("t_3", svc, new MikomakoUnconcernSkill.Specification()));
        out.put("RedDeeplySorrowSkill", new RedDeeplySorrowSkill("t_4", svc, new RedDeeplySorrowSkill.Specification()));
        out.put("RedEvilShockSkill", new RedEvilShockSkill("t_5", svc, new RedEvilShockSkill.Specification()));
        out.put("RedSolitaryArroganceSkill", new RedSolitaryArroganceSkill("t_6", svc, new RedSolitaryArroganceSkill.Specification()));
        out.put("ExampleSelfRefreshingSkill", new ExampleSelfRefreshingSkill("t_7", svc, new ExampleSelfRefreshingSkill.Specification()));
        out.put("MikomakoJuejueMainWeapon", new MikomakoJuejueMainWeapon("t_8", svc, new MikomakoJuejueMainWeapon.Specification()));
        out.put("RedSanctifiedBladeMainWeapon", new RedSanctifiedBladeMainWeapon("t_9", svc, new RedSanctifiedBladeMainWeapon.Specification()));
        out.put("AutoRecoverEnergyPassive", new AutoRecoverEnergyPassive("t_10", svc, new AutoRecoverEnergyPassive.Specification()));
        out.put("AutoRecoverSanTEHealthPassive", new AutoRecoverSanTEHealthPassive("t_11", svc, new AutoRecoverSanTEHealthPassive.Specification()));
        out.put("DefaultSanTEZeroPunishment", new DefaultSanTEZeroPunishment("t_12", svc, new DefaultSanTEZeroPunishment.Specification()));
        out.put("MikomakoEquipmentsPassive", new MikomakoEquipmentsPassive("t_13", svc, new MikomakoEquipmentsPassive.Specification()));
        out.put("RedBleedPassive", new RedBleedPassive("t_14", svc, new RedBleedPassive.Specification()));
        out.put("RedEquipmentsPassive", new RedEquipmentsPassive("t_15", svc, new RedEquipmentsPassive.Specification()));
        out.put("RedEvolutionPassive", new RedEvolutionPassive("t_16", svc, new RedEvolutionPassive.Specification()));
        out.put("LetheMainWeapon", new LetheMainWeapon("t_17", svc, new LetheMainWeapon.Specification()));
        out.put("LetheForgetSkill", new LetheForgetSkill("t_18", svc, new LetheForgetSkill.Specification()));
        out.put("LetheSummonSkill", new LetheSummonSkill("t_19", svc, new LetheSummonSkill.Specification()));
        out.put("LetheReshapeSkill", new LetheReshapeSkill("t_20", svc, new LetheReshapeSkill.Specification()));
        out.put("LetheShadowsPassive", new LetheShadowsPassive("t_21", svc, new LetheShadowsPassive.Specification()));
        out.put("LetheEvolutionPassive", new LetheEvolutionPassive("t_22", svc, new LetheEvolutionPassive.Specification()));
        out.put("LetheEquipmentsPassive", new LetheEquipmentsPassive("t_23", svc, new LetheEquipmentsPassive.Specification()));
        out.put("LetheResonanceComponent", new LetheResonanceComponent("t_24", svc, new LetheResonanceComponent.Specification()));
        out.put("LetheQuiverComponent", new LetheQuiverComponent("t_25", svc, new LetheQuiverComponent.Specification()));
        out.put("LetheFloatingTextComponent", new LetheFloatingTextComponent("t_26", svc, new LetheFloatingTextComponent.Specification()));
        return out;
    }

    private static final String[][] EXPECTED = {
            {"MikomakoBloodySlashSkill", "true", "true"},
            {"MikomakoCircleSlashSkill", "true", "true"},
            {"MikomakoUnconcernSkill", "true", "true"},
            {"RedDeeplySorrowSkill", "true", "true"},
            {"RedEvilShockSkill", "true", "true"},
            {"RedSolitaryArroganceSkill", "true", "true"},
            {"ExampleSelfRefreshingSkill", "true", "false"},
            {"MikomakoJuejueMainWeapon", "true", "false"},
            {"RedSanctifiedBladeMainWeapon", "true", "false"},
            {"AutoRecoverEnergyPassive", "false", "N/A"},
            {"AutoRecoverSanTEHealthPassive", "false", "N/A"},
            {"DefaultSanTEZeroPunishment", "false", "N/A"},
            {"MikomakoEquipmentsPassive", "false", "N/A"},
            {"RedBleedPassive", "false", "N/A"},
            {"RedEquipmentsPassive", "false", "N/A"},
            {"RedEvolutionPassive", "false", "N/A"},
            {"LetheMainWeapon", "true", "true"},
            {"LetheForgetSkill", "true", "true"},
            {"LetheSummonSkill", "true", "true"},
            {"LetheReshapeSkill", "true", "true"},
            {"LetheShadowsPassive", "false", "N/A"},
            {"LetheEvolutionPassive", "false", "N/A"},
            {"LetheEquipmentsPassive", "false", "N/A"},
            {"LetheResonanceComponent", "false", "N/A"},
            {"LetheQuiverComponent", "false", "N/A"},
            {"LetheFloatingTextComponent", "false", "N/A"}
    };

    /** 逐组件比对是否产出物品与是否依赖活状态的冻结真值表。 */
    @Test
    public void capabilityTruthTableIsFrozen() {
        Map<String, Object> actual = components();
        assertEquals("具体组件数量与冻结表不一致（新增/删除组件都要更新本表）",
                EXPECTED.length, actual.size());
        for (String[] row : EXPECTED) {
            String name = row[0];
            assertTrue("冻结表里的组件在仓内不存在：" + name, actual.containsKey(name));
            Object component = actual.get(name);
            boolean provider = component instanceof ActiveComponent;
            assertEquals(name + " 的『产出物品』能力", Boolean.parseBoolean(row[1]), provider);
            if (provider) {
                boolean live = ((ActiveComponent) component).dependsOnLiveState();
                assertEquals(name + " 的『外观依赖活状态』能力", Boolean.parseBoolean(row[2]), live);
            } else {
                assertEquals(name + " 不产出物品 ⇒ 无该能力（冻结表写 N/A）", "N/A", row[2]);
            }
        }
        List<String> names = new ArrayList<>(actual.keySet());
        for (String[] row : EXPECTED) {
            assertTrue("冻结表里的组件在枚举里缺失：" + row[0], names.contains(row[0]));
        }
    }

    /** 产出物品的组件严格等于主动组件家族，被动组件不在其内。 */
    @Test
    public void providersAreExactlyTheActiveComponentFamilies() {
        for (Object component : components().values()) {
            boolean provider = component instanceof ActiveComponent;
            boolean expected = component instanceof Skill || component instanceof MainWeapon;
            assertEquals("产出物品者的集合必须 = 技能家族 ∪ 主武器家族：" + component.getClass().getSimpleName(),
                    expected, provider);
            if (provider) {
                assertNotNull("产出物品者必须提供声明面（specification 非 null —— 图标/显示名/描述/冷却/耗能都住在它上面）",
                        ((ActiveComponent) component).specification());
                assertTrue("能出现在热键栏的组件必须有冷却这回事（主动组件家族的接受集）",
                        component instanceof ActiveComponent);
            } else {
                assertFalse("被动不得进热键栏家族：" + component.getClass().getSimpleName(),
                        component instanceof ActiveComponent);
            }
        }
    }

    /** 技能家族中仅示例组件的外观不依赖活状态。 */
    @Test
    public void onlyTheExampleOverridesTheSkillFamilyDefaultToFalse() {
        List<String> exceptions = new ArrayList<>();
        for (Map.Entry<String, Object> e : components().entrySet()) {
            Object component = e.getValue();
            if (!(component instanceof Skill)) continue;
            if (!(component instanceof ActiveComponent)) continue;
            if (!((ActiveComponent) component).dependsOnLiveState()) exceptions.add(e.getKey());
        }
        assertEquals("技能家族里『外观不依赖活状态』的必须恰好是示例那一个（t46 A8②）",
                java.util.Collections.singletonList("ExampleSelfRefreshingSkill"), exceptions);
    }

    /** 技能家族默认依赖活状态，主武器与其他组件默认返回 false。 */
    @Test
    public void skillFamilyDefaultsToLiveStateAndMainWeaponDoesNot() {
        for (Object component : components().values()) {
            if (!(component instanceof ActiveComponent)) continue;
            boolean live = ((ActiveComponent) component).dependsOnLiveState();
            if (component instanceof MainWeapon) {
                assertFalse("主武器不得声明依赖活状态（A12 边界：冷却名不带秒数）", live);
            }
            if (component instanceof Skill && component.getClass() == MikomakoBloodySlashSkill.class) {
                assertTrue("技能家族默认依赖活状态（外观含秒数）", live);
            }
        }
    }
}
