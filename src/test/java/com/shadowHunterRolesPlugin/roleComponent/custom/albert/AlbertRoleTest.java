package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.registry.RoleLoader;
import org.bukkit.NamespacedKey;
import org.bukkit.util.Vector;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.Random;
import java.util.logging.Logger;

import static org.junit.Assert.*;

/** 校验「艾尔伯特」的装配注册与锁定、主武器、无人机系统、突进及语音纯函数契约。 */
public class AlbertRoleTest {

    /** 离线测试前安装最小 {@code KeyFactory} 桩。 */
    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    // ===== 装配校验 =====

    /** 角色 id 已注册在 {@link RoleLoader#defaultDefinitions()} 中。 */
    @Test
    public void albertIsRegistered() {
        boolean found = new RoleLoader(Logger.getLogger("AlbertRoleTest"))
                .defaultDefinitions().stream()
                .anyMatch(definition -> "albert".equals(definition.id()));
        assertTrue("albert 必须被注册进默认角色表（否则进游戏选不到）", found);
    }

    /** 角色装配与依赖自检通过。 */
    @Test
    public void albertAssemblesAndVerifies() {
        Role.Builder builder = new RoleLoader(Logger.getLogger("AlbertRoleTest"))
                .defaultDefinitions().stream()
                .filter(definition -> "albert".equals(definition.id()))
                .findFirst()
                .orElseThrow()
                .builder()
                .get();
        Role role = builder.build();
        assertNotNull("albert 必须能 build 出角色", role);
        role.verifyDependencies();
    }

    // ===== 锁定被动 =====

    /** 到期刻等于当前刻即视为已过期。 */
    @Test
    public void markExpiresAtDueTick() {
        assertFalse(AlbertLockOnPassive.isMarkExpired(99, 100));
        assertTrue(AlbertLockOnPassive.isMarkExpired(100, 100));
        assertTrue(AlbertLockOnPassive.isMarkExpired(101, 100));
    }

    /** 零件层数达到上限后回绕归零。 */
    @Test
    public void partsWrapAroundAtRequired() {
        int parts = 0;
        for (int hit = 1; hit < AlbertLockOnPassive.PARTS_REQUIRED; hit++) {
            parts = AlbertLockOnPassive.partsAfterHit(parts);
            assertEquals(hit, parts);
        }
        assertEquals("满 4 层必须回绕到 0", 0,
                AlbertLockOnPassive.partsAfterHit(AlbertLockOnPassive.PARTS_REQUIRED - 1));
    }

    /** 零件层数始终落在合法区间内。 */
    @Test
    public void partsAlwaysWithinRange() {
        for (int input = -5; input < 20; input++) {
            int next = AlbertLockOnPassive.partsAfterHit(input);
            assertTrue("input=" + input + " 结果越界: " + next,
                    next >= 0 && next < AlbertLockOnPassive.PARTS_REQUIRED);
        }
    }

    /** 标记持续时长为 20 秒。 */
    @Test
    public void markDurationIsTwentySeconds() {
        assertEquals(400, AlbertLockOnPassive.MARK_DURATION_TICKS);
        assertEquals(4, AlbertLockOnPassive.PARTS_REQUIRED);
    }

    // ===== 主武器 =====

    /** 闭区间随机整数覆盖两端且不越界。 */
    @Test
    public void rollInclusiveCoversBothEnds() {
        Random random = new Random(20261006L);
        boolean sawMin = false;
        boolean sawMax = false;
        for (int i = 0; i < 2000; i++) {
            int value = AlbertMainWeapon.rollInclusive(random, 3, 6);
            assertTrue("越界: " + value, value >= 3 && value <= 6);
            if (value == 3) {
                sawMin = true;
            }
            if (value == 6) {
                sawMax = true;
            }
        }
        assertTrue("必须能取到下限 3", sawMin);
        assertTrue("必须能取到上限 6", sawMax);
    }

    /** 随机区间入参非法时安全退化返回下界。 */
    @Test
    public void rollInclusiveDegradesGracefully() {
        assertEquals(5, AlbertMainWeapon.rollInclusive(null, 5, 9));
        assertEquals(5, AlbertMainWeapon.rollInclusive(new Random(1L), 5, 5));
        assertEquals(5, AlbertMainWeapon.rollInclusive(new Random(1L), 5, 2));
    }

