package com.shadowHunterRolesPlugin.roleComponent.custom.resist;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 二技能「命运的征服」的巨型铁剑三段挥砍展示动画，前两刀水平扫击并绕剑轴自转 90 度，第三刀竖直抡砸落地。
 * <p>所有旋转均合成到 {@code leftRotation} 以确保先摆平再转向的顺序确定，停用时须调用 {@link #remove()} 回收实体。
 */
public final class ResistSwordSwing {

    /** 绕 Z 轴旋转 -45 度将 45 度斜置铁剑摆平至水平面，剑尖指向局部 +X。 */
    public static final double BLADE_FLAT_DEGREES = -45d;

    private static final Quaternionf BLADE_FLAT = new Quaternionf(
            new AxisAngle4f((float) Math.toRadians(BLADE_FLAT_DEGREES), 0f, 0f, 1f));

    /** 前两刀绕剑身中轴自转 90 度使刃口朝向扫击方向，第三刀不施加该自转。 */
    public static final double BLADE_TWIST_DEGREES = 90d;

    private static final Quaternionf BLADE_TWIST = new Quaternionf(
            new AxisAngle4f((float) Math.toRadians(BLADE_TWIST_DEGREES), 1f, 0f, 0f));

    public static final int DURATION_TICKS = 5;

    public static final double SWING_RADIUS = 3.0d;

    public static final double SWING_ARC_DEGREES = 105d;

    public static final double SLAM_FROM_DEGREES = 85d;

    public static final double SLAM_TO_DEGREES = -88d;

    public static final double SLAM_RADIUS = 1.6d;

    private final ItemDisplay sword;
    private final World world;
    private final Location eye;
    private final Vector forward;
    private final Vector side;
    private final int stage;

    private int age;
    private boolean removed;

    private ResistSwordSwing(World world, ItemDisplay sword, Location eye,
                             Vector forward, Vector side, int stage) {
        this.world = world;
        this.sword = sword;
        this.eye = eye;
        this.forward = forward;
        this.side = side;
        this.stage = stage;
    }

    public static ResistSwordSwing spawn(World world, Location eye, Vector dir, int stage) {
        if (world == null || eye == null || dir == null) {
            return null;
        }
        Vector flat = new Vector(dir.getX(), 0d, dir.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            flat = new Vector(0d, 0d, 1d);
        }
        flat.normalize();
        Vector side = new Vector(-flat.getZ(), 0d, flat.getX());
        Location spawn = eye.clone();
        spawn.setYaw(0f);
        spawn.setPitch(0f);
        ItemDisplay display = (ItemDisplay) world.spawnEntity(spawn, EntityType.ITEM_DISPLAY);
        display.setItemStack(new ItemStack(Material.IRON_SWORD));
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        display.setBillboard(Display.Billboard.FIXED);
        display.setGravity(false);
        display.setInvulnerable(true);
        display.setPersistent(false);
        display.setSilent(true);
        display.setInterpolationDuration(1);
        display.setInterpolationDelay(0);
        display.setTeleportDuration(1);
        display.setViewRange(2.0f);
        ResistSwordSwing swing = new ResistSwordSwing(world, display, eye.clone(), flat, side, stage);
        swing.apply(0d);
        return swing;
    }

    public boolean tick() {
        if (removed) {
            return false;
        }
        age++;
        if (age > DURATION_TICKS) {
            remove();
            return false;
        }
        apply(age / (double) DURATION_TICKS);
        return true;
    }

    public void remove() {
        if (removed) {
            return;
        }
        removed = true;
        if (sword != null && sword.isValid()) {
            sword.remove();
        }
    }

    public boolean isRemoved() {
        return removed;
    }

    private void apply(double t) {
        if (sword == null || !sword.isValid()) {
            return;
        }
        if (stage >= 3) {
            applySlam(clamp01(t));
        } else {
            applySweep(clamp01(t));
        }
    }

    /** 推进第 1、2 刀的水平扫击姿态。 */
    private void applySweep(double t) {
        double angle = Math.toRadians(sweepAngleDegrees(stage, t));
        Vector bladeDir = forward.clone().multiply(Math.cos(angle))
                .add(side.clone().multiply(Math.sin(angle)));
        Location pos = eye.clone()
                .add(bladeDir.clone().multiply(SWING_RADIUS))
                .add(0d, -0.45d, 0d);       
        pos.setYaw(0f);
        pos.setPitch(0f);
        sword.teleport(pos);

        float rotY = (float) Math.atan2(-bladeDir.getZ(), bladeDir.getX());
        Quaternionf left = new Quaternionf(new AxisAngle4f(rotY, 0f, 1f, 0f))
                .mul(BLADE_TWIST, new Quaternionf())
                .mul(BLADE_FLAT, new Quaternionf());
        sword.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f), left, new Vector3f(6.0f), new Quaternionf()));
    }

    /** 推进第 3 刀的竖直抡砸姿态，支点前移并将剑尖砸入地面。 */
    private void applySlam(double t) {
        double pitch = Math.toRadians(slamPitchDegrees(t));
        Vector up = new Vector(0d, 1d, 0d);
        Vector bladeDir = forward.clone().multiply(Math.cos(pitch))
                .add(up.clone().multiply(Math.sin(pitch)));

        Vector start = eye.toVector().add(forward.clone().multiply(1.2d)).add(new Vector(0d, 1.6d, 0d));
        Vector end = eye.toVector().add(forward.clone().multiply(4.2d)).add(new Vector(0d, 2.6d, 0d));
        Vector pivot = start.multiply(1d - t).add(end.multiply(t));
        Vector center = pivot.add(bladeDir.multiply(SLAM_RADIUS));

        Location pos = new Location(world, center.getX(), center.getY(), center.getZ());
        pos.setYaw(0f);
        pos.setPitch(0f);
        sword.teleport(pos);

        float rotY = (float) Math.atan2(-forward.getZ(), forward.getX());
        Quaternionf yaw = new Quaternionf(new AxisAngle4f(rotY, 0f, 1f, 0f));
        Quaternionf pitchRot = new Quaternionf(new AxisAngle4f(
                (float) pitch, (float) side.getX(), 0f, (float) side.getZ()));
        Quaternionf left = pitchRot.mul(yaw, new Quaternionf()).mul(BLADE_FLAT, new Quaternionf());
        sword.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f), left, new Vector3f(6.0f), new Quaternionf()));
    }

    /** 计算第 1、2 刀的扫击角度（度），第 1 刀右向左、第 2 刀左向右。 */
    public static double sweepAngleDegrees(int stage, double t) {
        double from = stage == 1 ? -SWING_ARC_DEGREES : SWING_ARC_DEGREES;
        double to = stage == 1 ? SWING_ARC_DEGREES : -SWING_ARC_DEGREES;
        return from + (to - from) * clamp01(t);
    }

    public static double slamPitchDegrees(double t) {
        return SLAM_FROM_DEGREES + (SLAM_TO_DEGREES - SLAM_FROM_DEGREES) * clamp01(t);
    }

    public static boolean isSlamStage(int stage) {
        return stage >= 3;
    }

    private static double clamp01(double value) {
        return Math.max(0d, Math.min(1d, value));
    }
}
