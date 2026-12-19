package com.shadowHunterRolesPlugin.roleComponent.custom.hunter;

import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.registry.RoleLoader;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 校验「猎手」的闭区间随机伤害、标记范围、穿刺长廊、拉回控制、进化五档换算与装配注册。 */
public class HunterMechanicsTest {

    /** 离线测试前安装最小 {@code KeyFactory} 桩。 */
    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    // ===== 闭区间随机伤害 =====

    /** 物理与特殊值随机伤害在多次抽样下可取到闭区间上下界。 */
    @Test
    public void physicalAndSanteRollsIncludeBothBounds() {
        Random random = new Random(20261002L);

        int physicalMin = Integer.MAX_VALUE;
        int physicalMax = Integer.MIN_VALUE;
        int santeMin = Integer.MAX_VALUE;
        int santeMax = Integer.MIN_VALUE;
        for (int i = 0; i < 20000; i++) {
            int physical = HunterGrudgeMainWeapon.rollInclusive(random,
                    HunterGrudgeMainWeapon.PHYSICAL_DAMAGE_MIN, HunterGrudgeMainWeapon.PHYSICAL_DAMAGE_MAX);
            int sante = HunterGrudgeMainWeapon.rollInclusive(random,
                    HunterGrudgeMainWeapon.SANTE_DAMAGE_MIN, HunterGrudgeMainWeapon.SANTE_DAMAGE_MAX);
            physicalMin = Math.min(physicalMin, physical);
            physicalMax = Math.max(physicalMax, physical);
            santeMin = Math.min(santeMin, sante);
            santeMax = Math.max(santeMax, sante);
        }

        assertEquals("物理伤害下界必须抽得到（闭区间）",
                HunterGrudgeMainWeapon.PHYSICAL_DAMAGE_MIN, physicalMin);
        assertEquals("物理伤害上界必须抽得到（闭区间）",
                HunterGrudgeMainWeapon.PHYSICAL_DAMAGE_MAX, physicalMax);
        assertEquals("SanTE 伤害下界必须抽得到（闭区间）",
                HunterGrudgeMainWeapon.SANTE_DAMAGE_MIN, santeMin);
        assertEquals("SanTE 伤害上界必须抽得到（闭区间）",
                HunterGrudgeMainWeapon.SANTE_DAMAGE_MAX, santeMax);
    }

    /** 随机区间退化或非法入参时返回下界且不抛异常。 */
    @Test
    public void rollInclusiveDegeneratesSafely() {
        Random random = new Random(7L);
        assertEquals("闭区间退化成一个点时必须回该点", 5, HunterGrudgeMainWeapon.rollInclusive(random, 5, 5));
        assertEquals("上界小于下界时回下界（不抛、不打断战斗）",
                9, HunterGrudgeMainWeapon.rollInclusive(random, 9, 3));
        assertEquals("随机源为 null 时回下界", 9, HunterGrudgeMainWeapon.rollInclusive(null, 9, 3));
    }

    // ===== 标记范围 =====

    /** 30 格标记范围包含边界 0 与 30，排除负数与超距目标。 */
    @Test
    public void markRangeBoundariesAreInclusive() {
        assertTrue("贴身（0 格）也算在范围内", HunterPreyPassive.withinMarkRange(0d));
        assertTrue("29.99 在范围内", HunterPreyPassive.withinMarkRange(29.99d));
        assertTrue("恰好 30 格计入（\"30格内\"含 30）", HunterPreyPassive.withinMarkRange(30d));
        assertFalse("30.01 超出范围", HunterPreyPassive.withinMarkRange(30.01d));
        assertFalse("负距离不合法", HunterPreyPassive.withinMarkRange(-1d));
    }

    // ===== 前方穿刺长廊 =====

    /** 正前方同高 5 格目标命中。 */
    @Test
    public void thrustCorridorAcceptsStraightAhead() {
        assertTrue("正前方 5 格、同高度必须命中",
                HunterPullSkill.insideThrustCorridor(5d, 0d, 0d, 1d, 0d));
        assertTrue("近距离（0.5 格）也算命中",
                HunterPullSkill.insideThrustCorridor(0.5d, 0d, 0d, 1d, 0d));
    }

