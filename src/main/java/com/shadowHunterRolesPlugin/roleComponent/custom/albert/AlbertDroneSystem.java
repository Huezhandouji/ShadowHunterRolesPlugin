package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * 艾尔伯特的核心被动「高斯无人机编队系统」，统一管理高斯无人机、哨戒无人机、自杀式无人机与诱饵。
 * <p>编队最多 4 架高斯无人机，同时作为主动防御层数抵消受伤与附近投射物，并提供编队光环与统一 ActionBar 显示。
 */
public class AlbertDroneSystem extends PassiveSkill {

    public static final String ID = "albert_passive_droneSystem";

    // ===== 高斯无人机 =====

    public static final int MAX_DRONES = 4;

    public static final int LAUNCH_INTERVAL_TICKS = 120;

    public static final int LAUNCH_GATE_TICKS = 14;

    public static final double ATTACK_RADIUS = 3.0d;

    public static final double SPEED_PER_TICK = 15.0d / 20d;

    public static final int OUTBOUND_TIMEOUT_TICKS = 40;

    private static final double ARRIVE_EPSILON = 0.55d;

    public static final double BASE_SEARCH_RANGE = 15.0d;

    public static final double ASSEMBLE_SEARCH_RANGE = 25.0d;

    public static final double OVERLOAD_SEARCH_RANGE = 30.0d;

    public static final double DRONE_PHYSICAL_DAMAGE = 6d;
    public static final int DRONE_SANTE_DAMAGE = 4;
    public static final double DRONE_TRUE_DAMAGE = 1d;

    public static final double FOCUS_BONUS_SOUL_DAMAGE = 2d;

    public static final int FOCUS_WINDOW_TICKS = 200;

    public static final int FOCUS_OUTBOUND_TIMEOUT_TICKS = 200;

    public static final double FOCUS_SPEED_MULTIPLIER = 1.5d;

    public static final double FOCUS_RADIUS = 10.0d;

    // ===== 编队光环 =====

    public static final int AMBIENT_SPEED_AMPLIFIER = 1;

    public static final double INVISIBLE_SAFE_RADIUS = 20.0d;

    private static final int AMBIENT_REFRESH_TICKS = 40;

    // ===== 主动防御 =====

    public static final int SHIELD_RESISTANCE_AMPLIFIER = 255;

    public static final int SHIELD_SPEED_AMPLIFIER = 5;

    public static final int SHIELD_SPEED_TICKS = 40;

    public static final double INTERCEPT_RADIUS = 2.6d;

    // ===== 哨戒无人机 =====

    public static final double SENTRY_RADIUS = 10.0d;

    public static final int SENTRY_SLOWNESS_AMPLIFIER = 0;

    private static final int SENTRY_SLOWNESS_TICKS = 40;

    // ===== 自杀式无人机 =====

    public static final int KAMIKAZE_CHARGE_TICKS = 60;

    public static final int KAMIKAZE_LAUNCH_GAP_TICKS = 10;

    public static final int KAMIKAZE_FUSE_TICKS = 20;

    public static final double KAMIKAZE_BLAST_RADIUS = 7.0d;

    public static final double KAMIKAZE_SOUL_DAMAGE = 10d;
    public static final int KAMIKAZE_SANTE_DAMAGE = 10;

    public static final double KAMIKAZE_SELF_HEAL = 8d;

    private static final double KAMIKAZE_SPEED_PER_TICK = 0.9d;

    // ===== 诱饵 =====

    public static final int DECOY_LIFETIME_TICKS = 80;

    public static final double DECOY_TRIGGER_RADIUS = 4.0d;

    public static final double DECOY_PHYSICAL_DAMAGE = 10d;
    public static final int DECOY_SLOWNESS_TICKS = 40;
    public static final int DECOY_SLOWNESS_AMPLIFIER = 2;
    public static final int DECOY_SANTE_MIN = 3;
    public static final int DECOY_SANTE_MAX = 10;

    private static final int HUD_INTERVAL_TICKS = 5;

    // ===== 运行期状态 =====

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private AlbertLockOnPassive lockOn;
    private AlbertFloatingTextComponent floatingText;

    private VitalsComponent.PlayerKilledListener killedEntry;

    private VitalsComponent.DamagedListener damagedEntry;

    private final Random random = new Random();

    private final List<Drone> drones = new ArrayList<>();

    private Sentry sentry;

    private final List<Kamikaze> kamikazes = new ArrayList<>();

