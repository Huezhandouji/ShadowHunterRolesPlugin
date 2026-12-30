package com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * 「殉道·审判爆裂」的**铁剑阵列**（{@link ItemDisplay} 展示实体，工程先例 =
 * {@code custom/resist/ResistSwordModel} 与 {@code custom/canglu/HeronFateSkill} 的巨剑）。
 *
 * <p>编排（2026-11-19 需求）：随机基角、均分圆周的若干把铁剑在中心四周生成，
 * <b>先沿各自放射线向外抬起</b>（蓄力），随后<b>加速回插中心</b>并在命中瞬间消失 ——
 * 剑的到达帧就是整套特效的"爆裂瞬间"。
 *
 * <p><b>姿态口径（照 HeronFateSkill 的已修教训分工）</b>：
 * <ul>
 *   <li><b>右旋管"剑尖指向"</b>：铁剑 FIXED 模型默认指向本地 +45°（右上方），
 *       右旋 {@code +135°}（绕本地 Z）⇒ 剑尖水平指向本地 −X；蓄力期少转 25°
 *       ⇒ 剑尖上抬 25°（"向外抬起"的威胁感），冲刺期随插值转平对准中心；</li>
 *   <li><b>左旋管"朝向哪边"</b>：绕世界 Y 旋转 {@code −基角}，把本地 −X 的剑尖
 *       精确对到"指向中心"的方向（生成点在 {@code (cos基角, sin基角)·半径} 上 ⇒
 *       指向中心 = {-(cos基角, sin基角)}）；</li>
 *   <li>生成点 {@code yaw/pitch 清零}：实体自身朝向不得参与姿态
 *       （先例 {@code MikomakoThrowComponent} 的申报——否则姿态二次旋转永远"不正"）。</li>
 * </ul>
 *
 * <p><b>生命周期</b>：本类是**世界实体**，不在框架资源表里 —— 组件每刻调 {@link #tick()}
 * 推进（rise → dash，内部以刻数自管），冲刺完成那一刻实体就地消失；调用方
 * {@code stop()} / 玩家离线死亡必须调 {@link #remove()}（幂等），漏删会永久残留。
 */
public final class LinMartyrSwords {

    /** FIXED 铁剑右旋到位（剑尖水平指本地 −X）所需的绕 Z 角度：默认 +45° + 135° ⇒ 180°。 */
    public static final double TIP_LEVEL_DEGREES = 135d;

    /** 蓄力期剑尖上抬的角度（插值随冲刺转平归零）。 */
    public static final double PITCH_LIFT_DEGREES = 25d;

    /** 抬升分量的垂直占比（外抬 1 格 ⇒ 同时上浮 0.55 格，"抬起"而不是"平移"）。 */
    public static final double LIFT_UP_RATIO = 0.55d;

    private final Location center;
    private final double[] angles;
    private final double liftBlocks;
    private final int riseTicks;
    private final int dashTicks;
    private final double scale;

    private final List<ItemDisplay> swords = new ArrayList<>();
    private final List<Location> bases = new ArrayList<>();
    private final List<Location> positions = new ArrayList<>();

    private int age;
    private boolean removed;

    private LinMartyrSwords(Location center, double[] angles, double liftBlocks,
                            int riseTicks, int dashTicks, double scale) {
        this.center = center.clone();
        this.angles = angles.clone();
        this.liftBlocks = Math.max(0d, liftBlocks);
        this.riseTicks = Math.max(1, riseTicks);
        this.dashTicks = Math.max(1, dashTicks);
        this.scale = Math.max(0.1d, scale);
    }

    /**
     * 在 {@code center} 四周按 {@code angles} 生成铁剑阵列。
     *
     * @param world      世界（{@code null} ⇒ 空模型，静默）
     * @param center     中心（胸口高度快照）
     * @param angles     每把剑的基角（弧度；**调用方只随机一次**——逐帧重随机会让剑疯狂抖动）
     * @param radius     生成半径（格）
     * @param liftBlocks 蓄力外抬距离（格）
     * @param riseTicks  外抬刻数
     * @param dashTicks  回插刻数
     * @param scale      剑体缩放
     */
    public static LinMartyrSwords spawn(World world, Location center, double[] angles,
                                         double radius, double liftBlocks,
                                         int riseTicks, int dashTicks, double scale) {
        double[] safe = angles == null ? new double[0] : angles;
        LinMartyrSwords model = new LinMartyrSwords(center, safe, liftBlocks, riseTicks, dashTicks, scale);
        if (world == null || center == null || safe.length == 0) {
            return model;
        }
        for (double angle : safe) {
            Location base = center.clone().add(Math.cos(angle) * radius, 0d, Math.sin(angle) * radius);
            base.setYaw(0f);
            base.setPitch(0f);
            ItemDisplay display = (ItemDisplay) world.spawnEntity(base, EntityType.ITEM_DISPLAY);
            display.setItemStack(new ItemStack(Material.IRON_SWORD));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setBillboard(Display.Billboard.FIXED);
            display.setGravity(false);
            display.setInvulnerable(true);
            display.setPersistent(false);
            display.setSilent(true);
            display.setInterpolationDuration(2);
            display.setInterpolationDelay(0);
            display.setTeleportDuration(1);
            display.setViewRange(2.0f);
            model.swords.add(display);
            model.bases.add(base);
        }
        model.applyAll(0d, 0d);
        return model;
    }

    /**
     * 推进一帧（外抬 → 回插；刻数内部自管）。
     *
     * @return 是否仍存活；{@code false} = 冲刺完成，剑已命中中心消失
     *         （{@link #positions()} 仍保留终点读数，恰好是中心）
     */
    public boolean tick() {
        if (removed) {
            return false;
        }
        age++;
        if (age <= riseTicks) {
            applyAll(riseProgress(age / (double) riseTicks), 0d);
            return true;
        }
        int frame = age - riseTicks;
        applyAll(1d, dashProgress(Math.min(1d, frame / (double) dashTicks)));
        if (frame >= dashTicks) {
            removeEntities();
            return false;
        }
        return true;
    }

    /** 是否已进入回插阶段（调用方在边沿处切换音效 / 画拖尾）。 */
    public boolean isDashing() {
        return !removed && age > riseTicks;
    }

    /** 各剑当前位置（拷贝语义由调用方自理 —— 本方法返回内部列表的逐元素克隆）。 */
    public List<Location> positions() {
        List<Location> snapshot = new ArrayList<>(positions.size());
        for (Location pos : positions) {
            snapshot.add(pos.clone());
        }
        return snapshot;
    }

    /** 立刻回收全部展示实体（幂等；位置读数保留，供最后一帧拖尾）。 */
    public void remove() {
        removeEntities();
    }

    /** 是否已回收。 */
    public boolean isRemoved() {
        return removed;
    }

    /** 剑数（诊断读口 / 单测用）。 */
    public int size() {
        return swords.size();
    }

    private void removeEntities() {
        for (ItemDisplay display : swords) {
            if (display != null && display.isValid()) {
                display.remove();
            }
        }
        swords.clear();
        removed = true;
    }

    /** 把全部剑摆到 (riseP, dashP) 对应的插值位姿。 */
    private void applyAll(double riseP, double dashP) {
        positions.clear();
        for (int i = 0; i < bases.size(); i++) {
            Location base = bases.get(i);
            Location pos = swordPos(base, center, liftBlocks, riseP, dashP);
            positions.add(pos);
            ItemDisplay display = swords.get(i);
            if (display == null || !display.isValid()) {
                continue;
            }
            display.teleport(pos);
            double angle = angles[i];
            double tipDegrees = TIP_LEVEL_DEGREES - swordPitchDegrees(dashP);
            Quaternionf right = new Quaternionf(
                    new AxisAngle4f((float) Math.toRadians(tipDegrees), 0f, 0f, 1f));
            Quaternionf left = new Quaternionf(
                    new AxisAngle4f((float) (-angle), 0f, 1f, 0f));
            display.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f), left, new Vector3f((float) scale), right));
        }
    }

    // ───────── 纯函数（离线可验）─────────

    /**
     * ★ **均分圆周的剑基角**（**纯函数** ⇒ 可离线穷举）。基角由调用方随机一次，
     * 本函数只负责"每把错开 2π/n"。
     */
    public static double[] swordAngles(int count, double baseAngleRad) {
        int n = Math.max(1, count);
        double[] result = new double[n];
        for (int i = 0; i < n; i++) {
            result[i] = baseAngleRad + (Math.PI * 2d / n) * i;
        }
        return result;
    }

    /**
     * ★ **外抬进度**（ease-out：先快后慢 ⇒ "抬起来"一瞬到位再蓄）。
     */
    public static double riseProgress(double t) {
        double c = Math.min(1d, Math.max(0d, t));
        return 1d - (1d - c) * (1d - c);
    }

    /**
     * ★ **回插进度**（ease-in t²：越插越快 ⇒ 力量感；t=1 恰好命中中心）。
     */
    public static double dashProgress(double t) {
        double c = Math.min(1d, Math.max(0d, t));
        return c * c;
    }

    /**
     * ★ **某帧某剑的位置**（**纯函数** ⇒ 可离线穷举）。
     *
     * <p>外抬 = 沿"中心→剑"的水平放射方向抬 {@code lift×riseP} 格、同时上浮
     * {@code lift×0.55×riseP} 格；回插 = 从抬升后的位置插值到中心
     * （{@code dashP=1} 时坐标**恰好等于中心**）。
     */
    public static Location swordPos(Location base, Location center, double liftBlocks,
                                    double riseP, double dashP) {
        double dx = base.getX() - center.getX();
        double dz = base.getZ() - center.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        double outwardX = len < 1.0E-9d ? 0d : dx / len;
        double outwardZ = len < 1.0E-9d ? 0d : dz / len;
        double lift = Math.max(0d, liftBlocks);
        double r = Math.min(1d, Math.max(0d, riseP));
        double d = Math.min(1d, Math.max(0d, dashP));

        double x = base.getX() + outwardX * lift * r;
        double z = base.getZ() + outwardZ * lift * r;
        double y = base.getY() + lift * LIFT_UP_RATIO * r;

        x = x + (center.getX() - x) * d;
        y = y + (center.getY() - y) * d;
        z = z + (center.getZ() - z) * d;
        return new Location(center.getWorld(), x, y, z);
    }

    /**
     * ★ **某帧剑尖上抬角**（蓄力期恒 25°，回插期随进度转平 ⇒ 冲刺末恰好对准中心）。
     */
    public static double swordPitchDegrees(double dashP) {
        return PITCH_LIFT_DEGREES * (1d - Math.min(1d, Math.max(0d, dashP)));
    }
}
