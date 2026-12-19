package com.shadowHunterRolesPlugin.roleComponent.custom.lin.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinVfx;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/** 「林」一技能「三重打击」，补充至多 3 层强化攻击并持续 5 秒，每次普攻刷新 5 秒窗口并消费 1 层追加 3 点真实伤害、3 点特殊值伤害、暴击粒子与 TNT 爆炸音效。 */
public class LinTripleStrikeSkill extends Skill {

    public static final String ID = "lin_skill_tripleStrike";

    public static final int MAX_STACKS = 3;

    public static final int WINDOW_TICKS = 100;

    public static final double BONUS_TRUE_DAMAGE = 3.0d;

    public static final int BONUS_SANTE_DAMAGE = 3;

    public static final int COOLDOWN_TICKS = 160;

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private EnergyComponent energy;
    private BuffComponent buff;

    private HotbarRenderComponent render;

    private int stacks;

    private int windowUntilTick = -1;

    public LinTripleStrikeSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<LinTripleStrikeSkill> {

        public Specification() {
            super(Component.text("三重打击"),
                    List.of(
                            Component.text("加强下三次攻击，每次额外造成3点真实伤害和3点特殊值伤害"),
                            Component.text("释放时周身爆开不死图腾粒子并响起信标生成声"),
                            Component.text("强化攻击命中时附带暴击粒子与TNT爆炸音效"),
                            Component.text("最多同时拥有3层强化攻击层数"),
                            Component.text("所有层数在5秒后消失，每一次攻击将刷新所有层数消失时间"),
                            Component.text("冷却：8秒")
                    ),
                    COOLDOWN_TICKS,
                    0,
                    Material.QUARTZ);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(EnergyComponent.class).requires(BuffComponent.class);
        }

        @Override
        public LinTripleStrikeSkill create(String id, ComponentServicesPort services) {
            return new LinTripleStrikeSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        stacks = 0;
        windowUntilTick = -1;
    }

    @Override
    public void stop() {
        stacks = 0;
        windowUntilTick = -1;
    }

    /** 每刻检查强化窗口是否到期，持有层数时主动请求热键栏重绘以刷新倒计时。 */
    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (stacks > 0 && isWindowExpired(windowUntilTick, now)) {
            stacks = 0;
            windowUntilTick = -1;
        }
        if (stacks > 0 && render != null) {
            render.requestRepaint();
        }
    }

    /** 释放技能，将强化层数补满至 3 层并重开 5 秒窗口。 */
    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        stacks = MAX_STACKS;
        windowUntilTick = Bukkit.getCurrentTick() + WINDOW_TICKS;
        Location bodyMid = owner.getLocation().clone().add(0d, 1d, 0d);
        LinVfx.tripleStrikeTotemBurst(owner.getWorld(), bodyMid);
        LinSound.tripleStrikeCastSound(owner.getWorld(), owner.getLocation());
        if (render != null) {
            render.requestRepaint();
        }
        startCooldown();
    }

    /** 主武器普攻命中回调，持有层数时先刷新 5 秒窗口，再消费 1 层追加伤害、暴击粒子与爆炸音效。 */
    public void onBasicAttackLanded(Player attacker, Player victim) {
        if (stacks <= 0 || victim == null || attacker == null) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (isWindowExpired(windowUntilTick, now)) {
            stacks = 0;
            windowUntilTick = -1;
            return;
        }
        windowUntilTick = now + WINDOW_TICKS;
        stacks--;

        if (vitals != null) {
            vitals.trueDamage(victim, attacker, BONUS_TRUE_DAMAGE);
        }
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(), BONUS_SANTE_DAMAGE);
        }
        LinVfx.tripleStrikeBurst(victim.getWorld(), victim.getLocation().clone().add(0d, 1d, 0d));
        if (stacks == 0) {
            LinSound.tripleStrikeFinisherSound(victim.getWorld(), victim.getLocation());
        } else {
            LinSound.tripleStrikeExplosionSound(victim.getWorld(), victim.getLocation());
        }

        if (render != null) {
            render.requestRepaint();
        }
    }

    /** 判断指定到期刻在当前刻是否已过期，负数视为无窗口。 */
    public static boolean isWindowExpired(int untilTick, int now) {
        return untilTick < 0 || now >= untilTick;
    }

    public int stacks() {
        return stacks;
    }

    public int windowRemainingTicks() {
        if (windowUntilTick < 0) {
            return 0;
        }
        return Math.max(0, windowUntilTick - Bukkit.getCurrentTick());
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    // ===== 外观 =====

    /** 构建技能物品，持有强化层数时附加附魔光效。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (stack == null) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (stacks > 0) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
            return stack;
        }
        if (!isCoolingDown() && canUse() && currentEnergy() < getEnergyCost()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
