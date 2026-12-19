package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.BowWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** 冷识主武器「Lether」，原版拉弓射出带流连标记的箭矢并联动共鸣组件，同时具备按武器攻速结算的近战攻击。 */
public class LetheMainWeapon extends BowWeapon {

    public static final String ID = "lethe_main_weapon";

    private static final int COOLDOWN_TICKS = 0;

    // ===== 近战与附魔参数 =====

    private static final double MELEE_PHYSICAL_DAMAGE = 8d;

    private static final int MELEE_SANTE_MIN = 3;

    private static final int MELEE_SANTE_MAX = 6;

    private static final double MELEE_KNOCKBACK_STRENGTH = 1.2d;

    private static final double MELEE_ATTACK_SPEED_TOTAL = 4.0d;

    private static final float MELEE_FULL_CHARGE = 0.99f;

    private static final int KNOCKBACK_LEVEL = 4;
    private static final int SHARPNESS_LEVEL = 6;
    private static final int POWER_LEVEL = 3;
    private static final int PUNCH_LEVEL = 1;

    private static final Component DISPLAY_NAME =
            Component.text("Lether", NamedTextColor.AQUA).decorate(TextDecoration.BOLD);

    // ===== 协作组件 =====

    private LetheResonanceComponent resonance;

    private BuffComponent buff;

    private FactionComponent faction;

    private VitalsComponent vitals;

    private SanTEComponent sante;

    public LetheMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends BowWeapon.Specification<LetheMainWeapon> {

        public Specification() {
            super(DISPLAY_NAME,
                    List.of(
                            Component.text("离弦：箭矢被打上「流连」标记"),
                            Component.text("标记命中敌人：扣除其10点特殊值，并造成4点真实伤害"),
                            Component.text("箭矢落地/失效：在停点生成半径3的共鸣圈"),
                            Component.text("共鸣圈：每0.25秒对圈内敌人造成1点真实伤害与2点特殊值伤害"),
                            Component.text("共鸣圈伤害兑现5次后消散；可被「召圣」抬升、召回或引爆"),
                            Component.text("血泪箭与普通箭同样会被标记（血泪由箭袋持续补给）"),
                            Component.text("附魔：击退4 / 锋利6 / 力量3 / 冲击1"),
                            Component.text("近战：8 物理 + 3~6 特殊值，击退 1.2；无插件CD（由本武器攻速决定）"),
                            Component.text("右键拉弓归原版；本武器没有冷却")
                    ),
                    COOLDOWN_TICKS,
                    Material.BOW);
            requires(LetheResonanceComponent.class)
                    .requires(BuffComponent.class)
                    .requires(FactionComponent.class)
                    .requires(VitalsComponent.class)
                    .requires(SanTEComponent.class);
        }

        @Override
        public LetheMainWeapon create(String id, ComponentServicesPort services) {
            return new LetheMainWeapon(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        resonance = svc().components().get(LetheResonanceComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
    }

    @Override
    public void stop() {
        resonance = null;
        buff = null;
        faction = null;
        vitals = null;
        sante = null;
    }

    // ===== 箭矢离弦 =====

    @Override
    public void onShoot(ShootSignal signal) {
        if (signal == null || !(signal.projectile() instanceof AbstractArrow projectile)) {
            return;
        }
        boolean bloodTear = isBloodTear(projectile);
        if (resonance != null) {
            resonance.markArrow(projectile, bloodTear);
        }
        World world = projectile.getWorld();
        if (world == null) {
            return;
        }
        Location at = projectile.getLocation();
        Player self = selfPlayer();
        LetheVfx.arrowMarkTrail(world, self != null ? self.getEyeLocation() : at, at);
        LetheSound.bowShoot(world, at);
    }

    // ===== 箭矢命中 =====

    @Override
    public void onProjectileHit(ProjectileHitSignal signal) {
        if (signal == null || signal.projectile() == null) {
            return;
        }
        Projectile projectile = signal.projectile();
        Location at = projectile.getLocation().clone();
        World world = projectile.getWorld();
        Player self = selfPlayer();

        if (self != null && signal.hitEntity() instanceof Player victim && isHostileVictim(self, victim)) {
            if (resonance != null) {
                resonance.onMarkedArrowHit(projectile, victim);
            }
        }
        if (resonance != null) {
            resonance.onMarkedArrowStopped(projectile);
        }
        projectile.remove();

        if (world != null) {
            LetheVfx.arrowMarkHit(world, at);
            LetheSound.arrowHit(world, at);
        }
    }

    // ===== 近战命中 =====

    @Override
    public void onAttack(AttackSignal signal) {
        if (signal == null || signal.victim() == null) {
            return;
        }
        Player self = selfPlayer();
        if (self == null || !self.isOnline() || self.isDead() || !canUse()) {
            return;
        }
        if (self.getAttackCooldown() < MELEE_FULL_CHARGE) {
            return;
        }
        Player victim = signal.victim();
        if (vitals != null) {
            vitals.physicalDamage(victim, self, MELEE_PHYSICAL_DAMAGE, MELEE_KNOCKBACK_STRENGTH);
        }
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(),
                    ThreadLocalRandom.current().nextInt(MELEE_SANTE_MIN, MELEE_SANTE_MAX + 1));
        }
        victim.setNoDamageTicks(0);
        World world = victim.getWorld();
        if (world != null) {
            Location at = victim.getLocation().add(0d, 1.0d, 0d);
            LetheVfx.arrowMarkHit(world, at);
            LetheSound.meleeHit(world, at);
        }
    }

    // ===== 基类契约与外观 =====

    @Override
    protected boolean canUse() {
        return buff == null || buff.canUseMainWeapon();
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.addEnchant(Enchantment.KNOCKBACK, KNOCKBACK_LEVEL, true);
        meta.addEnchant(Enchantment.SHARPNESS, SHARPNESS_LEVEL, true);
        meta.addEnchant(Enchantment.POWER, POWER_LEVEL, true);
        meta.addEnchant(Enchantment.PUNCH, PUNCH_LEVEL, true);
        applyAttackSpeed(meta);
        meta.displayName(DISPLAY_NAME);
        stack.setItemMeta(meta);
        return stack;
    }

    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
    }

    // ===== 内部工具 =====

    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }

    private boolean isHostileVictim(Player self, Player victim) {
        if (victim == null || victim.getUniqueId().equals(self.getUniqueId())) {
            return false;
        }
        if (!victim.isOnline() || victim.isDead() || victim.getHealth() <= 0d) {
            return false;
        }
        return faction != null && faction.isHostileTo(victim.getUniqueId());
    }

    private static boolean isBloodTear(Projectile projectile) {
        if (!(projectile instanceof Arrow arrow)) {
            return false;
        }
        if (arrow.hasCustomEffect(PotionEffectType.INSTANT_DAMAGE)) {
            return true;
        }
        if (isHarmingPotion(arrow.getBasePotionType())) {
            return true;
        }
        ItemStack item = arrow.getItemStack();
        if (item != null && item.getItemMeta() instanceof PotionMeta potion) {
            if (potion.hasCustomEffect(PotionEffectType.INSTANT_DAMAGE)) {
                return true;
            }
            return isHarmingPotion(potion.getBasePotionType());
        }
        return false;
    }

    private static boolean isHarmingPotion(PotionType type) {
        return type == PotionType.HARMING || type == PotionType.STRONG_HARMING;
    }
}
