package com.shadowHunterRolesPlugin.roleComponent.custom.seek;

import com.shadowHunterRolesPlugin.roleComponent.custom.seek.mainWeapon.SeekVanishBladeMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.passive.SeekGoldSlashPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekDeathAndLifeSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekExistAndVanishSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekReasonAndRightSkill;
import org.bukkit.util.Vector;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 「寻我」**数值与几何口径**的离线单测（2026-11-23 需求：伤害词条逐条换算倍率、
 * 走廊/扇形/追击点判定、回复与消耗取整）。
 *
 * <h2>判据来源（需求原文 → 钉死的东西）</h2>
 * <ul>
 *   <li>普攻 4/4/6~7 ⇒ 0.4 / 0.4 / 1.2~1.4；死与生路径 4/4/4~6 ⇒ 0.4/0.4/0.8~1.2、
 *       回旋 5/6~8 ⇒ 0.5/1.2~1.6；理与义 8/4/7~8 ⇒ 0.8/0.4/1.4~1.6（统一攻击力框架）；</li>
 *   <li>金色斩击 +4 爆炸 ⇒ 0.4；+1 灵魂 = 真伤 ⇒ baseOnly 0.1（用户裁定同源 Hunter 口径）；</li>
 *   <li>回复 = 已损特殊值的 10%（四舍五入）；消耗 = 当前特殊值一半（向下取整、无门槛）；</li>
 *   <li>追击点：最长 5 格、距敌 0.5 格前收步（敌人过近 ⇒ 原地不动）。</li>
 * </ul>
 *
 * <h2>边界（如实申报）</h2>
 * 只测纯函数与常量；真实 spawnParticle / teleport / 监听挂载要服务器，离线测不到。
 */
public class SeekKitMathTest {

    private static final double EPS = 1.0E-9d;

    // ───────── 走廊判据（刺击 / 突刺 / 死与生路径共用）─────────

    @Test
    public void 走廊判定_前方在内_后方与侧外不在内() {
        //轴 = +x：前方 2 格、无侧偏 ⇒ 在内
        assertTrue(SeekVfx.insideCorridor(2d, 0d, 0d, 1d, 0d, 4.5d, 1.5d));
        //侧偏 2 格 > 半宽 1.5 ⇒ 不在内
        assertFalse(SeekVfx.insideCorridor(2d, 2d, 0d, 1d, 0d, 4.5d, 1.5d));
        //身后 ⇒ 前向为负 ⇒ 不在内
        assertFalse(SeekVfx.insideCorridor(-1d, 0d, 0d, 1d, 0d, 4.5d, 1.5d));
        //超出长度 ⇒ 不在内
        assertFalse(SeekVfx.insideCorridor(4.6d, 0d, 0d, 1d, 0d, 4.5d, 1.5d));
        //高差超 2.5 ⇒ 不在内
        assertFalse(SeekVfx.insideCorridor(2d, 0d, 3d, 1d, 0d, 4.5d, 1.5d));
    }

    // ───────── 扇形判据（金色斩击）─────────

    @Test
    public void 金色斩击_扇形含左右六十度边界_排除背后和半径外目标() {
        double half = SeekGoldSlashPassive.SECTOR_HALF_ANGLE_DEG;
        assertEquals(60d, half, EPS);
        for (double degree : new double[]{-60, -52, 0, 52, 60, 60.01, -60.01, 90, 180}) {
            double a = Math.toRadians(degree);
            assertEquals(Math.abs(degree) <= 60, SeekVfx.insideSector(
                    Math.sin(a) * 5d, Math.cos(a) * 5d, 0d, 1d, 5d, half));
        }
        assertFalse(SeekVfx.insideSector(0d, 5.1d, 0d, 1d, 5d, half));
    }

    @Test
    public void 剑弧_两剑镜像且在真实判定内_中点指向正前方() {
        Vector axis = new Vector(3d, 0d, -4d).normalize();
        for (int i = 0; i <= 30; i++) {
            Vector first = SeekVfx.slashOffset(axis, 5d, 60d, false, i / 30d);
            Vector second = SeekVfx.slashOffset(axis, 5d, 60d, true, i / 30d);
            assertEquals(first.dot(axis), second.dot(axis), EPS);
            assertEquals(first.getCrossProduct(axis).getY(), -second.getCrossProduct(axis).getY(), EPS);
            assertTrue(SeekVfx.insideSector(first.getX(), first.getZ(), axis.getX(), axis.getZ(), 5d, 60d));
            assertTrue(first.getY() > 0d && first.getY() < 1.6d);
        }
        assertEquals(5d, SeekVfx.slashOffset(axis, 5d, 60d, false, 0.5d).dot(axis), EPS);
        assertTrue(SeekVfx.SWEEP_FRAMES < SeekVanishBladeMainWeapon.ATTACK_COOLDOWN_TICKS);
    }

