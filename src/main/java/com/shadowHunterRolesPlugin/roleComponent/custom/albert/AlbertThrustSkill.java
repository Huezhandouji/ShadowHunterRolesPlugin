package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

/** 艾尔伯特三技能「全功率推进」，可储存 2 次并每 8 秒耗能回复 1 次，先跃起 0.5 格再穿墙突进 8 格并在起点留下诱饵。 */
public class AlbertThrustSkill extends Skill {

    public static final String ID = "albert_skill_thrust";

    public static final int RELEASE_INTERVAL_TICKS = 10;

    private static final int ENERGY_COST = 0;

    public static final double DASH_DISTANCE = 8.0d;

    public static final double DASH_STEP = 0.5d;

    public static final double DASH_LIFT = 0.5d;

    public static final int HOP_TICKS = 3;

    public static final int MAX_CHARGES = 2;

    public static final int CHARGE_REGEN_TICKS = 160;

    public static final int CHARGE_REGEN_ENERGY_COST = 6;

    public static final int DASH_RESISTANCE_AMPLIFIER = 3;

    public static final int DASH_RESISTANCE_TICKS = 30;

    private AlbertDroneSystem drones;
    private EnergyComponent energy;
    private BuffComponent buff;
    private VitalsComponent vitals;
    private AlbertFloatingTextComponent floatingText;

    private HotbarRenderComponent render;

    private int charges = MAX_CHARGES;

    private int regenTick;

    private int hopUntilTick = -1;

    private Location hopOrigin;

