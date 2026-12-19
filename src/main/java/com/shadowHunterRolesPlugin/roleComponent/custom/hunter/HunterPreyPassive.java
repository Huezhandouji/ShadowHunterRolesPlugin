package com.shadowHunterRolesPlugin.roleComponent.custom.hunter;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 猎手的被动「猎杀」，每 6 秒标记 30 格内最近的未标记敌人，标记时获得 10 秒速度 III。
 * 场上可同时有多名被标记者，冷却刷新时一并重放粒子，被标记者死亡会即刻刷新标记冷却。
 * 标记由主武器普攻消费，普攻被标记者额外造成 10 点真伤。
 */
public class HunterPreyPassive extends PassiveSkill {

    public static final String ID = "hunter_passive_prey";

    /** 挑新目标的搜索半径，已挂上的标记不受它限制。 */
    public static final double MARK_RANGE = 30d;

    public static final int MARK_COOLDOWN_TICKS = 120;

    private static final int SPEED_DURATION_TICKS = 200;

    /** 速度 III 的增幅值，增幅从 0 起算。 */
    private static final int SPEED_AMPLIFIER = 2;

    /** 普攻被标记者的额外伤害，由主武器结算。 */
    public static final int SOUL_BONUS_DAMAGE = 10;

    // ===== 实例状态 =====

    /** 场上有标记的敌人。 */
    private final Set<UUID> markedIds = new LinkedHashSet<>();

    /** 下一次允许标记新目标的刻。 */
    private int markReadyAtTick;

    private BuffComponent buff;

    public HunterPreyPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 描述符，显示名「猎杀」。 */
    public static final class Specification extends PassiveSkill.Specification<HunterPreyPassive> {

        public Specification() {
            super(Component.text("猎杀"), List.of(
                    Component.text("标记 30 格内最近的敌人"),
                    Component.text("初次标记时目标身上冒出灵魂沙粒子与紫色菱形边框"),
                    Component.text("标记时获得 10 秒速度 III"),
                    Component.text("标记冷却 6 秒；刷新时场上所有标记一并刷新"),
                    Component.text("普攻被标记者额外造成 10 点灵魂伤害，并消耗掉该标记")
            ));
            requires(BuffComponent.class).requires(FactionComponent.class);
        }

        @Override
        public HunterPreyPassive create(String id, ComponentServicesPort services) {
            return new HunterPreyPassive(id, services, this);
        }
    }

    // ===== 生命周期 =====

    /** 按约定依赖只在这里取，不在构造器或 {@code awake()} 里取。 */
    @Override
    public void start() {
        buff = svc().components().get(BuffComponent.class);
        markedIds.clear();
            // 首帧即可标记
        markReadyAtTick = Bukkit.getCurrentTick();
    }

    /** 与 {@link #start()} 对称，清掉标记和依赖引用。 */
    @Override
    public void stop() {
        markedIds.clear();
        markReadyAtTick = 0;
        buff = null;
    }

    // ===== 每刻 =====

