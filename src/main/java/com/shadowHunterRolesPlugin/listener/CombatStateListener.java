package com.shadowHunterRolesPlugin.listener;

import com.shadowHunterRolesPlugin.platform.FactionManager;
import com.shadowHunterRolesPlugin.roleComponent.builtin.CombatStateComponent;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PotionSplashEvent;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * 战斗状态的伤害与药水监听器。
 * 敌方攻击刷新双方战斗状态，方块伤害进入回血间隔期，中毒、凋零和龙息跳伤不刷新战斗状态。
 */
public class CombatStateListener implements Listener {

    private static final Set<EntityDamageEvent.DamageCause> BLOCK_DAMAGE_CAUSES = EnumSet.of(
            EntityDamageEvent.DamageCause.CONTACT,
            EntityDamageEvent.DamageCause.FIRE,
            EntityDamageEvent.DamageCause.FIRE_TICK,
            EntityDamageEvent.DamageCause.LAVA,
            EntityDamageEvent.DamageCause.HOT_FLOOR,
            EntityDamageEvent.DamageCause.CAMPFIRE,
            EntityDamageEvent.DamageCause.FALLING_BLOCK
    );

    private static final Set<EntityDamageEvent.DamageCause> PERIODIC_EFFECT_CAUSES = EnumSet.of(
            EntityDamageEvent.DamageCause.POISON,
            EntityDamageEvent.DamageCause.WITHER,
            EntityDamageEvent.DamageCause.DRAGON_BREATH
    );

    @EventHandler(ignoreCancelled = true)
    public void onPlayerDamaged(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        UUID victimId = victim.getUniqueId();
        EntityDamageEvent.DamageCause cause = event.getCause();

        if (isBlockDamage(event, cause)) {
            CombatStateComponent.beginHealingIntervalFor(victimId);
            return;
        }

        if (PERIODIC_EFFECT_CAUSES.contains(cause)) {
            return;
        }

        Player attacker = resolveAttacker(event);
        if (attacker == null && cause == EntityDamageEvent.DamageCause.CUSTOM) {
            attacker = resolvePluginAttacker(victim);
        }
        if (attacker == null || attacker.getUniqueId().equals(victimId)) {
            return;
        }
        if (!FactionManager.isHostile(attacker.getUniqueId(), victimId)) {
            return;
        }

        CombatStateComponent.refreshFor(victimId);
        CombatStateComponent.refreshFor(attacker.getUniqueId());
    }

    private static boolean isBlockDamage(EntityDamageEvent event, EntityDamageEvent.DamageCause cause) {
        return event instanceof EntityDamageByBlockEvent || BLOCK_DAMAGE_CAUSES.contains(cause);
    }

    /** 敌方喷溅药水命中玩家时刷新双方战斗状态，补齐无直接伤害事件的负面药水场景。 */
    @EventHandler(ignoreCancelled = true)
    public void onPotionSplash(PotionSplashEvent event) {
        ThrownPotion potion = event.getPotion();
        if (!(potion.getShooter() instanceof Player thrower)) {
            return;
        }
        for (LivingEntity affected : event.getAffectedEntities()) {
            if (!(affected instanceof Player victim) || victim.getUniqueId().equals(thrower.getUniqueId())) {
                continue;
            }
            if (!FactionManager.isHostile(thrower.getUniqueId(), victim.getUniqueId())) {
                continue;
            }
            CombatStateComponent.refreshFor(victim.getUniqueId());
            CombatStateComponent.refreshFor(thrower.getUniqueId());
        }
    }

    private static Player resolveAttacker(EntityDamageEvent event) {
        Player fromSource = playerFromSource(event.getDamageSource());
        if (fromSource != null) {
            return fromSource;
        }
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            Entity damager = byEntity.getDamager();
            if (damager instanceof Player player) {
                return player;
            }
            if (damager instanceof Projectile projectile
                    && projectile.getShooter() instanceof Player shooter) {
                return shooter;
            }
        }
        return null;
    }

    private static Player playerFromSource(DamageSource source) {
        if (source == null) {
            return null;
        }
        Entity causing = source.getCausingEntity();
        if (causing instanceof Player player) {
            return player;
        }
        Entity direct = source.getDirectEntity();
        if (direct instanceof Player player) {
            return player;
        }
        if (direct instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        if (causing instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    /** 插件无来源伤害前由 DamageUtil 写入 killer，仅用于 CUSTOM 伤害回退归属。 */
    private static Player resolvePluginAttacker(Player victim) {
        return victim.getKiller();
    }
}
