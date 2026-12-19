package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** 校验「特克」真理环绕粒子起始高度与 10 层封顶、跨阈值重复提示、彩虹跳字取色及敌人离场清理逻辑。 */
public class TekTruthFeedbackTest {

    // ===== 真理环绕高度与封顶 =====

    @Test
    public void 真理特效起始高度是零点六格() {
        assertEquals(0.6d, TekDestinyPassive.truthOrbitBaseHeightForTest(), 1.0E-9d);
    }

    @Test
    public void 层数越多环越高_每颗都要往上抬() {
        double stepY = TekDestinyPassive.truthOrbitStepYForTest();
        assertTrue("每颗必须严格往上抬，否则'层数越多越高'不成立，stepY=" + stepY, stepY > 0d);
    }

    @Test
    public void 起始高度必须是正数且不夸张() {
        double base = TekDestinyPassive.truthOrbitBaseHeightForTest();
        assertTrue("0.6 格应当为正", base > 0d);
        assertTrue("不该高过人头（否则看起来飘在空中）", base < 1.0d);
    }

    /** 离线空服务集被动实例，仅用于驱动纯函数读口。 */
    private static final TekDestinyPassive PASSIVE = new TekDestinyPassive(
            TekDestinyPassive.ID,
            new com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort(null, null, null),
            new TekDestinyPassive.Specification());

    private static int orbits(int layers) {
        return PASSIVE.orbitsFor(layers);
    }

    @Test
    public void 十层以内_颗数随层数增长() {
        int prev = orbits(0);
        for (int layers = 1; layers <= 10; layers++) {
            int now = orbits(layers);
            assertTrue("层数 " + layers + " 的颗数不应少于上一层（prev=" + prev + " now=" + now + "）",
                    now >= prev);
            prev = now;
        }
        assertTrue("10 层应当确实画出了粒子", orbits(10) > 0);
        assertTrue("10 层应当比 2 层更高（颗数更多）", orbits(10) > orbits(2));
    }

    @Test
    public void 到达十层后_不再叠高() {
        int atTen = orbits(10);
        for (int layers = 11; layers <= 100; layers++) {
            assertEquals("层数 " + layers + " 应停在 10 层的高度（颗数不再增长）",
                    atTen, orbits(layers));
        }
    }

    @Test
    public void 叠高上限就是十层() {
        assertEquals("叠高上限 = 10（需求）", 10, TekDestinyPassive.truthOrbitMaxLayersForTest());
    }

    @Test
    public void 叠高上限与解锁阈值当前一致_分开改要有意识() {
        assertEquals("叠高上限与解锁阈值当前相等；若要有意分开，请一并更新本条与注释",
                TekTruth.UNLOCK_THRESHOLD, TekDestinyPassive.truthOrbitMaxLayersForTest());
    }

    @Test
    public void 颗数与层数的换算关系正确() {
        int per = TekDestinyPassive.layersPerParticleForTest();
        assertTrue("每颗代表的层数必须为正", per > 0);
        assertEquals(10 / per, orbits(10));
        assertEquals(0, orbits(0));
        assertEquals("负数按 0 处理（纯函数要自洽）", 0, orbits(-5));
    }

    // ===== 跨阈值提示 =====

    @Test
    public void 第一次达到十层_应当提示() {
        assertTrue("9 → 10 = 第一次达到", TekDestinyPassive.crossesUnlockThreshold(9, 10));
    }

    @Test
    public void 已经在阈值之上继续叠加_不应重复提示() {
        assertFalse("10 → 11：已经在阈值上，不重复提示",
                TekDestinyPassive.crossesUnlockThreshold(10, 11));
        assertFalse("20 → 21：同上", TekDestinyPassive.crossesUnlockThreshold(20, 21));
        assertFalse("50 → 51：同上", TekDestinyPassive.crossesUnlockThreshold(50, 51));
    }

    @Test
    public void 掉回阈值之下再达到_应当再次提示() {
        assertTrue("（曾到 15，掉回 9）9 → 10 ⇒ 再提示一次",
                TekDestinyPassive.crossesUnlockThreshold(9, 10));
    }