    private final List<Decoy> decoys = new ArrayList<>();

    private int lastLaunchTick;

    private int expandedUntilTick;
    private double expandedRange;

    private Location focusCenter;
    private int focusUntilTick;

    private boolean sentryAlarmPending;

    private int lastShieldConsumeTick = -1;

    private boolean cloaked;

    private boolean controlled;

    private double lastHealth = -1d;

    private int ammoCurrent = -1;
    private int ammoMax = -1;

    private int tick;
    private double phase;

    public AlbertDroneSystem(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<AlbertDroneSystem> {

        public Specification() {
            super(Component.text("过度响应协议"),
                    List.of(
                            Component.text("高斯无人机自动跟随，身边有无人机时获得速度 2"),
                            Component.text("周围 20 格没有敌人时获得隐形"),
                            Component.text("无人机主动防御：消耗一层无人机抵消一次攻击，并给予 2 秒速度 6"),
                            Component.text("主动防御期间获得抗性 255")
                    ));
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(BuffComponent.class)
                    .requires(AlbertLockOnPassive.class)
                    .requires(AlbertFloatingTextComponent.class).requires(FactionComponent.class);
        }

        @Override
        public AlbertDroneSystem create(String id, ComponentServicesPort services) {
            return new AlbertDroneSystem(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        lockOn = svc().components().get(AlbertLockOnPassive.class);
        floatingText = svc().components().get(AlbertFloatingTextComponent.class);
        registerDamagedListener();
        registerKillListener();
        lastHealth = -1d;
    }

    @Override
    public void stop() {
        unregisterDamagedListener();
        unregisterKillListener();
        drones.clear();
        kamikazes.clear();
        decoys.clear();
        sentry = null;
        focusCenter = null;
        focusUntilTick = 0;
        expandedUntilTick = 0;
        expandedRange = 0d;
        clearAmbientEffects();
    }

    private void registerDamagedListener() {
        if (damagedEntry != null || vitals == null) {
            return;
        }
        damagedEntry = vitals.addDamagedListener(this, event -> onDamaged(event.source(), event.amount()));
    }

    private void unregisterDamagedListener() {
        if (damagedEntry == null) {
            return;
        }
        if (vitals != null) {
            vitals.removeDamagedListener(damagedEntry);
        }
        damagedEntry = null;
    }

    private void registerKillListener() {
        if (killedEntry != null || vitals == null) {
            return;
        }
        killedEntry = vitals.addPlayerKilledListener(this, event -> {
            Player victim = event.getVictim();
            Player killer = event.getKiller();
            if (victim == null || killer == null || lockOn == null) {
                return;
            }
            if (killer != svc().self().player()) {
                return;
            }
            if (lockOn.consumeMark(victim.getUniqueId())) {
                if (floatingText != null) {
                    floatingText.saySpecial(killer, AlbertFloatingTextComponent.MOMENT_KILL_MARKED);
                }
                deployOne();
            }
        });
    }

    private void unregisterKillListener() {
        if (killedEntry == null) {
            return;
        }
        if (vitals != null) {
            vitals.removePlayerKilledListener(killedEntry);
        }
        killedEntry = null;
    }

    // ===== 编队操作接口 =====

    public int droneCount() {
        return drones.size();
    }

    public int defenseCharges() {
        return drones.size();
    }

    public boolean isFull() {
        return drones.size() >= MAX_DRONES;
    }

    public boolean deployOne() {
        Player owner = svc().self().player();
        if (owner == null || drones.size() >= MAX_DRONES) {
            return false;
        }
        Location dock = AlbertVfx.dockSlot(owner, drones.size());
        Drone drone = new Drone();
        drone.slot = drones.size();
        if (dock != null) {
            drone.x = dock.getX();
            drone.y = dock.getY();
            drone.z = dock.getZ();
        }
        drone.nextLaunchTick = tick;
        drones.add(drone);
        if (drones.size() >= MAX_DRONES && floatingText != null) {
            floatingText.saySpecial(owner, AlbertFloatingTextComponent.MOMENT_FULL);
        }
        return true;
    }

    public boolean removeOne() {
        if (drones.isEmpty()) {
            return false;
        }
        drones.remove(drones.size() - 1);
        return true;
    }

    /** 派出全部待机无人机在 25 格范围内索敌攻击一次，返回后自动恢复原索敌范围。 */
    public void assembleNow() {
        Player owner = svc().self().player();
        World world = owner == null ? null : owner.getWorld();

        double previousRange = expandedRange;
        int previousUntil = expandedUntilTick;
        expandedRange = ASSEMBLE_SEARCH_RANGE;
        expandedUntilTick = tick + 1;
        try {
            if (owner == null || world == null) {
                return;
            }
            for (Drone drone : drones) {
                drone.nextLaunchTick = tick;
                tryLaunch(drone, owner, world, true);
            }
        } finally {
            expandedRange = previousRange;
            expandedUntilTick = previousUntil;
        }
    }

    public double searchRange() {
        return searchRangeFor(BASE_SEARCH_RANGE, expandedRange, tick, expandedUntilTick);
    }

    public static double searchRangeFor(double base, double expanded, int nowTick, int expandedUntilTick) {
        return expandedUntilTick > nowTick ? expanded : base;
    }

    public void overloadRange(int rangeTicks) {
        expandedRange = OVERLOAD_SEARCH_RANGE;
        expandedUntilTick = tick + Math.max(1, rangeTicks);
    }

    public void openFocusWindow(Location center, int ticks) {
        if (center == null) {
            return;
        }
        focusCenter = center.clone();
        focusUntilTick = tick + Math.max(1, ticks);
    }

    public boolean focusActive() {
        return focusCenter != null && focusUntilTick > tick;
    }

    public Location focusCenter() {
        return focusActive() ? focusCenter.clone() : null;
    }

    public boolean deploySentry(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Sentry fresh = new Sentry();
        fresh.x = at.getX();
        fresh.y = at.getY();
        fresh.z = at.getZ();
        fresh.world = at.getWorld();
        sentry = fresh;
        return true;
    }

    public boolean hasSentry() {
        return sentry != null;
    }

    public boolean placeDecoy(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Decoy decoy = new Decoy();
        decoy.x = at.getX();
        decoy.y = at.getY();
        decoy.z = at.getZ();
        decoy.world = at.getWorld();
        decoy.expireTick = tick + DECOY_LIFETIME_TICKS;
        decoys.add(decoy);
        return true;
    }

    public int startOverload() {
        Player owner = svc().self().player();
        int count = drones.size();
        drones.clear();
        if (owner == null || owner.getWorld() == null) {
            return count;
        }
        Location base = owner.getLocation();
        for (int i = 0; i < count; i++) {
            Kamikaze kamikaze = new Kamikaze();
            double angle = 2d * Math.PI * i / Math.max(1, count) + random.nextDouble() * 0.5d;
            double radius = 1.2d;
            kamikaze.x = base.getX() + Math.cos(angle) * radius;
            kamikaze.y = base.getY() + 1.0d;
            kamikaze.z = base.getZ() + Math.sin(angle) * radius;
            kamikaze.world = owner.getWorld();
            kamikaze.state = KamikazeState.CHARGING;
            kamikaze.stateUntilTick = tick + KAMIKAZE_CHARGE_TICKS;
            kamikaze.launchAtTick = tick + KAMIKAZE_CHARGE_TICKS + i * KAMIKAZE_LAUNCH_GAP_TICKS;
            kamikazes.add(kamikaze);
        }
        overloadRange(KAMIKAZE_CHARGE_TICKS + 200);
        return count;
    }

    public boolean overloadBusy() {
        return !kamikazes.isEmpty();
    }

    public void publishAmmo(int current, int max) {
        this.ammoCurrent = current;
        this.ammoMax = max;
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        tick++;
        phase += 0.5d;

        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        if (expandedUntilTick > 0 && expandedUntilTick <= tick) {
            expandedUntilTick = 0;
            expandedRange = 0d;
        }
        if (focusUntilTick > 0 && focusUntilTick <= tick) {
            focusCenter = null;
            focusUntilTick = 0;
        }

        interceptProjectiles(owner);
        refreshAmbient(owner);
        updateControlledEdge(owner);
        highlightFocus(world);
        updateDrones(owner, world);
        updateSentry(owner, world);
        updateKamikazes(owner, world);
        updateDecoys(owner, world);
        if (tick % HUD_INTERVAL_TICKS == 0) {
            publishHud(owner);
        }
    }

    // ===== 无人机飞行与索敌 =====

    private void updateDrones(Player owner, World world) {
        for (int i = 0; i < drones.size(); i++) {
            Drone drone = drones.get(i);
            drone.slot = i;

            if (drone.outbound) {
                stepOutbound(owner, world, drone);
                continue;
            }
            if (drone.returning) {
                if (flyToward(owner, world, drone, dockLocation(owner, i), SPEED_PER_TICK, phase + i)) {
                    drone.returning = false;
                    drone.target = null;
                }
                continue;
            }
            pinToDock(owner, drone);
            if (drone.nextLaunchTick <= tick) {
                tryLaunch(drone, owner, world, false);
            }
            AlbertVfx.diamondGaussDrone(world, droneLocation(world, drone));
        }
    }

    private boolean canLaunchNow() {
        int gate = focusActive()
                ? Math.max(1, (int) Math.round(LAUNCH_GATE_TICKS / FOCUS_SPEED_MULTIPLIER))
                : LAUNCH_GATE_TICKS;
        return tick - lastLaunchTick >= gate;
    }

    private boolean tryLaunch(Drone drone, Player owner, World world, boolean ignoreGate) {
        if (owner == null || world == null) {
            return false;
        }
        if (!ignoreGate && !canLaunchNow()) {
            return false;
        }
        Location from = AlbertVfx.dockSlot(owner, drone.slot);
        if (from != null) {
            drone.x = from.getX();
            drone.y = from.getY();
            drone.z = from.getZ();
        }
        Location here = droneLocation(world, drone);
        Player target = pickTarget(owner, here);
        if (target == null) {
            return false;
        }
        drone.outbound = true;
        drone.returning = false;
        drone.target = target.getUniqueId();
        drone.outboundStartTick = tick;
        drone.nextLaunchTick = tick + intervalTicks(LAUNCH_INTERVAL_TICKS, focusActive());
        lastLaunchTick = tick;
        AlbertSound.fireworkShootAlbertDroneLaunchSound(world, here);
        return true;
    }

    private int outboundTimeout() {
        return focusActive() ? FOCUS_OUTBOUND_TIMEOUT_TICKS : OUTBOUND_TIMEOUT_TICKS;
    }

    private void stepOutbound(Player owner, World world, Drone drone) {
        Player target = drone.target == null ? null : Bukkit.getPlayer(drone.target);
        boolean targetGone = target == null || !target.isOnline() || target.isDead()
                || target.getWorld() != world;
        if (targetGone) {
            target = pickTarget(owner, droneLocation(world, drone));
            drone.target = target == null ? null : target.getUniqueId();
            if (target == null) {
                beginReturn(drone);
                return;
            }
        }

        Location here = droneLocation(world, drone);
        Location to = target.getLocation().clone().add(0d, 1.0d, 0d);
        if (here.distance(to) <= ATTACK_RADIUS) {
            resolveDroneAttack(owner, world, drone, target, to);
            beginReturn(drone);
            return;
        }
        if (tick - drone.outboundStartTick >= outboundTimeout()) {
            beginReturn(drone);
            return;
        }
        flyToward(owner, world, drone, to, SPEED_PER_TICK, phase + drone.slot);
    }

    private void beginReturn(Drone drone) {
        drone.outbound = false;
        drone.returning = true;
        drone.target = null;
    }

    private void resolveDroneAttack(Player owner, World world, Drone drone, Player target, Location at) {
        if (vitals != null) {
            vitals.physicalDamage(target, owner, DRONE_PHYSICAL_DAMAGE);
        }
        if (sante != null) {
            sante.decreaseSanTE(target.getUniqueId(), DRONE_SANTE_DAMAGE);
        }
        if (vitals != null) {
            vitals.trueDamage(target, owner, DRONE_TRUE_DAMAGE);
            boolean marked = lockOn != null && lockOn.isMarked(target.getUniqueId());
            if (marked) {
                vitals.trueDamage(target, owner, AlbertLockOnPassive.MARK_SOUL_BONUS_DAMAGE);
            }
            if (focusActive()) {
                vitals.trueDamage(target, owner, FOCUS_BONUS_SOUL_DAMAGE);
            }
        }
        target.setNoDamageTicks(0);
        AlbertVfx.hitSparkAlbertGunbladeMelee(world, at);
        AlbertSound.critAlbertDroneImpactSound(world, at);
        if (floatingText != null && (target.isDead() || target.getHealth() <= 0d)) {
            floatingText.saySpecial(owner, AlbertFloatingTextComponent.MOMENT_KILL_DRONE);
        }
    }

    private Player pickTarget(Player owner, Location from) {
        if (from == null || from.getWorld() == null) {
            return null;
        }
        Location focus = focusCenter();

        List<Player> candidates = new ArrayList<>(from.getNearbyPlayers(searchRange()));
        if (focus != null && focus.getWorld() != null) {
            for (Player candidate : focus.getNearbyPlayers(FOCUS_RADIUS)) {
                if (candidate != null && !candidates.contains(candidate)) {
                    candidates.add(candidate);
                }
            }
        }

        Player bestAreaMarked = null;
        double bestAreaMarkedDistance = Double.MAX_VALUE;
        Player bestArea = null;
        double bestAreaDistance = Double.MAX_VALUE;
        Player bestMarked = null;
        double bestMarkedDistance = Double.MAX_VALUE;
        Player bestAny = null;
        double bestAnyDistance = Double.MAX_VALUE;

        for (Player candidate : candidates) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            Location at = candidate.getLocation();
            if (at.getWorld() != from.getWorld()) {
                continue;
            }
            double distance = at.distance(from);
            boolean inArea = focus != null
                    && at.getWorld() == focus.getWorld()
                    && at.distance(focus) <= FOCUS_RADIUS;
            boolean marked = lockOn != null && lockOn.isMarked(candidate.getUniqueId());

            if (inArea) {
                if (distance < bestAreaDistance) {
                    bestAreaDistance = distance;
                    bestArea = candidate;
                }
                if (marked && distance < bestAreaMarkedDistance) {
                    bestAreaMarkedDistance = distance;
                    bestAreaMarked = candidate;
                }
            }
            if (marked && distance < bestMarkedDistance) {
                bestMarkedDistance = distance;
                bestMarked = candidate;
            }
            if (distance < bestAnyDistance) {
                bestAnyDistance = distance;
                bestAny = candidate;
            }
        }

        if (bestAreaMarked != null) {
            return bestAreaMarked;
        }
        if (bestArea != null) {
            return bestArea;
        }
        return bestMarked != null ? bestMarked : bestAny;
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    private void highlightFocus(World world) {
        Location focus = focusCenter();
        if (focus == null || focus.getWorld() != world) {
            return;
        }
        AlbertVfx.highlightAlbertHuntOrder(world, focus, FOCUS_RADIUS, phase);
    }

    // ===== 哨戒、自杀机与诱饵 =====

    private void updateSentry(Player owner, World world) {
        if (sentry == null) {
            return;
        }
        if (sentry.world == null || sentry.world != world || !sentry.world.isChunkLoaded(
                ((int) Math.floor(sentry.x)) >> 4, ((int) Math.floor(sentry.z)) >> 4)) {
            sentry = null;
            return;
        }
        Location center = new Location(sentry.world, sentry.x, sentry.y, sentry.z);
        AlbertVfx.sentryAlbertAssemble(sentry.world, center, phase);

        boolean intruder = false;
        for (Player candidate : center.getNearbyPlayers(SENTRY_RADIUS)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            intruder = true;
            candidate.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                    SENTRY_SLOWNESS_TICKS, SENTRY_SLOWNESS_AMPLIFIER, true, false, false));
            if (tick % 20 == 0) {
                AlbertVfx.alarmAlbertSentry(sentry.world,
                        candidate.getLocation().clone().add(0d, 0.2d, 0d));
            }
        }
        if (intruder && tick % 20 == 0) {
            sentryAlarmPending = true;
            AlbertSound.bellAlbertSentryAlarmSound(sentry.world, center.clone().add(0d, 1.2d, 0d));
        }
    }

    private void updateKamikazes(Player owner, World world) {
        if (kamikazes.isEmpty()) {
            return;
        }
        kamikazes.removeIf(k -> k.world != world);
        for (int i = kamikazes.size() - 1; i >= 0; i--) {
            Kamikaze k = kamikazes.get(i);
            Location here = new Location(k.world, k.x, k.y, k.z);

            switch (k.state) {
                case CHARGING -> {
                    double progress = 1d - Math.max(0d, (k.stateUntilTick - tick))
                            / (double) KAMIKAZE_CHARGE_TICKS;
                    AlbertVfx.chargeAlbertOverload(k.world, here, progress);
                    AlbertVfx.diamondKamikazeDrone(k.world, here.clone().add(0d, 0.6d, 0d));
                    if (tick >= k.stateUntilTick) {
                        k.state = KamikazeState.WAITING;
                        AlbertSound.witherChargeAlbertKamikazeChargeSound(k.world, here);
                    }
                }
                case WAITING -> {
                    AlbertVfx.diamondKamikazeDrone(k.world, here.clone().add(0d, 0.6d, 0d));
                    if (tick >= k.launchAtTick) {
                        Player picked = pickTargetFor(k.world, here);
                        k.target = picked == null ? null : picked.getUniqueId();
                        k.state = KamikazeState.OUTBOUND;
                    }
                }
                case OUTBOUND -> {
                    AlbertVfx.diamondKamikazeDrone(k.world, here.clone().add(0d, 0.6d, 0d));
                    Player target = k.target == null ? null : Bukkit.getPlayer(k.target);
                    if (target == null || !isAlive(target) || target.getWorld() != k.world) {
                        Player picked = pickTargetFor(k.world, here);
                        k.target = picked == null ? null : picked.getUniqueId();
                        target = picked;
                        if (target == null) {
                            kamikazes.remove(i);
                            continue;
                        }
                    }
                    Location to = target.getLocation().clone().add(0d, 1.0d, 0d);
                    if (here.distance(to) <= 1.4d) {
                        k.state = KamikazeState.FUSE;
                        k.stateUntilTick = tick + KAMIKAZE_FUSE_TICKS;
                        break;
                    }
                    moveToward(k, to, KAMIKAZE_SPEED_PER_TICK);
                }
                case FUSE -> {
                    AlbertVfx.chargeAlbertOverload(k.world, here, 0.6d);
                    AlbertVfx.diamondKamikazeDrone(k.world, here.clone().add(0d, 0.6d, 0d));
                    if (tick >= k.stateUntilTick) {
                        explodeKamikaze(owner, k, here);
                        kamikazes.remove(i);
                    }
                }
            }
        }
    }

    private Player pickTargetFor(World world, Location from) {
        Player owner = svc().self().player();
        if (owner == null) {
            return null;
        }
        return pickTarget(owner, from);
    }

    private void explodeKamikaze(Player owner, Kamikaze k, Location at) {
        AlbertVfx.explodeAlbertKamikaze(k.world, at);
        AlbertSound.dragonFireballAlbertKamikazeExplodeSound(k.world, at);
        int hits = 0;
        for (Player candidate : at.getNearbyPlayers(KAMIKAZE_BLAST_RADIUS)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            if (vitals != null) {
                vitals.trueDamage(candidate, owner, KAMIKAZE_SOUL_DAMAGE);
            }
            if (sante != null) {
                sante.decreaseSanTE(candidate.getUniqueId(), KAMIKAZE_SANTE_DAMAGE);
            }
            candidate.setNoDamageTicks(0);
            hits++;
        }
        if (hits > 0 && vitals != null && owner.isOnline()) {
            vitals.heal(owner, KAMIKAZE_SELF_HEAL);
        }
    }

    private void updateDecoys(Player owner, World world) {
        if (decoys.isEmpty()) {
            return;
        }
        decoys.removeIf(d -> d.world != world);
        for (int i = decoys.size() - 1; i >= 0; i--) {
            Decoy decoy = decoys.get(i);
            Location at = new Location(decoy.world, decoy.x, decoy.y, decoy.z);
            AlbertVfx.diamondDecoyGround(decoy.world, at);

            boolean triggered = false;
            for (Player candidate : at.getNearbyPlayers(DECOY_TRIGGER_RADIUS)) {
                if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                    continue;
                }
                if (svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                    triggered = true;
                    break;
                }
            }
            if (triggered) {
                explodeDecoy(owner, decoy, at);
                decoys.remove(i);
                continue;
            }
            if (tick >= decoy.expireTick) {
                decoys.remove(i);
            }
        }
    }