    /** 仅弹匣未满且能量充足时回复弹药。 */
    @Test
    public void ammoRegenNeedsRoomAndEnergy() {
        assertFalse("弹匣满不回复", AlbertMainWeapon.shouldRegenAmmo(6, 6, 100));
        assertFalse("能量不足不回复", AlbertMainWeapon.shouldRegenAmmo(3, 6, 1));
        assertTrue("有位置且能量够 ⇒ 回复", AlbertMainWeapon.shouldRegenAmmo(3, 6, 2));
    }

    /** 开火需同时满足有弹药且通过射速闸门。 */
    @Test
    public void firingNeedsAmmoAndInterval() {
        assertFalse("没弹药打不出", AlbertMainWeapon.canFire(0, 100, 0));
        assertFalse("射速闸门未到", AlbertMainWeapon.canFire(3, 100, 101));
        assertTrue("有弹药且闸门已到", AlbertMainWeapon.canFire(3, 100, 100));
    }

    /** 校验主武器基础数值与冷却常量。 */
    @Test
    public void weaponConstantsMatchSpec() {
        assertEquals(6, AlbertMainWeapon.MAGAZINE_SIZE);
        assertEquals(2, AlbertMainWeapon.SHOT_INTERVAL_TICKS);   
        assertEquals(100, AlbertMainWeapon.AMMO_REGEN_TICKS);    
        assertEquals(2, AlbertMainWeapon.AMMO_REGEN_ENERGY_COST);
        assertEquals(3, AlbertMainWeapon.MELEE_SANTE_MIN);
        assertEquals(6, AlbertMainWeapon.MELEE_SANTE_MAX);
        assertEquals(3, AlbertMainWeapon.SHOT_SANTE_MIN);
        assertEquals(6, AlbertMainWeapon.SHOT_SANTE_MAX);
    }

    // ===== 无人机系统 =====

    /** 集火窗口内按 1.5 倍缩短发射间隔，非集火保持原值。 */
    @Test
    public void focusShortensIntervals() {
        assertEquals(120, AlbertDroneSystem.intervalTicks(120, false));
        assertEquals(80, AlbertDroneSystem.intervalTicks(120, true));
        assertEquals(14, AlbertDroneSystem.intervalTicks(14, false));
        assertEquals(9, AlbertDroneSystem.intervalTicks(14, true));
    }

    /** 发射间隔恒大于 0。 */
    @Test
    public void intervalNeverZero() {
        for (int base = 0; base <= 20; base++) {
            assertTrue(AlbertDroneSystem.intervalTicks(base, false) >= 1);
            assertTrue(AlbertDroneSystem.intervalTicks(base, true) >= 1);
        }
    }

    /** 编队级发射闸门在间隔未满时拦截，满后放行。 */
    @Test
    public void launchGateBehaviour() {
        assertTrue("从未起飞过必须放行", AlbertDroneSystem.canLaunch(100, -1, false));
        assertFalse("闸门未到", AlbertDroneSystem.canLaunch(100, 90, false));
        assertTrue("刚好到闸门", AlbertDroneSystem.canLaunch(104, 90, false));
        assertFalse("集火闸门未到", AlbertDroneSystem.canLaunch(98, 90, true));
        assertTrue("集火闸门已到", AlbertDroneSystem.canLaunch(99, 90, true));
    }

    /** 校验常规无人机基础常量。 */
    @Test
    public void droneConstantsMatchSpec() {
        assertEquals(4, AlbertDroneSystem.MAX_DRONES);
        assertEquals(120, AlbertDroneSystem.LAUNCH_INTERVAL_TICKS);   
        assertEquals(14, AlbertDroneSystem.LAUNCH_GATE_TICKS);        
        assertEquals(40, AlbertDroneSystem.OUTBOUND_TIMEOUT_TICKS);   
        assertEquals(3.0d, AlbertDroneSystem.ATTACK_RADIUS, 1e-9);
        assertEquals(0.75d, AlbertDroneSystem.SPEED_PER_TICK, 1e-9);  
        assertEquals("集火窗口 10 秒", 200, AlbertDroneSystem.FOCUS_WINDOW_TICKS);
        assertEquals("集火期内出击超时放宽到 10 秒", 200, AlbertDroneSystem.FOCUS_OUTBOUND_TIMEOUT_TICKS);
        assertEquals(255, AlbertDroneSystem.SHIELD_RESISTANCE_AMPLIFIER);
        assertEquals(5, AlbertDroneSystem.SHIELD_SPEED_AMPLIFIER);    
        assertEquals(40, AlbertDroneSystem.SHIELD_SPEED_TICKS);       
    }