    /** 前向射程限制在 0 到 12 格，排除背后与超程目标。 */
    @Test
    public void thrustCorridorRejectsBehindAndBeyondRange() {
        assertFalse("背后（前向为负）不该命中",
                HunterPullSkill.insideThrustCorridor(-1d, 0d, 0d, 1d, 0d));
        assertTrue("恰好 12 格命中",
                HunterPullSkill.insideThrustCorridor(12d, 0d, 0d, 1d, 0d));
        assertFalse("12.01 格超出射程",
                HunterPullSkill.insideThrustCorridor(12.01d, 0d, 0d, 1d, 0d));
    }

    /** 侧向容差 1.6 格边界判定准确。 */
    @Test
    public void thrustCorridorRejectsSidewaysTargets() {
        assertTrue("侧向 1.59 在容差内",
                HunterPullSkill.insideThrustCorridor(5d, 1.59d, 0d, 1d, 0d));
        assertFalse("侧向 1.61 超出容差",
                HunterPullSkill.insideThrustCorridor(5d, 1.61d, 0d, 1d, 0d));
    }

    /** 脚底高差容差 2.5 格边界判定准确。 */
    @Test
    public void thrustCorridorRejectsVerticalMismatch() {
        assertTrue("高差 2.49 在容差内",
                HunterPullSkill.insideThrustCorridor(5d, 0d, 2.49d, 1d, 0d));
        assertFalse("高差 2.51 超出容差",
                HunterPullSkill.insideThrustCorridor(5d, 0d, 2.51d, 1d, 0d));
    }

    /** 竖直分量不参与水平侧向偏移计算，避免平地正前方敌人误判超限。 */
    @Test
    public void verticalComponentMustNotLeakIntoLateral() {
        double dx = 5d;
        double dz = 0d;
        double eyeMinusFeet = 1.62d;
        double axisX = 1d;
        double axisZ = 0d;

        assertTrue("同列正前方、高差 1.62 格（眼睛 vs 脚底）必须仍然命中 —— "
                        + "侧向用水平叉积，竖直分量天然不参与",
                HunterPullSkill.insideThrustCorridor(dx, dz, eyeMinusFeet, axisX, axisZ));

        double along = dx * axisX + dz * axisZ;
        double lateralWrong = Math.sqrt(
                Math.pow(dx - along * axisX, 2)
                        + Math.pow(eyeMinusFeet, 2)
                        + Math.pow(dz - along * axisZ, 2));
        assertTrue("回归对照：那种错误写法算出的\"侧向距离\"确实等于竖直差 1.62 > 容差 1.6 ⇒ 必然误判",
                lateralWrong > HunterPullSkill.THRUST_LATERAL);
    }

    // ===== 拉回控制 =====

    /** 拉回距离超过阈值才判定脱离，非法阈值不放行。 */
    @Test
    public void pullEscapeUsesStrictlyGreaterThanThreshold() {
        double t = HunterPullSkill.ESCAPE_DISTANCE;

        assertFalse("原地不动不脱离",
                HunterPullSkill.pullEscaped(10d, 64d, 10d, 10d, 64d, 10d, t));
        assertFalse("自己走了 0.215 格（一秒走路 / 20）不脱离",
                HunterPullSkill.pullEscaped(10d, 64d, 10d, 10.215d, 64d, 10d, t));
        assertFalse("恰好等于阈值不算脱离（判据是严格大于）",
                HunterPullSkill.pullEscaped(10d, 64d, 10d, 10d + t, 64d, 10d, t));
        assertTrue("超过阈值 ⇒ 判定为目标自己位移（技能位移）⇒ 放走",
                HunterPullSkill.pullEscaped(10d, 64d, 10d, 10d + t + 0.001d, 64d, 10d, t));
        assertFalse("阈值为 0 时视为参数非法（宁可不放走）",
                HunterPullSkill.pullEscaped(0d, 0d, 0d, 100d, 0d, 0d, 0d));
        assertFalse("阈值为负时同样视为非法",
                HunterPullSkill.pullEscaped(0d, 0d, 0d, 100d, 0d, 0d, -3d));
    }

