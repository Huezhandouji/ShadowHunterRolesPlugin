package com.shadowHunterRolesPlugin.roleComponent.custom.matina.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.MatinaRageVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaKuangPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaFloatingTextComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * 「马提娜」二技能「远程医疗红石」，召唤以爱心粒子呈现的无人机（持续 15 秒），支持紧密跟随、派出直线巡航与召回三种模式。
 * <p>派出时优先跟随 8 格内敌对目标并在其头顶悬停，每秒对半径 5 格内友方（含自己）治疗 4 点生命并加 1 点狂暴，对敌方施加 1 秒中毒 III，技能结束后进入 20 秒冷却。
 */
public class MatinaRedstoneDroneSkill extends Skill implements OperationProvider {

    public static final String ID = "matina_skill_redstoneDrone";

    private static final int COOLDOWN_TICKS = 400;

    private static final int ENERGY_COST = 20;

    private static final int DRONE_DURATION_TICKS = 300;

    private static final double TICKS_PER_SECOND = 20d;

    private static final double FOLLOW_RADIUS = 8.0d;

    private static final double PULSE_RADIUS = 5.0d;

    private static final double PULSE_HEAL = 4.0d;

    private static final int PULSE_POISON_TICKS = 20;

    private static final int PULSE_POISON_AMPLIFIER = 2;

    static final double SPEED_DISPATCH = 8.0d;

    static final double SPEED_ASSIST = 16.0d;

    private static final double MAX_LEASH_DISTANCE = 50.0d;

    private static final double TARGET_HOVER_HEIGHT = 2.5d;

    private static final double ARRIVE_DISTANCE = 1.2d;

    private static final double VIEW_RIGHT_OFFSET = 0.95d;

    private static final double VIEW_UP_OFFSET = 0.85d;

    private static final double VIEW_FORWARD_OFFSET = 1.2d;

    private static final float SUMMON_PITCH = 1.8f;

    private static final Material DISPATCH_ICON = Material.REDSTONE;

    private static final Material RECALL_ICON = Material.SUGAR;

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private BuffComponent buff;
    private SanTEComponent sante;
    private MatinaKuangPassive kuang;
    private MatinaFloatingTextComponent floatingText;

    // ===== 运行期状态 =====

    /** 无人机运行模式，分别为视角右上角紧密跟随、直线派出与飞回召回。 */
    private enum Mode { FOLLOW_CLOSE, DISPATCH, RECALL }

    private boolean active;

    private Mode mode = Mode.FOLLOW_CLOSE;

    private int ageTicks;

    private double stepBudget;

    private double phase;

    /** 派出瞬间采样的水平朝向快照，后续飞行不再随玩家转头改变航向。 */
    private final Vector dispatchDirection = new Vector(0d, 0d, 1d);

    private double x;
    private double y;
    private double z;

    public MatinaRedstoneDroneSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<MatinaRedstoneDroneSkill> {

        public Specification() {
            super(Component.text("远程医疗·红石"),
                    List.of(Component.text("释放无人机：贴着视角持续跟随"),
                            Component.text("再次按下向前飞出（红石粉=派出、白糖=召回）"),
                            Component.text("每秒治疗 5 格内同阵营（含自己）4 点生命；对敌方每秒施加 1 秒中毒 III"),
                            Component.text("持续 15 秒")),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.REDSTONE);
            requires(VitalsComponent.class).requires(EnergyComponent.class)
                    .requires(BuffComponent.class).requires(SanTEComponent.class)
                    .requires(MatinaKuangPassive.class)
                    .requires(MatinaFloatingTextComponent.class).requires(FactionComponent.class);
        }

        @Override
        public MatinaRedstoneDroneSkill create(String id, ComponentServicesPort services) {
            return new MatinaRedstoneDroneSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        kuang = svc().components().get(MatinaKuangPassive.class);
        floatingText = svc().components().get(MatinaFloatingTextComponent.class);
    }

    // ===== 施放与模式切换 =====

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || buff == null || !buff.canCastSkill()) {
            return;
        }

        if (active) {
            toggleMode(owner);
            return;
        }

        if (isCoolingDown()) {
            return;
        }
        if (energy != null && !energy.tryConsume(ENERGY_COST)) {
            return;
        }

        if (floatingText != null) {
            floatingText.onCast(owner);
        }

        Location spawn = recallAnchor(owner);
        x = spawn.getX();
        y = spawn.getY();
        z = spawn.getZ();
        active = true;
        mode = Mode.FOLLOW_CLOSE;
        ageTicks = 0;
        stepBudget = 0d;
        phase = 0d;

