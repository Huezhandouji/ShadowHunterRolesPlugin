package com.shadowHunterRolesPlugin.roleComponent.custom.canglu;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastTrigger;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** 苍鹭三技能「湛蓝命运」，首次展开半径 25 格、持续 20 秒的领域，领域内可消耗能量突进并获得 4 秒 10 点伤害吸收，领域结束后进入 25 秒冷却。 */
public class HeronFateSkill extends Skill {

    public static final String ID = "cangluDestinySkill";

    public static final int ENERGY_COST = 10;
    public static final double DASH_DISTANCE = 8d;
    public static final int DASH_TICKS = 3;
    public static final double ABSORPTION_AMOUNT = 10d;
    public static final int ABSORPTION_TICKS = 80;
    public static final double DOMAIN_RADIUS = 25d;
    public static final int DOMAIN_TICKS = 400;
    public static final int DASH_COOLDOWN_TICKS = 80;
    public static final int COOLDOWN_AFTER_DOMAIN = 500;

    private static final Sound[] DISCS = {
            Sound.MUSIC_DISC_CAT, Sound.MUSIC_DISC_BLOCKS, Sound.MUSIC_DISC_CHIRP,
            Sound.MUSIC_DISC_FAR, Sound.MUSIC_DISC_MALL, Sound.MUSIC_DISC_STRAD
    };

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private SanTEComponent sante;
    private BuffComponent buff;
    private HeronTraumaPassive trauma;

    private Location domainCenter;
    private int domainTicks;
    private int dashCooldown;
    private int absorptionUntilTick;
    private int phase;
    private final List<ItemDisplay> swords = new ArrayList<>();
    private boolean sinking;
    private int sinkTicks;
    private int swordAnim;
    private HeronFloatingTextComponent voice;

    public HeronFateSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<HeronFateSkill> {

        public Specification() {
            super(
                    Component.text("湛蓝命运"),
                    List.of(
                            Component.text("突进 8 格（抗性 IV / 10 点吸收 4 秒 / 回 8 SanTE / 2 层创伤）"),
                            Component.text("展开半径 25 格、持续 20 秒的领域"),
                            Component.text("领域内本技能 CD 4 秒，只能突进"),
                            Component.text("领域内攻击额外 +1 真实伤害"),
                            Component.text("每次使用消耗 10 能量"),
                            Component.text("领域结束后进入 25 秒冷却")
                    ),
                    COOLDOWN_AFTER_DOMAIN,
                    ENERGY_COST,
                    Material.END_CRYSTAL
            );
            requires(VitalsComponent.class).requires(EnergyComponent.class).requires(SanTEComponent.class)
                    .requires(BuffComponent.class).requires(HeronTraumaPassive.class);
        }

        @Override
        public HeronFateSkill create(String id, ComponentServicesPort services) {
            return new HeronFateSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = getComponent(VitalsComponent.class);
        energy = getComponent(EnergyComponent.class);
        sante = getComponent(SanTEComponent.class);
        buff = getComponent(BuffComponent.class);
        trauma = getComponent(HeronTraumaPassive.class);
        voice = getComponent(HeronFloatingTextComponent.class);
    }

    @Override
    public void stop() {
        removeSwords();
        Player player = svc().self().player();
        if (absorptionUntilTick > 0 && player != null && player.getAbsorptionAmount() <= ABSORPTION_AMOUNT) {
            player.setAbsorptionAmount(0d);
        }
        absorptionUntilTick = 0;
    }

    @Override
    public void onCast(CastSignal signal) {
        Player player = svc().self().player();
        if (player == null || !buff.canCastSkill()) {
            return;
        }
        if (signal.trigger() != CastTrigger.RIGHT_CLICK) {
            return;
        }
        if (sinking) {
            return;
        }
        if (domainCenter == null) {
            if (isCoolingDown() || !spendEnergy(player)) {
                return;
            }
            openDomain(player);
            dash(player);
            return;
        }
        if (dashCooldown > 0 || isCoolingDown() || !spendEnergy(player)) {
            return;
        }
        dash(player);
        dashCooldown = DASH_COOLDOWN_TICKS;
        startCooldown(DASH_COOLDOWN_TICKS);
    }

    /** 统一校验并消耗 10 点能量。 */
    private boolean spendEnergy(Player player) {
        if (energy == null) {
            return false;
        }
        if (energy.current() < ENERGY_COST || !energy.tryConsume(ENERGY_COST)) {
            if (player != null) {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.6f);
            }
            return false;
        }
        return true;
    }

