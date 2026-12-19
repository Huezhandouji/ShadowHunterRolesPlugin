package com.shadowHunterRolesPlugin.roleComponent.custom.resist;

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

/** 普攻「裂地砸落」剑气附带的单把巨型铁剑砸落展示动画，纯视觉表现，停用时须调用 {@link #remove()} 回收实体。 */
public final class ResistSwordSlam {

    /** 铁剑 FIXED 模型默认指向右上 45 度，顺时针再旋 135 度使剑尖竖直朝下。 */
    private static final Quaternionf BLADE_DOWN = new Quaternionf(
            new AxisAngle4f((float) Math.toRadians(-135d), 0f, 0f, 1f));

    private final ItemDisplay sword;
    private final World world;
    private final Location base;
    private final float yaw;
    private final int fallTicks;
    private final int lingerTicks;
    private final double scale;

    private int age;
    private boolean removed;

    private ResistSwordSlam(World world, ItemDisplay sword, Location base, float yaw,
                            int fallTicks, int lingerTicks, double scale) {
        this.world = world;
        this.sword = sword;
        this.base = base;
        this.yaw = yaw;
        this.fallTicks = Math.max(1, fallTicks);
        this.lingerTicks = Math.max(0, lingerTicks);
        this.scale = scale;
    }

    public static ResistSwordSlam spawn(World world, Location target, double scale) {
        if (world == null || target == null) {
            return null;
        }
        Location base = target.clone();      
        Location spawn = base.clone().add(0d, 7.0d, 0d);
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
        float yaw = target.getYaw() + 30f;
        display.setTransformation(new Transformation(new Vector3f(0f, 0f, 0f), BLADE_DOWN,
                new Vector3f((float) scale), new Quaternionf()));
        return new ResistSwordSlam(world, display, base, yaw, 4, 2, scale);
    }

    public boolean tick() {
        if (removed) {
            return false;
        }
        age++;
        if (age > fallTicks + lingerTicks) {
            remove();
            return false;
        }
        double y;
        if (age <= fallTicks) {
            double t = age / (double) fallTicks;
            y = 7.0d - 4.0d * t;    
        } else {
            y = 3.0d;
        }
        if (sword != null && sword.isValid()) {
            sword.teleport(base.clone().add(0d, y, 0d));
            if (age == fallTicks) {
                sword.setTransformation(new Transformation(new Vector3f(0f, 0f, 0f), BLADE_DOWN,
                        new Vector3f((float) (scale * 1.12d)), new Quaternionf()));
                if (world != null) {
                    ResistVfx.slamImpact(world, base);
                }
            }
        }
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
}
