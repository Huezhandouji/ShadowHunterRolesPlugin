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

/** 艾尔伯特一技能「高斯装配」，部署一架高斯无人机并立即派出全部待机无人机在 25 格范围内索敌，施放前满编时额外部署哨戒无人机。 */
public class AlbertAssembleSkill extends Skill {

    public static final String ID = "albert_skill_assemble";

    private static final int COOLDOWN_TICKS = 160;

    private static final int ENERGY_COST = 10;

    private AlbertDroneSystem drones;
    private EnergyComponent energy;
    private BuffComponent buff;
    private AlbertFloatingTextComponent floatingText;

    public AlbertAssembleSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<AlbertAssembleSkill> {

        public Specification() {
            super(Component.text("高斯装配"),
                    List.of(
                            Component.text("立刻部署一架高斯无人机"),
                            Component.text("立刻派出所有无人机再索敌攻击一次（这一波索敌范围 25 格，随后回到 15 格）"),
                            Component.text("释放时若已满 4 架，额外在原地留下一个哨戒无人机"),
                            Component.text("哨戒无人机：r=10 持续缓慢 I，有人越线会报警"),
                            Component.text("冷却 8 秒 · 消耗 10 能量")
                    ),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.IRON_INGOT);
            requires(AlbertDroneSystem.class).requires(EnergyComponent.class)
                    .requires(BuffComponent.class)
                    .requires(AlbertFloatingTextComponent.class);
        }

        @Override
        public AlbertAssembleSkill create(String id, ComponentServicesPort services) {
            return new AlbertAssembleSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        drones = svc().components().get(AlbertDroneSystem.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        floatingText = svc().components().get(AlbertFloatingTextComponent.class);
    }

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || drones == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (isCoolingDown()) {
            return;
        }
        if (energy != null && !energy.tryConsume(ENERGY_COST)) {
            return;
        }

        boolean wasFull = drones.isFull();

        drones.deployOne();
        drones.assembleNow();
        boolean sentryPlaced = wasFull && drones.deploySentry(owner.getLocation());

        World world = owner.getWorld();
        if (world != null) {
            Location at = owner.getLocation();
            AlbertVfx.deployAlbertAssemble(world, at, 0d);
            AlbertSound.conduitActivateAlbertAssembleCastSound(world, at);
            if (sentryPlaced) {
                AlbertVfx.sentryAlbertAssemble(world, at, 0d);
                AlbertSound.eyeOfEnderAlbertSentryDeploySound(world, at);
            }
        }

        if (floatingText != null) {
            floatingText.saySkill(owner, AlbertFloatingTextComponent.MOMENT_SKILL_1);
            if (sentryPlaced) {
                floatingText.saySpecial(owner, AlbertFloatingTextComponent.MOMENT_SENTRY);
            }
        }

        startCooldown();
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (drones != null && drones.isFull()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
