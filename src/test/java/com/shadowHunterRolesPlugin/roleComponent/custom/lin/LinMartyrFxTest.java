package com.shadowHunterRolesPlugin.roleComponent.custom.lin;

import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive.LinMartyrPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive.LinMartyrSwords;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 「林 · 殉道审判爆裂」的离线闸门（2026-11-19 新增）。
 *
 * <h2>方法论（照 {@code DefaultSanTEPunishmentParticlesTest}）</h2>
 * 粒子 / 展示实体要活服务器，离线跑不了也无需跑；**可写错且不报错**的是
 * 节奏与几何 ⇒ 全部压进常量与纯函数，这里逐条钉死。粒子调用的
 * {@code data 末位}约定由全仓扫描闸门 {@code ParticleDataContractTest} 自动覆盖。
 *
 * <h2>★ 离线测试必须先装 KeyFactory 桩</h2>
 * {@link LinMartyrPassive} 的 {@code static final NamespacedKey} 走
 * {@code KeyFactory.Registry.of(...)}；没人 install 时抛 {@code IllegalStateException}，
 * 而 JVM 会缓存类初始化失败 ⇒ 之后碰它的代码全变 {@code NoClassDefFoundError}
 * （先例 {@code TekMechanicsTest} 的注释即为此坑立的碑）。
 */
public class LinMartyrFxTest {

    /** 离线测试基设：先装一个最小 {@code KeyFactory} 桩（幂等）。 */
    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    // ───────── 节奏：阶段刻数与顺序关系 ─────────

    /** 十字架显形刻必须落在蓄力段内（太晚看不见、太早没蓄力感）。 */
    @Test
    public void crossRevealTicksSitInsideChargePhase() {
        assertTrue("十字架显形刻必须在蓄力段内",
                LinMartyrPassive.CROSS_TICKS > 0 && LinMartyrPassive.CROSS_TICKS < LinMartyrPassive.CHARGE_TICKS);
    }

    /** 各段刻数全为正且总时长恰好 37 刻（≈1.85 秒：惊艳但不拖沓）。 */
    @Test
    public void phaseTicksArePositiveAndSumToThirtySeven() {
        assertTrue(LinMartyrPassive.SWORD_RISE_TICKS > 0);
        assertTrue(LinMartyrPassive.SWORD_DASH_TICKS > 0);
        assertTrue(LinMartyrPassive.AFTERMATH_TICKS > 0);
        assertTrue("逐级音间隔必须为正且不超过蓄力段",
                LinMartyrPassive.CHARGE_NOTE_INTERVAL_TICKS > 0
                        && LinMartyrPassive.CHARGE_NOTE_INTERVAL_TICKS <= LinMartyrPassive.CHARGE_TICKS);
        assertEquals("审判爆裂总时长 = 16 蓄力 + 6 外抬 + 5 回插 + 10 消散",
                37, LinMartyrPassive.CHARGE_TICKS + LinMartyrPassive.SWORD_RISE_TICKS
                        + LinMartyrPassive.SWORD_DASH_TICKS + LinMartyrPassive.AFTERMATH_TICKS);
    }

    /** 剑阵几何常量（把数 / 半径 / 抬升量钉住 —— 改了要过测试这一关）。 */
    @Test
    public void swordLayoutConstantsArePinned() {
        assertEquals(5, LinMartyrPassive.SWORD_COUNT);
        assertEquals(4.2d, LinMartyrPassive.SWORD_RADIUS, 1.0E-9d);
        assertEquals(0.9d, LinMartyrPassive.SWORD_LIFT_BLOCKS, 1.0E-9d);
        assertEquals(1.3d, LinMartyrPassive.SWORD_SCALE, 1.0E-9d);
    }

