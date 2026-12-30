package com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.mainWeapon;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower.Kind;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive.LawWordPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive.SinThornPassive;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.List;

/**
 * 「罪棘」的主武器：罪棘之牙。
 *
 * <p>为什么需要主武器：插件把玩家攻击事件只投递给主武器组件
 * （{@code listener/MainWeaponListener#onAttackPlayer} 先判手持物是不是主武器，再按该武器的 id 派发
 * {@code onAttack}）。被动组件收不到攻击信号，因此"玩家近战也触发律法之言"这条
 * 必须有一把主武器作为落点。
 *
 * <p>攻击路径：14 点物理伤害（带击退）→ 经 {@link LawWordPassive#applyLaw} 给命中者挂「律法之言」
 * 罪罚，与 {@code SinThornPassive} 的尖牙写同一份账本（拿不到账本时只跳过罪罚，普攻伤害照常结算）。
 * 冷却由本组件在攻击成功处按声明值启动。
 *
 * <p><b>攻速：物品攻速统一压到 {@value #ATTACK_SPEED_VALUE}</b>（2026-10-31 补齐）——
 * 否则下界合金斧默认攻速 1.0 会让原版攻击冷却（20 刻 = 1 秒）盖住本组件的 0.5 秒冷却。
 */
public class SinThornFangMainWeapon extends MainWeapon {

    /** **本组件的登记 id**（知识归属：组件自己）。 */
    public static final String ID = "sinThorn_mainWeapon_fang";

    /**
     * **普攻物理伤害倍率**（统一攻击力框架：旧伤害 8 ⇒ 8 / 10）。
     * <p>基础攻击力 10 × {@value #ATTACK_RATIO}。2026-11-14 用户要求上调到 **14** ⇒ 1.4。
     */
    private static final double ATTACK_RATIO = 1.4d;

    /** 普攻击退强度。 */
    private static final double ATTACK_KNOCKBACK = 1.0;

    /**
     * **普攻冷却：0.5 秒 = 10 刻**。
     * <p>声明值同时决定两件事：① 快捷栏图标在这段时间里显示"冷却中"；
     * ② {@code onAttack} 里用它挡住冷却期内的攻击（冷却中攻击不出伤）。
     */
    private static final int ATTACK_COOLDOWN_TICKS = 10;

    /**
     * **物品攻速统一压到 100**（2026-10-31 补齐：全仓最后一把漏掉的主武器）。
     * <p>原版 1.9+ 的攻击冷却 = {@code 20 / 攻速} 刻：下界合金斧默认攻速 1.0 ⇒ 20 刻（1 秒），
     * 会把组件自己的 0.5 秒冷却压成 1 秒。压到 100 后原版冷却 ≈ 0.2 刻（事实上不存在），
     * "多久能打下一击"就只由 {@link #ATTACK_COOLDOWN_TICKS} 决定。
     */
    private static final double ATTACK_SPEED_VALUE = 100d;

    /** 攻速属性的去重键（同一把键先摘后加，反复重绘不叠加）。 */
    private static final NamespacedKey ATTACK_SPEED_KEY =
            KeyFactory.Registry.of("sinThorn_fang_attack_speed");

    private VitalsComponent vitals;
    private BuffComponent buff;

    /** 「律法之言」账本（同角色内另一个被动）；拿不到时按 {@code null} 容忍。 */
    private LawWordPassive lawWord;

    public SinThornFangMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /**
     * 本组件的描述符（主武器耗能由类型恒为 0；栏位由装配点 {@code setSlot} 指定）。
     */
    public static final class Specification extends MainWeapon.Specification<SinThornFangMainWeapon> {

