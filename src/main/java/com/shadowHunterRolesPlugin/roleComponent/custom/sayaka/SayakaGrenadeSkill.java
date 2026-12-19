package com.shadowHunterRolesPlugin.roleComponent.custom.sayaka;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import io.papermc.paper.entity.TeleportFlag;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 「芹泽沙耶香」一技能「影稳态榴弹发射器」，最多存储 6 枚榴弹（每 10 秒回复 1 枚），消耗 6 点能量发射 30 格每秒、射程 20 格的必落地抛物线榴弹。
 * <p>炸开造成半径 5 格 5 点物理伤害并留下持续 5 秒的稳态场，每秒对场内敌人造成 1 点真伤、2 点失衡与缓慢 II（重叠不叠加），自身在场内时获得速度 IV 与再生 I。
 */
public class SayakaGrenadeSkill extends Skill {

    public static final String ID = "sayaka_grenade_skill";

    // ===== 弹药与射击 =====

    public static final int AMMO_MAX = 6;

    public static final int AMMO_REGEN_TICKS = 200;

    public static final int FIRE_ENERGY_COST = 6;

    public static final int FIRE_INTERVAL_TICKS = 16;

    // ===== 弹道与后座 =====

    public static final double FLIGHT_SPEED_PER_TICK = 30.0d / 20d;

    public static final double RANGE_MAX = 20.0d;

    public static final int FLIGHT_MIN_TICKS = 6;

    public static final double ARC_APEX_MAX = 3.0d;

    public static final double EXPLODE_PHYSICAL = 5d;

    public static final double EXPLODE_RADIUS = 5.0d;

    public static final double HIT_RADIUS = 1.4d;

    private static final int GROUND_SCAN_DEPTH = 160;

    public static final double RECOIL_PITCH_DEGREES = 4.5d;

    public static final int RECOIL_TICKS = 6;

    public static final int ZOOM_TICKS = 4;

    /** 后座传送使用的 {@link TeleportFlag} 组合，保留三轴动量以避免镜头回位时定身。 */
    private static final TeleportFlag[] TELEPORT_KEEP_MOMENTUM = {
            TeleportFlag.Relative.VELOCITY_X,
            TeleportFlag.Relative.VELOCITY_Y,
            TeleportFlag.Relative.VELOCITY_Z,
            TeleportFlag.Relative.VELOCITY_ROTATION
    };

    // ===== 稳态场参数 =====

    public static final int FIELD_TICKS = 100;

    public static final double FIELD_RADIUS = 5.0d;

    public static final int FIELD_PULSE_TICKS = 20;

    public static final double FIELD_TRUE_PER_PULSE = 1d;

    public static final int FIELD_IMBALANCE_PER_PULSE = 2;

    public static final int FIELD_SLOW_AMPLIFIER = 1;

    public static final int FIELD_SLOW_TICKS = 40;

    public static final int SELF_SPEED_AMPLIFIER = 3;

    public static final int SELF_REGEN_AMPLIFIER = 0;

    public static final int SELF_BUFF_TICKS = 40;

    public static final int FIELD_DEDUPE_TICKS = 20;

    // ===== 协作组件 =====

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private BuffComponent buff;
    private FactionComponent faction;
    private SayakaGauntletPassive passive;
    private SayakaFloatingTextComponent voice;
    private HotbarRenderComponent render;

    // ===== 运行期状态 =====

    private int ammo = AMMO_MAX;

    private int regenTick;

    private final List<Grenade> grenades = new ArrayList<>();

    private final List<Field> fields = new ArrayList<>();

    private final Map<UUID, Integer> lastFieldHitTick = new HashMap<>();

    private int dedupeSweepTick;

    private int recoilTicks;

    private double recoilApplied;

    private String lastRenderSignature = "";

    private static final class Grenade {
        private final Location origin;
        private final Location target;
        private final double apex;
        private final int totalTicks;
        private int elapsed;

        private Grenade(Location origin, Location target, double apex, int totalTicks) {
            this.origin = origin;
            this.target = target;
            this.apex = apex;
            this.totalTicks = totalTicks;
        }
    }

    private static final class Field {
        private final World world;
        private final Location center;
        private final int untilTick;
        private int nextPulseTick;

        private Field(World world, Location center, int untilTick, int nextPulseTick) {
            this.world = world;
            this.center = center;
            this.untilTick = untilTick;
            this.nextPulseTick = nextPulseTick;
        }
    }