    /**
     * 2026-11-20 需求："特殊值归零期间获得缓慢5、时长与动画一致"，追加"其期间额外获得抗性4"。
     * 缓慢 5 = 缓慢 V ⇒ 增幅 4；抗性 4 = 抗性 IV ⇒ 增幅 3；两效时长都等于四段动画总长
     * （改动画时长 ⇒ 两效自动跟着变）。
     */
    @Test
    public void martyrdomSlownessMatchesAnimationDuration() {
        assertEquals("缓慢等级必须是 V（增幅 4）", 4, LinMartyrPassive.MARTYR_SLOWNESS_AMPLIFIER);
        assertEquals("抗性等级必须是 IV（增幅 3）", 3, LinMartyrPassive.MARTYR_RESISTANCE_AMPLIFIER);
        assertEquals("两效时长必须与四段动画严格一致",
                LinMartyrPassive.CHARGE_TICKS + LinMartyrPassive.SWORD_RISE_TICKS
                        + LinMartyrPassive.SWORD_DASH_TICKS + LinMartyrPassive.AFTERMATH_TICKS,
                LinMartyrPassive.MARTYR_FX_TOTAL_TICKS);
    }

    // ───────── 剑基角：均分圆周 ─────────

    /** 剑基角必须均分圆周（错开 2π/n ⇒ 随机的是"整体转多少"，不是"乱撒"）。 */
    @Test
    public void swordAnglesSplitTheCircleEvenly() {
        double[] angles = LinMartyrSwords.swordAngles(5, 0.7d);
        assertEquals(5, angles.length);
        assertEquals(0.7d, angles[0], 1.0E-9d);
        double expectedStep = Math.PI * 2d / 5d;
        for (int i = 1; i < angles.length; i++) {
            assertEquals("相邻剑夹角必须等于 2π/n", expectedStep, angles[i] - angles[i - 1], 1.0E-9d);
        }
    }

    // ───────── 插值进度：方向与形状 ─────────

    /** 外抬 = ease-out（先快后慢，"抬起一瞬到位再蓄"）。 */
    @Test
    public void riseProgressIsMonotonicEaseOut() {
        assertEquals(0d, LinMartyrSwords.riseProgress(0d), 1.0E-9d);
        assertEquals(1d, LinMartyrSwords.riseProgress(1d), 1.0E-9d);
        assertEquals(0d, LinMartyrSwords.riseProgress(-0.5d), 1.0E-9d);
        assertEquals(1d, LinMartyrSwords.riseProgress(1.5d), 1.0E-9d);
        double previous = -1d;
        for (int i = 0; i <= 20; i++) {
            double value = LinMartyrSwords.riseProgress(i / 20d);
            assertTrue("riseProgress 必须单调不降", value >= previous);
            previous = value;
        }
        assertTrue("ease-out 中点必须过半", LinMartyrSwords.riseProgress(0.5d) > 0.5d);
    }

    /** 回插 = ease-in t²（越插越快 ⇒ 力量感；t=1 恰好命中）。 */
    @Test
    public void dashProgressIsMonotonicEaseIn() {
        assertEquals(0d, LinMartyrSwords.dashProgress(0d), 1.0E-9d);
        assertEquals(1d, LinMartyrSwords.dashProgress(1d), 1.0E-9d);
        assertEquals(0d, LinMartyrSwords.dashProgress(-1d), 1.0E-9d);
        assertEquals(1d, LinMartyrSwords.dashProgress(2d), 1.0E-9d);
        double previous = -1d;
        for (int i = 0; i <= 20; i++) {
            double value = LinMartyrSwords.dashProgress(i / 20d);
            assertTrue("dashProgress 必须单调不降", value >= previous);
            previous = value;
        }
        assertTrue("ease-in 中点必须不过半", LinMartyrSwords.dashProgress(0.5d) < 0.5d);
    }

