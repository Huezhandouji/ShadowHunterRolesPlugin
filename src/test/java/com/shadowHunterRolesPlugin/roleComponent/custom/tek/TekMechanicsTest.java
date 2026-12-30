package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import com.shadowHunterRolesPlugin.platform.KeyFactory;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * 「特克 · 逆命天理」的离线闸门（2026-10-31 新增）。
 *
 * <h2>为什么只钉这一个数</h2>
 * 主武器「逆命天理」的蓄力突进是"玩家看得见、服务端不报错"的数值：改短了没人抛异常，
 * 只会"手感不对 / 冲不到脸上"。需求 2026-10-31 明确把它从 6 格加长到 10 格，
 * 因此这里把 {@link TekTridentMainWeapon#DASH_DISTANCE} 钉成常量断言 ——
 * 以后谁再改这个数，测试会先亮红灯，而不是等进游戏才发现。
 *
 * <h2>★ 离线测试必须先装 KeyFactory 桩</h2>
 * {@link TekTridentMainWeapon} 的 {@code static final NamespacedKey} 走
 * {@code KeyFactory.Registry.of(...)}；没人 install 时抛 {@code IllegalStateException}，
 * 而 JVM 会缓存类初始化失败 ⇒ 之后碰它的代码全变 {@code NoClassDefFoundError}（症状极隐蔽）。
 */
public class TekMechanicsTest {

    /** 离线测试基设：先装一个最小 {@code KeyFactory} 桩（幂等）。 */
    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    /** 需求（2026-10-31）：被动突进距离 6 格 → 10 格。 */
    @Test
    public void dashDistanceIsTenBlocks() {
        assertEquals("特克被动突进距离必须是 10 格", 10.0d, TekTridentMainWeapon.DASH_DISTANCE, 1.0E-9d);
    }
}