    private void openDomain(Player player) {
        domainCenter = player.getLocation().clone();
        domainTicks = 0;
        phase = 0;
        sinking = false;
        spawnSwords(player);
        if (voice != null) { voice.sayMoment(player, HeronFloatingTextComponent.MOMENT_DOMAIN); }
        player.getWorld().playSound(player.getLocation(), DISCS[java.util.concurrent.ThreadLocalRandom.current().nextInt(DISCS.length)],
                1.0f, 1.0f);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_3, 1f, 0.7f);
    }

    private void dash(Player player) {
        Vector dir = player.getEyeLocation().getDirection().setY(0).normalize();
        Location target = player.getLocation().clone();
        RayTraceResult hit = player.getWorld().rayTraceBlocks(player.getEyeLocation(), dir, DASH_DISTANCE,
                org.bukkit.FluidCollisionMode.NEVER, true);
        double distance = hit == null ? DASH_DISTANCE
                : Math.max(0d, player.getEyeLocation().toVector().distance(hit.getHitPosition()) - 1d);
        target.add(dir.clone().multiply(distance));
        player.teleport(target);
        player.setFallDistance(0f);
        buff.applyPotionEffect(PotionEffectType.RESISTANCE, 20, 3, true, false);
        applyAbsorption(player);
        sante.increase(8);
        if (trauma != null) {
            trauma.requestAddStackCount(2);
        }
        for (int i = 0; i < 20; i++) {
            Location at = player.getLocation().add(0d, 0.4d + i * 0.08d, 0d)
                    .add(dir.clone().multiply(-i * 0.25d));
            player.getWorld().spawnParticle(Particle.DUST, at, 1, 0.1d, 0.1d, 0.1d, 0d,
                    new Particle.DustOptions(Color.fromRGB(120, 200, 255), 1.1f));
        }
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.4f);
    }

    /** 施加持续 4 秒的 10 点伤害吸收并记录到期刻。 */
    private void applyAbsorption(Player player) {
        player.setAbsorptionAmount(ABSORPTION_AMOUNT);
        absorptionUntilTick = org.bukkit.Bukkit.getCurrentTick() + ABSORPTION_TICKS;
    }

    /** 吸收到期后仅清除不超过本技能数值的吸收层，避免覆盖其他更高吸收效果。 */
    private void tickAbsorption() {
        if (absorptionUntilTick <= 0 || org.bukkit.Bukkit.getCurrentTick() < absorptionUntilTick) {
            return;
        }
        absorptionUntilTick = 0;
        Player player = svc().self().player();
        if (player != null && player.getAbsorptionAmount() <= ABSORPTION_AMOUNT) {
            player.setAbsorptionAmount(0d);
        }
    }

    @Override
    public void update() {
        if (dashCooldown > 0) {
            dashCooldown--;
        }
        tickAbsorption();
        if (domainCenter == null) {
            return;
        }
        if (sinking) {
            tickSink();
            return;
        }
        Player player = svc().self().player();
        if (player == null || !player.isOnline() || player.isDead()) {
            endDomain(false);
            return;
        }
        if (++domainTicks >= DOMAIN_TICKS) {
            endDomain(true);
            return;
        }
        if (player.getWorld() != domainCenter.getWorld()
                || player.getLocation().distanceSquared(domainCenter) > DOMAIN_RADIUS * DOMAIN_RADIUS) {
            endDomain(true);
            return;
        }
        phase++;
        drawCircle(domainCenter);
        animateSwords(player);
    }

    private void drawCircle(Location center) {
        for (int i = 0; i < 90; i++) {
            double a = Math.toRadians(i * 4d + phase);
            Location at = center.clone().add(Math.cos(a) * DOMAIN_RADIUS, 0.15d, Math.sin(a) * DOMAIN_RADIUS);
            center.getWorld().spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                    new Particle.DustOptions(Color.fromRGB(110, 190, 250), 1.2f));
        }
        if (phase % 10 == 0) {
            for (int i = 0; i < 24; i++) {
                double a = Math.toRadians(i * 15d - phase * 2d);
                Location at = center.clone().add(Math.cos(a) * 6d, 0.2d, Math.sin(a) * 6d);
                center.getWorld().spawnParticle(Particle.END_ROD, at, 1, 0d, 0d, 0d, 0d);
            }
        }
    }

    private void spawnSwords(Player player) {
        removeSwords();
        swordAnim = 0;
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(i * 90d);
            Location at = domainCenter.clone().add(Math.cos(a) * (DOMAIN_RADIUS - 2d), 1.0d,
                    Math.sin(a) * (DOMAIN_RADIUS - 2d));
            ItemDisplay sword = (ItemDisplay) player.getWorld().spawnEntity(at, org.bukkit.entity.EntityType.ITEM_DISPLAY);
            sword.setItemStack(new ItemStack(Material.DIAMOND_SWORD));
            sword.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            sword.setBillboard(Display.Billboard.FIXED);
            sword.setGravity(false);
            sword.setInvulnerable(true);
            sword.setPersistent(false);
            sword.setSilent(true);
            sword.setViewRange(3f);
            sword.setTransformation(new Transformation(new Vector3f(),
                    new Quaternionf(new AxisAngle4f((float) Math.toRadians(-135d), 0, 0, 1)),
                    new Vector3f(6f), new Quaternionf()));
            swords.add(sword);
        }
    }

    /** 推进领域边缘四把巨剑的提起、下砸与公转动画。 */
    private void animateSwords(Player player) {
        swordAnim++;
        double y;
        if (swordAnim <= 10) {
            y = 1.0d + 5.0d * swordAnim / 10d;
        } else if (swordAnim <= 16) {
            y = 6.0d;
        } else if (swordAnim <= 20) {
            y = 6.0d - 5.0d * (swordAnim - 16) / 4d;
        } else {
            y = 1.0d;
        }
        for (int i = 0; i < swords.size(); i++) {
            ItemDisplay sword = swords.get(i);
            if (sword == null || !sword.isValid()) {
                continue;
            }
            double a = Math.toRadians(i * 90d + Math.max(0, swordAnim - 20) * 2d);
            Location at = domainCenter.clone().add(Math.cos(a) * (DOMAIN_RADIUS - 2d), y,
                    Math.sin(a) * (DOMAIN_RADIUS - 2d));
            sword.teleport(at);
            sword.setTransformation(new Transformation(new Vector3f(),
                    new Quaternionf(new AxisAngle4f((float) Math.toRadians(-135d), 0, 0, 1)),
                    new Vector3f(6f), new Quaternionf()));
            if (swordAnim % 2 == 0) {
                for (int k = 0; k < 3; k++) {
                    Location spark = at.clone().add(0d, 1.0d + k * 2.2d, 0d);
                    at.getWorld().spawnParticle(Particle.DUST, spark, 1, 0.15d, 0.3d, 0.15d, 0d,
                            new Particle.DustOptions(Color.fromRGB(120, 200, 255), 1.1f));
                }
            }
        }
        if (swordAnim == 20 && domainCenter != null) {
            for (int i = 0; i < 4; i++) {
                double a = Math.toRadians(i * 90d);
                Location base = domainCenter.clone().add(Math.cos(a) * (DOMAIN_RADIUS - 2d), 0.2d,
                        Math.sin(a) * (DOMAIN_RADIUS - 2d));
                for (int k = 0; k < 24; k++) {
                    double ra = Math.toRadians(k * 15d);
                    Location at = base.clone().add(Math.cos(ra) * 1.2d, 0d, Math.sin(ra) * 1.2d);
                    base.getWorld().spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                            new Particle.DustOptions(Color.fromRGB(170, 230, 255), 1.2f));
                }
                base.getWorld().spawnParticle(Particle.SWEEP_ATTACK, base, 1, 0d, 0d, 0d, 0d);
            }
            player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.8f, 0.6f);
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.6f, 0.7f);
        }
    }

    private void endDomain(boolean startCooldown) {
        if (sinking) {
            return;
        }
        sinking = true;
        sinkTicks = 0;
        if (startCooldown) {
            startCooldown(COOLDOWN_AFTER_DOMAIN);
        }
    }

    private void tickSink() {
        sinkTicks++;
        float scale = Math.max(0f, 6f * (1f - sinkTicks / 12f));
        for (ItemDisplay sword : swords) {
            if (sword != null && sword.isValid()) {
                sword.teleport(sword.getLocation().subtract(0d, 0.15d, 0d));
                sword.setTransformation(new Transformation(new Vector3f(),
                        new Quaternionf(new AxisAngle4f((float) Math.toRadians(-135d), 0, 0, 1)),
                        new Vector3f(scale), new Quaternionf()));
                if (sinkTicks >= 12) {
                    sword.remove();
                }
            }
        }
        if (sinkTicks >= 12) {
            swords.clear();
            domainCenter = null;
            sinking = false;
        }
    }

    private void removeSwords() {
        for (ItemDisplay sword : swords) {
            if (sword != null && sword.isValid()) {
                sword.remove();
            }
        }
        swords.clear();
    }

    public boolean isInDomain(Player target) {
        return domainCenter != null && target != null
                && target.getWorld() == domainCenter.getWorld()
                && target.getLocation().distanceSquared(domainCenter) <= DOMAIN_RADIUS * DOMAIN_RADIUS;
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
