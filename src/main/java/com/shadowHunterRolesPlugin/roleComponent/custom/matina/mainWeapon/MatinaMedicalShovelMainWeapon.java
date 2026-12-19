package com.shadowHunterRolesPlugin.roleComponent.custom.matina.mainWeapon;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.MatinaRageVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaKuangPassive;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** 「马提娜」主武器「医疗设备」（铁铲），攻击冷却 0.1 秒，命中造成 4 点物理伤害、回复对方 8 点生命并造成 5 点特殊值伤害，同时叠加狂暴层数并结算攻击加成。 */
public class MatinaMedicalShovelMainWeapon extends MainWeapon {

    public static final String ID = "matina_mainWeapon_medicalShovel";

    private static final double ATTACK_DAMAGE = 4.0;

    private static final double VICTIM_HEAL = 8.0;

    private static final int VICTIM_SANTE_DAMAGE = 5;

    private static final int ATTACK_COOLDOWN_TICKS = 2;

    private static final double ATTACK_SPEED_VALUE = 100d;

    private static final NamespacedKey ATTACK_SPEED_KEY =
            KeyFactory.Registry.of("matina_medical_device_attack_speed");

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private MatinaKuangPassive kuang;
    private HotbarRenderComponent render;

    private int lastShownKuang = -1;

    public MatinaMedicalShovelMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends MainWeapon.Specification<MatinaMedicalShovelMainWeapon> {

        public Specification() {
            super(Component.text("医疗设备"),
                    List.of(Component.text("每次命中造成 4 点物理伤害，为目标回复 8 点生命，"),
                            Component.text("并造成 5 点特殊值伤害"),
                            Component.text("攻击间隔 0.1 秒")),
                    Material.IRON_SHOVEL,
                    ATTACK_COOLDOWN_TICKS);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(BuffComponent.class).requires(MatinaKuangPassive.class);
        }

        @Override
        public MatinaMedicalShovelMainWeapon create(String id, ComponentServicesPort services) {
            return new MatinaMedicalShovelMainWeapon(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        kuang = svc().components().get(MatinaKuangPassive.class);
        render = svc().components().get(HotbarRenderComponent.class);
    }

    /** 处理近战命中，先检查冷却闸门，再结算伤害、治疗对方、特殊值伤害、特效与狂暴被动。 */
    @Override
    public void onAttack(AttackSignal signal) {
        if (isCoolingDown()) {
            return;
        }

        Player attacker = svc().self().player();
        Player victim = signal.victim();
        if (attacker == null) {
            return;
        }

        if (victim != null) {
            vitals.physicalDamage(victim, attacker, ATTACK_DAMAGE);
            victim.setNoDamageTicks(0);
            vitals.heal(victim, VICTIM_HEAL);
            if (sante != null) {
                sante.decreaseSanTE(victim.getUniqueId(), VICTIM_SANTE_DAMAGE);
            }
            World world = victim.getWorld();
            MatinaRageVfx.hearts(world, victim.getLocation().clone().add(0d, 2.1d, 0d), 3, 0.35d);
            MatinaRageVfx.boneMeal(world, victim.getLocation().clone().add(0d, 1.0d, 0d));
            MatinaRageVfx.purpleRising(world, victim.getLocation().clone(), 1.6d, 0d, 6);
            world.playSound(victim.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.6f);
        }

        attacker.getWorld().playSound(attacker.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);

        startCooldown();

        if (kuang != null) {
            kuang.applyAttackBonuses(attacker, victim);
        }
    }

    /** 在基类物品外观上追加当前狂暴层数 lore，并将攻速修饰符设为 100。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        int value = kuang != null ? kuang.kuang() : 0;
        lastShownKuang = value;

        applyAttackSpeed(meta);

        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(Component.text("────────────────────").color(NamedTextColor.DARK_GRAY));
        lore.add(MatinaKuangPassive.loreLineFor(value));
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    /** 以固定键先移除再添加攻速修饰符，防止重复构建时叠加。 */
    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }

    @Override
    public boolean dependsOnLiveState() {
        return true;
    }

    @Override
    public void update() {
        if (render == null || kuang == null) {
            return;
        }
        if (kuang.kuang() != lastShownKuang) {
            render.requestRepaint();
        }
    }

    @Override
    protected boolean canUse() {
        return buff == null || buff.canUseMainWeapon();
    }

    public static Material weaponMaterial() {
        return Material.IRON_SHOVEL;
    }

    public static Particle hitParticle() {
        return Particle.HEART;
    }
}