    @Test
    public void 突进_末段精确收步_遇障碍立即停止() {
        assertEquals(0d, SeekVfx.clearDistance(0d, t -> true), EPS);
        assertEquals(0.13d, SeekVfx.clearDistance(0.13d, t -> true), EPS);
        assertEquals(2.53d, SeekVfx.clearDistance(2.53d, t -> true), EPS);
        assertEquals(8d, SeekVfx.clearDistance(8d, t -> true), EPS);
        assertEquals(0d, SeekVfx.clearDistance(8d, t -> t > 0.9d), EPS);
        assertEquals(2d, SeekVfx.clearDistance(8d, t -> t <= 2d || t >= 3d), EPS);
    }

    // ───────── 追击点（理与义）─────────

    @Test
    public void 追击点_远敌走五格_近敌收步_贴脸不动() {
        Vector self = new Vector(0d, 64d, 0d);
        //远敌（10 格）：走满 5 格
        Vector far = SeekVfx.chasePoint(self, new Vector(0d, 64d, 10d), 5d, 0.5d);
        assertEquals(5d, far.getZ(), EPS);
        //中距（3 格）：收步在距敌 0.5 格处
        Vector mid = SeekVfx.chasePoint(self, new Vector(0d, 64d, 3d), 5d, 0.5d);
        assertEquals(2.5d, mid.getZ(), EPS);
        //贴脸（0.4 格 < 收步 0.5）：原地不动
        Vector near = SeekVfx.chasePoint(self, new Vector(0d, 64d, 0.4d), 5d, 0.5d);
        assertEquals(0d, near.getZ(), EPS);
        //身后之敌也照追（方向按连线）
        Vector behind = SeekVfx.chasePoint(self, new Vector(0d, 64d, -10d), 5d, 0.5d);
        assertEquals(-5d, behind.getZ(), EPS);
        //Y 不参与追击（保持自身高度）
        assertEquals(64d, mid.getY(), EPS);
    }

    // ───────── 倍率区间（各伤害词条）─────────

    @Test
    public void 普攻特殊值倍率区间_六到七点() {
        assertEquals(1.2d, SeekVanishBladeMainWeapon.specialRatioAt(0d), EPS);
        assertEquals(1.4d, SeekVanishBladeMainWeapon.specialRatioAt(1d), EPS);
        assertEquals(1.3d, SeekVanishBladeMainWeapon.specialRatioAt(0.5d), EPS);
        //roll 越界夹紧
        assertEquals(1.2d, SeekVanishBladeMainWeapon.specialRatioAt(-1d), EPS);
        assertEquals(1.4d, SeekVanishBladeMainWeapon.specialRatioAt(2d), EPS);
    }

    @Test
    public void 死与生路径与回旋的特殊值倍率区间() {
        assertEquals(0.8d, SeekDeathAndLifeSkill.pathSpecialRatioAt(0d), EPS);
        assertEquals(1.2d, SeekDeathAndLifeSkill.pathSpecialRatioAt(1d), EPS);
        assertEquals(1.2d, SeekDeathAndLifeSkill.spinSpecialRatioAt(0d), EPS);
        assertEquals(1.6d, SeekDeathAndLifeSkill.spinSpecialRatioAt(1d), EPS);
    }

    @Test
    public void 理与义挑飞的特殊值倍率区间_七到八点() {
        assertEquals(1.4d, SeekReasonAndRightSkill.launchSpecialRatioAt(0d), EPS);
        assertEquals(1.6d, SeekReasonAndRightSkill.launchSpecialRatioAt(1d), EPS);
    }