    public SayakaGrenadeSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<SayakaGrenadeSkill> {

        public Specification() {
            super(Component.text("影稳态榴弹发射器"),
                    List.of(
                            Component.text("向指定区域发射榴弹：30 格/秒抛物线（发射有后座、落地有冲击）、最远 20 格；炸开 5 点物理伤害（范围 5 格）"),
                            Component.text("落点生成稳态粒子场 5 秒：场内敌人每秒 1 点真实伤害 + 2 点失衡并获得缓慢 2"),
                            Component.text("范围重叠不积累；沙耶香身处场内获得速度 4 + 再生 1"),
                            Component.text("存储：上限 6 枚、每 10 秒存 1 枚、开局满存储；物品个数即弹药数"),
                            Component.text("射击：耗 6 点能量、射速 0.8 秒")
                    ),
                    FIRE_INTERVAL_TICKS,
                    FIRE_ENERGY_COST,
                    Material.DISPENSER);
            requires(VitalsComponent.class)
                    .requires(EnergyComponent.class).requires(BuffComponent.class)
                    .requires(FactionComponent.class).requires(SayakaGauntletPassive.class)
                    .requires(SayakaFloatingTextComponent.class);
        }

        @Override
        public SayakaGrenadeSkill create(String id, ComponentServicesPort services) {
            return new SayakaGrenadeSkill(id, services, this);
        }
    }

    // ===== 生命周期与每刻推进 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        passive = svc().components().get(SayakaGauntletPassive.class);
        voice = svc().components().get(SayakaFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        ammo = AMMO_MAX;    
        regenTick = 0;
        grenades.clear();
        fields.clear();
        lastFieldHitTick.clear();
        recoilTicks = 0;
        recoilApplied = 0d;
        lastRenderSignature = "";
    }

