package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.ports.SelfPort;
import com.shadowHunterRolesPlugin.manager.BuffManager;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * 校验 {@link BuffComponent} 的自侧与跨玩家操作动词、免疫拦截、负面净化与空参拒绝边界。
 * <p>测试通过内存版 {@link StubBuffManager} 与动态代理玩家替身在离线环境驱动组件逻辑，不依赖服务端药水注册表。
 */
public class BuffComponentOperationTest {

    /** 离线测试前安装最小 {@code KeyFactory} 桩。 */
    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    /** 纯内存 {@link BuffManager} 替身，复刻空参早退、免疫拦截与取最大时长判定。 */
    private static final class StubBuffManager extends BuffManager {

        private final Map<BuffType, Integer> ticks = new LinkedHashMap<>();

        StubBuffManager() {
            super(null, null, null); 
        }

        @Override
        public boolean addBuff(BuffType type, int durationTicks) {
            if (type == null) {
                return false;
            }
            if (type != BuffType.IMMUNE && ticks.containsKey(BuffType.IMMUNE)) {
                return false;
            }
            Integer existing = ticks.get(type);
            if (existing != null) {
                if (durationTicks > existing) {
                    ticks.put(type, durationTicks);
                    return true;
                }
                return false;
            }
            ticks.put(type, durationTicks);
            return true;
        }

        /** 离线替身直接操作内存账本，避免触碰需要服务端注册表的 {@code PotionEffectType}。 */
        @Override
        public void removeBuff(BuffType type) {
            ticks.remove(type);
        }

        @Override
        public boolean hasBuff(BuffType type) {
            return ticks.containsKey(type);
        }

        @Override
        public long getRemainingTicks(BuffType type) {
            return ticks.getOrDefault(type, 0);
        }

        @Override
        public boolean canCastSkill() {
            return !hasBuff(BuffType.STUN) && !hasBuff(BuffType.SILENCE);
        }

        @Override
        public boolean canUseMainWeapon() {
            return !hasBuff(BuffType.STUN);
        }

        /** 按 {@link BuffType#isDebuff()} 清理内存账本中的负面状态。 */
        @Override
        public int clearDebuffs() {
            int cleared = 0;
            for (BuffType type : new ArrayList<>(ticks.keySet())) {
                if (type.isDebuff()) {
                    ticks.remove(type);
                    cleared++;
                }
            }
            return cleared;
        }
    }

    private static final class StubSelf implements SelfPort {

        @Override
        public Player player() {
            return null;
        }

        @Override
        public UUID id() {
            return UUID.fromString("00000000-0000-0000-0000-000000000001");
        }
    }

    private static BuffComponent component() {
        return new BuffComponent("buffs",
                new ComponentServicesPort(new StubSelf(), null, null),
                new StubBuffManager());
    }

    /** 技能闸门在无控制时放行，施加眩晕后拦截。 */
    @Test
    public void canCastReadsTheExistingGate() {
        BuffComponent buffs = component();
        assertEquals("true", buffs.onOperationCommand("can_cast"));
        assertEquals("50", buffs.onOperationCommand("add STUN 50"));
        assertEquals("false", buffs.onOperationCommand("can_cast"));
    }

    /** 主武器闸门在无控制时放行，施加眩晕后拦截。 */
    @Test
    public void canWeaponReadsTheExistingGate() {
        BuffComponent buffs = component();
        assertEquals("true", buffs.onOperationCommand("can_weapon"));
        assertEquals("50", buffs.onOperationCommand("add STUN 50"));
        assertEquals("false", buffs.onOperationCommand("can_weapon"));
    }

    /** 添加 buff 返回写入后的状态，查询与剩余时长读同一账本。 */
    @Test
    public void addHasAndRemainingShareOneTable() {
        BuffComponent buffs = component();
        assertEquals("写后状态 = 剩余刻", "120", buffs.onOperationCommand("add SILENCE 120"));
        assertEquals("true", buffs.onOperationCommand("has SILENCE"));
        assertEquals("120", buffs.onOperationCommand("remaining SILENCE"));
        assertEquals("false", buffs.onOperationCommand("has STUN"));
        assertEquals("0", buffs.onOperationCommand("remaining STUN"));
    }

    /** 0 为合法的持续时长写入值。 */
    @Test
    public void zeroTicksIsAValidWrite() {
        BuffComponent buffs = component();
        assertEquals("0", buffs.onOperationCommand("add IMMUNE 0"));
        assertEquals("true", buffs.onOperationCommand("has IMMUNE"));
    }