    @Test
    public void 阈值边界_十正好算达到() {
        assertTrue("9 → 10 命中（>= 阈值）", TekDestinyPassive.crossesUnlockThreshold(9, 10));
        assertTrue("0 → 10 也应提示", TekDestinyPassive.crossesUnlockThreshold(0, 10));
        assertTrue("0 → 30 也应提示", TekDestinyPassive.crossesUnlockThreshold(0, 30));
    }

    @Test
    public void 未达阈值_不提示() {
        assertFalse(TekDestinyPassive.crossesUnlockThreshold(0, 9));
        assertFalse(TekDestinyPassive.crossesUnlockThreshold(8, 9));
    }

    @Test
    public void 多次达到可以多次提示_穷举一段序列() {
        int[] beforeSequence = {9, 10, 20, 9};
        int[] afterSequence = {10, 11, 21, 10};
        int notified = 0;
        for (int i = 0; i < beforeSequence.length; i++) {
            if (TekDestinyPassive.crossesUnlockThreshold(beforeSequence[i], afterSequence[i])) {
                notified++;
            }
        }
        assertEquals("同一敌人被多次达到就该多次提示", 2, notified);
    }

    // ===== 彩虹跳字 =====

    @Test
    public void 彩虹_基本色相取色正确() {
        assertEquals("色相 0 = 红", 0xFF0000, TekRainbow.rgbOf(0f));
        assertEquals("色相 1/6 = 黄", 0xFFFF00, TekRainbow.rgbOf(1f / 6f));
        assertEquals("色相 1/3 = 绿", 0x00FF00, TekRainbow.rgbOf(1f / 3f));
        assertEquals("色相 1/2 = 青", 0x00FFFF, TekRainbow.rgbOf(0.5f));
        assertEquals("色相 2/3 = 蓝", 0x0000FF, TekRainbow.rgbOf(2f / 3f));
    }

    @Test
    public void 彩虹_色相环绕() {
        assertEquals("色相 1 等价于 0", TekRainbow.rgbOf(0f), TekRainbow.rgbOf(1f));
        assertEquals("色相 -1 等价于 0", TekRainbow.rgbOf(0f), TekRainbow.rgbOf(-1f));
        assertEquals("色相 2.25 等价于 0.25", TekRainbow.rgbOf(0.25f), TekRainbow.rgbOf(2.25f));
    }

    @Test
    public void 彩虹_一段字铺满整圈彩虹() {
        int total = 10;
        assertEquals(0f, TekRainbow.hueFor(0, total, 0), 1.0E-6f);
        float last = TekRainbow.hueFor(total - 1, total, 0);
        assertTrue("末字色相应接近一圈的末尾，实际 = " + last, last > 0.85f && last < 1f);
        for (int i = 1; i < total; i++) {
            assertTrue("色相应随字序递增",
                    TekRainbow.hueFor(i, total, 0) > TekRainbow.hueFor(i - 1, total, 0));
        }
    }

    @Test
    public void 彩虹_相位推进会让同一个字换颜色() {
        int total = 8;
        int a = TekRainbow.rgbOf(TekRainbow.hueFor(0, total, 0));
        int b = TekRainbow.rgbOf(TekRainbow.hueFor(0, total, 5));
        int c = TekRainbow.rgbOf(TekRainbow.hueFor(0, total, 20));
        assertNotEquals("相位推进 ⇒ 颜色必须变化（'跳字'的前提）", a, b);
        assertNotEquals("相位继续推进 ⇒ 继续变化", b, c);
    }

    @Test
    public void 彩虹_相位一圈后回到起点() {
        int total = 8;
        assertEquals("相位走满一圈 PHASE_CYCLE ⇒ 回到起点颜色",
                TekRainbow.hueFor(3, total, 0), TekRainbow.hueFor(3, total, TekRainbow.PHASE_CYCLE), 1.0E-6f);
        assertEquals("走两圈也一样",
                TekRainbow.hueFor(3, total, 7), TekRainbow.hueFor(3, total, 7 + 2 * TekRainbow.PHASE_CYCLE), 1.0E-6f);
    }

    @Test
    public void 彩虹_总字数为一也不炸() {
        float hue = TekRainbow.hueFor(0, 1, 3);
        assertTrue("必须落在 [0,1)", hue >= 0f && hue < 1f);
        assertEquals("total=0 也不能除零", 0f, TekRainbow.hueFor(0, 0, 0), 1.0E-6f);
    }

