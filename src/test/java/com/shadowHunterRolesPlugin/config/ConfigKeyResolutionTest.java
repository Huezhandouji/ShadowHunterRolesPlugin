package com.shadowHunterRolesPlugin.config;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/** 校验 {@code ConfigKey.resolve(Object)} 的安全解析、默认值回落与数值夹取边界。 */
public class ConfigKeyResolutionTest {

    private static ConfigKey<Integer> levelKey() {
        return ConfigKey.integer("command-permission-level", 3, 0, 4, "命令权限等级");
    }

    /** 正常值原样透传，不回落也不夹取。 */
    @Test
    public void valueInsideRangePassesThrough() {
        ConfigKey.Resolution<Integer> r = levelKey().resolve(2);
        assertEquals(Integer.valueOf(2), r.getValue());
        assertFalse("范围内不得标成回落", r.isDefaultValueUsed());
        assertFalse("范围内不得标成夹取", r.isClamped());
        assertSame("raw 必须是读盘原值本身", Integer.valueOf(2), r.getRaw());
    }

    /** 越界数值夹取到边界且不标记为回落。 */
    @Test
    public void outOfRangeIsClampedNotFallenBack() {
        ConfigKey.Resolution<Integer> high = levelKey().resolve(9);
        assertEquals(Integer.valueOf(4), high.getValue());
        assertTrue(high.isClamped());
        assertFalse(high.isDefaultValueUsed());
        ConfigKey.Resolution<Integer> low = levelKey().resolve(-5);
        assertEquals(Integer.valueOf(0), low.getValue());
        assertTrue(low.isClamped());
        assertFalse(low.isDefaultValueUsed());
    }

    /** 类型不符、缺失或不可解析时回落默认值且不抛异常。 */
    @Test
    public void badOrMissingValuesFallBackToDefault() {
        for (Object raw : new Object[]{null, "3", "abc", Boolean.TRUE, java.util.List.of(1), 3.5d}) {
            ConfigKey.Resolution<Integer> r = levelKey().resolve(raw);
            if (raw instanceof Number) {
                continue;
            }
            assertEquals("raw=" + raw + " 必须回落默认值", Integer.valueOf(3), r.getValue());
            assertTrue("raw=" + raw + " 必须标成回落", r.isDefaultValueUsed());
            assertFalse("回落不是夹取", r.isClamped());
        }
        assertEquals("带引号的数字不算整数（与既有 getInt 语义不同，属冻结口径）",
                Integer.valueOf(3), levelKey().resolve("3").getValue());
    }

    /** 浮点数走 {@code Number} 分支截断后夹取。 */
    @Test
    public void nonIntegralNumberIsTruncatedThenClamped() {
        ConfigKey.Resolution<Integer> r = levelKey().resolve(3.5d);
        assertEquals(Integer.valueOf(3), r.getValue());
        assertTrue("3.5 → 3 后仍在范围内 ⇒ 夹取标志应为 false（intValue 截断发生在夹取之前）",
                !r.isClamped());
    }

    /** 文本键透传字符串，其余类型回落默认值。 */
    @Test
    public void textKeyPassesStringsAndFallsBackOtherwise() {
        ConfigKey<String> key = ConfigKey.text("mode", "auto", "模式");
        assertEquals("manual", key.resolve("manual").getValue());
        assertFalse(key.resolve("manual").isDefaultValueUsed());
        assertEquals("auto", key.resolve(7).getValue());
        assertTrue(key.resolve(7).isDefaultValueUsed());
        assertEquals("auto", key.resolve(null).getValue());
        assertTrue(key.resolve(null).isDefaultValueUsed());
    }

    /** 布尔键透传 {@code false} 在内的布尔值，其余类型回落默认值。 */
    @Test
    public void booleanKeyPassesBooleansAndFallsBackOtherwise() {
        ConfigKey<Boolean> key = ConfigKey.bool("feature", true, "开关");
        assertEquals(Boolean.FALSE, key.resolve(false).getValue());
        assertFalse("false 是合法值，不是缺失", key.resolve(false).isDefaultValueUsed());
        assertEquals(Boolean.TRUE, key.resolve("true").getValue());
        assertTrue("字符串不得当成布尔（与 YAML 口径一致）", key.resolve("true").isDefaultValueUsed());
        assertEquals(Boolean.TRUE, key.resolve(null).getValue());
        assertTrue(key.resolve(null).isDefaultValueUsed());
    }

    /** 路径为空、默认值越界或下界大于上界时在构造期抛出异常。 */
    @Test
    public void declarationTimeValidationIsFailFast() {
        assertThrows(IllegalArgumentException.class, () -> ConfigKey.integer("", 1, 0, 4, "d"));
        assertThrows(IllegalArgumentException.class, () -> ConfigKey.integer("k", 9, 0, 4, "d"));
        assertThrows(IllegalArgumentException.class, () -> ConfigKey.integer("k", 1, 5, 4, "d"));
        assertThrows(IllegalArgumentException.class, () -> ConfigKey.text("k", null, "d"));
        assertThrows(IllegalArgumentException.class, () -> ConfigKey.bool(" ", true, "d"));
    }
}
