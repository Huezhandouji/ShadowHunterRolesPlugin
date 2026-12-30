package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * 「震颤」的**唯一震颤结算入口**（2026-11-11 新角色需求）。
 *
 * <p>震颤 = 以某点为中心 R=5 的一次爆炸伤害（旧值 2 ⇒ 基础攻击力 10 × 0.2）；
 * 强结晶期间伤害额外 +1（倍率 +0.1）。每个被命中的敌人同时挂「颤栗」减益。
 *
 * <p><b>伤害走 {@link TrembleDamage}（无玩家归属）</b>：震颤是范围效果，不是一次近战普攻。
 * 若把玩家写进爆炸伤害的 {@code DamageSource}，Paper 会生成 {@code EntityDamageByEntityEvent}，
 * 被 {@code MainWeaponListener} 当成普攻并取消原伤害 ⇒ "地震震颤之后又触发一次主武器震颤"
 * （2026-11-14 修复）。现在所有来源（主武器 / 地震 / 技能）的震颤效果完全一致，只是不再回灌主武器攻击管道。
 *
 * <p>边界：只结算震颤本身，不含主武器命中的 4 物理 / 4~6 特殊值，也不含任何技能状态；
 * 不注册任务、不持有引用。调用方（主武器 / 技能 / 地震被动）负责何时触发。
 */
public final class TrembleTremor {

    /** 震颤半径（需求 R=5）。 */
    public static final double RADIUS = 5.0d;

    /** 震颤伤害倍率（旧值 2 ⇒ 2/10）。 */
    public static final double BASE_RATIO = 0.2d;

    private TrembleTremor() {
    }

    /**
     * 在 {@code center} 触发一次震颤（伤害 + 颤栗）。
     *
     * @param source  震颤的施动者（自己）
     * @param center  震颤中心
     * @param state   震颤共享状态（强结晶期间加成；可为 {@code null}）
     * @param faction 施动者的阵营组件（判敌）
     * @return 实际被震颤命中的敌人数
     */
    public static int tremble(Player source, Location center, TrembleStateComponent state,
                              FactionComponent faction) {
        if (source == null || center == null || center.getWorld() == null || faction == null) {
            return 0;
        }
        double ratio = BASE_RATIO + (state == null ? 0d : state.trembleBonusRatio());
        int hits = 0;
        for (Player victim : center.getNearbyPlayers(RADIUS)) {
            if (victim == null || victim.equals(source) || victim.isDead() || !victim.isOnline()
                    || victim.getGameMode() == org.bukkit.GameMode.CREATIVE
                    || victim.getGameMode() == org.bukkit.GameMode.SPECTATOR) {
                continue;
            }
            if (!faction.isHostileTo(victim.getUniqueId())) {
                continue;
            }
            TrembleDamage.explosion(source, victim, ratio);
            TrembleChillPassive.chill(victim, source);
            hits++;
        }
        // 表现：地脉 · 冲击环（每刻由调用方换更大的半径 ⇒ 真实的向外波前）
        World world = center.getWorld();
        TrembleVfx.tremorBurst(world, center);
        //2026-11-15 需求：黑色伤害范围圈（只在震颤发动时出现，留存 0.3 秒 = 6 刻）
        TrembleVfx.tremorRangeMark(world, center, RADIUS);
        world.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.9f, 0.55f);
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.35f, 0.65f);
        return hits;
    }

    /** 描述投影（供角色总览/测试复用）：一行说明震颤数值。 */
    public static Component summary() {
        return Component.text("震颤：R=5 内敌人 ");
    }
}