        World world = owner.getWorld();
        if (world != null) {
            world.playSound(owner.getLocation(), Sound.ENTITY_ALLAY_ITEM_GIVEN, 1f, SUMMON_PITCH);
            MatinaRageVfx.hearts(world, spawn, 6, 0.3d);
        }
    }

    /** 在紧密跟随与派出之间切换模式，召回途中忽略按键。 */
    private void toggleMode(Player owner) {
        if (mode == Mode.RECALL) {
            return;
        }
        mode = mode == Mode.DISPATCH ? Mode.RECALL : Mode.DISPATCH;
        if (mode == Mode.DISPATCH) {
            snapshotForward(owner);
        }
        stepBudget = 0d;
        World world = owner.getWorld();
        if (world != null) {
            world.playSound(owner.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f,
                    mode == Mode.DISPATCH ? 1.6f : 0.8f);
        }
    }

    /** 采样玩家当前水平视线作为派出方向快照，竖直朝向时兜底为水平朝向或 {@code +Z}。 */
    private void snapshotForward(Player owner) {
        Vector look = owner.getEyeLocation().getDirection();
        Vector flat = new Vector(look.getX(), 0d, look.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            Vector body = owner.getLocation().getDirection();
            flat = new Vector(body.getX(), 0d, body.getZ());
        }
        if (flat.lengthSquared() < 1.0E-6d) {
            flat = new Vector(0d, 0d, 1d);
        }
        dispatchDirection.copy(flat.normalize());
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        if (!active) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            endDrone(true);
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            endDrone(true);
            return;
        }

        ageTicks++;
        if (ageTicks >= DRONE_DURATION_TICKS) {
            world.playSound(owner.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.9f, 1.4f);
            endDrone(false);
            return;
        }

        Player target = nearestTrackable(new Location(world, x, y, z), owner);

        if (mode == Mode.FOLLOW_CLOSE) {
            pinToView(owner);
        } else {
            Location here = new Location(world, x, y, z);
            Location aim = flightAim(owner, target, here);
            double speed = (mode == Mode.RECALL || target != null) ? SPEED_ASSIST : SPEED_DISPATCH;
            stepBudget += speed / TICKS_PER_SECOND;
            if (stepBudget >= 1d) {
                stepBudget -= 1d;
                step(aim, here);
            }
            if (mode == Mode.RECALL && arrivedAt(new Location(world, x, y, z), recallAnchor(owner))) {
                mode = Mode.FOLLOW_CLOSE;
            }
        }

        Location current = new Location(world, x, y, z);
        if (sameWorld(current, owner.getLocation())
                && current.distance(owner.getLocation()) > MAX_LEASH_DISTANCE) {
            mode = Mode.RECALL;
        }

        if (ageTicks % 20 == 0) {
            pulse(owner, world, current);
        }

        phase += 0.45d;
        MatinaRageVfx.drone(world, current, mode == Mode.DISPATCH, phase);
    }

    /** 将无人机直接固定到玩家视角右上角，不受距离与碰撞限制。 */
    private void pinToView(Player owner) {
        Location view = recallAnchor(owner);
        if (view == null) {
            return;
        }
        x = view.getX();
        y = view.getY();
        z = view.getZ();
    }

    private Location recallAnchor(Player owner) {
        Location view = MatinaRageVfx.viewOffset(owner, VIEW_RIGHT_OFFSET, VIEW_UP_OFFSET,
                VIEW_FORWARD_OFFSET);
        return view != null ? view : owner.getEyeLocation().clone();
    }

    /** 计算派出或召回模式下的本刻飞行目标点。 */
    private Location flightAim(Player owner, Player target, Location here) {
        if (mode == Mode.RECALL) {
            return recallAnchor(owner);
        }
        if (target != null) {
            return hoverAnchor(target);
        }
        return here.clone().add(dispatchDirection.clone().multiply(1d));
    }

    private static Location hoverAnchor(Player target) {
        return target.getLocation().clone().add(0d, TARGET_HOVER_HEIGHT, 0d);
    }

    private void step(Location aim, Location here) {
        Vector delta = aim.toVector().subtract(here.toVector());
        if (delta.lengthSquared() < 1.0E-6d) {
            return;
        }
        Vector unit = delta.clone().normalize();
        Location next = here.clone().add(unit);

        if (isSolid(next)) {
            mode = Mode.RECALL;
            return;
        }
        x = next.getX();
        y = next.getY();
        z = next.getZ();
    }

    private static boolean isSolid(Location at) {
        Block block = at.getBlock();
        return block.getBoundingBox().getVolume() > 0.0d;
    }

    private static boolean arrivedAt(Location current, Location anchor) {
        if (!sameWorld(current, anchor)) {
            return false;
        }
        return current.distance(anchor) <= ARRIVE_DISTANCE;
    }

    private static boolean sameWorld(Location a, Location b) {
        return a != null && b != null && a.getWorld() != null && a.getWorld() == b.getWorld();
    }

    /** 执行每秒脉冲，治疗半径 5 格内友方（含自己）并对敌方施加中毒 III。 */
    private void pulse(Player owner, World world, Location center) {
        int healed = 0;
        for (Player candidate : center.getNearbyPlayers(PULSE_RADIUS)) {
            if (candidate == null || !isAlive(candidate)) {
                continue;
            }
            boolean self = candidate.equals(owner);
            boolean hostile = !self
                    && svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId());
            if (!isHealTarget(self, hostile)) {
                candidate.addPotionEffect(
                        PotionEffectType.POISON.createEffect(PULSE_POISON_TICKS, PULSE_POISON_AMPLIFIER));
                MatinaRageVfx.villagerAngry(world, candidate.getLocation().clone().add(0d, 1.8d, 0d));
                MatinaRageVfx.purpleRising(world, candidate.getLocation().clone(), 1.4d, phase, 8);
            } else {
                if (vitals == null) {
                    continue;
                }
                vitals.heal(candidate, PULSE_HEAL);
                MatinaRageVfx.hearts(world, candidate.getLocation().clone().add(0d, 2.2d, 0d), 3, 0.35d);
                MatinaRageVfx.boneMeal(world, candidate.getLocation().clone().add(0d, 1.0d, 0d));
                world.playSound(candidate.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.8f);
                healed++;
            }
        }
        if (healed > 0 && kuang != null) {
            kuang.addKuang(healed);
        }
        if (healed == 0) {
            MatinaRageVfx.hearts(world, center, 1, 0.15d);
        }
    }

    /** 判断候选玩家是否应作为治疗目标，施法者自身恒为治疗。 */
    public static boolean isHealTarget(boolean self, boolean hostile) {
        return self || !hostile;
    }

    /** 以无人机自身坐标为圆心搜索 8 格内最近的可追踪玩家，优先选择敌对目标。 */
    private Player nearestTrackable(Location center, Player owner) {
        if (center == null || center.getWorld() == null) {
            return null;
        }
        List<Player> hostiles = new ArrayList<>();
        List<Player> friendlies = new ArrayList<>();
        for (Player candidate : center.getNearbyPlayers(FOLLOW_RADIUS)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                hostiles.add(candidate);
            } else {
                friendlies.add(candidate);
            }
        }
        Player best = nearest(center, hostiles);
        return best != null ? best : nearest(center, friendlies);
    }

    private static Player nearest(Location center, List<Player> candidates) {
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player candidate : candidates) {
            double distance = candidate.getLocation().distanceSquared(center);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    /** 结束无人机并清理状态，非静默结束时启动冷却。 */
    private void endDrone(boolean silent) {
        active = false;
        mode = Mode.FOLLOW_CLOSE;
        ageTicks = 0;
        stepBudget = 0d;
        startCooldown();
        if (!silent) {
            Player owner = svc().self().player();
            if (owner != null) {
                World world = owner.getWorld();
                if (world != null) {
                    MatinaRageVfx.hearts(world, owner.getLocation().clone().add(0d, 1.2d, 0d), 4, 0.3d);
                }
            }
        }
    }

    @Override
    public void stop() {
        active = false;
        mode = Mode.FOLLOW_CLOSE;
        ageTicks = 0;
        stepBudget = 0d;
        phase = 0d;
    }

    // ===== 状态读口与外观 =====

    public boolean droneActive() {
        return active;
    }

    public boolean droneDispatched() {
        return mode == Mode.DISPATCH;
    }

    public boolean droneReturning() {
        return mode == Mode.RECALL;
    }

    public boolean droneFollowingClosely() {
        return mode == Mode.FOLLOW_CLOSE;
    }

    public int droneAgeTicks() {
        return ageTicks;
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    /** 在役期间返回足够释放的能量值，避免能量下降导致图标切换为缺能状态。 */
    @Override
    protected int currentEnergy() {
        if (active) {
            return getEnergyCost();
        }
        return energy != null ? energy.current() : getEnergyCost();
    }

    // ===== 物品外观 =====

    /** 构建技能物品，在役时按模式切换红石粉或白糖材质并常亮光效，缺能时同样附带光效以区分冷却。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        if (active) {
            if (canUse()) {
                stack.setType(mode == Mode.DISPATCH ? DISPATCH_ICON : RECALL_ICON);
            }
            meta = stack.getItemMeta();
            if (meta == null) {
                return stack;
            }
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

    // ===== 操作面 =====

    /** 组件操作面，支持 {@code state} 查询与 {@code toggle} 模式切换。 */
    @Override
    public String onOperationCommand(String payload) {
        if (payload == null) {
            return null;
        }
        String[] tokens = payload.trim().split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) {
            return null;
        }
        switch (tokens[0]) {
            case "state" -> {
                return tokens.length == 1 ? stateText() : null;
            }
            case "toggle" -> {
                if (tokens.length != 1) {
                    return null;
                }
                Player owner = svc().self().player();
                if (owner == null || !active) {
                    return null;
                }
                toggleMode(owner);
                return stateText();
            }
            default -> {
                return null;
            }
        }
    }

    private String stateText() {
        return "active=" + active
                + " mode=" + mode.name().toLowerCase(java.util.Locale.ROOT)
                + " age=" + ageTicks
                + " pos=" + String.format(java.util.Locale.ROOT, "%.2f,%.2f,%.2f", x, y, z);
    }
}