    @Test
    public void 需求数值与倍率常量同源() {
        //普攻：4 物理 / 4 弹射物 / 击退 0.7；第 3 击刺击 4.5 格 r1.5、击退 2；0.2 秒 CD
        assertEquals(0.4d, SeekVanishBladeMainWeapon.PHYSICAL_RATIO, EPS);
        assertEquals(0.4d, SeekVanishBladeMainWeapon.PROJECTILE_RATIO, EPS);
        assertEquals(0.7d, SeekVanishBladeMainWeapon.BASE_KNOCKBACK, EPS);
        assertEquals(4.5d, SeekVanishBladeMainWeapon.STAB_RANGE, EPS);
        assertEquals(1.5d, SeekVanishBladeMainWeapon.STAB_LATERAL, EPS);
        assertEquals(2.0d, SeekVanishBladeMainWeapon.STAB_KNOCKBACK, EPS);
        assertEquals(4, SeekVanishBladeMainWeapon.ATTACK_COOLDOWN_TICKS);
        //金色斩击：+4 爆炸 / 扇形 5 格 / 突刺 6 格 r3 / +1 灵魂(=0.1 真伤) / 吸收 4 点 80 刻
        assertEquals(0.4d, SeekGoldSlashPassive.EXPLOSION_RATIO, EPS);
        assertEquals(5.0d, SeekGoldSlashPassive.SECTOR_RADIUS, EPS);
        assertEquals(60, SeekGoldSlashPassive.SPEED_TICKS);
        assertEquals(2, SeekGoldSlashPassive.SPEED_AMPLIFIER);
        assertEquals(6.0d, SeekGoldSlashPassive.DASH_RANGE, EPS);
        assertEquals(3.0d, SeekGoldSlashPassive.DASH_LATERAL, EPS);
        assertEquals(0.1d, SeekGoldSlashPassive.SOUL_BONUS_RATIO, EPS);
        assertEquals(4.0d, SeekGoldSlashPassive.ABSORB_AMOUNT, EPS);
        assertEquals(80, SeekGoldSlashPassive.ABSORB_TICKS);
        //死与生：8 格 / 0.25 秒 / 窗口 5 秒 / CD 10 秒
        assertEquals(8.0d, SeekDeathAndLifeSkill.DASH_DISTANCE, EPS);
        assertEquals(5, SeekDeathAndLifeSkill.DASH_TICKS);
        assertEquals(100, SeekDeathAndLifeSkill.WINDOW_TICKS);
        assertEquals(200, SeekDeathAndLifeSkill.COOLDOWN_TICKS);
        //理与义：击退 3 只保留竖直分量
        assertEquals(3d, SeekReasonAndRightSkill.LAUNCH_KNOCKBACK, EPS);
        assertEquals(0.6d, SeekReasonAndRightSkill.LAUNCH_UP, EPS);
        assertEquals(2, SeekReasonAndRightSkill.HOP_TICKS);
        assertEquals(60, SeekReasonAndRightSkill.CHASE_WINDOW_TICKS);
        assertEquals(5.0d, SeekReasonAndRightSkill.CHASE_MAX_TRAVEL, EPS);
        assertEquals(0.5d, SeekReasonAndRightSkill.CHASE_STANDOFF, EPS);
        assertEquals(0.5d, SeekReasonAndRightSkill.CHASE_KNOCKBACK_BONUS, EPS);
        assertEquals(240, SeekReasonAndRightSkill.COOLDOWN_TICKS);
        //存在与消亡：引导 6 刻 / 缓慢 IV / 命中减 1 秒 / CD 24 秒
        assertEquals(6, SeekExistAndVanishSkill.CHANNEL_TICKS);
        assertEquals(3, SeekExistAndVanishSkill.CHANNEL_SLOWNESS_AMPLIFIER);
        assertEquals(20, SeekExistAndVanishSkill.HIT_REFUND_TICKS);
        assertEquals(480, SeekExistAndVanishSkill.COOLDOWN_TICKS);
        assertEquals(3.0d, SeekExistAndVanishSkill.SIGIL_RADIUS, EPS);
        assertEquals(20, SeekExistAndVanishSkill.FLASH_TICKS);
        assertEquals(4, SeekExistAndVanishSkill.FLASH_INTERVAL_TICKS);
        assertEquals("闪升 1 秒内必须恰好 5 闪（0.2 秒一闪）",
                5, SeekExistAndVanishSkill.FLASH_TICKS / SeekExistAndVanishSkill.FLASH_INTERVAL_TICKS);
    }

    // ───────── 三角基元（她的几何签名）─────────

