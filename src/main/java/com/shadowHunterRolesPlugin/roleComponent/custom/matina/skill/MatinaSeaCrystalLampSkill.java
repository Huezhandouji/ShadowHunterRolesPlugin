package com.shadowHunterRolesPlugin.roleComponent.custom.matina.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.MatinaRageVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaKuangPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaFloatingTextComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/** 「马提娜」一技能「海晶灯」，在半径 8 格内治疗同阵营（含施法者自己）10 点生命并叠加狂暴，对敌对目标施加 3 秒缓慢 II、凋零 II 与虚弱 II，同时在中心立起正面朝向施法者的巨大粒子十字架。 */
public class MatinaSeaCrystalLampSkill extends Skill {

    public static final String ID = "matina_skill_seaCrystalLamp";

    public static final double EFFECT_RADIUS = 8.0d;

    public static final double ENEMY_RADIUS = EFFECT_RADIUS;

    private static final double ALLY_HEAL = 10.0d;

    private static final int DEBUFF_AMPLIFIER = 1;

    private static final int DEBUFF_SECONDS = 3;

    private static final int DEBUFF_DURATION_TICKS = DEBUFF_SECONDS * 20 + 5;

    private static final int COOLDOWN_TICKS = 120;

    private static final int ENERGY_COST = 15;

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private BuffComponent buff;
    private MatinaKuangPassive kuang;
    private MatinaFloatingTextComponent floatingText;

    public MatinaSeaCrystalLampSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<MatinaSeaCrystalLampSkill> {

        public Specification() {
            super(Component.text("牧师本命·海晶灯"),
                    List.of(Component.text("立刻洒出药物：8 格内同阵营角色（含自己）回复 10 点生命"),
                            Component.text("不同阵营角色获得 3 秒缓慢 II、凋零 II 与虚弱 II"),
                            Component.text("每治疗一名角色增加 1 点狂暴值（治到自己也算）")),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.SEA_LANTERN);
            requires(VitalsComponent.class).requires(EnergyComponent.class)
                    .requires(BuffComponent.class).requires(MatinaKuangPassive.class)
                    .requires(MatinaFloatingTextComponent.class).requires(FactionComponent.class);
        }

        @Override
        public MatinaSeaCrystalLampSkill create(String id, ComponentServicesPort services) {
            return new MatinaSeaCrystalLampSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        kuang = svc().components().get(MatinaKuangPassive.class);
        floatingText = svc().components().get(MatinaFloatingTextComponent.class);
    }

    @Override
    public void onCast(CastSignal signal) {
        Player caster = svc().self().player();
        if (caster == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (energy != null && !energy.tryConsume(ENERGY_COST)) {
            return;
        }

        if (floatingText != null) {
            floatingText.onCast(caster);
        }

        World world = caster.getWorld();
        Location center = caster.getLocation().clone();
        if (world == null) {
            return;
        }

        MatinaRageVfx.holyCross(world, center, caster.getEyeLocation().getDirection());

        MatinaRageVfx.dustRing(world, center.clone().add(0d, 0.2d, 0d), EFFECT_RADIUS,
                64, 0d, MatinaRageVfx.HOLY_WHITE, 0.9f);
        MatinaRageVfx.boneMeal(world, center.clone().add(0d, 1.2d, 0d));
        world.playSound(center, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.6f);

        int healedCount = 0;

        for (Player candidate : center.getNearbyPlayers(EFFECT_RADIUS)) {
            if (candidate == null || !isAlive(candidate)) {
                continue;
            }
            boolean self = candidate.equals(caster);
            boolean hostile = !self
                    && svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId());
            if (isHealTarget(self, hostile)) {
                if (heal(world, candidate)) {
                    healedCount++;
                }
            } else {
                afflict(world, candidate);
            }
        }

        if (kuang != null && healedCount > 0) {
            kuang.addKuang(healedCount);
        }

        startCooldown();
    }

    /** 判断目标是否接受治疗，施法者自身恒按友方处理。 */
    public static boolean isHealTarget(boolean self, boolean hostile) {
        return self || !hostile;
    }

    /** 治疗一名友方目标，附加爱心、骨粉粒子与升级音效。 */
    private boolean heal(World world, Player ally) {
        if (vitals == null) {
            return false;
        }
        vitals.heal(ally, ALLY_HEAL);
        Location base = ally.getLocation().clone();
        MatinaRageVfx.hearts(world, base.clone().add(0d, 2.2d, 0d), 4, 0.4d);
        MatinaRageVfx.boneMeal(world, base.clone().add(0d, 1.0d, 0d));
        world.playSound(base, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
        return true;
    }

    /** 对一名敌对目标施加 3 秒缓慢 II、凋零 II、虚弱 II 及对应特效与音效。 */
    private void afflict(World world, Player enemy) {
        enemy.addPotionEffect(PotionEffectType.SLOWNESS.createEffect(DEBUFF_DURATION_TICKS, DEBUFF_AMPLIFIER));
        enemy.addPotionEffect(PotionEffectType.WITHER.createEffect(DEBUFF_DURATION_TICKS, DEBUFF_AMPLIFIER));
        enemy.addPotionEffect(PotionEffectType.WEAKNESS.createEffect(DEBUFF_DURATION_TICKS, DEBUFF_AMPLIFIER));

        Location base = enemy.getLocation().clone();
        MatinaRageVfx.villagerAngry(world, base.clone().add(0d, 1.8d, 0d));
        MatinaRageVfx.purpleRising(world, base.clone().add(0d, 0.2d, 0d), 2.2d, 0d, 14);
        world.playSound(base, Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 1f, 2f);
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    /** 构建技能物品，冷却结束但能量不足时附加附魔光效以区分冷却状态。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (!isCoolingDown() && canUse() && currentEnergy() < getEnergyCost()) {
            ItemMeta meta = stack.getItemMeta();
            if (meta != null) {
                meta.setEnchantmentGlintOverride(Boolean.TRUE);
                stack.setItemMeta(meta);
            }
        }
        return stack;
    }
}