    /** 计数与清空接口读取同一账本，空账本下返回 0。 */
    @Test
    public void countAndClearReportTheEmptyLedger() {
        BuffComponent buffs = component();
        assertEquals("0", buffs.onOperationCommand("count"));
        assertEquals("写后状态 = 账本数", "0", buffs.onOperationCommand("clear"));
        assertEquals("0", buffs.onOperationCommand("count"));
    }

    /** 净化负面 buff 时仅移除负面状态，保留免疫类状态且重复调用幂等。 */
    @Test
    public void clearDebuffClearsNegativeBuffsOnly() {
        BuffComponent buffs = component();
        assertEquals("100", buffs.onOperationCommand("add STUN 100"));
        assertEquals("100", buffs.onOperationCommand("add SILENCE 100"));
        assertEquals("0", buffs.onOperationCommand("add IMMUNE 0"));

        assertEquals("写后状态 = 清掉的条数", "2", buffs.onOperationCommand("clear_debuff"));
        assertEquals("false", buffs.onOperationCommand("has STUN"));
        assertEquals("false", buffs.onOperationCommand("has SILENCE"));
        assertEquals("闸门恢复", "true", buffs.onOperationCommand("can_cast"));
        assertEquals("免疫不受影响", "true", buffs.onOperationCommand("has IMMUNE"));
        assertEquals("再清一次无可清", "0", buffs.onOperationCommand("clear_debuff"));
    }

    /** 未知动词、大小写不符或多余参数均返回 {@code null} 且不改状态。 */
    @Test
    public void unknownVerbAndNoArgVerbsWithArgumentsAreRejected() {
        BuffComponent buffs = component();
        assertNull("未知动词", buffs.onOperationCommand("reset"));
        assertNull("大写不符（动词大小写敏感）", buffs.onOperationCommand("CAN_CAST"));
        assertNull("无参动词不得带参数", buffs.onOperationCommand("can_cast 1"));
        assertNull("无参动词不得带参数", buffs.onOperationCommand("count 1"));
        assertNull("无参动词不得带参数", buffs.onOperationCommand("clear 1"));
        assertNull("无参动词不得带参数", buffs.onOperationCommand("clear_debuff 1"));
        assertEquals("拒绝不得改状态", "true", buffs.onOperationCommand("can_cast"));
    }

    /** 空串、空白或 {@code null} 载荷返回 {@code null}。 */
    @Test
    public void emptyPayloadIsRejected() {
        BuffComponent buffs = component();
        assertNull("null", buffs.onOperationCommand(null));
        assertNull("空串", buffs.onOperationCommand(""));
        assertNull("纯空白", buffs.onOperationCommand("   "));
    }

    /** 非法参数、未知 buff id、负数或整数溢出均返回 {@code null}。 */
    @Test
    public void malformedArgumentsAreRejected() {
        BuffComponent buffs = component();
        assertNull("未知 buff id", buffs.onOperationCommand("has NOPE"));
        assertNull("buff id 大小写不符（严格 valueOf）", buffs.onOperationCommand("has silence"));
        assertNull("缺参", buffs.onOperationCommand("has"));
        assertNull("缺参", buffs.onOperationCommand("add SILENCE"));
        assertNull("多参", buffs.onOperationCommand("add SILENCE 1 2"));
        assertNull("非数字", buffs.onOperationCommand("add SILENCE abc"));
        assertNull("负数", buffs.onOperationCommand("add SILENCE -1"));
        assertNull("溢出", buffs.onOperationCommand("add SILENCE 999999999999"));
        assertEquals("全部被拒 ⇒ 表仍为空", "false", buffs.onOperationCommand("has SILENCE"));
    }

