package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.UUID;

/** 「特克」三技能「真理之刺」，场上存在真理不低于 10 层的敌对存活目标时解锁（名称变为彩虹跳字并常亮光效），施放后瞬移刺击最近合格目标造成 15 点真实伤害、清空全场真理并回复自身 20 点生命。 */
public class TekTruthThrustSkill extends Skill {

    public static final String ID = "tekTruthThrustSkill";

    // ===== 数值常量 =====

    private static final double TRUE_DAMAGE = 15d;

    private static final double HEAL = 20d;

    private static final double APPROACH_DISTANCE = 1.6d;

    private static final int COOLDOWN_TICKS = 400;

    private static final String COOLDOWN_SECONDS = "20";

    private static final int ENERGY_COST = 0;

    private VitalsComponent vitals;
    private BuffComponent buff;
    private EnergyComponent energy;
    private TekDestinyPassive destiny;
    private HotbarRenderComponent render;

    /** 解锁状态下的彩虹跳字流动相位，未解锁时归零。 */
    private int rainbowPhase;

    public TekTruthThrustSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<TekTruthThrustSkill> {

        public Specification() {
            super(Component.text("真理之刺"),
                    List.of(Component.text("当场上有「真理」≥ " + TekTruth.UNLOCK_THRESHOLD
                                    + " 的角色时解锁"),
                            Component.text("使用后立刻对最近的一名真理 ≥ " + TekTruth.UNLOCK_THRESHOLD
                                    + " 的角色进行 " + (int) TRUE_DAMAGE + " 点真实伤害的瞬移刺击"),
                            Component.text("去除场上所有「真理」层数，并回复特克 " + (int) HEAL + " 生命值"),
                            Component.text("冷却 " + COOLDOWN_SECONDS + " 秒")),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.NETHER_STAR);
            requires(VitalsComponent.class).requires(BuffComponent.class)
                    .requires(EnergyComponent.class).requires(TekDestinyPassive.class)
                    .requires(HotbarRenderComponent.class).requires(FactionComponent.class);
        }

        @Override
        public TekTruthThrustSkill create(String id, ComponentServicesPort services) {
            return new TekTruthThrustSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        destiny = svc().components().get(TekDestinyPassive.class);
        render = svc().components().get(HotbarRenderComponent.class);
    }

    /** 每刻在解锁期间推进彩虹相位并请求热键栏重绘，未解锁时归零相位。 */
    @Override
    public void update() {
        boolean unlocked = canUse() && isUnlocked();
        if (!unlocked) {
            if (rainbowPhase != 0) {
                rainbowPhase = 0;
                repaint();
            }
            return;
        }
        rainbowPhase++;
        repaint();
    }

    private void repaint() {
        if (render != null) {
            render.markDirty();
        }
    }

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || vitals == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (isCoolingDown()) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        Player target = nearestUnlockedTarget(owner);
        if (target == null) {
            TekSound.verdictLockedSound(world, owner.getLocation());
            return;
        }

        TekSound.verdictCastSound(world, owner.getLocation());
        TekVfx.verdictAura(world, owner.getLocation().clone().add(0d, 0.05d, 0d), 1.8d, 0d, 20);

        Location origin = owner.getLocation().clone();
        Location spot = approachSpot(owner, target);
        if (spot != null) {
            owner.teleport(spot);
            faceTowards(owner, target);
            TekVfx.blinkEcho(world, origin);
        }

        Location from = owner.getEyeLocation().clone();
        Location to = target.getLocation().clone().add(0d, 1d, 0d);
        TekVfx.thrustLine(world, from, to, 0.3d);
        vitals.trueDamage(target, owner, TRUE_DAMAGE);
        TekSound.verdictStrikeSound(world, to);
        TekVfx.truthStripped(world, to, TekTruth.layersOf(target.getUniqueId()));

        int removed = destiny != null ? destiny.clearAllTruth() : TekTruth.clearAll();

        vitals.heal(owner, HEAL);
        TekSound.verdictConsumeSound(world, owner.getLocation());

        startCooldown();
    }

    /** 从全局真理快照中筛选在线、存活且敌对的高真理目标，返回距离最近的一名。 */
    private Player nearestUnlockedTarget(Player owner) {
        Player best = null;
        double bestDist = Double.MAX_VALUE;
        Location here = owner.getLocation();
        for (TekTruth.Target entry : TekTruth.snapshot()) {
            if (entry.layers() < TekTruth.UNLOCK_THRESHOLD) {
                continue;
            }
            UUID id = entry.playerId();
            Player candidate = Bukkit.getPlayer(id);
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (!candidate.getWorld().equals(owner.getWorld())) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(id)) {
                continue;
            }
            double dist = candidate.getLocation().distanceSquared(here);
            if (dist < bestDist) {
                bestDist = dist;
                best = candidate;
            }
        }
        return best;
    }

    private static Location approachSpot(Player owner, Player target) {
        Vector dir = target.getLocation().toVector().subtract(owner.getLocation().toVector());
        Vector flat = new Vector(dir.getX(), 0d, dir.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            return null;
        }
        flat.normalize();
        Location spot = target.getLocation().clone().subtract(flat.multiply(APPROACH_DISTANCE));
        spot.setY(owner.getLocation().getY());
        return spot;
    }

    private static void faceTowards(Player owner, Player target) {
        Vector dir = target.getLocation().toVector().subtract(owner.getLocation().toVector());
        if (dir.lengthSquared() < 1.0E-6d) {
            return;
        }
        Location look = owner.getLocation().clone();
        look.setDirection(dir);
        owner.teleport(look);
    }

    public boolean isUnlocked() {
        return TekTruth.isUnlocked();
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    // ===== 物品外观 =====

    /** 构建技能物品，解锁时将基类名称逐字彩虹化并附加附魔光效，保留状态后缀。 */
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
        if (canUse() && isUnlocked()) {
            Component baseName = meta.displayName() != null ? meta.displayName() : getDisplayName();
            meta.displayName(TekRainbow.animated(baseName, rainbowPhase));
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

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }
}
