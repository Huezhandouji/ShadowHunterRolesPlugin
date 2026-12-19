package com.shadowHunterRolesPlugin.roleComponent.custom.matina;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaKuangPassive;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 校验「马提娜」狂暴值被动 {@link MatinaKuangPassive} 的层数读写、真伤分档、阈值判定、操作面与 HUD 渲染纯函数。 */
public class MatinaKuangTest {

    private static ComponentServicesPort inertServices() {
        return new ComponentServicesPort(null, null, null);
    }

    private static MatinaKuangPassive fresh() {
        return new MatinaKuangPassive(MatinaKuangPassive.ID, inertServices(),
                new MatinaKuangPassive.Specification());
    }

    private static MatinaKuangPassive at(int layers) {
        MatinaKuangPassive passive = fresh();
        passive.setKuang(layers);
        return passive;
    }

    private static String plain(net.kyori.adventure.text.Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    // ===== 层数读写 =====

    @Test
    public void startsAtZero() {
        assertEquals(0, fresh().kuang());
    }

    @Test
    public void addAccumulatesAndReportsAccepted() {
        MatinaKuangPassive passive = fresh();
        assertTrue(passive.addKuang());
        assertEquals(1, passive.kuang());
        assertTrue(passive.addKuang(6));
        assertEquals(7, passive.kuang());
    }

    @Test
    public void addIsRejectedOnceAtCapAndNeverOverflows() {
        MatinaKuangPassive passive = at(MatinaKuangPassive.KUANG_MAX);
        assertFalse("满层必须拒绝再增加", passive.addKuang());
        assertEquals(MatinaKuangPassive.KUANG_MAX, passive.kuang());
    }

    @Test
    public void addRejectsNonPositiveAmounts() {
        MatinaKuangPassive passive = at(5);
        assertFalse(passive.addKuang(0));
        assertFalse(passive.addKuang(-3));
        assertEquals(5, passive.kuang());
    }

    @Test
    public void setClampsBothEnds() {
        MatinaKuangPassive passive = fresh();
        passive.setKuang(-10);
        assertEquals(0, passive.kuang());
        passive.setKuang(MatinaKuangPassive.KUANG_MAX + 500);
        assertEquals(MatinaKuangPassive.KUANG_MAX, passive.kuang());
    }

    @Test
    public void clearResetsToZero() {
        MatinaKuangPassive passive = at(77);
        passive.clearKuang();
        assertEquals(0, passive.kuang());
    }

    // ===== 15 层与 20 层真伤不叠加 =====

    @Test
    public void trueDamageIsOffBelowFifteen() {
        assertEquals(0d, at(14).attackTrueDamage(), 0d);
        assertEquals(0d, at(0).attackTrueDamage(), 0d);
    }

    @Test
    public void trueDamageIsSixFromFifteenToNineteen() {
        assertEquals(6d, at(15).attackTrueDamage(), 0d);
        assertEquals(6d, at(19).attackTrueDamage(), 0d);
    }

    @Test
    public void trueDamageIsEightFromTwentyUpAndDoesNotStack() {
        assertEquals(8d, at(20).attackTrueDamage(), 0d);
        assertEquals("20 层取代 15 层，而不是 6+8", 8d, at(99).attackTrueDamage(), 0d);
    }

    // ===== 阈值判定 =====

    @Test
    public void selfHealThresholdIsOne() {
        assertFalse(at(0).hasSelfHeal());
        assertTrue(at(MatinaKuangPassive.LAYER_SELF_HEAL).hasSelfHeal());
    }

    @Test
    public void slowImmunityThresholdIsTen() {
        assertFalse(at(9).hasSlowImmunity());
        assertTrue(at(MatinaKuangPassive.LAYER_SLOW_IMMUNE).hasSlowImmunity());
    }

    @Test
    public void resistanceThresholdIsThirty() {
        assertFalse(at(29).hasResistance());
        assertTrue(at(MatinaKuangPassive.LAYER_RESISTANCE).hasResistance());
    }

    @Test
    public void overloadFlagFlipsAboveSixty() {
        assertFalse("60 层本身不进入暴走判定", at(MatinaKuangPassive.OVERLOAD_THRESHOLD).overloaded());
        assertTrue(at(MatinaKuangPassive.OVERLOAD_THRESHOLD + 1).overloaded());
    }

    // ===== 组件操作面 =====

    @Test
    public void operationReadsValue() {
        assertEquals("37", at(37).onOperationCommand("value"));
        assertNull("value 不接受参数", at(37).onOperationCommand("value 1"));
    }

    @Test
    public void operationTagsListTheActiveThresholdsInOrder() {
        assertEquals("none", at(0).onOperationCommand("tags"));
        assertEquals("heal8", at(1).onOperationCommand("tags"));
        assertEquals("heal8,energy1", at(4).onOperationCommand("tags"));
        assertEquals("heal8,energy1,sante5", at(7).onOperationCommand("tags"));
        assertEquals("heal8,energy1,sante5,slowImmune", at(10).onOperationCommand("tags"));
        assertEquals("heal8,energy1,sante5,slowImmune,trueDamage6", at(15).onOperationCommand("tags"));
        assertEquals("heal8,energy1,sante5,slowImmune,trueDamage8", at(20).onOperationCommand("tags"));
        assertEquals("heal8,energy1,sante5,slowImmune,trueDamage8,resistance2", at(30).onOperationCommand("tags"));
    }

    @Test
    public void operationWritesReturnTheValueAfterWriting() {
        MatinaKuangPassive passive = fresh();
        assertEquals("5", passive.onOperationCommand("add 5"));
        assertEquals("5", passive.onOperationCommand("value"));
        assertEquals("100", passive.onOperationCommand("set 1000"));
        assertEquals("0", passive.onOperationCommand("clear"));
        assertEquals("0", passive.onOperationCommand("value"));
    }

    @Test
    public void operationRejectsUnknownVerbsBadArityAndBadNumbers() {
        MatinaKuangPassive passive = at(3);
        assertNull(passive.onOperationCommand(null));
        assertNull(passive.onOperationCommand(""));
        assertNull(passive.onOperationCommand("nope"));
        assertNull("add 缺参数", passive.onOperationCommand("add"));
        assertNull("add 多参数", passive.onOperationCommand("add 1 2"));
        assertNull("负数被拒", passive.onOperationCommand("add -3"));
        assertNull("非数字被拒", passive.onOperationCommand("add abc"));
        assertNull(passive.onOperationCommand("clear 1"));
        assertEquals("拒绝的指令不得改动层数", 3, passive.kuang());
    }

    // ===== 可见文案 =====

    @Test
    public void loreLineCarriesLayerCount() {
        assertEquals("狂暴：15 层", plain(MatinaKuangPassive.loreLineFor(15)));
    }

    @Test
    public void loreLineWarnsWhileRollingOverloadDeath() {
        String line = plain(MatinaKuangPassive.loreLineFor(61));
        assertNotNull(line);
        assertTrue("高于 60 层要出现暴走提示，实际 = " + line, line.contains("暴走判定中"));
        assertFalse("60 层本身不提示", plain(MatinaKuangPassive.loreLineFor(60)).contains("暴走判定中"));
    }

    // ===== 动作栏 HUD =====

    /** 60 层前每 5 层填充 1 格，满 12 格对应 60 层。 */
    @Test
    public void barFilledGrowsEveryFiveLayers() {
        assertEquals(0, MatinaKuangPassive.barFilled(0));
        assertEquals(0, MatinaKuangPassive.barFilled(4));
        assertEquals(1, MatinaKuangPassive.barFilled(5));
        assertEquals(11, MatinaKuangPassive.barFilled(55));
        assertEquals(11, MatinaKuangPassive.barFilled(59));
        assertEquals("60 层 = 满格", 12, MatinaKuangPassive.barFilled(60));
        assertEquals("超过 60 层仍是满格，但显示进乱码区", 12, MatinaKuangPassive.barFilled(61));
        assertEquals(12, MatinaKuangPassive.barFilled(100));
        assertEquals("负值按 0 层算", 0, MatinaKuangPassive.barFilled(-5));
        assertEquals("12 格常量", 12, MatinaKuangPassive.BAR_SEGMENTS);
    }

    /** 正常区渲染固定 12 格红色进度条。 */
    @Test
    public void normalBarHasTwelveSlotsAndRedFilledSegments() {
        assertEquals(14, plain(MatinaKuangPassive.barComponent(0, 0)).length());
        assertEquals("[############]", plain(MatinaKuangPassive.barComponent(0, 0)));
        assertEquals("[############]", plain(MatinaKuangPassive.barComponent(60, 0)));
        assertEquals("[############]", plain(MatinaKuangPassive.barComponent(37, 3)));
        assertEquals("0 层：无红色格", 0, countSlots(MatinaKuangPassive.barComponent(0, 0), NamedTextColor.RED));
        assertEquals("5 层：1 格红", 1, countSlots(MatinaKuangPassive.barComponent(5, 0), NamedTextColor.RED));
        assertEquals("55 层：11 格红", 11, countSlots(MatinaKuangPassive.barComponent(55, 0), NamedTextColor.RED));
        assertEquals("60 层：12 格全红", 12, countSlots(MatinaKuangPassive.barComponent(60, 0), NamedTextColor.RED));
    }

    /** 超过 60 层后进度条切换为随帧闪动的红色乱码，60 层本身不乱码。 */
    @Test
    public void overloadAfterSixtyTurnsBarIntoFlashingRedGarble() {
        assertFalse("60 层本身不进乱码区", MatinaKuangPassive.isOverloadDisplay(60));
        assertTrue("61 层进乱码区", MatinaKuangPassive.isOverloadDisplay(61));

        Component garble = MatinaKuangPassive.barComponent(61, 0);
        String first = plain(garble);
        assertEquals("条框长度不变（12 格 + 两个括号）", 14, first.length());
        assertTrue(first.startsWith("["));
        assertTrue(first.endsWith("]"));
        assertFalse("乱码里不应再出现进度用的 '#'", first.contains("#"));
        assertEquals("12 格全是红色系", 12,
                countSlots(garble, NamedTextColor.RED) + countSlots(garble, NamedTextColor.DARK_RED));
        assertEquals("亮红 / 暗红各半", 6, countSlots(garble, NamedTextColor.RED));
        assertEquals(6, countSlots(garble, NamedTextColor.DARK_RED));

        String second = plain(MatinaKuangPassive.barComponent(61, 1));
        assertEquals("同一帧必须可复现", first, plain(MatinaKuangPassive.barComponent(61, 0)));
        assertFalse("相邻帧必须不同（快速闪动）", first.equals(second));
    }

    /** 动作栏整行包含前缀、数值与进度条，超过 60 层追加暴走标记。 */
    @Test
    public void hudLineCarriesValueAndOverloadMarker() {
        String normal = plain(MatinaKuangPassive.hudComponent(37, 0));
        assertTrue("要带狂暴值，实际 = " + normal, normal.contains("狂暴 37/100"));
        assertTrue("要带进度条，实际 = " + normal, normal.contains("[############]"));
        assertFalse(normal.contains("暴走"));

        String overload = plain(MatinaKuangPassive.hudComponent(61, 0));
        assertTrue("要带狂暴值，实际 = " + overload, overload.contains("狂暴 61/100"));
        assertTrue("60 层后要带暴走标记，实际 = " + overload, overload.contains("暴走"));
    }

    private static int countSlots(Component component, net.kyori.adventure.text.format.TextColor color) {
        if (component.children().isEmpty()) {
            return color.equals(component.color()) ? 1 : 0;
        }
        int count = 0;
        for (Component child : component.children()) {
            count += countSlots(child, color);
        }
        return count;
    }
}