    /** 剑尖俯仰：蓄力期恒 25°、随回插转平归零（冲到中心时恰好水平对准）。 */
    @Test
    public void swordPitchLiftsThenLevels() {
        assertEquals(25d, LinMartyrSwords.swordPitchDegrees(0d), 1.0E-9d);
        assertEquals(0d, LinMartyrSwords.swordPitchDegrees(1d), 1.0E-9d);
        double previous = 26d;
        for (int i = 0; i <= 10; i++) {
            double value = LinMartyrSwords.swordPitchDegrees(i / 10d);
            assertTrue("俯仰必须单调下降", value <= previous);
            previous = value;
        }
    }

    // ───────── 剑位置插值：终点恰为中心 ─────────

    /** 起点 = 生成点；外抬末 = 生成点 + 放射方向 × 抬升 + 上浮 0.55 × 抬升。 */
    @Test
    public void swordPosStartsAtBaseAndLiftsOutward() {
        Location center = new Location(null, 0d, 64d, 0d);
        Location base = new Location(null, 4.2d, 64d, 0d);

        Location start = LinMartyrSwords.swordPos(base, center, 0.9d, 0d, 0d);
        assertEquals("riseP=0 必须仍在生成点", 4.2d, start.getX(), 1.0E-9d);
        assertEquals(64d, start.getY(), 1.0E-9d);
        assertEquals(0d, start.getZ(), 1.0E-9d);

        Location lifted = LinMartyrSwords.swordPos(base, center, 0.9d, 1d, 0d);
        assertEquals("外抬末 = 生成点 + 抬升（放射向外）", 4.2d + 0.9d, lifted.getX(), 1.0E-9d);
        assertEquals("外抬末同时上浮 0.55 × 抬升", 64d + 0.9d * LinMartyrSwords.LIFT_UP_RATIO,
                lifted.getY(), 1.0E-9d);
        assertEquals(0d, lifted.getZ(), 1.0E-9d);
    }

    /** 回插终点必须**恰好等于中心**（三轴逐项 —— 差一点就不是"插进中心"）。 */
    @Test
    public void swordPosDashEndsExactlyAtCenter() {
        Location center = new Location(null, 10d, 70d, -3d);
        Location base = new Location(null, 14.2d, 70d, -3d);
        Location end = LinMartyrSwords.swordPos(base, center, 0.9d, 1d, 1d);
        assertEquals("dashP=1 的 X 必须恰为中心", 10d, end.getX(), 1.0E-9d);
        assertEquals("dashP=1 的 Y 必须恰为中心", 70d, end.getY(), 1.0E-9d);
        assertEquals("dashP=1 的 Z 必须恰为中心", -3d, end.getZ(), 1.0E-9d);
    }

    /** 回插中点必须落在"抬升点 → 中心"的线段上（插值不跑偏）。 */
    @Test
    public void swordPosDashMidpointStaysOnSegment() {
        Location center = new Location(null, 0d, 64d, 0d);
        Location base = new Location(null, 0d, 64d, 4.2d);
        Location lifted = LinMartyrSwords.swordPos(base, center, 0.9d, 1d, 0d);
        Location mid = LinMartyrSwords.swordPos(base, center, 0.9d, 1d, 0.5d);
        double liftedZ = lifted.getZ();
        double midZ = mid.getZ();
        assertTrue("中点必须在抬升点与中心之间", midZ > 0d && midZ < liftedZ);
        assertEquals("X 轴全程为 0（放射线上的插值不横向跑偏）", 0d, mid.getX(), 1.0E-9d);
    }

    // ───────── 几何体：方位角 / 自转方向 / 爆开行程 ─────────