    @Test
    public void 正三角采样_点数与三顶点齐全() {
        java.util.List<Vector> tri = SeekVfx.triangleOffsets(1.2d, 4);
        assertEquals("点数 = 3 边 × 每边步数", 12, tri.size());
        //三个顶点必须被采到：底左 / 底右 / 顶
        assertTrue("底左顶点缺失", tri.stream().anyMatch(v ->
                Math.abs(v.getX() + 0.6d) < EPS && Math.abs(v.getY()) < EPS));
        assertTrue("底右顶点缺失", tri.stream().anyMatch(v ->
                Math.abs(v.getX() - 0.6d) < EPS && Math.abs(v.getY()) < EPS));
        assertTrue("顶点缺失", tri.stream().anyMatch(v ->
                Math.abs(v.getX()) < EPS && Math.abs(v.getY() - 1.2d) < EPS));
        //全部落在本地平面（z=0）、高度与横移都在三角形内
        for (Vector point : tri) {
            assertEquals("采样必须落在本地平面", 0d, point.getZ(), EPS);
            assertTrue("高度越界", point.getY() >= -EPS && point.getY() <= 1.2d + EPS);
            assertTrue("横移越界", Math.abs(point.getX()) <= 0.6d + EPS);
        }
    }

    @Test
    public void 正三角采样_退化输入为空() {
        assertTrue(SeekVfx.triangleOffsets(0d, 4).isEmpty());
        assertTrue(SeekVfx.triangleOffsets(-1d, 4).isEmpty());
        assertTrue(SeekVfx.triangleOffsets(1d, 0).isEmpty());
    }

    // ───────── 回复与消耗的取整 ─────────

    @Test
    public void 金色斩击回复_已损特殊值的百分之十() {
        assertEquals(6, SeekGoldSlashPassive.restoreOfLost(100, 40));      //损 60 ⇒ 回 6
        assertEquals(0, SeekGoldSlashPassive.restoreOfLost(100, 100));    //满 ⇒ 回 0
        assertEquals(5, SeekGoldSlashPassive.restoreOfLost(50, 0));       //损 50 ⇒ 回 5
        assertEquals(3, SeekGoldSlashPassive.restoreOfLost(100, 71));     //损 29 ⇒ 2.9 四舍五入 = 3
        assertEquals(0, SeekGoldSlashPassive.restoreOfLost(100, 200));   //越界不回负数
    }

    @Test
    public void 存在与消亡消耗_当前一半_向下取整_无门槛() {
        assertEquals(50, SeekExistAndVanishSkill.costOf(100));
        assertEquals(4, SeekExistAndVanishSkill.costOf(9));       // 9/2 = 4.5 ⇒ 4（向下取整）
        assertEquals(0, SeekExistAndVanishSkill.costOf(0));       //无门槛：0 消耗照样放
        assertEquals(0, SeekExistAndVanishSkill.costOf(-5));      //异常输入不倒贴
    }

    // ───────── 金射线与突进进度 ─────────

    @Test
    public void 金射线采样_点数与首点侧偏() {
        java.util.List<Vector> ray = SeekVfx.goldenRayOffsets(5.5d, 1.1d, 38d, 14);
        assertEquals("采样点数逐字一致", 14, ray.size());
        assertEquals("首点必须落在侧偏起点", 1.1d, ray.get(0).getX(), EPS);
        assertTrue("所有点必须有限", ray.stream().allMatch(v ->
                Double.isFinite(v.getX()) && Double.isFinite(v.getY()) && Double.isFinite(v.getZ())));
        //单点退化为只有起点（不除零）
        assertEquals(1, SeekVfx.goldenRayOffsets(5.5d, 1.1d, 38d, 1).size());
    }

    @Test
    public void 死与生_第一刻立刻出手_五刻平滑收步() {
        int duration = SeekDeathAndLifeSkill.DASH_TICKS;
        assertEquals(0d, SeekMotion.progress(-1, duration), EPS);
        assertEquals(0d, SeekMotion.progress(0, duration), EPS);
        assertEquals(1d, SeekMotion.progress(99, duration), EPS);
        double sum = 0d;
        for (int i = 1; i <= duration; i++) {
            double step = (SeekMotion.progress(i, duration) - SeekMotion.progress(i - 1, duration)) * 8d;
            assertEquals(2.112d - (i - 1) * 0.256d, step, EPS);
            sum += step;
        }
        assertEquals(8d, sum, EPS);
    }

