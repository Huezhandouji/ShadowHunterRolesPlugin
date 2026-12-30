package com.shadowHunterRolesPlugin.roleComponent.base;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarSpecification;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarText;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;

import java.util.ArrayList;
import java.util.List;

/**
 * 技能组件基类（继承 {@link ActiveComponent}）。
 *
 * <p>本类给出技能侧默认画法 {@link #buildItem()}，按用户《技能 CD 冷却制作标准》统一：
 * 三态材质 → 名称着色 → {@code X/X} 计数（存储/叠加）→ CD（名末，含加速/停滞）→
 * 资源缺失（发光结构空位 + 灰名 + 资源 LACK）→ 状态行 lore → 分隔线 + 描述 → 识别键。
 *
 * <p>角色差异全部通过钩子表达（见下方 {@code protected} 方法），不在角色里重写整段画法。
 */
public abstract class Skill extends ActiveComponent {

    // ───────── 可用性判定的两项输入由子类给出 ─────────

    /** 现在允许使用吗？（沉默/眩晕/引导/生效期等；false ⇒ 屏障 + DISABLE，且施放被拒） */
    protected abstract boolean canUse();

    /** 当前能量（子类用自己的 energy 字段回答）。 */
    protected abstract int currentEnergy();

    /** 状态行与描述之间的分隔线（值一字不变）。 */
    private static final String LORE_SEPARATOR = "====================";

    public Skill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    // ───────── 展示钩子（角色按需覆写，全部是"小覆写"） ─────────

    /** 展示名（未着色）；角色可在特殊状态下换名（如赫伦「湛蓝之袭」）。 */
    protected Component rawDisplayName() {
        return getDisplayName();
    }

    /** 就绪态名字样式（默认绿色加粗；角色可改颜色/追加符号）。 */
    protected Component readyName(Component rawName) {
        return rawName.color(NamedTextColor.GREEN).decorate(TextDecoration.BOLD);
    }

    /** CD 文本颜色（默认按阵营：HUNTER 绿 / SHADOW 亮黄；角色可覆写）。 */
    protected NamedTextColor cooldownColor() {
        Faction faction = selfFaction();
        if (faction == Faction.HUNTER) {
            return HotbarText.HUNTER_COOLDOWN;
        }
        if (faction == Faction.SHADOW) {
            return HotbarText.SHADOW_COOLDOWN;
        }
        return NamedTextColor.GRAY;
    }

    /** 存储/叠层的计数文本（如 {@code "2/3"}；也可是角色自定义的"左 5/6 右 3/6"）。null = 不显示。 */
    protected String countText() {
        int max = displayMax();
        int current = displayCount();
        return max > 0 && current >= 0 ? current + "/" + max : null;
    }

    /** 当前计数（无计数 = -1）。 */
    protected int displayCount() {
        return -1;
    }

    /** 计数上限（无计数 = 0）。 */
    protected int displayMax() {
        return 0;
    }

    /** 计数颜色（角色自定义）。 */
    protected NamedTextColor countColor() {
        return NamedTextColor.WHITE;
    }

    /** 存储回复 CD 剩余刻；{@code <0} = 不在回复中 / 无存储。 */
    protected int refillRemainingTicks() {
        return -1;
    }

    /** 存储回复是否因资源不足而停滞。 */
    protected boolean refillStalled() {
        return false;
    }

    /** 额外资源缺失词（如 {@code "TRUTH"} / {@code "DRONE"}）；null = 只有能量维度。 */
    protected String extraResourceName() {
        return null;
    }

    /** 额外资源是否满足释放条件（默认满足）。 */
    protected boolean extraResourceReady() {
        return true;
    }

    /** 额外的 lore 行（角色自定义状态文本，追加在描述之后）。 */
    protected List<Component> extraLoreLines() {
        return List.of();
    }

    // ───────── 施放闸门（listener 用：DISABLE 必须真的不能放） ─────────

    @Override
    public final boolean isUsageAllowed() {
        return canUse();
    }

    /**
     * **引导/持续生效期的显示口径**（2026-11-14 需求）：{@code true} ⇒ 热键栏保留底稿图标 + 附魔光效 +
     * 青色「引导中」，而不是替换成屏障 DISABLE；施放闸门仍由 {@link #canUse()} 把住。
     *
     * <p>覆盖范围 = **从按下到本次技能完全结束**（哭嚎的嚎叫 2 秒、神罚的伤害 7 秒、遁形 15 秒都算）；
     * 被本技能锁住的其它技能 / 普攻 **不**覆写本方法，仍然显示 DISABLE。
     *
     * <p>覆写纪律：眩晕 / 沉默（硬禁）必须返回 {@code false} —— 硬禁仍然画屏障。
     * 同时处于冷却时冷却优先（图标仍是结构空位 + 秒数），本方法只决定"不冷却时怎么画"。
     *
     * <p>渲染组件据本读数逐刻重绘（标记与 lore 的动效依赖逐刻刷新）。
     */
    public boolean isChannelling() {
        return false;
    }