    /** 4 面几何体方位角 = 45° 起步均分 90°（对角布局）。 */
    @Test
    public void martyrShapeAnglesAreDiagonalAndEven() {
        assertEquals(Math.toRadians(45d), LinVfx.martyrShapeAngle(0), 1.0E-9d);
        assertEquals(Math.toRadians(135d), LinVfx.martyrShapeAngle(1), 1.0E-9d);
        assertEquals(Math.toRadians(225d), LinVfx.martyrShapeAngle(2), 1.0E-9d);
        assertEquals(Math.toRadians(315d), LinVfx.martyrShapeAngle(3), 1.0E-9d);
        // 负下标 / 越界下标也必须落到合法面（防 ArrayIndexOutOfBounds）
        assertEquals(LinVfx.martyrShapeAngle(0), LinVfx.martyrShapeAngle(4), 1.0E-9d);
        assertEquals(LinVfx.martyrShapeAngle(3), LinVfx.martyrShapeAngle(-1), 1.0E-9d);
    }

    /** 自转角速度非零且正负交错（各自转各自的 ⇒ 不像同一块贴图复制四份）。 */
    @Test
    public void martyrShapeSpinRatesAlternateDirection() {
        for (int i = 0; i < LinVfx.MARTYR_SHAPE_COUNT; i++) {
            double rate = LinVfx.martyrShapeSpinRate(i);
            assertTrue("自转角速度必须非零", rate != 0d);
            if (i > 0) {
                assertTrue("相邻面自转方向必须相反",
                        Math.signum(rate) != Math.signum(LinVfx.martyrShapeSpinRate(i - 1)));
            }
        }
    }

    /** 爆开行程：起点 0、终点封顶 3.5 格、单调、开头猛（ease-out）。 */
    @Test
    public void martyrBurstTravelBurstsFastThenDrifts() {
        assertEquals(0d, LinVfx.martyrBurstTravel(0, 10), 1.0E-9d);
        assertEquals(LinVfx.MARTYR_BURST_TRAVEL_BLOCKS, LinVfx.martyrBurstTravel(10, 10), 1.0E-9d);
        assertEquals("越界帧夹到封顶", LinVfx.MARTYR_BURST_TRAVEL_BLOCKS,
                LinVfx.martyrBurstTravel(99, 10), 1.0E-9d);
        double previous = -1d;
        for (int f = 0; f <= 10; f++) {
            double travel = LinVfx.martyrBurstTravel(f, 10);
            assertTrue("行程必须单调不降", travel >= previous);
            previous = travel;
        }
        assertTrue("第 1 帧就要冲出明显一段（爆开感）",
                LinVfx.martyrBurstTravel(1, 10) > 0.1d * LinVfx.MARTYR_BURST_TRAVEL_BLOCKS);
    }

    // ───────── 殉道既有纯函数（补欠账：此前无任何测试覆盖）─────────

    /** 生命上限惩罚 = 基础上限 − 4×次数，下限 1，负次数按 0。 */
    @Test
    public void healthCapAfterMartyrdoms() {
        assertEquals("0 次殉道 = 基础上限", VitalsComponent.BASE_MAX_HEALTH,
                LinMartyrPassive.healthCapAfter(0), 1.0E-9d);
        assertEquals("1 次殉道 = 基础上限 − 4",
                VitalsComponent.BASE_MAX_HEALTH - 4d, LinMartyrPassive.healthCapAfter(1), 1.0E-9d);
        assertEquals("10 次殉道触底 1（不允许 0/负上限）", 1d,
                LinMartyrPassive.healthCapAfter(10), 1.0E-9d);
        assertEquals("负次数按 0 处理", VitalsComponent.BASE_MAX_HEALTH,
                LinMartyrPassive.healthCapAfter(-3), 1.0E-9d);
    }

    /** 扣血 = 当前 − 15，下限 0.5（"减血"不是"自杀"）。 */
    @Test
    public void healthAfterLossFloorsAtHalfHeart() {
        assertEquals(5d, LinMartyrPassive.healthAfterLoss(20d), 1.0E-9d);
        assertEquals("10 血扣 15 ⇒ 下限 0.5", 0.5d, LinMartyrPassive.healthAfterLoss(10d), 1.0E-9d);
        assertEquals(0.5d, LinMartyrPassive.healthAfterLoss(-5d), 1.0E-9d);
    }
}
