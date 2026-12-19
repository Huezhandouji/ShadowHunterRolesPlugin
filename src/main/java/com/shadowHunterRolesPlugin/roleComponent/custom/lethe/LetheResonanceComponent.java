package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 冷识的「共鸣」状态组件，集中管理流连标记箭、共鸣圈脉冲与召圣的抬升、召回、自爆全生命周期。 */
public class LetheResonanceComponent extends RoleComponent {

    public static final String ID = "lethe_resonance_component";

    // ===== 数值常量 =====

    private static final double RING_RADIUS = 3.0d;

    private static final int DEFAULT_RING_TRIGGER_CAP = 5;

    private static final int DEFAULT_RING_INTERVAL_TICKS = 5;

    private static final int RING_LIFETIME_TICKS = 400;

    private static final int MAX_MARKED_ARROWS = 16;

    private static final int BELL_IDLE_INTERVAL_TICKS = 50;

    private static final int BELL_HOT_INTERVAL_TICKS = 20;

    private static final int BELL_HOT_WINDOW_TICKS = 20;

    private static final int RING_RICH_HEAD_TICKS = 20;

    private static final int LIFTED_RING_INTERVAL_TICKS = 20;

    private static final int LIFT_HEIGHT = 1;

    private static final double RING_TRUE_DAMAGE = 1.0d;

    private static final int RING_SANTE_DAMAGE = 2;

    private static final int LIFTED_RING_TRIGGER_READING = 8;

    private static final int MARK_HIT_SANTE_DAMAGE = 10;

    private static final double MARK_HIT_TRUE_DAMAGE = 4.0d;

    private static final int TRAIL_INTERVAL_TICKS = 2;

    private static final double RECALL_STEP = 2.0d;

    private static final double RECALL_HIT_RADIUS = 1.9d;

    private static final double RECALL_TRUE_DAMAGE = 5.0d;

    private static final int RECALL_SANTE_DAMAGE = 10;

    private static final int RECALL_HIT_ARROW_CAP = 3;

    private static final double DETONATE_RADIUS = 10.0d;

    private static final int DETONATE_SANTE_DAMAGE = 10;

    private static final double DETONATE_SOUL_DAMAGE = 2.0d;

    private static final double ARRIVE_EPSILON = 1.0E-6d;

    // ===== 运行期状态 =====

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private FactionComponent faction;

    private BuffComponent buff;

    private final Map<UUID, MarkedArrow> markedArrows = new LinkedHashMap<>();

    private final List<RecallArrow> recallArrows = new ArrayList<>();

    private final Map<UUID, Integer> recallHitCounts = new HashMap<>();

    private int ringTriggerCap = DEFAULT_RING_TRIGGER_CAP;

    private int ringIntervalTicks = DEFAULT_RING_INTERVAL_TICKS;

    private boolean ringDamageSuspended;

    private boolean recalling;

    private int nextBellTick;

    private int lastAnyRingHitTick = Integer.MIN_VALUE / 2;

