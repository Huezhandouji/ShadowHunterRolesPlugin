package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/** 艾尔伯特四技能「过载协议」，抽干全部高斯无人机并按层数生成自杀式无人机，索敌范围扩大至 30 格，待所有自杀式无人机结束后进入冷却。 */
public class AlbertOverloadSkill extends Skill {

    public static final String ID = "albert_skill_overload";

    private static final int COOLDOWN_TICKS = 600;

    private static final int ENERGY_COST = 70;

    private AlbertDroneSystem drones;
    private EnergyComponent energy;
    private BuffComponent buff;
    private AlbertFloatingTextComponent floatingText;

    private boolean castActive;

    public AlbertOverloadSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<AlbertOverloadSkill> {

        public Specification() {
            super(Component.text("过载协议"),
                    List.of(
                            Component.text("消耗所有无人机层数，索敌范围扩大到 30 格"),
                            Component.text("每消耗一层，就生成一架自杀式无人机"),
                            Component.text("自杀式无人机原地蓄力 3 秒后逐个飞出"),
                            Component.text("触碰敌人后停滞 1 秒爆炸：7 格内敌人受到 10 点灵魂伤害与 10 点特殊值伤害"),
                            Component.text("成功命中敌人则为艾尔伯特回复 8 点生命"),
                            Component.text("冷却 30 秒（技能完全后开始计算）· 消耗 70 能量")
                    ),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.NETHER_STAR);
            requires(AlbertDroneSystem.class).requires(EnergyComponent.class)
                    .requires(BuffComponent.class)
                    .requires(AlbertFloatingTextComponent.class);
        }

        @Override
        public AlbertOverloadSkill create(String id, ComponentServicesPort services) {
            return new AlbertOverloadSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        drones = svc().components().get(AlbertDroneSystem.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        floatingText = svc().components().get(AlbertFloatingTextComponent.class);
        castActive = false;
    }

    @Override
    public void stop() {
        castActive = false;
    }

    @Override
    public void update() {
        if (!castActive || drones == null) {
            return;
        }
        if (drones.overloadBusy()) {
            return;
        }
        castActive = false;
        startCooldown();
        Player owner = svc().self().player();
        World world = owner == null ? null : owner.getWorld();
        if (world != null) {
            AlbertSound.beaconDeactivateAlbertOverloadEndSound(world, owner.getLocation());
            AlbertVfx.overloadAlbertAftermath(world, owner.getLocation(), 0d);
        }
    }

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || drones == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (isCoolingDown() || castActive) {
            return;
        }
        if (energy != null && !energy.tryConsume(ENERGY_COST)) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        int spawned = drones.startOverload();
        castActive = true;

        Location at = owner.getLocation();
        AlbertSound.wardenChargeAlbertOverloadCastSound(world, at);
        AlbertVfx.overloadAlbertAftermath(world, at, 0d);

        if (floatingText != null) {
            floatingText.saySkill(owner, AlbertFloatingTextComponent.MOMENT_SKILL_4);
            if (spawned > 0) {
                floatingText.saySpecial(owner, AlbertFloatingTextComponent.MOMENT_OVERLOAD);
            }
        }
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    public boolean overloadActive() {
        return castActive;
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        boolean worthIt = drones != null && drones.droneCount() > 0;
        if (worthIt && canUse()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
