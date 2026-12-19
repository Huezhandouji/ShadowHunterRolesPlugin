package com.shadowHunterRolesPlugin.roleComponent.custom.canglu;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/** 苍鹭二技能「旋律选取」，双存储勾爪，左键抛出命中敌人或方块后再次释放可拉拽自身并获抗性 IV，附着期间双击蹲下可主动取消。 */
public class HeronHookSkill extends Skill {

    public static final String ID = "cangluMelodySelectionSkill";

    public static final int MAX_CHARGES = 2;
    public static final int CHARGE_TICKS = 240;
    public static final int CHARGE_ENERGY = 10;
    public static final int COOLDOWN = 10;
    public static final double SPEED = 2.0d;
    public static final double MAX_DISTANCE = 50d;
    public static final double HIT_RADIUS = 1.5d;
    public static final int ATTACH_TICKS = 100;
    public static final double HOOK_DAMAGE = 8d;
    public static final int SANTE_MIN = 4;
    public static final int SANTE_MAX = 6;

    public static final int PULL_MAX_TICKS = 60;

    public static final int DOUBLE_SNEAK_WINDOW_TICKS = 3;

    private enum Mode {IDLE, FLYING, ATTACHED, PULLING}

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private SanTEComponent sante;
    private FactionComponent faction;
    private BuffComponent buff;
    private HeronFloatingTextComponent voice;

    private Mode mode = Mode.IDLE;
    private ItemDisplay display;
    private ItemDisplay display2;
    private Location hookPos;
    private Vector dir = new Vector(0, 0, 1);
    private double flown;
    private int attachTicks;
    private UUID stuckEntity;
    private int charges = MAX_CHARGES;
    private int chargeTimer;
    private int phase;
    private com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent render;
    private int redFlash;
    private Location pullTarget;
    private boolean chargeSpent;
    private boolean hitGlow;

    private int pullTicks;

    private boolean wasSneaking;

    private int lastSneakPressPhase = -1;

    public HeronHookSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<HeronHookSkill> {

        public Specification() {
            super(
                    Component.text("旋律选取"),
                    java.util.List.of(
                            Component.text("抛出勾爪（40 格/秒，最远 50 格）"),
                            Component.text("命中敌人：8 物理 + 4~6 特殊值"),
                            Component.text("再次释放把自己拉过去（抗性 IV）"),
                            Component.text("双存储，12 秒恢复一个（10 能量；缺能则不恢复）"),
                            Component.text("附着期间只能使用右枪")
                    ),
                    COOLDOWN,
                    0,
                    Material.LAPIS_LAZULI
            );
            requires(VitalsComponent.class).requires(EnergyComponent.class).requires(SanTEComponent.class)
                    .requires(FactionComponent.class).requires(BuffComponent.class);
        }

        @Override
        public HeronHookSkill create(String id, ComponentServicesPort services) {
            return new HeronHookSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = getComponent(VitalsComponent.class);
        energy = getComponent(EnergyComponent.class);
        sante = getComponent(SanTEComponent.class);
        faction = getComponent(FactionComponent.class);
        buff = getComponent(BuffComponent.class);
        render = getComponent(com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent.class);
        voice = getComponent(HeronFloatingTextComponent.class);
        pullTicks = 0;
        wasSneaking = false;
        lastSneakPressPhase = -1;
    }

    @Override
    public void stop() {
        clearHook();
    }

    @Override
    public void onCast(CastSignal signal) {
        Player player = svc().self().player();
        if (player == null || signal.trigger() != CastTrigger.RIGHT_CLICK || !canUse()) {
            return;
        }
        if (mode == Mode.ATTACHED) {
            startPull(player);
        } else if (mode == Mode.IDLE) {
            launch(player);
        }
    }

    private void launch(Player player) {
        if (charges <= 0) {
            return;
        }
        chargeSpent = false;
        hitGlow = false;
        Vector look = player.getEyeLocation().getDirection().normalize();
        Vector right = look.clone().crossProduct(new Vector(0, 1, 0));
        if(right.lengthSquared() < 1e-6){ right = new Vector(1, 0, 0); }
        right.normalize();
        hookPos = anchor(player).add(look.clone().multiply(0.8d));
        dir = look;
        mode = Mode.FLYING;
        flown = 0d;
        spawnDisplay(player);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_THROW, 0.9f, 1.3f);
    }