    /**
     * **"使用中"那一段**（2026-11-14 需求）：引导结束后仍在长期生效的技能（嚎叫 2 秒、影尘场 20 秒、
     * 遁形 15 秒、无人机 15 秒…）返回 {@code true} ⇒ 保留底稿图标 + 附魔光效，名字换**金色**
     * 「使用中」，不再沿用「引导中」。
     *
     * <p>与 {@link #isChannelling()} 是互斥的两相：先看引导，再使用。两者都为 {@code false} 时
     * 才回落到 {@link #canUse()} 的 DISABLE 判定 ⇒ 这两个钩子同时承担"闸门为 false 但仍在正常工作"
     * 的豁免。
     *
     * <p>覆写纪律：眩晕 / 沉默（硬禁）必须返回 {@code false}；仍在冷却时冷却优先（画结构空位 + 秒数）。
     */
    public boolean isActivePhase() {
        return false;
    }

    /**
     * 使用态的剩余刻（名字里的倒计时）。
     *
     * @return {@code >=0} 剩余刻；{@code <0} = 本技能没有固定时长（过载 / 天降 / 猛冲）⇒ 只写「使用中」不带秒
     */
    public int activeRemainingTicks() {
        return -1;
    }

    /** 使用态的状态词（如无人机的「派出 / 跟随 / 召回」）；{@code null} = 不显示。 */
    protected String activeStatusText() {
        return null;
    }

    /**
     * 屏障物品上的字：{@code null} = 默认 {@code DISABLE}。
     * <p>角色需要更具体的词（音澜两把枪同时换弹 ⇒ {@code 换弹中....}）时覆写；形状仍是斜体亮红。
     * 只在 {@link #canUse()} 为 false 时生效，不影响闸门本身。
     */
    protected String disabledLabel() {
        return null;
    }

    // ───────── 描述符 ─────────

    public abstract static class Specification<S extends Skill> extends HotbarSpecification<S> {

        protected Specification(Component displayName, List<Component> description, int cooldownTicks,
                                int energyCost, Material icon) {
            this(null, displayName, description, cooldownTicks, energyCost, icon);
        }

        protected Specification(String id, Component displayName, List<Component> description, int cooldownTicks,
                                int energyCost, Material icon) {
            super("Skill", id, displayName, description, icon, cooldownTicks, energyCost);
        }

        @Override
        public abstract S create(String id, ComponentServicesPort services);
    }

    @Override
    public boolean dependsOnLiveState() {
        return true;
    }

    // ───────── 画法（统一实现；角色只覆写钩子） ─────────

