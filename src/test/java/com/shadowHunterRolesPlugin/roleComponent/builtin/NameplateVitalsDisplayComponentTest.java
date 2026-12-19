package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** 校验名下血量与特殊值显示的文本格式、阵营颜色、血量取整夹取与高度偏移纯函数。 */
public class NameplateVitalsDisplayComponentTest {

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    /** 猎影人显示紫色 SAN，影都显示亮黄色 TE。 */
    @Test
    public void attributeLabelAndColorFollowFaction() {
        assertEquals("猎影人的特殊值叫 SAN", "SAN", NameplateVitalsDisplayComponent.attributeLabel(Faction.HUNTER));
        assertEquals("影都的特殊值叫 TE", "TE", NameplateVitalsDisplayComponent.attributeLabel(Faction.SHADOW));
        assertEquals("未知阵营按 TE", "TE", NameplateVitalsDisplayComponent.attributeLabel(Faction.UNKNOWN));
        assertEquals("未知阵营按影都色", "TE",
                NameplateVitalsDisplayComponent.attributeLabel(null));

        assertEquals("猎影人 SAN = 紫色",
                NameplateVitalsDisplayComponent.HUNTER_ATTRIBUTE_COLOR,
                NameplateVitalsDisplayComponent.attributeColor(Faction.HUNTER));
        assertEquals("影都 TE = 亮黄色",
                NamedTextColor.YELLOW,
                NameplateVitalsDisplayComponent.attributeColor(Faction.SHADOW));
        assertNotEquals("两个阵营不能同色",
                NameplateVitalsDisplayComponent.attributeColor(Faction.HUNTER),
                NameplateVitalsDisplayComponent.attributeColor(Faction.SHADOW));
    }

    /** 文本格式由血量段与特殊值段拼接而成。 */
    @Test
    public void textShowsHealthAndFactionAttribute() {
        String hunter = plain(NameplateVitalsDisplayComponent.nameplateText(
                Faction.HUNTER, 24.0d, 40, 72, 100));
        assertTrue("缺血量段：" + hunter, hunter.contains("❤ 24/40"));
        assertTrue("猎影人缺 SAN 段：" + hunter, hunter.contains("SAN 72/100"));
        assertFalse("猎影人不应出现 TE：" + hunter, hunter.contains("TE "));

        String shadow = plain(NameplateVitalsDisplayComponent.nameplateText(
                Faction.SHADOW, 24.0d, 40, 72, 100));
        assertTrue("缺血量段：" + shadow, shadow.contains("❤ 24/40"));
        assertTrue("影都缺 TE 段：" + shadow, shadow.contains("TE 72/100"));
        assertFalse("影都不应出现 SAN：" + shadow, shadow.contains("SAN "));

        String unknown = plain(NameplateVitalsDisplayComponent.nameplateText(
                Faction.UNKNOWN, 10.0d, 20, 5, 100));
        assertTrue("未知阵营按 TE 显示：" + unknown, unknown.contains("TE 5/100"));
    }

    /** 血量向上取整并夹取在 0 到上限之间，非法上限兜底为 20。 */
    @Test
    public void healthIsRoundedUpAndClamped() {
        assertTrue("0.5 血向上取整为 1", plain(NameplateVitalsDisplayComponent.nameplateText(
                Faction.HUNTER, 0.5d, 40, 10, 100)).contains("❤ 1/40"));
        assertTrue("超上限夹到上限", plain(NameplateVitalsDisplayComponent.nameplateText(
                Faction.HUNTER, 41.9d, 40, 10, 100)).contains("❤ 40/40"));
        assertTrue("负数血夹到 0", plain(NameplateVitalsDisplayComponent.nameplateText(
                Faction.HUNTER, -5d, 40, 10, 100)).contains("❤ 0/40"));
        assertTrue("上限非法时兜底 20", plain(NameplateVitalsDisplayComponent.nameplateText(
                Faction.SHADOW, 10d, 0, 10, 100)).contains("❤ 10/20"));
    }

    /** 特殊值上限不大于 0 时仅显示血量段。 */
    @Test
    public void missingSanteHidesAttributeSegment() {
        String text = plain(NameplateVitalsDisplayComponent.nameplateText(
                Faction.HUNTER, 18d, 40, 0, 0));
        assertTrue("血量段仍要显示：" + text, text.contains("❤ 18/40"));
        assertFalse("没有特殊值就不显示 SAN/TE：" + text, text.contains("SAN"));
        assertFalse("没有特殊值就不显示 SAN/TE：" + text, text.contains("TE"));
    }

    /** 显示高度在玩家身高基础上额外抬高 0.5 格。 */
    @Test
    public void displayHeightSitsAboveHead() {
        assertEquals("站立 1.8 高 ⇒ 2.3（头顶之上 0.5 格）", 2.3d,
                NameplateVitalsDisplayComponent.displayY(1.8d), 1e-9);
        assertEquals(1.5d + NameplateVitalsDisplayComponent.NAME_GAP,
                NameplateVitalsDisplayComponent.displayY(1.5d), 1e-9);
        assertEquals("需求口径：头顶之上 0.5 格", 0.5d,
                NameplateVitalsDisplayComponent.NAME_GAP, 1e-9);
        assertTrue("可见范围倍率必须为正", NameplateVitalsDisplayComponent.VIEW_RANGE > 0f);
    }
}
