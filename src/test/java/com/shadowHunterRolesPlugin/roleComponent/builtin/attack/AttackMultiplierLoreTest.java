package com.shadowHunterRolesPlugin.roleComponent.builtin.attack;

import com.shadowHunterRolesPlugin.core.ports.ComponentLookupPort;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.ports.RoleInfoPort;
import com.shadowHunterRolesPlugin.core.ports.SelfPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 攻击力展示物品的**倍率一览**离线测试（2026-11-11 追加需求）：
 * 从主武器 / 技能 / 被动的描述 hover 公式里解析倍率，按类别展示。
 */
public class AttackMultiplierLoreTest {

    private static final ComponentServicesPort SERVICES = stubServices();

    @Test
    public void multiplierLoreListsMainWeaponSkillAndPassive() {
        Component line = Component.text("命中：")
                .append(AttackPower.damageText("12 物理", AttackPower.Kind.PHYSICAL, 1.2d));
        RoleComponent main = new FakeMainWeapon(line);
        RoleComponent skill = new FakeSkill(line);
        RoleComponent passive = new FakePassive(line);

        String plain = plain(AttackPowerDisplayComponent.multiplierLore(List.of(main, skill, passive), false));

        assertTrue("应有主武器分类: " + plain, plain.contains("主武器"));
        assertTrue("应有技能分类: " + plain, plain.contains("技能"));
        assertTrue("应有被动分类: " + plain, plain.contains("被动"));
        assertTrue("应显示主武器倍率: " + plain, plain.contains("物理 ×1.2"));
        assertFalse("纯物理条目不应出现在特殊值物品", plain.contains("特殊值"));
    }

    @Test
    public void specialDisplayOnlyListsSpecialValueMultipliers() {
        Component physical = Component.text("命中：")
                .append(AttackPower.damageText("12 物理", AttackPower.Kind.PHYSICAL, 1.2d));
        Component special = Component.text("命中：")
                .append(AttackPower.damageText("3~6 特殊值", AttackPower.Kind.SPECIAL, 0.6d, 1.2d));
        RoleComponent main = new FakeMainWeapon(Component.text("").append(physical).append(special));
        RoleComponent skill = new FakeSkill(physical);

        String plain = plain(AttackPowerDisplayComponent.multiplierLore(List.of(main, skill), true));
        assertTrue("应显示特殊值倍率: " + plain, plain.contains("特殊值 ×0.6~1.2"));
        assertFalse("不应出现物理倍率: " + plain, plain.contains("物理"));
    }

    private static String plain(List<Component> components) {
        return components.stream()
                .map(c -> PlainTextComponentSerializer.plainText().serialize(c))
                .collect(Collectors.joining("\n"));
    }

    // ───────── 测试用最小组件（只关心描述/类别） ─────────

    private static final class FakeMainWeapon extends MainWeapon {
        FakeMainWeapon(Component line) {
            super("fake_main_weapon", SERVICES, new FakeMainSpec(line));
        }

        @Override
        protected boolean canUse() {
            return true;
        }

        @Override
        public ItemStack buildItem() {
            return null;
        }

        private static final class FakeMainSpec extends MainWeapon.Specification<FakeMainWeapon> {
            FakeMainSpec(Component line) {
                super(Component.text("决爵"), List.of(line), Material.STONE, 0);
            }

            @Override
            public FakeMainWeapon create(String id, ComponentServicesPort services) {
                return new FakeMainWeapon(Component.empty());
            }
        }
    }

    private static final class FakeSkill extends Skill {
        FakeSkill(Component line) {
            super("fake_skill", SERVICES, new FakeSkillSpec(line));
        }

        @Override
        protected boolean canUse() {
            return true;
        }

        @Override
        protected int currentEnergy() {
            return 0;
        }

        private static final class FakeSkillSpec extends Skill.Specification<FakeSkill> {
            FakeSkillSpec(Component line) {
                super(Component.text("影袭"), List.of(line), 100, 0, Material.STONE);
            }

            @Override
            public FakeSkill create(String id, ComponentServicesPort services) {
                return new FakeSkill(Component.empty());
            }
        }
    }

    private static final class FakePassive extends PassiveSkill {
        FakePassive(Component line) {
            super("fake_passive", SERVICES, new FakePassiveSpec(line));
        }

        private static final class FakePassiveSpec extends PassiveSkill.Specification<FakePassive> {
            FakePassiveSpec(Component line) {
                super(Component.text("流血"), List.of(line));
            }

            @Override
            public FakePassive create(String id, ComponentServicesPort services) {
                return new FakePassive(Component.empty());
            }
        }
    }

    // ───────── 端口桩（构造期只做非空校验） ─────────

    private static ComponentServicesPort stubServices() {
        SelfPort self = (SelfPort) Proxy.newProxyInstance(
                AttackMultiplierLoreTest.class.getClassLoader(),
                new Class<?>[]{SelfPort.class},
                (proxy, method, args) -> {
                    if ("id".equals(method.getName())) {
                        return UUID.fromString("00000000-0000-0000-0000-000000000002");
                    }
                    return null;
                });
        ComponentLookupPort lookup = (ComponentLookupPort) Proxy.newProxyInstance(
                AttackMultiplierLoreTest.class.getClassLoader(),
                new Class<?>[]{ComponentLookupPort.class},
                (proxy, method, args) -> {
                    Class<?> type = method.getReturnType();
                    if (type == List.class) {
                        return List.of();
                    }
                    if (type == boolean.class) {
                        return false;
                    }
                    if (type == int.class) {
                        return 0;
                    }
                    return null;
                });
        RoleInfoPort info = new RoleInfoPort() {
            @Override
            public String id() {
                return "test";
            }

            @Override
            public String description() {
                return "";
            }
        };
        return new ComponentServicesPort(self, lookup, info);
    }
}
