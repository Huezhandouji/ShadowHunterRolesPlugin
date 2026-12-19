package com.shadowHunterRolesPlugin.roleComponent.custom.canglu;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.UUID;
import java.util.List;

/** 苍鹭主武器「忧郁创痕」，0.1 秒攻击间隔，以物品耐久条显示创伤层数，满 4 层时普攻结算创伤并追加特殊值伤害。 */
public class HeronMainWeapon extends MainWeapon {

    public static final String ID = "cangluTraumaMainWeapon";

    private static final int DAMAGE = 10;
    private static final float KNOCKBACK = 0.5f;
    private static final int EXTRA_TURE_DAMAGE_AMOUNT = 5;
    private static final int SANTE_DAMAGE_MIN = 3;
    private static final int SANTE_DAMAGE_MAX = 7;
    private static final int ENERGY_THEFT_AMOUNT = 5;
    private static final int SPEED_EFFECT_LEVEL = 3;
    private static final int SPEED_EFFECT_TIME = 60;

    private static final int ATTACK_COOLDOWN_TICKS = 2;
    private static final int UPSLASH_STEPS = 16;
    private static final double UPSLASH_FORWARD_OFFSET = 0.34d;
    private static final double UPSLASH_HEIGHT = 2.05d;
    private static final double UPSLASH_STRAND_GAP = 0.1d;

    /** 以耐久条 16 格刻度展示创伤层数，保留少量余量以防 0 层时损毁。 */
    private static final int DURABILITY_PER_STACK = 100;
    private static final int DURABILITY_HEADROOM = 16;
    private static final int DURABILITY_MAX = 16 * DURABILITY_PER_STACK + DURABILITY_HEADROOM;
    private static final double ATTACK_SPEED_VALUE = 100d;
    private static final NamespacedKey ATTACK_SPEED_KEY =
            KeyFactory.Registry.of("canglu_trauma_main_weapon_attack_speed");

    SanTEComponent sante;
    BuffComponent buff;
    EnergyComponent energy;
    VitalsComponent vitals;
    HeronTraumaPassive hysteriaPassive;
    HeronFateSkill fateSkill;
    HeronFloatingTextComponent voice;

    public HeronMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends MainWeapon.Specification<HeronMainWeapon> {

        public Specification(){
            super(
                    Component.text("忧郁创痕-主武器"),
                    List.of(
                            Component.text("攻击造成3~7特殊值伤害并夺取5能量，增加移速；对拥影阵营额外-1特殊值并回复自身5能量。如果'创伤'层数不小于4，将结算4层创伤"),
                            Component.text("=============================="),
                            Component.text("被动:"),
                            Component.text("深度癔症: 普通攻击或左轮叠加1层「创伤」(湛蓝命运突进+2层)，第4层时普通攻击结算4层：额外5点灵魂伤害、7点特殊值伤害并回复自身4点生命；目标特殊值为0时再+5灵魂伤害(最多16层)")
                    ),
                    Material.DIAMOND_SWORD,
                    ATTACK_COOLDOWN_TICKS
            );
            requires(SanTEComponent.class);
            requires(EnergyComponent.class);
            requires(BuffComponent.class);
            requires(VitalsComponent.class);
            requires(HeronTraumaPassive.class);
        }

        @Override
        public HeronMainWeapon create(String id, ComponentServicesPort services){
            return new HeronMainWeapon(id, services, this);
        }
    }

    @Override
    public void onAwake(){

    }