    /** 校验自杀式无人机引信与爆炸半径常量。 */
    @Test
    public void kamikazeConstantsMatchSpec() {
        assertEquals(60, AlbertDroneSystem.KAMIKAZE_CHARGE_TICKS);    
        assertEquals(20, AlbertDroneSystem.KAMIKAZE_FUSE_TICKS);      
        assertEquals(7.0d, AlbertDroneSystem.KAMIKAZE_BLAST_RADIUS, 1e-9);
        assertEquals(10d, AlbertDroneSystem.KAMIKAZE_SOUL_DAMAGE, 1e-9);
        assertEquals(10, AlbertDroneSystem.KAMIKAZE_SANTE_DAMAGE);
        assertEquals(8d, AlbertDroneSystem.KAMIKAZE_SELF_HEAL, 1e-9);
    }

    /** 校验哨戒与诱饵无人机持续时长、触发半径与缓慢等级常量。 */
    @Test
    public void sentryAndDecoyConstantsMatchSpec() {
        assertEquals(10.0d, AlbertDroneSystem.SENTRY_RADIUS, 1e-9);
        assertEquals(0, AlbertDroneSystem.SENTRY_SLOWNESS_AMPLIFIER);  
        assertEquals(80, AlbertDroneSystem.DECOY_LIFETIME_TICKS);      
        assertEquals(4.0d, AlbertDroneSystem.DECOY_TRIGGER_RADIUS, 1e-9);
        assertEquals(10d, AlbertDroneSystem.DECOY_PHYSICAL_DAMAGE, 1e-9);
        assertEquals(2, AlbertDroneSystem.DECOY_SLOWNESS_AMPLIFIER);   
        assertEquals(3, AlbertDroneSystem.DECOY_SANTE_MIN);
        assertEquals(10, AlbertDroneSystem.DECOY_SANTE_MAX);
    }

    /** 校验三技能充能次数、回复消耗与连发间隔常量。 */
    @Test
    public void thrustConstantsMatchSpec() {
        assertEquals(2, AlbertThrustSkill.MAX_CHARGES);
        assertEquals(160, AlbertThrustSkill.CHARGE_REGEN_TICKS);       
        assertEquals(6, AlbertThrustSkill.CHARGE_REGEN_ENERGY_COST);
        assertEquals(8.0d, AlbertThrustSkill.DASH_DISTANCE, 1e-9);
        assertEquals(3, AlbertThrustSkill.DASH_RESISTANCE_AMPLIFIER);  
        assertEquals("两次释放之间 0.5 秒", 10, AlbertThrustSkill.RELEASE_INTERVAL_TICKS);
        assertEquals("跃起高度 0.5 格", 0.5d, AlbertThrustSkill.DASH_LIFT, 1e-9);
        assertEquals("跃起阶段 3 刻", 3, AlbertThrustSkill.HOP_TICKS);
    }

    /** 突进方向夹平向下分量并保留向上分量，确保平地突进稳定前进。 */
    @Test
    public void dashDirectionClampsDownwardButKeepsUpward() {
        Vector level = AlbertThrustSkill.dashDirection(new Vector(0d, 0d, 1d));
        assertEquals("平视不该有竖直分量", 0d, level.getY(), 1e-9);
        assertEquals("必须是单位向量", 1d, level.length(), 1e-9);

        Vector down = AlbertThrustSkill.dashDirection(new Vector(0d, -0.7d, 0.7d));
        assertEquals("向下的分量必须被夹成 0", 0d, down.getY(), 1e-9);
        assertEquals("夹掉后仍要归一化", 1d, down.length(), 1e-9);

        Vector up = AlbertThrustSkill.dashDirection(new Vector(0d, 0.6d, 0.8d));
        assertTrue("向上的分量必须保留", up.getY() > 0d);
        assertEquals("仍要归一化", 1d, up.length(), 1e-9);

        Vector straightDown = AlbertThrustSkill.dashDirection(new Vector(0d, -1d, 0d));
        assertEquals("退化时必须是单位向量", 1d, straightDown.length(), 1e-9);
        assertEquals("退化时不能有竖直分量", 0d, straightDown.getY(), 1e-9);

        assertEquals(1d, AlbertThrustSkill.dashDirection(null).length(), 1e-9);
        assertEquals(1d, AlbertThrustSkill.dashDirection(new Vector()).length(), 1e-9);
    }