    @Override
    public ItemStack buildItem() {
        String id = getId();
        ItemStack base = baseItem(id);
        ItemMeta baseMeta = base.getItemMeta();
        Component rawName = rawDisplayName();
        List<Component> baseLore = baseMeta != null && baseMeta.lore() != null && !baseMeta.lore().isEmpty()
                ? baseMeta.lore() : getDescription();

        boolean channelling = isChannelling();
        boolean activePhase = !channelling && isActivePhase();
        boolean disabled = !canUse() && !channelling && !activePhase;
        boolean cooling = isCoolingDown();
        boolean energyLack = currentEnergy() < getEnergyCost();
        boolean extraLack = !extraResourceReady();
        int count = displayCount();
        int max = displayMax();
        int refill = refillRemainingTicks();
        boolean stalled = refillStalled();
        boolean cannotReleaseByCount = max > 0 && count == 0 && refill >= 0;
        String countText = countText();

        ItemStack stack;
        ItemMeta meta;
        List<Component> lore = new ArrayList<>();
        Component name;

        if (disabled) {
            stack = new ItemStack(Material.BARRIER);
            meta = stack.getItemMeta();
            name = HotbarText.disabled(rawName, disabledLabel());
            lore.add(Component.text("Skill has been disabled."));
        } else if (cooling || cannotReleaseByCount) {
            int remaining = cooling ? remainingCooldownTicks() : refill;
            boolean accelerated = cooling && isCooldownAccelerated();
            NamedTextColor color = stalled ? HotbarText.LACK_GRAY : cooldownColor();
            stack = new ItemStack(Material.STRUCTURE_VOID);
            meta = stack.getItemMeta();
            name = HotbarText.withCount(rawName.color(NamedTextColor.GRAY), countText,
                    countText == null ? null : countColor());
            name = HotbarText.withCooldown(name, remaining, color, accelerated, Bukkit.getCurrentTick());
            if (stalled) {
                name = HotbarText.withResourceLack(name, "ENERGY");
            }
            lore.add(Component.text("Skill is on cooldown."));
        } else if (channelling) {
            // 引导/持续生效期：底稿图标 + 附魔光效 + 青色「引导中」+ 逐刻动效（不画屏障、不改材质）
            stack = new ItemStack(stackMaterial(base.getType()));
            meta = stack.getItemMeta();
            long tick = Bukkit.getCurrentTick();
            name = HotbarText.channelling(rawName, countText,
                    countText == null ? null : countColor(), tick);
            if (meta != null) {
                meta.setEnchantmentGlintOverride(Boolean.TRUE);
            }
            lore.add(HotbarText.channellingLore(tick));
        } else if (activePhase) {
            // 使用中（引导结束后的长期生效段）：底稿图标 + 附魔光效 + 金色「使用中 [倒计时]」
            stack = new ItemStack(stackMaterial(base.getType()));
            meta = stack.getItemMeta();
            long tick = Bukkit.getCurrentTick();
            name = HotbarText.active(rawName, countText,
                    countText == null ? null : countColor(),
                    activeStatusText(), activeRemainingTicks(), tick);
            if (meta != null) {
                meta.setEnchantmentGlintOverride(Boolean.TRUE);
            }
            lore.add(HotbarText.activeLore(tick));
        } else if (energyLack || extraLack) {
            stack = new ItemStack(Material.STRUCTURE_VOID);
            meta = stack.getItemMeta();
            String resource = energyLack || extraResourceName() == null ? "ENERGY" : extraResourceName();
            name = HotbarText.withResourceLack(HotbarText.withCount(rawName, countText,
                    countText == null ? null : countColor()), resource);
            if (meta != null) {
                meta.setEnchantmentGlintOverride(Boolean.TRUE);
            }
        } else {
            stack = new ItemStack(stackMaterial(base.getType()));
            meta = stack.getItemMeta();
            name = HotbarText.withCount(readyName(rawName), countText,
                    countText == null ? null : countColor());
            if (refill >= 0 && max > 0 && count > 0) {
                // 仍可释放，但存储回复在进行：CD 文本照常显示（停滞则灰 + LACK）
                NamedTextColor color = stalled ? HotbarText.LACK_GRAY : cooldownColor();
                name = HotbarText.withCooldown(name, refill, color, false, Bukkit.getCurrentTick());
                if (stalled) {
                    name = HotbarText.withResourceLack(name, "ENERGY");
                }
            }
            lore.add(Component.text("Skill is ready."));
        }

        if (meta == null) {
            applyStackAmount(stack);
            return stack;
        }
        meta.displayName(name);
        lore.add(Component.text(LORE_SEPARATOR));
        lore.addAll(baseLore);
        List<Component> extra = extraLoreLines();
        if (extra != null && !extra.isEmpty()) {
            lore.addAll(extra);
        }
        meta.lore(lore);

        // 识别键最后写（与既有冻结口径一致）
        meta.getPersistentDataContainer().set(identifyKey(), PersistentDataType.STRING, id);
        stack.setItemMeta(meta);
        applyStackAmount(stack);
        return stack;
    }

    /**
     * **物品栏角标数量**（2026-11-14 需求：音澜的弹药数要显示成"物品栏中的多少"，而不是写进名字）。
     *
     * <p>默认 1（不显示角标）。返回值 &lt;= 1 不写；&gt; 64 按 64 截断（ItemStack 的上限）。
     * <p>只影响观感：技能物品的识别键、闸门、冷却都不读数量。
     */
    protected int displayStackAmount() {
        return 1;
    }

    /** 把 {@link #displayStackAmount()} 写到物品数量上（1 = 保持默认）。 */
    private void applyStackAmount(ItemStack stack) {
        int amount = displayStackAmount();
        if (amount > 1) {
            stack.setAmount(Math.min(64, amount));
        }
    }

    /** 就绪态材质：默认沿用基础物品（角色可覆写，如弓的底稿）。 */
    protected Material stackMaterial(Material baseMaterial) {
        return baseMaterial;
    }

    // ───────── 识别键与工具（冻结面） ─────────

    protected NamespacedKey identifyKey() {
        return Utils.SKILL_KEY;
    }

    public static class Utils {

        public static final NamespacedKey SKILL_KEY = KeyFactory.Registry.of("skill_id");

        public static boolean isSkillItem(ItemStack item) {
            if (item == null || item.getType().isAir()) {
                return false;
            }
            ItemMeta meta = item.getItemMeta();
            if (meta == null) {
                return false;
            }
            return meta.getPersistentDataContainer().has(SKILL_KEY, PersistentDataType.STRING);
        }

        public static String getSkillId(ItemStack item) {
            if (item == null || item.getType().isAir()) {
                return null;
            }
            ItemMeta meta = item.getItemMeta();
            if (meta == null) {
                return null;
            }
            PersistentDataContainer container = meta.getPersistentDataContainer();
            if (!container.has(SKILL_KEY, PersistentDataType.STRING)) {
                return null;
            }
            return container.get(SKILL_KEY, PersistentDataType.STRING);
        }
    }
}
