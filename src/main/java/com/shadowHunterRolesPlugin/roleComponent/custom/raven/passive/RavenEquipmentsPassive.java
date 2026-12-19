package com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenSound;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/** 「绯红渡鸦」被动装备，发放带红石幽静与坚守纹饰的灰黑皮革胸甲、下界合金护腿与下界合金靴（不动头盔槽），并以增量修饰符对齐目标护甲属性，能量不低于 50 时维持常驻速度 II。 */
public class RavenEquipmentsPassive extends PassiveSkill {

    public static final String ID = "raven_equipments_passive";

    // ===== 目标与基础属性 =====

    public static final double TARGET_ARMOR = 5d;

    public static final double TARGET_TOUGHNESS = 1d;

    public static final double TARGET_BOOTS_KNOCKBACK_RESISTANCE = 0.2d;

    public static final double VANILLA_LEATHER_CHESTPLATE_ARMOR = 3d;
    public static final double VANILLA_LEATHER_CHESTPLATE_TOUGHNESS = 0d;

    public static final double VANILLA_NETHERITE_LEGGINGS_ARMOR = 6d;
    public static final double VANILLA_NETHERITE_LEGGINGS_TOUGHNESS = 3d;

    public static final double VANILLA_NETHERITE_BOOTS_ARMOR = 3d;
    public static final double VANILLA_NETHERITE_BOOTS_TOUGHNESS = 3d;
    public static final double VANILLA_NETHERITE_BOOTS_KNOCKBACK_RESISTANCE = 0.1d;

    // ===== 常驻速度 =====

    public static final int SPEED_AMPLIFIER = 1;

    private static final int SPEED_REFRESH_INTERVAL_TICKS = 20;

    public static final int SPEED_ENERGY_THRESHOLD = 50;

    private static final int SPEED_DURATION_TICKS = 60;

    private static final NamespacedKey CHEST_ARMOR_KEY = KeyFactory.Registry.of("raven_chest_armor");
    private static final NamespacedKey CHEST_TOUGHNESS_KEY = KeyFactory.Registry.of("raven_chest_toughness");
    private static final NamespacedKey LEGS_ARMOR_KEY = KeyFactory.Registry.of("raven_legs_armor");
    private static final NamespacedKey LEGS_TOUGHNESS_KEY = KeyFactory.Registry.of("raven_legs_toughness");
    private static final NamespacedKey BOOTS_ARMOR_KEY = KeyFactory.Registry.of("raven_boots_armor");
    private static final NamespacedKey BOOTS_TOUGHNESS_KEY = KeyFactory.Registry.of("raven_boots_toughness");
    private static final NamespacedKey BOOTS_KNOCKBACK_KEY = KeyFactory.Registry.of("raven_boots_knockback");

    private static final Color CHEST_COLOR = Color.fromRGB(42, 42, 48);

    private BuffComponent buff;
    private int speedTick;

    private boolean speedApplied;

    private EnergyComponent energy;