    /** 充能满仓时不再消耗能量继续存储。 */
    @Test
    public void fullChargesNeverConsumeEnergy() {
        assertFalse("满仓不回复（也不扣能量）",
                AlbertThrustSkill.shouldRegenCharge(2, 2, 100));
        assertFalse("满仓且能量为 0 也不回复",
                AlbertThrustSkill.shouldRegenCharge(2, 2, 0));
        assertFalse("未满但能量不足不回复",
                AlbertThrustSkill.shouldRegenCharge(1, 2, 5));
        assertTrue("未满且能量够 ⇒ 回复",
                AlbertThrustSkill.shouldRegenCharge(1, 2, 6));
        assertTrue("空仓且能量够 ⇒ 回复",
                AlbertThrustSkill.shouldRegenCharge(0, 2, 100));
    }

    /** 二技能信号弹射程为 25 格。 */
    @Test
    public void huntOrderRangeIsTwentyFive() {
        assertEquals(25.0d, AlbertHuntOrderSkill.MAX_AIM_RANGE, 1e-9);
    }

    /** 索敌范围扩展过期后回落至 15 格基准值。 */
    @Test
    public void searchRangeFallsBackToBaseAfterExpiry() {
        double base = AlbertDroneSystem.BASE_SEARCH_RANGE;
        double expanded = AlbertDroneSystem.ASSEMBLE_SEARCH_RANGE;
        assertEquals(15.0d, base, 1e-9);
        assertEquals(25.0d, expanded, 1e-9);
        assertEquals("未扩展（到期刻 0）⇒ 基准", base,
                AlbertDroneSystem.searchRangeFor(base, expanded, 500, 0), 1e-9);
        assertEquals("扩展期内 ⇒ 扩展值", expanded,
                AlbertDroneSystem.searchRangeFor(base, expanded, 500, 501), 1e-9);
        assertEquals("到期刻等于当前刻 ⇒ 已经回到基准", base,
                AlbertDroneSystem.searchRangeFor(base, expanded, 500, 500), 1e-9);
        assertEquals("已过期 ⇒ 基准", base,
                AlbertDroneSystem.searchRangeFor(base, expanded, 500, 499), 1e-9);
    }

    /** 动作栏头尾装饰字符一致。 */
    @Test
    public void hudBracketIsGetaMark() {
        assertEquals("〓", AlbertDroneSystem.HUD_BRACKET);
        assertEquals(1, AlbertDroneSystem.HUD_BRACKET.codePointCount(0,
                AlbertDroneSystem.HUD_BRACKET.length()));
    }

    // ===== 语音台词 =====

    /** 扩展语音时刻标识两两互不重复。 */
    @Test
    public void expansionMomentsAreDistinct() {
        String[] moments = {
                AlbertFloatingTextComponent.MOMENT_MELEE_HIT,
                AlbertFloatingTextComponent.MOMENT_SHOT_HIT,
                AlbertFloatingTextComponent.MOMENT_LOCK,
                AlbertFloatingTextComponent.MOMENT_SKILL_1,
                AlbertFloatingTextComponent.MOMENT_SKILL_2,
                AlbertFloatingTextComponent.MOMENT_SKILL_3,
                AlbertFloatingTextComponent.MOMENT_SKILL_4,
                AlbertFloatingTextComponent.MOMENT_KILL_MARKED,
                AlbertFloatingTextComponent.MOMENT_KILL_DRONE,
                AlbertFloatingTextComponent.MOMENT_FULL,
                AlbertFloatingTextComponent.MOMENT_NO_DRONE,
                AlbertFloatingTextComponent.MOMENT_CLOAK,
                AlbertFloatingTextComponent.MOMENT_SENTRY,
                AlbertFloatingTextComponent.MOMENT_SHIELD,
                AlbertFloatingTextComponent.MOMENT_CONTROLLED,
                AlbertFloatingTextComponent.MOMENT_OVERLOAD
        };
        for (int i = 0; i < moments.length; i++) {
            for (int j = i + 1; j < moments.length; j++) {
                assertNotEquals("时刻标识撞名: " + moments[i], moments[i], moments[j]);
            }
        }
    }
}
