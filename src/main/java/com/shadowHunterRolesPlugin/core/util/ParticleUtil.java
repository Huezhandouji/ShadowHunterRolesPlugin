package com.shadowHunterRolesPlugin.core.util;

import com.destroystokyo.paper.ParticleBuilder;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.util.Vector;


public class ParticleUtil {

    public static void drawCircle(Location center, double radius, ParticleBuilder particleBuilder, int points){
        World world = center.getWorld();
        if(world == null) return;

        for(int i = 0; i < points; i++){
            double angle = 2 * Math.PI * i / points;
            double x = radius * Math.cos(angle);
            double z = radius * Math.sin(angle);

            Location loc = center.clone().add(x, 0, z);
            particleBuilder.location(loc).spawn();
        }
    }

    public static void drawLine(World world, Vector start, Vector end, Particle particle, double step){
        drawLine(world, start, end, particle, step, null);
    }

    /** 画一条线（带粒子 data 版本） */
    public static void drawLine(World world, Vector start, Vector end, Particle particle, double step, Object data){
        if(world == null || start == null || end == null || particle == null || step <= 0){
            return;
        }
        double distance = start.distance(end);
        int points = Math.max(1, (int)(distance / step));

        for(int i = 0; i <= points; i++){
            double t = (double) i / points;
            double x = start.getX() + (end.getX() - start.getX()) * t;
            double y = start.getY() + (end.getY() - start.getY()) * t;
            double z = start.getZ() + (end.getZ() - start.getZ()) * t;
            if(data == null){
                world.spawnParticle(particle, x, y, z, 1, 0, 0, 0, 0);
            }
            else{
                world.spawnParticle(particle, x, y, z, 1, 0, 0, 0, data);
            }
        }
    }

    // ===== 菱形 =====

    /** 在由 {@code rightAxis} 与 {@code upAxis} 张成的平面内按间距逐点绘制菱形，{@code step <= 0} 时整圈约 32 颗。 */
    public static void drawDiamond(Location center, Vector rightAxis, Vector upAxis,
                                   double halfWidth, double halfHeight,
                                   Particle particle, Object data, double step){
        if(center == null || particle == null || rightAxis == null || upAxis == null){
            return;
        }
        World world = center.getWorld();
        if(world == null){
            return;
        }
        double[][] vertices = {
                { 0d, halfHeight },
                { halfWidth, 0d },
                { 0d, -halfHeight },
                { -halfWidth, 0d },
        };
        double perimeter = 4d * Math.hypot(halfWidth, halfHeight);

        for(int edge = 0; edge < vertices.length; edge++){
            double[] a = vertices[edge];
            double[] b = vertices[(edge + 1) % vertices.length];
            double dx = b[0] - a[0];
            double dy = b[1] - a[1];
            double length = Math.hypot(dx, dy);
            int segments = step > 0
                    ? Math.max(1, (int) Math.ceil(length / step))
                    : Math.max(1, (int) Math.round(length / (perimeter / 32d)));

            for(int i = 0; i <= segments; i++){
                double t = (double) i / segments;
                Location at = center.clone()
                        .add(rightAxis.clone().multiply(a[0] + dx * t))
                        .add(upAxis.clone().multiply(a[1] + dy * t));
                if(data == null){
                    world.spawnParticle(particle, at, 1, 0, 0, 0, 0);
                }
                else{
                    world.spawnParticle(particle, at, 1, 0, 0, 0, 0, data);
                }
            }
        }
    }

    public static void drawDiamond(Location center, Vector rightAxis, Vector upAxis,
                                   double halfWidth, double halfHeight,
                                   Color color, float size, double step){
        if(color == null){
            return;
        }
        drawDiamond(center, rightAxis, upAxis, halfWidth, halfHeight,
                Particle.DUST, new Particle.DustOptions(color, size), step);
    }

}
