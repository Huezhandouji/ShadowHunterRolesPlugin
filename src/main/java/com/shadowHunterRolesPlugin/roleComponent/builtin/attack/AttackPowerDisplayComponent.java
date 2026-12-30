package com.shadowHunterRolesPlugin.roleComponent.builtin.attack;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.HotbarItems;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarSpecification;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * **背包展示：基础攻击力 / 基础特殊值攻击力**（2026-11-11 需求）。
 *
 * <p>两个实例（由 {@code RoleLoader#withBuiltIns} 自动装配给所有角色）：
 * <ul>
 *   <li>{@code raw slot 9}（背包主存储区第一格）：红色染料（{@link Material#RED_DYE}），
 *       数量 = 基础攻击力（10），红色名称"基础攻击力 10"；</li>
 *   <li>{@code raw slot 10}（第二格）：紫色染料（{@link Material#PURPLE_DYE}），
 *       数量 = 基础特殊值攻击力（5），紫色名称"基础特殊值攻击力 5"。</li>
 * </ul>
 *
 * <h2>为什么是 9 / 10</h2>
 * 热键栏 0~4 已被主武器与技能占用；{@code PlayerInventory} 的 9~35 是背包主存储区，
 * 9 = 打开背包时的左上第一格。{@link HotbarSpecification#MAX_SLOT} 已允许 0~40。
 *
 * <h2>槽位被玩家物品占用时（需求口径 B）</h2>
 * <b>本次不显示</b>（{@link #buildItem()} 返回 {@code null}，渲染器跳过该槽位）；
 * 玩家腾空该格后由 {@link #update()} 检测到并请求重绘 ⇒ 自动出现。
 * 绝不挪动 / 覆盖玩家自己的物品。
 *
 * <h2>身份与保护</h2>
 * 每个物品写入 {@link #DISPLAY_KEY}；该键进 {@link HotbarItems#isSystemItem}，
 * 因此角色清除 / 死亡 / 重生会清掉它；点击 / 丢弃 / 拖拽 / 漏斗 / 合成格由保护监听器拦截。
 */
public class AttackPowerDisplayComponent extends ActiveComponent {

    /** 基础攻击力展示组件的登记 id。 */
    public static final String BASE_ID = "attack_power_base_display";

    /** 基础特殊值攻击力展示组件的登记 id。 */
    public static final String SPECIAL_ID = "attack_power_special_display";

    /** 展示物品的身份键（值 = 组件 id）。 */
    public static final NamespacedKey DISPLAY_KEY = KeyFactory.Registry.of("attack_power_display");

    private HotbarRenderComponent render;

    /** 上一帧该槽位是否可写（用于"腾空后自动出现"）。 */
    private boolean lastAvailable;

    protected AttackPowerDisplayComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    @Override
    public void start() {
        render = getComponent(HotbarRenderComponent.class);
        Player player = svc().self().player();
        lastAvailable = player != null && canPlace(player);
    }

    @Override
    public void stop() {
        render = null;
    }

    @Override
    public void update() {
        Player player = svc().self().player();
        if (player == null) {
            return;
        }
        boolean available = canPlace(player);
        if (available != lastAvailable) {
            lastAvailable = available;
            if (render != null) {
                render.requestRepaint();
            }
        }
    }

    @Override
    public ItemStack buildItem() {
        Player player = svc().self().player();
        if (player == null || !canPlace(player)) {
            return null;
        }
        Specification spec = (Specification) specification();
        ItemStack stack = new ItemStack(spec.material(), spec.amount());
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(spec.getItemName());
        meta.lore(buildLore());
        meta.getPersistentDataContainer().set(DISPLAY_KEY, PersistentDataType.STRING, getId());
        stack.setItemMeta(meta);
        return stack;
    }

    /**
     * **简介 = 原有公式说明 + 该角色的倍率一览**（2026-11-11 追加需求）。
     *
     * <p>红色染料（基础攻击力）只列物理家族（物理/真伤/爆炸/弹射物）倍率；
     * 紫色染料（基础特殊值攻击力）只列特殊值倍率。
     * 倍率不在这里手写：从各组件描述里已挂的 {@code AttackPower.damageText} 悬停公式中解析，
     * 因此与伤害结算的倍率常量**同源**，不会出现"简介写一套、结算走另一套"。
     */
    private List<Component> buildLore() {
        Specification spec = (Specification) specification();
        List<Component> lore = new ArrayList<>(spec.getItemLore());
        List<Component> multiplierLore = buildMultiplierLore();
        if (!multiplierLore.isEmpty()) {
            lore.add(Component.text("────────────", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            lore.addAll(multiplierLore);
        }
        return lore;
    }

    private List<Component> buildMultiplierLore() {
        return multiplierLore(svc().components().all(), SPECIAL_ID.equals(getId()));
    }

    /**
     * **静态可测的倍率一览生成**：{@code components} 为该角色容器里的全部组件。
     * <p>{@code specialItem} = true 时只列特殊值倍率，否则只列物理家族倍率。
     */
    static List<Component> multiplierLore(java.util.Collection<RoleComponent> components, boolean specialItem) {
        Map<Category, List<Component>> grouped = new LinkedHashMap<>();
        for (Category category : Category.values()) {
            grouped.put(category, new ArrayList<>());
        }
        for (RoleComponent component : components) {
            if (component instanceof AttackPowerDisplayComponent) {
                continue;
            }
            Category category = categoryOf(component);
            if (category == null) {
                continue;
            }
            List<MultiplierEntry> entries = collectMultiplierEntries(component);
            if (entries.isEmpty()) {
                continue;
            }
            List<Component> parts = new ArrayList<>();
            Set<String> seen = new LinkedHashSet<>();
            for (MultiplierEntry entry : entries) {
                boolean specialDamage = entry.kind() == AttackPower.Kind.SPECIAL;
                if (specialItem != specialDamage) {
                    continue;
                }
                String key = entry.kind().name() + "|" + entry.ratio() + "|" + entry.baseOnly();
                if (!seen.add(key)) {
                    continue;
                }
                parts.add(Component.text(labelOf(entry), NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false));
            }
            if (parts.isEmpty()) {
                continue;
            }
            String name = PlainTextComponentSerializer.plainText().serialize(componentName(component));
            Component line = Component.text(name + "：", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false);
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) {
                    line = line.append(Component.text("、", NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, false));
                }
                line = line.append(parts.get(i));
            }
            grouped.get(category).add(line);
        }
        List<Component> out = new ArrayList<>();
        for (Category category : Category.values()) {
            List<Component> lines = grouped.get(category);
            if (lines.isEmpty()) {
                continue;
            }
            out.add(Component.text("── " + category.label + " ──", NamedTextColor.DARK_GRAY)
                    .decoration(TextDecoration.ITALIC, false));
            out.addAll(lines);
        }
        return out;
    }

    private static Category categoryOf(RoleComponent component) {
        if (component instanceof MainWeapon) {
            return Category.MAIN_WEAPON;
        }
        if (component instanceof Skill) {
            return Category.SKILL;
        }
        if (component instanceof PassiveSkill) {
            return Category.PASSIVE;
        }
        return null;
    }

    private static Component componentName(RoleComponent component) {
        if (component instanceof ActiveComponent active) {
            return active.getDisplayName();
        }
        if (component instanceof PassiveSkill passive) {
            return passive.getDisplayName();
        }
        return Component.text(component.getId());
    }

    private static List<Component> componentDescription(RoleComponent component) {
        if (component instanceof ActiveComponent active) {
            return active.getDescription();
        }
        if (component instanceof PassiveSkill passive) {
            return passive.getDescription();
        }
        return List.of();
    }

    private static List<MultiplierEntry> collectMultiplierEntries(RoleComponent component) {
        List<MultiplierEntry> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Component line : componentDescription(component)) {
            collectFromComponent(line, seen, out);
        }
        return out;
    }

    /** 递归收集悬停公式（伤害词条由 {@code AttackPower.damageText} 挂 HoverEvent）。 */
    private static void collectFromComponent(Component component, Set<String> seen, List<MultiplierEntry> out) {
        HoverEvent<?> hover = component.hoverEvent();
        if (hover != null && hover.action() == HoverEvent.Action.SHOW_TEXT
                && hover.value() instanceof Component tooltip) {
            parseMultiplierTooltip(tooltip, seen, out);
        }
        for (Component child : component.children()) {
            collectFromComponent(child, seen, out);
        }
    }

    private static void parseMultiplierTooltip(Component tooltip, Set<String> seen, List<MultiplierEntry> out) {
        String plain = PlainTextComponentSerializer.plainText().serialize(tooltip);
        AttackPower.Kind kind = null;
        String ratio = null;
        boolean baseOnly = plain.contains("BASE_ONLY");
        for (String raw : plain.split("\n")) {
            String line = raw.trim();
            for (AttackPower.Kind candidate : AttackPower.Kind.values()) {
                if (line.startsWith(candidate.label())) {
                    kind = candidate;
                    break;
                }
            }
            if (line.startsWith("技能倍率 ")) {
                ratio = line.substring("技能倍率 ".length()).trim();
            }
        }
        if (kind == null || ratio == null) {
            return;
        }
        String key = kind.name() + "|" + ratio + "|" + baseOnly;
        if (seen.add(key)) {
            out.add(new MultiplierEntry(kind, ratio, baseOnly));
        }
    }

    private static String labelOf(MultiplierEntry entry) {
        String label = switch (entry.kind()) {
            case PHYSICAL -> "物理";
            case SPECIAL -> "特殊值";
            case TRUE -> "真伤";
            case EXPLOSION -> "爆炸";
            case PROJECTILE -> "弹射物";
        };
        return label + " " + entry.ratio() + (entry.baseOnly() ? "（仅基础）" : "");
    }

    /** 展示分类（顺序 = 主武器 → 技能 → 被动）。 */
    private enum Category {
        MAIN_WEAPON("主武器"),
        SKILL("技能"),
        PASSIVE("被动");

        private final String label;

        Category(String label) {
            this.label = label;
        }
    }

    /** 从悬停公式解析出的一条倍率。 */
    private record MultiplierEntry(AttackPower.Kind kind, String ratio, boolean baseOnly) {
    }

    /**
     * 该槽位现在可不可以放展示物品：空 / 空气 / 本系统的物品（含自己的展示物品）。
     * <p>玩家自己的物品 ⇒ 不放（需求口径 B）。
     */
    private boolean canPlace(Player player) {
        int slot = specification().slot();
        if (slot < 0 || slot >= player.getInventory().getSize()) {
            return false;
        }
        ItemStack existing = player.getInventory().getItem(slot);
        return existing == null || existing.getType().isAir() || HotbarItems.isSystemItem(existing);
    }

    // ───────── 物品识别 ─────────

    /** 展示物品识别键的读口（保护、清理共用）。 */
    public static final class Utils {

        private Utils() {
        }

        public static boolean isDisplayItem(ItemStack item) {
            if (item == null || item.getType().isAir()) {
                return false;
            }
            ItemMeta meta = item.getItemMeta();
            return meta != null
                    && meta.getPersistentDataContainer().has(DISPLAY_KEY, PersistentDataType.STRING);
        }

        public static String getDisplayId(ItemStack item) {
            if (item == null || item.getType().isAir()) {
                return null;
            }
            ItemMeta meta = item.getItemMeta();
            return meta == null ? null
                    : meta.getPersistentDataContainer().get(DISPLAY_KEY, PersistentDataType.STRING);
        }
    }

    // ───────── 描述符 ─────────

    /** 展示物品描述符（两个具体实现：基础攻击力 / 基础特殊值攻击力）。 */
    public abstract static class Specification extends HotbarSpecification<AttackPowerDisplayComponent> {

        private final Material material;
        private final int amount;
        private final Component itemName;
        private final List<Component> itemLore;

        protected Specification(String id, Material material, int amount,
                                Component itemName, List<Component> itemLore) {
            super("AttackPowerDisplay", id, itemName, itemLore, material, 0, 0);
            this.material = material;
            this.amount = amount;
            this.itemName = itemName;
            this.itemLore = itemLore;
        }

        public Material material() {
            return material;
        }

        public int amount() {
            return amount;
        }

        public Component getItemName() {
            return itemName;
        }

        public List<Component> getItemLore() {
            return itemLore;
        }

        /** 展示物品底稿：材质 + 数量 + 名称 + lore（身份键由组件统一写）。 */
        @Override
        public ItemStack baseItem(String id) {
            ItemStack stack = new ItemStack(material, amount);
            ItemMeta meta = stack.getItemMeta();
            if (meta != null) {
                meta.displayName(itemName);
                meta.lore(itemLore);
                stack.setItemMeta(meta);
            }
            return stack;
        }

        @Override
        public abstract AttackPowerDisplayComponent create(String id, ComponentServicesPort services);
    }

    /** 基础攻击力：红色染料 × 10。 */
    public static final class BaseSpecification extends Specification {

        public BaseSpecification() {
            super(BASE_ID, Material.RED_DYE, (int) Math.round(AttackPower.BASE_ATTACK),
                    Component.text("基础攻击力 " + Math.round(AttackPower.BASE_ATTACK), NamedTextColor.RED)
                            .decoration(TextDecoration.BOLD, true)
                            .decoration(TextDecoration.ITALIC, false),
                    List.of(
                            // 名称已带数值 ⇒ 简介不再重复，只保留公式说明
                            Component.text("伤害 = 基础攻击力 × 技能倍率", NamedTextColor.GRAY)
                                    .decoration(TextDecoration.ITALIC, false)));
        }

        @Override
        public AttackPowerDisplayComponent create(String id, ComponentServicesPort services) {
            return new AttackPowerDisplayComponent(id, services, this);
        }
    }

    /** 基础特殊值攻击力：紫色染料 × 5。 */
    public static final class SpecialSpecification extends Specification {

        public SpecialSpecification() {
            super(SPECIAL_ID, Material.PURPLE_DYE, (int) Math.round(AttackPower.BASE_SPECIAL),
                    Component.text("基础特殊值攻击力 " + Math.round(AttackPower.BASE_SPECIAL),
                                    NamedTextColor.LIGHT_PURPLE)
                            .decoration(TextDecoration.BOLD, true)
                            .decoration(TextDecoration.ITALIC, false),
                    List.of(
                            // 名称已带数值 ⇒ 简介不再重复，只保留公式说明
                            Component.text("特殊值伤害 = 基础特殊值攻击力 × 技能倍率", NamedTextColor.GRAY)
                                    .decoration(TextDecoration.ITALIC, false)));
        }

        @Override
        public AttackPowerDisplayComponent create(String id, ComponentServicesPort services) {
            return new AttackPowerDisplayComponent(id, services, this);
        }
    }
}
