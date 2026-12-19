package com.shadowHunterRolesPlugin.roleComponent.custom.canglu;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 苍鹭一技能「音澜」，双持 6 发左轮，左键开左枪、右键开右枪、同刻按下齐射，按 Q 双手换弹。
 * <p>材质必须使用无右键交互动作的物品，避免客户端补发挥臂包导致右键误触左枪。
 */
public class HeronRevolverSkill extends Skill {

    public static final String ID = "cangluBlueIceRevolverSkill";

    public static final int MAX_AMMO = 6;
    public static final int RELOAD_ENERGY = 15;
    public static final int RELOAD_TICKS = 32;
    public static final int FIRE_INTERVAL_TICKS = 3;
    public static final int BULLET_DAMAGE = 8;
    public static final int SANTE_MIN = 3;
    public static final int SANTE_MAX = 5;
    public static final double BULLET_KNOCKBACK = 0.5d;
    public static final double SPEED_PER_TICK = 2.5d;
    public static final int BULLET_LIFE_TICKS = 20;
    public static final double HIT_RADIUS = 0.9d;
    public static final double SIDE_OFFSET = 0.38d;
    private static final double BODY_LOW = 0.2d;
    private static final double BODY_HIGH = 1.8d;
    private static final int BODY_SAMPLES = 8;

    private static final int[] EMPTY = {0, 0};

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private SanTEComponent sante;
    private FactionComponent faction;
    private BuffComponent buff;
    private HotbarRenderComponent render;
    private HeronTraumaPassive trauma;
    private HeronHookSkill hook;

    private final int[] ammo = {MAX_AMMO, MAX_AMMO};
    private final int[] fireCooldown = {0, 0};
    private final int[] reloadLeft = {0, 0};
    private final boolean[] reloading = {false, false};
    private final List<Bullet> bullets = new ArrayList<>();
    private boolean pendingLeft;
    private boolean pendingRight;

