package com.shadowHunterRolesPlugin.roleComponent.custom.raven.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenAirMobilityPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenFloatingTextComponent;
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
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * 「林晨霜」一技能「升空突袭」，在 0.2 秒内沿斜上方突进并对路径敌人造成单次 10 点物理、3 到 6 点特殊值伤害，结束时按空中状态进入或刷新浮空。
 * <p>地面形态突进 7 格并附带击退，落地后才结算 8 秒冷却且待落地期间图标显示为结构空位。浮空形态向前 4 格、向上 2 格且立即进入冷却。
 */
public class RavenSkyStrikeSkill extends Skill {

    public static final String ID = "raven_sky_strike_skill";

    public static final int COOLDOWN_TICKS = 160;

    private static final int ENERGY_COST = 0;

    public static final int DASH_TICKS = 4;

    public static final double DASH_DISTANCE = 7.0d;

    public static final double DASH_ELEVATION_DEGREES = 45.0d;

    public static final double HOVER_DASH_FORWARD = 4.0d;
    public static final double HOVER_DASH_UP = 2.0d;

    public static final double PATH_SAMPLE_STEP = 0.5d;

    public static final double PATH_RADIUS = 2.0d;

    public static final double PATH_PHYSICAL_DAMAGE = 10d;

    public static final int PATH_SANTE_MIN = 3;
    public static final int PATH_SANTE_MAX = 6;

    public static final double PATH_KNOCKBACK = 1.5d;

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private FactionComponent faction;
    private RavenAirMobilityPassive flight;

    private RavenFloatingTextComponent voice;
    private HotbarRenderComponent render;

    private final Random random = new Random();

    // ===== 运行期状态 =====

    private boolean awaitingLanding;

    private int dashRemaining;

    private Location dashOrigin;

    private Location dashTarget;

    private Vector dashStep = new Vector();

    private boolean hoverForm;

    private boolean immediateCooldown;