    /** 每刻清理失效标记，冷却到点时标记一名新敌人、刷新其余标记并续速度 III。粒子只在初次标记和刷新时各放一次。 */
    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || owner.isDead() || !owner.isOnline()) {
            // 拿不到玩家时不清标记
            return;
        }

        // 清理失效标记。被标记者死亡时把冷却清零，本刻就去标记别人，掉线或换世界不算
        int now = Bukkit.getCurrentTick();
        if (purgeInvalidMarks()) {
            markReadyAtTick = now;
        }

        if (now < markReadyAtTick) {
            return;
        }
        markReadyAtTick = now + MARK_COOLDOWN_TICKS;

        // 初次标记一名新敌人
        Player nearest = nearestUnmarkedHostile(owner);
        boolean gainedNew = nearest != null && markNewTarget(nearest);

        // 刷新其余标记，只重放粒子不重播铁砧音
        int refreshed = refreshAllMarks();

        // 场上有标记就续速度 III
        if (gainedNew || refreshed > 0) {
            grantSpeed();
        }
    }

    // ===== 对外读写口 =====

    public boolean isMarked(UUID id) {
        return id != null && markedIds.contains(id);
    }

    /** 取走并移除某敌人的标记，返回是否真的取走了一个，同一个标记只会被消费一次。 */
    public boolean consumeMark(UUID id) {
        return id != null && markedIds.remove(id);
    }

    public int markedCount() {
        return markedIds.size();
    }

    // ===== 标记与刷新 =====

    /** 初次标记一名敌人，播铁砧音并画粒子，已在集合中时返回 {@code false}。 */
    private boolean markNewTarget(Player target) {
        if (!markedIds.add(target.getUniqueId())) {
            return false;
        }
        drawMarkVfx(target);
        World world = target.getWorld();
        if (world != null) {
            HunterSound.anvilLandHunterPreyMarkSound(world, target.getLocation());
        }
        return true;
    }

    /** 给所有仍有效的被标记者重放一次粒子，不重播铁砧音。返回刷新了几个。 */
    private int refreshAllMarks() {
        int refreshed = 0;
        for (UUID id : new ArrayList<>(markedIds)) {
            Player target = validTarget(id);
            if (target == null) {
                continue;
            }
            drawMarkVfx(target);
            refreshed++;
        }
        return refreshed;
    }

    /** 清掉死亡、掉线或换世界的标记，返回其中是否有被标记者死亡。 */
    private boolean purgeInvalidMarks() {
        boolean anyDied = false;
        for (UUID id : new ArrayList<>(markedIds)) {
            if (validTarget(id) != null) {
                continue;
            }
            if (isDeadNow(id)) {
                anyDied = true;
            }
            markedIds.remove(id);
        }
        return anyDied;
    }

    /** 该玩家此刻是否死亡。只认死亡不认掉线，掉线按未死亡处理。 */
    private static boolean isDeadNow(UUID id) {
        Player player = id == null ? null : Bukkit.getPlayer(id);
        return player != null && (player.isDead() || player.getHealth() <= 0d);
    }

    /** 在目标身上画灵魂沙粒子和紫色菱形边框。 */
    private void drawMarkVfx(Player target) {
        World world = target.getWorld();
        if (world == null) {
            return;
        }
        Location feet = target.getLocation();
        HunterVfx.soulClusterHunterPreyMark(world, feet.clone().add(0d, 1.0d, 0d));
        HunterVfx.purpleDiamondHunterPreyMark(world, feet);
    }

    /** 给自己续 10 秒速度 III。 */
    private void grantSpeed() {
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SPEED, SPEED_DURATION_TICKS, SPEED_AMPLIFIER);
        }
    }

    // ===== 索敌 =====

    /** 范围内最近的未标记敌对玩家，没有时返回 {@code null}。已标记的由刷新负责，不在这里重挑。 */
    private Player nearestUnmarkedHostile(Player owner) {
        Location center = owner.getLocation();
        Player best = null;
        double bestDistanceSquared = Double.MAX_VALUE;
        for (Player candidate : center.getNearbyPlayers(MARK_RANGE)) {
            if (candidate == null || candidate.equals(owner)) {
                continue;
            }
            if (!isTrackable(candidate)) {
                continue;
            }
            if (markedIds.contains(candidate.getUniqueId())) {
                continue;
            }
            Location candidateLocation = candidate.getLocation();
            if (!sameWorld(candidateLocation, center)) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            double distanceSquared = candidateLocation.distanceSquared(center);
            if (distanceSquared < bestDistanceSquared) {
                bestDistanceSquared = distanceSquared;
                best = candidate;
            }
        }
        return best;
    }

    /** 按 UUID 取仍有效的玩家，无效时返回 {@code null}。 */
    private Player validTarget(UUID id) {
        Player target = Bukkit.getPlayer(id);
        return isTrackable(target) ? target : null;
    }

    /** 玩家在线、未死且有血量。 */
    private static boolean isTrackable(Player player) {
        return player != null && player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    /** 两个坐标是否在同一个世界，跨世界算距离会抛异常，必须先判。 */
    private static boolean sameWorld(Location a, Location b) {
        return a != null && b != null && a.getWorld() != null && a.getWorld().equals(b.getWorld());
    }

    /** 距离是否在挑新目标的搜索范围内，两端都含，负数不算在范围内。 */
    public static boolean withinMarkRange(double distance) {
        return distance >= 0d && distance <= MARK_RANGE;
    }
}
