package com.shadowHunterRolesPlugin.roleComponent.base;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.AttackSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastTrigger;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Projectile;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/**
 * 弓弩主武器组件基类，复用技能的冷却与左键、丢弃入口，保留原版右键拉弓与射击流程。
 * <p>弓弩不消耗能量，冷却时名称显示剩余秒数，识别键为 {@link Utils#BOW_WEAPON_KEY}。
 */
public abstract class BowWeapon extends Skill {

    /** 箭矢离弦信号，{@code force} 为蓄力比例。 */
    public record ShootSignal(Projectile projectile, ItemStack weapon, float force) {
    }

    /** 弹射物命中信号，{@code hitEntity} 与 {@code hitBlock} 在贴墙命中实体时可能同时非空。 */
    public record ProjectileHitSignal(Projectile projectile, Entity hitEntity, Block hitBlock) {
    }

    public BowWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 返回弓弩专属识别键 {@link Utils#BOW_WEAPON_KEY}，避免被技能监听取消右键拉弓。 */
    @Override
    protected NamespacedKey identifyKey() {
        return BowWeapon.Utils.BOW_WEAPON_KEY;
    }

    /** 弓弩能量消耗恒为 0，直接返回声明值。 */
    @Override
    protected final int currentEnergy() {
        return getEnergyCost();
    }

    /** 弓弩左键与丢弃入口，不会收到右键触发。 */
    @Override
    public void onCast(CastSignal signal) {
    }

    /** 箭矢离弦时回调，原版射击正常放行，需要冷却时由子类自行启动。 */
    public void onShoot(ShootSignal signal) {
    }

    /** 射出的弹射物命中实体或方块时回调，原版箭矢伤害照常结算。 */
    public void onProjectileHit(ProjectileHitSignal signal) {
    }

    /** 弓弩近战命中玩家入口，原版伤害已由监听器取消，子类按需自行结算。 */
    @Override
    public void onAttack(AttackSignal signal) {
    }

    /** 弓弩组件描述符，能量消耗固定为 0。 */
    public abstract static class Specification<B extends BowWeapon> extends Skill.Specification<B> {

        protected Specification(Component displayName, List<Component> description, int cooldownTicks,
                                Material icon) {
            this(null, displayName, description, cooldownTicks, icon);
        }

        protected Specification(String id, Component displayName, List<Component> description, int cooldownTicks,
                                Material icon) {
            super(id, displayName, description, cooldownTicks, 0, icon);
        }

        @Override
        public abstract B create(String id, ComponentServicesPort services);
    }

    public static class Utils {

        /** 弓弩物品识别键。 */
        public static final NamespacedKey BOW_WEAPON_KEY = KeyFactory.Registry.of(
                "bow_weapon_id"
        );

        public static boolean isBowWeapon(ItemStack item) {
            if (item == null || item.getType().isAir()) return false;
            ItemMeta meta = item.getItemMeta();
            if (meta == null) return false;
            return meta.getPersistentDataContainer().has(BOW_WEAPON_KEY, PersistentDataType.STRING);
        }

        public static String getWeaponId(ItemStack item) {
            if (item == null || item.getType().isAir()) return null;
            ItemMeta meta = item.getItemMeta();
            if (meta == null) return null;
            return meta.getPersistentDataContainer().get(BOW_WEAPON_KEY, PersistentDataType.STRING);
        }

        /** 箭矢归属键，记录发射该弹射物的弓弩组件 id。 */
        public static final NamespacedKey ARROW_OWNER_KEY = KeyFactory.Registry.of(
                "bow_weapon_arrow_owner"
        );

        /** 为射出的弹射物写入归属弓弩组件 id。 */
        public static void tagArrow(Projectile projectile, String weaponId) {
            if (projectile == null || weaponId == null) return;
            projectile.getPersistentDataContainer().set(ARROW_OWNER_KEY, PersistentDataType.STRING, weaponId);
        }

        /** 读取弹射物记录的弓弩组件 id，未标记时返回 null。 */
        public static String arrowOwnerOf(Entity entity) {
            if (entity == null) return null;
            return entity.getPersistentDataContainer().get(ARROW_OWNER_KEY, PersistentDataType.STRING);
        }
    }

}