    private void explodeDecoy(Player owner, Decoy decoy, Location at) {
        AlbertVfx.explodeAlbertDecoy(decoy.world, at);
        AlbertSound.explodeAlbertDecoySound(decoy.world, at);
        for (Player candidate : at.getNearbyPlayers(DECOY_TRIGGER_RADIUS)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            if (vitals != null) {
                vitals.physicalDamage(candidate, owner, DECOY_PHYSICAL_DAMAGE);
            }
            candidate.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                    DECOY_SLOWNESS_TICKS, DECOY_SLOWNESS_AMPLIFIER, true, false, false));
            if (sante != null) {
                sante.decreaseSanTE(candidate.getUniqueId(),
                        DECOY_SANTE_MIN + random.nextInt(DECOY_SANTE_MAX - DECOY_SANTE_MIN + 1));
            }
            candidate.setNoDamageTicks(0);
        }
    }

    // ===== 主动防御与光环 =====

    private void onDamaged(Player source, double amount) {
        if (drones.isEmpty()) {
            return;
        }
        if (lastShieldConsumeTick == tick) {
            return;
        }
        lastShieldConsumeTick = tick;
        consumeShieldLayer("hit");
    }

    private void consumeShieldLayer(String cause) {
        Player owner = svc().self().player();
        if (owner == null || drones.isEmpty()) {
            return;
        }
        Drone removed = drones.remove(drones.size() - 1);
        World world = owner.getWorld();
        if (world != null) {
            Location at = new Location(world, removed.x, removed.y, removed.z);
            AlbertVfx.shatterAlbertDrone(world, at);
            AlbertVfx.shieldBurstAlbertOverResponse(world, owner.getLocation().clone().add(0d, 1.1d, 0d));
            AlbertSound.glassBreakAlbertDroneDownSound(world, at);
            AlbertSound.shieldBlockAlbertOverResponseSound(world, owner.getLocation());
        }
        owner.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,
                SHIELD_SPEED_TICKS, SHIELD_SPEED_AMPLIFIER, true, false, false));
        if (floatingText != null) {
            floatingText.saySpecial(owner, AlbertFloatingTextComponent.MOMENT_SHIELD);
            if (drones.isEmpty()) {
                floatingText.saySpecial(owner, AlbertFloatingTextComponent.MOMENT_NO_DRONE);
            }
        }
    }

    private void interceptProjectiles(Player owner) {
        if (drones.isEmpty()) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        Location center = owner.getLocation().clone().add(0d, 1.0d, 0d);
        for (Entity entity : world.getNearbyEntities(center, INTERCEPT_RADIUS, INTERCEPT_RADIUS,
                INTERCEPT_RADIUS)) {
            if (!(entity instanceof Projectile projectile)) {
                continue;
            }
            if (projectile.getShooter() == owner) {
                continue;
            }
            projectile.remove();
            lastShieldConsumeTick = tick;
            consumeShieldLayer("intercept");
            return;
        }
    }

    private void refreshAmbient(Player owner) {
        if (drones.isEmpty()) {
            clearAmbientEffects();
            return;
        }
        owner.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,
                AMBIENT_REFRESH_TICKS, AMBIENT_SPEED_AMPLIFIER, true, false, false));
        owner.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,
                AMBIENT_REFRESH_TICKS, SHIELD_RESISTANCE_AMPLIFIER, true, false, false));

        World world = owner.getWorld();
        boolean safe = true;
        if (world != null) {
            Location at = owner.getLocation();
            for (Player candidate : at.getNearbyPlayers(INVISIBLE_SAFE_RADIUS)) {
                if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                    continue;
                }
                if (svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                    safe = false;
                    break;
                }
            }
        }
        if (safe) {
            owner.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                    AMBIENT_REFRESH_TICKS, 0, true, false, false));
            if (!cloaked && floatingText != null) {
                floatingText.saySpecial(owner, AlbertFloatingTextComponent.MOMENT_CLOAK);
            }
            cloaked = true;
        } else {
            owner.removePotionEffect(PotionEffectType.INVISIBILITY);
            cloaked = false;
        }
    }

    private void updateControlledEdge(Player owner) {
        if (buff == null) {
            return;
        }
        boolean nowControlled = buff.has(BuffType.STUN) || buff.has(BuffType.SILENCE);
        if (nowControlled && !controlled && floatingText != null) {
            floatingText.saySpecial(owner, AlbertFloatingTextComponent.MOMENT_CONTROLLED);
        }
        controlled = nowControlled;
    }

    private void clearAmbientEffects() {
        Player owner = svc().self().player();
        if (owner == null) {
            return;
        }
        owner.removePotionEffect(PotionEffectType.RESISTANCE);
        owner.removePotionEffect(PotionEffectType.INVISIBILITY);
    }

    // ===== HUD 与几何工具 =====

    private void publishHud(Player owner) {
        Component line = Component.empty();
        boolean any = false;

        if (ammoMax > 0) {
            int current = Math.max(0, Math.min(ammoCurrent, ammoMax));
            line = line.append(Component.text("弹药 ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(current + "/" + ammoMax,
                            current > 0 ? NamedTextColor.WHITE : NamedTextColor.RED));
            any = true;
        }
        if (!drones.isEmpty()) {
            if (any) {
                line = line.append(Component.text("   ", NamedTextColor.DARK_GRAY));
            }
            line = line.append(Component.text("主动防御 ", NamedTextColor.DARK_PURPLE))
                    .append(Component.text(String.valueOf(drones.size()), NamedTextColor.LIGHT_PURPLE));
            any = true;
        }
        if (sentryAlarmPending) {
            if (any) {
                line = line.append(Component.text("   ", NamedTextColor.DARK_GRAY));
            }
            line = line.append(Component.text("哨戒报警：有人越线", NamedTextColor.RED));
            sentryAlarmPending = false;
            any = true;
        }
        if (!any) {
            return;
        }
        owner.sendActionBar(Component.text(HUD_BRACKET, NamedTextColor.LIGHT_PURPLE)
                .append(line)
                .append(Component.text(HUD_BRACKET, NamedTextColor.LIGHT_PURPLE)));
    }

    public static final String HUD_BRACKET = "〓";

    private static Location dockLocation(Player owner, int slot) {
        return AlbertVfx.dockSlot(owner, slot);
    }

    private void pinToDock(Player owner, Drone drone) {
        Location dock = dockLocation(owner, drone.slot);
        if (dock == null) {
            return;
        }
        drone.x = dock.getX();
        drone.y = dock.getY();
        drone.z = dock.getZ();
    }

    private boolean flyToward(Player owner, World world, Drone drone, Location aim,
                              double speed, double bobPhase) {
        if (aim == null || aim.getWorld() != world) {
            return true;
        }
        Location here = droneLocation(world, drone);
        Vector delta = aim.toVector().subtract(here.toVector());
        double distance = delta.length();
        if (distance <= ARRIVE_EPSILON) {
            return true;
        }
        Vector step = delta.multiply(Math.min(speed, distance) / distance);
        drone.x += step.getX();
        drone.y += step.getY();
        drone.z += step.getZ();
        AlbertVfx.diamondGaussDrone(world, new Location(world, drone.x, drone.y, drone.z));
        return false;
    }

    private void moveToward(Kamikaze k, Location aim, double speed) {
        if (aim == null || aim.getWorld() != k.world) {
            return;
        }
        Vector delta = aim.toVector().subtract(new Vector(k.x, k.y, k.z));
        double distance = delta.length();
        if (distance < 1.0E-6d) {
            return;
        }
        Vector step = delta.multiply(Math.min(speed, distance) / distance);
        k.x += step.getX();
        k.y += step.getY();
        k.z += step.getZ();
    }

    private static Location droneLocation(World world, Drone drone) {
        return new Location(world, drone.x, drone.y, drone.z);
    }

    // ===== 内部状态与纯函数 =====

    private static final class Drone {
        double x;
        double y;
        double z;
        int slot;
        boolean outbound;
        boolean returning;
        UUID target;
        int outboundStartTick;
        int nextLaunchTick;
    }

    private static final class Sentry {
        double x;
        double y;
        double z;
        World world;
    }

    private enum KamikazeState { CHARGING, WAITING, OUTBOUND, FUSE }

    private static final class Kamikaze {
        double x;
        double y;
        double z;
        World world;
        KamikazeState state = KamikazeState.CHARGING;
        int stateUntilTick;
        int launchAtTick;
        UUID target;
    }

    private static final class Decoy {
        double x;
        double y;
        double z;
        World world;
        int expireTick;
    }

    public static int intervalTicks(int baseTicks, boolean focusing) {
        if (!focusing) {
            return Math.max(1, baseTicks);
        }
        return Math.max(1, (int) Math.round(baseTicks / FOCUS_SPEED_MULTIPLIER));
    }

    public static boolean canLaunch(int nowTick, int lastLaunchTick, boolean focusing) {
        if (lastLaunchTick < 0) {
            return true;
        }
        return nowTick - lastLaunchTick >= intervalTicks(LAUNCH_GATE_TICKS, focusing);
    }

    public int expandedRemainingTicks() {
        return Math.max(0, expandedUntilTick - tick);
    }

    public int focusRemainingTicks() {
        return Math.max(0, focusUntilTick - tick);
    }

    public int kamikazeCount() {
        return kamikazes.size();
    }

    public int decoyCount() {
        return decoys.size();
    }

    static boolean isLivingTarget(Entity entity) {
        return entity instanceof LivingEntity;
    }
}