    public HeronRevolverSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<HeronRevolverSkill> {

        public Specification() {
            super(
                    Component.text("音澜"),
                    List.of(
                            Component.text("双持左轮：左右各 6 发，左键左枪 / 右键右枪"),
                            Component.text("左右键同刻按下：两把枪一起开火"),
                            Component.text("单发 8 物理 + 3~5 特殊值 + 0.5 击退"),
                            Component.text("换弹 1.6 秒、每把 15 能量；打空自动换弹"),
                            Component.text("Q：双手换弹")
                    ),
                    1,
                    0,
                    Material.PRISMARINE_CRYSTALS
            );
            requires(VitalsComponent.class).requires(EnergyComponent.class).requires(SanTEComponent.class)
                    .requires(FactionComponent.class).requires(BuffComponent.class)
                    .requires(HeronTraumaPassive.class);
            requiresOptional(HotbarRenderComponent.class);
            requires(HeronHookSkill.class);
        }

        @Override
        public HeronRevolverSkill create(String id, ComponentServicesPort services) {
            return new HeronRevolverSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = getComponent(VitalsComponent.class);
        energy = getComponent(EnergyComponent.class);
        sante = getComponent(SanTEComponent.class);
        faction = getComponent(FactionComponent.class);
        buff = getComponent(BuffComponent.class);
        trauma = getComponent(HeronTraumaPassive.class);
        hook = getComponent(HeronHookSkill.class);
        render = getComponent(HotbarRenderComponent.class);
    }

    @Override
    public void stop() {
        bullets.clear();
        java.util.Arrays.fill(ammo, MAX_AMMO);
        java.util.Arrays.fill(reloading, false);
    }

    @Override
    public void onCast(CastSignal signal) {
        if (!canUse()) {
            return;
        }
        Player player = svc().self().player();
        if (player == null) {
            return;
        }
        switch (signal.trigger()) {
            case LEFT_CLICK -> pendingLeft = true;
            case RIGHT_CLICK -> pendingRight = true;
            case DROP -> {
                reload(player, 0);
                reload(player, 1);
            }
        }
    }

    /** 在 tick 末尾统一结算左右枪按键，支持单发与同刻齐射。 */
    private void flushInput() {
        Player player = svc().self().player();
        if (player == null) {
            pendingLeft = false;
            pendingRight = false;
            return;
        }
        if (pendingLeft) {
            fire(player, 0);
        }
        if (pendingRight) {
            fire(player, 1);
        }
        pendingLeft = false;
        pendingRight = false;
    }

    // ===== 开火与换弹 =====

    private void fire(Player player, int hand) {
        if (hand == 0 && hook != null && hook.isAttached()) {
            return;
        }
        if (reloading[hand] || fireCooldown[hand] > 0) {
            return;
        }
        if (ammo[hand] <= 0) {
            reload(player, hand);
            return;
        }
        ammo[hand]--;
        fireCooldown[hand] = FIRE_INTERVAL_TICKS;

        Vector look = player.getEyeLocation().getDirection().normalize();
        Vector right = look.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 1e-6) {
            right = new Vector(1, 0, 0);
        }
        right.normalize();
        double side = hand == 0 ? -SIDE_OFFSET : SIDE_OFFSET;
        Location origin = player.getEyeLocation().add(right.clone().multiply(side))
                .add(look.clone().multiply(0.4d));
        Location aim = player.getEyeLocation().add(look.clone().multiply(40d));
        Vector dir = aim.toVector().subtract(origin.toVector()).normalize();

        bullets.add(new Bullet(origin.clone(), dir, player.getUniqueId()));

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_HURT,
                0.55f, 2.5f);
        player.getWorld().spawnParticle(Particle.DUST, origin, 6, 0.05d, 0.05d, 0.05d, 0d,
                new Particle.DustOptions(Color.fromRGB(150, 220, 255), 0.9f));
        syncItem();
        if (ammo[hand] <= 0) {
            reload(player, hand);
        }
    }

    private void reload(Player player, int hand) {
        if (reloading[hand] || ammo[hand] >= MAX_AMMO) {
            return;
        }
        if (energy == null || !energy.tryConsume(RELOAD_ENERGY)) {
            return;
        }
        reloading[hand] = true;
        reloadLeft[hand] = RELOAD_TICKS;
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        flushInput();
        Player player = svc().self().player();
        if (player == null || !player.isOnline()) {
            return;
        }
        for (int hand = 0; hand < 2; hand++) {
            if (fireCooldown[hand] > 0) {
                fireCooldown[hand]--;
            }
            if (!reloading[hand]) {
                continue;
            }
            if (--reloadLeft[hand] <= 0) {
                reloading[hand] = false;
                ammo[hand] = MAX_AMMO;
                syncItem();
            }
        }
        tickReloadHud(player);
        tickBullets(player);
    }

    private void tickReloadHud(Player player) {
        if (!reloading[0] && !reloading[1]) {
            return;
        }
        int hand = reloading[1] && !reloading[0] ? 1 : 0;
        int total = RELOAD_TICKS;
        int left = reloadLeft[hand];
        int filled = Math.max(0, Math.min(10, (total - left) * 10 / total));
        String bar = "█".repeat(filled) + "░".repeat(10 - filled);
        String text = "换弹 " + bar + "  " + (hand == 0 ? "左" : "右");
        player.showTitle(Title.title(Component.empty(),
                Component.text(text, NamedTextColor.AQUA).decorate(TextDecoration.BOLD),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(300), Duration.ZERO)));
    }

    private void tickBullets(Player shooter) {
        if (bullets.isEmpty()) {
            return;
        }
        List<Bullet> dead = new ArrayList<>();
        for (Bullet bullet : bullets) {
            if (++bullet.life > BULLET_LIFE_TICKS) {
                dead.add(bullet);
                continue;
            }
            Location from = bullet.pos.clone();
            Location next = from.clone().add(bullet.dir.clone().multiply(SPEED_PER_TICK));
            RayTraceResult blockHit = from.getWorld().rayTraceBlocks(from, bullet.dir, SPEED_PER_TICK,
                    FluidCollisionMode.NEVER, true);
            Player victim = firstHostileAlong(shooter, from, next);
            if (victim != null) {
                hit(shooter, victim, next);
                dead.add(bullet);
                continue;
            }
            if (blockHit != null) {
                from.getWorld().spawnParticle(Particle.DUST, blockHit.getHitPosition().toLocation(from.getWorld()),
                        5, 0.05d, 0.05d, 0.05d, 0d, new Particle.DustOptions(Color.fromRGB(110, 190, 250), 0.8f));
                dead.add(bullet);
                continue;
            }
            bullet.pos = next;
            from.getWorld().spawnParticle(Particle.DUST, next, 2, 0.02d, 0.02d, 0.02d, 0d,
                    new Particle.DustOptions(Color.fromRGB(170, 230, 255), 0.7f));
        }
        bullets.removeAll(dead);
    }

    /** 扫描本刻弹道线段上的首个敌对玩家，按到身体竖直轴的最近距离判定命中。 */
    private Player firstHostileAlong(Player shooter, Location from, Location to) {
        Vector seg = to.toVector().subtract(from.toVector());
        double len = seg.length();
        if (len < 1e-6) {
            return null;
        }
        Location mid = from.clone().add(seg.clone().multiply(0.5d));
        double searchRadius = len * 0.5d + HIT_RADIUS + 1.2d;
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player candidate : mid.getNearbyPlayers(searchRadius)) {
            if (candidate == null || candidate.equals(shooter) || !faction.isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            double distance = distanceToBody(from, seg, candidate);
            if (distance <= HIT_RADIUS && distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static double distanceToBody(Location from, Vector seg, Player target) {
        Location feet = target.getLocation();
        double low = feet.getY() + BODY_LOW;
        double high = feet.getY() + BODY_HIGH;
        double best = Double.MAX_VALUE;
        for (int i = 0; i <= BODY_SAMPLES; i++) {
            Vector point = from.toVector().add(seg.clone().multiply(i / (double) BODY_SAMPLES));
            double y = Math.clamp(point.getY(), low, high);
            Vector onAxis = new Vector(feet.getX(), y, feet.getZ());
            best = Math.min(best, point.distance(onAxis));
        }
        return best;
    }

    private void hit(Player shooter, Player victim, Location at) {
        vitals.physicalDamage(victim, shooter, BULLET_DAMAGE, BULLET_KNOCKBACK);
        sante.decreaseSanTE(victim.getUniqueId(),
                SANTE_MIN + ThreadLocalRandom.current().nextInt(SANTE_MAX - SANTE_MIN + 1));
        if (trauma != null) {
            trauma.requestAddStackCount(1);
        }
        at.getWorld().spawnParticle(Particle.DUST, at, 10, 0.15d, 0.15d, 0.15d, 0d,
                new Particle.DustOptions(Color.fromRGB(150, 220, 255), 1.1f));
        at.getWorld().spawnParticle(Particle.CRIT, at, 6, 0.1d, 0.1d, 0.1d, 0.05d);
    }

    // ===== 物品外观 =====

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        String skillId = null;
        ItemMeta baseMeta = stack.getItemMeta();
        if (baseMeta != null) {
            skillId = baseMeta.getPersistentDataContainer()
                    .get(Skill.Utils.SKILL_KEY, PersistentDataType.STRING);
        }
        boolean empty = ammo[0] <= 0 && ammo[1] <= 0;
        if (empty) {
            stack.setType(Material.BARRIER);
            stack.setAmount(1);
        } else {
            stack.setAmount(Math.max(1, Math.max(ammo[0], ammo[1])));
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        Component name = Component.text("音澜", NamedTextColor.AQUA)
                .decorate(TextDecoration.BOLD)
                .append(Component.text("  左 " + ammo[0] + "/" + MAX_AMMO, NamedTextColor.WHITE))
                .append(Component.text("  右 " + ammo[1] + "/" + MAX_AMMO, NamedTextColor.WHITE));
        if (empty) {
            name = Component.text("音澜", NamedTextColor.AQUA).decorate(TextDecoration.BOLD)
                    .append(Component.text("  无子弹", NamedTextColor.RED).decorate(TextDecoration.BOLD));
        }
        meta.displayName(name);
        if (empty && skillId != null) {
            meta.getPersistentDataContainer().set(Skill.Utils.SKILL_KEY, PersistentDataType.STRING, skillId);
        }
        meta.setEnchantmentGlintOverride(!empty && ammo[0] >= MAX_AMMO && ammo[1] >= MAX_AMMO);
        stack.setItemMeta(meta);
        return stack;
    }

    private void syncItem() {
        if (render != null) {
            render.requestRepaint();
        }
    }

    @Override
    protected boolean canUse() {
        return buff == null || buff.canUseMainWeapon();
    }

    @Override
    protected int currentEnergy() {
        return 0;
    }

    private static final class Bullet {
        private Location pos;
        private final Vector dir;
        private final java.util.UUID owner;
        private int life;

        private Bullet(Location pos, Vector dir, java.util.UUID owner) {
            this.pos = pos;
            this.dir = dir;
            this.owner = owner;
        }
    }
}