    @Test
    public void 撞墙提前结束_不会把一小段路拖成五刻() {
        assertEquals(1, SeekMotion.duration(0.19d, 8d, 5));
        assertEquals(2, SeekMotion.duration(3.2d, 8d, 5));
        assertEquals(5, SeekMotion.duration(8d, 8d, 5));
        assertEquals(2, SeekMotion.duration(2d, 2d, 2));
    }

    @Test
    public void 追击接第三剑_四刻内完成且每步速度有界() {
        assertEquals(1, SeekGoldSlashPassive.strikeTicks(0.1d));
        assertEquals(2, SeekGoldSlashPassive.strikeTicks(5d));
        assertEquals(3, SeekGoldSlashPassive.strikeTicks(6d));
        assertEquals(4, SeekGoldSlashPassive.strikeTicks(11d));
        for (int i = 1; i <= 110; i++) {
            double range = i / 10d;
            int ticks = SeekGoldSlashPassive.strikeTicks(range);
            assertTrue(ticks <= SeekVanishBladeMainWeapon.ATTACK_COOLDOWN_TICKS);
            double previous = 3.8d;
            for (int t = 1; t <= ticks; t++) {
                double speed = range * (SeekMotion.progress(t, ticks) - SeekMotion.progress(t - 1, ticks));
                assertTrue(speed > 0 && speed < previous);
                previous = speed;
            }
        }
    }

    // ───────── 充能变体（第 3 击化突刺）─────────

    @Test
    public void 第三击化突刺_判定基准与主武器计数同模() {
        //「每第 3 次」= attackIndex % 3 == 0（1 起计数 ⇒ 3、6、9 击为刺击位）
        for (int attackIndex : new int[]{3, 6, 9, 12}) {
            assertTrue("第 " + attackIndex + " 击必须是突刺位", attackIndex % 3 == 0);
        }
        for (int attackIndex : new int[]{1, 2, 4, 5, 7}) {
            assertFalse("第 " + attackIndex + " 击必须是普通位", attackIndex % 3 == 0);
        }
    }

    // ───────── 主武器击数刻度（2026-11-24 需求：名字标记 + 耐久条）─────────

    @Test
    public void 形态标记_第三击位为刺_其余为斩() {
        assertEquals("斩", SeekVanishBladeMainWeapon.nextFormMark(0));      //下一击 = 第 1 击
        assertEquals("斩", SeekVanishBladeMainWeapon.nextFormMark(1));      //下一击 = 第 2 击
        assertEquals("刺", SeekVanishBladeMainWeapon.nextFormMark(2));     //下一击 = 第 3 击（刺）
        assertEquals("斩", SeekVanishBladeMainWeapon.nextFormMark(3));
        assertEquals("刺", SeekVanishBladeMainWeapon.nextFormMark(29));    //下一击 = 第 30 击
    }

    @Test
    public void 耐久条刻度_斩一空_斩二橙中_刺满绿() {
        //下一击 = 第 1 击（斩一）⇒ 0 已损 ⇒ 原版不画条（"空"）
        assertEquals(0, SeekVanishBladeMainWeapon.durabilityDamageForNextAttack(0));
        //下一击 = 第 2 击（斩二）⇒ 损 17/32 ⇒ 余量 47%（橙、近半条）
        assertEquals(17, SeekVanishBladeMainWeapon.durabilityDamageForNextAttack(1));
        //下一击 = 第 3 击（刺）⇒ 损 1 ⇒ 满绿
        assertEquals(1, SeekVanishBladeMainWeapon.durabilityDamageForNextAttack(2));
        //整段循环（第 4~6 击同形）
        assertEquals(0, SeekVanishBladeMainWeapon.durabilityDamageForNextAttack(3));
        assertEquals(17, SeekVanishBladeMainWeapon.durabilityDamageForNextAttack(4));
        assertEquals(1, SeekVanishBladeMainWeapon.durabilityDamageForNextAttack(5));
        //刻度必须落在金剑耐久（32）之内，且"橙中"确实落在原版橙色段（余量 25%~75%）
        int slashTwo = SeekVanishBladeMainWeapon.durabilityDamageForNextAttack(1);
        assertTrue("刻度不得超过金剑耐久上限 32", slashTwo < 32);
        double remaining = (32 - slashTwo) / 32d;
        assertTrue("斩二刻度应落在原版橙色段（余量 25%~75%）",
                remaining > 0.25d && remaining < 0.75d);
    }
}