    public RavenSkyStrikeSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<RavenSkyStrikeSkill> {

        public Specification() {
            super(Component.text("升空突袭"),
                    List.of(
                            Component.text("启动「绝影」义腿变形机构，向斜上方 0.2 秒内突进 7 格（身下 1.5 格内需有方块）"),
                            Component.text("浮空机动中使用：向视角斜上方 0.2 秒内突进（向前 4 格、向上 2 格）"),
                            Component.text("对路径上所有敌人造成单次 10 点物理伤害与 3~6 点特殊值伤害"),
                            Component.text("若使用后处于空中，触发并刷新被动「浮空机动」；地面形态对路径敌人附带击退"),
                            Component.text("地面形态冷却 8 秒且落地才开始结算；在空中未结算时图标变为结构空位")
                    ),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.WIND_CHARGE);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(BuffComponent.class).requires(FactionComponent.class)
                    .requires(RavenAirMobilityPassive.class)
                    .requires(RavenFloatingTextComponent.class);
        }

        @Override
        public RavenSkyStrikeSkill create(String id, ComponentServicesPort services) {
            return new RavenSkyStrikeSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        flight = svc().components().get(RavenAirMobilityPassive.class);
        voice = svc().components().get(RavenFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        awaitingLanding = false;
        resetDash();
    }

    @Override
    public void stop() {
        awaitingLanding = false;
        resetDash();
        vitals = null;
        sante = null;
        buff = null;
        faction = null;
        flight = null;
        voice = null;
        render = null;
    }

    private void resetDash() {
        dashRemaining = 0;
        dashOrigin = null;
        dashTarget = null;
        dashStep = new Vector();
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            resetDash();        
            awaitingLanding = false;
            return;
        }
        if (dashRemaining > 0) {
            advanceDash(owner);
            return;
        }
        if (awaitingLanding && flight != null && !flight.isHovering() && flight.canTakeOffHere()) {
            awaitingLanding = false;
            startCooldown();
            if (render != null) {
                render.requestRepaint();     
            }
        }
    }

    /** 逐刻推进突进位移，结束时沿完整路径结算伤害并进入或刷新浮空。 */
    private void advanceDash(Player owner) {
        if (dashOrigin == null || dashOrigin.getWorld() != owner.getWorld()) {
            resetDash();
            return;
        }
        int done = DASH_TICKS - dashRemaining + 1;
        Location next = dashOrigin.clone().add(dashStep.clone().multiply(done));
        owner.teleport(next);
        owner.setFallDistance(0f);      
        RavenVfx.ravenWindBombPath(owner.getWorld(),
                next.clone().subtract(dashStep.clone()),
                next.clone().add(0d, 0.2d, 0d));
        dashRemaining--;
        if (dashRemaining > 0) {
            return;
        }
        Location target = dashTarget != null ? dashTarget : next;
        damageAlongPath(owner, dashOrigin, target);
        resetDash();
        if (flight != null) {
            switch (hoverActionAfterFly(!flight.canTakeOffHere(), flight.isHovering())) {
                case ENTER -> flight.enterHover();
                case REFRESH -> flight.refreshHover();
                case NONE -> {  }
            }
        }
        if (!immediateCooldown) {
            awaitingLanding = true;
        }
        immediateCooldown = false;
        if (render != null) {
            render.requestRepaint();
        }
    }

    // ===== 施放 =====

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (dashRemaining > 0) {
            return;         
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        boolean hovering = flight != null && flight.isHovering();
        hoverForm = hovering;

        Location origin = owner.getLocation();
        Vector step;
        Location target;
        if (hovering) {
            step = hoverDashStep(owner.getEyeLocation().getDirection());
            target = origin.clone().add(step.clone().multiply(DASH_TICKS));
        } else {
            if (flight != null && !flight.canTakeOffHere()) {
                return;
            }
            Vector direction = dashDirection(owner.getEyeLocation().getDirection());
            target = dashDestination(origin, direction, DASH_DISTANCE);
            step = target.toVector().subtract(origin.toVector()).multiply(1d / DASH_TICKS);
        }

        dashOrigin = origin.clone();
        dashTarget = target;
        dashStep = step;
        dashRemaining = DASH_TICKS;
        immediateCooldown = hovering;      

        RavenSound.ravenSkyStrikeLaunchSound(world, origin);
        if (voice != null) {
            voice.saySkill(owner, RavenFloatingTextComponent.MOMENT_SKILL_DASH);
        }
        if (hovering) {
            startCooldown();
        }
        advanceDash(owner);     
    }

    /** 沿突进线段采样并对去重后的敌对玩家结算伤害与地面形态击退。 */
    private void damageAlongPath(Player owner, Location from, Location to) {
        if (from == null || to == null) {
            return;
        }
        World world = from.getWorld();
        if (world == null || vitals == null) {
            return;
        }
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 1.0E-4d) {
            return;
        }
        int steps = Math.max(1, (int) Math.ceil(length / PATH_SAMPLE_STEP));
        Set<UUID> alreadyHit = new HashSet<>();
        for (int i = 0; i <= steps; i++) {
            Location point = from.clone().add(delta.clone().multiply(i / (double) steps));
            for (Player victim : world.getNearbyPlayers(point, PATH_RADIUS)) {
                if (victim == null || victim.equals(owner) || !isAlive(victim) || !isHostile(victim)) {
                    continue;
                }
                if (!alreadyHit.add(victim.getUniqueId())) {
                    continue;
                }
                double knockback = pathKnockback(hoverForm);
                if (knockback > 0d) {
                    vitals.physicalDamage(victim, owner, PATH_PHYSICAL_DAMAGE, knockback);
                } else {
                    vitals.physicalDamage(victim, owner, PATH_PHYSICAL_DAMAGE);
                }
                if (sante != null) {
                    sante.decreaseSanTE(victim.getUniqueId(),
                            rollInclusive(random, PATH_SANTE_MIN, PATH_SANTE_MAX));
                }
                victim.setNoDamageTicks(0);
                Location chest = victim.getLocation().clone().add(0d, 1d, 0d);
                RavenVfx.ravenWindBombHit(world, chest);
                RavenSound.ravenSkyStrikeHitSound(world, chest);
            }
        }
    }

    // ===== 外观 =====