    @Override
    public void stop() {
        grenades.clear();
        fields.clear();
        lastFieldHitTick.clear();
        recoilTicks = 0;
        recoilApplied = 0d;
        vitals = null;
        energy = null;
        buff = null;
        faction = null;
        passive = null;
        voice = null;
        render = null;
    }

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            grenades.clear();
            fields.clear();
            lastFieldHitTick.clear();
            recoilTicks = 0;        
            recoilApplied = 0d;
            return;
        }
        int now = Bukkit.getCurrentTick();
        advanceAmmoRegen(owner);
        advanceGrenades(owner, now);
        advanceFields(owner, now);
        tickRecoil(owner);
        sweepDedupe(now);
        if (passive != null) {
            String heldId = Skill.Utils.getSkillId(owner.getInventory().getItemInMainHand());
            passive.publishGrenade(getId().equals(heldId), ammo, AMMO_MAX);
        }
        requestRenderIfChanged();
    }

    private void advanceAmmoRegen(Player owner) {
        if (++regenTick >= AMMO_REGEN_TICKS) {
            regenTick -= AMMO_REGEN_TICKS;
            if (ammo < AMMO_MAX) {
                ammo++;
                requestRepaint();
            }
        }
    }

    /** 逐刻推进在飞榴弹，按命中敌人、撞击方块、到达地面落点的顺序判定爆点。 */
    private void advanceGrenades(Player owner, int now) {
        if (grenades.isEmpty()) {
            return;
        }
        Iterator<Grenade> iterator = grenades.iterator();
        while (iterator.hasNext()) {
            Grenade grenade = iterator.next();
            Location previous = grenadePosition(grenade);      
            grenade.elapsed++;
            Location at = grenadePosition(grenade);
            if (at == null || at.getWorld() != owner.getWorld()) {
                iterator.remove();
                continue;
            }
            World world = at.getWorld();
            Player hit = nearestEnemyAlong(owner, world, previous, at);
            if (hit != null) {
                explode(owner, hit.getLocation().clone());
                iterator.remove();
                continue;
            }
            Location wall = firstSolidAlong(previous, at);
            if (wall != null) {
                explode(owner, wall);
                iterator.remove();
                continue;
            }
            if (grenade.elapsed >= grenade.totalTicks) {
                explode(owner, grenade.target.clone());
                iterator.remove();
                continue;
            }
            SayakaVfx.grenadeTrail(world, at);
        }
    }

    private Player nearestEnemyAlong(Player owner, World world, Location from, Location to) {
        if (world == null || from == null || to == null) {
            return null;
        }
        double radius = from.distance(to) + HIT_RADIUS + 0.5d;
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player candidate : to.getNearbyPlayers(radius)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate) || !isHostile(candidate)) {
                continue;
            }
            Location body = candidate.getLocation().clone().add(0d, 1.0d, 0d);
            double distance = pointSegmentDistance(body.toVector(), from.toVector(), to.toVector());
            if (distance <= HIT_RADIUS && distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private static Location firstSolidAlong(Location from, Location to) {
        if (from == null || to == null || from.getWorld() == null) {
            return null;
        }
        int samples = 4;
        for (int i = 1; i <= samples; i++) {
            double t = i / (double) samples;
            Location point = from.clone().add(to.toVector().subtract(from.toVector()).multiply(t));
            if (isSolid(point)) {
                return point;
            }
        }
        return null;
    }

    private static boolean isSolid(Location at) {
        return at != null && at.getBlock().getBoundingBox().getVolume() > 0d;
    }

    private static Location grenadePosition(Grenade grenade) {
        double t = Math.min(1d, grenade.elapsed / (double) grenade.totalTicks);
        Location at = grenade.origin.clone().add(grenade.target.toVector().subtract(grenade.origin.toVector()).multiply(t));
        at.add(0d, arcOffset(t, grenade.apex), 0d);
        return at;
    }

    private void explode(Player owner, Location at) {
        World world = at.getWorld();
        if (world == null) {
            return;
        }
        SayakaVfx.grenadeExplode(world, at, EXPLODE_RADIUS);
        SayakaSound.grenadeExplode(world, at);
        if (vitals != null) {
            for (Player victim : world.getNearbyPlayers(at, EXPLODE_RADIUS)) {
                if (victim == null || victim.equals(owner) || !isAlive(victim) || !isHostile(victim)) {
                    continue;
                }
                vitals.physicalDamage(victim, owner, EXPLODE_PHYSICAL);
                victim.setNoDamageTicks(0);
            }
        }
        int now = Bukkit.getCurrentTick();
        fields.add(new Field(world, at.clone(), now + FIELD_TICKS, now + FIELD_PULSE_TICKS));
    }

    private void advanceFields(Player owner, int now) {
        if (fields.isEmpty()) {
            return;
        }
        Iterator<Field> iterator = fields.iterator();
        while (iterator.hasNext()) {
            Field field = iterator.next();
            if (now > field.untilTick) {
                iterator.remove();
                continue;
            }
            if (now % 2 == 0) {
                SayakaVfx.fieldRing(field.world, field.center, FIELD_RADIUS, now);
            }
            if (now >= field.nextPulseTick) {
                field.nextPulseTick = now + FIELD_PULSE_TICKS;
                pulseField(owner, field, now);
            }
        }
    }

    private void pulseField(Player owner, Field field, int now) {
        SayakaVfx.fieldTickFlash(field.world, field.center, FIELD_RADIUS);
        SayakaSound.fieldTick(field.world, field.center);
        boolean caughtAnyone = false;
        for (Player victim : field.world.getNearbyPlayers(field.center, FIELD_RADIUS)) {
            if (victim == null || victim.equals(owner) || !isAlive(victim) || !isHostile(victim)) {
                continue;
            }
            int last = lastFieldHitTick.getOrDefault(victim.getUniqueId(), Integer.MIN_VALUE / 2);
            if (now - last < FIELD_DEDUPE_TICKS) {
                continue;   
            }
            lastFieldHitTick.put(victim.getUniqueId(), now);
            caughtAnyone = true;
            if (vitals != null) {
                vitals.trueDamage(victim, owner, FIELD_TRUE_PER_PULSE);
            }
            SayakaImbalance.add(victim.getUniqueId(), FIELD_IMBALANCE_PER_PULSE, now, owner.getUniqueId());
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                    FIELD_SLOW_TICKS, FIELD_SLOW_AMPLIFIER, true, false, true));
        }
        if (caughtAnyone && voice != null) {
            voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_GRENADE_FIELD);
        }
        if (owner.getWorld() == field.world
                && owner.getLocation().distanceSquared(field.center) <= FIELD_RADIUS * FIELD_RADIUS) {
            if (buff != null) {
                buff.applyPotionEffect(PotionEffectType.SPEED, SELF_BUFF_TICKS, SELF_SPEED_AMPLIFIER);
                buff.applyPotionEffect(PotionEffectType.REGENERATION, SELF_BUFF_TICKS, SELF_REGEN_AMPLIFIER);
            }
            SayakaVfx.fieldSelfBuff(field.world, owner.getLocation());
        }
    }

    private void sweepDedupe(int now) {
        if (++dedupeSweepTick < 200) {
            return;
        }
        dedupeSweepTick = 0;
        lastFieldHitTick.entrySet().removeIf(entry -> now - entry.getValue() > 400);
    }

    // ===== 施放与后座 =====

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || !canUse() || isCoolingDown()) {
            return;
        }
        if (ammo <= 0) {
            SayakaSound.grenadeDenied(owner.getWorld(), owner.getLocation());
            return;
        }
        if (energy == null || energy.current() < FIRE_ENERGY_COST) {
            SayakaSound.grenadeDenied(owner.getWorld(), owner.getLocation());
            if (voice != null) {
                voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_ENERGY_OUT);
            }
            return;
        }
        Location eye = owner.getEyeLocation();
        Location target = resolveLanding(eye);
        if (target == null || !energy.tryConsume(FIRE_ENERGY_COST)) {
            return;
        }
        ammo--;
        startCooldown(FIRE_INTERVAL_TICKS);
        Location origin = eye.clone();
        double horizontal = horizontalDistance(origin, target);
        int totalTicks = flightTicks(horizontal);
        double apex = arcApex(horizontal);
        grenades.add(new Grenade(origin, target, apex, totalTicks));
        SayakaVfx.grenadeMuzzle(owner.getWorld(), eye, eye.getDirection());
        SayakaSound.grenadeFire(owner.getWorld(), eye);
        SayakaSound.grenadeRecoil(owner.getWorld(), eye);
        applyRecoilKick(owner);
        applyScreenZoom(owner);
        if (voice != null) {
            voice.saySkill(owner, SayakaFloatingTextComponent.MOMENT_GRENADE_CAST);
        }
        requestRepaint();
    }

    /** 发射瞬间上抬视角模拟后座，使用保留动量的传送旗标并在到期后一次性归位。 */
    private void applyRecoilKick(Player owner) {
        recoilTicks = RECOIL_TICKS;
        recoilApplied = RECOIL_PITCH_DEGREES;
        Location loc = owner.getLocation();
        loc.setPitch(clampPitch(loc.getPitch() + RECOIL_PITCH_DEGREES));
        owner.teleport(loc, TELEPORT_KEEP_MOMENTUM);
    }

    private void tickRecoil(Player owner) {
        if (recoilTicks <= 0) {
            return;
        }
        recoilTicks--;
        if (recoilTicks > 0) {
            return;
        }
        restoreRecoil(owner);
    }

    /** 按当前俯仰角减去已施加的后座抬升量完成镜头归位，保留期间玩家自主转向。 */
    private void restoreRecoil(Player owner) {
        if (recoilApplied == 0d) {
            return;
        }
        Location loc = owner.getLocation();
        loc.setPitch(clampPitch(loc.getPitch() - recoilApplied));
        owner.teleport(loc, TELEPORT_KEEP_MOMENTUM);
        recoilApplied = 0d;
    }

    private static float clampPitch(double pitch) {
        return (float) Math.max(-90d, Math.min(90d, pitch));
    }

    /** 在未持有更高速度时施加短暂速度 I，近似客户端屏幕缩放效果。 */
    private void applyScreenZoom(Player owner) {
        PotionEffect existing = owner.getPotionEffect(PotionEffectType.SPEED);
        if (existing != null && existing.getAmplifier() > 0) {
            return;
        }
        owner.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ZOOM_TICKS, 0, true, false, false));
    }

    /** 沿视线射线查找首个实心方块并向下扫至地面，确保榴弹落点始终贴地。 */
    private static Location resolveLanding(Location eye) {
        if (eye == null || eye.getWorld() == null) {
            return null;
        }
        Vector direction = eye.getDirection();
        if (direction.lengthSquared() < 1.0E-6d) {
            return null;
        }
        Vector unit = direction.clone().normalize();
        double step = 0.25d;
        Location hit = null;
        for (double travelled = step; travelled <= RANGE_MAX + 1.0E-6d; travelled += step) {
            Location probe = eye.clone().add(unit.clone().multiply(travelled));
            if (isSolid(probe)) {
                hit = probe;
                break;
            }
        }
        Location raw = hit != null ? hit : eye.clone().add(unit.multiply(RANGE_MAX));
        return groundAt(raw.getWorld(), raw.getX(), raw.getZ(), raw.getY());
    }

    private static Location groundAt(World world, double x, double z, double fromY) {
        if (world == null) {
            return null;
        }
        Location probe = new Location(world, x, Math.min(world.getMaxHeight() - 1d, fromY), z);
        for (int i = 0; i < GROUND_SCAN_DEPTH; i++) {
            Block block = probe.getBlock();
            if (block.getBoundingBox().getVolume() > 0d) {
                return new Location(world, x, block.getBoundingBox().getMaxY() + 0.02d, z);
            }
            if (probe.getY() <= world.getMinHeight()) {
                break;
            }
            probe = probe.clone().add(0d, -1d, 0d);
        }
        return new Location(world, x, world.getMinHeight() + 0.02d, z);
    }

    public static double pointSegmentDistance(Vector point, Vector from, Vector to) {
        if (point == null || from == null || to == null) {
            return Double.MAX_VALUE;
        }
        Vector segment = to.clone().subtract(from);
        double lengthSquared = segment.lengthSquared();
        if (lengthSquared < 1.0E-9d) {
            return point.distance(from);
        }
        double t = point.clone().subtract(from).dot(segment) / lengthSquared;
        t = Math.max(0d, Math.min(1d, t));
        Vector closest = from.clone().add(segment.multiply(t));
        return point.distance(closest);
    }

    // ===== 纯函数 =====

    public static int flightTicks(double horizontalDistance) {
        return Math.max(FLIGHT_MIN_TICKS, (int) Math.ceil(Math.max(0d, horizontalDistance) / FLIGHT_SPEED_PER_TICK));
    }

    public static double recoilOffset(int remainingTicks) {
        return remainingTicks > 0 ? RECOIL_PITCH_DEGREES : 0d;
    }

    public static double arcApex(double horizontalDistance) {
        return Math.min(ARC_APEX_MAX, 1.0d + Math.max(0d, horizontalDistance) * 0.1d);
    }

    public static double arcOffset(double t, double apex) {
        double clamped = Math.max(0d, Math.min(1d, t));
        return 4d * Math.max(0d, apex) * clamped * (1d - clamped);
    }

    public static double horizontalDistance(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ===== 外观与读口 =====

    @Override
    protected boolean canUse() {
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    /** 构建技能物品，以物品数量表示剩余弹药，耗尽时切换结构空位并重写识别键。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (!canUse() || isCoolingDown()) {
            stack.setAmount(Math.max(1, Math.min(ammo, AMMO_MAX)));
            stack.setItemMeta(meta);
            return stack;
        }
        if (ammo <= 0) {
            stack.setType(Material.STRUCTURE_VOID);
            meta = stack.getItemMeta();
            if (meta == null) {
                return stack;
            }
            meta.displayName(nameWith(NamedTextColor.GRAY, " 榴弹耗尽"));
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            meta.getPersistentDataContainer().set(Skill.Utils.SKILL_KEY, PersistentDataType.STRING, getId());
            stack.setItemMeta(meta);
            stack.setAmount(1);
            return stack;
        }
        if (currentEnergy() < getEnergyCost()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
        } else if (ammo < AMMO_MAX) {
            meta.displayName(nameWith(NamedTextColor.GREEN, " 下一发 " + secondsText(regenRemainingTicks())));
        }
        stack.setItemMeta(meta);
        stack.setAmount(Math.max(1, Math.min(ammo, AMMO_MAX)));
        return stack;
    }

    private Component nameWith(NamedTextColor color, String suffix) {
        return getDisplayName().color(color).decorate(TextDecoration.BOLD)
                .append(Component.text(suffix).color(color).decorate(TextDecoration.BOLD));
    }

    private static String secondsText(int ticks) {
        return String.format("%.1fs", Math.max(0, ticks) / 20f);
    }

    public int regenRemainingTicks() {
        return AMMO_REGEN_TICKS - regenTick;
    }

    public int ammo() {
        return ammo;
    }

    private void requestRenderIfChanged() {
        if (render == null) {
            return;
        }
        String signature = ammo + "/" + (regenRemainingTicks() / 20);
        if (!signature.equals(lastRenderSignature)) {
            lastRenderSignature = signature;
            render.requestRepaint();
        }
    }

    private void requestRepaint() {
        lastRenderSignature = "";
        if (render != null) {
            render.requestRepaint();
        }
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    private boolean isHostile(Player player) {
        return faction == null || faction.isHostileTo(player.getUniqueId());
    }
}
