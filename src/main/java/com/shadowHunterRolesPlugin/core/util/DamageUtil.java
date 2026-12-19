package com.shadowHunterRolesPlugin.core.util;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public class DamageUtil {

    private static final double MIN_KNOCKBACK_LENGTH_SQUARED = 1.0E-6;

    /** 造成真实伤害，直接扣减生命并触发 0.0001 物理伤害以保留击杀归属和受击反馈。 */
    public static void dealtTrueDamage(LivingEntity victim, LivingEntity damager, double amount){
        if(victim == null || victim.isDead()) return;
        if(damager != null && victim instanceof Player player){
            GameMode gm = player.getGameMode();
            if(gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR) return;

            DamageUtil.dealtPhysicalDamage(victim, damager, 0.0001);
        }
        victim.setHealth(Math.max(0, victim.getHealth() - amount));
    }

    public static void dealtTrueDamage(LivingEntity victim, LivingEntity damager, double amount, double knockbackStrength){
        if(victim == null || victim.isDead()) return;
        dealtTrueDamage(victim, damager, amount);
        if(damager == null) return;
        applyKnockback(victim, damager.getLocation(), knockbackStrength);
    }

    /** 造成无来源物理伤害，伤害方为玩家时提前补写 killer 以便死亡事件读取归属。 */
    public static void dealtPhysicalDamage(LivingEntity victim, LivingEntity damager, double amount){
        if(victim == null || victim.isDead()) return;

        // 须在 damage 之前写入，死亡事件会在 damage 内同步触发
        setKillerIfPlayer(victim, damager);

        victim.setNoDamageTicks(0);
        victim.damage(amount);
    }

    public static void dealtPhysicalDamage(LivingEntity victim, LivingEntity damager, double amount, double knockbackStrength){
        if(victim == null || victim.isDead()) return;
        dealtPhysicalDamage(victim, damager, amount);
        if(damager == null) return;
        applyKnockback(victim, damager.getLocation(), knockbackStrength);

    }

    /** 造成爆炸类型伤害，受爆炸保护附魔减伤。 */
    public static void dealtExplosionDamage(LivingEntity victim, LivingEntity damager, double amount){
        applyTypedDamage(victim, damager, amount, explosionSource(damager));
    }

    public static void dealtExplosionDamage(LivingEntity victim, LivingEntity damager, double amount, double knockbackStrength){
        if(victim == null || victim.isDead()) return;
        dealtExplosionDamage(victim, damager, amount);
        if(damager == null) return;
        applyKnockback(victim, damager.getLocation(), knockbackStrength);
    }

    /** 造成弹射物类型伤害，受弹射物保护附魔减伤。 */
    public static void dealtProjectileDamage(LivingEntity victim, LivingEntity damager, double amount){
        applyTypedDamage(victim, damager, amount, projectileSource(damager));
    }

    public static void dealtProjectileDamage(LivingEntity victim, LivingEntity damager, double amount, double knockbackStrength){
        if(victim == null || victim.isDead()) return;
        dealtProjectileDamage(victim, damager, amount);
        if(damager == null) return;
        applyKnockback(victim, damager.getLocation(), knockbackStrength);
    }

    private static void setKillerIfPlayer(LivingEntity victim, LivingEntity damager){
        if(!(victim instanceof Player playerVictim) || !(damager instanceof Player playerDamager)) return;
        playerVictim.setKiller(playerDamager);
    }

    private static void applyTypedDamage(LivingEntity victim, LivingEntity damager, double amount,
                                         DamageSource source){
        if(victim == null || victim.isDead()) return;
        victim.setNoDamageTicks(0);
        victim.damage(amount, source);

    }

    private static DamageSource explosionSource(LivingEntity damager){
        DamageSource.Builder builder = DamageSource.builder(DamageType.EXPLOSION);
        if(damager != null){
            // Paper 要求设置 causingEntity 时必须同时设置 directEntity
            builder.withCausingEntity(damager);
            builder.withDirectEntity(damager);
        }
        return builder.build();
    }

    private static DamageSource projectileSource(LivingEntity damager){
        DamageSource.Builder builder = DamageSource.builder(DamageType.ARROW);
        if(damager != null){
            builder.withCausingEntity(damager);
            builder.withDirectEntity(damager);
        }
        return builder.build();
    }

    public static void applyKnockback(LivingEntity target, Location source, double strength){
        if(target == null || source == null) return;
        if(target.getWorld() == null || source.getWorld() == null) return;
        if(!target.getWorld().equals(source.getWorld())) return;

        Vector dir = target.getLocation().toVector().subtract(source.toVector());
        dir.setY(0);

        // 水平距离过小时跳过，避免归一化出现 NaN
        if(dir.lengthSquared() < MIN_KNOCKBACK_LENGTH_SQUARED) return;

        dir.normalize();
        dir.multiply(strength);
        dir.setY(strength * 0.2);

        target.setVelocity(dir);
    }

}
