package com.shadowHunterRolesPlugin.listener.hook;

import com.shadowHunterRolesPlugin.platform.FactionManager;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/**
 * **友军弹射物门禁**（2026-11-15）：玩家射出的弹射物不得伤害同阵营玩家。
 *
 * <h2>为什么需要单独一个监听器</h2>
 * 近战那条路已经有门禁（{@code MainWeaponListener} / {@code BowWeaponListener}），
 * 但**箭矢命中走的是原版伤害**：{@code BowWeaponListener#onProjectileHit} 是"只读不取消"，
 * 所以冷识（弓）射出去的原版箭会实打实打到友军身上。伤害的落点是
 * {@link EntityDamageByEntityEvent}（damager = 箭矢实体），只能在这一层取消。
 *
 * <h2>口径（需求原话："箭也要挡下来……任何"）</h2>
 * <ul>
 *   <li>受害者必须是**玩家**（打怪一律放行）；</li>
 *   <li>damager 必须是**弹射物**，且 {@code getShooter()} 是玩家（骷髅 / 发射器不管）；</li>
 *   <li>自己射自己（自伤）不拦；</li>
 *   <li>射手视受害者**非敌对**（{@code FactionManager.isHostile}）⇒ 取消。</li>
 * </ul>
 * 不限"是不是本系统的弓"：原版弓、弩、三叉戟、雪球等任何玩家弹射物都走同一口径。
 *
 * <h2>不会误伤插件伤害</h2>
 * 插件弹射物伤害由施加者直接入账，事件里没有实际的 Projectile 实体。
 * 本监听器只处理真正由玩家发射的弹射物。
 * 技能命中友军的问题属于"技能侧缺阵营判定"，不在本类职责内。
 */
public class FriendlyFireListener implements Listener {

    @EventHandler(ignoreCancelled = true)
    public void onProjectileHitPlayer(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (!(event.getDamager() instanceof Projectile projectile)) {
            return;
        }
        if (!(projectile.getShooter() instanceof Player shooter)) {
            return;
        }
        if (shooter.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        if (FactionManager.isHostile(shooter.getUniqueId(), victim.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
    }
}
