package com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验 {@link HotbarRenderer#contentDiffers} 的槽位内容变化判定真值表。 */
public class HotbarRenderCallbackTest {

    /** 首帧无基线时判定为有变化。 */
    @Test
    public void firstFrameWithNoBaselineCountsAsChanged() {
        assertTrue("首帧（previous == null）必须视作有变化",
                HotbarRenderer.contentDiffers(null, 3, false));
    }

    /** 槽位不在上一帧基线中时判定为有变化。 */
    @Test
    public void slotAbsentFromBaselineCountsAsChanged() {
        Map<Integer, String> baseline = new HashMap<>();
        baseline.put(0, "A");
        assertTrue("槽位 5 不在基线里 ⇒ 必须视作有变化",
                HotbarRenderer.contentDiffers(baseline, 5, false));
    }

    /** 槽位在基线中且物品内容不同时判定为有变化。 */
    @Test
    public void sameSlotWithDifferentContentCountsAsChanged() {
        Map<Integer, String> baseline = new HashMap<>();
        baseline.put(3, "可用");
        assertTrue("同一槽位内容由 A 变 B ⇒ 必须视作有变化",
                HotbarRenderer.contentDiffers(baseline, 3, true));
    }

    /** 槽位在基线中且物品内容相同时判定为无变化。 */
    @Test
    public void sameSlotWithIdenticalContentCountsAsUnchanged() {
        Map<Integer, String> baseline = new HashMap<>();
        baseline.put(3, "冷却中");
        assertFalse("同一槽位内容逐字相同 ⇒ 必须视作【无变化】，否则会多报回调",
                HotbarRenderer.contentDiffers(baseline, 3, false));
    }

    /** 同一基线与槽位仅随内容差异翻转判定结果。 */
    @Test
    public void changeFlagAloneDrivesTheVerdict() {
        Map<Integer, String> baseline = new HashMap<>();
        baseline.put(1, "x");
        assertTrue("同一槽位 + incomingDifferent=true ⇒ true",
                HotbarRenderer.contentDiffers(baseline, 1, true));
        assertFalse("同一槽位 + incomingDifferent=false ⇒ false（与上一条形成对照）",
                HotbarRenderer.contentDiffers(baseline, 1, false));
    }

    /** 多槽位基线中仅变动的槽位判定为有变化。 */
    @Test
    public void onlyTheTouchedSlotReportsChange() {
        Map<Integer, String> baseline = new HashMap<>();
        baseline.put(0, "技能A");
        baseline.put(1, "技能B");
        baseline.put(2, "主武器");
        assertTrue("槽位 1 内容变了 ⇒ 有变化", HotbarRenderer.contentDiffers(baseline, 1, true));
        assertFalse("槽位 0 没动 ⇒ 无变化", HotbarRenderer.contentDiffers(baseline, 0, false));
        assertFalse("槽位 2 没动 ⇒ 无变化", HotbarRenderer.contentDiffers(baseline, 2, false));
    }

    /** 空基线与首帧 {@code null} 基线同样判定为有变化。 */
    @Test
    public void emptyBaselineBehavesLikeFirstFrameForAbsentSlots() {
        Map<Integer, String> empty = new HashMap<>();
        assertTrue("空基线里任何槽位都缺席 ⇒ 有变化（与首帧同判）",
                HotbarRenderer.contentDiffers(empty, 0, false));
    }
}