    /** 基于 JDK 动态代理的轻量 {@link Player} 身份令牌，避免实现完整接口。 */
    private static Player phantomPlayer(String name) {
        return (Player) java.lang.reflect.Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "toString" -> "phantom:" + name;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> args != null && args.length == 1 && proxy == args[0];
                    default -> defaultValueOf(method.getReturnType());
                });
    }

    private static Object defaultValueOf(Class<?> type) {
        if (!type.isPrimitive() || type == void.class) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == float.class) {
            return 0f;
        }
        if (type == double.class) {
            return 0d;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == char.class) {
            return (char) 0;
        }
        return 0;
    }

    private static final class SelfOfPlayer implements SelfPort {

        private final Player player;

        SelfOfPlayer(Player player) {
            this.player = player;
        }

        @Override
        public Player player() {
            return player;
        }

        @Override
        public UUID id() {
            return UUID.nameUUIDFromBytes(player.getName().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    /** 覆写包内解析钩子的可测施法方组件，用于离线驱动跨玩家调用链。 */
    private static final class Caster extends BuffComponent {

        private final BuffComponent victim;
        private final Player victimToken;
        private final Player rolelessToken;

        Caster(BuffManager ledger, BuffComponent victim, Player victimToken, Player rolelessToken) {
            super("buffs", new ComponentServicesPort(null, null, null), ledger);
            this.victim = victim;
            this.victimToken = victimToken;
            this.rolelessToken = rolelessToken;
        }

        @Override
        BuffComponent targetOf(Player target) {
            return target == victimToken ? victim : null;   
        }

        @Override
        Player onlinePlayer(String name) {
            if ("victim".equals(name)) {
                return victimToken;
            }
            if ("roleless".equals(name)) {
                return rolelessToken;
            }
            return null;                                    
        }
    }

    private static final class CrossFixture {

        final Player victimToken = phantomPlayer("Victim");
        final Player rolelessToken = phantomPlayer("Roleless");

        final BuffComponent victim = new BuffComponent("buffs",
                new ComponentServicesPort(new SelfOfPlayer(victimToken), null, null),
                new StubBuffManager());

        final Caster caster = new Caster(new StubBuffManager(), victim, victimToken, rolelessToken);
    }

    // ===== 跨玩家公开方法 =====

    /** 跨玩家写入作用于目标自身账本，并受目标免疫与最大时长规则约束。 */
    @Test
    public void addToReachesTheTargetsOwnLedger() {
        CrossFixture fx = new CrossFixture();
        assertTrue("本次施加真的落地", fx.caster.addTo(fx.victimToken, BuffType.STUN, 100));
        assertTrue("落在目标账本里", fx.victim.has(BuffType.STUN));
        assertFalse("施法方自己的账本没被写", fx.caster.has(BuffType.STUN));
        assertEquals("读回来的是目标的剩余刻", 100L, fx.caster.remainingTicksOn(fx.victimToken, BuffType.STUN));
    }

    /** 目标无角色、不在线或类型为 {@code null} 时返回 false。 */
    @Test
    public void addToIsRejectedWhenThereIsNoTargetLedger() {
        CrossFixture fx = new CrossFixture();
        assertFalse("在线但无角色", fx.caster.addTo(fx.rolelessToken, BuffType.STUN, 100));
        assertFalse("目标为 null", fx.caster.addTo(null, BuffType.STUN, 100));
        assertFalse("类型为 null", fx.caster.addTo(fx.victimToken, null, 100));
        assertFalse("一条也没进目标账本", fx.victim.has(BuffType.STUN));
    }

    /** 目标处于免疫状态时拦截新增负面 buff 并返回 false。 */
    @Test
    public void addToIsSwallowedByTheTargetsImmunity() {
        CrossFixture fx = new CrossFixture();
        assertTrue(fx.victim.add(BuffType.IMMUNE, 100));
        assertFalse("免疫挡下眩晕", fx.caster.addTo(fx.victimToken, BuffType.STUN, 100));
        assertFalse("眩晕没进账本", fx.victim.has(BuffType.STUN));
        assertTrue("眩晕没上 ⇒ 目标技能闸门仍开", fx.caster.targetOf(fx.victimToken).canCastSkill());
    }

    /** 取最大时长语义下仅实际延长或写入时返回 true。 */
    @Test
    public void addToReportsWhetherTheDurationActuallyChanged() {
        CrossFixture fx = new CrossFixture();
        assertTrue("首次 ⇒ 新增", fx.caster.addTo(fx.victimToken, BuffType.SILENCE, 200));
        assertFalse("更短 ⇒ 不产生变化（保留 200）", fx.caster.addTo(fx.victimToken, BuffType.SILENCE, 100));
        assertFalse("等长 ⇒ 不产生变化", fx.caster.addTo(fx.victimToken, BuffType.SILENCE, 200));
        assertTrue("更长 ⇒ 延长", fx.caster.addTo(fx.victimToken, BuffType.SILENCE, 300));
        assertEquals("读回来是延长后的值", 300L, fx.caster.remainingTicksOn(fx.victimToken, BuffType.SILENCE));
    }

    /** 读类方法对无角色或空目标返回 false 或 0。 */
    @Test
    public void readsReportFalseAndZeroForUnresolvableTargets() {
        CrossFixture fx = new CrossFixture();
        fx.caster.addTo(fx.victimToken, BuffType.STUN, 100);
        assertTrue("目标有该 buff", fx.caster.hasOn(fx.victimToken, BuffType.STUN));
        assertFalse("无角色 ⇒ false", fx.caster.hasOn(fx.rolelessToken, BuffType.STUN));
        assertFalse("null ⇒ false", fx.caster.hasOn(null, BuffType.STUN));
        assertEquals("无角色 ⇒ 0", 0L, fx.caster.remainingTicksOn(fx.rolelessToken, BuffType.STUN));
        assertEquals("null ⇒ 0", 0L, fx.caster.remainingTicksOn(null, BuffType.STUN));
    }

    /** 移除方法从目标账本撤销状态，目标无角色时返回 false。 */
    @Test
    public void removeFromClearsOnTheTarget() {
        CrossFixture fx = new CrossFixture();
        fx.caster.addTo(fx.victimToken, BuffType.STUN, 100);
        assertTrue("移除受理", fx.caster.removeFrom(fx.victimToken, BuffType.STUN));
        assertFalse("目标身上没有了", fx.victim.has(BuffType.STUN));
        assertTrue("幂等：再撤一次仍受理（移除是无条件的）", fx.caster.removeFrom(fx.victimToken, BuffType.STUN));
        assertFalse("无角色 ⇒ 拒绝", fx.caster.removeFrom(fx.rolelessToken, BuffType.STUN));
        assertFalse("类型为 null ⇒ 拒绝", fx.caster.removeFrom(fx.victimToken, null));
    }

    /** 跨玩家净化仅清理目标负面状态，目标无角色时返回 0。 */
    @Test
    public void clearDebuffOnPurgesTheTargetsDebuffsOnly() {
        CrossFixture fx = new CrossFixture();
        fx.caster.addTo(fx.victimToken, BuffType.STUN, 100);
        fx.caster.addTo(fx.victimToken, BuffType.SILENCE, 100);
        assertEquals(2, fx.caster.clearDebuffOn(fx.victimToken));
        assertFalse(fx.victim.has(BuffType.STUN));
        assertFalse(fx.victim.has(BuffType.SILENCE));
        assertEquals("再清一次无可清", 0, fx.caster.clearDebuffOn(fx.victimToken));
        assertEquals("无角色 ⇒ 0（该读口本就不区分'没清到'与'没有账本'）", 0, fx.caster.clearDebuffOn(fx.rolelessToken));
    }

    /** 离线环境下原版药水接口仅校验空参拒绝路径。 */
    @Test
    public void potionPathIsRejectedForNullArgumentsOnly() {
        CrossFixture fx = new CrossFixture();
        assertFalse("效果对象为 null", fx.caster.applyPotionEffectTo(fx.victimToken, (PotionEffect) null));
        assertFalse("目标无角色", fx.caster.applyPotionEffectTo(fx.rolelessToken, (PotionEffect) null));
        assertFalse("药水类型为 null", fx.caster.applyPotionEffectTo(fx.victimToken, null, 100, 1));
        assertEquals("目标账本一条没进", 0, fx.victim.appliedPotionTypeCount());
    }

    // ===== 跨玩家操作动词 =====

    /** 跨玩家写类动词返回目标写入后的状态。 */
    @Test
    public void crossPlayerWriteVerbsActOnTheTarget() {
        CrossFixture fx = new CrossFixture();
        assertEquals("写后目标剩余刻", "100", fx.caster.onOperationCommand("add_to victim STUN 100"));
        assertTrue("确实写进了目标账本", fx.victim.has(BuffType.STUN));
        assertEquals("读回来的是目标的", "100", fx.caster.onOperationCommand("remaining_on victim STUN"));
        assertEquals("撤销后归零", "0", fx.caster.onOperationCommand("remove_from victim STUN"));
        assertEquals("清负面回条数", "0", fx.caster.onOperationCommand("clear_debuff_on victim"));
    }

    /** 跨玩家净化动词返回移除条数，目标无角色时返回 {@code null}。 */
    @Test
    public void clearDebuffOnVerbReportsTheClearedCount() {
        CrossFixture fx = new CrossFixture();
        fx.caster.onOperationCommand("add_to victim STUN 100");
        fx.caster.onOperationCommand("add_to victim SILENCE 100");
        assertEquals("2", fx.caster.onOperationCommand("clear_debuff_on victim"));
        assertNull("无角色 ⇒ 写类拒绝", fx.caster.onOperationCommand("clear_debuff_on roleless"));
    }

    /** 跨玩家写类动词对无角色目标返回 {@code null}，读类动词照常返回结果，不在线玩家一律返回 {@code null}。 */
    @Test
    public void crossPlayerVerbsRejectRolelessWritesButAnswerReads() {
        CrossFixture fx = new CrossFixture();
        assertNull("写：无角色 ⇒ 拒绝", fx.caster.onOperationCommand("add_to roleless STUN 100"));
        assertNull("写：无角色 ⇒ 拒绝", fx.caster.onOperationCommand("remove_from roleless STUN"));
        assertEquals("读：无角色照常回 false", "false", fx.caster.onOperationCommand("has_on roleless STUN"));
        assertEquals("读：无角色照常回 0", "0", fx.caster.onOperationCommand("remaining_on roleless STUN"));

        assertNull("不在线 ⇒ 写类拒绝", fx.caster.onOperationCommand("add_to ghost STUN 100"));
        assertNull("不在线 ⇒ 读类也拒绝（名字本身就是非法参数）", fx.caster.onOperationCommand("has_on ghost STUN"));
        assertNull("不在线 ⇒ 剩余刻同理", fx.caster.onOperationCommand("remaining_on ghost STUN"));
        assertNull("不在线 ⇒ 净化同理", fx.caster.onOperationCommand("clear_debuff_on ghost"));
    }

    /** 跨玩家动词的语法或参数非法时一律返回 {@code null} 且不改状态。 */
    @Test
    public void crossPlayerVerbsRejectMalformedArguments() {
        CrossFixture fx = new CrossFixture();
        assertNull("add_to 缺参", fx.caster.onOperationCommand("add_to victim STUN"));
        assertNull("add_to 多参", fx.caster.onOperationCommand("add_to victim STUN 100 1"));
        assertNull("add_to 未知 buff id", fx.caster.onOperationCommand("add_to victim NOPE 100"));
        assertNull("add_to 大小写不符", fx.caster.onOperationCommand("add_to victim stun 100"));
        assertNull("add_to 非数字", fx.caster.onOperationCommand("add_to victim STUN abc"));
        assertNull("add_to 负数", fx.caster.onOperationCommand("add_to victim STUN -1"));
        assertNull("remove_from 缺参", fx.caster.onOperationCommand("remove_from victim"));
        assertNull("remove_from 未知 buff id", fx.caster.onOperationCommand("remove_from victim NOPE"));
        assertNull("has_on 缺参", fx.caster.onOperationCommand("has_on victim"));
        assertNull("has_on 未知 buff id", fx.caster.onOperationCommand("has_on victim NOPE"));
        assertNull("remaining_on 缺参", fx.caster.onOperationCommand("remaining_on victim"));
        assertNull("clear_debuff_on 无参", fx.caster.onOperationCommand("clear_debuff_on"));
        assertNull("clear_debuff_on 多参", fx.caster.onOperationCommand("clear_debuff_on victim 1"));
        assertFalse("全部被拒 ⇒ 目标账本仍空", fx.victim.has(BuffType.STUN));
    }

    /** 药水动词在查询服务端注册表前先拦截参数个数错误。 */
    @Test
    public void potionVerbsRejectWrongArityBeforeTouchingTheRegistry() {
        CrossFixture fx = new CrossFixture();
        assertNull("effect 缺参", fx.caster.onOperationCommand("effect BLINDNESS 100"));
        assertNull("effect 多参", fx.caster.onOperationCommand("effect BLINDNESS 100 1 0"));
        assertNull("effect_to 缺参", fx.caster.onOperationCommand("effect_to victim BLINDNESS 100"));
        assertNull("effect_to 多参", fx.caster.onOperationCommand("effect_to victim BLINDNESS 100 1 0"));
        assertNull("uneffect 缺参", fx.caster.onOperationCommand("uneffect"));
        assertNull("uneffect 多参", fx.caster.onOperationCommand("uneffect blindness 100"));
        assertEquals("全部被拒 ⇒ 账本没被动过", 0, fx.caster.appliedPotionTypeCount());
    }

    // ===== 单药水撤销路径 =====

    /** 校验 {@code removePotionEffect(null)} 返回 false 且不改动账本。 */
    @Test
    public void removePotionEffectRejectsNullAndLeavesTheLedgerAlone() {
        BuffComponent buffs = component();
        assertFalse("类型为 null ⇒ false（不解析、不记账）", buffs.removePotionEffect(null));
        assertEquals("账本没被动过", 0, buffs.appliedPotionTypeCount());
        assertTrue("闸门也不受影响", buffs.canCastSkill());
    }
}
