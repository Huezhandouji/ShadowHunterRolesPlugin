package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.core.util.DamageUtil;
import com.shadowHunterRolesPlugin.roleComponent.DamageKind;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackModifiers;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import org.bukkit.entity.Player;

/**
 * 震颤（Tremble）所有**爆炸伤害**的统一结算口径（2026-11-14）。
 *
 * <p>与 {@code VitalsComponent#explosionDamage} 的唯一差别 = **不把玩家写进 {@code DamageSource}**：
 * 伤害仍然走原版 {@code minecraft:explosion}（护甲 / 爆炸保护 / 死亡信息口径不变），但 Paper 只发
 * 普通 {@code EntityDamageEvent}、不产生 {@code EntityDamageByEntityEvent} ⇒
 * {@code MainWeaponListener} 不会把这次范围爆炸当成一次主武器普攻并取消原伤害。
 *
 * <p>起因（2026-11-14）：地震被动的震颤原本走带玩家归属的爆炸伤害，事件回灌到主武器
 * {@code onAttack}，于是"地震触发一次震颤之后又触发一次主武器震颤"。
 * 分离的是**伤害归属通道**，不是震颤效果本身——地震与主武器的震颤数值/颤栗完全一致。
 *
 * <p>其余口径与框架原语一致：受击方最终倍率（{@link AttackModifiers#incomingFinalRatio}，
 * 破甲 / 强结晶护甲增幅）、PDC 击杀归属、清无敌帧。
 */
final class TrembleDamage {

    private TrembleDamage() {
    }

    /**
     * 结算一次震颤系爆炸伤害。
     *
     * @param source 施加者（写 PDC 击杀归属；不进入 {@code DamageSource}）
     * @param victim 受击玩家
     * @param ratio  技能倍率（已按旧值 ÷10 换算）
     */
    static void explosion(Player source, Player victim, double ratio) {
        if (source == null || victim == null || victim.isDead()) {
            return;
        }
        double amount = AttackPower.explosion(source, ratio)
                * AttackModifiers.incomingFinalRatio(victim.getUniqueId(), AttackPower.Kind.EXPLOSION);
        double dealt = DamageUtil.dealtExplosionDamageUnattributed(victim, source, amount);
        //★ 补一次结算快照：本路径绕过了 `VitalsComponent` 的爆炸原语（为了不产生 ByEntity 事件），
        //  若不补，震颤系的伤害数字会整片缺失（2026-11-14）。
        VitalsComponent.broadcastExternalHit(victim, source, DamageKind.EXPLOSION, amount, dealt);
    }
}
