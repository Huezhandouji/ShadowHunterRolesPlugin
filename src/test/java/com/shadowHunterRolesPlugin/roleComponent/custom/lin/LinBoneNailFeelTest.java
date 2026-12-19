package com.shadowHunterRolesPlugin.roleComponent.custom.lin;

import com.shadowHunterRolesPlugin.roleComponent.custom.lin.skill.LinBoneNailSkill;
import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** 校验「林」透骨钉的后坐力俯仰角夹取与随朝向计算的枪口位置纯函数。 */
public class LinBoneNailFeelTest {

    // ===== 后坐力俯仰角夹取 =====

    /** 合法俯仰角区间内原样返回。 */
    @Test
    public void clampPitchKeepsNormalValues() {
        assertEquals(0f, LinBoneNailSkill.clampPitch(0f), 1.0E-6f);
        assertEquals(45f, LinBoneNailSkill.clampPitch(45f), 1.0E-6f);
        assertEquals(-45f, LinBoneNailSkill.clampPitch(-45f), 1.0E-6f);
        assertEquals(-90f, LinBoneNailSkill.clampPitch(-90f), 1.0E-6f);
        assertEquals(90f, LinBoneNailSkill.clampPitch(90f), 1.0E-6f);
    }

    /** 越界俯仰角夹取在 {@code [-90, 90]} 范围内。 */
    @Test
    public void clampPitchClampsBeyondLimits() {
        assertEquals(-90f, LinBoneNailSkill.clampPitch(-95f), 1.0E-6f);
        assertEquals(-90f, LinBoneNailSkill.clampPitch(-200f), 1.0E-6f);
        assertEquals(90f, LinBoneNailSkill.clampPitch(95f), 1.0E-6f);
        assertEquals(90f, LinBoneNailSkill.clampPitch(1000f), 1.0E-6f);
    }

    // ===== 枪口位置 =====

    /** 枪口位于眼睛前方固定距离且略低于眼睛。 */
    @Test
    public void muzzleSitsAheadOfEyeAndSlightlyLower() {
        Location eye = new Location(null, 10d, 64d, 10d, 0f, 0f);
        Vector facing = new Vector(0d, 0d, -1d);

        Location muzzle = LinVfx.muzzleLocation(eye, facing);
        assertNotNull(muzzle);
        assertTrue("枪口应在朝向前方（-Z），实际 z=" + muzzle.getZ(), muzzle.getZ() < eye.getZ());
        assertTrue("枪口应略低于眼睛，实际 y=" + muzzle.getY(), muzzle.getY() < eye.getY());
        assertEquals(eye.getX(), muzzle.getX(), 1.0E-6d);
    }

    /** 切换朝向到正 X 轴时枪口同步转到正 X 方向。 */
    @Test
    public void muzzleFollowsFacingDirection() {
        Location eye = new Location(null, 0d, 64d, 0d, 0f, 0f);
        Vector facing = new Vector(1d, 0d, 0d);

        Location muzzle = LinVfx.muzzleLocation(eye, facing);
        assertNotNull(muzzle);
        assertTrue("枪口应在朝向前方（+X），实际 x=" + muzzle.getX(), muzzle.getX() > eye.getX());
        assertEquals(eye.getZ(), muzzle.getZ(), 1.0E-6d);
    }

    /** 大俯仰角瞄准时枪口水平朝向保持稳定且不被拉向脚底。 */
    @Test
    public void muzzleUsesHorizontalFacingOnly() {
        Location eye = new Location(null, 0d, 64d, 0d, 0f, 0f);
        Vector steepDown = new Vector(0d, -1d, -0.001d);

        Location muzzle = LinVfx.muzzleLocation(eye, steepDown);
        assertNotNull(muzzle);
        assertTrue("低头时枪口仍应落在水平前方，实际 z=" + muzzle.getZ(), muzzle.getZ() < eye.getZ());
        assertTrue("枪口不应被俯仰带下去太多，实际 y=" + muzzle.getY(), muzzle.getY() > eye.getY() - 1.0d);
    }

    /** 朝向为 {@code null} 时安全退回世界负 Z 方向。 */
    @Test
    public void muzzleHandlesNullFacing() {
        Location eye = new Location(null, 0d, 64d, 0d, 0f, 0f);
        Location muzzle = LinVfx.muzzleLocation(eye, null);
        assertNotNull(muzzle);
        assertTrue("null 朝向应退回 -Z，实际 z=" + muzzle.getZ(), muzzle.getZ() < eye.getZ());
    }

    /** 眼睛位置为 {@code null} 时返回 {@code null} 且不抛异常。 */
    @Test
    public void muzzleHandlesNullEye() {
        assertEquals(null, LinVfx.muzzleLocation(null, new Vector(0d, 0d, -1d)));
    }
}