        public Specification() {
            super(Component.text("罪棘之牙"),
                    List.of(
                            Component.text("召唤者的尖牙：攻击造成")
                                    .append(AttackPower.damageText("14点物理伤害", Kind.PHYSICAL, ATTACK_RATIO))
                                    .append(Component.text("，并施加「律法之言」——15秒内每0.5秒削减目标"))
                                    .append(AttackPower.damageText("1点特殊值", Kind.SPECIAL,
                                            LawWordPassive.SANTE_PER_TICK_RATIO)),
                            Component.text("=============================="),
                            Component.text("进化:"),
                            Component.text("1-你负以荆棘,获得抗性1"),
                            Component.text("2-你负以罪孽,[罪棘]每次被动攻击获得1秒生命恢复4"),
                            Component.text("3-你负以善良,[律法之言]攻击力上升"),
                            Component.text("4-你负以丑恶,[罪恶的辩护]使用时回复16点生命"),
                            Component.text("5-你负以公正,[审判孤刺]上升10点伤害可以直接处决30血以下目标"),
                            Component.text("=============================="),
                            Component.text("被动:"),
                            Component.text("罪棘: 7格内的敌人每1.5秒被召唤者尖牙撕咬,受到6点伤害并损失")
                                    .append(AttackPower.damageText("4点特殊值", Kind.SPECIAL,
                                            SinThornPassive.FANG_SANTE_RATIO)),
                            Component.text("律法之言: 每次攻击附加15秒罪罚,每0.5秒削减目标")
                                    .append(AttackPower.damageText("1点特殊值", Kind.SPECIAL,
                                            LawWordPassive.SANTE_PER_TICK_RATIO))
                    ),
                    Material.NETHERITE_AXE,
                    ATTACK_COOLDOWN_TICKS);
            requires(VitalsComponent.class).requires(BuffComponent.class).requires(LawWordPassive.class);
        }

        @Override
        public SinThornFangMainWeapon create(String id, ComponentServicesPort services) {
            return new SinThornFangMainWeapon(id, services, this);
        }
    }

    /**
     * **开始生效**：协作组件一次查好缓存进字段（只在 {@code start()} 取）。
     */
    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        lawWord = svc().components().get(LawWordPassive.class);
    }

    /**
     * **攻击路径**（由 {@code MainWeaponListener} 在近战命中时投递）。
     *
     * <p>攻速闸门：主武器攻击冷却 0.5 秒（{@link #ATTACK_COOLDOWN_TICKS}），
     * 且冷却中攻击不出伤 —— 冷却期直接 return，连声音/粒子都不放。
     * <p>{@code MainWeaponListener} 对攻击不做冷却判定（它只判手持物是不是主武器），
     * 所以这道闸门必须由本组件自己把住。
     */
    @Override
    public void onAttack(AttackSignal signal) {
        //冷却中则这一下攻击完全不出伤（也不进账本、不放特效）
        if (isCoolingDown()) {
            return;
        }

        Player attacker = svc().self().player();
        Player victim = signal.victim();

        if (victim != null) {
            vitals.physicalDamage(victim, attacker, AttackPower.physical(attacker, ATTACK_RATIO),
                    ATTACK_KNOCKBACK);

            //罪罚账本由 LawWordPassive 私有持有：拿不到时只跳过罪罚，普攻伤害依然生效
            if (lawWord != null) {
                lawWord.applyLaw(victim.getUniqueId());
            }

            victim.spawnParticle(Particle.DUST,
                    victim.getLocation().clone().add(0, 1, 0), 8, 0.4, 0.4, 0.4,
                    new Particle.DustOptions(Color.fromRGB(90, 20, 40), 1f));
        }

        attacker.getWorld().playSound(attacker.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 1.8f);

        //冷却由本组件在攻击成功处按声明值启动
        startCooldown();
    }

    /**
     * **闸门放行？**（基类不查容器，由本组件用自己的 {@code buff} 字段判）。
     */
    @Override
    protected boolean canUse() {
        return buff.canUseMainWeapon();
    }

    // ───────── 外观：攻速统一 100 ─────────

    /**
     * 覆写默认画法：先拿基类成品（**识别键写在基类那一步，漏了会点击无反应**），
     * 再把攻击速度压到 {@value #ATTACK_SPEED_VALUE}。
     */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        applyAttackSpeed(meta);
        stack.setItemMeta(meta);
        return stack;
    }

    /**
     * **攻速属性统一压到 100**：先 {@code removeAttributeModifier} 再 add ——
     * {@link #buildItem()} 会被反复调用，同一把键不去重就会叠加成 100 / 200 / 300…
     * （表现是"打着打着攻击变瞬发且动作乱飘"）。
     */
    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }
}