    /** 构建技能物品，地面待落地期间切换为结构空位并附魔发光，换材质后重写识别键。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (!awaitingLanding || isCoolingDown()) {
            return stack;
        }
        stack.setType(Material.STRUCTURE_VOID);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(getDisplayName().color(NamedTextColor.GRAY).decorate(TextDecoration.BOLD)
                .append(Component.text(" 待落地").color(NamedTextColor.GRAY).decorate(TextDecoration.BOLD)));
        meta.setEnchantmentGlintOverride(Boolean.TRUE);
        meta.getPersistentDataContainer().set(identifyKey(), PersistentDataType.STRING, getId());
        stack.setItemMeta(meta);
        return stack;
    }

    @Override
    protected boolean canUse() {
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }

    // ===== 状态读口 =====

    public boolean awaitingLanding() {
        return awaitingLanding;
    }

    public void settleImmediately() {
        awaitingLanding = false;
        stopCooldown();
        if (render != null) {
            render.requestRepaint();
        }
    }

    // ===== 纯函数 =====

    /** 计算地面形态的水平视线叠加 45 度仰角突进方向。 */
    public static Vector dashDirection(Vector look) {
        Vector flat = horizontalOf(look);
        double radians = Math.toRadians(DASH_ELEVATION_DEGREES);
        double horizontal = Math.cos(radians);
        double vertical = Math.sin(radians);
        return new Vector(flat.getX() * horizontal, vertical, flat.getZ() * horizontal).normalize();
    }

    /** 计算浮空形态分 4 刻完成的向前 4 格、向上 2 格单刻位移。 */
    public static Vector hoverDashStep(Vector look) {
        Vector flat = horizontalOf(look);
        return new Vector(flat.getX() * HOVER_DASH_FORWARD / DASH_TICKS,
                HOVER_DASH_UP / DASH_TICKS,
                flat.getZ() * HOVER_DASH_FORWARD / DASH_TICKS);
    }

    private static Vector horizontalOf(Vector look) {
        Vector flat = look == null ? new Vector(0d, 0d, 1d) : new Vector(look.getX(), 0d, look.getZ());
        if (flat.lengthSquared() < 1.0E-9d) {
            flat = new Vector(0d, 0d, 1d);
        }
        return flat.normalize();
    }

    /** 返回路径击退强度，地面形态为 {@value #PATH_KNOCKBACK}，浮空形态为 0。 */
    public static double pathKnockback(boolean hovering) {
        return hovering ? 0d : PATH_KNOCKBACK;
    }

    /** 施放收尾对浮空状态的处理动作。 */
    public enum HoverAction {
        NONE,
        ENTER,
        REFRESH
    }

    /** 根据位移结束后的空中与悬停状态决定进入浮空、刷新浮空或不做处理。 */
    public static HoverAction hoverActionAfterFly(boolean airborne, boolean currentlyHovering) {
        if (!airborne) {
            return HoverAction.NONE;
        }
        return currentlyHovering ? HoverAction.REFRESH : HoverAction.ENTER;
    }

    public static int rollInclusive(Random random, int min, int max) {
        if (random == null || max <= min) {
            return min;
        }
        return min + random.nextInt(max - min + 1);
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    private boolean isHostile(Player player) {
        return faction == null || faction.isHostileTo(player.getUniqueId());
    }

    private static Location dashDestination(Location origin, Vector direction, double distance) {
        if (origin == null || origin.getWorld() == null || direction == null) {
            return origin;
        }
        Vector unit = direction.clone();
        if (unit.lengthSquared() < 1.0E-9d) {
            return origin;
        }
        unit.normalize();
        Location best = origin.clone();
        for (double t = 0.5d; t <= distance + 1.0E-6d; t += 0.5d) {
            Location candidate = origin.clone().add(unit.clone().multiply(t));
            if (isPassable(candidate)) {
                best = candidate;
            }
        }
        return best;
    }

    private static boolean isPassable(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Block feet = at.getBlock();
        Block head = at.clone().add(0d, 1d, 0d).getBlock();
        return feet.isPassable() && head.isPassable();
    }
}