    /** 常规拉回速度为每秒 10 格。 */
    @Test
    public void pullSpeedMatchesTenBlocksPerSecond() {
        assertEquals("每秒 10 格 ⇒ 每刻 0.5 格", 0.5d, HunterPullSkill.PULL_SPEED_PER_TICK, 1.0E-9d);
        assertEquals("20 刻的位移必须恰好 10 格",
                10d, HunterPullSkill.PULL_SPEED_PER_TICK * 20d, 1.0E-9d);
    }

    /** 再次释放加速后拉回速度提升至每秒 20 格。 */
    @Test
    public void acceleratedPullSpeedScalesByStepAndCaps() {
        assertEquals("不按 = 常规速度（每秒 10 格）",
                10d, HunterPullSkill.acceleratedPullSpeed(0) * 20d, 1.0E-9d);
        assertEquals("按 1 次 = 每秒 20 格（需求：再次释放为 20 格/秒）",
                20d, HunterPullSkill.acceleratedPullSpeed(1) * 20d, 1.0E-9d);
        assertEquals("按 2 次仍封顶在每秒 20 格",
                20d, HunterPullSkill.acceleratedPullSpeed(2) * 20d, 1.0E-9d);
        assertEquals("按 8 次仍封顶",
                20d, HunterPullSkill.acceleratedPullSpeed(8) * 20d, 1.0E-9d);
        assertEquals("负数按 0 次处理（不抛、不回退速度）",
                10d, HunterPullSkill.acceleratedPullSpeed(-5) * 20d, 1.0E-9d);
    }

    /** 拉回持续时长上限为 2.5 秒。 */
    @Test
    public void pullLastsAtMostTwoAndAHalfSeconds() {
        assertEquals("2.5 秒 = 50 刻", 50, HunterPullSkill.PULL_MAX_TICKS);
        assertEquals("换算成秒必须恰好 2.5",
                2.5d, HunterPullSkill.PULL_MAX_TICKS / 20d, 1.0E-9d);
    }

    /** 拉回目标需同时满足在线、未死亡且生命大于 0。 */
    @Test
    public void draggableRequiresOnlineAliveAndPositiveHealth() {
        assertTrue("活着且在线有血 ⇒ 可拖",
                HunterPullSkill.isDraggable(true, false, 20d));

        assertFalse("已死亡（血量归零）⇒ 不可拖",
                HunterPullSkill.isDraggable(true, true, 0d));
        assertFalse("血量归零但 isDead 还没翻 ⇒ 也不可拖（两侧都判，不赌引擎时点）",
                HunterPullSkill.isDraggable(true, false, 0d));
        assertFalse("血量是负数（某些来源会写成负）⇒ 不可拖",
                HunterPullSkill.isDraggable(true, false, -3d));
        assertFalse("掉线 ⇒ 不可拖",
                HunterPullSkill.isDraggable(false, false, 20d));
        assertFalse("掉线 + 死亡 ⇒ 不可拖",
                HunterPullSkill.isDraggable(false, true, 0d));
    }

    /** 生命归零即视为死亡，不再继续拖拽。 */
    @Test
    public void draggableTreatsZeroHealthAsDeadEvenIfFlagLags() {
        assertFalse("血量为 0 ⇒ 直接视为不可拖",
                HunterPullSkill.isDraggable(true, false, 0d));
        assertTrue("血量 0.5（还没死）⇒ 仍可拖",
                HunterPullSkill.isDraggable(true, false, 0.5d));
    }

    // ===== 击杀去重 =====

    @Test
    public void duplicateKillSameVictimSameTickIsDeduped() {
        UUID victim = UUID.randomUUID();
        assertTrue("同一刻、同一敌人 ⇒ 判为重复投递（只算一层）",
                HunterEvolutionPassive.isDuplicateKill(victim, 1234, victim, 1234));
    }

