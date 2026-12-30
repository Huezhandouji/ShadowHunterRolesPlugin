package com.shadowHunterRolesPlugin.core.util;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public class DamageUtil {

    /**
     * **"本插件正在施加伤害"标记**（2026-11-14）：{@code victim.damage(...)} 会同步触发
     * {@code DamageHookListener}，而本插件的伤害原语已经自己广播过伤害数字快照。
     * 平台钩子据此跳过重复补发（否则每一下插件伤害都会显示两次）。
     * <p>ThreadLocal：Bukkit 事件与伤害调用同线程同步；嵌套调用用计数。
     */
    private static final ThreadLocal<Integer> PLUGIN_DAMAGE_DEPTH = ThreadLocal.withInitial(() -> 0);

    /** 当前线程是否处于本插件的伤害施加过程中（{@code DamageHookListener} 用）。 */
    public static boolean isPluginDamageInProgress() {
        return PLUGIN_DAMAGE_DEPTH.get() > 0;
    }

    private static void beginPluginDamage() {
        PLUGIN_DAMAGE_DEPTH.set(PLUGIN_DAMAGE_DEPTH.get() + 1);
    }

    private static void endPluginDamage() {
        int next = PLUGIN_DAMAGE_DEPTH.get() - 1;
        if (next <= 0) {
            PLUGIN_DAMAGE_DEPTH.remove();
        } else {
            PLUGIN_DAMAGE_DEPTH.set(next);
        }
    }

 //小于这个水平距离平方时不计算击退，避免向量归一化得到NaN
    private static final double MIN_KNOCKBACK_LENGTH_SQUARED = 1.0E-6;

 //真伤
    /**
     * 真实伤害（无视护甲）。
     *
     * @return **实际扣掉的血量**（结算前后生命差，{@code >= 0}）；被取消 / 已死亡 / 目标无效 ⇒ {@code 0}
     * @since 2026-11-14 由 {@code void} 改为返回实际扣血量（伤害数字组件需要它；现有调用点忽略返回值，源码兼容）
     */
    public static double dealtTrueDamage(LivingEntity victim, LivingEntity damager, double amount){
        if(victim == null || victim.isDead()) return 0d;
        if(damager != null && victim instanceof Player player){
            GameMode gm = player.getGameMode();
            if(gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR) return 0d;

            DamageUtil.dealtPhysicalDamage(victim, damager, 0.0001);
        }
        double before = victim.getHealth();
        victim.setHealth(Math.max(0, before - amount));
        return Math.max(0d, before - victim.getHealth());
    }
 //带有击退的重载，简化后续代码
    public static double dealtTrueDamage(LivingEntity victim, LivingEntity damager, double amount, double knockbackStrength){
        if(victim == null || victim.isDead()) return 0d;
        double dealt = dealtTrueDamage(victim, damager, amount);
        if(damager != null) applyKnockback(victim, damager.getLocation(), knockbackStrength);
        return dealt;
    }

 //物理伤害
    /** 物理伤害（走护甲/保护减免）。{@return 实际扣血量，口径同 {@link #dealtTrueDamage} } */
    public static double dealtPhysicalDamage(LivingEntity victim, LivingEntity damager, double amount){
        if(victim == null || victim.isDead()) return 0d;

        // 无来源的物理伤害会同步触发死亡事件，须先补上击杀归属。
        setKillerIfPlayer(victim, damager);

 //造成伤害，绕过被玩家伤害事件
        double before = victim.getHealth();
        victim.setNoDamageTicks(0);
        beginPluginDamage();
        try {
            victim.damage(amount);
        } finally {
            endPluginDamage();
        }
        return Math.max(0d, before - victim.getHealth());
    }
 //带有击退的重载
    public static double dealtPhysicalDamage(LivingEntity victim, LivingEntity damager, double amount, double knockbackStrength){
        if(victim == null || victim.isDead()) return 0d;
        double dealt = dealtPhysicalDamage(victim, damager, amount);
        if(damager != null) applyKnockback(victim, damager.getLocation(), knockbackStrength);
        return dealt;
    }

 //爆炸伤害（2026-10-31 新增）
    /**
     * 爆炸伤害：走原版 {@code minecraft:explosion} 伤害类型。
     * <p>与 {@link #dealtPhysicalDamage} 的差别只有伤害类型通道：护甲与**爆炸保护**按原版标签减伤，
     * 死亡信息也是爆炸那一条。由伤害源提供击杀归属。
     * @return 实际扣血量
     */
    public static double dealtExplosionDamage(LivingEntity victim, LivingEntity damager, double amount){
        return applyTypedDamage(victim, amount, source(DamageType.EXPLOSION, damager));
    }

    /**
     * **无归属**爆炸伤害：伤害类型仍是 {@code minecraft:explosion}（护甲 / 爆炸保护 / 死亡信息口径不变），
     * 但<b>不把施加者写进 DamageSource</b>，因此 Paper 只发普通 {@code EntityDamageEvent}、
     * 不产生 {@code EntityDamageByEntityEvent}。
     *
     * <p>震颤的范围攻击保留无来源事件，击杀归属通过 {@code setKiller} 补写。
     * @return 实际扣血量
     */
    public static double dealtExplosionDamageUnattributed(LivingEntity victim, LivingEntity creditTo, double amount){
        if(victim == null || victim.isDead()) return 0d;
        setKillerIfPlayer(victim, creditTo);
        return applyTypedDamage(victim, amount, source(DamageType.EXPLOSION, null));
    }
 //带有击退的重载
    public static double dealtExplosionDamage(LivingEntity victim, LivingEntity damager, double amount, double knockbackStrength){
        if(victim == null || victim.isDead()) return 0d;
        double dealt = dealtExplosionDamage(victim, damager, amount);
        if(damager != null) applyKnockback(victim, damager.getLocation(), knockbackStrength);
        return dealt;
    }

 //弹射物伤害（2026-10-31 新增）
    /**
     * 弹射物伤害：走原版 {@code minecraft:arrow} 伤害类型。
     * <p>与 {@link #dealtPhysicalDamage} 的差别只有伤害类型通道：护甲与**弹射物保护**按原版标签减伤，
     * 死亡信息也是弹射物那一条。由伤害源提供击杀归属。
     * @return 实际扣血量
     */
    public static double dealtProjectileDamage(LivingEntity victim, LivingEntity damager, double amount){
        return applyTypedDamage(victim, amount, source(DamageType.ARROW, damager));
    }
 //带有击退的重载
    public static double dealtProjectileDamage(LivingEntity victim, LivingEntity damager, double amount, double knockbackStrength){
        if(victim == null || victim.isDead()) return 0d;
        double dealt = dealtProjectileDamage(victim, damager, amount);
        if(damager != null) applyKnockback(victim, damager.getLocation(), knockbackStrength);
        return dealt;
    }

    private static void setKillerIfPlayer(LivingEntity victim, LivingEntity damager) {
        if (victim instanceof Player playerVictim && damager instanceof Player playerDamager) {
            playerVictim.setKiller(playerDamager);
        }
    }

    /** 结算带类型的伤害。施伤期间保留嵌套标记，避免重复普攻和重复飘字。 */
    private static double applyTypedDamage(LivingEntity victim, double amount, DamageSource source) {
        if (victim == null || victim.isDead()) return 0d;
        double before = victim.getHealth();
        victim.setNoDamageTicks(0);
        beginPluginDamage();
        try {
            victim.damage(amount, source);
        } finally {
            endPluginDamage();
        }
        return Math.max(0d, before - victim.getHealth());
    }

    /** Paper 要求 causing 与 direct 同时设置。武器监听器通过施伤标记跳过这些同步事件。 */
    private static DamageSource source(DamageType type, LivingEntity damager) {
        DamageSource.Builder builder = DamageSource.builder(type);
        if (damager != null) {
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

 //两个实体站在同一个方块里时水平向量长度为0，normalize() 会算出 NaN，setVelocity 会抛 "x not finite"
        if(dir.lengthSquared() < MIN_KNOCKBACK_LENGTH_SQUARED) return;

        dir.normalize();
        dir.multiply(strength);
        dir.setY(strength * 0.2);

        target.setVelocity(dir);
    }

}