    @Override
    public void start(){
        sante = svc().components().get(SanTEComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        hysteriaPassive = svc().components().get(HeronTraumaPassive.class);
        fateSkill = svc().components().get(HeronFateSkill.class);
        voice = svc().components().get(HeronFloatingTextComponent.class);
    }

    @Override
    public void stop(){

    }

    @Override
    public ItemStack buildItem(){
        ItemStack stack = super.buildItem();
        if (stack == null) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        int tier = hysteriaPassive != null ? hysteriaPassive.tier() : 0;
        meta.displayName(net.kyori.adventure.text.Component.text("〓忧郁创伤〓")
                .color(net.kyori.adventure.text.format.TextColor.color(HeronTraumaPassive.tierColor(tier)))
                .decoration(net.kyori.adventure.text.format.TextDecoration.BOLD, true));
        applyAttackSpeed(meta);
        applyStackGauge(meta, hysteriaPassive != null ? hysteriaPassive.stackCount() : 0);
        if(hysteriaPassive != null){
            meta.setEnchantmentGlintOverride(tier >= 1);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }

    private static void applyStackGauge(ItemMeta meta, int stacks) {
        if (!(meta instanceof org.bukkit.inventory.meta.Damageable damageable)) {
            return;
        }
        damageable.setUnbreakable(false);
        damageable.setMaxDamage(DURABILITY_MAX);
        damageable.setDamage(Math.max(0, DURABILITY_MAX - DURABILITY_HEADROOM - stacks * DURABILITY_PER_STACK));
    }

    @Override
    public void onAttack(AttackSignal signal){

        if(isCoolingDown()) return;
        if(!canUse()) return;

        UUID victimPid = signal.victim().getUniqueId();
        sante.decreaseSanTE(victimPid, SANTE_DAMAGE_MIN + java.util.concurrent.ThreadLocalRandom.current()
                .nextInt(SANTE_DAMAGE_MAX - SANTE_DAMAGE_MIN + 1));

        int actualEnergyStealAmount = energy.decreaseEnergy(victimPid, ENERGY_THEFT_AMOUNT);
        energy.increase(actualEnergyStealAmount);
        if(com.shadowHunterRolesPlugin.platform.FactionManager.factionOf(victimPid)
                == com.shadowHunterRolesPlugin.core.Faction.SHADOW){
            sante.decreaseSanTE(victimPid, 1);
            energy.increase(5);
        }

        buff.applyPotionEffect(PotionEffectType.SPEED.createEffect(SPEED_EFFECT_TIME, SPEED_EFFECT_LEVEL));

        hysteriaPassive.requestAddStackCount(1);
        boolean passiveCasted = hysteriaPassive.requestResolve();

        vitals.physicalDamage(signal.victim(), svc().self().player(), DAMAGE, KNOCKBACK);
        upSlash(signal.victim());
        if(fateSkill != null && fateSkill.isInDomain(signal.victim())){
            vitals.trueDamage(signal.victim(), svc().self().player(), 1d);
        }
        clearHitInterval(signal.victim());

        if(passiveCasted){
            vitals.trueDamage(signal.victim(), svc().self().player(), EXTRA_TURE_DAMAGE_AMOUNT);
            sante.decreaseSanTE(victimPid, 7);
            if(sante.current() <= sante.punishmentThreshold()){
                vitals.trueDamage(signal.victim(), svc().self().player(), 5d);
            }
            vitals.heal(svc().self().player(), 4d);
            Player self = svc().self().player();
            self.getWorld().playSound(self.getLocation(), org.bukkit.Sound.ENTITY_ENDER_DRAGON_HURT, 0.7f, 1.8f);
            for(int i = 0; i < 18; i++){
                double a = Math.toRadians(i * 20d);
                Location at = signal.victim().getLocation().add(0d, 0.9d, 0d)
                        .add(Math.cos(a) * 0.7d, Math.sin(a) * 0.5d, Math.sin(a) * 0.7d);
                self.getWorld().spawnParticle(org.bukkit.Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                        new org.bukkit.Particle.DustOptions(i % 2 == 0
                                ? org.bukkit.Color.fromRGB(120, 200, 255)
                                : org.bukkit.Color.fromRGB(245, 250, 255), 1.2f));
            }
            if(voice != null){ voice.sayMoment(self, HeronFloatingTextComponent.MOMENT_HIT); }
            svc().self().player().getWorld().playSound(svc().self().player().getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.7f, 1.5f);
        }
        else {
            svc().self().player().getWorld().playSound(svc().self().player().getLocation(), Sound.BLOCK_AMETHYST_BLOCK_HIT, 1f, 1f);
        }

        startCooldown();
    }

    /** 在受击目标身上沿准星轴绘制三道平行上挑刀痕粒子。 */
    private void upSlash(Player victim){
        Player self = svc().self().player();
        if(self == null || victim == null){ return; }
        Location eye = self.getEyeLocation();
        Vector look = eye.getDirection().normalize();
        Vector right = look.clone().crossProduct(new Vector(0, 1, 0));
        if(right.lengthSquared() < 1e-6){ right = new Vector(1, 0, 0); }
        right.normalize();
        Location chest = victim.getLocation().add(0d, 1.0d, 0d);
        double depth = Math.clamp(chest.toVector().subtract(eye.toVector()).dot(look), 0.6d, 8d);
        Location onRay = eye.clone().add(look.clone()
                .multiply(Math.max(0.2d, depth - UPSLASH_FORWARD_OFFSET)));
        double baseY = victim.getLocation().getY() + 0.12d;
        for(int i = 0; i <= UPSLASH_STEPS; i++){
            double t = i / (double) UPSLASH_STEPS;
            double y = baseY + UPSLASH_HEIGHT * t;
            double halfWidth = UPSLASH_STRAND_GAP * (0.25d + 0.75d * Math.sin(Math.PI * t));
            for(int strand = -1; strand <= 1; strand++){
                Location at = new Location(victim.getWorld(), onRay.getX(), y, onRay.getZ())
                        .add(right.clone().multiply(strand * halfWidth));
                victim.getWorld().spawnParticle(org.bukkit.Particle.DUST, at, 1, 0.02d, 0.02d, 0.02d, 0d,
                        new org.bukkit.Particle.DustOptions(i % 4 == 0
                                ? org.bukkit.Color.fromRGB(245, 250, 255)
                                : org.bukkit.Color.fromRGB(120, 200, 255),
                                strand == 0 ? 1.35f : 1.15f));
            }
        }
        self.getWorld().playSound(victim.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f, 1.2f);
    }

    @Override
    protected boolean canUse() {
        return buff.canUseMainWeapon();
    }

    /** 清除目标受击无敌帧以保证 0.1 秒高频连打不被原版无敌帧吞伤害。 */
    private static void clearHitInterval(Player victim) {
        if (victim != null) {
            victim.setNoDamageTicks(0);
        }
    }
}