    private void spawnDisplay(Player player) {
        display = (ItemDisplay) player.getWorld().spawnEntity(hookPos, org.bukkit.entity.EntityType.ITEM_DISPLAY);
        display.setItemStack(new ItemStack(Material.DIAMOND_PICKAXE));
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        display.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
        display.setGravity(false);
        display.setInvulnerable(true);
        display.setPersistent(false);
        display.setSilent(true);
        display.setViewRange(1.5f);
        display.setRotation(player.getLocation().getYaw(), 0f);
        display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(0.45f), new Quaternionf(new AxisAngle4f((float) Math.PI / 4f, 0, 0, 1))));
        display2 = (ItemDisplay) player.getWorld().spawnEntity(hookPos, org.bukkit.entity.EntityType.ITEM_DISPLAY);
        display2.setItemStack(new ItemStack(Material.DIAMOND_PICKAXE));
        display2.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        display2.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
        display2.setGravity(false);
        display2.setInvulnerable(true);
        display2.setPersistent(false);
        display2.setSilent(true);
        display2.setViewRange(1.5f);
        display2.setRotation(player.getLocation().getYaw(), 0f);
        display2.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                new Vector3f(0.45f), new Quaternionf(new AxisAngle4f((float) Math.PI / 4f, 1, 0, 0))));
    }

    @Override
    public void update() {
        Player player = svc().self().player();
        if (player == null || !player.isOnline()) {
            clearHook();
            return;
        }
        phase++;
        advanceChargeRegen();
        if (mode == Mode.IDLE) {
            wasSneaking = player.isSneaking();
            lastSneakPressPhase = -1;
        } else if (detectDoubleSneak(player)) {
            cancelHookByDoubleSneak(player);
            return;
        }
        switch (mode) {
            case FLYING -> tickFlying(player);
            case ATTACHED -> tickAttached(player);
            case PULLING -> tickPulling(player);
            default -> {
            }
        }
        if (charges < MAX_CHARGES && phase % 2 == 0) {
            syncItem();
        }
    }

    /** 推进双存储回复计时，满仓时不计时也不耗能，能量不足时跳过本拍。 */
    private void advanceChargeRegen() {
        if (charges >= MAX_CHARGES) {
            chargeTimer = 0;
            return;
        }
        if (++chargeTimer < CHARGE_TICKS) {
            return;
        }
        chargeTimer = 0;
        int available = energy != null ? energy.current() : 0;
        if (!shouldRegenCharge(charges, MAX_CHARGES, available)) {
            return;
        }
        if (energy.tryConsume(CHARGE_ENERGY)) {
            charges++;
            syncItem();
        }
    }

    public static boolean shouldRegenCharge(int charges, int maxCharges, int energy) {
        return charges < maxCharges && energy >= CHARGE_ENERGY;
    }

    private void tickFlying(Player player) {
        if (display == null || !display.isValid() || hookPos == null) {
            clearHook();
            return;
        }
        Location next = hookPos.clone().add(dir.clone().multiply(SPEED));
        flown += SPEED;
        RayTraceResult blockHit = hookPos.getWorld().rayTraceBlocks(hookPos, dir, SPEED,
                org.bukkit.FluidCollisionMode.NEVER, true);
        Player victim = findVictim(player, hookPos, next);
        if (victim != null) {
            hit(player, victim, next);
            return;
        }
        if (blockHit != null) {
            hookPos = blockHit.getHitPosition().toLocation(hookPos.getWorld())
                    .add(dir.clone().multiply(-0.1d));
            spendCharge();
            mode = Mode.ATTACHED;
            attachTicks = 0;
            redFlash = 3;
            display.teleport(hookPos);
            if (display2 != null && display2.isValid()) { display2.teleport(hookPos); }
            player.getWorld().playSound(hookPos, Sound.BLOCK_CHAIN_PLACE, 0.8f, 1.4f);
            return;
        }
        if (flown >= MAX_DISTANCE) {
            clearHook();
            return;
        }
        hookPos = next;
        display.teleport(hookPos);
        if (display2 != null && display2.isValid()) { display2.teleport(hookPos); }
        rope(player, hookPos, 0.5d, false);
        if (phase % 5 == 0) {
            player.getWorld().spawnParticle(Particle.DUST, hookPos, 8, 0.08d, 0.08d, 0.08d, 0d,
                    new Particle.DustOptions(Color.fromRGB(160, 220, 255), 1.2f));
        }
    }

    private void tickAttached(Player player) {
        if (hookPos == null || display == null || !display.isValid()) {
            clearHook();
            return;
        }
        if (stuckEntity != null) {
            Player target = org.bukkit.Bukkit.getPlayer(stuckEntity);
            if (target == null || !target.isOnline() || target.isDead()) {
                clearHook();
                return;
            }
            hookPos = target.getLocation().add(0d, 0.9d, 0d);
            display.teleport(hookPos);
            if (display2 != null && display2.isValid()) { display2.teleport(hookPos); }
        }
        rope(player, hookPos, 0.02d, redFlash > 0);
        if (redFlash > 0) { redFlash--; }
        if (++attachTicks >= ATTACH_TICKS
                || player.getLocation().distanceSquared(hookPos) > MAX_DISTANCE * MAX_DISTANCE) {
            clearHook();
        }
    }

    private void startPull(Player player) {
        mode = Mode.PULLING;
        pullTicks = 0;
        Player target = stuckEntity == null ? null : org.bukkit.Bukkit.getPlayer(stuckEntity);
        pullTarget = (target != null && target.isOnline() && !target.isDead())
                ? target.getLocation().clone()
                : safeStand(hookPos);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 0.9f, 1.2f);
    }

    private void tickPulling(Player player) {
        if (hookPos == null || display == null || !display.isValid()) {
            clearHook();
            return;
        }
        if (shouldAbortPull(++pullTicks)) {
            timeOutPull(player);
            return;
        }
        Location dest = pullTarget != null ? pullTarget : hookPos;
        Location aim = dest.clone().add(0d, 1.0d, 0d);
        Vector delta = aim.toVector().subtract(player.getEyeLocation().toVector());
        double distance = delta.length();
        if (distance <= 1.6d) {
            Location landing = safeStand(dest);
            Location view = player.getLocation();
            landing.setYaw(view.getYaw());
            landing.setPitch(view.getPitch());
            player.teleport(landing);
            player.setVelocity(new Vector(0, 0, 0));
            player.setFallDistance(0f);
            clearHook();
            return;
        }
        Vector step = delta.normalize().multiply(Math.min(SPEED, Math.max(0.25d, distance - 1.2d)));
        player.setVelocity(step);
        player.setFallDistance(0f);
        player.getWorld().spawnParticle(Particle.DUST, player.getLocation().add(0d, 0.5d, 0d), 1,
                0.1d, 0.1d, 0.1d, 0d, new Particle.DustOptions(Color.fromRGB(200, 240, 255), 1f));
        buff.applyPotionEffect(PotionEffectType.RESISTANCE, 20, 3, true, false);
    }

    private Location safeStand(Location at) {
        org.bukkit.World world = at.getWorld();
        int bx = at.getBlockX();
        int bz = at.getBlockZ();
        int startY = at.getBlockY();
        for (int dy = 0; dy <= 5; dy++) {
            int y = startY + dy;
            Location feet = new Location(world, bx + 0.5d, y, bz + 0.5d);
            boolean air = feet.getBlock().isPassable() && feet.clone().add(0d, 1d, 0d).getBlock().isPassable();
            boolean floor = feet.clone().add(0d, -1d, 0d).getBlock().getType().isSolid();
            if (air && floor) {
                return feet;
            }
        }
        return at.clone().add(0d, 1.2d, 0d);
    }

    private Player findVictim(Player shooter, Location from, Location to) {
        for (Player candidate : from.getNearbyPlayers(1.8d)) {
            if (candidate == null || candidate.equals(shooter) || !faction.isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            if (candidate.getLocation().add(0d, 0.9d, 0d).distanceSquared(to) <= HIT_RADIUS * HIT_RADIUS) {
                return candidate;
            }
        }
        return null;
    }

    private void hit(Player player, Player victim, Location at) {
        vitals.physicalDamage(victim, player, HOOK_DAMAGE);
        sante.decreaseSanTE(victim.getUniqueId(),
                SANTE_MIN + java.util.concurrent.ThreadLocalRandom.current()
                        .nextInt(SANTE_MAX - SANTE_MIN + 1));
        stuckEntity = victim.getUniqueId();
        hookPos = victim.getLocation().add(0d, 0.9d, 0d);
        spendCharge();
        mode = Mode.ATTACHED;
        attachTicks = 0;
        redFlash = 3;
        display.teleport(hookPos);
        player.getWorld().playSound(at, Sound.ENTITY_ARROW_HIT, 0.9f, 0.8f);
        if (voice != null) { voice.sayMoment(player, HeronFloatingTextComponent.MOMENT_HOOK); }
        player.getWorld().spawnParticle(Particle.CRIT, at, 8, 0.2d, 0.2d, 0.2d, 0.1d);
    }

    private Location anchor(Player player) {
        Vector look = player.getEyeLocation().getDirection().setY(0);
        if (look.lengthSquared() < 1e-6) { look = new Vector(0, 0, 1); }
        look.normalize();
        Vector right = look.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 1e-6) { right = new Vector(1, 0, 0); }
        right.normalize();
        return player.getLocation().add(0d, 1.0d, 0d)
                .add(right.multiply(-0.38d))
                .add(look.multiply(0.3d));
    }

    private void rope(Player player, Location point, double sag, boolean red) {
        Location from = anchor(player);
        Vector delta = point.toVector().subtract(from.toVector());
        int steps = Math.max(4, (int) (delta.length() * 2));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double wave = Math.sin(t * Math.PI) * sag;
            Location at = from.clone().add(delta.clone().multiply(t)).add(0d, -wave, 0d);
            player.getWorld().spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions(red ? Color.fromRGB(255, 70, 70)
                            : Color.fromRGB(245, 248, 255), red ? 1.1f : 0.8f));
        }
    }

    private void spendCharge() {
        if (chargeSpent) {
            return;
        }
        chargeSpent = true;
        hitGlow = true;
        if (charges > 0) {
            charges--;
            syncItem();
        }
    }

    /** 判断两次按下蹲下是否落在双击取消窗口内。 */
    public static boolean withinDoubleSneakWindow(int firstPressPhase, int secondPressPhase) {
        return secondPressPhase > firstPressPhase
                && secondPressPhase - firstPressPhase <= DOUBLE_SNEAK_WINDOW_TICKS;
    }

    /** 判断累计拉拽刻数是否已达到 3 秒上限。 */
    public static boolean shouldAbortPull(int pullTicks) {
        return pullTicks >= PULL_MAX_TICKS;
    }

    private boolean detectDoubleSneak(Player player) {
        boolean sneaking = player.isSneaking();
        boolean pressed = sneaking && !wasSneaking;
        wasSneaking = sneaking;
        if (!pressed) {
            return false;
        }
        if (lastSneakPressPhase >= 0 && withinDoubleSneakWindow(lastSneakPressPhase, phase)) {
            lastSneakPressPhase = -1;
            return true;
        }
        lastSneakPressPhase = phase;
        return false;
    }

    private void cancelHookByDoubleSneak(Player player) {
        boolean pulling = mode == Mode.PULLING;
        clearHook();
        if (pulling) {
            player.setVelocity(new Vector(0, 0, 0));
            player.setFallDistance(0f);
        }
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.7f, 1.5f);
    }

    private void timeOutPull(Player player) {
        clearHook();
        player.setVelocity(new Vector(0, 0, 0));
        player.setFallDistance(0f);
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_CHAIN_BREAK, 0.8f, 0.9f);
    }

    public boolean isAttached() {
        return mode == Mode.ATTACHED;
    }

    private void clearHook() {
        if (display != null && display.isValid()) {
            display.remove();
        }
        if (display2 != null && display2.isValid()) {
            display2.remove();
        }
        display2 = null;
        display = null;
        hookPos = null;
        pullTarget = null;
        stuckEntity = null;
        pullTicks = 0;
        mode = Mode.IDLE;
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        String skillId = null;
        ItemMeta baseMeta = stack.getItemMeta();
        if (baseMeta != null) {
            skillId = baseMeta.getPersistentDataContainer()
                    .get(Skill.Utils.SKILL_KEY, PersistentDataType.STRING);
        }
        String name = "旋律选取";
        if (charges <= 0) {
            stack.setType(Material.STRUCTURE_VOID);
            stack.setAmount(1);
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        Component display = Component.text(name,
                        hitGlow ? NamedTextColor.RED : NamedTextColor.AQUA)
                .decorate(TextDecoration.BOLD)
                .append(Component.text("  " + charges + "/" + MAX_CHARGES, NamedTextColor.WHITE));
        if (charges < MAX_CHARGES) {
            int available = energy != null ? energy.current() : 0;
            if (!shouldRegenCharge(charges, MAX_CHARGES, available)) {
                display = display.append(Component.text("  缺能", NamedTextColor.RED));
            } else {
                double remain = Math.max(0d, CHARGE_TICKS - chargeTimer) / 20d;
                display = display.append(Component.text(
                        "  " + String.format(java.util.Locale.ROOT, "%.1f", remain) + "s", NamedTextColor.GRAY));
            }
        }
        meta.displayName(display);
        if (charges <= 0 && skillId != null) {
            meta.getPersistentDataContainer().set(Skill.Utils.SKILL_KEY, PersistentDataType.STRING, skillId);
        }
        meta.setEnchantmentGlintOverride(hitGlow);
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
        return energy == null ? 0 : energy.current();
    }
}