    public RavenEquipmentsPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<RavenEquipmentsPassive> {

        public Specification() {
            super(Component.text("穿戴装备"),
                    List.of(
                            Component.text("灰黑皮革胸甲（红石·幽静）：5 护甲值 / 1 盔甲韧性"),
                            Component.text("下界合金护腿（红石·幽静）：5 护甲值 / 1 盔甲韧性"),
                            Component.text("下界合金靴（红石·坚守）：5 护甲值 / 1 盔甲韧性 / 0.2 击退抗性"),
                            Component.text("无头盔、无附魔"),
                            Component.text("角色常驻速度 2（能量低于 50 时消失，回到 50 立刻恢复）")
                    ));
            requires(BuffComponent.class)
                    .requires(EnergyComponent.class);
        }

        @Override
        public RavenEquipmentsPassive create(String id, ComponentServicesPort services) {
            return new RavenEquipmentsPassive(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        buff = svc().components().get(BuffComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        speedTick = 0;
        speedApplied = false;
        equipAll();
        advancePermanentSpeed();
    }

    /** 停用时清空胸甲、护腿与靴子槽，不动头盔槽，常驻速度由 {@link BuffComponent} 账本回收。 */
    @Override
    public void stop() {
        Player player = svc().self().player();
        if (player != null) {
            player.getInventory().setChestplate(null);
            player.getInventory().setLeggings(null);
            player.getInventory().setBoots(null);
        }
        buff = null;
        energy = null;
        speedTick = 0;
        speedApplied = false;
    }

    @Override
    public void update() {
        Player player = svc().self().player();
        if (player == null || !player.isOnline() || player.isDead() || player.getHealth() <= 0d) {
            return;
        }
        advancePermanentSpeed();
    }

    /** 每刻检查能量门槛，达标时每秒刷新速度 II，跌破 50 时立即移除。 */
    private void advancePermanentSpeed() {
        boolean should = shouldHavePermanentSpeed(energy == null ? Integer.MAX_VALUE : energy.current());
        if (!should) {
            if (speedApplied) {
                if (buff != null) {
                    buff.removePotionEffect(PotionEffectType.SPEED);
                }
                speedApplied = false;
            }
            speedTick = 0;
            return;
        }
        if (!speedApplied || ++speedTick >= SPEED_REFRESH_INTERVAL_TICKS) {
            speedTick = 0;
            refreshSpeed();
            speedApplied = true;
        }
    }

    /** 判断当前能量是否满足常驻速度 II 的维持门槛。 */
    public static boolean shouldHavePermanentSpeed(int energy) {
        return energy >= SPEED_ENERGY_THRESHOLD;
    }

    private void refreshSpeed() {
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SPEED, SPEED_DURATION_TICKS, SPEED_AMPLIFIER, true, false);
        }
    }

    // ===== 装备发放 =====

    private void equipAll() {
        Player player = svc().self().player();
        if (player == null) {
            return;
        }
        ItemStack chestplate = buildChestplate();
        ItemStack leggings = buildLeggings();
        ItemStack boots = buildBoots();
        player.getInventory().setChestplate(chestplate);
        player.getInventory().setLeggings(leggings);
        player.getInventory().setBoots(boots);
        RavenSound.ravenEquipLeatherSound(player.getWorld(), player.getLocation());
        RavenSound.ravenEquipNetheriteSound(player.getWorld(), player.getLocation());
    }

    private static ItemStack buildChestplate() {
        ItemStack stack = new ItemStack(Material.LEATHER_CHESTPLATE);
        ItemMeta rawMeta = stack.getItemMeta();
        if (rawMeta instanceof LeatherArmorMeta leather) {
            leather.setColor(CHEST_COLOR);
        }
        if (rawMeta instanceof ArmorMeta armorMeta) {
            armorMeta.setTrim(new ArmorTrim(TrimMaterial.REDSTONE, TrimPattern.SILENCE));
        }
        addArmorModifiers(rawMeta, CHEST_ARMOR_KEY, CHEST_TOUGHNESS_KEY, null,
                VANILLA_LEATHER_CHESTPLATE_ARMOR, VANILLA_LEATHER_CHESTPLATE_TOUGHNESS, 0d);
        stack.setItemMeta(rawMeta);
        return stack;
    }

    private static ItemStack buildLeggings() {
        ItemStack stack = new ItemStack(Material.NETHERITE_LEGGINGS);
        ItemMeta meta = stack.getItemMeta();
        if (meta instanceof ArmorMeta armorMeta) {
            armorMeta.setTrim(new ArmorTrim(TrimMaterial.REDSTONE, TrimPattern.SILENCE));
        }
        addArmorModifiers(meta, LEGS_ARMOR_KEY, LEGS_TOUGHNESS_KEY, null,
                VANILLA_NETHERITE_LEGGINGS_ARMOR, VANILLA_NETHERITE_LEGGINGS_TOUGHNESS, 0d);
        stack.setItemMeta(meta);
        return stack;
    }

    private static ItemStack buildBoots() {
        ItemStack stack = new ItemStack(Material.NETHERITE_BOOTS);
        ItemMeta meta = stack.getItemMeta();
        if (meta instanceof ArmorMeta armorMeta) {
            armorMeta.setTrim(new ArmorTrim(TrimMaterial.REDSTONE, TrimPattern.WARD));
        }
        addArmorModifiers(meta, BOOTS_ARMOR_KEY, BOOTS_TOUGHNESS_KEY, BOOTS_KNOCKBACK_KEY,
                VANILLA_NETHERITE_BOOTS_ARMOR, VANILLA_NETHERITE_BOOTS_TOUGHNESS,
                VANILLA_NETHERITE_BOOTS_KNOCKBACK_RESISTANCE);
        stack.setItemMeta(meta);
        return stack;
    }

    /** 按目标绝对值与原版基础值之差为护甲写入属性增量修饰符。 */
    private static void addArmorModifiers(ItemMeta meta, NamespacedKey armorKey, NamespacedKey toughnessKey,
                                          NamespacedKey knockbackKey,
                                          double vanillaArmor, double vanillaToughness,
                                          double vanillaKnockback) {
        if (meta == null) {
            return;
        }
        meta.addAttributeModifier(Attribute.ARMOR, new AttributeModifier(
                armorKey, modifierDelta(vanillaArmor, TARGET_ARMOR), AttributeModifier.Operation.ADD_NUMBER));
        meta.addAttributeModifier(Attribute.ARMOR_TOUGHNESS, new AttributeModifier(
                toughnessKey, modifierDelta(vanillaToughness, TARGET_TOUGHNESS),
                AttributeModifier.Operation.ADD_NUMBER));
        if (knockbackKey != null) {
            meta.addAttributeModifier(Attribute.KNOCKBACK_RESISTANCE, new AttributeModifier(
                    knockbackKey, modifierDelta(vanillaKnockback, TARGET_BOOTS_KNOCKBACK_RESISTANCE),
                    AttributeModifier.Operation.ADD_NUMBER));
        }
    }

    // ===== 纯函数 =====

    /** 计算属性修饰符增量，即目标值减去原版基础值。 */
    public static double modifierDelta(double vanillaBase, double target) {
        return target - vanillaBase;
    }
}