    @Test
    public void killDedupeDistinguishesVictimAndTick() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        assertFalse("同一刻、不同敌人 ⇒ 两次真实击杀，都要算",
                HunterEvolutionPassive.isDuplicateKill(a, 1234, b, 1234));
        assertFalse("不同刻、同一敌人（复活后再死）⇒ 新的击杀，要算",
                HunterEvolutionPassive.isDuplicateKill(a, 1234, a, 1235));
        assertFalse("还没算过（last = null）⇒ 不是重复",
                HunterEvolutionPassive.isDuplicateKill(null, Integer.MIN_VALUE, a, 7));
    }

    @Test
    public void killDedupeDoesNotSwallowWhenVictimUnknown() {
        UUID a = UUID.randomUUID();
        assertFalse("载荷没带敌人 ⇒ 不去重（宁可按一次击杀算，也不吞掉玩家的层数）",
                HunterEvolutionPassive.isDuplicateKill(a, 5, null, 5));
    }

    // ===== 标记集合 =====

    /** 空标记集与空入参查询均返回 false 且不抛异常。 */
    @Test
    public void markSetStartsEmptyAndIsNullSafe() {
        HunterPreyPassive prey = new HunterPreyPassive("t_hunter_prey",
                new ComponentServicesPort(null, null, null), new HunterPreyPassive.Specification());

        assertEquals("尚未标记任何敌人时计数为 0", 0, prey.markedCount());
        assertFalse("没人被标记", prey.isMarked(java.util.UUID.randomUUID()));
        assertFalse("消费一个不存在的标记必须回 false（否则主武器会白给额外伤害）",
                prey.consumeMark(java.util.UUID.randomUUID()));
        assertFalse("null 不是被标记的对象", prey.isMarked(null));
        assertFalse("消费 null 必须回 false（空安全）", prey.consumeMark(null));
        assertEquals("以上调用都不该改动计数", 0, prey.markedCount());
    }

    // ===== 进化档位 =====

    private static HunterEvolutionPassive evolution() {
        return new HunterEvolutionPassive("t_hunter_evolution", new ComponentServicesPort(null, null, null),
                new HunterEvolutionPassive.Specification());
    }

    /** 仅 1 到 5 级存在进化文案，0 级与 6 级返回空。 */
    @Test
    public void tierTextsCoverExactlyFiveTiers() {
        for (int level = 1; level <= HunterEvolutionPassive.MAX_EVOLUTION_LEVEL; level++) {
            assertNotNull("第 " + level + " 档必须有文案", HunterEvolutionPassive.tierTextOf(level));
            assertTrue("第 " + level + " 档文案必须以档位号开头",
                    HunterEvolutionPassive.tierTextOf(level).startsWith(level + "-"));
        }
        assertNull("第 0 档不存在", HunterEvolutionPassive.tierTextOf(0));
        assertNull("第 6 档不存在（封顶 5）", HunterEvolutionPassive.tierTextOf(6));
        assertEquals("封顶必须是 5", 5, HunterEvolutionPassive.MAX_EVOLUTION_LEVEL);
    }

    /** 升级提示消息包含固定前缀与对应档位文案。 */
    @Test
    public void evolutionMessageCarriesTagAndTierText() {
        String message = HunterEvolutionPassive.evolutionMessageOf(3);
        assertNotNull("第 3 档消息必须存在", message);
        assertTrue("消息必须以 [进化] + 两个空格开头，实际 = " + message,
                message.startsWith("[进化]  "));
        assertTrue("消息必须含该档文案", message.endsWith(HunterEvolutionPassive.tierTextOf(3)));
        assertNull("超出档位的消息回 null", HunterEvolutionPassive.evolutionMessageOf(9));
    }

    /** 1 到 5 级进化逐档调整冷却、生命恢复、抗性、特殊值回复与隐身时长。 */
    @Test
    public void tierEffectsSwitchOnAtTheirOwnLevel() {
        HunterEvolutionPassive evolution = evolution();

        assertEquals("0 级不该有技能 CD 减免", 60, evolution.adjustedSkillCooldownTicks(60));
        assertEquals("0 级不该回复 TE", 0, evolution.grudgeSanTERestore());
        assertEquals("0 级遁形时长 = 声明值 15 秒", 300, evolution.stealthDurationTicks(300));
        assertFalse("0 级没有灵魂脉冲", evolution.stealthSoulPulse());

        evolution.increaseEvolutionLevel();                 
        assertEquals("1 级只给生命恢复，CD 不动", 60, evolution.adjustedSkillCooldownTicks(60));

        evolution.increaseEvolutionLevel();                 
        assertEquals("2 级只给抗性，CD 不动", 60, evolution.adjustedSkillCooldownTicks(60));

        evolution.increaseEvolutionLevel();                 
        assertEquals("3 级起所有技能 CD 减少 1 秒（60 - 20 = 40）",
                40, evolution.adjustedSkillCooldownTicks(60));
        assertEquals("缩短后不得低于 1 刻（否则短 CD 技能会变成无冷却）",
                1, evolution.adjustedSkillCooldownTicks(10));
        assertEquals("声明值 ≤ 0 时原样返回（无冷却这回事）",
                0, evolution.adjustedSkillCooldownTicks(0));
        assertEquals("3 级还没到 TE 回复档", 0, evolution.grudgeSanTERestore());

        evolution.increaseEvolutionLevel();                 
        assertEquals("4 级起 [遗愤] 攻击回复 5 点 TE", 5, evolution.grudgeSanTERestore());
        assertEquals("4 级遁形时长不变", 300, evolution.stealthDurationTicks(300));

        evolution.increaseEvolutionLevel();                 
        assertEquals("5 级遁形时长缩短为 6 秒", 120, evolution.stealthDurationTicks(300));
        assertTrue("5 级起开启灵魂脉冲", evolution.stealthSoulPulse());
        assertEquals("5 级 CD 减免仍在", 40, evolution.adjustedSkillCooldownTicks(60));
    }

    // ===== 装配注册 =====

    /** 校验「猎手」已注册且八个专属组件齐全。 */
    @Test
    public void hunterIsRegisteredWithEightComponents() {
        RoleLoader.Definition hunter = null;
        for (RoleLoader.Definition definition : new RoleLoader(Logger.getLogger("HunterMechanicsTest"))
                .defaultDefinitions()) {
            if ("hunter".equals(definition.id())) {
                hunter = definition;
                break;
            }
        }
        assertNotNull("defaultDefinitions() 里必须有 id = \"hunter\" 的角色（漏了 ⇒ 进游戏选不到猎手）", hunter);

        Role role = hunter.builder().get().build();
        role.verifyDependencies();
        assertTrue("猎手缺必需依赖: " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());

        Set<String> present = role.getComponents().keySet();
        for (String id : List.of(
                "hunter_mainWeapon_grudge",
                "hunter_skill_pounce",
                "hunter_skill_pullback",
                "hunter_skill_stealth",
                "hunter_passive_prey",
                "hunter_evolution_passive",
                "hunter_equipments_passive",
                "role_voice_script")) {
            assertTrue("猎手缺组件 " + id + "，实际 = " + present, present.contains(id));
        }
        int builtIns = 0;
        for (RoleLoader.Definition definition : new RoleLoader(Logger.getLogger("HunterMechanicsTest"))
                .defaultDefinitions()) {
            if ("self_update_example".equals(definition.id())) {
                builtIns = definition.builder().get().build().getComponents().size() - 1;
            }
        }
        assertTrue("注册表里必须有 self_update_example（内建基准）", builtIns > 0);
        assertEquals("猎手应有的组件条数（内建 " + builtIns + " + 8 角色，含语音/圣装）；实际 = " + present,
                builtIns + 8, role.getComponents().size());
    }
}