    public LetheResonanceComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services);
    }

    public static final class Specification extends RoleComponent.Specification<LetheResonanceComponent> {

        public Specification() {
            super("Resonance");
            requires(VitalsComponent.class)
                    .requires(SanTEComponent.class)
                    .requires(FactionComponent.class)
                    .requires(BuffComponent.class);
        }

        @Override
        public LetheResonanceComponent create(String id, ComponentServicesPort services) {
            return new LetheResonanceComponent(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        faction = svc().components().get(FactionComponent.class);
        buff = svc().components().get(BuffComponent.class);
    }

    @Override
    public void stop() {
        clearAll();
        ringTriggerCap = DEFAULT_RING_TRIGGER_CAP;
        ringIntervalTicks = DEFAULT_RING_INTERVAL_TICKS;
        vitals = null;
        sante = null;
        faction = null;
        buff = null;
    }

    // ===== 主武器标记接口 =====

    /** 给离弦箭矢登记流连标记。 */
    public void markArrow(Projectile arrow, boolean bloodTear) {
        if (arrow == null) {
            return;
        }
        markedArrows.put(arrow.getUniqueId(), new MarkedArrow(arrow, bloodTear));
        trimMarkedArrows();
    }

    private void trimMarkedArrows() {
        if (markedArrows.size() <= MAX_MARKED_ARROWS) {
            return;
        }
        Iterator<Map.Entry<UUID, MarkedArrow>> iterator = markedArrows.entrySet().iterator();
        Map.Entry<UUID, MarkedArrow> fallback = null;
        while (iterator.hasNext()) {
            Map.Entry<UUID, MarkedArrow> entry = iterator.next();
            if (fallback == null) {
                fallback = entry;
            }
            if (entry.getValue().stopped) {
                expireRing(entry.getValue());
                iterator.remove();
                return;
            }
        }
        if (fallback != null) {
            markedArrows.remove(fallback.getKey());
        }
    }

    /** 箭矢命中敌对玩家时兑现标记伤害并消耗标记。 */
    public void onMarkedArrowHit(Projectile arrow, Player victim) {
        if (arrow == null || victim == null) {
            return;
        }
        markedArrows.remove(arrow.getUniqueId());
        if (!victim.isOnline() || victim.isDead()) {
            return;
        }
        Player owner = selfPlayer();
        if (owner == null) {
            return;
        }
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(), MARK_HIT_SANTE_DAMAGE);
        }
        if (vitals != null) {
            vitals.trueDamage(victim, owner, MARK_HIT_TRUE_DAMAGE);
        }
    }

    /** 标记箭停止后将其转为共鸣圈并移除箭矢实体，按 UUID 幂等。 */
    public void onMarkedArrowStopped(Projectile arrow) {
        if (arrow == null) {
            return;
        }
        MarkedArrow mark = markedArrows.get(arrow.getUniqueId());
        if (mark == null) {
            return;
        }
        spawnRing(mark, arrow);
        if (mark.expired) {
            markedArrows.remove(arrow.getUniqueId());
        }
    }

    // ===== 状态查询 =====

    /** 返回当前仍在场的标记箭与共鸣圈总数。 */
    public int markedArrowCount() {
        return markedArrows.size();
    }

    /** 返回当前存活的共鸣圈数量。 */
    public int activeRingCount() {
        int count = 0;
        for (MarkedArrow mark : markedArrows.values()) {
            if (mark.stopped) {
                count++;
            }
        }
        return count;
    }

    /** 返回全部标记点当前坐标的克隆列表。 */
    public List<Location> markedArrowPoints() {
        List<Location> points = new ArrayList<>();
        for (MarkedArrow mark : markedArrows.values()) {
            Location point;
            if (mark.stopped) {
                point = mark.stopPoint;
            } else if (mark.projectile != null && mark.projectile.isValid()) {
                point = mark.projectile.getLocation();
            } else {
                point = mark.lastPosition;
            }
            if (point != null && point.getWorld() != null) {
                points.add(point.clone());
            }
        }
        return points;
    }

    // ===== 召圣控制 =====

    /** 原地抬升所有满足站立条件的共鸣圈，抬起后不再过期且脉冲间隔固定为 1 秒。 */
    public int liftMarkedArrows() {
        int liftedCount = 0;
        int now = Bukkit.getCurrentTick();
        for (MarkedArrow mark : markedArrows.values()) {
            if (!mark.stopped || mark.lifted || mark.stopPoint == null) {
                continue;
            }
            Location raised = mark.stopPoint.clone().add(0d, LIFT_HEIGHT, 0d);
            if (!canStandAt(raised)) {
                continue;
            }
            mark.stopPoint = raised;
            mark.lifted = true;
            mark.nextPulseTick = now + LIFTED_RING_INTERVAL_TICKS;
            World world = raised.getWorld();
            LetheVfx.summonLift(world, raised);
            LetheVfx.summonHover(world, raised);
            LetheSound.summonLift(world, raised);
            liftedCount++;
        }
        return liftedCount;
    }

    /** 将全部已抬升的共鸣圈化作逻辑箭飞回施法者，沿途命中敌人造成伤害。 */
    public void recallLiftedArrows() {
        Player owner = selfPlayer();
        if (owner == null) {
            return;
        }
        List<UUID> liftedIds = new ArrayList<>();
        for (Map.Entry<UUID, MarkedArrow> entry : markedArrows.entrySet()) {
            if (entry.getValue().lifted) {
                liftedIds.add(entry.getKey());
            }
        }
        for (UUID id : liftedIds) {
            MarkedArrow mark = markedArrows.remove(id);
            if (mark == null || mark.stopPoint == null || mark.stopPoint.getWorld() == null) {
                continue;
            }
            recallArrows.add(new RecallArrow(mark.stopPoint.clone()));
        }
        if (recallArrows.isEmpty()) {
            return;
        }
        if (!recalling) {
            recallHitCounts.clear();
        }
        recalling = true;
        if (owner.getWorld() != null) {
            LetheSound.summonRecall(owner.getWorld(), owner.getLocation());
        }
    }

    /** 引爆全部悬停中的共鸣圈，对半径 10 格内敌人造成特殊值与灵魂伤害。 */
    public void detonateLiftedArrows() {
        List<UUID> liftedIds = new ArrayList<>();
        for (Map.Entry<UUID, MarkedArrow> entry : markedArrows.entrySet()) {
            if (entry.getValue().lifted) {
                liftedIds.add(entry.getKey());
            }
        }
        Player owner = selfPlayer();
        for (UUID id : liftedIds) {
            MarkedArrow mark = markedArrows.remove(id);
            if (mark == null || mark.stopPoint == null || mark.stopPoint.getWorld() == null) {
                continue;
            }
            Location center = mark.stopPoint;
            World world = center.getWorld();
            LetheVfx.summonDetonate(world, center);
            LetheSound.summonDetonate(world, center);
            if (owner == null) {
                continue;
            }
            for (Player victim : hostilePlayersNear(center, DETONATE_RADIUS)) {
                if (sante != null) {
                    sante.decreaseSanTE(victim.getUniqueId(), DETONATE_SANTE_DAMAGE);
                }
                if (vitals != null) {
                    vitals.trueDamage(victim, owner, DETONATE_SOUL_DAMAGE);
                }
                LetheVfx.damageSoul(world, victim.getLocation());
                LetheVfx.damageSante(world, victim.getLocation());
            }
        }
    }

    public boolean hasLiftedArrows() {
        for (MarkedArrow mark : markedArrows.values()) {
            if (mark.lifted) {
                return true;
            }
        }
        return false;
    }

    public boolean isRecalling() {
        return recalling || !recallArrows.isEmpty();
    }

    // ===== 重塑与进化配置 =====

    /** 暂停或恢复共鸣圈的伤害与计数，粒子表现照常播放。 */
    public void suspendRingDamage(boolean suspended) {
        this.ringDamageSuspended = suspended;
    }

    /** 调整未抬升共鸣圈的伤害脉冲触发次数上限。 */
    public void setRingTriggerCap(int cap) {
        this.ringTriggerCap = Math.max(1, cap);
    }

    /** 调整未抬升共鸣圈的伤害脉冲间隔刻数。 */
    public void setRingIntervalTicks(int ticks) {
        this.ringIntervalTicks = Math.max(1, ticks);
    }

    public void clearAll() {
        markedArrows.clear();
        recallArrows.clear();
        recallHitCounts.clear();
        ringDamageSuspended = false;
        recalling = false;
        nextBellTick = 0;
        lastAnyRingHitTick = Integer.MIN_VALUE / 2;

    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        Player owner = selfPlayer();
        if (owner == null || !owner.isOnline()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        updateMarkedArrows(now);
        updateRecallArrows(owner);
    }

    /** 推进标记箭飞行、成圈与共鸣圈脉冲结算。 */
    private void updateMarkedArrows(int now) {
        if (markedArrows.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, MarkedArrow>> iterator = markedArrows.entrySet().iterator();
        while (iterator.hasNext()) {
            MarkedArrow mark = iterator.next().getValue();
            if (mark.expired) {
                iterator.remove();
                continue;
            }
            if (mark.stopped) {
                pulseRingIfDue(mark, now);
                if (mark.expired) {
                    iterator.remove();
                }
                continue;
            }
                        advanceFlyingArrow(mark, now);
            if (mark.expired) {
                iterator.remove();
            }
        }
        if (activeRingCount() > 0) {
            tickResonanceBell(now);
        } else {
            nextBellTick = 0;
        }
    }

    /** 推进共鸣圈钟声节拍器，默认 2.5 秒一记，近期命中时加快为 1 秒一记。 */
    private void tickResonanceBell(int now) {
        boolean hot = now - lastAnyRingHitTick <= BELL_HOT_WINDOW_TICKS;
        int interval = hot ? BELL_HOT_INTERVAL_TICKS : BELL_IDLE_INTERVAL_TICKS;
        if (nextBellTick == 0) {
            nextBellTick = now + interval;
            return;
        }
        if (now < nextBellTick) {
            return;
        }
        nextBellTick = now + interval;
        Location anchor = bellAnchor();
        if (anchor != null && anchor.getWorld() != null) {
            LetheSound.ringBell(anchor.getWorld(), anchor);
        }
    }

    private Location bellAnchor() {
        Player owner = selfPlayer();
        Location fallback = owner != null ? owner.getLocation() : null;
        Location best = null;
        double bestDistance = Double.MAX_VALUE;
        for (MarkedArrow mark : markedArrows.values()) {
            if (!mark.stopped || mark.stopPoint == null || mark.stopPoint.getWorld() == null) {
                continue;
            }
            double distance = fallback == null ? 0d : mark.stopPoint.distanceSquared(fallback);
            if (best == null || distance < bestDistance) {
                best = mark.stopPoint;
                bestDistance = distance;
            }
        }
        return best != null ? best : fallback;
    }

    private void advanceFlyingArrow(MarkedArrow mark, int now) {
        Projectile projectile = mark.projectile;
        if (projectile == null || !projectile.isValid() || projectile.isDead()) {
            spawnRing(mark, null);
            return;
        }
        Location current = projectile.getLocation();
        if (current == null || current.getWorld() == null) {
            mark.expired = true;
            return;
        }
        if (now >= mark.nextTrailTick) {
            mark.nextTrailTick = now + TRAIL_INTERVAL_TICKS;
            Location previous = mark.lastPosition;
            if (previous != null && previous.getWorld() == current.getWorld()) {
                LetheVfx.arrowMarkTrail(current.getWorld(), previous, current.clone());
            }
        }
        mark.lastPosition = current.clone();
        if (projectile instanceof AbstractArrow arrow && arrow.isInBlock()) {
            spawnRing(mark, projectile);
        }
    }

    private void spawnRing(MarkedArrow mark, Projectile projectile) {
        if (mark.stopped) {
            if (projectile != null && projectile.isValid()) {
                projectile.remove();
            }
            return;
        }
        Location center = mark.lastPosition != null ? mark.lastPosition.clone() : null;
        if (projectile != null && projectile.isValid()) {
            Location current = projectile.getLocation();
            if (current != null) {
                center = current.clone();
                mark.lastPosition = center.clone();
            }
            projectile.remove();
        }
        mark.projectile = null;
        if (center == null || center.getWorld() == null) {
            mark.expired = true;
            return;
        }
        mark.stopped = true;
        mark.stopPoint = center;
        mark.triggers = 0;
        mark.ringSpawnTick = Bukkit.getCurrentTick();
        mark.nextPulseTick = mark.ringSpawnTick + effectiveRingInterval(mark);
        LetheVfx.ringSpawn(center.getWorld(), center);
        LetheSound.ringSpawn(center.getWorld(), center);
        if (activeRingCount() == 1) {
            nextBellTick = mark.ringSpawnTick + BELL_IDLE_INTERVAL_TICKS;
        }

    }

    private void pulseRingIfDue(MarkedArrow mark, int now) {
        if (now < mark.nextPulseTick) {
            return;
        }
        Location center = mark.stopPoint;
        if (center == null || center.getWorld() == null) {
            mark.expired = true;
            return;
        }
        mark.nextPulseTick = now + effectiveRingInterval(mark);
        if (!mark.lifted && now - mark.ringSpawnTick >= RING_LIFETIME_TICKS) {
            expireRing(mark);
            return;
        }
        int triggersLeft = mark.lifted
                ? LIFTED_RING_TRIGGER_READING
                : Math.max(0, ringTriggerCap - mark.triggers);
        boolean hit = false;
        if (!ringDamageSuspended) {
            Player owner = selfPlayer();
            if (owner != null) {
                List<Player> victims = hostilePlayersNear(center, RING_RADIUS);
                if (!victims.isEmpty()) {
                    hit = true;
                    lastAnyRingHitTick = now;
                    for (Player victim : victims) {
                        if (vitals != null) {
                            vitals.trueDamage(victim, owner, RING_TRUE_DAMAGE);
                        }
                        if (sante != null) {
                            sante.decreaseSanTE(victim.getUniqueId(), RING_SANTE_DAMAGE);
                        }
                    }
                    mark.triggers++;
                    if (!mark.lifted && mark.triggers >= ringTriggerCap) {
                        expireRing(mark);
                        return;   
                    }
                }
            }
        }
        if (hit || now - mark.ringSpawnTick < RING_RICH_HEAD_TICKS) {
            LetheVfx.ringPulse(center.getWorld(), center, triggersLeft);
        } else {
            LetheVfx.ringPulseSimple(center.getWorld(), center);
        }
        LetheSound.ringPulse(center.getWorld(), center);
    }

    private void expireRing(MarkedArrow mark) {
        Location center = mark.stopPoint;
        if (center != null && center.getWorld() != null) {
            LetheVfx.ringExpire(center.getWorld(), center);
            LetheSound.ringExpire(center.getWorld(), center);
        }
        mark.expired = true;
    }

    /** 推进召回逻辑箭飞向施法者并扫掠沿途命中。 */
    private void updateRecallArrows(Player owner) {
        if (recallArrows.isEmpty()) {
            if (recalling) {
                recalling = false;
        nextBellTick = 0;
        lastAnyRingHitTick = Integer.MIN_VALUE / 2;

                recallHitCounts.clear();
            }
            return;
        }
        Location home = owner.getLocation().clone().add(0d, 1.0d, 0d);
        if (home.getWorld() == null) {
            recallArrows.clear();
            recallHitCounts.clear();
            recalling = false;
        nextBellTick = 0;
        lastAnyRingHitTick = Integer.MIN_VALUE / 2;

            return;
        }
        Iterator<RecallArrow> iterator = recallArrows.iterator();
        while (iterator.hasNext()) {
            RecallArrow recallArrow = iterator.next();
            Location start = recallArrow.position;
            if (start == null || start.getWorld() == null || !start.getWorld().equals(home.getWorld())) {
                iterator.remove();
                continue;
            }
            Vector delta = home.toVector().subtract(start.toVector());
            double distance = delta.length();
            if (distance <= ARRIVE_EPSILON) {
                iterator.remove();
                continue;
            }
            double step = Math.min(RECALL_STEP, distance);
            Location next = start.clone().add(delta.multiply(step / distance));
            if ((recallArrow.trailTick++ & 1) == 0 && next.getWorld() != null) {
                LetheVfx.summonRecallTrail(next.getWorld(), next);
            }
            sweepRecallHits(owner, start, next, recallArrow);
            if (step >= distance - ARRIVE_EPSILON) {
                iterator.remove();
            } else {
                recallArrow.position = next;
            }
        }
        if (recallArrows.isEmpty()) {
            recalling = false;
        nextBellTick = 0;
        lastAnyRingHitTick = Integer.MIN_VALUE / 2;

            recallHitCounts.clear();
        }
    }

    private void sweepRecallHits(Player owner, Location from, Location to, RecallArrow recallArrow) {
        if (faction == null) {
            return;
        }
        Location middle = from.clone().add(to.toVector().subtract(from.toVector()).multiply(0.5d));
        double sweepRadius = RECALL_HIT_RADIUS + RECALL_STEP * 0.5d + 0.1d;
        for (Player victim : middle.getNearbyPlayers(sweepRadius)) {
            if (victim == null || victim.getUniqueId().equals(owner.getUniqueId())) {
                continue;
            }
            if (!victim.isOnline() || victim.isDead() || victim.getHealth() <= 0d) {
                continue;
            }
            if (!faction.isHostileTo(victim.getUniqueId())) {
                continue;
            }
            UUID victimId = victim.getUniqueId();
            if (recallArrow.hitVictims.contains(victimId)) {
                continue;
            }
            if (recallHitCounts.getOrDefault(victimId, 0) >= RECALL_HIT_ARROW_CAP) {
                continue;
            }
            Location body = victim.getLocation().clone().add(0d, 1.0d, 0d);
            if (distanceToSegment(body, from, to) > RECALL_HIT_RADIUS) {
                continue;
            }
            recallArrow.hitVictims.add(victimId);
            recallHitCounts.merge(victimId, 1, Integer::sum);
            if (vitals != null) {
                vitals.trueDamage(victim, owner, RECALL_TRUE_DAMAGE);
            }
            if (sante != null) {
                sante.decreaseSanTE(victimId, RECALL_SANTE_DAMAGE);
            }
            World world = victim.getWorld();
            LetheVfx.damageSoul(world, victim.getLocation());
            LetheVfx.damageSante(world, victim.getLocation());
        }
    }

    // ===== 内部工具与状态类型 =====

    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }

    private int effectiveRingInterval(MarkedArrow mark) {
        return mark.lifted ? LIFTED_RING_INTERVAL_TICKS : ringIntervalTicks;
    }

    private List<Player> hostilePlayersNear(Location center, double radius) {
        List<Player> victims = new ArrayList<>();
        if (faction == null || center == null || center.getWorld() == null) {
            return victims;
        }
        Player owner = selfPlayer();
        for (Player candidate : center.getNearbyPlayers(radius)) {
            if (candidate == null || !candidate.isOnline() || candidate.isDead()
                    || candidate.getHealth() <= 0d) {
                continue;
            }
            if (owner != null && owner.getUniqueId().equals(candidate.getUniqueId())) {
                continue;
            }
            if (!faction.isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            victims.add(candidate);
        }
        return victims;
    }

    private static boolean canStandAt(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        if (!at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return false;
        }
        Block feet = at.getBlock();
        if (!feet.isPassable()) {
            return false;
        }
        return feet.getRelative(0, 1, 0).isPassable();
    }

    private static double distanceToSegment(Location point, Location from, Location to) {
        Vector segment = to.toVector().subtract(from.toVector());
        Vector offset = point.toVector().subtract(from.toVector());
        double lengthSquared = segment.lengthSquared();
        double t = lengthSquared <= 1.0E-9d ? 0d : Math.clamp(offset.dot(segment) / lengthSquared, 0d, 1d);
        Vector closest = from.toVector().add(segment.multiply(t));
        return point.toVector().distance(closest);
    }

    private static final class MarkedArrow {

        private final boolean bloodTear;

        private Projectile projectile;

        private Location lastPosition;

        private boolean stopped;

        private Location stopPoint;

        private boolean lifted;

        private boolean expired;

        private int triggers;

        private int nextTrailTick;

        private int nextPulseTick;

        private int ringSpawnTick;

        private MarkedArrow(Projectile projectile, boolean bloodTear) {
            this.bloodTear = bloodTear;
            this.projectile = projectile;
            this.lastPosition = projectile.getLocation().clone();
        }
    }

    private static final class RecallArrow {

        private Location position;

        private final Set<UUID> hitVictims = new HashSet<>();

        private int trailTick;

        private RecallArrow(Location position) {
            this.position = position;
        }
    }
}