    @Test
    public void 彩虹_空底稿返回空组件不抛异常() {
        assertTrue(TekRainbow.animated(null, 0) != null);
        assertEquals("", net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                .plainText().serialize(TekRainbow.animated(null, 0)));
    }

    // ===== 敌人离场清理 =====

    /** 穷举 {@code isCarrierGone} 全部 16 种布尔组合，任一离场条件成立即判离场。 */
    @Test
    public void 离场判据_任一条件成立即离场() {
        for (int mask = 0; mask < 16; mask++) {
            boolean offline = (mask & 1) != 0;
            boolean notOnline = (mask & 2) != 0;
            boolean dead = (mask & 4) != 0;
            boolean healthZero = (mask & 8) != 0;
            boolean expected = offline || notOnline || dead || healthZero;
            assertEquals("组合 mask=" + mask
                            + "（offline=" + offline + ", notOnline=" + notOnline
                            + ", dead=" + dead + ", healthZero=" + healthZero + "）判据不符",
                    expected,
                    TekDestinyPassive.isCarrierGone(offline, notOnline, dead, healthZero));
        }
    }

    @Test
    public void 离场判据_全部为假才留在场上() {
        assertFalse("四项全假 = 还在场上，不能清",
                TekDestinyPassive.isCarrierGone(false, false, false, false));
    }

    @Test
    public void 离场判据_离线必须清() {
        assertTrue("离线（getPlayer 返回 null）必须清，否则留到 3 分钟惰性过期",
                TekDestinyPassive.isCarrierGone(true, false, false, false));
    }

    @Test
    public void 离场判据_血量归零必须清() {
        assertTrue("血量 ≤ 0 必须清（isDead() 不可靠）",
                TekDestinyPassive.isCarrierGone(false, false, false, true));
        assertTrue("哪怕 isDead() 说还活着，血量归零也要清",
                TekDestinyPassive.isCarrierGone(false, false, false, true));
    }

    @Test
    public void 离场判据_死亡必须清() {
        assertTrue("isDead() 成立必须清",
                TekDestinyPassive.isCarrierGone(false, false, true, false));
    }

    @Test
    public void 离场判据_不在线必须清() {
        assertTrue("isOnline() 为假必须清",
                TekDestinyPassive.isCarrierGone(false, true, false, false));
    }

    // ===== 账本幂等清理 =====

    @Test
    public void 清层幂等_重复清同一个目标不炸且第二次为0() {
        java.util.UUID victim = java.util.UUID.randomUUID();
        try {
            TekTruth.addOne(victim);
            TekTruth.addOne(victim);
            TekTruth.addOne(victim);
            assertEquals(3, TekTruth.layersOf(victim));

            int first = TekTruth.clearOne(victim);
            int second = TekTruth.clearOne(victim);

            assertEquals("第一次清掉 3 层", 3, first);
            assertEquals("第二次已经没有条目 ⇒ 0", 0, second);
            assertEquals("清完层数归零", 0, TekTruth.layersOf(victim));
        } finally {
            TekTruth.resetForTest();
        }
    }

    @Test
    public void 清层后账本里不再有该目标() {
        java.util.UUID victim = java.util.UUID.randomUUID();
        try {
            TekTruth.addOne(victim);
            assertTrue("加过之后快照里应当能看到",
                    TekTruth.snapshot().stream().anyMatch(t -> t.playerId().equals(victim)));
            TekTruth.clearOne(victim);
            assertFalse("清掉之后快照里不应再出现",
                    TekTruth.snapshot().stream().anyMatch(t -> t.playerId().equals(victim)));
        } finally {
            TekTruth.resetForTest();
        }
    }

    @Test
    public void 两条通道先到先清_后到的是无操作() {
        java.util.UUID victim = java.util.UUID.randomUUID();
        try {
            TekTruth.addOne(victim);
            TekTruth.addOne(victim);
            TekTruth.clearOne(victim);
            TekTruth.clearOne(victim);
            assertEquals("后到的清不能凭空造出条目", 0, TekTruth.layersOf(victim));
            assertFalse("账本里不该留空条目",
                    TekTruth.snapshot().stream().anyMatch(t -> t.playerId().equals(victim)));
        } finally {
            TekTruth.resetForTest();
        }
    }
}