    public AlbertThrustSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<AlbertThrustSkill> {

        public Specification() {
            super(Component.text("全功率推进"),
                    List.of(
                            Component.text("释放时先向视角上方跃起 0.5 格，随后向前突进 8 格（无视 1 格厚的墙体）"),
                            Component.text("位移期间获得抗性 4"),
                            Component.text("在起点留下无人机诱饵，存在 4 秒"),
                            Component.text("诱饵：敌人进入 4 格时爆炸，造成 10 点物理伤害、2 秒缓慢 III 与 3~10 点特殊值伤害"),
                            Component.text("可储存 2 次，每 8 秒回复一次（每回复一次消耗 6 能量；满 2 次后不再扣能量）"),
                            Component.text("未满仓时物品名称后缀显示下一次回复的倒计时"),
                            Component.text("两次释放之间间隔 0.5 秒；次数耗尽时图标进入结构空位")
                    ),
                    RELEASE_INTERVAL_TICKS,
                    ENERGY_COST,
                    Material.ENDER_PEARL);
            requires(AlbertDroneSystem.class).requires(EnergyComponent.class)
                    .requires(BuffComponent.class).requires(VitalsComponent.class)
                    .requires(AlbertFloatingTextComponent.class);
        }

        @Override
        public AlbertThrustSkill create(String id, ComponentServicesPort services) {
            return new AlbertThrustSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        drones = svc().components().get(AlbertDroneSystem.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        floatingText = svc().components().get(AlbertFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        charges = MAX_CHARGES;
        regenTick = 0;
        hopUntilTick = -1;
        hopOrigin = null;
    }

    @Override
    public void stop() {
        hopUntilTick = -1;
        hopOrigin = null;
    }

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            return;
        }
        if (charges < MAX_CHARGES && render != null) {
            render.requestRepaint();
        }
        advanceRegen();
        advanceDash(owner);
    }

    private void advanceRegen() {
        if (charges >= MAX_CHARGES) {
            regenTick = 0;
            return;
        }
        regenTick++;
        if (regenTick < CHARGE_REGEN_TICKS) {
            return;
        }
        regenTick = 0;
        int available = energy != null ? energy.current() : 0;
        if (!shouldRegenCharge(charges, MAX_CHARGES, available)) {
            return;
        }
        if (energy.tryConsume(CHARGE_REGEN_ENERGY_COST)) {
            charges++;
        }
    }

    public static boolean shouldRegenCharge(int charges, int maxCharges, int energy) {
        return charges < maxCharges && energy >= CHARGE_REGEN_ENERGY_COST;
    }

    public int regenRemainingTicks() {
        return charges >= MAX_CHARGES ? 0 : Math.max(0, CHARGE_REGEN_TICKS - regenTick);
    }

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || drones == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (charges <= 0) {
            return;
        }
        if (isCoolingDown()) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        charges--;

        Location origin = owner.getLocation();
        drones.placeDecoy(origin);
        owner.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,
                DASH_RESISTANCE_TICKS, DASH_RESISTANCE_AMPLIFIER, true, false, false));
        hopOrigin = origin.clone();
        hopUntilTick = org.bukkit.Bukkit.getCurrentTick() + HOP_TICKS;
        pinHop(owner);

        AlbertVfx.thrustAlbertOverdrive(world, origin, origin.clone().add(0d, DASH_LIFT, 0d));
        AlbertSound.riptideAlbertOverdriveDashSound(world, origin);
        AlbertSound.trapdoorAlbertDecoyPlaceSound(world, origin);

        if (floatingText != null) {
            floatingText.saySkill(owner, AlbertFloatingTextComponent.MOMENT_SKILL_3);
        }

        startCooldown();
    }

    private void advanceDash(Player owner) {
        if (hopUntilTick < 0) {
            return;
        }
        if (hopOrigin == null || hopOrigin.getWorld() == null
                || hopOrigin.getWorld() != owner.getWorld()) {
            hopUntilTick = -1;
            hopOrigin = null;
            return;
        }
        if (!owner.isOnline() || owner.isDead()) {
            hopUntilTick = -1;
            hopOrigin = null;
            return;
        }
        if (org.bukkit.Bukkit.getCurrentTick() < hopUntilTick) {
            pinHop(owner);
            return;
        }

        hopUntilTick = -1;
        Location from = owner.getLocation();
        hopOrigin = null;
        Vector direction = dashDirection(owner.getEyeLocation().getDirection());
        Location destination = dashDestination(from, direction, DASH_DISTANCE);
        if (destination != null && !destination.equals(from)) {
            owner.teleport(destination);
        }
        owner.setFallDistance(0f);
        if (destination != null) {
            AlbertVfx.thrustAlbertOverdrive(owner.getWorld(), from, destination);
        }
    }

    private void pinHop(Player owner) {
        if (hopOrigin == null) {
            return;
        }
        owner.teleport(hopOrigin.clone().add(0d, DASH_LIFT, 0d));
        owner.setFallDistance(0f);
    }

    public static Vector dashDirection(Vector look) {
        if (look == null) {
            return new Vector(0d, 0d, 1d);
        }
        Vector flat = new Vector(look.getX(), Math.max(0d, look.getY()), look.getZ());
        if (flat.lengthSquared() < 1.0E-9d) {
            return new Vector(0d, 0d, 1d);
        }
        return flat.normalize();
    }

    private Location dashDestination(Location origin, Vector direction, double distance) {
        if (origin == null || origin.getWorld() == null || direction == null) {
            return origin;
        }
        Vector unit = direction.clone();
        if (unit.lengthSquared() < 1.0E-9d) {
            return origin;
        }
        unit.normalize();
        Location best = origin.clone();
        for (double t = DASH_STEP; t <= distance + 1.0E-6d; t += DASH_STEP) {
            Location candidate = origin.clone().add(unit.clone().multiply(t));
            if (isStandable(candidate)) {
                best = candidate;
            }
        }
        return best;
    }

    private static boolean isStandable(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Block feet = at.getBlock();
        Block head = at.clone().add(0d, 1d, 0d).getBlock();
        return feet.isPassable() && head.isPassable();
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }
    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    // ===== 读口与外观 =====

    public int charges() {
        return charges;
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        if (!canUse()) {
            if (charges <= 0) {
                stack.setAmount(1);
            } else {
                stack.setAmount(Math.max(1, Math.min(charges, MAX_CHARGES)));
            }
            stack.setItemMeta(meta);
            return stack;
        }

        if (charges <= 0) {
            stack.setAmount(1);
            if (isCoolingDown()) {
                stack.setItemMeta(meta);
                return stack;
            }
            stack.setType(Material.STRUCTURE_VOID);
            meta = stack.getItemMeta();
            if (meta == null) {
                return stack;
            }
            meta.displayName(nameWith(NamedTextColor.GRAY, " 次数耗尽"));
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
            return stack;
        }

        stack.setAmount(Math.max(1, Math.min(charges, MAX_CHARGES)));
        if (isCoolingDown()) {
            meta.displayName(nameWith(NamedTextColor.GRAY, " " + secondsText(remainingCooldownTicks())));
        } else if (charges < MAX_CHARGES) {
            meta.displayName(nameWith(NamedTextColor.GREEN, " " + secondsText(regenRemainingTicks())));
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
        } else {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private Component nameWith(NamedTextColor color, String suffix) {
        return getDisplayName().color(color).decorate(TextDecoration.BOLD)
                .append(Component.text(suffix).color(color).decorate(TextDecoration.BOLD));
    }

    private static String secondsText(int ticks) {
        return String.format("%.1f", Math.max(0, ticks) / 20f) + "s";
    }
}
