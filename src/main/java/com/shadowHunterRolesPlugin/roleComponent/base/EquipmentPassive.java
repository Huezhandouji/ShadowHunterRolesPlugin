package com.shadowHunterRolesPlugin.roleComponent.base;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.function.Consumer;

/**
 * ★ **角色装备被动基类**：统一「角色装备必带绑定诅咒」这一条产品约定。
 *
 * <h2>约定（2026-10-31 用户裁定）</h2>
 * 「以后做角色装备都统一加上（绑定诅咒）」——因此：
 * <ul>
 *   <li>本类把 {@link Enchantment#BINDING_CURSE} 的等级收敛成唯一常量
 *       {@link #BINDING_CURSE_LEVEL}，并只在 {@link #applyBindingCurse(ItemMeta)} 一处写入；</li>
 *   <li>新角色装备被动应当继承本类，用 {@link #equipmentPiece(Material, net.kyori.adventure.text.Component,
 *       Consumer)} 造装备 —— 诅咒由基类统一补，子类不需要也不会漏；</li>
 *   <li>需要自定义 meta（染色 / 额外附魔 / 属性修饰符）时，把自定义逻辑放进 {@code customizer}，
 *       基类最后统一补诅咒；也可以在自己的 {@code ItemMeta} 上直接调
 *       {@link #applyBindingCurse(ItemMeta)}（幂等：已有则不重复加）。</li>
 * </ul>
 *
 * <h2>为什么绑定诅咒与角色装备体系不冲突</h2>
 * 诅咒只阻止**玩家手动脱下**；角色清除 / 死亡 / 换角色时，装备被动自己的 {@code stop()} 会直接
 * 覆盖或清空对应护甲槽，插件侧写入不受诅咒限制 ⇒ 回收链路照旧。
 *
 * <h2>迁移状态</h2>
 * 2026-10-31 起：{@code hunter} / {@code lethe} / {@code lin} / {@code matina} 原本已带诅咒；
 * {@code sinThorn} 起改用本基类；{@code heron} / {@code Mikomako} / {@code raven} / {@code red} /
 * {@code resist} 同批补齐诅咒（仍直接继承 {@link PassiveSkill}，但造装备时已统一写入诅咒）。
 */
public abstract class EquipmentPassive extends PassiveSkill {

    /** 角色装备统一附带的绑定诅咒等级（I）。 */
    public static final int BINDING_CURSE_LEVEL = 1;

    /**
     * @param id            注册 id（装配期由 {@code Role.Builder#addComponent} 绑定）
     * @param services      该 id 的服务集
     * @param specification 本组件自己的描述符
     */
    protected EquipmentPassive(String id, ComponentServicesPort services,
                               PassiveSkill.Specification specification) {
        super(id, services, specification);
    }

    /**
     * 造一件角色装备：设置显示名 → 执行调用方自定义 meta → **统一补绑定诅咒 I**。
     *
     * @param material    材质
     * @param displayName Adventure 显示名（颜色 / 加粗 / 去斜体由调用方决定）
     * @param customizer  自定义 meta（染色 / 额外附魔 / 属性修饰符等）；可为 {@code null}
     * @return 造好的装备（{@code getItemMeta() == null} 的极端兜底：原样返回，不加诅咒）
     */
    protected static ItemStack equipmentPiece(Material material,
                                              net.kyori.adventure.text.Component displayName,
                                              Consumer<ItemMeta> customizer) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(displayName);
        if (customizer != null) {
            customizer.accept(meta);
        }
        applyBindingCurse(meta);
        stack.setItemMeta(meta);
        return stack;
    }

    /** 造一件角色装备（无自定义 meta）：只设置显示名 + 绑定诅咒 I。 */
    protected static ItemStack equipmentPiece(Material material,
                                              net.kyori.adventure.text.Component displayName) {
        return equipmentPiece(material, displayName, null);
    }

    /** 给一件装备的 meta 补绑定诅咒 I（幂等：已有诅咒不重复加）。 */
    public static void applyBindingCurse(ItemMeta meta) {
        if (meta == null) {
            return;
        }
        if (!meta.hasEnchant(Enchantment.BINDING_CURSE)) {
            meta.addEnchant(Enchantment.BINDING_CURSE, BINDING_CURSE_LEVEL, true);
        }
    }

    /** {@link #applyBindingCurse(ItemMeta)} 的 {@link ItemStack} 形态（拿不到 meta 时原样返回）。 */
    public static ItemStack applyBindingCurse(ItemStack stack) {
        if (stack == null) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        applyBindingCurse(meta);
        stack.setItemMeta(meta);
        return stack;
    }

    /**
     * **给一件装备设置保护等级**（2026-11-02 需求：全角色护甲 Protection 统一 +1 /
     * 没有保护的补 Protection I 的落地工具）。
     *
     * <p>语义 = "把这条附魔设为 {@code level}"（不是叠加）：同一件装备上调用多次只有最后一次生效。
     * 需要"原来没有保护 ⇒ 补 I；原来有保护 ⇒ +1"的调用方，先用 {@code getEnchantLevel} 读原值再决定 level；
     * 本工程这批装备都是声明式常量，直接在造装备处写目标值即可（读起来最直观）。
     *
     * @param stack 装备（{@code null} / 拿不到 meta ⇒ 原样返回）
     * @param level 目标保护等级；{@code <= 0} ⇒ 不加
     */
    public static ItemStack withProtection(ItemStack stack, int level) {
        if (stack == null || level <= 0) {
            return stack;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.addEnchant(Enchantment.PROTECTION, level, true);
        stack.setItemMeta(meta);
        return stack;
    }
}
